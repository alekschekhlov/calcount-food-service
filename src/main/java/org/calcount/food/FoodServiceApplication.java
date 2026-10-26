package org.calcount.food;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

/**
 * food-service: the only owner of PostgreSQL and the only caller of outside food databases
 * (Open Food Facts, USDA). Serves search, diary entries, users, token usage and reply marks to the
 * worker and the bot-gateway over REST. {@code @ConfigurationPropertiesScan} picks up the
 * {@code *Properties} records (food.clients, food.idempotency, food-sources).
 */
@SpringBootApplication
@ConfigurationPropertiesScan
public class FoodServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FoodServiceApplication.class, args);
    }
}
