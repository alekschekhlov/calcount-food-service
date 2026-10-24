package org.calcount.food.source;

import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlPathEqualTo;

import com.github.tomakehurst.wiremock.WireMockServer;

/** Canned Open Food Facts and USDA responses. */
final class SourceTestSupport {

    static final String YOGURT = """
            {"code":"8410000000000","status":1,"product":{
              "code":"8410000000000","lang":"es","product_name":"Yogur natural",
              "product_name_es":"Yogur natural","product_name_en":"Natural yogurt",
              "brands":"Hacendado","serving_quantity":"125","countries_tags":["en:spain","en:portugal"],
              "nutriments":{"energy-kcal_100g":61,"proteins_100g":3.5,"fat_100g":3.3,"carbohydrates_100g":4.7}}}""";

    private SourceTestSupport() {}

    static void off(WireMockServer server, String code, String json) {
        server.stubFor(get(urlPathEqualTo("/api/v2/product/" + code + ".json")).willReturn(okJson(json)));
    }

    static String usdaFood(String type, long fdcId, String description, String gtin, double kcal) {
        return """
                {"fdcId":%d,"description":"%s","dataType":"%s"%s,"foodNutrients":[
                  {"nutrientId":1003,"unitName":"G","value":1.1},{"nutrientId":1004,"unitName":"G","value":0.3},
                  {"nutrientId":1005,"unitName":"G","value":22.8},{"nutrientId":1008,"unitName":"KCAL","value":%s}]}"""
                .formatted(fdcId, description, type,
                        gtin == null ? "" : ",\"gtinUpc\":\"" + gtin + "\",\"brandOwner\":\"Chobani LLC\"", kcal);
    }

    static void usda(WireMockServer server, String... foods) {
        server.stubFor(get(urlPathEqualTo("/fdc/v1/foods/search"))
                .willReturn(okJson("{\"foods\":[" + String.join(",", foods) + "]}")));
    }
}
