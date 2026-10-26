package org.calcount.food.diary;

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
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@Tag(name = "Entries")
class DiaryController {

    private record EditCall(long entryId, EditRequest body) {}

    private record UndoCall(long userId) {}

    private final DiaryService service;
    private final IdempotentExecutor executor;

    DiaryController(DiaryService service, IdempotentExecutor executor) {
        this.service = service;
        this.executor = executor;
    }

    /** Idempotency-Key is the request_id of the message. */
    @Operation(summary = "Log the items of one message",
            description = "All items are saved in one transaction. The Idempotency-Key is the request_id of the "
                    + "message, so a redelivered message logs nothing twice. Returns the new entry ids and the "
                    + "totals of the day.")
    @ApiResponse(responseCode = "404", description = "No such user", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "422", description = "The Idempotency-Key was already used for a different request", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "409", description = "The first request with this key is still running", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @PostMapping("/entries")
    ResponseEntity<EntriesResponse> record(@RequestHeader(IdempotencyKeyInterceptor.HEADER) String key,
            @Valid @RequestBody EntriesRequest request) {
        return executor.execute(key, "POST /entries", request, EntriesResponse.class,
                () -> new IdempotentResponse<>(200, service.record(request))).toResponseEntity();
    }

    /** Idempotency-Key is {provider}:{chat_id}:{message_id} of the /edit message. */
    @Operation(summary = "Change the weight of an entry",
            description = "Takes an absolute weight and rescales the nutrients in proportion, so a repeat is "
                    + "harmless. Only the owner may edit; the Idempotency-Key is {provider}:{chat_id}:{message_id} "
                    + "of the /edit message.")
    @ApiResponse(responseCode = "404", description = "No such entry for this user (or it was deleted)", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "422", description = "The Idempotency-Key was already used for a different request", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "409", description = "The first request with this key is still running", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @PatchMapping("/entries/{id}")
    ResponseEntity<EntryChangeResponse> edit(@Parameter(description = "Entry id") @PathVariable long id,
            @RequestHeader(IdempotencyKeyInterceptor.HEADER) String key, @Valid @RequestBody EditRequest request) {
        return executor.execute(key, "PATCH /entries/{id}", new EditCall(id, request), EntryChangeResponse.class,
                () -> new IdempotentResponse<>(200, service.edit(id, request))).toResponseEntity();
    }

    @Operation(summary = "Delete an entry",
            description = "A soft delete. Idempotent: an entry that is missing, already deleted or "
                    + "owned by another user is ignored, still 204.")
    @ApiResponse(responseCode = "204", description = "Deleted, or nothing to delete")
    @DeleteMapping("/entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@Parameter(description = "Entry id") @PathVariable long id,
            @Parameter(description = "Internal user id; only the owner can delete") @RequestParam long userId) {
        service.delete(id, userId);
    }

    /** Idempotency-Key is the /undo message: a redelivery undoes once, a second /undo the next entry. */
    @Operation(summary = "Delete the user's latest entry",
            description = "The Idempotency-Key is the /undo message: a redelivery undoes once, a second /undo "
                    + "undoes the next entry.")
    @ApiResponse(responseCode = "404", description = "The user has no entry to undo", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "422", description = "The Idempotency-Key was already used for a different request", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @ApiResponse(responseCode = "409", description = "The first request with this key is still running", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @PostMapping("/entries/undo")
    ResponseEntity<EntryChangeResponse> undo(@RequestHeader(IdempotencyKeyInterceptor.HEADER) String key,
            @Parameter(description = "Internal user id") @RequestParam long userId) {
        return executor.execute(key, "POST /entries/undo", new UndoCall(userId), EntryChangeResponse.class,
                () -> new IdempotentResponse<>(200, service.undo(userId))).toResponseEntity();
    }

    @Tag(name = "Stats")
    @Operation(summary = "Entries and totals of one local day",
            description = "The day is in the user's time zone; the date defaults to today there.")
    @ApiResponse(responseCode = "404", description = "No such user", content = @Content(mediaType = "application/problem+json", schema = @Schema(ref = "#/components/schemas/Problem")))
    @GetMapping("/stats/day")
    DayResponse day(@Parameter(description = "Internal user id") @RequestParam long userId,
            @Parameter(description = "Local date; default today", example = "2026-10-26")
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.day(userId, date);
    }

    @Tag(name = "Stats")
    @Operation(summary = "Totals per day for a range of local dates",
            description = "One row per day that has entries, from..to inclusive.")
    @GetMapping("/stats/range")
    List<DayTotals> range(@Parameter(description = "Internal user id") @RequestParam long userId,
            @Parameter(description = "First day, inclusive", example = "2026-10-20")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @Parameter(description = "Last day, inclusive", example = "2026-10-26")
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.range(userId, from, to);
    }
}
