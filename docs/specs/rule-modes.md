# Rule Modes
Lets a consumer decide, per switchable architecture rule, whether its findings fail verification, are reported as architecture advisories, or are not checked, and exempt named classes from that one rule.

## Problem Statement

Most architecture rules are clear structural constraints, but some, such as the setter or builder rules, are matters of design judgement. A team may want such a rule enforced, reported as guidance without failing the build, or not checked at all, and may need to exempt a few legacy classes. ArchUnit has no notion of severity, and freezing tolerates known violations rather than expressing how strict a rule is.

## Solution

Selected rules are switchable and carry a rule mode: `FAIL`, `ADVISORY` or `OFF`. Rules in fail mode are part of the failing tier rules (`baseline(...)`, `domainOriented(...)`, `hexagonal(...)`), so their findings are architecture violations. Rules in advisory mode are returned by separate advisory rule sets (`baselineAdvisories(...)`, `domainOrientedAdvisories(...)`, `hexagonalAdvisories(...)`), so their findings are architecture advisories. Rules in off mode are not evaluated. Each switchable rule also takes its own rule exceptions. All other rules always fail.

## User Stories

### Story: Switchable rule enforced as failing
As a library consumer, I want to set a switchable rule to `RuleMode.FAIL`, so that its findings break verification like any other architecture rule.
The system SHALL include every switchable rule configured with `FAIL` in the failing rule of the selected level, so that its findings are reported as architecture violations.

#### Scenario: Setter rule set to fail
- **WHEN** a layout sets `setterMode(RuleMode.FAIL)` and an imported class under the base package has a public setter
- **THEN** checking `baseline(layout)` fails with a finding naming the setter

### Story: Switchable rule reported as advisory
As a library consumer, I want to run a switchable rule in advisory mode, so that I see its findings as guidance without failing the build.
The system SHALL leave every switchable rule configured with `ADVISORY` out of the failing rule of the level and include it only in that level's advisory rule set.

#### Scenario: Advisory finding does not fail the tier rule
- **WHEN** a layout sets `defaultMethodMode(RuleMode.ADVISORY)` and a domain interface has a default method
- **THEN** checking `domainOriented(layout)` passes
- **AND** checking `domainOrientedAdvisories(layout)` reports the default interface method

### Story: Switchable rule turned off
As a library consumer, I want to set a switchable rule to `RuleMode.OFF`, so that a design rule my system does not follow is not checked at all.
The system SHALL evaluate a switchable rule configured with `OFF` neither in the failing rule nor in the advisory rule set of any level.

#### Scenario: Static field rule off
- **WHEN** a layout sets `staticFieldMode(RuleMode.OFF)` and a class under the base package has a static non-final field
- **THEN** both `baseline(layout)` and `baselineAdvisories(layout)` pass for that class

### Story: Advisory rule sets per architecture level
As a library consumer, I want one advisory rule set per architecture level, so that I can evaluate advisories next to the failing rule of the level I chose.
The system SHALL offer `baselineAdvisories`, `domainOrientedAdvisories` and `hexagonalAdvisories`, each taking a base package or a layout, and each higher set SHALL include the advisory rules of the lower levels.

#### Scenario: Higher level advisories include lower level advisories
- **WHEN** a class under the base package has a public setter and the setter rule keeps its default mode
- **THEN** `baselineAdvisories`, `domainOrientedAdvisories` and `hexagonalAdvisories` for that base package all report it

#### Scenario: No advisory rules configured
- **WHEN** every switchable rule of a layout is set to `FAIL` or `OFF`
- **THEN** the advisory rule set of that layout passes on any imported classes

### Story: Advisories kept apart from violations
As a CI pipeline, I want architecture advisories reported separately from architecture violations, so that advisories never change the verification outcome.
The system SHALL never place an advisory rule in a failing tier rule, so the outcome of `baseline`, `domainOriented` and `hexagonal` depends only on rules in fail mode and rules that are not switchable.

#### Scenario: Default setter findings do not fail
- **WHEN** a class under the base package has a setter and no setter mode is configured
- **THEN** `hexagonal(basePackage)` passes for that class
- **AND** `hexagonalAdvisories(basePackage)` reports the setter

### Story: Same default rule mode at every level
As a library consumer, I want a switchable rule to keep the same default mode at every level, so that moving to a higher level does not silently change how strict that rule is.
The system SHALL default the setter and builder rules to `ADVISORY` and the static non-final field and interface default method rules to `FAIL` at every level where they apply.

#### Scenario: Defaults on a hexagonal layout
- **WHEN** a consumer creates a hexagonal layout from a base package without configuring modes
- **THEN** the setter mode is `ADVISORY`, the static field mode is `FAIL` and the default method mode is `FAIL`

### Story: Bean creation default mode rises with the level
As a library consumer, I want the bean creation rule to be stricter at higher levels unless I choose its mode, so that Level 1 adoption does not break Spring applications while Level 3 is protected.
The system SHALL default `beanCreationMode` to `OFF` at Level 1, `ADVISORY` at Level 2 and `FAIL` at Level 3, and an unconfigured mode SHALL take the default of the level a layout is promoted to.

#### Scenario: Level default after promotion
- **WHEN** a baseline layout without `beanCreationMode` is promoted to a hexagonal layout
- **THEN** the hexagonal layout uses `FAIL` for the bean creation rule

#### Scenario: Configured bean creation mode is kept
- **WHEN** a baseline layout sets `beanCreationMode(RuleMode.ADVISORY)` and is promoted to a hexagonal layout or copied with `toBuilder()`
- **THEN** the resulting layout still uses `ADVISORY` for the bean creation rule

