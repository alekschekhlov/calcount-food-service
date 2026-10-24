package org.calcount.food.source;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Settings of the outside food APIs: where they are, who we are, and how hard we may call them. */
@ConfigurationProperties("food.clients")
public record ClientProperties(@DefaultValue Off off, @DefaultValue Usda usda, @DefaultValue Breaker breaker) {

    /** Open Food Facts allows 100 product requests per minute and requires a descriptive User-Agent. */
    public record Off(
            @DefaultValue("https://world.openfoodfacts.org") String baseUrl,
            @DefaultValue("CalorieBot/1.0 (set OFF_USER_AGENT)") String userAgent,
            @DefaultValue("100") int requestsPerMinute) {}

    /** USDA FoodData Central allows 1,000 requests per hour with a free key. A blank key disables it. */
    public record Usda(
            @DefaultValue("https://api.nal.usda.gov") String baseUrl,
            @DefaultValue("") String apiKey,
            @DefaultValue("1000") int requestsPerHour) {}

    /** Circuit breaker: stops calling a service that is down, then probes it again. */
    public record Breaker(
            @DefaultValue("10") int windowSize,
            @DefaultValue("5") int minimumCalls,
            @DefaultValue("50") int failureRatePercent,
            @DefaultValue("30s") Duration openFor) {}
}
