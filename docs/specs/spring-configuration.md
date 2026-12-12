# Spring Configuration
Baseline architecture rules for Spring configuration: visibility of `@Configuration` and `@ConfigurationProperties` classes, lite configuration mode, the types `@Bean` methods expose, whether beans are created explicitly instead of by component scanning, and how many configurations and `@Bean` methods a package or class may hold.

## Problem Statement

Spring applications drift toward public configuration and properties classes, proxied inter-bean calls, beans that expose application-owned abstractions by accident, component scanning that silently activates whatever lands in a scanned package, and packages that collect several configurations or one oversized configuration, which hide where a bean is wired. These are structural choices that architecture verification can check from compiled classes, but a reusable library cannot force every consumer to depend on Spring or to adopt the strictest policy at every architecture level.

## Solution

The Baseline tier, and therefore every higher tier, finds Spring declarations by annotation name rather than by a configuration package selector, so no Spring dependency is needed. Configuration class visibility is unrestricted unless the layout opts into package-private enforcement; configuration properties are package-private by default; every `@Configuration` class must disable inter-bean proxying; `@Bean` methods are judged by their declared return type with an exact allowlist for application-owned interfaces. A switchable bean creation rule reports component scanning, and its default mode rises with the architecture level. Two more switchable rules, failing by default at every level, allow one top-level `@Configuration` per package and a limited number of `@Bean` methods per top-level class with its nested classes.

## User Stories

### Story: Unrestricted configuration class visibility by default
As a library consumer, I want public `@Configuration` classes accepted unless I opt in, so that common Spring layouts pass the Baseline without extra setup.
The system SHALL not check the visibility of `@Configuration` classes when the layout keeps the default `ConfigurationVisibility.UNRESTRICTED`.

#### Scenario: Public configuration class with default layout
- **WHEN** a public class annotated with `@Configuration(proxyBeanMethods = false)` is checked with `baseline(...)` and a default layout
- **THEN** no architecture violation is reported for its visibility

### Story: Opt-in package-private configuration classes
As a library consumer, I want to require package-private `@Configuration` classes with named exceptions, so that wiring stays internal to its package while deliberate entry points stay public.
The system SHALL, when `configurationVisibility(ConfigurationVisibility.PACKAGE_PRIVATE)` is set, report every class directly annotated with `@Configuration` that is not package-private, unless it matches `publicConfigurationClasses(...)`.

#### Scenario: Public configuration class under package-private policy
- **WHEN** the layout sets package-private configuration visibility and a public `@Configuration` class is imported
- **THEN** the rule "internal configuration classes are package-private" reports an architecture violation

#### Scenario: Listed public configuration class
- **WHEN** the same class's fully qualified name is passed to `publicConfigurationClasses(...)`
- **THEN** no architecture violation is reported for it

### Story: Configuration visibility carried across levels
As a library consumer, I want the chosen configuration visibility kept when I copy or promote a layout, so that tightening the policy once applies at every level.
The system SHALL keep the configured configuration visibility through `toBuilder()` and through promotion from a Baseline layout to a domain-oriented or hexagonal layout, and enforce it in `domainOriented(...)` and `hexagonal(...)`.

#### Scenario: Promoted package-private policy
- **WHEN** a Baseline layout with package-private configuration visibility is copied, promoted to domain-oriented and then hexagonal
- **THEN** each layout reports package-private visibility and a public `@Configuration` class fails at Level 2 and Level 3

### Story: Package-private configuration properties by default
As a library consumer, I want `@ConfigurationProperties` classes kept package-private by default, so that property bindings do not leak as public API of the system.
The system SHALL report every class annotated with `@ConfigurationProperties` that is not package-private, unless it matches `publicConfigurationProperties(...)`, independently of the configuration class visibility setting.

#### Scenario: Public properties class
- **WHEN** a public `@ConfigurationProperties` class is checked with a default layout or with package-private configuration visibility
- **THEN** the rule "internal configuration properties are package-private" reports an architecture violation

#### Scenario: Listed public properties class
- **WHEN** its fully qualified name is passed to `publicConfigurationProperties(...)`
- **THEN** no architecture violation is reported for it

### Story: Lite configuration mode
As a library consumer, I want every `@Configuration` class to set `proxyBeanMethods = false`, so that bean methods are not proxied and dependencies are passed explicitly.
The system SHALL report each class directly annotated with `@Configuration` whose `proxyBeanMethods` attribute is absent or true, naming the class as enabling inter-bean proxying.

