package com.newsinsight.controller;

import com.newsinsight.model.AnalyzedArticle;
import com.newsinsight.repository.AnalyzedArticleRepository;
import com.newsinsight.service.AnalysisService;
import com.newsinsight.service.NewsProvider;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.Map;

@RestController
@RequestMapping("/api/v1")
@Validated
public class ApiController {
    private final NewsProvider news;
    private final AnalysisService service;
    private final AnalyzedArticleRepository repo;

    public ApiController(NewsProvider n, AnalysisService s, AnalyzedArticleRepository r) {
        news = n;
        service = s;
        repo = r;
    }

    @GetMapping("/news/search")
    public Map<String, Object> search(@RequestParam @NotBlank @Size(max = 200) String q, @RequestParam(required = false) String from, @RequestParam(required = false) String to, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int pageSize) {
        Instant start = parseDate(from, false), end = parseDate(to, true);
        if (page < 0 || pageSize < 1 || pageSize > 50 || start != null && end != null && start.isAfter(end))
            throw new IllegalArgumentException("Invalid date range or pagination values.");
        var result = news.search(q.trim(), start, end, page, pageSize);
        return Map.of("articles", result.articles(), "page", page, "pageSize", pageSize, "totalResults", result.totalResults());
    }

    private static Instant parseDate(String value, boolean end) {
        if (value == null || value.isBlank()) return null;
        try {
            return value.length() == 10 ? (end ? LocalDate.parse(value).plusDays(1).atStartOfDay(ZoneOffset.UTC).minusNanos(1) : LocalDate.parse(value).atStartOfDay(ZoneOffset.UTC)).toInstant() : Instant.parse(value);
        } catch (Exception e) {
            throw new IllegalArgumentException("Dates must be ISO dates or UTC timestamps.");
        }
    }

    @PostMapping("/analyses")
    public AnalyzedArticle analyze(@RequestBody @Valid Request r) {
        return service.analyze(new AnalysisService.AnalyzeRequest(r.articleUrl(), r.title(), r.description(), r.source(), r.author(), r.imageUrl(), r.publishedAt()));
    }

    @GetMapping("/analyses")
    public Object list(@RequestParam(required = false) String q, @RequestParam(required = false) String sentiment, @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "10") int pageSize, @RequestParam(defaultValue = "analyzedAt") String sort) {
        if (page < 0 || pageSize < 1 || pageSize > 100)
            throw new IllegalArgumentException("Invalid pagination values.");
        String field = switch (sort) {
            case "publishedAt" -> "publishedAt";
            case "title" -> "title";
            default -> "analyzedAt";
        };
        Pageable p = PageRequest.of(page, pageSize, Sort.by(Sort.Direction.DESC, field));
        if (sentiment != null && !sentiment.isBlank()) return repo.findBySentiment_LabelIgnoreCase(sentiment, p);
        if (q != null && !q.isBlank())
            return repo.findByTitleContainingIgnoreCaseOrDescriptionContainingIgnoreCase(q, q, p);
        return repo.findAll(p);
    }

    @GetMapping("/analyses/{id}")
    public AnalyzedArticle get(@PathVariable String id) {
        return repo.findById(id).orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found."));
    }

    @DeleteMapping("/analyses/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@PathVariable String id) {
        if (!repo.existsById(id)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Analysis not found.");
        repo.deleteById(id);
    }

    public record Request(@NotBlank @Size(max = 2048) String articleUrl, @NotBlank @Size(max = 500) String title,
                          @Size(max = 3000) String description, @Size(max = 200) String source,
                          @Size(max = 300) String author, @Size(max = 2048) String imageUrl, Instant publishedAt) {
    }
}
