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

@Service
class DiaryService {

    static final long MAX_RANGE_DAYS = 366;

    private final MealEntryRepository entries;
    private final UserService users;
    private final FoodSearchService foods;

    DiaryService(MealEntryRepository entries, UserService users, FoodSearchService foods) {
        this.entries = entries;
        this.users = users;
        this.foods = foods;
    }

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

    @Transactional
    EntryChangeResponse undo(long userId) {
        users.get(userId);
        MealEntry entry = entries.findFirstByUserIdAndDeletedAtIsNullOrderByIdDesc(userId)
                .orElseThrow(() -> new NotFoundException("Nothing to undo"));
        entry.softDelete();
        entries.flush();
        return new EntryChangeResponse(EntryView.of(entry), totals(userId, entry.getLocalDate()));
    }

    @Transactional(readOnly = true)
    DayResponse day(long userId, LocalDate date) {
        String timezone = users.get(userId).timezone();
        LocalDate day = date != null ? date : LocalDate.now(ZoneId.of(timezone));
        List<EntryView> list = entries.findByUserIdAndLocalDateAndDeletedAtIsNullOrderByIdAsc(userId, day)
                .stream().map(EntryView::of).toList();
        return new DayResponse(day, list, totals(userId, day));
    }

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

    private DayTotals totals(long userId, LocalDate date) {
        TotalsView t = entries.totals(userId, date);
        return new DayTotals(date, t.getEntries().intValue(), t.getKcal(), t.getProtein(), t.getFat(), t.getCarbs());
    }
}
