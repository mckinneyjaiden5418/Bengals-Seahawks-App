package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

final class StoryImages {
    private StoryImages() {}

    static boolean isPhoto(String url) {
        return url != null && url.startsWith("https://") && ArticleLinks.isWebUrl(url);
    }

    // One bounded, optional lookup for the same Google News query. Never crawl publishers.
    static void fillMissing(List<ArticleEntity> rows, String search) {
        for (ArticleEntity row : rows) {
            if (row.imageUrl != null) continue;
            try {
                Document page = Jsoup.connect(search).timeout(3000).maxBodySize(2_000_000)
                        .followRedirects(false).get();
                match(rows, page);
            } catch (IOException | RuntimeException ignored) {
                // Search markup and availability vary. RSS is authoritative.
            }
            return;
        }
    }

    static void match(List<ArticleEntity> rows, Document page) {
        Map<String, String> byId = new HashMap<>();
        Map<String, String> byTitle = new HashMap<>();
        Map<String, String> idsByTitle = new HashMap<>();
        Map<String, Integer> counts = new HashMap<>();
        for (ArticleEntity row : rows) counts.merge(row.headline(), 1, Integer::sum);

        for (Element story : page.select("article")) {
            Element photo = story.selectFirst("figure img[src], img[src*=attachments], img[src*=proxy]");
            if (photo == null) continue;
            String url = photo.absUrl("src");
            if (!isPhoto(url)) continue;
            List<Element> links = story.select("a[href]").stream()
                    .filter(link -> !link.text().trim().isEmpty())
                    .collect(java.util.stream.Collectors.toList());
            if (links.size() != 1) continue;
            Element link = links.get(0);
            String id = storyId(link.absUrl("href"));
            if (id != null) byId.merge(id, url, (a, b) -> a.equals(b) ? a : "");
            String title = link.text().trim();
            idsByTitle.put(title, id);
            byTitle.merge(title, url, (a, b) -> "");
        }
        for (ArticleEntity row : rows) {
            if (row.imageUrl != null) continue;
            String id = storyId(row.googleUrl == null ? row.url : row.googleUrl);
            String candidate = byId.get(id);
            String title = row.headline();
            if (candidate == null && counts.get(title) == 1
                    && (id == null || idsByTitle.get(title) == null)) {
                candidate = byTitle.get(title);
            }
            if (isPhoto(candidate)) row.imageUrl = candidate;
        }
    }

    private static String storyId(String url) {
        if (!ArticleLinks.isWebUrl(url)) return null;
        URI uri = URI.create(url.trim());
        if (!"news.google.com".equalsIgnoreCase(uri.getHost())) return null;
        String path = uri.getPath();
        if (!path.matches("/(rss/)?(articles|read)/[^/]+")) return null;
        return path.substring(path.lastIndexOf('/') + 1);
    }
}
