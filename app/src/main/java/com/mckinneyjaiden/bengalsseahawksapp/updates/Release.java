package com.mckinneyjaiden.bengalsseahawksapp.updates;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.IOException;
import java.util.Arrays;

final class Release {
    static final String REPO = "mckinneyjaiden5418/Bengals-Seahawks-App";
    final int code;
    final String url;
    final int size;
    final String digest;

    private Release(int code, String url, int size, String digest) {
        this.code = code;
        this.url = url;
        this.size = size;
        this.digest = digest;
    }

    static Release parse(String json, int installed) throws JSONException, IOException {
        JSONObject release = new JSONObject(json);
        if (release.getBoolean("draft") || release.getBoolean("prerelease")) return null;
        String tag = release.getString("tag_name");
        if (!tag.matches("build-[1-9][0-9]{0,8}")) throw new IOException("Unexpected tag");
        int code = Integer.parseInt(tag.substring(6));
        if (code <= installed) return null;
        String url = "https://github.com/" + REPO + "/releases/download/" + tag + "/team-news.apk";
        JSONArray assets = release.getJSONArray("assets");
        for (int i = 0; i < assets.length(); i++) {
            JSONObject asset = assets.getJSONObject(i);
            if (!url.equals(asset.optString("browser_download_url"))) continue;
            long size = asset.getLong("size");
            String digest = asset.getString("digest");
            if (size > 0 && size <= 64 * 1024 * 1024 && digest.matches("sha256:[a-f0-9]{64}")) {
                return new Release(code, url, (int) size, digest.substring(7));
            }
        }
        throw new IOException("Missing or invalid update asset");
    }

    boolean matches(String installedPackage, String apkPackage, long version,
                    Object[] installedKeys, Object[] apkKeys, boolean debuggable) {
        return !debuggable && installedPackage.equals(apkPackage) && version == code
                && installedKeys != null && installedKeys.length == 1 && installedKeys[0] != null
                && Arrays.equals(installedKeys, apkKeys);
    }
}
