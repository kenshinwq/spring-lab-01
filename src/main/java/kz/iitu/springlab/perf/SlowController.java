package kz.iitu.springlab.perf;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class SlowController {

    private static final Logger log = LoggerFactory.getLogger(SlowController.class);

    private final RecommendationService recommendationService;

    public SlowController(RecommendationService recommendationService) {
        this.recommendationService = recommendationService;
    }

    /**
     * Variant 2 load-test endpoint: 250 ms simulated I/O wait.
     */
    @GetMapping("/api/slow")
    public Map<String, Object> slow() throws InterruptedException {
        Thread.sleep(250);
        return Map.of(
                "ok", true,
                "delayMs", 250,
                "thread", Thread.currentThread().toString()
        );
    }

    @PostMapping("/api/async/recommendations/{bookId}")
    public ResponseEntity<Map<String, Object>> triggerRecommendationRefresh(@PathVariable long bookId) {
        String callerThread = Thread.currentThread().getName();
        log.info("Controller received recommendation refresh for book {} on thread {}", bookId, callerThread);
        recommendationService.refreshRecommendations(bookId);
        return ResponseEntity.accepted().body(Map.of(
                "accepted", true,
                "bookId", bookId,
                "controllerThread", callerThread
        ));
    }

    @GetMapping("/api/async/recommendations/{bookId}")
    public ResponseEntity<Map<String, Object>> triggerRecommendationRefreshGet(@PathVariable long bookId) {
        return triggerRecommendationRefresh(bookId);
    }

    @GetMapping("/api/async/recommendations/{bookId}/self-invocation")
    public ResponseEntity<Map<String, Object>> triggerSelfInvocation(@PathVariable long bookId) {
        String callerThread = Thread.currentThread().getName();
        recommendationService.refreshSelfInvocation(bookId);
        return ResponseEntity.ok(Map.of(
                "accepted", false,
                "selfInvocation", true,
                "bookId", bookId,
                "controllerThread", callerThread
        ));
    }
}
