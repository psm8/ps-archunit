# One configuration per package, with a bean method limit

**Status:** Accepted

## Context

In real systems some packages collect five or more `@Configuration` classes.
Readers cannot tell which one wires a bean, and nothing stops the count from
growing. Spring sets no limit: its documentation allows one configuration
class or one per domain area. No mainstream rule set (Taikai, Spring Modulith,
spring-modulith-module-archunit) counts configuration classes; they check
naming and placement only. The only counting precedent found is one
configuration class per module, acting as the module's entry point.

A count alone is easy to game in two ways. Several configurations can be
merged into one oversized class. Or they can be nested inside one outer class,
which is a trap: a nested `@Configuration` found by component scanning is
processed with only its own `@Conditional` annotations, not its outer
class's.

## Decision

Add two switchable Baseline rules, both failing by default at every level:

- Configuration per package (`configurationPerPackageMode`,
  `configurationPerPackageExceptions`). At most one top-level class directly
  annotated with `@Configuration` per package. Nested classes,
  `@SpringBootConfiguration`, `@SpringBootApplication`, `@AutoConfiguration`,
  `@TestConfiguration` and `@ConfigurationProperties` classes are not counted,
  also when they carry `@Configuration`, nor are excepted classes. When a
  package has more than one, each of its configuration classes is reported
  with its own message, so freezing works per class.
- Bean method limit (`beanMethodLimitMode`, `beanMethodLimitExceptions`,
  `maxBeanMethods`, default 15). For each top-level class, the `@Bean`
  methods declared by the class and all its nested classes are summed. The
  rule applies to every class that declares `@Bean` methods, whatever its
  annotation.

A plain class with `@Bean` methods brought in by `@Import` from the package's
one configuration is not counted by the per-package rule. That is the
intended way to compose a package's wiring; the bean method limit still
applies to it.

## Considered options

- One configuration per module or feature root. Rejected: the library has no
  module boundary to detect, and the package is the unit a reader sees.
- No rule. Rejected: the library is strict by default, and every exception
  should be a conscious, recorded choice.
- One violation per package listing every class. Rejected: frozen violations
  match by message, so fixing one class would change the message and fail the
  build.
- Counting `@Bean` methods per class, nested classes separately. Rejected:
  splitting into nested classes would pass, which leads into the conditions
  trap above.
- A fixed limit. Rejected: the limit is a policy value; teams set it
  explicitly.

## Consequences

Upgrading fails for systems with several configurations in a package or with
large configuration classes until they split packages, merge or `@Import`
configurations, list exceptions, switch the mode, or freeze the violations.
The release notes call this out.

A system's own annotation built on `@Configuration` is not counted, the same
gap as the bean creation rule (ADR 0008).
