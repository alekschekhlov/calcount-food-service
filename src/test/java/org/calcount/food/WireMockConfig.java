package org.calcount.food;

import com.github.tomakehurst.wiremock.WireMockServer;
import com.github.tomakehurst.wiremock.core.WireMockConfiguration;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;

/** One WireMock server stands in for Open Food Facts and USDA; no test reaches the real network. */
@TestConfiguration(proxyBeanMethods = false)
public class WireMockConfig {

    @Bean(destroyMethod = "stop")
    WireMockServer wireMockServer() {
        WireMockServer server = new WireMockServer(WireMockConfiguration.options().dynamicPort());
        server.start();
        return server;
    }

    @Bean
    DynamicPropertyRegistrar externalApis(WireMockServer server) {
        return registry -> {
            registry.add("food.clients.off.base-url", server::baseUrl);
            registry.add("food.clients.usda.base-url", server::baseUrl);
            registry.add("food.clients.usda.api-key", () -> "test-key");
        };
    }
}
