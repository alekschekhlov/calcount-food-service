package org.calcount.food.diary;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.calcount.food.catalog.FoodSearchService;
import org.calcount.food.domain.MealEntry;
import org.calcount.food.user.UserService;
import org.calcount.food.web.InvalidRequestException;
import org.calcount.food.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Diary entries and day totals. Entries are snapshots of nutrients and are soft-deleted
 * ({@code deleted_at}), never removed. Days are {@code local_date}s in the user's time zone.
 * Callers wrap writes in {@code IdempotentExecutor}; the methods here are transactional on their own.
 */
@Service
class DiaryService {

    /** Longest allowed {@code from}..{@code to} span of a range query, in days. */
    static final long MAX_RANGE_DAYS = 366;

    private final MealEntryRepository entries;
    private final UserService users;
    private final FoodSearchService foods;

    DiaryService(MealEntryRepository entries, UserService users, FoodSearchService foods) {
        this.entries = entries;
        this.users = users;
        this.foods = foods;
    }

    /**
     * Logs a batch of items of one message. Re-sending the same (requestId, itemIndex) returns the
     * existing entry ids and inserts nothing; the nutrients of an item that already exists are
     * not updated. {@code local_date} is today in the user's time zone, set by the database.
     *
     * @return the entry id per itemIndex and the totals of the day of the first entry
     * @throws NotFoundException (404) if the user or a referenced food is missing or not visible
     * @throws InvalidRequestException (400) on a duplicate itemIndex within the batch
     */
    @Transactional
    EntriesResponse record(EntriesRequest request) {
        long userId = request.userId();
        users.get(userId);
        Set<Integer> indexes = new HashSet<>();
        for (EntryItem item : request.items()) {
            if (!indexes.add(item.itemIndex())) {
                throw new InvalidRequestException("Duplicate itemIndex " + item.itemIndex());
            }
        }
        foods.requireVisible(request.items().stream().map(EntryItem::foodId).filter(Objects::nonNull).toList(), userId);

        List<EntriesResponse.EntryRef> refs = request.items().stream().map(item -> {
            Long id = entries.insert(userId, item.foodId(), request.requestId(), item.itemIndex(), item.rawText(),
                    item.displayName(), item.grams(), item.pieces(), item.kcal(), item.protein(), item.fat(),
                    item.carbs(), item.source().wire());
            return new EntriesResponse.EntryRef(item.itemIndex(), id);
        }).toList();

        LocalDate date = entries.findById(refs.get(0).entryId()).orElseThrow().getLocalDate();
        return new EntriesResponse(refs, totals(userId, date));
    }

    /**
     * Sets a new weight; nutrients are rescaled proportionally and a piece count is dropped. The
     * absolute weight makes a repeat harmless.
     *
     * @throws NotFoundException (404) if the entry does not exist, is deleted, or is not the user's
     */
    @Transactional
    EntryChangeResponse edit(long entryId, EditRequest request) {
        MealEntry entry = entries.findByIdAndUserIdAndDeletedAtIsNull(entryId, request.userId())
                .orElseThrow(() -> new NotFoundException("Entry " + entryId + " not found"));
        entry.rescaleTo(request.grams());
        entries.flush();
        return new EntryChangeResponse(EntryView.of(entry), totals(entry.getUserId(), entry.getLocalDate()));
    }

    /** Idempotent by method: a repeat, or an entry that is gone or not the caller's, changes nothing. */
    @Transactional
    void delete(long entryId, long userId) {
        entries.findByIdAndUserIdAndDeletedAtIsNull(entryId, userId).ifPresent(MealEntry::softDelete);
    }

    /**
     * Soft-deletes the user's latest live entry (highest id).
     *
     * @throws NotFoundException (404) if the user does not exist or has nothing to undo
     */
    @Transactional
    EntryChangeResponse undo(long userId) {
        users.get(userId);
        MealEntry entry = entries.findFirstByUserIdAndDeletedAtIsNullOrderByIdDesc(userId)
                .orElseThrow(() -> new NotFoundException("Nothing to undo"));
        entry.softDelete();
        entries.flush();
        return new EntryChangeResponse(EntryView.of(entry), totals(userId, entry.getLocalDate()));
    }

    /**
     * Live entries and totals of one day.
     *
     * @param date the day, or null for today in the user's time zone
     * @throws NotFoundException (404) if the user does not exist
     */
    @Transactional(readOnly = true)
    DayResponse day(long userId, LocalDate date) {
        String timezone = users.get(userId).timezone();
        LocalDate day = date != null ? date : LocalDate.now(ZoneId.of(timezone));
        List<EntryView> list = entries.findByUserIdAndLocalDateAndDeletedAtIsNullOrderByIdAsc(userId, day)
                .stream().map(EntryView::of).toList();
        return new DayResponse(day, list, totals(userId, day));
    }

    /**
     * Daily totals from {@code from} to {@code to} inclusive, one element per day with zeros for
     * empty days.
     *
     * @throws InvalidRequestException (400) if {@code from} is after {@code to} or the span exceeds {@link #MAX_RANGE_DAYS}
     * @throws NotFoundException (404) if the user does not exist
     */
    @Transactional(readOnly = true)
    List<DayTotals> range(long userId, LocalDate from, LocalDate to) {
        if (from.isAfter(to)) {
            throw new InvalidRequestException("'from' must not be after 'to'");
        }
        if (ChronoUnit.DAYS.between(from, to) > MAX_RANGE_DAYS) {
            throw new InvalidRequestException("The range is longer than " + MAX_RANGE_DAYS + " days");
        }
        users.get(userId);
        return entries.rangeTotals(userId, from, to).stream()
                .map(v -> new DayTotals(LocalDate.parse(v.getDate()), v.getEntries().intValue(), v.getKcal(),
                        v.getProtein(), v.getFat(), v.getCarbs()))
                .toList();
    }

    /** Sums of live entries of one day; zeros when there are none. */
    private DayTotals totals(long userId, LocalDate date) {
        TotalsView t = entries.totals(userId, date);
        return new DayTotals(date, t.getEntries().intValue(), t.getKcal(), t.getProtein(), t.getFat(), t.getCarbs());
    }
}
