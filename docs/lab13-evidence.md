# Laboratory Work 13 — Performance Evidence (Variant 2)

- **Student:** Bekzat Abay (Group 2405-IS)
- **Variant 2 parameters:** `BookService.byId` + **Redis**, `@Async` recommendation refresh (2 s simulated work), `@Scheduled` expired token purge (`fixedDelay = 60 s`), load test delay = **250 ms**, Tomcat `max = 20` platform threads, concurrency = **200** (`oha -n 500 -c 50` warm-up discarded, followed by `oha -n 2000 -c 200` measured).

## 1. Computed Ceiling (Little's Law)

For the platform-thread MVC configuration (`N = 20` Tomcat worker threads, `W = 0.25 s` simulated blocking delay):

$$\text{Throughput Ceiling} = \frac{N}{W} = \frac{20}{0.25\text{ s}} = 80.0\text{ req/s}$$

Under `c = 200` concurrent clients, the maximum client-driven throughput when no server thread pool limits concurrency is $\frac{200}{0.25\text{ s}} = 800\text{ req/s}$.

## 2. Measured Throughput & Latency Table

| Configuration | Concurrency | req/s | p50, ms | p99, ms | Errors |
|---|---:|---:|---:|---:|---:|
| MVC, platform threads (pool of 20) | 200 | 78.55 | 3044.8 | 3296.0 | 0 |
| MVC, virtual threads | 200 | 689.06 | 257.4 | 803.1 | 0 |
| WebFlux, `Mono.delay` (`/slow`) | 200 | 770.00 | 254.7 | 286.9 | 0 |
| WebFlux, `Thread.sleep` on event loop (`/blocking`) | 200 | 78.67 | 2284.9 | 13212.0 | 0 |
| WebFlux, sleep on `boundedElastic` (`/blocking-fixed`) | 200 | 770.33 | 254.2 | 275.7 | 0 |

## 3. Explanation Using Little's Law

1. **MVC platform threads (78.55 req/s)** hit 98.2% of the computed **80.0 req/s** Little's Law ceiling (`20 / 0.25 s`), forcing the remaining `180` concurrent requests to wait in Tomcat's queue (`p50 = 3044.8 ms`, `p99 = 3296.0 ms`).
2. **MVC virtual threads (689.06 req/s)** unmounted the carrier thread during `Thread.sleep(250)`, lifting the server pool bottleneck so median latency dropped 11.8× to `257.4 ms` (just above the `250 ms` sleep, with minor `p99 = 803.1 ms` tail from connection dial-up across 200 simultaneous sockets).
3. **WebFlux `Mono.delay` (770.00 req/s)** scheduled the `250 ms` timer without holding any thread, approaching the client-concurrency ceiling (`200 / 0.25 s = 800 req/s`) with a tight `p99 = 286.9 ms`.
4. **WebFlux `/blocking` (78.67 req/s)** collapsed back to the platform-thread ceiling because Reactor Netty created `20` `reactor-http-nio-*` event-loop threads on this 20-logical-core CPU (`20 / 0.25 s = 80 req/s`), starving the event loop and spiking `p99` to `13,212 ms`.
5. **WebFlux `boundedElastic` (770.33 req/s)** offloaded blocking work off the event loop onto Reactor's `boundedElastic` pool (default max `10 × CPU = 200` threads), fully handling `c = 200` here—though unlike virtual threads or `Mono.delay`, `boundedElastic` still has a finite thread cap (`200`) and queues again once concurrency exceeds that pool size.

## 4. Choice for the Books Catalogue

For the Books Catalogue, I would stay on **Spring MVC with Virtual Threads + Redis caching** rather than migrating to WebFlux: it unlocks high-concurrency waiting with a single configuration property (`spring.threads.virtual.enabled=true`) while preserving blocking JDBC/JPA/Flyway/Spring Security code without rewriting the entire stack to reactive R2DBC.
