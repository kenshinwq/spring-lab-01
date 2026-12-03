package kz.iitu.springlab.perf;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.TimeUnit;

/**
 * Variant 2: Expired token purge running on a fixedDelay of 60 seconds.
 */
@Component
public class TokenPurgeJob {

    private static final Logger log = LoggerFactory.getLogger(TokenPurgeJob.class);

    @Scheduled(fixedDelay = 60, timeUnit = TimeUnit.SECONDS, initialDelay = 5)
    public void purgeExpiredTokens() {
        log.info("Expired token purge completed at {} on thread {}",
                Instant.now(), Thread.currentThread().getName());
    }
}
