package kz.iitu.springlab.perf;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/**
 * Variant 2: Asynchronous recommendation refresh.
 * Accepts bookId (not JPA entity) because @Async runs outside the caller's Hibernate session/transaction.
 */
@Service
public class RecommendationService {

    private static final Logger log = LoggerFactory.getLogger(RecommendationService.class);

    @Async
    public CompletableFuture<Void> refreshRecommendations(long bookId) {
        log.info("Refreshing recommendations for book {} on thread {}", bookId, Thread.currentThread().getName());
        sleepQuietly(Duration.ofSeconds(2));
        log.info("Finished recommendation refresh for book {} on thread {}", bookId, Thread.currentThread().getName());
        return CompletableFuture.completedFuture(null);
    }

    /**
     * Deliberate self-invocation: calling this.refreshRecommendations(bookId) directly bypasses
     * the Spring AOP proxy, so @Async does NOT fire and execution blocks the HTTP request thread.
     */
    public void refreshSelfInvocation(long bookId) {
        log.info("Self-invocation started for book {} on thread {}", bookId, Thread.currentThread().getName());
        this.refreshRecommendations(bookId);
    }

    private void sleepQuietly(Duration duration) {
        try {
            Thread.sleep(duration.toMillis());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
