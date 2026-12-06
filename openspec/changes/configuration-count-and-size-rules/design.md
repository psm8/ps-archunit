# Design

## Context

Both rules join the existing switchable Baseline rules (setter, static field, bean creation, builder): one mode per rule, exact-name or package-pattern exceptions with `{base}` resolved, advisories via the separate advisory rule set, violations frozen by message text.

## Implementation Decisions

- One top-level `@Configuration` per package, at most `maxBeanMethods` (default 15) `@Bean` methods per top-level class family, both FAIL at every level. See ADR-0010
- Only direct `@Configuration` is counted, matched by annotation name like the bean creation rule; annotations built on `@Configuration` are not resolved. See ADR-0010
- Scope is classes under `basePackage..`; the package is the class's exact package, not its subtree.
- Configuration per package reports one violation per counted class with a message that names the class and package but not the other classes or the count, so frozen entries survive when a sibling is removed. The message names the fixes (split the package, merge, or `@Import` a plain class) and warns against nesting.
- Bean method limit counts methods declared directly with `@Bean`, not inherited ones, over the top-level class and its nested classes at any depth. It reports the top-level class with its total; the message names the total but not the limit, so a frozen entry breaks when the total changes; that is accepted, because growth should fail and a shrink below the limit removes the violation.
- Exceptions are matched against the top-level class for the bean method limit, so one exception covers the family; for configuration per package an excepted class is not counted.
- Builder options: `configurationPerPackageMode`, `configurationPerPackageExceptions`, `beanMethodLimitMode`, `beanMethodLimitExceptions`, `maxBeanMethods`. `maxBeanMethods` below 1 throws `IllegalArgumentException`. Domain-oriented and hexagonal layouts expose and copy them like the other switchable rules; explicitly set values survive promotion.
- The CLI accepts the same five keys in the baseline section and validates them like the existing mode and exception keys.
- Version 0.6.0; release notes mark the upgrade as breaking.

## Testing Decisions

- Test through the public factory seam (`baseline`, `domainOriented`, `hexagonal` and their advisory rule sets) against fixture packages, as `BeanCreationAndBuilderRulesTest` does.
- Fixtures: package with two configurations; one configuration with nested configurations; one configuration beside Boot, auto, test and properties classes; excepted configuration; class family of 10+10 bean methods; exactly 15; custom limit 10 with 11.
- Verify default FAIL at all three levels, ADVISORY moving findings to advisories, OFF silencing, promotion keeping explicit values, and invalid limit rejection.
- Assert message text for both rules, since it is the freezing contract.
- CLI: parser test for the five keys, including an unknown-value and invalid-limit failure.
- Run the existing ps-archunit fixtures through both rules; fix or except any fixture that now fails.

## Risks / Trade-offs

- [Upgrade breaks consumer builds] → release notes list mode, exceptions and `--freeze-store`.
- [Own annotations built on `@Configuration` escape the count] → documented gap, same as ADR-0008.
- [Plain `@Import`ed classes with `@Bean` methods escape the count] → intended composition; still bounded by the bean method limit.