#### Scenario: Default proxy mode
- **WHEN** a class is annotated with `@Configuration` without `proxyBeanMethods = false`
- **THEN** the rule "configuration uses proxyBeanMethods = false" reports that the class enables inter-bean proxying

#### Scenario: Lite configuration
- **WHEN** a class is annotated with `@Configuration(proxyBeanMethods = false)`
- **THEN** no architecture violation is reported by this rule

### Story: Configuration found by annotation, not by package
As a library consumer, I want configuration rules applied wherever configuration lives, so that I do not have to declare a configuration package group.
The system SHALL discover `@Configuration`, `@ConfigurationProperties`, and `@Bean` declarations by their annotation type names, without a configuration package selector and without a Spring runtime dependency in the library.

#### Scenario: Configuration in a non-standard package
- **WHEN** a valid `@Configuration` composition root lives in an arbitrary package under the base package and `baseline(...)` is checked
- **THEN** its configuration and bean rules are evaluated and the check passes

### Story: Concrete and external bean return types accepted
As a library consumer, I want `@Bean` methods returning concrete types, external interfaces, or functional interfaces accepted, so that ordinary wiring and framework contracts need no allowlist.
The system SHALL accept a `@Bean` method whose declared return type is a concrete class, an interface outside the base package, or an application-owned interface annotated with `@FunctionalInterface`.

#### Scenario: Valid bean returns
- **WHEN** a configuration class has `@Bean` methods returning a concrete application type, an external interface, and a `@FunctionalInterface` application interface
- **THEN** `baseline(...)` passes

### Story: Application-owned interface bean returns need an exact allowlist
As a library consumer, I want `@Bean` methods that expose application-owned interfaces to fail unless listed, so that application abstractions are exposed as beans only on purpose.
The system SHALL report a `@Bean` method whose declared return type is a non-functional interface whose package equals the base package or starts with it followed by a dot, unless the interface's exact fully qualified name is in `allowedApplicationInterfaceBeanTypes(...)`.

#### Scenario: Unlisted application interface
- **WHEN** a `@Bean` method returns an application-owned interface that is not listed
- **THEN** the rule "@Bean methods expose concrete types or explicitly allowed contracts" reports that the method returns an interface owned by the application

#### Scenario: Listed application interface
- **WHEN** that interface's fully qualified name is passed to `allowedApplicationInterfaceBeanTypes(...)`
- **THEN** the bean method passes, while a method returning a different unlisted application interface still fails

### Story: Bean interface allowlist rejects non-exact names
As a library consumer, I want invalid bean interface allowlist entries rejected when I build the layout, so that a broad pattern cannot silently allow many interfaces.
The system SHALL reject null, blank, untrimmed, simple, wildcard, and package-pattern values passed to `allowedApplicationInterfaceBeanTypes(...)` with an error.

#### Scenario: Pattern in the allowlist
- **WHEN** `allowedApplicationInterfaceBeanTypes("com.acme.orders..")`, `("com.acme.orders.*")`, `("OrderRepositoryPort")`, or `("")` is called on a builder
- **THEN** an `IllegalArgumentException` is thrown

### Story: Component scanning reported by the bean creation rule
As a library consumer, I want classes that rely on component scanning reported with the fix, so that beans are created explicitly and adding a module never activates code silently.
The system SHALL report classes under the base package directly annotated with `@Component` or `@Service` (register with a `@Bean` method), `@ComponentScan` or `@ComponentScans` (use `@Bean` methods or `@Import`), or `@SpringBootApplication` (use `@SpringBootConfiguration` with `@EnableAutoConfiguration`).

#### Scenario: Scanned classes
- **WHEN** the bean creation rule runs over classes annotated with `@Service`, `@Component`, `@ComponentScan`, `@ComponentScans`, and `@SpringBootApplication`
- **THEN** each class is reported once per annotation kind with the matching suggested change

### Story: Annotations building on Component are not reported
As a library consumer, I want my own stereotypes and Spring's derived annotations left alone, so that the rule targets only plain component scanning.
The system SHALL match only direct `@Component`, `@Service`, `@ComponentScan`, `@ComponentScans`, and `@SpringBootApplication` annotations, never annotation types themselves, and SHALL accept `@Bean` methods in classes annotated with `@SpringBootConfiguration`.

