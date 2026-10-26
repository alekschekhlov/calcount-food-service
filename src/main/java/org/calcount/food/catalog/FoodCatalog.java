package org.calcount.food.catalog;

import java.util.List;
import java.util.Optional;
import org.calcount.food.domain.Language;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Barcode lookup in our own data and caching of foods that outside sources found. Everything
 * imported is a shared record ({@code owner_user_id} null); personal copies and recipes are never
 * created here.
 */
@Service
public class FoodCatalog {

    private final FoodRepository foods;

    FoodCatalog(FoodRepository foods) {
        this.foods = foods;
    }

    /**
     * The user's personal copy of the barcode first, else the shared record.
     *
     * @param barcode normalized barcode (8 to 14 digits)
     * @param lang language of the returned display name
     * @return the food, or empty when neither a personal nor a shared record exists
     */
    @Transactional(readOnly = true)
    public Optional<FoodCandidate> byBarcode(String barcode, long userId, Language lang) {
        return foods.findByBarcode(barcode, userId, lang.code()).stream().findFirst().map(FoodCandidate::of);
    }

    /**
     * One food by id, if the user may see it (shared, or their own). A food owned by another user
     * is reported as empty, not as forbidden, so ids of other users' foods are not revealed.
     */
    @Transactional(readOnly = true)
    public Optional<FoodCandidate> byId(long id, long userId, Language lang) {
        boolean visible = foods.findById(id)
                .filter(food -> food.getOwnerUserId() == null || food.getOwnerUserId().equals(userId)).isPresent();
        if (!visible) {
            return Optional.empty();
        }
        return foods.findByIds(List.of(id), "{" + id + "}", lang.code(), "direct").stream().findFirst()
                .map(FoodCandidate::of);
    }

    /**
     * Saves an outside food as a shared record, or finds the one already saved: the barcode or
     * (source, source_ref) is the key, so a repeat or a concurrent import is an upsert. All names
     * are added; existing ones stay (nutrients of an existing record are not overwritten).
     * The insert is {@code ON CONFLICT DO NOTHING}, so when a concurrent import wins the race the
     * id is looked up again instead of failing.
     *
     * @param matchType value for the {@code matchType} of the result ("barcode", "reference")
     * @throws IllegalStateException if the row can be neither inserted nor found
     */
    @Transactional
    public FoodCandidate importFood(FoodData data, Language lang, String matchType) {
        long id = existingId(data).or(() -> insert(data)).or(() -> existingId(data))
                .orElseThrow(() -> new IllegalStateException("Could not save food " + data.canonicalName()));
        data.names().forEach(name -> foods.addName(id, name.lang().code(), name.name()));
        return foods.findByIds(List.of(id), "{" + id + "}", lang.code(), matchType).stream().findFirst()
                .map(FoodCandidate::of).orElseThrow();
    }

    /** The same foods as {@link #importFood}, in order, for a list of results; duplicates are dropped. */
    @Transactional
    public List<FoodCandidate> importAll(List<FoodData> data, Language lang, String matchType) {
        return data.stream().map(food -> importFood(food, lang, matchType)).distinct().toList();
    }

    /** Barcode products are keyed by barcode; generic foods by (source, source_ref), then by name and brand. */
    private Optional<Long> existingId(FoodData data) {
        if (data.barcode() != null) {
            return foods.sharedIdByBarcode(data.barcode());
        }
        return foods.sharedIdByRef(data.source().wire(), data.sourceRef())
                .or(() -> foods.sharedIdByName(data.canonicalName(), data.brand()));
    }

    private Optional<Long> insert(FoodData data) {
        Nutrients n = data.per100g();
        String countries = "{" + String.join(",", data.countries()) + "}";
        return foods.insertShared(data.canonicalName(), data.brand(), data.barcode(), n.kcal(), n.protein(),
                n.fat(), n.carbs(), data.servingG(), data.source().wire(), data.sourceRef(), countries);
    }
}
