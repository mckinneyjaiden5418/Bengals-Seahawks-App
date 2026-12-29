package com.mckinneyjaiden.bengalsseahawksapp.updates;

import org.junit.Test;

import java.io.IOException;

import static org.junit.Assert.*;

public class ReleaseTest {
    private static final String JSON = "{\"draft\":false,\"prerelease\":false,\"tag_name\":\"build-10\","
            + "\"assets\":[{\"browser_download_url\":\"https://github.com/" + Release.REPO
            + "/releases/download/build-10/team-news.apk\",\"size\":1024,\"digest\":\"sha256:"
            + "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef\"}]}";

    @Test public void onlyNewerStableBuildsQualify() throws Exception {
        assertEquals(10, Release.parse(JSON, 9).code);
        assertNull(Release.parse(JSON, 10));
        assertNull(Release.parse(JSON, 11));
        assertNull(Release.parse(JSON.replace("false", "true"), 9));
    }

    @Test public void untrustedOrIncompleteAssetsFailClosed() {
        for (String bad : new String[]{JSON.replace("github.com", "example.org"),
                JSON.replace("1024", "100000000"), JSON.replace("sha256", "md5"),
                JSON.replace("team-news.apk", "app-debug.apk")}) {
            assertThrows(IOException.class, () -> Release.parse(bad, 9));
        }
    }

    @Test public void requiresExactPackageBuildAndSigningIdentity() throws Exception {
        Release release = Release.parse(JSON, 9);
        String[] key = {"local"};
        assertTrue(release.matches("app", "app", 10, key, new String[]{"local"}, false));
        assertFalse(release.matches("app", "app", 10, key, key, true));
        assertFalse(release.matches("app", "other", 10, key, key, false));
        assertFalse(release.matches("app", "app", 9, key, key, false));
        assertFalse(release.matches("app", "app", 10, key, new String[]{"ci"}, false));
        assertFalse(release.matches("app", "app", 10, null, null, false));
    }
}
