package com.newsinsight.model;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.index.Indexed;
import org.springframework.data.mongodb.core.mapping.Document;

import java.time.Instant;
import java.util.List;

@Document("analyzed_articles")
public record AnalyzedArticle(@Id String id, @Indexed(unique = true) String articleUrl, String title,
                              String description, String content, String imageUrl, String source, String author,
                              Instant publishedAt,
                              Instant analyzedAt, String contentSource, Summary summary, Sentiment sentiment,
                              String aiProvider,
                              String aiModel, String analysisVersion) {
    public record Summary(String executiveSummary, List<String> keyTakeaways, String category, List<String> entities) {
    }

    public record Scores(double positive, double negative, double neutral) {
    }

    public record Sentiment(String label, double confidence, Scores scores, String explanation,
                            List<String> keyFactors) {
    }
}
