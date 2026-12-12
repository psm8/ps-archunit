package io.github.psm8.archunit;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import javax.lang.model.SourceVersion;

/**
 * Immutable Level 1 package vocabulary and rule configuration.
 */
public final class BaselineLayout {
	private final String basePackage;
	private final List<String> outputs;
	private final List<DependencyBan> dependencyBans;
	private final List<String> cyclePatterns;
	private final List<PatternPair> cycleDependencyIgnores;
	private final ConfigurationVisibility configurationVisibility;
	private final List<String> publicConfigurationClasses;
	private final List<String> publicConfigurationProperties;
	private final List<String> allowedApplicationInterfaceBeanTypes;
	private final String outputSuffix;
	private final RuleMode setterMode;
	private final List<String> setterExceptions;
	private final RuleMode staticFieldMode;
	private final List<String> staticFieldExceptions;
	private final RuleMode beanCreationMode;
	private final boolean beanCreationModeConfigured;
	private final List<String> beanCreationExceptions;
	private final RuleMode builderMode;
	private final List<String> builderExceptions;
	private final RuleMode configurationPerPackageMode;
	private final List<String> configurationPerPackageExceptions;
	private final RuleMode beanMethodLimitMode;
	private final List<String> beanMethodLimitExceptions;
	private final int maxBeanMethods;

	private BaselineLayout(Builder builder) {
		basePackage = builder.basePackage;
		outputs = LayoutSupport.resolvePatterns(builder.outputs, basePackage);
		dependencyBans = resolveDependencyBans(builder.dependencyBans, basePackage);
		cyclePatterns = LayoutSupport.resolvePatterns(builder.cyclePatterns, basePackage);
		cycleDependencyIgnores = resolvePatternPairs(builder.cycleDependencyIgnores, basePackage);
		configurationVisibility = builder.configurationVisibility;
		publicConfigurationClasses = LayoutSupport.resolvePatterns(builder.publicConfigurationClasses, basePackage);
		publicConfigurationProperties = LayoutSupport.resolvePatterns(builder.publicConfigurationProperties, basePackage);
		allowedApplicationInterfaceBeanTypes = List.copyOf(builder.allowedApplicationInterfaceBeanTypes);
		outputSuffix = builder.outputSuffix;
		setterMode = builder.setterMode;
		setterExceptions = LayoutSupport.resolvePatterns(builder.setterExceptions, basePackage);
		staticFieldMode = builder.staticFieldMode;
		staticFieldExceptions = LayoutSupport.resolvePatterns(builder.staticFieldExceptions, basePackage);
		beanCreationModeConfigured = builder.beanCreationMode != null;
		beanCreationMode = beanCreationModeConfigured
				? builder.beanCreationMode
				: builder.levelBeanCreationMode;
		beanCreationExceptions = LayoutSupport.resolvePatterns(builder.beanCreationExceptions, basePackage);
		builderMode = builder.builderMode;
		builderExceptions = LayoutSupport.resolvePatterns(builder.builderExceptions, basePackage);
		configurationPerPackageMode = builder.configurationPerPackageMode;
		configurationPerPackageExceptions = LayoutSupport.resolvePatterns(
				builder.configurationPerPackageExceptions, basePackage);
		beanMethodLimitMode = builder.beanMethodLimitMode;
		beanMethodLimitExceptions = LayoutSupport.resolvePatterns(builder.beanMethodLimitExceptions, basePackage);
		maxBeanMethods = builder.maxBeanMethods;
	}

	public static Builder builder(String basePackage) {
		return new Builder(basePackage);
	}

	public static Builder builder() {
		return new Builder(null);
	}

	public static BaselineLayout of(String basePackage) {
		return builder(basePackage).build();
	}

