package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.Team;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;
import java.util.function.BiConsumer;

/** One instance per preview worker. Cache only the headline index, never the HTML. */
public final class PublisherPhotos {
    private final Map<String, Map<String, String>> indexes = new HashMap<>();
    private final Map<String, Long> checked = new HashMap<>();

    public void find(Team team, List<ArticleEntity> rows, BiConsumer<ArticleEntity, String> save) {
        boolean cin = team == Team.BENGALS;
        String club = cin ? "Cincinnati Bengals" : "Seattle Seahawks";
        String base = cin ? "https://www.bengals.com/" : "https://www.seahawks.com/";
        lookup(rows, club, base, save);
        lookup(rows, "NFL.com", "https://www.nfl.com/teams/"
                + (cin ? "cincinnati-bengals/" : "seattle-seahawks/"), save);
        lookup(rows, club, base + "news/", save);
        lookup(rows, cin ? "Cincy Jungle" : "Field Gulls",
                cin ? "https://www.cincyjungle.com/" : "https://www.fieldgulls.com/", save);

        // Keep the secondary Google lookup off the refresh path too.
        String search = "https://news.google.com/search?q="
                + club.replace(" ", "+") + "&hl=en-US&gl=US&ceid=US:en";
        long now = System.nanoTime();
        Long last = checked.get(search);
        if (last == null || now - last > TimeUnit.MINUTES.toNanos(5)) {
            checked.put(search, now);
            List<ArticleEntity> missing = new java.util.ArrayList<>();
            for (ArticleEntity row : rows) if (row.imageUrl == null) missing.add(row);
            if (!missing.isEmpty()) {
                StoryImages.fillMissing(rows, search);
                for (ArticleEntity row : missing) {
                    if (row.imageUrl != null) save.accept(row, row.imageUrl);
                }
            }
        }
    }

    private void lookup(List<ArticleEntity> rows, String publisher, String url,
                        BiConsumer<ArticleEntity, String> save) {
        Map<String, ArticleEntity> needed = new HashMap<>();
        for (ArticleEntity row : rows) {
            if (!publisher.equalsIgnoreCase(row.source)) continue;
            String key = normalize(row.headline());
            if (key.isEmpty()) continue;
            needed.put(key, needed.containsKey(key) || row.imageUrl != null ? null : row);
        }
        needed.values().removeIf(row -> row == null);
        if (needed.isEmpty()) return;

        long now = System.nanoTime();
        Long last = checked.get(url);
        if (last == null || now - last > TimeUnit.MINUTES.toNanos(5)) {
            checked.put(url, now);
            try {
                Document page = Jsoup.connect(url).timeout(5000).maxBodySize(1_500_000)
                        .userAgent("BengalsSeahawksNews/1.1").get();
                indexes.put(url, index(page));
            } catch (IOException | RuntimeException ignored) {
                // An unavailable publisher must never prevent other previews or RSS updates.
            }
        }
        Map<String, String> photos = indexes.get(url);
        if (photos == null) return;
        needed.forEach((key, row) -> {
            String image = photos.get(key);
            if (StoryImages.isPhoto(image)) {
                row.imageUrl = image;
                save.accept(row, image);
            }
        });
    }

    static Map<String, String> index(Document page) {
        Map<String, String> photos = new HashMap<>();
        Map<String, String> links = new HashMap<>();
        Map<String, String> byUrl = new HashMap<>();
        for (Element card : page.select("a[href]:has(img)")) {
            String image = photo(card);
            if (image != null) byUrl.putIfAbsent(card.absUrl("href"), image);
        }
        for (Element card : page.select("a[href]")) {
            String link = card.absUrl("href");
            if (link.isEmpty() || !byUrl.containsKey(link)) continue;
            Element heading = card.selectFirst("h2,h3,h4");
            String text = heading == null ? card.ownText() : heading.text();
            for (String label : new String[]{card.attr("data-link_name"), card.attr("aria-label"), text}) {
                String key = normalize(label);
                if (key.isEmpty()) continue;
                String prior = links.putIfAbsent(key, link);
                // Two different stories with the same title have no safe match.
                if (prior != null && !prior.equals(link)) photos.put(key, "");
                else photos.putIfAbsent(key, byUrl.get(link));
            }
        }
        return photos;
    }

    private static String photo(Element card) {
        for (Element tag : card.select("picture source, img")) {
            String width = tag.attr("width");
            if (width.matches("[0-9]{1,3}") && Integer.parseInt(width) < 128) continue;
            for (String attr : new String[]{"data-srcset", "srcset", "data-src", "src"}) {
                String value = tag.attr(attr).trim();
                if (value.isEmpty()) continue;
                // Split between candidates, not on commas inside an image CDN URL.
                for (String candidate : value.split(",\\s*(?=https://)")) {
                    String[] parts = candidate.trim().split("\\s+", 2);
                    if (parts.length == 2 && parts[1].matches("[0-9]{1,2}w")) continue;
                    String url = parts[0].replace("/t_lazy/", "/");
                    if (url.matches(".*[?&](w|width)=[0-9]{1,2}(&.*)?")) continue;
                    if (StoryImages.isPhoto(url)) return url;
                }
            }
        }
        return null;
    }

    static String normalize(String value) {
        return value.toLowerCase(Locale.US).replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    }
}
