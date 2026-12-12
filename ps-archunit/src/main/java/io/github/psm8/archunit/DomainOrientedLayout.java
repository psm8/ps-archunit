package io.github.psm8.archunit;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

/**
 * Immutable cumulative Level 2 package vocabulary and rule configuration.
 */
public final class DomainOrientedLayout {
	private final BaselineLayout baseline;
	private final List<String> domain;
	private final List<String> applicationPackages;
	private final List<String> apiPackages;
	private final List<String> infrastructurePackages;
	private final List<String> sharedLibPackages;
	private final List<String> domainModelFrameworkPackages;
	private final List<String> frameworkDependencyPackages;
	private final List<BaselineLayout.PatternPair> dependencyDirectionIgnores;
	private final String transactionAnnotation;
	private final List<String> transactionPackages;
	private final RuleMode defaultMethodMode;
	private final List<String> defaultMethodExceptions;

	private DomainOrientedLayout(Builder builder) {
		validateTransactionConfiguration(builder);
		baseline = builder.baseline.build();
		domain = LayoutSupport.resolvePatterns(builder.domain, basePackage());
		applicationPackages = LayoutSupport.resolvePatterns(builder.applicationPackages, basePackage());
		apiPackages = LayoutSupport.resolvePatterns(builder.apiPackages, basePackage());
		infrastructurePackages = LayoutSupport.resolvePatterns(builder.infrastructurePackages, basePackage());
		sharedLibPackages = LayoutSupport.resolvePatterns(builder.sharedLibPackages, basePackage());
		domainModelFrameworkPackages = LayoutSupport.resolvePatterns(builder.domainModelFrameworkPackages, basePackage());
		frameworkDependencyPackages = LayoutSupport.resolvePatterns(builder.frameworkDependencyPackages, basePackage());
		dependencyDirectionIgnores = resolvePatternPairs(builder.dependencyDirectionIgnores, basePackage());
		transactionAnnotation = builder.transactionAnnotation;
		transactionPackages = LayoutSupport.resolvePatterns(builder.transactionPackages, basePackage());
		defaultMethodMode = builder.defaultMethodMode;
		defaultMethodExceptions = LayoutSupport.resolvePatterns(
				builder.defaultMethodExceptions, basePackage());
	}

	public static Builder builder(String basePackage) {
		return new Builder(BaselineLayout.builder(basePackage));
	}

	public static Builder builder(BaselineLayout baseline) {
		Objects.requireNonNull(baseline, "baseline");
		return new Builder(copyBaseline(baseline));
	}

	public static Builder builder() {
		return builder((String) null);
	}

	public static DomainOrientedLayout of(String basePackage) {
		return builder(basePackage).build();
	}

	public static DomainOrientedLayout of(BaselineLayout baseline) {
		return builder(baseline).build();
	}

	public Builder toBuilder() {
		Builder copy = builder(baseline)
				.domain(domain.toArray(String[]::new))
				.applicationPackages(applicationPackages.toArray(String[]::new))
				.apiPackages(apiPackages.toArray(String[]::new))
				.infrastructurePackages(infrastructurePackages.toArray(String[]::new))
				.sharedLibPackages(sharedLibPackages.toArray(String[]::new))
				.domainModelFrameworkPackages(
						domainModelFrameworkPackages.toArray(String[]::new))
				.frameworkDependencyPackages(
						frameworkDependencyPackages.toArray(String[]::new));
		copy.dependencyDirectionIgnores.addAll(dependencyDirectionIgnores);
		copy.domainConfigured = true;
		copy.applicationConfigured = true;
		copy.apiConfigured = true;
		copy.infrastructureConfigured = true;
		copy.sharedLibConfigured = true;
		copy.domainModelFrameworkConfigured = true;
		copy.defaultMethodMode(defaultMethodMode)
				.defaultMethodExceptions(defaultMethodExceptions.toArray(String[]::new));
		if (transactionAnnotation != null) {
			copy.transactionAnnotation(transactionAnnotation);
		}
		if (transactionPackagesConfigured()) {
			copy.transactionPackages(transactionPackages.toArray(String[]::new));
		}
		return copy;
	}

	public BaselineLayout baseline() {
		return baseline;
	}

	public String basePackage() {
		return baseline.basePackage();
	}

	public List<String> outputs() {
		return baseline.outputs();
	}

	public List<BaselineLayout.DependencyBan> dependencyBans() {
		return baseline.dependencyBans();
	}

	public List<String> cyclePatterns() {
		return baseline.cyclePatterns();
	}

	public List<BaselineLayout.PatternPair> cycleDependencyIgnores() {
		return baseline.cycleDependencyIgnores();
	}

	public ConfigurationVisibility configurationVisibility() {
		return baseline.configurationVisibility();
	}

