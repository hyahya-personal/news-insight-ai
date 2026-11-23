package com.newsinsight.service;

import com.newsinsight.model.AnalyzedArticle;

public interface AiProvider {
    AnalyzedArticle.Summary summarize(String title, String content);

    AnalyzedArticle.Sentiment sentiment(String title, String content);

    String providerName();

    String modelName();
}
