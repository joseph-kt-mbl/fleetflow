package com.fleetflow.common;

import java.util.ArrayList;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "fleetflow.rate-limit.client-ip")
public record ClientIpProperties(String strategy, List<String> trustedProxies) {

    public ClientIpProperties {
        strategy = (strategy == null || strategy.isBlank()) ? "direct" : strategy.trim().toLowerCase();
        trustedProxies = trustedProxies == null ? List.of() : List.copyOf(trustedProxies);
    }

    public boolean isDirect() {
        return "direct".equals(strategy);
    }

    public boolean isTrustedProxy() {
        return "trusted-proxy".equals(strategy);
    }
}