	public Builder toBuilder() {
		Builder copy = builder(basePackage)
				.outputs(outputs.toArray(String[]::new))
				.dependencyBans(dependencyBans.toArray(DependencyBan[]::new))
				.cyclePatterns(cyclePatterns.toArray(String[]::new))
				.ignoreCycles(cycleDependencyIgnores)
				.configurationVisibility(configurationVisibility)
				.publicConfigurationClasses(publicConfigurationClasses.toArray(String[]::new))
				.publicConfigurationProperties(
						publicConfigurationProperties.toArray(String[]::new))
				.allowedApplicationInterfaceBeanTypes(
						allowedApplicationInterfaceBeanTypes.toArray(String[]::new))
				.outputSuffix(outputSuffix)
				.setterMode(setterMode)
				.setterExceptions(setterExceptions.toArray(String[]::new))
				.staticFieldMode(staticFieldMode)
				.staticFieldExceptions(staticFieldExceptions.toArray(String[]::new))
				.beanCreationExceptions(beanCreationExceptions.toArray(String[]::new))
				.builderMode(builderMode)
				.builderExceptions(builderExceptions.toArray(String[]::new))
				.configurationPerPackageMode(configurationPerPackageMode)
				.configurationPerPackageExceptions(
						configurationPerPackageExceptions.toArray(String[]::new))
				.beanMethodLimitMode(beanMethodLimitMode)
				.beanMethodLimitExceptions(beanMethodLimitExceptions.toArray(String[]::new))
				.maxBeanMethods(maxBeanMethods);
		if (beanCreationModeConfigured) {
			copy.beanCreationMode(beanCreationMode);
		}
		return copy;
	}

	public String basePackage() {
		return basePackage;
	}

	public List<String> outputs() {
		return outputs;
	}

	public List<DependencyBan> dependencyBans() {
		return dependencyBans;
	}

	public List<String> cyclePatterns() {
		return cyclePatterns;
	}

	public List<PatternPair> cycleDependencyIgnores() {
		return cycleDependencyIgnores;
	}

	public ConfigurationVisibility configurationVisibility() {
		return configurationVisibility;
	}

	public List<String> publicConfigurationClasses() {
		return publicConfigurationClasses;
	}

	public List<String> publicConfigurationProperties() {
		return publicConfigurationProperties;
	}

	public List<String> allowedApplicationInterfaceBeanTypes() {
		return allowedApplicationInterfaceBeanTypes;
	}

	public String outputSuffix() {
		return outputSuffix;
	}

	public RuleMode setterMode() {
		return setterMode;
	}

	public List<String> setterExceptions() {
		return setterExceptions;
	}

	public RuleMode staticFieldMode() {
		return staticFieldMode;
	}

	public List<String> staticFieldExceptions() {
		return staticFieldExceptions;
	}

	/**
	 * Returns the configured mode, or the default of the layout's level: off at
	 * Level 1, advisory at Level 2, and fail at Level 3.
	 */
	public RuleMode beanCreationMode() {
		return beanCreationMode;
	}

	public List<String> beanCreationExceptions() {
		return beanCreationExceptions;
	}

	public RuleMode builderMode() {
		return builderMode;
	}

	public List<String> builderExceptions() {
		return builderExceptions;
	}

	public RuleMode configurationPerPackageMode() {
		return configurationPerPackageMode;
	}

	public List<String> configurationPerPackageExceptions() {
		return configurationPerPackageExceptions;
	}

	public RuleMode beanMethodLimitMode() {
		return beanMethodLimitMode;
	}

	public List<String> beanMethodLimitExceptions() {
		return beanMethodLimitExceptions;
	}

	/**
	 * Returns the most {@code @Bean} methods a top-level class and its nested
	 * classes may declare together; 15 unless configured.
	 */
	public int maxBeanMethods() {
		return maxBeanMethods;
	}

