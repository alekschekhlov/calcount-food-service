package org.calcount.food.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.calcount.food.IntegrationTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@IntegrationTest
class SourceChainsTest {

    @Autowired
    FoodSourcesProperties chains;

    @Test
    void theConfiguredChainsAreBoundPerCountry() {
        assertThat(chains.chainFor("US").barcode()).containsExactly("local", "off", "usda-branded", "label-photo");
        assertThat(chains.chainFor("ES").barcode()).containsExactly("local", "off", "label-photo");
        assertThat(chains.chainFor("ES").reference()).containsExactly("local", "aesan-import", "usda");
        assertThat(chains.chainFor("RU").reference()).containsExactly("local", "usda");
    }

    @Test
    void anUnlistedOrMissingCountryUsesTheDefaultChain() {
        assertThat(chains.chainFor("JP")).isEqualTo(chains.chainFor(null)).isEqualTo(chains.get("default"));
        assertThat(chains.chainFor("es")).isEqualTo(chains.chainFor("ES"));
    }

    @Test
    void anUnquotedOffInYamlStillMeansOpenFoodFacts() {
        // YAML 1.1 turns an unquoted `off` into the boolean false, which then arrives as "false".
        var chain = new SourceChain(List.of("local", "false", "label-photo"), List.of("local", "usda"));

        assertThat(chain.barcode()).containsExactly("local", "off", "label-photo");
        assertThat(chain.reference()).containsExactly("local", "usda");
    }
}
