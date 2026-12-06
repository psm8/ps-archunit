package io.github.psm8.archunit.fixtures.switchable.configuration.nested.app;

import org.springframework.context.annotation.Configuration;

@Configuration(proxyBeanMethods = false)
class OrdersConfiguration {
	@Configuration(proxyBeanMethods = false)
	static class OrdersWebConfiguration {
	}

	@Configuration(proxyBeanMethods = false)
	static class OrdersMessagingConfiguration {
	}
}
