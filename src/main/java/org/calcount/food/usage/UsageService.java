package org.calcount.food.usage;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.calcount.food.user.UserService;
import org.calcount.food.web.InvalidRequestException;
import org.calcount.food.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class UsageService {

    static final long MAX_RANGE_DAYS = 366;

    private final LlmUsageRepository usage;
    private final UserService users;

    UsageService(LlmUsageRepository usage, UserService users) {
        this.usage = usage;
        this.users = users;
    }

    @Transactional
    void add(long userId, UsageRequest request) {
        requireUser(userId);
        usage.add(userId, request.date(), request.model(), request.inputTokens(), request.outputTokens(),
                request.cacheReadTokens(), request.cacheWriteTokens());
    }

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
