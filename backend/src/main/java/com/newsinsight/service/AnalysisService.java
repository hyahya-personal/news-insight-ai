package com.newsinsight.service;

import com.newsinsight.model.AnalyzedArticle;
import com.newsinsight.repository.AnalyzedArticleRepository;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.time.Instant;
import java.util.Locale;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class AnalysisService {
    private final AnalyzedArticleRepository repo;
    private final ArticleExtractor extractor;
    private final AiProvider ai;
    private final ConcurrentHashMap<String, Object> locks = new ConcurrentHashMap<>();

    public AnalysisService(AnalyzedArticleRepository r, ArticleExtractor e, AiProvider a) {
        repo = r;
        extractor = e;
        ai = a;
    }

    public AnalyzedArticle analyze(AnalyzeRequest r) {
        String url = canonicalize(r.articleUrl());
        Object lock = locks.computeIfAbsent(url, k -> new Object());
        try {
            synchronized (lock) {
                var old = repo.findByArticleUrl(url);
                if (old.isPresent()) return old.get();
                var body = extractor.extract(url, r.description());
                if (body.text().length() < 80)
                    throw new IllegalArgumentException("There is not enough readable article text to analyze.");
                var summary = ai.summarize(r.title(), body.text());
                var sentiment = ai.sentiment(r.title(), body.text());
                var article = new AnalyzedArticle(null, url, r.title(), r.description(), body.text(), r.imageUrl(), r.source(), r.author(), r.publishedAt(), Instant.now(), body.source(), summary, sentiment, ai.providerName(), ai.modelName(), "1");
                try {
                    return repo.save(article);
                } catch (DuplicateKeyException e) {
                    return repo.findByArticleUrl(url).orElseThrow(() -> e);
                }
            }
        } finally {
            locks.remove(url, lock);
        }
    }

    public static String canonicalize(String raw) {
        if (raw == null || raw.length() > 2048)
            throw new IllegalArgumentException("Article URL is required and must be under 2048 characters.");
        try {
            URI u = URI.create(raw.trim()).normalize();
            String s = u.getScheme() == null ? "" : u.getScheme().toLowerCase(Locale.ROOT), h = u.getHost() == null ? "" : u.getHost().toLowerCase(Locale.ROOT);
            if ((!s.equals("http") && !s.equals("https")) || h.isBlank() || u.getUserInfo() != null || h.equals("localhost") || h.endsWith(".localhost") || h.endsWith(".local") || h.equals("0.0.0.0"))
                throw new IllegalArgumentException("Only public HTTP or HTTPS article URLs are allowed.");
            int p = u.getPort();
            return s + "://" + h + (p < 0 || p == (s.equals("https") ? 443 : 80) ? "" : ":" + p) + (u.getRawPath() == null || u.getRawPath().isBlank() ? "/" : u.getRawPath()) + (u.getRawQuery() == null ? "" : "?" + u.getRawQuery());
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (Exception e) {
            throw new IllegalArgumentException("Invalid article URL.");
        }
    }

    public record AnalyzeRequest(String articleUrl, String title, String description, String source, String author,
                                 String imageUrl, Instant publishedAt) {
    }
}
