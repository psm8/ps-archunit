package io.github.psm8.archunit.fixtures.switchable.configuration.uncounted.app;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@AutoConfiguration
class OrdersAutoConfiguration {
}
