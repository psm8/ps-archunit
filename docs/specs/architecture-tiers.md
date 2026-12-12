# Architecture Tiers
Lets a library consumer pick one of three cumulative architecture levels (baseline, domainOriented, hexagonal) and describe the system's packages through layouts, builders, and package selectors.

## Problem Statement

Systems need different amounts of architecture investment. A thin infrastructure-centric service should not pay for hexagonal rules, while a dependency-inverted domain architecture needs every lower protection plus ports and adapters. Consumers also lay out packages differently (direct groups or feature-first), so the rule tiers need a package vocabulary that works with sensible defaults and can be changed without surprises.

## Solution

Three tier owners expose one rule per level: `baseline(...)` for Level 1, `domainOriented(...)` for Levels 1–2, and `hexagonal(...)` for Levels 1–3, each with a base-package factory and a typed-layout factory. `strictHexagonal(...)` and `laxHexagonal(...)` are Level 3 convenience factories. Each level has an immutable layout built by a mutable builder; higher-level builders copy a lower snapshot. Package groups default to a direct and a one-feature vertical variant, replacement methods drop the defaults, `add...` methods keep them. Selectors support a `{base}` token, `*` for one segment, and `..` for descendants. Levels 2 and 3 require every class under the base package to belong to a configured group.

## User Stories

### Story: Selecting the baseline level

As a library consumer, I want to check a system with `baseline(basePackage)` or `baseline(layout)`, so that an infrastructure-centric system gets only Level 1 protections.
The system SHALL apply only Level 1 rules for `baseline(...)`, without dependency direction, framework isolation, or classification completeness checks.

#### Scenario: Baseline ignores domain direction and unclassified classes
- **WHEN** a system whose application code depends outward, or whose classes sit outside any group, is checked with `baseline(basePackage)`
- **THEN** the check passes

### Story: Higher levels include every lower level

As a library consumer, I want `domainOriented(...)` and `hexagonal(...)` to include all rules of the levels below them, so that a stronger level never silently drops a lower protection.
The system SHALL evaluate the baseline rules inside `domainOriented(...)`, and the baseline and domain-oriented rules inside `hexagonal(...)`.

#### Scenario: Lower-level setting is enforced at a higher level
- **WHEN** a baseline layout opts into package-private configuration classes and is promoted to domain-oriented and hexagonal layouts
- **THEN** a public configuration class fails both `domainOriented(layout)` and `hexagonal(layout)`

#### Scenario: Level 2 direction applies at Level 3
- **WHEN** an inbound adapter depends on infrastructure and the system is checked with `hexagonal(basePackage)`
- **THEN** the check fails

### Story: Strict hexagonal convenience factory

As a library consumer, I want `strictHexagonal(basePackage)`, so that I get Level 3 with separate inbound and outbound adapter groups without building a layout.
The system SHALL make `strictHexagonal(basePackage)` behave exactly like `hexagonal(basePackage)`, using the default directional adapter groups, and SHALL not mark it deprecated.

#### Scenario: Strict accepts a feature-local slice
- **WHEN** a feature-first system with `feature.adapter.in`, `feature.adapter.out`, `feature.application`, and `feature.domain` packages is checked with `strictHexagonal(basePackage)`
- **THEN** the check passes

#### Scenario: Strict rejects adapters outside directional groups
- **WHEN** a class ending in `Adapter` lives under `adapter.other`
- **THEN** `strictHexagonal(basePackage)` fails

### Story: Lax hexagonal convenience factory

As a library consumer, I want `laxHexagonal(basePackage)`, so that a system without directional adapter packages can still use Level 3.
The system SHALL build `laxHexagonal(basePackage)` with no inbound or outbound adapter groups and with mixed adapter groups `basePackage.adapter..` and `basePackage.*.adapter..`, and SHALL not mark it deprecated.

#### Scenario: Lax accepts mixed adapters without outbound ports
- **WHEN** an adapter under `adapter` implements no outbound port and the system is checked with `laxHexagonal(basePackage)`
- **THEN** the check passes

#### Scenario: Lax still requires classification
- **WHEN** a class under the base package belongs to no group
- **THEN** `laxHexagonal(basePackage)` fails

### Story: Base package must be a concrete Java package

As a library consumer, I want an invalid base package rejected when a layout is built, so that a typo does not silently check nothing.
The system SHALL throw an illegal-argument error when the base package is null, blank, padded, ends with a dot, contains `..`, or contains a Java keyword, and SHALL accept non-ASCII Java identifiers.

#### Scenario: Malformed base packages fail fast
- **WHEN** `strictHexagonal` is called with `null`, `""`, `com.acme.orders.`, `com.acme.orders..bad`, or `com.class`
- **THEN** an illegal-argument error is thrown

