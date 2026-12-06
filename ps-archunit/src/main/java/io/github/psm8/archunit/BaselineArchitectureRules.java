package io.github.psm8.archunit;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.CompositeArchRule;

import java.util.ArrayList;
import java.util.List;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.methods;
import static com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices;

/**
 * Level 1 architecture rules for infrastructure-centric applications.
 */
public final class BaselineArchitectureRules {
	private BaselineArchitectureRules() {
	}

	public static ArchRule baseline(String basePackage) {
		return baseline(BaselineLayout.of(basePackage));
	}

	public static ArchRule baseline(BaselineLayout layout) {
		ArchitectureRuleSupport.requireLayout(layout);
		return ArchitectureRuleSupport.combine(List.of(
						cycleRules(layout),
						dependencyBans(layout),
						configurationRules(layout),
						beanRules(layout),
						outputShape(layout),
						switchableRules(layout, RuleMode.FAIL)))
				.as("the baseline architecture under " + layout.basePackage())
				.because("baseline rules protect technical boundaries and package cycles");
	}

	public static ArchRule baselineAdvisories(String basePackage) {
		return baselineAdvisories(BaselineLayout.of(basePackage));
	}

	/**
	 * Returns the switchable baseline rules configured in advisory mode. Their
	 * findings are architecture advisories and never part of {@link #baseline}.
	 */
	public static ArchRule baselineAdvisories(BaselineLayout layout) {
		ArchitectureRuleSupport.requireLayout(layout);
		return switchableRules(layout, RuleMode.ADVISORY)
				.as("the baseline architecture advisories under " + layout.basePackage());
	}

	static ArchRule switchableRules(BaselineLayout layout, RuleMode mode) {
		return ArchitectureRuleSupport.combine(List.of(
				SwitchableRuleSupport.select(layout.setterMode(), mode,
						() -> SwitchableRuleSupport.setterRule(layout)),
				SwitchableRuleSupport.select(layout.staticFieldMode(), mode,
						() -> SwitchableRuleSupport.staticFieldRule(layout)),
				SwitchableRuleSupport.select(layout.beanCreationMode(), mode,
						() -> SwitchableRuleSupport.beanCreationRule(layout)),
				SwitchableRuleSupport.select(layout.builderMode(), mode,
						() -> SwitchableRuleSupport.builderRule(layout)),
				SwitchableRuleSupport.select(layout.configurationPerPackageMode(), mode,
						() -> SwitchableRuleSupport.configurationPerPackageRule(layout)),
				SwitchableRuleSupport.select(layout.beanMethodLimitMode(), mode,
						() -> SwitchableRuleSupport.beanMethodLimitRule(layout))));
	}

	private static ArchRule cycleRules(BaselineLayout layout) {
		List<ArchRule> rules = new ArrayList<>();
		for (String pattern : layout.cyclePatterns()) {
			var rule = slices().matching(pattern)
					.should().beFreeOfCycles()
					.as("packages matching " + pattern + " are free of dependency cycles")
					.because("package boundaries remain cycle-free");
			for (BaselineLayout.PatternPair ignored : layout.cycleDependencyIgnores()) {
				rule = rule.ignoreDependency(
						ArchitectureRuleSupport.classPattern(ignored.source()),
						ArchitectureRuleSupport.classPattern(ignored.target()));
			}
			rule = rule.ignoreDependency(
					ArchitectureRuleSupport.compositionRootPredicate(),
					DescribedPredicate.alwaysTrue());
			rules.add(rule);
		}
		return ArchitectureRuleSupport.combine(rules);
	}

	private static ArchRule dependencyBans(BaselineLayout layout) {
		List<ArchRule> rules = new ArrayList<>();
		for (BaselineLayout.DependencyBan ban : layout.dependencyBans()) {
			rules.add(classes().that()
					.resideInAnyPackage(ban.sourcePackages().toArray(String[]::new))
					.should(ArchitectureRuleSupport.haveNoDependenciesOn(
							ban.bannedPackages(),
							ban.ignoredDependencies()))
					.as("classes under " + ban.sourcePackages()
							+ " do not depend on " + ban.bannedPackages())
					.allowEmptyShould(true));
		}
		return ArchitectureRuleSupport.combine(rules);
	}

	private static ArchRule configurationRules(BaselineLayout layout) {
		return CompositeArchRule.of(configurationVisibility(layout))
				.and(configurationPropertiesVisibility(layout))
				.and(configurationProxyBeanMethods(layout));
	}

	private static ArchRule configurationVisibility(BaselineLayout layout) {
		if (layout.configurationVisibility() == ConfigurationVisibility.UNRESTRICTED) {
			return ArchitectureRuleSupport.emptyRule();
		}
		return classes().that().areAnnotatedWith(ArchitectureRuleSupport.CONFIGURATION)
				.and(DescribedPredicate.not(
						ArchitectureRuleSupport.classPattern(
								layout.publicConfigurationClasses())))
				.should().bePackagePrivate()
				.as("internal configuration classes are package-private")
				.allowEmptyShould(true);
	}

	private static ArchRule configurationPropertiesVisibility(BaselineLayout layout) {
		return classes().that()
				.areAnnotatedWith(ArchitectureRuleSupport.CONFIGURATION_PROPERTIES)
				.and(DescribedPredicate.not(
						ArchitectureRuleSupport.classPattern(
								layout.publicConfigurationProperties())))
				.should().bePackagePrivate()
				.as("internal configuration properties are package-private")
				.allowEmptyShould(true);
	}

	private static ArchRule configurationProxyBeanMethods(BaselineLayout layout) {
		return classes().that().areAnnotatedWith(ArchitectureRuleSupport.CONFIGURATION)
				.should(ArchitectureRuleSupport.useLiteConfigurationMode())
				.as("configuration uses proxyBeanMethods = false")
				.allowEmptyShould(true);
	}

	private static ArchRule beanRules(BaselineLayout layout) {
		return methods()
				.that().areAnnotatedWith(ArchitectureRuleSupport.BEAN)
				.should(ArchitectureRuleSupport.haveValidBeanExposure(
						layout.basePackage(),
						layout.allowedApplicationInterfaceBeanTypes()))
				.as("@Bean methods expose concrete types or explicitly allowed contracts")
				.allowEmptyShould(true);
	}

	private static ArchRule outputShape(BaselineLayout layout) {
		if (layout.outputs().isEmpty()
				|| !ArchitectureRuleSupport.present(layout.outputSuffix())) {
			return ArchitectureRuleSupport.emptyRule();
		}
		return classes().that()
				.resideInAnyPackage(layout.outputs().toArray(String[]::new))
				.and().haveSimpleNameEndingWith(layout.outputSuffix())
				.should(ArchitectureRuleSupport.haveImmutableBoundaryShape())
				.as("boundary outputs are records or sealed interfaces")
				.allowEmptyShould(true);
	}
}
