package kz.iitu.reactivedemo;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

import java.time.Duration;
import java.util.Map;

@RestController
public class SlowReactiveController {

    private static final long DELAY_MS = 250; // Variant 2 delay

    @GetMapping("/slow")
    public Mono<Map<String, Object>> slow() {
        return Mono.delay(Duration.ofMillis(DELAY_MS))
                .map(t -> Map.of(
                        "ok", true,
                        "mode", "non-blocking Mono.delay",
                        "thread", Thread.currentThread().getName()
                ));
    }

    @GetMapping("/blocking")
    public Mono<Map<String, Object>> blocking() throws InterruptedException {
        Thread.sleep(DELAY_MS); // deliberately blocks the Reactor Netty event loop
        return Mono.just(Map.of(
                "ok", true,
                "mode", "blocking on event loop",
                "thread", Thread.currentThread().getName()
        ));
    }

    @GetMapping("/blocking-fixed")
    public Mono<Map<String, Object>> blockingFixed() {
        return Mono.fromCallable(() -> {
                    Thread.sleep(DELAY_MS);
                    return Map.<String, Object>of(
                            "ok", true,
                            "mode", "blocking offloaded to boundedElastic",
                            "thread", Thread.currentThread().getName()
                    );
                })
                .subscribeOn(Schedulers.boundedElastic());
    }
}