	public List<String> publicConfigurationClasses() {
		return baseline.publicConfigurationClasses();
	}

	public List<String> publicConfigurationProperties() {
		return baseline.publicConfigurationProperties();
	}

	public List<String> allowedApplicationInterfaceBeanTypes() {
		return baseline.allowedApplicationInterfaceBeanTypes();
	}

	public String outputSuffix() {
		return baseline.outputSuffix();
	}

	public RuleMode setterMode() {
		return baseline.setterMode();
	}

	public List<String> setterExceptions() {
		return baseline.setterExceptions();
	}

	public RuleMode staticFieldMode() {
		return baseline.staticFieldMode();
	}

	public List<String> staticFieldExceptions() {
		return baseline.staticFieldExceptions();
	}

	public RuleMode beanCreationMode() {
		return baseline.beanCreationMode();
	}

	public List<String> beanCreationExceptions() {
		return baseline.beanCreationExceptions();
	}

	public RuleMode builderMode() {
		return baseline.builderMode();
	}

	public List<String> builderExceptions() {
		return baseline.builderExceptions();
	}

	public RuleMode configurationPerPackageMode() {
		return baseline.configurationPerPackageMode();
	}

	public List<String> configurationPerPackageExceptions() {
		return baseline.configurationPerPackageExceptions();
	}

	public RuleMode beanMethodLimitMode() {
		return baseline.beanMethodLimitMode();
	}

	public List<String> beanMethodLimitExceptions() {
		return baseline.beanMethodLimitExceptions();
	}

	public int maxBeanMethods() {
		return baseline.maxBeanMethods();
	}

	public RuleMode defaultMethodMode() {
		return defaultMethodMode;
	}

	public List<String> defaultMethodExceptions() {
		return defaultMethodExceptions;
	}

	public List<String> domain() {
		return domain;
	}

	public List<String> applicationPackages() {
		return applicationPackages;
	}

	public List<String> apiPackages() {
		return apiPackages;
	}

	public List<String> infrastructurePackages() {
		return infrastructurePackages;
	}

	/**
	 * Technical code shared by API, infrastructure, adapter, and composition
	 * root code. The core may not depend on it, and it depends on nothing else
	 * in the base package.
	 */
	public List<String> sharedLibPackages() {
		return sharedLibPackages;
	}

	public List<String> domainModelFrameworkPackages() {
		return domainModelFrameworkPackages;
	}

	public List<String> frameworkDependencyPackages() {
		return frameworkDependencyPackages;
	}

	public List<BaselineLayout.PatternPair> dependencyDirectionIgnores() {
		return dependencyDirectionIgnores;
	}

	public String transactionAnnotation() {
		return transactionAnnotation;
	}

	public List<String> transactionPackages() {
		return transactionPackages;
	}

	public static final class Builder {
		private final BaselineLayout.Builder baseline;
		private final List<String> domain = new ArrayList<>();
		private final List<String> applicationPackages = new ArrayList<>();
		private final List<String> apiPackages = new ArrayList<>();
		private final List<String> infrastructurePackages = new ArrayList<>();
		private final List<String> sharedLibPackages = new ArrayList<>();
		private final List<String> domainModelFrameworkPackages = new ArrayList<>();
		private final List<String> frameworkDependencyPackages = new ArrayList<>();
		private final List<BaselineLayout.PatternPair> dependencyDirectionIgnores =
				new ArrayList<>();
		private final List<String> transactionPackages = new ArrayList<>();
		private String transactionAnnotation;
		private RuleMode defaultMethodMode = RuleMode.FAIL;
		private final List<String> defaultMethodExceptions = new ArrayList<>();
		private RuleMode levelBeanCreationMode = RuleMode.ADVISORY;
		private boolean domainConfigured;
		private boolean applicationConfigured;
		private boolean apiConfigured;
		private boolean infrastructureConfigured;
		private boolean sharedLibConfigured;
		private boolean domainModelFrameworkConfigured;
		private boolean frameworkDependencyConfigured;
		private boolean transactionPackagesConfigured;

		private Builder(BaselineLayout.Builder baseline) {
			this.baseline = baseline;
		}

		public Builder basePackage(String value) {
			baseline.basePackage(value);
			return this;
		}

		public Builder outputs(String... values) {
			baseline.outputs(values);
			return this;
		}

		public Builder addOutputs(String... values) {
			baseline.addOutputs(values);
			return this;
		}

		public Builder dependencyBans(BaselineLayout.DependencyBan... values) {
			baseline.dependencyBans(values);
			return this;
		}

		public Builder cyclePatterns(String... values) {
			baseline.cyclePatterns(values);
			return this;
		}

		public Builder ignoreDependency(String source, String target) {
			dependencyDirectionIgnores.add(new BaselineLayout.PatternPair(source, target));
			return this;
		}

