package io.github.psm8.archunit;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.AccessTarget;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaField;
import com.tngtech.archunit.core.domain.JavaFieldAccess;
import com.tngtech.archunit.core.domain.JavaMethod;
import com.tngtech.archunit.core.domain.JavaModifier;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ArchRule;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;

/**
 * Switchable rules whose findings are violations or advisories depending on
 * their {@link RuleMode}.
 */
final class SwitchableRuleSupport {
	private static final Pattern SETTER_NAME = Pattern.compile("set[A-Z].*");
	private static final String COMPONENT = "org.springframework.stereotype.Component";
	private static final String SERVICE = "org.springframework.stereotype.Service";
	private static final String COMPONENT_SCAN =
			"org.springframework.context.annotation.ComponentScan";
	private static final String COMPONENT_SCANS =
			"org.springframework.context.annotation.ComponentScans";
	private static final String AUTO_CONFIGURATION =
			"org.springframework.boot.autoconfigure.AutoConfiguration";
	private static final String TEST_CONFIGURATION =
			"org.springframework.boot.test.context.TestConfiguration";

	private SwitchableRuleSupport() {
	}

	static ArchRule select(RuleMode configured, RuleMode wanted, Supplier<ArchRule> rule) {
		return configured == wanted ? rule.get() : ArchitectureRuleSupport.emptyRule();
	}

	static ArchRule setterRule(BaselineLayout layout) {
		return classes().that()
				.resideInAnyPackage(layout.basePackage() + "..")
				.and(notExcepted(layout.setterExceptions()))
				.and(DescribedPredicate.not(builderType()))
				.should(haveNoSetters(layout.basePackage()))
				.as("classes under " + layout.basePackage() + " have no setters")
				.because("mutable state should change through behavior, not setters")
				.allowEmptyShould(true);
	}

	static ArchRule staticFieldRule(BaselineLayout layout) {
		return classes().that()
				.resideInAnyPackage(layout.basePackage() + "..")
				.and(notExcepted(layout.staticFieldExceptions()))
				.should(haveNoStaticNonFinalFields())
				.as("classes under " + layout.basePackage() + " have no static non-final fields")
				.because("static non-final fields are shared mutable global state")
				.allowEmptyShould(true);
	}

	static ArchRule beanCreationRule(BaselineLayout layout) {
		return classes().that()
				.resideInAnyPackage(layout.basePackage() + "..")
				.and().areNotAnnotations()
				.and(notExcepted(layout.beanCreationExceptions()))
				.should(beCreatedExplicitly())
				.as("classes under " + layout.basePackage() + " are not found by component scanning")
				.because("beans are created explicitly by @Bean methods or @Import")
				.allowEmptyShould(true);
	}

	static ArchRule builderRule(BaselineLayout layout) {
		return classes().that()
				.resideInAnyPackage(layout.basePackage() + "..")
				.and(notExcepted(layout.builderExceptions()))
				.should(notBeBuilders())
				.as("classes under " + layout.basePackage() + " are not builders")
				.because("a constructor or factory method is usually enough to construct an object")
				.allowEmptyShould(true);
	}

	static ArchRule configurationPerPackageRule(BaselineLayout layout) {
		return classes().that()
				.resideInAnyPackage(layout.basePackage() + "..")
				.and().areTopLevelClasses()
				.and().areNotAnnotations()
				.and().areAnnotatedWith(ArchitectureRuleSupport.CONFIGURATION)
				.and().areNotAnnotatedWith(ArchitectureRuleSupport.SPRING_BOOT_CONFIGURATION)
				.and().areNotAnnotatedWith(ArchitectureRuleSupport.SPRING_BOOT_APPLICATION)
				.and().areNotAnnotatedWith(AUTO_CONFIGURATION)
				.and().areNotAnnotatedWith(TEST_CONFIGURATION)
				.and().areNotAnnotatedWith(ArchitectureRuleSupport.CONFIGURATION_PROPERTIES)
				.and(notExcepted(layout.configurationPerPackageExceptions()))
				.should(beTheOnlyConfigurationInTheirPackage())
				.as("packages under " + layout.basePackage() + " have at most one top-level @Configuration")
				.because("one configuration per package shows where its beans are wired")
				.allowEmptyShould(true);
	}

	static ArchRule beanMethodLimitRule(BaselineLayout layout) {
		return classes().that()
				.resideInAnyPackage(layout.basePackage() + "..")
				.should(declareAtMostBeanMethodsWithNestedClasses(
						layout.maxBeanMethods(),
						ArchitectureRuleSupport.classPattern(layout.beanMethodLimitExceptions())))
				.as("classes under " + layout.basePackage()
						+ " stay within the @Bean method limit with their nested classes")
				.because("a large configuration hides where its beans are wired")
				.allowEmptyShould(true);
	}

