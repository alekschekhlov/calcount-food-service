package org.calcount.food.diary;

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
    @PostMapping("/entries")
    ResponseEntity<EntriesResponse> record(@RequestHeader(IdempotencyKeyInterceptor.HEADER) String key,
            @Valid @RequestBody EntriesRequest request) {
        return executor.execute(key, "POST /entries", request, EntriesResponse.class,
                () -> new IdempotentResponse<>(200, service.record(request))).toResponseEntity();
    }

    /** Idempotency-Key is {provider}:{chat_id}:{message_id} of the /edit message. */
    @PatchMapping("/entries/{id}")
    ResponseEntity<EntryChangeResponse> edit(@PathVariable long id,
            @RequestHeader(IdempotencyKeyInterceptor.HEADER) String key, @Valid @RequestBody EditRequest request) {
        return executor.execute(key, "PATCH /entries/{id}", new EditCall(id, request), EntryChangeResponse.class,
                () -> new IdempotentResponse<>(200, service.edit(id, request))).toResponseEntity();
    }

    @DeleteMapping("/entries/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable long id, @RequestParam long userId) {
        service.delete(id, userId);
    }

    /** Idempotency-Key is the /undo message: a redelivery undoes once, a second /undo the next entry. */
    @PostMapping("/entries/undo")
    ResponseEntity<EntryChangeResponse> undo(@RequestHeader(IdempotencyKeyInterceptor.HEADER) String key,
            @RequestParam long userId) {
        return executor.execute(key, "POST /entries/undo", new UndoCall(userId), EntryChangeResponse.class,
                () -> new IdempotentResponse<>(200, service.undo(userId))).toResponseEntity();
    }

    @GetMapping("/stats/day")
    DayResponse day(@RequestParam long userId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return service.day(userId, date);
    }

    @GetMapping("/stats/range")
    List<DayTotals> range(@RequestParam long userId,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return service.range(userId, from, to);
    }
}
