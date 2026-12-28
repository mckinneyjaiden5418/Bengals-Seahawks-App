package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.content.Intent;
import android.net.Uri;

import androidx.browser.customtabs.CustomTabsIntent;

import org.junit.Test;

import static org.junit.Assert.*;

public class ArticleReaderTest {
    @Test public void externalIntentKeepsOriginalUrlAndRequestsFullBrowser() {
        Uri link = Uri.parse("https://news.google.com/rss/articles/abc?x=a%2Fb&y=2#heading");
        Intent view = ArticleReader.browserIntent(link);
        assertEquals(Intent.ACTION_VIEW, view.getAction());
        assertEquals(link, view.getData());
        assertTrue(CustomTabsIntent.shouldAlwaysUseBrowserUI(view));
        assertTrue(view.getSelector().hasCategory(Intent.CATEGORY_BROWSABLE));
        assertEquals("https://", view.getSelector().getDataString());
    }

    @Test public void tabUsesSelectedProviderAndRequestsBrowserButton() {
        Intent tab = ArticleReader.customTab("preferred.browser").intent;
        assertEquals("preferred.browser", tab.getPackage());
        assertEquals(CustomTabsIntent.OPEN_IN_BROWSER_STATE_ON,
                CustomTabsIntent.getOpenInBrowserButtonState(tab));
        assertTrue(tab.hasExtra(CustomTabsIntent.EXTRA_SESSION));
        assertFalse(CustomTabsIntent.shouldAlwaysUseBrowserUI(tab));
    }
}
