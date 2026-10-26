package org.calcount.food.usage;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import io.swagger.v3.oas.annotations.media.Content;
import io.swagger.v3.oas.annotations.media.Schema;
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
@Tag(name = "Usage")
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
    @Operation(summary = "Add the tokens of one Claude call to the user's daily total",
            description = "The Idempotency-Key is the llmCallId, so a retried report is counted once.")
    @ApiResponse(responseCode = "204", description = "Counted (or already counted for this key)")
    @ApiResponse(responseCode = "404", description = "No such user", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "422", description = "The Idempotency-Key was already used for a different request", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "409", description = "The first request with this key is still running", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @PostMapping("/users/{id}/usage")
    ResponseEntity<Void> add(@Parameter(description = "Internal user id") @PathVariable long id,
            @RequestHeader(IdempotencyKeyInterceptor.HEADER) String key, @Valid @RequestBody UsageRequest body) {
        return executor.execute(key, "POST /users/{id}/usage", new Call(id, body), Void.class, () -> {
            service.add(id, body);
            return new IdempotentResponse<Void>(204, null);
        }).toResponseEntity();
    }

    @Operation(summary = "Token usage per day and model",
            description = "Rows for the days from..to inclusive (dates in the user's time zone); days without usage are absent.")
    @GetMapping("/users/{id}/usage")
    List<UsageDayResponse> range(@Parameter(description = "Internal user id") @PathVariable long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.range(id, from, to);
    }
}