	public record DependencyBan(
			List<String> sourcePackages,
			List<String> bannedPackages,
			List<PatternPair> ignoredDependencies) {
		public DependencyBan {
			sourcePackages = LayoutSupport.copyRequiredPatterns(sourcePackages, "source package");
			bannedPackages = LayoutSupport.copyRequiredPatterns(bannedPackages, "banned package");
			ignoredDependencies = List.copyOf(
					Objects.requireNonNull(ignoredDependencies, "ignoredDependencies"));
		}

		public static DependencyBan of(String sourcePackage, String... bannedPackages) {
			return of(List.of(sourcePackage), List.of(bannedPackages));
		}

		public static DependencyBan of(String sourcePackage, List<String> bannedPackages) {
			return of(List.of(sourcePackage), bannedPackages);
		}

		public static DependencyBan of(
				List<String> sourcePackages, List<String> bannedPackages) {
			return new DependencyBan(sourcePackages, bannedPackages, List.of());
		}

		public DependencyBan ignoring(String sourcePattern, String targetPattern) {
			List<PatternPair> exceptions = new ArrayList<>(ignoredDependencies);
			exceptions.add(new PatternPair(sourcePattern, targetPattern));
			return new DependencyBan(sourcePackages, bannedPackages, exceptions);
		}
	}

	public record PatternPair(String source, String target) {
		public PatternPair {
			source = LayoutSupport.requiredPattern(source);
			target = LayoutSupport.requiredPattern(target);
		}
	}

	public static final class Builder {
		private String basePackage;
		private final List<String> outputs = new ArrayList<>();
		private final List<DependencyBan> dependencyBans = new ArrayList<>();
		private final List<String> cyclePatterns = new ArrayList<>();
		private final List<PatternPair> cycleDependencyIgnores = new ArrayList<>();
		private ConfigurationVisibility configurationVisibility = ConfigurationVisibility.UNRESTRICTED;
		private final List<String> publicConfigurationClasses = new ArrayList<>();
		private final List<String> publicConfigurationProperties = new ArrayList<>();
		private final List<String> allowedApplicationInterfaceBeanTypes = new ArrayList<>();
		private String outputSuffix;
		private RuleMode setterMode = RuleMode.ADVISORY;
		private final List<String> setterExceptions = new ArrayList<>();
		private RuleMode staticFieldMode = RuleMode.FAIL;
		private final List<String> staticFieldExceptions = new ArrayList<>();
		private RuleMode beanCreationMode;
		private RuleMode levelBeanCreationMode = RuleMode.OFF;
		private final List<String> beanCreationExceptions = new ArrayList<>();
		private RuleMode builderMode = RuleMode.ADVISORY;
		private final List<String> builderExceptions = new ArrayList<>();
		private RuleMode configurationPerPackageMode = RuleMode.FAIL;
		private final List<String> configurationPerPackageExceptions = new ArrayList<>();
		private RuleMode beanMethodLimitMode = RuleMode.FAIL;
		private final List<String> beanMethodLimitExceptions = new ArrayList<>();
		private int maxBeanMethods = 15;
		private boolean outputsConfigured;

		private Builder(String basePackage) {
			this.basePackage = basePackage;
		}

		public Builder basePackage(String value) {
			basePackage = value;
			return this;
		}

		String basePackage() {
			return basePackage;
		}

		public Builder outputs(String... values) {
			outputsConfigured = true;
			LayoutSupport.replacePatterns(outputs, values);
			return this;
		}

		public Builder addOutputs(String... values) {
			LayoutSupport.addPatterns(outputs, values);
			return this;
		}

		public Builder dependencyBans(DependencyBan... values) {
			if (values != null) {
				for (DependencyBan value : values) {
					dependencyBans.add(Objects.requireNonNull(value, "dependencyBan"));
				}
			}
			return this;
		}

		public Builder cyclePatterns(String... values) {
			LayoutSupport.replacePatterns(cyclePatterns, values);
			return this;
		}

		public Builder ignoreCycleDependency(String source, String target) {
			cycleDependencyIgnores.add(new PatternPair(source, target));
			return this;
		}

		private Builder ignoreCycles(List<PatternPair> values) {
			cycleDependencyIgnores.addAll(values);
			return this;
		}

		public Builder configurationVisibility(ConfigurationVisibility value) {
			configurationVisibility = Objects.requireNonNull(value, "configurationVisibility");
			return this;
		}

		public Builder publicConfigurationClasses(String... values) {
			LayoutSupport.replacePatterns(publicConfigurationClasses, values);
			return this;
		}