#### Scenario: Explicit wiring with an own stereotype
- **WHEN** a hexagonal layout checks a `@SpringBootConfiguration` class declaring a `@Bean` method and a class annotated with an own stereotype that is itself annotated with `@Component`
- **THEN** `hexagonal(...)` passes

### Story: Bean creation default rises with the level
As a library consumer, I want the bean creation rule's default mode to follow my architecture level, so that upgrading a Level 1 system does not break while a Level 3 system protects explicit wiring.
The system SHALL default `beanCreationMode` to `OFF` for Baseline layouts, `ADVISORY` for domain-oriented layouts, and `FAIL` for hexagonal layouts.

#### Scenario: Defaults per level
- **WHEN** default layouts are created with `BaselineLayout.of(...)`, `DomainOrientedLayout.of(...)`, and `HexagonalLayout.of(...)`
- **THEN** their bean creation modes are `OFF`, `ADVISORY`, and `FAIL`

#### Scenario: Findings per level
- **WHEN** the same scanned classes are checked at each level with default modes
- **THEN** Baseline reports nothing, domain-oriented reports them through `domainOrientedAdvisories(...)`, and `hexagonal(...)` fails

### Story: Configured bean creation mode survives promotion
As a library consumer, I want an explicitly configured bean creation mode kept when I promote or copy a layout, while an unconfigured one takes the new level's default.
The system SHALL keep a mode set with `beanCreationMode(...)` through `toBuilder()` and promotion, and SHALL apply the target level's default when no mode was set.

#### Scenario: Promoted configured mode
- **WHEN** a Baseline layout with `beanCreationMode(RuleMode.ADVISORY)` is promoted to hexagonal
- **THEN** the hexagonal layout's mode is `ADVISORY`

#### Scenario: Promoted default mode
- **WHEN** a default domain-oriented layout is promoted to hexagonal
- **THEN** the hexagonal layout's mode is `FAIL`

### Story: Bean creation exceptions
As a library consumer, I want to exempt named classes such as my bootstrap application from the bean creation rule, so that I can adopt it incrementally.
The system SHALL skip classes matching `beanCreationExceptions(...)` in the bean creation rule only, with `{base}` resolved, and keep reporting all other scanned classes.

#### Scenario: Exempted application class
- **WHEN** a hexagonal layout sets `beanCreationExceptions("{base}.app.OrdersApplication")`
- **THEN** `OrdersApplication` is not reported while `OrderService` annotated with `@Service` still fails

### Story: One configuration per package
As a library consumer, I want at most one top-level configuration class per package, so that readers find where a bean is wired.
The system SHALL report each top-level class directly annotated with `@Configuration` in a package that holds more than one such class, one violation per class. Nested classes, Boot, auto and test configurations, configuration properties and excepted classes SHALL NOT be counted.

#### Scenario: two configurations in one package
- **WHEN** a package holds two top-level `@Configuration` classes
- **THEN** both classes are reported, each with its own message

#### Scenario: one configuration with nested configurations
- **WHEN** a package holds one top-level `@Configuration` class with nested `@Configuration` classes
- **THEN** no violation is reported

#### Scenario: configuration beside non-counted classes
- **WHEN** a package holds one `@Configuration` class plus a `@SpringBootConfiguration`, an `@AutoConfiguration`, a `@TestConfiguration` and a `@ConfigurationProperties` class
- **THEN** no violation is reported

#### Scenario: excepted configuration
- **WHEN** a package holds two `@Configuration` classes and one is listed as an exception
- **THEN** no violation is reported

### Story: Bean method limit
As a library consumer, I want a limit on `@Bean` methods per configuration, so that one oversized class cannot replace several configurations.
The system SHALL sum the `@Bean` methods declared by each top-level class and all its nested classes, whatever their annotation, and SHALL report the top-level class with its total when the total exceeds the configured limit, 15 by default.

#### Scenario: limit exceeded through nested classes
- **WHEN** a top-level class has two nested classes declaring 10 `@Bean` methods each
- **THEN** the top-level class is reported with a total of 20

#### Scenario: at the limit
- **WHEN** a top-level class and its nested classes declare 15 `@Bean` methods in total
- **THEN** no violation is reported

