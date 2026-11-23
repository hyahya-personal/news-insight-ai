package com.newsinsight.repository;

import com.newsinsight.model.AnalyzedArticle;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AnalyzedArticleRepository extends MongoRepository<AnalyzedArticle, String> {
    java.util.Optional<AnalyzedArticle> findByArticleUrl(String articleUrl);

    Page<AnalyzedArticle> findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(String title, String description, Pageable pageable);

    Page<AnalyzedArticle> findBySentiment_LabelIgnoreCase(String label, Pageable pageable);
}
