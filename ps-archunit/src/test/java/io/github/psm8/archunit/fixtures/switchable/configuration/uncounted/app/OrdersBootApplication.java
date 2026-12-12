package io.github.psm8.archunit.fixtures.switchable.configuration.uncounted.app;

import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
@SpringBootApplication
class OrdersBootApplication {
}
