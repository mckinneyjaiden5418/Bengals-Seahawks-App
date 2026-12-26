package com.mckinneyjaiden.bengalsseahawksapp.data.remote;

import com.mckinneyjaiden.bengalsseahawksapp.data.local.ArticleEntity;
import com.mckinneyjaiden.bengalsseahawksapp.model.ArticleLinks;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;

import java.io.IOException;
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
        Map<String, String> photos = new HashMap<>();
        for (Element story : page.select("article")) {
            Element photo = story.selectFirst("figure img[src], img[src*=photos], img[src*=proxy]");
            if (photo == null) continue;
            String url = photo.absUrl("src");
            if (!isPhoto(url)) continue;
            for (Element link : story.select("a[href]")) {
                String headline = link.text().trim();
                if (!headline.isEmpty()) photos.merge(headline, url, (a, b) -> a.equals(b) ? a : "");
            }
        }
        for (ArticleEntity row : rows) {
            if (row.imageUrl != null) continue;
            String suffix = " - " + row.source;
            String title = row.title.endsWith(suffix)
                    ? row.title.substring(0, row.title.length() - suffix.length()) : row.title;
            String candidate = photos.get(title);
            if (isPhoto(candidate)) row.imageUrl = candidate;
        }
    }
}
