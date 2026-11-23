package com.newsinsight.service;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import com.newsinsight.model.AnalyzedArticle;
import com.newsinsight.repository.AnalyzedArticleRepository;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;

class AnalysisServiceTest {
    @Test void canonicalUrlRemovesFragmentAndDefaultPort() {
        assertEquals("https://example.com/story", AnalysisService.canonicalize("HTTPS://Example.com:443/story#section"));
    }
    @Test void rejectsNonHttpAndLocalUrls() {
        assertThrows(IllegalArgumentException.class, () -> AnalysisService.canonicalize("file:///etc/passwd"));
        assertThrows(IllegalArgumentException.class, () -> AnalysisService.canonicalize("http://localhost/private"));
    }
    @Test void returnsSavedAnalysisWithoutCallingAi() {
        var repo=mock(AnalyzedArticleRepository.class); var extractor=mock(ArticleExtractor.class); var ai=mock(AiProvider.class);
        var saved=new AnalyzedArticle("id","https://example.com/","Title",null,"content",null,null,null,null,Instant.now(),"FULL_ARTICLE",null,null,"openai","model","1");
        when(repo.findByArticleUrl("https://example.com/")).thenReturn(Optional.of(saved));
        assertSame(saved,new AnalysisService(repo,extractor,ai).analyze(new AnalysisService.AnalyzeRequest("https://example.com/","Title",null,null,null,null,null)));
        verifyNoInteractions(extractor,ai);
    }
    @Test void concurrentRequestsAnalyzeSameUrlOnlyOnce() throws Exception {
        var repo=mock(AnalyzedArticleRepository.class); var extractor=mock(ArticleExtractor.class); var ai=mock(AiProvider.class);
        var stored=new AtomicReference<AnalyzedArticle>();
        when(repo.findByArticleUrl("https://example.com/story")).thenAnswer(i->Optional.ofNullable(stored.get()));
        when(extractor.extract(anyString(),any())).thenReturn(new ArticleExtractor.Extracted("A sufficiently long article body ".repeat(10),"FULL_ARTICLE"));
        when(ai.summarize(anyString(),anyString())).thenReturn(new AnalyzedArticle.Summary("summary",List.of("key"),"World",List.of()));
        when(ai.sentiment(anyString(),anyString())).thenReturn(new AnalyzedArticle.Sentiment("NEUTRAL",.8,new AnalyzedArticle.Scores(.1,.1,.8),"tone",List.of("balanced")));
        when(ai.providerName()).thenReturn("test"); when(ai.modelName()).thenReturn("test-model");
        when(repo.save(any())).thenAnswer(i->{AnalyzedArticle a=i.getArgument(0);stored.set(a);return a;});
        var service=new AnalysisService(repo,extractor,ai);var pool=Executors.newFixedThreadPool(2);var start=new CountDownLatch(1);
        var request=new AnalysisService.AnalyzeRequest("https://example.com/story","Title",null,null,null,null,null);
        var first=pool.submit(()->{start.await();return service.analyze(request);});var second=pool.submit(()->{start.await();return service.analyze(request);});start.countDown();
        assertNotNull(first.get());assertNotNull(second.get());pool.shutdown();
        verify(ai,times(1)).summarize(anyString(),anyString());verify(ai,times(1)).sentiment(anyString(),anyString());
    }
}