#### Scenario: Unicode package is accepted
- **WHEN** `strictHexagonal("com.équipe")` is called
- **THEN** no error is thrown

### Story: Direct and one-feature vertical group defaults

As a library consumer, I want each package group to default to a direct and a one-feature variant, so that both direct and feature-first layouts work without configuration.
The system SHALL default domain, application, API, infrastructure, and shared library groups at Level 2, and inbound/outbound port and adapter groups at Level 3, to `basePackage.<name>..` and `basePackage.*.<name>..`; mixed adapters SHALL have no default.

#### Scenario: Hexagonal defaults for a base package
- **WHEN** `HexagonalLayout.of("com.acme.orders")` is built
- **THEN** the inbound port group is `com.acme.orders.application.port.in..` and `com.acme.orders.*.application.port.in..`, the outbound adapter group is `com.acme.orders.adapter.out..` and `com.acme.orders.*.adapter.out..`, and the mixed adapter group is empty

#### Scenario: Domain-oriented defaults exclude adapters
- **WHEN** `DomainOrientedLayout.of("com.acme.orders")` is built
- **THEN** the API group is `com.acme.orders.api..` and `com.acme.orders.*.api..`, with no adapter packages in it

### Story: Replace and add selector methods

As a library consumer, I want replacement methods to drop a group's defaults and `add...` methods to keep them, so that custom layouts are predictable.
The system SHALL replace a group's defaults and earlier values when its replacement method (for example `applicationPackages(...)`) is called, and SHALL append to the current group, defaults included, when its `add...` method (for example `addApplicationPackages(...)`) is called.

#### Scenario: Replace then add
- **WHEN** `applicationPackages("com.acme.orders.feature..")` is followed by `addApplicationPackages("com.acme.orders.shared..")`
- **THEN** the application group is exactly those two patterns

#### Scenario: Add only keeps defaults
- **WHEN** only `addInboundAdapterPackages("com.acme.orders.http..")` is called
- **THEN** the inbound adapter group contains both `com.acme.orders.adapter.in..` and `com.acme.orders.http..`

### Story: Selector entry validation

As a library consumer, I want malformed package patterns rejected while empty entries are skipped, so that a selector cannot match something unexpected.
The system SHALL reject a package pattern that is padded or contains whitespace, and SHALL skip null and blank entries passed to replacement or `add...` methods.

#### Scenario: Pattern with whitespace
- **WHEN** a dependency-ignore pair is given a source pattern containing a space
- **THEN** an illegal-argument error is thrown

### Story: Base token in package selectors

As a library consumer, I want to write `{base}` in selectors, so that custom patterns follow the base package without repeating it.
The system SHALL replace `{base}` exactly with the base package in package groups, outputs, dependency-ban sources, targets, and ignored pairs, and other configured patterns, before matching.

#### Scenario: Base token resolved in custom groups
- **WHEN** a hexagonal layout for `com.acme.orders` sets `domain("{base}.*.domain..")` and a dependency ban from `{base}.source..` to `{base}.forbidden..`
- **THEN** the layout reports `com.acme.orders.*.domain..`, `com.acme.orders.source..`, and `com.acme.orders.forbidden..`

### Story: One-segment star and descendant matching

As a library consumer, I want `*` to match one package segment and `..` to match descendants, so that one-feature patterns do not reach into nested features.
The system SHALL let `*` consume exactly one package segment and `..` match any descendant packages.

#### Scenario: Star matches one feature segment
- **WHEN** `com.acme.orders.messaging.domain.Order` and `com.acme.orders.messaging.shipping.domain.Order` are matched against `com.acme.orders.*.domain..`
- **THEN** the first matches and the second does not

### Story: Promoting a layout to a higher level

As a library consumer, I want to build a higher-level layout from a lower one, so that I configure each level once.
The system SHALL let `DomainOrientedLayout.builder(baseline)` and `HexagonalLayout.builder(domainOriented)` or `builder(baseline)` copy the lower snapshot, keep its settings, and leave the lower layout unchanged.

#### Scenario: Promotion does not mutate the source
- **WHEN** a baseline layout with outputs `com.acme.orders.result..` is promoted and the domain-oriented builder sets API packages
- **THEN** the baseline still reports only its outputs and the promoted layout reports both the outputs and the new API packages

### Story: Each layout exposes only its own level's selectors

As a library consumer, I want each layout to offer only the selectors its level owns, so that I cannot configure concepts the level does not check.
The system SHALL keep domain, API, adapter, and dependency-direction selectors off the baseline layout, and SHALL keep API package selectors off the hexagonal layout, which inherits them only through promotion.

#### Scenario: API group set before promotion
- **WHEN** a domain-oriented layout sets `apiPackages("com.acme.orders.http..")` and is promoted to a hexagonal layout
- **THEN** the hexagonal layout's API group is `com.acme.orders.http..`

