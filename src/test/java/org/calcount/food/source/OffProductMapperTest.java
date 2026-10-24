package org.calcount.food.source;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import java.util.stream.Collectors;
import org.calcount.food.domain.Language;
import org.calcount.food.domain.Source;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class OffProductMapperTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private static final UserLocale ES = new UserLocale("ES", "es");

    private java.util.Optional<org.calcount.food.catalog.FoodData> map(String json) {
        return OffProductMapper.map(MAPPER.readTree(json), "8410000000000", ES);
    }

    private static final String FULL = """
            {"code":"8410000000000","status":1,"product":{
              "code":"8410000000000","lang":"es","product_name":"Yogur natural",
              "product_name_es":"Yogur natural","product_name_en":"Natural yogurt","product_name_ru":"",
              "brands":"Hacendado, Mercadona","serving_quantity":"125",
              "countries_tags":["en:spain","en:portugal"],
              "nutriments":{"energy-kcal_100g":61.4,"proteins_100g":"3.5","fat_100g":3.25,"carbohydrates_100g":4.7}}}""";

    @Test
    void mapsAProductWithLocalizedNames() {
        var food = map(FULL).orElseThrow();

        assertThat(food.source()).isEqualTo(Source.OFF);
        assertThat(food.sourceRef()).isEqualTo("8410000000000");
        assertThat(food.barcode()).isEqualTo("8410000000000");
        assertThat(food.canonicalName()).isEqualTo("Natural yogurt");
        assertThat(food.brand()).isEqualTo("Hacendado");
        Map<Language, String> names = food.names().stream()
                .collect(Collectors.toMap(n -> n.lang(), n -> n.name()));
        assertThat(names).containsEntry(Language.ES, "Yogur natural").containsEntry(Language.EN, "Natural yogurt")
                .doesNotContainKey(Language.RU);
        assertThat(food.per100g().kcal()).isEqualByComparingTo("61.4");
        assertThat(food.per100g().protein()).isEqualByComparingTo("3.5");
        assertThat(food.per100g().fat()).isEqualByComparingTo("3.3");
        assertThat(food.servingG()).isEqualByComparingTo("125");
        assertThat(food.countries()).containsExactly("ES", "PT");
    }

    @Test
    void convertsKilojoulesWhenThereAreNoKilocalories() {
        var food = map("""
                {"status":1,"product":{"product_name":"Cookie","lang":"en",
                 "nutriments":{"energy_100g":1500,"proteins_100g":6,"fat_100g":20,"carbohydrates_100g":65}}}""")
                .orElseThrow();

        assertThat(food.per100g().kcal()).isEqualByComparingTo("358.5");
    }

    @Test
    void filesAnUnlocalizedNameUnderTheProductsOwnLanguage() {
        var food = map("""
                {"status":1,"product":{"product_name":"Pâtes","lang":"fr",
                 "nutriments":{"energy-kcal_100g":350,"proteins_100g":12,"fat_100g":1.5,"carbohydrates_100g":70}}}""")
                .orElseThrow();

        // French is not a supported language: the name goes under the user's language.
        assertThat(food.canonicalName()).isEqualTo("Pâtes");
        assertThat(food.names()).extracting(n -> n.lang()).containsExactly(Language.ES);
    }

    @Test
    void aMissingProductIsEmpty() {
        assertThat(map("{\"status\":0,\"status_verbose\":\"product not found\"}")).isEmpty();
    }

    @Test
    void incompleteOrImplausibleNutritionIsNotUsed() {
        assertThat(map("""
                {"status":1,"product":{"product_name":"X","lang":"en","nutriments":{"proteins_100g":1}}}"""))
                .as("no energy").isEmpty();
        assertThat(map("""
                {"status":1,"product":{"product_name":"X","lang":"en",
                 "nutriments":{"energy-kcal_100g":100,"proteins_100g":60,"fat_100g":40,"carbohydrates_100g":30}}}"""))
                .as("per serving, not per 100 g").isEmpty();
        assertThat(map("""
                {"status":1,"product":{"lang":"en",
                 "nutriments":{"energy-kcal_100g":100,"proteins_100g":1,"fat_100g":1,"carbohydrates_100g":1}}}"""))
                .as("no name").isEmpty();
    }
}
