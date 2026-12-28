package com.mckinneyjaiden.bengalsseahawksapp.model;

import java.net.URI;
import java.net.URISyntaxException;
import java.util.Locale;

public final class ArticleLinks {
    private ArticleLinks() {
    }

    public enum Result { OPENED, INVALID, UNAVAILABLE }

    public interface Launcher {
        boolean launch(boolean inApp);
    }

    public static Result open(String link, boolean external, Launcher launcher) {
        if (!safeDestination(link)) return Result.INVALID;
        if (!external && launcher.launch(true)) return Result.OPENED;
        return launcher.launch(false) ? Result.OPENED : Result.UNAVAILABLE;
    }

    public static boolean safeDestination(String value) {
        if (!isWebUrl(value) || !value.equals(value.trim())) return false;
        URI uri = URI.create(value);
        return uri.getUserInfo() == null && !uri.getRawAuthority().endsWith(":")
                && uri.getPort() != 0 && uri.getPort() <= 65535;
    }

    public static boolean isWebUrl(String value) {
        if (value == null) {
            return false;
        }
        try {
            URI uri = new URI(value.trim());
            String scheme = uri.getScheme();
            return uri.getHost() != null && scheme != null
                    && ("https".equals(scheme.toLowerCase(Locale.US))
                    || "http".equals(scheme.toLowerCase(Locale.US)));
        } catch (URISyntaxException exception) {
            return false;
        }
    }
}
