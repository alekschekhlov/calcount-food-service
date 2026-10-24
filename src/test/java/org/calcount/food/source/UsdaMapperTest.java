package org.calcount.food.source;

import static org.assertj.core.api.Assertions.assertThat;

import org.calcount.food.domain.Language;
import org.calcount.food.domain.Source;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class UsdaMapperTest {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();

    private static final String BANANA = """
            {"fdcId":1105073,"description":"Bananas, raw","dataType":"SR Legacy","foodNutrients":[
              {"nutrientId":1003,"nutrientName":"Protein","unitName":"G","value":1.09},
              {"nutrientId":1004,"nutrientName":"Total lipid (fat)","unitName":"G","value":0.33},
              {"nutrientId":1005,"nutrientName":"Carbohydrate, by difference","unitName":"G","value":22.84},
              {"nutrientId":1008,"nutrientName":"Energy","unitName":"KCAL","value":89},
              {"nutrientId":1062,"nutrientName":"Energy","unitName":"kJ","value":371}]}""";

    @Test
    void mapsAReferenceFood() {
        var food = UsdaMapper.reference(MAPPER.readTree(BANANA)).orElseThrow();

        assertThat(food.source()).isEqualTo(Source.REFERENCE);
        assertThat(food.sourceRef()).isEqualTo("1105073");
        assertThat(food.barcode()).isNull();
        assertThat(food.canonicalName()).isEqualTo("Bananas, raw");
        assertThat(food.names()).extracting(n -> n.lang(), n -> n.name())
                .containsExactly(org.assertj.core.groups.Tuple.tuple(Language.EN, "Bananas, raw"));
        assertThat(food.per100g().kcal()).isEqualByComparingTo("89");
        assertThat(food.per100g().protein()).isEqualByComparingTo("1.1");
        assertThat(food.per100g().carbs()).isEqualByComparingTo("22.8");
    }

    @Test
    void usesTheAtwaterEnergyOfFoundationFoods() {
        var food = UsdaMapper.reference(MAPPER.readTree("""
                {"fdcId":2,"description":"Oats","foodNutrients":[
                  {"nutrientId":1003,"unitName":"G","value":13},{"nutrientId":1004,"unitName":"G","value":6.5},
                  {"nutrientId":1005,"unitName":"G","value":67},
                  {"nutrientId":2047,"nutrientName":"Energy (Atwater General Factors)","unitName":"KCAL","value":379}]}"""))
                .orElseThrow();

        assertThat(food.per100g().kcal()).isEqualByComparingTo("379");
    }

    @Test
    void fallsBackToKilojoules() {
        var food = UsdaMapper.reference(MAPPER.readTree("""
                {"fdcId":3,"description":"Thing","foodNutrients":[
                  {"nutrientId":1003,"unitName":"G","value":1},{"nutrientId":1004,"unitName":"G","value":1},
                  {"nutrientId":1005,"unitName":"G","value":1},
                  {"nutrientId":1062,"unitName":"kJ","value":418.4}]}""")).orElseThrow();

        assertThat(food.per100g().kcal()).isEqualByComparingTo("100");
    }

    @Test
    void mapsABrandedFoodWithItsBarcodeAndBrand() {
        var food = UsdaMapper.branded(MAPPER.readTree("""
                {"fdcId":999,"description":"GREEK YOGURT","brandOwner":"Chobani LLC","brandName":"CHOBANI",
                 "gtinUpc":"0012345678905","servingSize":150,"servingSizeUnit":"g","foodNutrients":[
                  {"nutrientId":1003,"unitName":"G","value":10},{"nutrientId":1004,"unitName":"G","value":0.4},
                  {"nutrientId":1005,"unitName":"G","value":3.6},{"nutrientId":1008,"unitName":"KCAL","value":59}]}"""))
                .orElseThrow();

        assertThat(food.source()).isEqualTo(Source.USDA_BRANDED);
        assertThat(food.barcode()).isEqualTo("012345678905");
        assertThat(food.brand()).isEqualTo("CHOBANI");
        assertThat(food.servingG()).isEqualByComparingTo("150");
    }

    @Test
    void aBrandedServingInMillilitresIsNotGrams() {
        var food = UsdaMapper.branded(MAPPER.readTree("""
                {"fdcId":9,"description":"JUICE","gtinUpc":"012345678905","servingSize":240,"servingSizeUnit":"ml",
                 "foodNutrients":[{"nutrientId":1003,"unitName":"G","value":0},{"nutrientId":1004,"unitName":"G","value":0},
                  {"nutrientId":1005,"unitName":"G","value":11},{"nutrientId":1008,"unitName":"KCAL","value":45}]}"""))
                .orElseThrow();

        assertThat(food.servingG()).isNull();
    }

    @Test
    void foodsWithoutCompleteNutritionAreSkipped() {
        assertThat(UsdaMapper.reference(MAPPER.readTree(
                "{\"fdcId\":4,\"description\":\"Empty\",\"foodNutrients\":[]}"))).isEmpty();
        assertThat(UsdaMapper.branded(MAPPER.readTree(
                "{\"fdcId\":5,\"description\":\"No code\",\"foodNutrients\":[]}"))).isEmpty();
    }
}
