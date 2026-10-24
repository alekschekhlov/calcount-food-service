package org.calcount.food.usage;

import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import org.calcount.food.idempotency.IdempotencyKeyInterceptor;
import org.calcount.food.idempotency.IdempotentExecutor;
import org.calcount.food.idempotency.IdempotentResponse;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class UsageController {

    /** What defines the request for the idempotency hash: the path and the body. */
    private record Call(long userId, UsageRequest body) {}

    private final UsageService service;
    private final IdempotentExecutor executor;

    UsageController(UsageService service, IdempotentExecutor executor) {
        this.service = service;
        this.executor = executor;
    }

    /** Idempotency-Key is the llmCallId: an HTTP retry of one report is counted once. */
    @PostMapping("/users/{id}/usage")
    ResponseEntity<Void> add(@PathVariable long id,
            @RequestHeader(IdempotencyKeyInterceptor.HEADER) String key, @Valid @RequestBody UsageRequest body) {
        return executor.execute(key, "POST /users/{id}/usage", new Call(id, body), Void.class, () -> {
            service.add(id, body);
            return new IdempotentResponse<Void>(204, null);
        }).toResponseEntity();
    }

    @GetMapping("/users/{id}/usage")
    List<UsageDayResponse> range(@PathVariable long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.range(id, from, to);
    }
}
