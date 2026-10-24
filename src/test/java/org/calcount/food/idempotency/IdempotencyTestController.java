package org.calcount.food.idempotency;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

/** Stand-in for the real endpoints: counts how often the business action really ran. */
@RestController
class IdempotencyTestController {

    record Echo(String value) {}

    record Counted(String value, int run) {}

    record Reply(UUID requestId) {}

    static final AtomicInteger RUNS = new AtomicInteger();

    private final IdempotentExecutor executor;
    private final JdbcClient jdbc;

    IdempotencyTestController(IdempotentExecutor executor, JdbcClient jdbc) {
        this.executor = executor;
        this.jdbc = jdbc;
    }

    @PostMapping("/test/echo")
    ResponseEntity<Counted> post(@RequestHeader("Idempotency-Key") String key, @RequestBody Echo body) {
        return executor.execute(key, "POST /test/echo", body, Counted.class,
                () -> new IdempotentResponse<>(HttpStatus.CREATED.value(),
                        new Counted(body.value(), RUNS.incrementAndGet()))).toResponseEntity();
    }

    @PatchMapping("/test/echo/{id}")
    ResponseEntity<Counted> patch(@RequestHeader("Idempotency-Key") String key, @PathVariable int id,
            @RequestBody Echo body) {
        return executor.execute(key, "PATCH /test/echo/{id}", java.util.Map.of("id", id, "value", body.value()),
                Counted.class, () -> new IdempotentResponse<>(HttpStatus.OK.value(),
                        new Counted(body.value(), RUNS.incrementAndGet()))).toResponseEntity();
    }

    @PostMapping("/test/slow")
    ResponseEntity<Counted> slow(@RequestHeader("Idempotency-Key") String key, @RequestBody Echo body) {
        return executor.execute(key, "POST /test/slow", body, Counted.class, () -> {
            sleep(1500);
            return new IdempotentResponse<>(HttpStatus.CREATED.value(),
                    new Counted(body.value(), RUNS.incrementAndGet()));
        }).toResponseEntity();
    }

    /** Writes a business row, then optionally fails: the row and the key must go together. */
    @PostMapping("/test/reply")
    ResponseEntity<Reply> reply(@RequestHeader("Idempotency-Key") String key, @RequestBody Reply body,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "false") boolean fail) {
        return executor.execute(key, "POST /test/reply", body, Reply.class, () -> {
            jdbc.sql("INSERT INTO replies_sent (request_id) VALUES (:id)").param("id", body.requestId()).update();
            RUNS.incrementAndGet();
            if (fail) {
                throw new IllegalStateException("boom");
            }
            return new IdempotentResponse<>(HttpStatus.CREATED.value(), body);
        }).toResponseEntity();
    }

    private static void sleep(long millis) {
        try {
            Thread.sleep(millis);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
