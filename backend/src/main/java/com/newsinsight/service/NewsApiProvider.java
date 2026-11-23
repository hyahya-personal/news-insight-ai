package com.newsinsight.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriComponentsBuilder;

import java.time.Instant;
import java.util.List;
import java.util.Map;

@Component
public class NewsApiProvider implements NewsProvider {
    private final RestClient client;
    @Value("${app.news-provider}")
    String mode;
    @Value("${app.news-api-key}")
    String key;
    @Value("${app.news-api-base-url}")
    String base;

    public NewsApiProvider(RestClient.Builder builder) {
        client = builder.build();
    }

    private static String str(Object x) {
        return x == null ? null : x.toString();
    }

    private static Instant parse(Object x) {
        try {
            return Instant.parse(str(x));
        } catch (Exception e) {
            return null;
        }
    }

    @Override
    public SearchResult search(String q, Instant from, Instant to, int page, int pageSize) {
        if ("demo".equalsIgnoreCase(mode)) return new DemoNews().search(q, from, to, page, pageSize);
        if (!"newsapi".equalsIgnoreCase(mode) || key.isBlank())
            throw new IllegalStateException("News search is unavailable. Configure NEWS_PROVIDER=newsapi and NEWS_API_KEY, or select demo mode.");
        Map<String, Object> result;
        try {
            var uri = UriComponentsBuilder.fromUriString(base + "/everything").queryParam("q", q).queryParam("sortBy", "publishedAt").queryParam("page", page + 1).queryParam("pageSize", pageSize);
            if (from != null) uri.queryParam("from", from.toString().substring(0, 10));
            if (to != null) uri.queryParam("to", to.toString().substring(0, 10));
            @SuppressWarnings("unchecked") Map<String, Object> response = client.get().uri(uri.build().encode().toUri()).header("X-Api-Key", key).retrieve().body(Map.class);
            result = response;
        } catch (org.springframework.web.client.HttpClientErrorException e) {
            throw new IllegalStateException("Failed to retrieve News Articles, please try a different search criteria.", e);
        } catch (Exception e) {
            throw new RuntimeException("Error while retrieving News Articles, please check NewsAPI is up, credentials are correct, and API limit is available.", e);
        }
        Object raw = result == null ? null : result.get("articles");
        int total = result != null && result.get("totalResults") instanceof Number n ? n.intValue() : 0;
        if (!(raw instanceof List<?> items)) return new SearchResult(List.of(), total);
        List<NewsArticle> articles = items.stream().filter(Map.class::isInstance).map(Map.class::cast).map(a -> {
            Map<?, ?> source = a.get("source") instanceof Map<?, ?> s ? s : Map.of();
            return new NewsArticle(str(a.get("title")), str(a.get("description")), str(a.get("url")), str(a.get("urlToImage")), str(source.get("name")), str(a.get("author")), parse(a.get("publishedAt")));
        }).filter(a -> a.url() != null && !a.url().isBlank()).toList();
        return new SearchResult(articles, total);
    }

    private static class DemoNews implements NewsProvider {
        public SearchResult search(String q, Instant f, Instant t, int p, int n) {
            List<NewsArticle> items = p > 0 ? List.of() : List.of(new NewsArticle(q + ": developments and implications", "A demo article to explore NewsInsight AI. Demo content is synthetic and is not current news.", "https://example.org/news/" + java.net.URLEncoder.encode(q, java.nio.charset.StandardCharsets.UTF_8), null, "NewsInsight Demo", "Demo Editor", Instant.now()));
            return new SearchResult(items, items.size());
        }
    }
}
