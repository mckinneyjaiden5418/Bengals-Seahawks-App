package com.mckinneyjaiden.bengalsseahawksapp.ui;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;

import androidx.browser.customtabs.CustomTabsClient;
import androidx.browser.customtabs.CustomTabsIntent;

import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;

import java.util.Collections;

/** Let the user's browser handle authentication, redirects, network errors and retries. */
public final class ArticleReader {
    private ArticleReader() {}

    public static ArticleLinks.Result open(Activity activity, String link, boolean external) {
        return ArticleLinks.open(link, external, inApp -> {
            try {
                Uri uri = Uri.parse(link).normalizeScheme();
                if (inApp) {
                    // Use the default provider so sign-ins stay in the user's preferred browser.
                    String provider = CustomTabsClient.getPackageName(activity, Collections.emptyList());
                    if (provider == null) return false;
                    CustomTabsIntent tab = customTab(provider);
                    tab.launchUrl(activity, uri);
                } else {
                    activity.startActivity(browserIntent(uri));
                }
                return true;
            } catch (ActivityNotFoundException | SecurityException | IllegalArgumentException unavailable) {
                // A browser can be disabled or removed between discovery and launch.
                return false;
            }
        });
    }

    static CustomTabsIntent customTab(String provider) {
        CustomTabsIntent tab = new CustomTabsIntent.Builder()
                .setShowTitle(true)
                .setOpenInBrowserButtonState(CustomTabsIntent.OPEN_IN_BROWSER_STATE_ON)
                .build();
        tab.intent.setPackage(provider);
        return tab;
    }

    static Intent browserIntent(Uri uri) {
        Intent view = new Intent(Intent.ACTION_VIEW, uri).addCategory(Intent.CATEGORY_BROWSABLE);
        // Resolve a general web browser, even when a publisher app claims this domain.
        view.setSelector(new Intent(Intent.ACTION_VIEW, Uri.parse(uri.getScheme() + "://"))
                .addCategory(Intent.CATEGORY_BROWSABLE));
        return CustomTabsIntent.setAlwaysUseBrowserUI(view);
    }
}