### Story: Copying a layout with toBuilder

As a library consumer, I want `toBuilder()` on any layout, so that I can derive a variant without restating the configuration.
The system SHALL return from `toBuilder()` a builder holding every setting of the layout, so that building it without changes yields an equal configuration and defaults are not added twice.

#### Scenario: Settings survive a round trip
- **WHEN** a baseline layout with package-private configuration visibility is copied with `toBuilder().build()` at each level
- **THEN** every copy still reports package-private configuration visibility

### Story: Empty package groups are no-ops

As a library consumer, I want a group with no patterns to produce no checks, so that a partial system with missing layers stays checkable.
The system SHALL skip any rule whose source or target group is empty, and SHALL not report a missing layer as an architecture violation.

#### Scenario: Partial domain-oriented system
- **WHEN** a system containing only domain classes is checked with a domain-oriented layout whose API and infrastructure groups are emptied with `apiPackages()` and `infrastructurePackages()`
- **THEN** the check passes

#### Scenario: Lax level with missing layers
- **WHEN** the same domain-only system is checked with `laxHexagonal(basePackage)`
- **THEN** the check passes

### Story: Classification completeness at Levels 2 and 3

As a library consumer, I want every class under the base package to belong to a configured group at Levels 2 and 3, so that unclassified code cannot escape the direction rules.
The system SHALL report an architecture violation for each class under `basePackage..` that matches no domain, application/core, API, infrastructure, or shared library group, allowing overlaps and ignoring classes outside the base package.

#### Scenario: Unclassified class fails
- **WHEN** a class in `basePackage.orphan` is checked with `domainOriented(basePackage)` or `hexagonal(basePackage)`
- **THEN** the check fails with the class named as not belonging to an architecture package group

#### Scenario: Overlapping groups and outside classes
- **WHEN** the domain and application groups both cover `basePackage.domain..` and an imported class lives outside the base package
- **THEN** the check passes

#### Scenario: Ports and adapters count at Level 3
- **WHEN** ports live in custom `contract.in` and `contract.out` packages configured as port groups
- **THEN** they count as application/core and the check passes

### Story: Exact type selectors

As a library consumer, I want selectors that name a single type to accept only a fully qualified type name, so that a pattern is never mistaken for a type.
The system SHALL reject null, blank, padded, simple, wildcard, and package-pattern values in `allowedApplicationInterfaceBeanTypes(...)` and `transactionAnnotation(...)`.

#### Scenario: Simple or wildcard name rejected
- **WHEN** `allowedApplicationInterfaceBeanTypes("OrderRepositoryPort")` or `transactionAnnotation("org.springframework.transaction.annotation.*")` is called
- **THEN** an illegal-argument error is thrown

## Implementation Decisions

- Three tier owners, `baseline`, `domainOriented`, and `hexagonal`, each with base-package and typed-layout factories; higher tiers compose lower ones and never remove lower protections. See ADR-0001
- Layouts are immutable snapshots with mutable builders; higher builders copy lower snapshots instead of inheriting from them. See ADR-0001
- Level 3 treats inbound and outbound ports as application/core, inbound adapters as API, and outbound and mixed adapters as infrastructure when it applies Level 2 rules and classification. See ADR-0001
- The shared library group defaults to `lib..` variants from Level 2 and counts for classification completeness. See ADR-0007
- Base package and patterns are validated when the layout is built; exact type selectors are validated when set.
- Configuration and component annotations are found from annotations, not from package groups. See ADR-0001

## Testing Decisions

- Tests use the public rule factories against imported fixture packages, one fixture per valid or invalid tier behaviour.
- Layout defaults, `{base}` resolution, replace and add semantics, promotion, and `toBuilder()` are tested through the layouts' public getters.
- The public surface of each layout (which selectors exist) is tested by reflection.
- Validation of base packages, patterns, and exact type names is tested by expecting illegal-argument errors.

## Out of Scope

- Classification completeness at Level 1.
- Classifying classes outside `basePackage..`.
- Using component annotations or configuration classes as package selectors. See ADR-0001
- A required package named `core`; it is only an umbrella for domain and application.

## Further Notes

- Unsure: the library's own matcher (used for classification and exceptions) turns `..` into "any suffix", so `com.acme.orders.domain..` may also match a sibling such as `com.acme.orders.domainx`; no test covers this.
- Unsure: ADR-0001 lists the classification groups as domain, application/core, API, and infrastructure only; the code also counts the shared library group (ADR-0007), and this spec follows the code.
- Unsure: the legacy spec wanted strict and lax factories marked as compatibility API; the code keeps them as non-deprecated convenience factories, and this spec follows the code.
