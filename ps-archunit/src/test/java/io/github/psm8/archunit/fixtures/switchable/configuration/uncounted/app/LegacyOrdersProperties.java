package io.github.psm8.archunit.fixtures.switchable.configuration.uncounted.app;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@ConfigurationProperties("legacy-orders")
class LegacyOrdersProperties {
}
