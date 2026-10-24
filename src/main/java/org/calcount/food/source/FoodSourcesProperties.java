package org.calcount.food.source;

import java.util.LinkedHashMap;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * The {@code food-sources} chains by country (ISO code, or {@code default}). A new country is a
 * configuration change, not a rebuild.
 */
@ConfigurationProperties("food-sources")
public class FoodSourcesProperties extends LinkedHashMap<String, SourceChain> {

    private static final SourceChain BUILT_IN_DEFAULT =
            new SourceChain(List.of("local", "off", "label-photo"), List.of("local", "usda"));

    public SourceChain chainFor(String country) {
        SourceChain chain = country == null ? null : get(country.toUpperCase(java.util.Locale.ROOT));
        if (chain == null) {
            chain = get("default");
        }
        return chain != null ? chain : BUILT_IN_DEFAULT;
    }
}
