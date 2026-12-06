package io.github.psm8.archunit.cli;

import io.github.psm8.archunit.BaselineLayout;
import io.github.psm8.archunit.ConfigurationVisibility;
import io.github.psm8.archunit.DomainOrientedLayout;
import io.github.psm8.archunit.HexagonalLayout;
import io.github.psm8.archunit.RuleMode;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CliConfigurationTest {
	@Test
	void parses_versioned_hexagonal_configuration_with_replace_and_append_sections() {
		String yaml = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				hexagonal:
				  adapterMode: lax
				replace:
				  outputs: ["{base}.*.api.."]
				  domain: ["{base}.domain.."]
				  applicationPackages: ["{base}.application.."]
				  apiPackages: ["{base}.api.."]
				  infrastructurePackages: ["{base}.infrastructure.."]
				  inboundAdapterPackages: []
				  outboundAdapterPackages: []
				append:
				  mixedAdapterPackages: ["{base}.adapter.."]
				  portSignatureExceptions: ["{base}.application.port.in.LegacyUseCase"]
				""";

		HexagonalLayout layout = (HexagonalLayout) new ConfigurationParser().parse(yaml).layout();

		assertEquals(List.of("com.acme.orders.*.api.."), layout.outputs());
		assertEquals(
				List.of(
						"com.acme.orders.adapter..",
						"com.acme.orders.*.adapter..",
						"com.acme.orders.adapter.."),
				layout.mixedAdapterPackages());
		assertEquals(
				List.of("com.acme.orders.application.port.in.LegacyUseCase"),
				layout.portSignatureExceptions());
		assertEquals(List.of(), layout.inboundAdapterPackages());
		assertEquals(List.of(), layout.outboundAdapterPackages());
	}

	@Test
	void parses_shared_lib_packages_under_replace_and_append() {
		String replaced = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				replace:
				  sharedLibPackages: ["{base}.observability.."]
				""";
		String appended = """
				schemaVersion: 1
				tier: domainOriented
				basePackage: com.acme.orders
				append:
				  sharedLibPackages: ["{base}.observability.."]
				""";

		HexagonalLayout hexagonal =
				(HexagonalLayout) new ConfigurationParser().parse(replaced).layout();
		DomainOrientedLayout domainOriented =
				(DomainOrientedLayout) new ConfigurationParser().parse(appended).layout();

		assertEquals(List.of("com.acme.orders.observability.."), hexagonal.sharedLibPackages());
		assertEquals(
				List.of(
						"com.acme.orders.lib..",
						"com.acme.orders.*.lib..",
						"com.acme.orders.observability.."),
				domainOriented.sharedLibPackages());
	}

	@Test
	void bean_creation_mode_keeps_the_level_default_unless_configured() {
		String levelDefault = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				""";
		String configured = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				replace:
				  beanCreationMode: advisory
				  builderMode: fail
				append:
				  beanCreationExceptions: ["{base}.OrdersApplication"]
				  builderExceptions: ["{base}..*Builder"]
				""";

		HexagonalLayout defaults =
				(HexagonalLayout) new ConfigurationParser().parse(levelDefault).layout();
		HexagonalLayout layout =
				(HexagonalLayout) new ConfigurationParser().parse(configured).layout();

		assertEquals(RuleMode.FAIL, defaults.beanCreationMode());
		assertEquals(RuleMode.ADVISORY, defaults.builderMode());
		assertEquals(RuleMode.ADVISORY, layout.beanCreationMode());
		assertEquals(RuleMode.FAIL, layout.builderMode());
		assertEquals(List.of("com.acme.orders.OrdersApplication"), layout.beanCreationExceptions());
		assertEquals(List.of("com.acme.orders..*Builder"), layout.builderExceptions());
	}

	@Test
	void configuration_count_and_size_rules_are_configurable() {
		String defaults = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				""";
		String configured = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				replace:
				  configurationPerPackageMode: advisory
				  beanMethodLimitMode: off
				  maxBeanMethods: 10
				append:
				  configurationPerPackageExceptions: ["{base}.legacy.."]
				  beanMethodLimitExceptions: ["{base}.LegacyConfiguration"]
				""";

		HexagonalLayout defaultLayout =
				(HexagonalLayout) new ConfigurationParser().parse(defaults).layout();
		HexagonalLayout layout =
				(HexagonalLayout) new ConfigurationParser().parse(configured).layout();

		assertEquals(RuleMode.FAIL, defaultLayout.configurationPerPackageMode());
		assertEquals(RuleMode.FAIL, defaultLayout.beanMethodLimitMode());
		assertEquals(15, defaultLayout.maxBeanMethods());
		assertEquals(RuleMode.ADVISORY, layout.configurationPerPackageMode());
		assertEquals(RuleMode.OFF, layout.beanMethodLimitMode());
		assertEquals(10, layout.maxBeanMethods());
		assertEquals(List.of("com.acme.orders.legacy.."), layout.configurationPerPackageExceptions());
		assertEquals(List.of("com.acme.orders.LegacyConfiguration"), layout.beanMethodLimitExceptions());
	}

	@Test
	void rejects_invalid_configuration_count_and_size_values() {
		for (String replace : List.of(
				"configurationPerPackageMode: strict",
				"beanMethodLimitMode: sometimes",
				"maxBeanMethods: 0",
				"maxBeanMethods: \"15\"",
				"maxBeanMethods: 1.5")) {
			String yaml = """
					schemaVersion: 1
					tier: baseline
					basePackage: com.acme.orders
					replace:
					  %s
					""".formatted(replace);

			assertThrows(ConfigurationException.class,
					() -> new ConfigurationParser().parse(yaml), replace);
		}
		String appended = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				append:
				  maxBeanMethods: 10
				""";
		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(appended));
	}

	@Test
	void rejects_unknown_configuration_keys_before_layout_creation() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				replace:
				  notARealBuilderOption: ["value"]
				""";

		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(yaml));
	}

	@Test
	void configuration_visibility_defaults_to_unrestricted() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				""";

		BaselineLayout layout = (BaselineLayout) new ConfigurationParser().parse(yaml).layout();

		assertEquals(ConfigurationVisibility.UNRESTRICTED, layout.configurationVisibility());
	}

	@Test
	void parses_package_private_configuration_visibility_under_replace() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				replace:
				  configurationVisibility: packagePrivate
				""";

		BaselineLayout layout = (BaselineLayout) new ConfigurationParser().parse(yaml).layout();

		assertEquals(ConfigurationVisibility.PACKAGE_PRIVATE, layout.configurationVisibility());
	}

	@Test
	void preserves_configuration_class_allowlist_with_package_private_visibility() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				replace:
				  configurationVisibility: packagePrivate
				  publicConfigurationClasses: ["com.acme.orders.config.PublicConfiguration"]
				""";

		BaselineLayout layout = (BaselineLayout) new ConfigurationParser().parse(yaml).layout();

		assertEquals(ConfigurationVisibility.PACKAGE_PRIVATE, layout.configurationVisibility());
		assertEquals(
				List.of("com.acme.orders.config.PublicConfiguration"),
				layout.publicConfigurationClasses());
	}

	@Test
	void rejects_invalid_configuration_visibility_value() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				replace:
				  configurationVisibility: public
				""";

		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(yaml));
	}

	@Test
	void parses_switchable_rule_modes_and_exceptions() {
		String yaml = """
				schemaVersion: 1
				tier: hexagonal
				basePackage: com.acme.orders
				replace:
				  setterMode: fail
				  setterExceptions: ["{base}.legacy.."]
				  staticFieldMode: advisory
				  defaultMethodMode: off
				append:
				  setterExceptions: ["{base}.config.LegacyProperties"]
				  defaultMethodExceptions: ["{base}.domain.Pricing"]
				""";

		HexagonalLayout layout = (HexagonalLayout) new ConfigurationParser().parse(yaml).layout();

		assertEquals(RuleMode.FAIL, layout.setterMode());
		assertEquals(
				List.of("com.acme.orders.legacy..", "com.acme.orders.config.LegacyProperties"),
				layout.setterExceptions());
		assertEquals(RuleMode.ADVISORY, layout.staticFieldMode());
		assertEquals(RuleMode.OFF, layout.defaultMethodMode());
		assertEquals(List.of("com.acme.orders.domain.Pricing"), layout.defaultMethodExceptions());
	}

	@Test
	void switchable_rule_modes_use_documented_defaults() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				""";

		BaselineLayout layout = (BaselineLayout) new ConfigurationParser().parse(yaml).layout();

		assertEquals(RuleMode.ADVISORY, layout.setterMode());
		assertEquals(RuleMode.FAIL, layout.staticFieldMode());
	}

	@Test
	void rejects_invalid_or_appended_rule_modes() {
		String invalid = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				replace:
				  setterMode: warn
				""";
		String appended = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				append:
				  staticFieldMode: off
				""";
		String wrongTier = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				replace:
				  defaultMethodMode: off
				""";

		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(invalid));
		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(appended));
		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(wrongTier));
	}

	@Test
	void rejects_configuration_visibility_in_append() {
		String yaml = """
				schemaVersion: 1
				tier: baseline
				basePackage: com.acme.orders
				append:
				  configurationVisibility: packagePrivate
				""";

		assertThrows(ConfigurationException.class, () -> new ConfigurationParser().parse(yaml));
	}
}
