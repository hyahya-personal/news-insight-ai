package com.newsinsight.service;

import java.time.Instant;
import java.util.List;

public interface NewsProvider {
    SearchResult search(String query, Instant from, Instant to, int page, int pageSize);

    record SearchResult(List<NewsArticle> articles, int totalResults) {
    }

    record NewsArticle(String title, String description, String url, String imageUrl, String source, String author,
                       Instant publishedAt) {
    }
}
