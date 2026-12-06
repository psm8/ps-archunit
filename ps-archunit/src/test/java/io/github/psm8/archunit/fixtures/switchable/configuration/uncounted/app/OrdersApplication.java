package io.github.psm8.archunit.fixtures.switchable.configuration.uncounted.app;

import org.springframework.boot.SpringBootConfiguration;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@SpringBootConfiguration
class OrdersApplication {
}
