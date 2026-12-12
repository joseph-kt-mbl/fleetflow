package com.fleetflow.common;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;

class ClientIpResolverConfigurationTest {

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(TestConfig.class);

    @Configuration
    @EnableConfigurationProperties(ClientIpProperties.class)
    @Import({DirectClientIpResolver.class, TrustedProxyClientIpResolver.class})
    static class TestConfig {
    }

    @Test
    void selectsDirectResolverByDefault() {
        contextRunner.run(context -> {
            assertEquals(1, context.getBeansOfType(ClientIpResolver.class).size());
            assertTrue(context.getBean(ClientIpResolver.class) instanceof DirectClientIpResolver);
        });
    }

    @Test
    void selectsDirectResolverWhenConfigured() {
        contextRunner
                .withPropertyValues("fleetflow.rate-limit.client-ip.strategy=direct")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(ClientIpResolver.class).size());
                    assertTrue(context.getBean(ClientIpResolver.class) instanceof DirectClientIpResolver);
                });
    }

    @Test
    void selectsTrustedProxyResolverWhenConfigured() {
        contextRunner
                .withPropertyValues(
                        "fleetflow.rate-limit.client-ip.strategy=trusted-proxy",
                        "fleetflow.rate-limit.client-ip.trusted-proxies[0]=10.0.0.1")
                .run(context -> {
                    assertEquals(1, context.getBeansOfType(ClientIpResolver.class).size());
                    assertTrue(context.getBean(ClientIpResolver.class) instanceof TrustedProxyClientIpResolver);
                });
    }

    @Test
    void trustedProxyStrategyFailsWithoutTrustedProxyConfig() {
        contextRunner
                .withPropertyValues("fleetflow.rate-limit.client-ip.strategy=trusted-proxy")
                .run(context -> assertNotNull(context.getStartupFailure()));
    }
}