	static ArchRule defaultMethodRule(
			DomainOrientedLayout layout,
			List<String> corePackages) {
		List<String> packages = new ArrayList<>(layout.domain());
		packages.addAll(corePackages);
		if (packages.isEmpty()) {
			return ArchitectureRuleSupport.emptyRule();
		}
		return classes().that()
				.resideInAnyPackage(packages.toArray(String[]::new))
				.and().areInterfaces()
				.and(notExcepted(layout.defaultMethodExceptions()))
				.should(haveNoDefaultMethods())
				.as("domain and application interfaces have no default methods")
				.because("contracts in the core should not carry hidden implementations")
				.allowEmptyShould(true);
	}

	private static DescribedPredicate<JavaClass> notExcepted(List<String> exceptions) {
		return DescribedPredicate.not(ArchitectureRuleSupport.classPattern(exceptions));
	}

	private static ArchCondition<JavaClass> haveNoSetters(String basePackage) {
		return new ArchCondition<>("have no setters") {
			@Override
			public void check(JavaClass item, ConditionEvents events) {
				for (JavaMethod method : item.getMethods()) {
					if (!isSetterCandidate(method)
							|| mayOverride(method, basePackage)) {
						continue;
					}
					if (SETTER_NAME.matcher(method.getName()).matches()) {
						events.add(SimpleConditionEvent.violated(method,
								method.getFullName() + " is a setter"));
					} else if (writesOwnField(method, method.getName())) {
						events.add(SimpleConditionEvent.violated(method,
								method.getFullName() + " is a fluent setter of field "
										+ method.getName()));
					}
				}
			}
		};
	}

	private static boolean isSetterCandidate(JavaMethod method) {
		Set<JavaModifier> modifiers = method.getModifiers();
		return method.getRawParameterTypes().size() == 1
				&& !modifiers.contains(JavaModifier.PRIVATE)
				&& !modifiers.contains(JavaModifier.STATIC)
				&& !modifiers.contains(JavaModifier.SYNTHETIC)
				&& !modifiers.contains(JavaModifier.BRIDGE);
	}

	private static boolean writesOwnField(JavaMethod method, String fieldName) {
		JavaClass owner = method.getOwner();
		for (JavaFieldAccess access : method.getFieldAccesses()) {
			AccessTarget.FieldAccessTarget target = access.getTarget();
			if (access.getAccessType() == JavaFieldAccess.AccessType.SET
					&& target.getOwner().equals(owner)
					&& target.getName().equals(fieldName)) {
				return true;
			}
		}
		return false;
	}

	/**
	 * A setter is exempt when it overrides a method that is reported elsewhere
	 * or that it does not own: a reported setter of an analyzed supertype in the
	 * base package, any method of a supertype outside the base package, or a
	 * method of a supertype that could not be inspected. Matching uses name and
	 * arity so that overrides of generic methods are recognized as well.
	 */
	private static boolean mayOverride(JavaMethod method, String basePackage) {
		JavaClass owner = method.getOwner();
		List<JavaClass> supertypes = Stream.concat(
						owner.getAllRawSuperclasses().stream(),
						owner.getAllRawInterfaces().stream())
				.toList();
		for (JavaClass supertype : supertypes) {
			if (!supertype.isFullyImported()) {
				if (!isJdkType(supertype) || jdkTypeDeclares(supertype, method)) {
					return true;
				}
				continue;
			}
			boolean external = !ArchitectureRuleSupport.isInBasePackage(
					supertype.getPackageName(), basePackage);
			for (JavaMethod candidate : supertype.getMethods()) {
				if (isOverriddenBy(candidate, method)
						&& (external || isReportedSetter(candidate))) {
					return true;
				}
			}
		}
		return false;
	}

	private static boolean isOverriddenBy(JavaMethod candidate, JavaMethod method) {
		Set<JavaModifier> modifiers = candidate.getModifiers();
		boolean visible = modifiers.contains(JavaModifier.PUBLIC)
				|| modifiers.contains(JavaModifier.PROTECTED)
				|| candidate.getOwner().getPackageName()
				.equals(method.getOwner().getPackageName());
		return visible
				&& !modifiers.contains(JavaModifier.PRIVATE)
				&& !modifiers.contains(JavaModifier.STATIC)
				&& candidate.getName().equals(method.getName())
				&& candidate.getRawParameterTypes().size()
				== method.getRawParameterTypes().size();
	}

