package org.calcount.food.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;

class CountryTagsTest {

    @Test
    void mapsOpenFoodFactsTagsToIsoCodes() {
        assertThat(CountryTags.toIso(List.of("en:spain", "en:portugal", "en:russia", "en:united-states")))
                .containsExactly("ES", "PT", "RU", "US");
    }

    @Test
    void knowsTheNamesJavaSpellsDifferently() {
        assertThat(CountryTags.toIso(List.of("en:turkey", "en:czech-republic", "en:ivory-coast")))
                .containsExactly("TR", "CZ", "CI");
    }

    @Test
    void skipsUnknownAndNonEnglishTagsAndDuplicates() {
        assertThat(CountryTags.toIso(List.of("en:atlantis", "fr:espagne", "en:spain", "en:spain", "en:world")))
                .containsExactly("ES");
    }
}
