import {DurableObject} from "cloudflare:workers";
import {refresh} from "./cache.mjs";

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    if (!env.STATPAD_KEY || !env.APP_CODE || env.APP_CODE.length < 24
        || request.headers.get("Authorization") !== "Bearer " + env.APP_CODE
        || request.method !== "GET" || !/^\/v1\/(CIN|SEA)$/.test(url.pathname)) {
      return new Response(null, {status: 403});
    }
    const board = env.BOARD.getByName("nfl");
    return Response.json(await board.read(url.pathname.slice(4)), {
      headers: {"Cache-Control": "private, no-store"}
    });
  }
};

export class Board extends DurableObject {
  queue = Promise.resolve();

  async read(team) {
    const work = this.queue.then(async () => {
      const cache = await this.ctx.storage.get("cache") || {};
      const before = JSON.stringify(cache);
      const result = await refresh(cache, team, Date.now(), path => this.upstream(path));
      if (before !== JSON.stringify(cache)) await this.ctx.storage.put("cache", cache);
      return result;
    });
    this.queue = work.catch(() => {});
    return work;
  }

  async upstream(path) {
    const storage = this.ctx.storage;
    const next = await storage.get("next") || 0;
    const wait = next - Date.now();
    if (wait > 2000) throw Error("Cooling down");
    if (wait > 0) await new Promise(resolve => setTimeout(resolve, wait));
    await storage.put("next", Date.now() + 1100);
    const response = await fetch("https://api.statpad.dev/v1/nfl/" + path, {
      headers: {Authorization: "Bearer " + this.env.STATPAD_KEY},
      redirect: "manual", signal: AbortSignal.timeout(4500)
    });
    if (!response.ok) {
      const retry = response.headers.get("Retry-After");
      const ms = Number(retry) * 1000 || Date.parse(retry) - Date.now() || 0;
      if (response.status === 429 || ms > 0) {
        await storage.put("next", Date.now() + Math.max(3600000, ms));
      }
      throw Error("Unavailable");
    }
    return response.json();
  }
}
