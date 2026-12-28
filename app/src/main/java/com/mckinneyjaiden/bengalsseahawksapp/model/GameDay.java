package com.mckinneyjaiden.bengalsseahawksapp.model;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

public final class GameDay {
    public static final long INTERVAL = 180_000L;
    private final JSONObject data;
    public final String team;

    public GameDay(Team selected) {
        team = selected == Team.BENGALS ? "CIN" : "SEA";
        data = new JSONObject();
    }

    public static boolean validHost(String host) {
        return host.matches("[a-z0-9-]{1,63}\\.[a-z0-9-]{1,63}\\.workers\\.dev");
    }

    // Merge independent sections, retaining the last usable snapshot on malformed responses.
    public GameDay merge(String json, long now) throws JSONException {
        JSONObject response = new JSONObject(json);
        if (!team.equals(response.getString("team"))) throw new JSONException("Wrong team");
        GameDay result = new GameDay(team.equals("CIN") ? Team.BENGALS : Team.SEAHAWKS);
        result.data.put("team", team);
        for (String key : new String[]{"games", "standings", "injuries"}) {
            JSONObject next = response.optJSONObject(key);
            JSONObject old = data.optJSONObject(key);
            if (valid(next, now) && (old == null || next.optLong("checked") >= old.optLong("checked"))) {
                result.data.put(key, next);
            } else if (old != null) {
                result.data.put(key, new JSONObject(old.toString()).put("stale", true));
            }
        }
        return result;
    }

    private static boolean valid(JSONObject section, long now) {
        if (section == null) return false;
        long checked = section.optLong("checked");
        JSONArray lines = section.optJSONArray("lines");
        if (checked <= 0 || checked > now + 300_000 || section.optLong("expires") <= checked
                || lines == null || lines.length() == 0 || lines.length() > 150) return false;
        for (int i = 0; i < lines.length(); i++) {
            JSONObject row = lines.optJSONObject(i);
            if (row == null || !(row.opt("text") instanceof String)
                    || row.optString("text").trim().isEmpty()) return false;
        }
        return true;
    }

    public String encode() { return data.toString(); }

    public boolean due(long now) {
        for (String key : new String[]{"games", "standings", "injuries"}) {
            JSONObject section = data.optJSONObject(key);
            if (section == null || section.optBoolean("stale") || section.optLong("expires") <= now) {
                return true;
            }
        }
        return false;
    }

    public String display(String key, long now, boolean failed, TimeZone local) {
        JSONObject section = data.optJSONObject(key);
        if (section == null) return "Unavailable";
        boolean stale = failed || section.optBoolean("stale") || now >= section.optLong("expires");
        StringBuilder out = new StringBuilder(stale ? "Stale · last refreshed " : "Refreshed ");
        out.append(date(section.optLong("checked"), local, false));
        JSONArray lines = section.optJSONArray("lines");
        for (int i = 0; i < lines.length(); i++) {
            JSONObject row = lines.optJSONObject(i);
            out.append("\n\n").append(row.optString("text"));
            long time = row.optLong("time");
            if (time > 0) {
                out.append(key.equals("injuries") ? "\nReported " : "\n");
                out.append(date(time, local, row.optBoolean("tbd")));
            } else if (row.has("time")) out.append("\nDate TBD");
        }
        return out.toString();
    }

    private static String date(long time, TimeZone zone, boolean tbd) {
        SimpleDateFormat format = new SimpleDateFormat(tbd
                ? "EEE, MMM d, yyyy 'ET · time TBD'" : "MMM d, yyyy · h:mm a z", Locale.US);
        format.setTimeZone(tbd ? TimeZone.getTimeZone("America/New_York") : zone);
        return format.format(new Date(time));
    }
}