	private static boolean isReportedSetter(JavaMethod method) {
		return SETTER_NAME.matcher(method.getName()).matches()
				|| writesOwnField(method, method.getName());
	}

	// JDK types are not imported when missing dependencies are not resolved, so
	// they are inspected by reflection; a type that cannot be reflected is
	// treated as uninspectable.
	private static boolean isJdkType(JavaClass type) {
		return type.getName().startsWith("java.");
	}

	private static boolean jdkTypeDeclares(JavaClass type, JavaMethod method) {
		try {
			return reflectedHierarchyDeclares(type.reflect(), method);
		} catch (RuntimeException | LinkageError unavailable) {
			return true;
		}
	}

	private static boolean reflectedHierarchyDeclares(Class<?> type, JavaMethod method) {
		Deque<Class<?>> pending = new ArrayDeque<>(List.of(type));
		Set<Class<?>> visited = new HashSet<>();
		while (!pending.isEmpty()) {
			Class<?> current = pending.pop();
			if (!visited.add(current)) {
				continue;
			}
			for (Method candidate : current.getDeclaredMethods()) {
				int modifiers = candidate.getModifiers();
				if ((Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers))
						&& !Modifier.isStatic(modifiers)
						&& candidate.getName().equals(method.getName())
						&& candidate.getParameterCount() == method.getRawParameterTypes().size()) {
					return true;
				}
			}
			if (current.getSuperclass() != null) {
				pending.push(current.getSuperclass());
			}
			pending.addAll(List.of(current.getInterfaces()));
		}
		return false;
	}

	private static ArchCondition<JavaClass> beCreatedExplicitly() {
		return new ArchCondition<>("be created explicitly") {
			@Override
			public void check(JavaClass item, ConditionEvents events) {
				String name = item.getName();
				String stereotype = item.isAnnotatedWith(SERVICE) ? "@Service"
						: item.isAnnotatedWith(COMPONENT) ? "@Component" : null;
				if (stereotype != null) {
					events.add(SimpleConditionEvent.violated(item, name + " is annotated with "
							+ stereotype + "; register it with a @Bean method in a @Configuration class"));
				}
				if (item.isAnnotatedWith(COMPONENT_SCAN) || item.isAnnotatedWith(COMPONENT_SCANS)) {
					events.add(SimpleConditionEvent.violated(item, name
							+ " enables component scanning; register beans with @Bean methods or @Import"));
				}
				if (item.isAnnotatedWith(ArchitectureRuleSupport.SPRING_BOOT_APPLICATION)) {
					events.add(SimpleConditionEvent.violated(item, name
							+ " enables component scanning through @SpringBootApplication;"
							+ " use @SpringBootConfiguration with @EnableAutoConfiguration"));
				}
			}
		};
	}

	private static ArchCondition<JavaClass> beTheOnlyConfigurationInTheirPackage() {
		return new ArchCondition<>("be the only configuration in their package") {
			private final Map<String, Integer> configurationsPerPackage = new HashMap<>();

			@Override
			public void init(Collection<JavaClass> configurations) {
				configurationsPerPackage.clear();
				for (JavaClass configuration : configurations) {
					configurationsPerPackage.merge(configuration.getPackageName(), 1, Integer::sum);
				}
			}

			@Override
			public void check(JavaClass item, ConditionEvents events) {
				String packageName = item.getPackageName();
				if (configurationsPerPackage.getOrDefault(packageName, 0) > 1) {
					events.add(SimpleConditionEvent.violated(item, item.getName()
							+ " shares package " + packageName + " with other @Configuration classes;"
							+ " keep one top-level @Configuration per package by splitting the package,"
							+ " merging the configurations, or @Import-ing a plain class. Nesting does"
							+ " not help: a nested configuration found by scanning ignores its outer"
							+ " class's conditions"));
				}
			}
		};
	}

	/**
	 * Sums the {@code @Bean} methods of each top-level class and its nested
	 * classes, and reports only top-level classes. Exceptions are matched against
	 * the top-level class, so naming a nested class does not lower the total.
	 */
	private static ArchCondition<JavaClass> declareAtMostBeanMethodsWithNestedClasses(
			int limit, DescribedPredicate<JavaClass> excepted) {
		return new ArchCondition<>("declare at most " + limit + " @Bean methods with their nested classes") {
			private final Map<JavaClass, Integer> beanMethodsPerTopLevelClass = new HashMap<>();

			@Override
			public void init(Collection<JavaClass> classes) {
				beanMethodsPerTopLevelClass.clear();
				for (JavaClass javaClass : classes) {
					int beanMethods = Math.toIntExact(javaClass.getMethods().stream()
							.filter(method -> method.isAnnotatedWith(ArchitectureRuleSupport.BEAN))
							.count());
					if (beanMethods > 0) {
						beanMethodsPerTopLevelClass.merge(
								topLevelClass(javaClass), beanMethods, Integer::sum);
					}
				}
			}

			@Override
			public void check(JavaClass item, ConditionEvents events) {
				int beanMethods = beanMethodsPerTopLevelClass.getOrDefault(item, 0);
				if (beanMethods > limit && !excepted.test(item)) {
					events.add(SimpleConditionEvent.violated(item, item.getName() + " declares "
							+ beanMethods + " @Bean methods with its nested classes, more than the"
							+ " configured limit; split its @Bean methods across smaller classes"));
				}
			}
		};
	}

	private static JavaClass topLevelClass(JavaClass javaClass) {
		JavaClass current = javaClass;
		while (current.getEnclosingClass().isPresent()) {
			current = current.getEnclosingClass().get();
		}
		return current;
	}

	private static ArchCondition<JavaClass> notBeBuilders() {
		return new ArchCondition<>("not be builders") {
			@Override
			public void check(JavaClass item, ConditionEvents events) {
				if (item.getSimpleName().endsWith("Builder") || isBuilderType(item)) {
					events.add(SimpleConditionEvent.violated(item, item.getName()
							+ " is a builder; prefer a constructor or factory method"));
				}
			}
		};
	}

	private static DescribedPredicate<JavaClass> builderType() {
		return DescribedPredicate.describe("builder types", SwitchableRuleSupport::isBuilderType);
	}

	/**
	 * A builder type has a {@code build()} method that returns another type and
	 * at least one fluent method that returns the type itself.
	 */
	private static boolean isBuilderType(JavaClass type) {
		boolean builds = false;
		boolean fluent = false;
		for (JavaMethod method : type.getMethods()) {
			Set<JavaModifier> modifiers = method.getModifiers();
			if (modifiers.contains(JavaModifier.STATIC)
					|| modifiers.contains(JavaModifier.SYNTHETIC)
					|| modifiers.contains(JavaModifier.BRIDGE)) {
				continue;
			}
			boolean returnsItself = method.getRawReturnType().equals(type);
			if (method.getName().equals("build")
					&& method.getRawParameterTypes().isEmpty()
					&& !method.getRawReturnType().isPrimitive()
					&& !returnsItself) {
				builds = true;
			} else if (returnsItself) {
				fluent = true;
			}
		}
		return builds && fluent;
	}

	private static ArchCondition<JavaClass> haveNoStaticNonFinalFields() {
		return new ArchCondition<>("have no static non-final fields") {
			@Override
			public void check(JavaClass item, ConditionEvents events) {
				for (JavaField field : item.getFields()) {
					Set<JavaModifier> modifiers = field.getModifiers();
					if (modifiers.contains(JavaModifier.STATIC)
							&& !modifiers.contains(JavaModifier.FINAL)
							&& !modifiers.contains(JavaModifier.SYNTHETIC)) {
						events.add(SimpleConditionEvent.violated(field,
								field.getFullName() + " is a static non-final field"));
					}
				}
			}
		};
	}

	private static boolean isDefaultMethod(JavaMethod method) {
		Set<JavaModifier> modifiers = method.getModifiers();
		return !modifiers.contains(JavaModifier.ABSTRACT)
				&& !modifiers.contains(JavaModifier.STATIC)
				&& !modifiers.contains(JavaModifier.PRIVATE)
				&& !modifiers.contains(JavaModifier.SYNTHETIC);
	}

	private static ArchCondition<JavaClass> haveNoDefaultMethods() {
		return new ArchCondition<>("have no default methods") {
			@Override
			public void check(JavaClass item, ConditionEvents events) {
				List<JavaMethod> defaultMethods = item.getMethods().stream()
						.filter(SwitchableRuleSupport::isDefaultMethod)
						.toList();
				// Reflection needs resolvable supertypes, so it runs only when needed.
				if (defaultMethods.isEmpty()
						|| item.isAnnotatedWith(FunctionalInterface.class)
						|| item.reflect().isSealed()) {
					return;
				}
				for (JavaMethod method : defaultMethods) {
					events.add(SimpleConditionEvent.violated(method,
							method.getFullName() + " is a default interface method"));
				}
			}
		};
	}
}
