package com.newsinsight.service;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.InputStream;
import java.net.InetAddress;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

@Component
public class ArticleExtractor {
    private final HttpClient client;
    @Value("${app.article-max-chars}")
    int maxChars;
    @Value("${app.article-fetch-timeout-ms}")
    int timeout;

    public ArticleExtractor(HttpClient client) {
        this.client = client;
    }

    public Extracted extract(String url, String description) {
        try {
            URI uri = URI.create(url).normalize();
            if ((!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) || uri.getHost() == null || uri.getUserInfo() != null)
                return fallback(description);
            for (InetAddress address : InetAddress.getAllByName(uri.getHost()))
                if (isPrivate(address)) return fallback(description);
            HttpRequest request = HttpRequest.newBuilder(uri).timeout(Duration.ofMillis(timeout)).header("User-Agent", "NewsInsightAI/1.0").header("Accept", "text/html").GET().build();
            HttpResponse<InputStream> response = client.send(request, HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream stream = response.body()) {
                if (response.statusCode() < 200 || response.statusCode() >= 300 || !response.headers().firstValue("content-type").orElse("").contains("html"))
                    return fallback(description);
                byte[] bytes = stream.readNBytes(2_000_001);
                if (bytes.length > 2_000_000) return fallback(description);
                Document document = Jsoup.parse(new String(bytes, java.nio.charset.StandardCharsets.UTF_8), url);
                document.select("script,style,nav,footer,header,aside,form,noscript,iframe").remove();
                String text = document.select("article").text();
                if (text.length() < 350) text = document.body() == null ? "" : document.body().text();
                text = text.replaceAll("\\s+", " ").trim();
                if (text.length() < 350) return fallback(description);
                return new Extracted(text.substring(0, Math.min(text.length(), maxChars)), "FULL_ARTICLE");
            }
        } catch (Exception e) {
            return fallback(description);
        }
    }

    private static boolean isPrivate(InetAddress address) {
        byte[] bytes = address.getAddress();
        return address.isAnyLocalAddress() || address.isLoopbackAddress() || address.isLinkLocalAddress() || address.isSiteLocalAddress() || address.isMulticastAddress() || (bytes.length == 16 && (bytes[0] & 0xfe) == 0xfc);
    }

    private Extracted fallback(String description) {
        String value = description == null ? "" : description.trim();
        return new Extracted(value.substring(0, Math.min(value.length(), maxChars)), value.isBlank() ? "METADATA" : "DESCRIPTION_ONLY");
    }

    public record Extracted(String text, String source) {
    }
}
