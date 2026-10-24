package org.calcount.food.source;

import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreaker;
import io.github.resilience4j.circuitbreaker.CircuitBreakerConfig;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterConfig;
import java.time.Duration;
import java.util.function.Supplier;

/**
 * Protects one outside service: a rate limiter that matches its published limit, and a circuit
 * breaker that stops calls while it is down. Both end up as {@link SourceUnavailableException}.
 */
final class SourceGuard {

    private final String name;
    private final RateLimiter limiter;
    private final CircuitBreaker breaker;

    SourceGuard(String name, int callsPerPeriod, Duration period, ClientProperties.Breaker settings) {
        this.name = name;
        this.limiter = RateLimiter.of(name, RateLimiterConfig.custom()
                .limitForPeriod(callsPerPeriod)
                .limitRefreshPeriod(period)
                .timeoutDuration(Duration.ZERO)
                .build());
        this.breaker = CircuitBreaker.of(name, CircuitBreakerConfig.custom()
                .slidingWindowSize(settings.windowSize())
                .minimumNumberOfCalls(settings.minimumCalls())
                .failureRateThreshold(settings.failureRatePercent())
                .waitDurationInOpenState(settings.openFor())
                .build());
    }

    /** Runs the call. A "not found" answer must be returned, not thrown: only failures trip the breaker. */
    <T> T call(Supplier<T> call) {
        if (!limiter.acquirePermission()) {
            throw new SourceUnavailableException(name, "rate limit reached", null);
        }
        try {
            return breaker.executeSupplier(call);
        } catch (CallNotPermittedException e) {
            throw new SourceUnavailableException(name, "circuit open", e);
        } catch (RuntimeException e) {
            throw new SourceUnavailableException(name, String.valueOf(e.getMessage()), e);
        }
    }
}
