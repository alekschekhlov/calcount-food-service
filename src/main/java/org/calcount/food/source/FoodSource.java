package org.calcount.food.source;

import java.util.List;
import java.util.Optional;
import org.calcount.food.catalog.FoodData;

/**
 * One outside place to find foods. A source that does not support an operation returns empty.
 * It throws {@link SourceUnavailableException} when it cannot answer, which is different from
 * "not found". The built-in {@code local} source (our own foods) is handled by the router.
 */
interface FoodSource {

    /** The id used in the {@code food-sources} chains: off, usda, usda-branded, label-photo. */
    String id();

    Optional<FoodData> byBarcode(String code, UserLocale locale);

    List<FoodData> search(String query, UserLocale locale);
}
