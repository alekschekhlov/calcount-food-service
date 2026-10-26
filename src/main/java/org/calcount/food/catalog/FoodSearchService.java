package org.calcount.food.catalog;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.calcount.food.domain.Food;
import org.calcount.food.domain.Language;
import org.calcount.food.user.UserService;
import org.calcount.food.web.InvalidRequestException;
import org.calcount.food.web.NotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * The search cascade over our own data (spec: Search cascade). Whether a candidate fits (boiled
 * versus dry buckwheat) is Claude's call; this service only ranks.
 */
@Service
public class FoodSearchService {

    /** Below this many hits the next, fuzzier step runs. */
    static final int ENOUGH_HITS = 3;

    /** No user has this id: only shared foods are visible. */
    private static final long NO_USER = -1L;

    private final FoodRepository foods;
    private final UserService users;

    FoodSearchService(FoodRepository foods, UserService users) {
        this.foods = foods;
        this.users = users;
    }

    /**
     * Search cascade: the user's alias (one hit ends the search), else full text in the user's
     * language, English full text when fewer than {@value #ENOUGH_HITS} found, then trigrams.
     *
     * @param country the user's ISO country for the ranking boost, may be null
     * @return up to {@code limit} candidates, best first; empty when nothing matches
     * @throws NotFoundException if the user does not exist
     */
    @Transactional(readOnly = true)
    public List<FoodCandidate> search(String query, long userId, Language lang, String country, int limit) {
        users.languageOf(userId);
        String q = query.trim();

        var alias = foods.findByAlias(q, userId, lang.code());
        if (!alias.isEmpty()) {
            return List.of(FoodCandidate.of(alias.get(0)));
        }

        return cascade(q, userId, lang, country, limit).stream().map(FoodCandidate::of).toList();
    }

    /** Full-text then trigram search over the English names of shared foods only (no user, no aliases). */
    @Transactional(readOnly = true)
    public List<FoodCandidate> searchShared(String query, int limit) {
        return cascade(query.trim(), NO_USER, Language.EN, null, limit).stream().map(FoodCandidate::of).toList();
    }

    /** Steps 2 and 3 of the cascade (full text, English full text, trigrams), merged by food id and ranked. */
    private List<FoodCandidateView> cascade(String q, long userId, Language lang, String country, int limit) {
        Map<Long, FoodCandidateView> found = new LinkedHashMap<>();
        addAll(found, foods.fullText(q, userId, lang.code(), lang.code(), lang.textSearchConfig(), country, limit));
        if (found.size() < ENOUGH_HITS && lang != Language.EN) {
            addAll(found, foods.fullText(q, userId, lang.code(), "en", Language.EN.textSearchConfig(), country, limit));
        }
        if (found.size() < ENOUGH_HITS) {
            addAll(found, foods.trigram(q, userId, lang.code(), limit));
        }

        // Full-text hits before trigram hits: their scores are on different scales and a fuzzy
        // match must not outrank a real one. Within a step, by score.
        return found.values().stream()
                .sorted(Comparator.comparingInt((FoodCandidateView v) -> tier(v)).thenComparing(
                        Comparator.comparingDouble((FoodCandidateView v) -> v.getScore()).reversed()))
                .limit(limit)
                .toList();
    }

    /**
     * The user's recent foods, newest first, named in the user's language.
     *
     * @throws NotFoundException if the user does not exist
     */
    @Transactional(readOnly = true)
    public List<FoodCandidate> recent(long userId, int limit) {
        Language lang = users.languageOf(userId);
        return foods.recent(userId, lang.code(), limit).stream().map(FoodCandidate::of).toList();
    }

    /**
     * Upserts an alias; a personal food gets a personal alias, a shared food a shared one.
     *
     * @throws NotFoundException if the user does not exist or the food is missing or another user's
     * @throws InvalidRequestException (400) if the normalized alias has no letter or digit
     */
    @Transactional
    public AliasResponse addAlias(AliasRequest request) {
        users.languageOf(request.userId());
        Food food = foods.findById(request.foodId())
                .filter(f -> f.getOwnerUserId() == null || f.getOwnerUserId().equals(request.userId()))
                .orElseThrow(() -> new NotFoundException("Food " + request.foodId() + " not found"));
        String normalized = foods.normalize(request.alias());
        if (normalized == null || normalized.codePoints().noneMatch(Character::isLetterOrDigit)) {
            throw new InvalidRequestException("The alias must contain a letter or a digit");
        }
        AliasView stored = foods.upsertAlias(request.alias(), food.getId(), food.getOwnerUserId());
        return new AliasResponse(stored.getAlias(), stored.getFoodId(), stored.getHits());
    }

    /**
     * Checks that every food exists and is shared or owned by the user.
     *
     * @throws NotFoundException (404) otherwise; one message for both cases, so foreign ids are not revealed
     */
    @Transactional(readOnly = true)
    public void requireVisible(java.util.Collection<Long> foodIds, long userId) {
        List<Food> found = foods.findAllById(foodIds);
        boolean allVisible = found.stream()
                .allMatch(f -> f.getOwnerUserId() == null || f.getOwnerUserId().equals(userId));
        if (!allVisible || found.size() != foodIds.stream().distinct().count()) {
            throw new NotFoundException("Some foods were not found");
        }
    }

    private static void addAll(Map<Long, FoodCandidateView> found, List<FoodCandidateView> views) {
        views.forEach(view -> found.putIfAbsent(view.getId(), view));
    }

    private static int tier(FoodCandidateView view) {
        return "fts".equals(view.getMatchType()) ? 0 : 1;
    }
}
