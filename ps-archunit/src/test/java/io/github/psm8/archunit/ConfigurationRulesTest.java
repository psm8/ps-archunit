package io.github.psm8.archunit;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.ArchRule;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.psm8.archunit.BaselineArchitectureRules.baseline;
import static io.github.psm8.archunit.BaselineArchitectureRules.baselineAdvisories;
import static io.github.psm8.archunit.DomainOrientedArchitectureRules.domainOriented;
import static io.github.psm8.archunit.HexagonalArchitectureRules.hexagonal;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ConfigurationRulesTest {
	private static final String FIXTURES = "io.github.psm8.archunit.fixtures.switchable.configuration";
	private static final String CROWDED = FIXTURES + ".crowded";
	private static final String SPLIT = FIXTURES + ".split";
	private static final String NESTED = FIXTURES + ".nested";
	private static final String UNCOUNTED = FIXTURES + ".uncounted";
	private static final String BEAN_LIMIT = "io.github.psm8.archunit.fixtures.switchable.beanlimit";
	private static final String NESTED_BEANS = BEAN_LIMIT + ".nested";
	private static final String AT_LIMIT = BEAN_LIMIT + ".atlimit";
	private static final String ELEVEN = BEAN_LIMIT + ".eleven";
	private static final String PLAIN_BEANS = BEAN_LIMIT + ".plain";

	@Test
	void configuration_per_package_fails_by_default_at_every_level() {
		assertEquals(RuleMode.FAIL, BaselineLayout.of("com.acme").configurationPerPackageMode());
		assertEquals(RuleMode.FAIL, DomainOrientedLayout.of("com.acme").configurationPerPackageMode());
		assertEquals(RuleMode.FAIL, HexagonalLayout.of("com.acme").configurationPerPackageMode());

		assertTrue(failure(baseline(CROWDED), CROWDED).contains("OrdersConfiguration shares package"));
		assertTrue(failure(domainOriented(DomainOrientedLayout.builder(CROWDED)
				.infrastructurePackages("{base}..")
				.build()), CROWDED).contains("OrdersConfiguration shares package"));
		assertTrue(failure(hexagonal(HexagonalLayout.builder(CROWDED)
				.infrastructurePackages("{base}..")
				.build()), CROWDED).contains("OrdersConfiguration shares package"));
	}

	@Test
	void each_configuration_in_a_crowded_package_is_reported_on_its_own() {
		String message = failure(baseline(CROWDED), CROWDED);

		assertTrue(message.contains(CROWDED + ".app.OrdersConfiguration shares package "
				+ CROWDED + ".app with other @Configuration classes; keep one top-level"
				+ " @Configuration per package by splitting the package, merging the"
				+ " configurations, or @Import-ing a plain class. Nesting does not help:"
				+ " a nested configuration found by scanning ignores its outer class's"
				+ " conditions"), message);
		assertTrue(message.contains(CROWDED + ".app.PaymentsConfiguration shares package "
				+ CROWDED + ".app"), message);
	}

	@Test
	void subpackages_are_separate_packages() {
		assertDoesNotThrow(() -> baseline(SPLIT).check(imported(SPLIT)));
	}

	@Test
	void nested_configurations_are_not_counted() {
		assertDoesNotThrow(() -> baseline(NESTED).check(imported(NESTED)));
	}

	@Test
	void boot_auto_test_configurations_and_properties_are_not_counted() {
		assertDoesNotThrow(() -> baseline(UNCOUNTED).check(imported(UNCOUNTED)));
	}

	@Test
	void an_excepted_configuration_is_not_counted() {
		BaselineLayout layout = BaselineLayout.builder(CROWDED)
				.configurationPerPackageExceptions("{base}.app.PaymentsConfiguration")
				.build();

		assertDoesNotThrow(() -> baseline(layout).check(imported(CROWDED)));
	}

	@Test
	void an_excepted_package_is_not_counted() {
		BaselineLayout layout = BaselineLayout.builder(CROWDED)
				.configurationPerPackageExceptions("{base}.app..")
				.build();

		assertDoesNotThrow(() -> baseline(layout).check(imported(CROWDED)));
	}

	@Test
	void configuration_per_package_advisory_mode_moves_findings_to_advisories() {
		BaselineLayout layout = BaselineLayout.builder(CROWDED)
				.configurationPerPackageMode(RuleMode.ADVISORY)
				.build();

		assertDoesNotThrow(() -> baseline(layout).check(imported(CROWDED)));
		assertTrue(failure(baselineAdvisories(layout), CROWDED)
				.contains("OrdersConfiguration shares package"));
	}

	@Test
	void configuration_per_package_off_mode_reports_nothing() {
		BaselineLayout layout = BaselineLayout.builder(CROWDED)
				.configurationPerPackageMode(RuleMode.OFF)
				.build();

		assertDoesNotThrow(() -> baseline(layout).check(imported(CROWDED)));
		assertDoesNotThrow(() -> baselineAdvisories(layout).check(imported(CROWDED)));
	}

	@Test
	void configuration_per_package_settings_survive_level_promotion() {
		BaselineLayout baseline = BaselineLayout.builder("com.acme")
				.configurationPerPackageMode(RuleMode.ADVISORY)
				.configurationPerPackageExceptions("{base}.app.Legacy")
				.build();

		HexagonalLayout hexagonal = HexagonalLayout.of(DomainOrientedLayout.of(baseline));

		assertEquals(RuleMode.ADVISORY, hexagonal.configurationPerPackageMode());
		assertEquals(List.of("com.acme.app.Legacy"),
				hexagonal.configurationPerPackageExceptions());
		assertEquals(RuleMode.ADVISORY,
				hexagonal.toBuilder().build().configurationPerPackageMode());
		assertEquals(RuleMode.OFF, HexagonalLayout.builder("com.acme")
				.configurationPerPackageMode(RuleMode.OFF)
				.build()
				.configurationPerPackageMode());
	}

	@Test
	void configuration_per_package_message_names_no_siblings() {
		String message = failure(baseline(CROWDED), CROWDED);
		String ordersLine = message.lines()
				.filter(line -> line.contains("OrdersConfiguration shares package"))
				.findFirst()
				.orElseThrow();

		assertFalse(ordersLine.contains("PaymentsConfiguration"), ordersLine);
	}

	@Test
	void bean_method_limit_fails_by_default_at_every_level_with_a_limit_of_15() {
		assertEquals(RuleMode.FAIL, BaselineLayout.of("com.acme").beanMethodLimitMode());
		assertEquals(RuleMode.FAIL, DomainOrientedLayout.of("com.acme").beanMethodLimitMode());
		assertEquals(RuleMode.FAIL, HexagonalLayout.of("com.acme").beanMethodLimitMode());
		assertEquals(15, BaselineLayout.of("com.acme").maxBeanMethods());

		assertTrue(failure(domainOriented(DomainOrientedLayout.builder(NESTED_BEANS)
				.infrastructurePackages("{base}..")
				.build()), NESTED_BEANS).contains("NestedConfiguration declares 20"));
		assertTrue(failure(hexagonal(HexagonalLayout.builder(NESTED_BEANS)
				.infrastructurePackages("{base}..")
				.build()), NESTED_BEANS).contains("NestedConfiguration declares 20"));
	}

	@Test
	void bean_methods_of_nested_classes_count_towards_their_top_level_class() {
		String message = failure(baseline(NESTED_BEANS), NESTED_BEANS);

		assertTrue(message.contains(NESTED_BEANS + ".app.NestedConfiguration declares 20 @Bean"
				+ " methods with its nested classes, more than the configured limit; split its"
				+ " @Bean methods across smaller classes"), message);
		assertFalse(message.contains("Part1 declares"), message);
	}

	@Test
	void a_configuration_at_the_limit_passes() {
		assertDoesNotThrow(() -> baseline(AT_LIMIT).check(imported(AT_LIMIT)));
	}

	@Test
	void the_limit_is_configurable() {
		BaselineLayout layout = BaselineLayout.builder(ELEVEN)
				.maxBeanMethods(10)
				.build();

		assertDoesNotThrow(() -> baseline(ELEVEN).check(imported(ELEVEN)));
		assertTrue(failure(baseline(layout), ELEVEN).contains(ELEVEN
				+ ".app.ElevenConfiguration declares 11 @Bean methods with its nested classes,"
				+ " more than the configured limit"));
	}

	@Test
	void a_limit_below_one_is_rejected() {
		assertThrows(IllegalArgumentException.class,
				() -> BaselineLayout.builder("com.acme").maxBeanMethods(0));
		assertThrows(IllegalArgumentException.class,
				() -> HexagonalLayout.builder("com.acme").maxBeanMethods(-1));
	}

	@Test
	void classes_without_a_configuration_annotation_are_checked_too() {
		assertTrue(failure(baseline(PLAIN_BEANS), PLAIN_BEANS)
				.contains("PlainBeans declares 16 @Bean methods"));
	}

	@Test
	void an_exception_on_the_top_level_class_covers_its_nested_classes() {
		BaselineLayout layout = BaselineLayout.builder(NESTED_BEANS)
				.beanMethodLimitExceptions("{base}.app.NestedConfiguration")
				.build();

		assertDoesNotThrow(() -> baseline(layout).check(imported(NESTED_BEANS)));
	}

	@Test
	void an_exception_on_a_nested_class_does_not_lower_the_total() {
		BaselineLayout layout = BaselineLayout.builder(NESTED_BEANS)
				.beanMethodLimitExceptions("{base}.app.NestedConfiguration$Part1")
				.build();

		assertTrue(failure(baseline(layout), NESTED_BEANS)
				.contains("NestedConfiguration declares 20"));
	}

	@Test
	void bean_method_limit_advisory_and_off_modes() {
		BaselineLayout advisory = BaselineLayout.builder(NESTED_BEANS)
				.beanMethodLimitMode(RuleMode.ADVISORY)
				.build();
		BaselineLayout off = BaselineLayout.builder(NESTED_BEANS)
				.beanMethodLimitMode(RuleMode.OFF)
				.build();

		assertDoesNotThrow(() -> baseline(advisory).check(imported(NESTED_BEANS)));
		assertTrue(failure(baselineAdvisories(advisory), NESTED_BEANS)
				.contains("NestedConfiguration declares 20"));
		assertDoesNotThrow(() -> baseline(off).check(imported(NESTED_BEANS)));
		assertDoesNotThrow(() -> baselineAdvisories(off).check(imported(NESTED_BEANS)));
	}

	@Test
	void bean_method_limit_settings_survive_level_promotion() {
		BaselineLayout baseline = BaselineLayout.builder("com.acme")
				.beanMethodLimitMode(RuleMode.ADVISORY)
				.beanMethodLimitExceptions("{base}.app.Legacy")
				.maxBeanMethods(10)
				.build();

		HexagonalLayout hexagonal = HexagonalLayout.of(DomainOrientedLayout.of(baseline));

		assertEquals(RuleMode.ADVISORY, hexagonal.beanMethodLimitMode());
		assertEquals(List.of("com.acme.app.Legacy"), hexagonal.beanMethodLimitExceptions());
		assertEquals(10, hexagonal.maxBeanMethods());
		assertEquals(10, hexagonal.toBuilder().build().maxBeanMethods());
		assertEquals(12, DomainOrientedLayout.builder("com.acme")
				.maxBeanMethods(12)
				.build()
				.maxBeanMethods());
	}

	private static String failure(ArchRule rule, String packageName) {
		return assertThrows(AssertionError.class, () -> rule.check(imported(packageName)))
				.getMessage();
	}

	private static JavaClasses imported(String packageName) {
		return new ClassFileImporter().importPackages(packageName);
	}
}
