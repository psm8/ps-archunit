package io.github.psm8.archunit.fixtures.switchable.configuration.uncounted.app;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("orders")
record OrdersProperties(String region) {
}