		public Builder ignoreCycleDependency(String source, String target) {
			baseline.ignoreCycleDependency(source, target);
			return this;
		}

		public Builder configurationVisibility(ConfigurationVisibility value) {
			baseline.configurationVisibility(value);
			return this;
		}

		public Builder publicConfigurationClasses(String... values) {
			baseline.publicConfigurationClasses(values);
			return this;
		}

		public Builder publicConfigurationProperties(String... values) {
			baseline.publicConfigurationProperties(values);
			return this;
		}

		public Builder allowedApplicationInterfaceBeanTypes(String... values) {
			baseline.allowedApplicationInterfaceBeanTypes(values);
			return this;
		}

		public Builder outputSuffix(String value) {
			baseline.outputSuffix(value);
			return this;
		}

		public Builder setterMode(RuleMode value) {
			baseline.setterMode(value);
			return this;
		}

		public Builder setterExceptions(String... values) {
			baseline.setterExceptions(values);
			return this;
		}

		public Builder staticFieldMode(RuleMode value) {
			baseline.staticFieldMode(value);
			return this;
		}

		public Builder staticFieldExceptions(String... values) {
			baseline.staticFieldExceptions(values);
			return this;
		}

		public Builder beanCreationMode(RuleMode value) {
			baseline.beanCreationMode(value);
			return this;
		}

		Builder levelBeanCreationMode(RuleMode value) {
			levelBeanCreationMode = value;
			return this;
		}

		public Builder beanCreationExceptions(String... values) {
			baseline.beanCreationExceptions(values);
			return this;
		}

		public Builder builderMode(RuleMode value) {
			baseline.builderMode(value);
			return this;
		}

		public Builder builderExceptions(String... values) {
			baseline.builderExceptions(values);
			return this;
		}

		public Builder configurationPerPackageMode(RuleMode value) {
			baseline.configurationPerPackageMode(value);
			return this;
		}

		public Builder configurationPerPackageExceptions(String... values) {
			baseline.configurationPerPackageExceptions(values);
			return this;
		}

		public Builder beanMethodLimitMode(RuleMode value) {
			baseline.beanMethodLimitMode(value);
			return this;
		}

		public Builder beanMethodLimitExceptions(String... values) {
			baseline.beanMethodLimitExceptions(values);
			return this;
		}

		public Builder maxBeanMethods(int value) {
			baseline.maxBeanMethods(value);
			return this;
		}

		public Builder defaultMethodMode(RuleMode value) {
			defaultMethodMode = Objects.requireNonNull(value, "defaultMethodMode");
			return this;
		}

		public Builder defaultMethodExceptions(String... values) {
			LayoutSupport.replacePatterns(defaultMethodExceptions, values);
			return this;
		}

		public Builder domain(String... values) {
			domainConfigured = true;
			LayoutSupport.replacePatterns(domain, values);
			return this;
		}

		public Builder addDomains(String... values) {
			LayoutSupport.addPatterns(domain, values);
			return this;
		}

		public Builder applicationPackages(String... values) {
			applicationConfigured = true;
			LayoutSupport.replacePatterns(applicationPackages, values);
			return this;
		}

		public Builder addApplicationPackages(String... values) {
			LayoutSupport.addPatterns(applicationPackages, values);
			return this;
		}

		public Builder apiPackages(String... values) {
			apiConfigured = true;
			LayoutSupport.replacePatterns(apiPackages, values);
			return this;
		}

		public Builder addApiPackages(String... values) {
			LayoutSupport.addPatterns(apiPackages, values);
			return this;
		}

		public Builder infrastructurePackages(String... values) {
			infrastructureConfigured = true;
			LayoutSupport.replacePatterns(infrastructurePackages, values);
			return this;
		}

		public Builder addInfrastructurePackages(String... values) {
			LayoutSupport.addPatterns(infrastructurePackages, values);
			return this;
		}

		public Builder sharedLibPackages(String... values) {
			sharedLibConfigured = true;
			LayoutSupport.replacePatterns(sharedLibPackages, values);
			return this;
		}

		public Builder addSharedLibPackages(String... values) {
			LayoutSupport.addPatterns(sharedLibPackages, values);
			return this;
		}

		public Builder domainModelFrameworkPackages(String... values) {
			domainModelFrameworkConfigured = true;
			LayoutSupport.replacePatterns(domainModelFrameworkPackages, values);
			return this;
		}

		public Builder addDomainModelFrameworkPackages(String... values) {
			LayoutSupport.addPatterns(domainModelFrameworkPackages, values);
			return this;
		}

		public Builder frameworkDependencyPackages(String... values) {
			frameworkDependencyConfigured = true;
			LayoutSupport.replacePatterns(frameworkDependencyPackages, values);
			return this;
		}