#### Scenario: custom limit
- **WHEN** the limit is set to 10 and a configuration declares 11 `@Bean` methods
- **THEN** the configuration is reported

#### Scenario: invalid limit
- **WHEN** the limit is set below 1
- **THEN** the layout is rejected

### Story: Configuration rule modes
As a library consumer, I want the configuration per package and bean method limit rules to fail by default with a switchable mode, so that breaking them is a conscious, recorded choice.
The system SHALL run both rules in fail mode at every level unless a mode is set, SHALL accept fail, advisory or off for each, and SHALL accept the same settings from the verification configuration.

#### Scenario: default at every level
- **WHEN** baseline, domain-oriented or hexagonal rules run without mode settings
- **THEN** violations of both rules fail the run

#### Scenario: advisory mode
- **WHEN** a rule is set to advisory
- **THEN** its findings appear as architecture advisories and do not fail the run

#### Scenario: verification configuration
- **WHEN** the verification configuration sets the modes, exceptions and limit
- **THEN** the runner applies them as the layout builder would

## Implementation Decisions

- Spring annotations are matched by fully qualified name, so the library has no Spring dependency and tests use local annotation stand-ins.
- Configuration, configuration-properties, lite-mode, and bean exposure rules always fail; they are not switchable.
- `@Configuration` visibility is unrestricted by default with opt-in package-private enforcement; `@ConfigurationProperties` visibility is package-private by default with its own allowlist. See ADR-0002
- Bean exposure uses only the declared `@Bean` return type and an exact fully qualified allowlist for application-owned interfaces; method bodies and port or use-case semantics are not inspected. See ADR-0002
- The bean placement check is replaced by a switchable bean creation rule matching direct annotations only, with a level-dependent default mode. See ADR-0008
- Composition-root exemptions do not relax any rule in this capability. See ADR-0004
- One top-level `@Configuration` per package and at most `maxBeanMethods` (default 15) `@Bean` methods per top-level class family, both failing by default at every level, counting only direct `@Configuration`. See ADR-0010
- The configuration per package rule counts a class's exact package, not its subtree, and skips classes also annotated as Boot, auto, test or properties configuration.
- Configuration per package reports each counted class with a message that names neither its siblings nor the count, so frozen findings survive when a sibling is removed.
- The bean method limit counts methods declared with `@Bean`, not inherited ones, and reports the top-level class with its total but not the limit; exceptions are matched on the top-level class.
- `maxBeanMethods` below 1 is rejected by the builder and the CLI.

## Testing Decisions

- Rules are tested against compiled fixture packages using stand-in Spring annotations, checking both passing and failing layouts.
- Bean exposure tests cover valid returns, an unlisted interface, an allowlisted interface, a different unlisted interface, and rejected allowlist values.
- Bean creation tests assert the exact finding text per annotation kind, level defaults, promotion behaviour, and exceptions.
- Configuration visibility tests cover the default, opt-in enforcement, the exception list, independence from properties visibility, and promotion.
- Configuration count and size tests cover level defaults, advisory and off modes, promotion, exceptions, nested and uncounted configurations, the limit boundary, a custom limit, and the exact finding text.

## Out of Scope

- Checking that `@Bean` methods are declared in a class directly annotated with `@Configuration`; the bean creation rule covers that concern instead.
- Reporting annotations that only build on `@Component`, such as `@Configuration`, `@RestController`, `@Repository`, or a system's own stereotypes.
- Inspecting `@Bean` method bodies or inferring port or use-case semantics from bean types.
- Requiring a configuration package group; configuration is found by annotation.
- Counting annotations built on `@Configuration`, inherited `@Bean` methods, or plain classes a configuration imports.

## Further Notes

- Unsure: no test asserts a violation for a `@Configuration` class without `proxyBeanMethods = false`; the behaviour is read from the code only.
- Unsure: README and the legacy spec call `publicConfigurationClasses(...)` and `publicConfigurationProperties(...)` exact allowlists, but the code accepts package patterns too and resolves `{base}`; code wins.
- Unsure: configuration visibility, lite-mode, and bean exposure rules apply to every imported class, not only those under the base package, unlike the bean creation rule; no test covers classes outside the base package.
- Unsure: `@Configuration` visibility and lite-mode rules match only direct `@Configuration` annotations, so classes annotated only with `@SpringBootConfiguration` or a meta-annotation are not checked; no test asserts this.