		public Builder publicConfigurationProperties(String... values) {
			LayoutSupport.replacePatterns(publicConfigurationProperties, values);
			return this;
		}

		public Builder allowedApplicationInterfaceBeanTypes(String... values) {
			LayoutSupport.replaceTypeNames(allowedApplicationInterfaceBeanTypes, values);
			return this;
		}

		public Builder outputSuffix(String value) {
			outputSuffix = LayoutSupport.optionalText(value);
			return this;
		}

		public Builder setterMode(RuleMode value) {
			setterMode = Objects.requireNonNull(value, "setterMode");
			return this;
		}

		public Builder setterExceptions(String... values) {
			LayoutSupport.replacePatterns(setterExceptions, values);
			return this;
		}

		public Builder staticFieldMode(RuleMode value) {
			staticFieldMode = Objects.requireNonNull(value, "staticFieldMode");
			return this;
		}

		public Builder staticFieldExceptions(String... values) {
			LayoutSupport.replacePatterns(staticFieldExceptions, values);
			return this;
		}

		public Builder beanCreationMode(RuleMode value) {
			beanCreationMode = Objects.requireNonNull(value, "beanCreationMode");
			return this;
		}

		Builder levelBeanCreationMode(RuleMode value) {
			levelBeanCreationMode = value;
			return this;
		}

		public Builder beanCreationExceptions(String... values) {
			LayoutSupport.replacePatterns(beanCreationExceptions, values);
			return this;
		}

		public Builder builderMode(RuleMode value) {
			builderMode = Objects.requireNonNull(value, "builderMode");
			return this;
		}

		public Builder builderExceptions(String... values) {
			LayoutSupport.replacePatterns(builderExceptions, values);
			return this;
		}

		public Builder configurationPerPackageMode(RuleMode value) {
			configurationPerPackageMode = Objects.requireNonNull(value, "configurationPerPackageMode");
			return this;
		}

		public Builder configurationPerPackageExceptions(String... values) {
			LayoutSupport.replacePatterns(configurationPerPackageExceptions, values);
			return this;
		}

		public Builder beanMethodLimitMode(RuleMode value) {
			beanMethodLimitMode = Objects.requireNonNull(value, "beanMethodLimitMode");
			return this;
		}

		public Builder beanMethodLimitExceptions(String... values) {
			LayoutSupport.replacePatterns(beanMethodLimitExceptions, values);
			return this;
		}

		public Builder maxBeanMethods(int value) {
			if (value < 1) {
				throw new IllegalArgumentException("maxBeanMethods must be at least 1: " + value);
			}
			maxBeanMethods = value;
			return this;
		}

		public BaselineLayout build() {
			LayoutSupport.validateBasePackage(basePackage);
			if (!outputsConfigured) {
				LayoutSupport.prependPatterns(outputs, basePackage + "..");
			}
			outputSuffix = LayoutSupport.defaultText(outputSuffix, "Output");
			if (cyclePatterns.isEmpty()) {
				cyclePatterns.add(basePackage + ".(**)");
			}
			return new BaselineLayout(this);
		}
	}

	private static List<PatternPair> resolvePatternPairs(
			List<PatternPair> pairs, String basePackage) {
		List<PatternPair> resolved = new ArrayList<>();
		for (PatternPair pair : pairs) {
			resolved.add(new PatternPair(
					LayoutSupport.resolveBasePackage(pair.source(), basePackage),
					LayoutSupport.resolveBasePackage(pair.target(), basePackage)));
		}
		return List.copyOf(resolved);
	}

	private static List<DependencyBan> resolveDependencyBans(
			List<DependencyBan> bans, String basePackage) {
		List<DependencyBan> resolved = new ArrayList<>();
		for (DependencyBan ban : bans) {
			resolved.add(new DependencyBan(
					LayoutSupport.resolvePatterns(ban.sourcePackages(), basePackage),
					LayoutSupport.resolvePatterns(ban.bannedPackages(), basePackage),
					resolvePatternPairs(ban.ignoredDependencies(), basePackage)));
		}
		return List.copyOf(resolved);
	}
}