		public Builder addFrameworkDependencyPackages(String... values) {
			LayoutSupport.addPatterns(frameworkDependencyPackages, values);
			return this;
		}

		public Builder transactionAnnotation(String value) {
			transactionAnnotation = LayoutSupport.requiredAnnotationTypeName(value);
			return this;
		}

		public Builder transactionPackages(String... values) {
			transactionPackagesConfigured = true;
			LayoutSupport.replacePatterns(transactionPackages, values);
			return this;
		}

		public Builder addTransactionPackages(String... values) {
			transactionPackagesConfigured = true;
			LayoutSupport.addPatterns(transactionPackages, values);
			return this;
		}

		public DomainOrientedLayout build() {
			if (!domainConfigured) {
				LayoutSupport.prependPatterns(
						domain,
						LayoutSupport.verticalPackagePatterns(
								baselinePackage(), "domain..").toArray(String[]::new));
			}
			if (!applicationConfigured) {
				LayoutSupport.prependPatterns(
						applicationPackages,
						LayoutSupport.verticalPackagePatterns(
								baselinePackage(), "application..").toArray(String[]::new));
			}
			if (!apiConfigured) {
				LayoutSupport.prependPatterns(
						apiPackages,
						LayoutSupport.verticalPackagePatterns(
								baselinePackage(), "api..").toArray(String[]::new));
			}
			if (!infrastructureConfigured) {
				LayoutSupport.prependPatterns(
						infrastructurePackages,
						LayoutSupport.verticalPackagePatterns(
								baselinePackage(), "infrastructure..")
								.toArray(String[]::new));
			}
			if (!sharedLibConfigured) {
				LayoutSupport.prependPatterns(
						sharedLibPackages,
						LayoutSupport.verticalPackagePatterns(
								baselinePackage(), "lib..").toArray(String[]::new));
			}
			if (!domainModelFrameworkConfigured) {
				LayoutSupport.prependPatterns(
						domainModelFrameworkPackages,
						"jakarta.persistence..",
						"jakarta.validation..",
						"javax.persistence..",
						"javax.validation..",
						"com.fasterxml.jackson.annotation..");
			}
			if (!frameworkDependencyConfigured) {
				LayoutSupport.prependPatterns(
						frameworkDependencyPackages,
						"org.springframework..",
						"jakarta..",
						"javax.activation..",
						"javax.annotation",
						"javax.ejb..",
						"javax.el..",
						"javax.enterprise..",
						"javax.faces..",
						"javax.inject..",
						"javax.interceptor..",
						"javax.jms..",
						"javax.json..",
						"javax.mail..",
						"javax.persistence..",
						"javax.resource..",
						"javax.security.enterprise..",
						"javax.servlet..",
						"javax.transaction",
						"javax.validation..",
						"javax.websocket..",
						"javax.ws.rs..",
						"javax.xml.bind..",
						"javax.xml.soap..",
						"javax.xml.ws..",
						"com.fasterxml.jackson..");
			}
			baseline.levelBeanCreationMode(levelBeanCreationMode);
			for (String modelFrameworkPackage : domainModelFrameworkPackages) {
				if (!frameworkDependencyPackages.contains(modelFrameworkPackage)) {
					frameworkDependencyPackages.add(modelFrameworkPackage);
				}
			}
			return new DomainOrientedLayout(this);
		}

		private String baselinePackage() {
			return baseline.basePackage();
		}

		String basePackage() {
			return baseline.basePackage();
		}

		private boolean transactionPackagesConfigured() {
			return transactionPackagesConfigured;
		}
	}

	private static BaselineLayout.Builder copyBaseline(BaselineLayout source) {
		return source.toBuilder();
	}

	private static List<BaselineLayout.PatternPair> resolvePatternPairs(
			List<BaselineLayout.PatternPair> pairs, String basePackage) {
		List<BaselineLayout.PatternPair> resolved = new ArrayList<>();
		for (BaselineLayout.PatternPair pair : pairs) {
			resolved.add(new BaselineLayout.PatternPair(
					LayoutSupport.resolveBasePackage(pair.source(), basePackage),
					LayoutSupport.resolveBasePackage(pair.target(), basePackage)));
		}
		return List.copyOf(resolved);
	}

	private boolean transactionPackagesConfigured() {
		return !transactionPackages.isEmpty();
	}

	private static void validateTransactionConfiguration(Builder builder) {
		boolean annotationConfigured = builder.transactionAnnotation != null;
		boolean packagesConfigured = builder.transactionPackagesConfigured();
		if (annotationConfigured != packagesConfigured
				|| packagesConfigured && builder.transactionPackages.isEmpty()) {
			throw new IllegalArgumentException(
					"transactionAnnotation and transactionPackages must be configured together");
		}
	}
}