### Story: Rule modes and exceptions kept on copy and promotion
As a library consumer, I want configured modes and exceptions to survive `toBuilder()` and promotion to a higher level, so that I configure each switchable rule once.
The system SHALL copy every configured rule mode and resolved rule exception list when a layout is copied or promoted to a higher level.

#### Scenario: Modes survive promotion
- **WHEN** a baseline layout sets `setterMode(RuleMode.FAIL)` and `staticFieldMode(RuleMode.ADVISORY)` and is promoted to a domain-oriented and then a hexagonal layout
- **THEN** the hexagonal layout reports the same setter and static field modes and exceptions

### Story: Rule modes reject null
As a library consumer, I want a null rule mode rejected, so that a missing value never silently disables or weakens a rule.
The system SHALL reject a null value passed to any switchable rule mode setter on a layout builder.

#### Scenario: Null setter mode
- **WHEN** a consumer calls `setterMode(null)` on a baseline layout builder
- **THEN** the call fails with a null pointer error

### Story: Rule exception by exact class name
As a library consumer, I want to exempt one class from one switchable rule by its fully qualified name, so that a known legacy class does not block or clutter verification.
The system SHALL exempt a class whose fully qualified name exactly matches a rule exception of that rule, with `{base}` replaced by the base package, and SHALL keep the class checked by every other rule.

#### Scenario: Exempt one class from the setter rule
- **WHEN** a layout sets `setterMode(RuleMode.FAIL)` and `setterExceptions("{base}.model.Account")` and only that class has setters
- **THEN** `baseline(layout)` passes
- **AND** the layout reports the exception as the resolved fully qualified name

### Story: Rule exception by package pattern
As a library consumer, I want to exempt a whole package or a name pattern from one switchable rule, so that legacy areas or test fixtures can be handled with one entry.
The system SHALL exempt classes whose package or fully qualified name matches a rule exception pattern, where `*` matches within one package segment and `..` matches any further segments.

#### Scenario: Exempt a package and its subpackages
- **WHEN** a layout sets `setterMode(RuleMode.FAIL)` and a setter exception covering the package of the class with setters followed by `..`
- **THEN** `baseline(layout)` passes

#### Scenario: Exempt classes by name suffix
- **WHEN** a layout sets `setterExceptions("{base}..*Account")`
- **THEN** classes ending in `Account` anywhere under the base package are exempt from the setter rule

### Story: Rule exception for a nested class
As a library consumer, I want to name a nested class in a rule exception, so that I can exempt a generated inner builder without exempting its outer class.
The system SHALL match rule exceptions against the binary name of a class, so a nested class is named with `$`, such as `Order$OrderBuilder`.

#### Scenario: Exempt a nested builder
- **WHEN** a layout sets `builderMode(RuleMode.FAIL)` and `builderExceptions("{base}.model.Order$OrderBuilder")`
- **THEN** `baseline(layout)` passes for that nested builder

### Story: Rule modes in the verification configuration
As a CI pipeline, I want to set rule modes and rule exceptions in the verification configuration, so that the CLI applies the same rule mode model as the library.
The system SHALL accept `fail`, `advisory` or `off` for each switchable mode key, read an unquoted YAML `off` as off, and reject any other value.

#### Scenario: Invalid mode value
- **WHEN** a verification configuration sets `setterMode: warn`
- **THEN** the configuration is rejected with a message that the mode must be fail, advisory, or off

#### Scenario: Unquoted off
- **WHEN** a verification configuration sets `builderMode: off` without quotes
- **THEN** the builder rule is not evaluated

## Implementation Decisions

- Selected rules are switchable with `FAIL`, `ADVISORY` or `OFF`; advisory findings are exposed as separate rule sets and never change the outcome; rules that existed before stay always-on. See ADR-0005
- The bean creation rule is the only switchable rule whose default mode depends on the level. See ADR-0008
- Advisories are never frozen; freezing tolerates known violations and is a different concern from severity. See ADR-0006
- The switchable rules today are the setter, static non-final field, builder and bean creation rules (all levels) and the interface default method rule (Level 2 and 3).
- A mode is selected per rule: the failing tier rule takes the rules in fail mode, the advisory set takes the rules in advisory mode, and a rule in off mode is never built.
- Rule exceptions are per rule; an exception never exempts a class from any other rule.
- `{base}` in a rule exception is replaced with the base package when the layout is built, and blank entries are ignored while entries with whitespace are rejected.
- Exception setters on layout builders replace the previous list; the verification configuration also offers `append` for exception keys, while mode keys are `replace` only.
- Lower-level modes and exceptions can be configured on a higher-level layout builder and are delegated to the lower-level snapshot.

## Testing Decisions

- Each switchable rule is tested in fail, advisory and off mode against fixture packages, checking both the failing tier rule and the advisory rule set.
- Default modes are asserted directly on layouts created from a base package, including the level-dependent bean creation default.
- Copy and promotion tests assert that configured modes and resolved exceptions survive `toBuilder()` and promotion, and that an unconfigured bean creation mode takes the higher level's default.
- Exception tests cover an exact fully qualified name, a package pattern, a `{base}..*Name` pattern and a nested class by binary name.

## Out of Scope

- Making rules that are not switchable configurable; they always fail unless a later decision widens this (ADR 0005).
- A warning outcome inside a JUnit assertion: consumers evaluate the advisory rule sets separately and decide what to do with the findings.
- Freezing advisories.

## Further Notes

- Unsure: an exception ending in `..` is a plain prefix match, so `{base}.legacy..` also exempts a sibling package such as `{base}.legacyimport`; it is unclear whether that is intended.
- Unsure: an exact class name exception does not exempt nested classes of that class; each nested class needs its own binary name, which tests show only for the builder rule.
- Unsure: ADR 0005 says only new rules are switchable; the code matches this, but which future rules become switchable is not recorded.
