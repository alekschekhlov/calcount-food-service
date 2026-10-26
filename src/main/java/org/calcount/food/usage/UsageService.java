package org.calcount.food.usage;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.calcount.food.user.UserService;
import org.calcount.food.web.InvalidRequestException;
import org.calcount.food.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Claude token counters per user, day and model. The day is supplied by the caller (the worker
 * knows the user's local date); this service does not derive it.
 */
@Service
class UsageService {

    /** Longest allowed {@code from}..{@code to} span of a range query, in days. */
    static final long MAX_RANGE_DAYS = 366;

    private final LlmUsageRepository usage;
    private final UserService users;

    UsageService(LlmUsageRepository usage, UserService users) {
        this.usage = usage;
        this.users = users;
    }

    /**
     * Adds the tokens of one Claude request to the (user, date, model) counter and raises its
     * request count by one. Not idempotent by itself: the controller's Idempotency-Key (one per
     * Claude call) stops a retry from counting twice.
     *
     * @throws NotFoundException (404) if the user does not exist
     */
    @Transactional
    void add(long userId, UsageRequest request) {
        requireUser(userId);
        usage.add(userId, request.date(), request.model(), request.inputTokens(), request.outputTokens(),
                request.cacheReadTokens(), request.cacheWriteTokens());
    }

    /**
     * Counters from {@code from} to {@code to} inclusive, ordered by date then model. Days
     * without usage have no row.
     *
     * @throws InvalidRequestException (400) if {@code from} is after {@code to} or the span exceeds {@link #MAX_RANGE_DAYS}
     * @throws NotFoundException (404) if the user does not exist
     */
    @Transactional(readOnly = true)
    List<UsageDayResponse> range(long userId, LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException("'from' must not be after 'to'");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new InvalidRequestException("The range is longer than " + MAX_RANGE_DAYS + " days");
        }
        requireUser(userId);
        return usage.findByIdUserIdAndIdUsageDateBetweenOrderByIdUsageDateAscIdModelAsc(userId, from, to)
                .stream().map(UsageDayResponse::of).toList();
    }

    private void requireUser(long userId) {
        if (!users.exists(userId)) {
            throw new NotFoundException("User " + userId + " not found");
        }
    }
}
