# Dependency Boundaries
Keeps a system's dependencies pointing the intended way: no package cycles, no banned dependencies, inward direction between the domain, application, API, infrastructure and shared library groups, and no framework coupling in the core.

## Problem Statement

Package structure alone does not stop code from depending outward, forming cycles, or pulling framework types into domain and application code. Without executable checks, the domain layer and application layer slowly absorb infrastructure, API and framework concerns, and composition roots that legitimately wire everything together drown real problems in false positives.

## Solution

Each architecture level adds dependency rules over the configured package groups. Baseline checks package-slice cycles and explicit dependency bans. Domain-oriented adds direction between domain, application, API, infrastructure and shared library groups, limits framework use in domain classes to model annotations, and offers opt-in transaction annotation placement. Hexagonal adds onion direction and framework isolation of domain and application/core code. Spring composition roots are recognized by annotation name and get narrow, source-local exemptions; consumers can declare further pattern-pair exceptions.

## User Stories

### Story: Package-slice cycle check
As a library consumer, I want package cycles under my base package reported, so that package boundaries stay acyclic.
The system SHALL check every slice matching each cycle pattern for dependency cycles, using `basePackage.(**)` (one slice per package) by default, and SHALL replace the default when `cyclePatterns(...)` is configured.

#### Scenario: Two application packages depend on each other
- **WHEN** a class in `application.service.alpha` and a class in `application.service.beta` depend on each other under the default cycle pattern
- **THEN** the architecture rule reports a cycle violation

#### Scenario: Acyclic layout
- **WHEN** the imported classes form no package cycle
- **THEN** the cycle check passes

### Story: Ignored cycle dependencies
As a library consumer, I want to ignore specific edges in the cycle check, so that a known, accepted dependency does not fail every run.
The system SHALL drop dependencies whose source and target match a configured `ignoreCycleDependency(source, target)` pair from every cycle check, with `{base}` resolved in both patterns, and SHALL apply these pairs only to cycle checks.

#### Scenario: Ignored edge breaks a cycle
- **WHEN** a cycle exists only through an edge whose source and target match a configured cycle ignore
- **THEN** the cycle check passes

### Story: Explicit dependency bans with scoped exceptions
As a library consumer, I want to ban dependencies from chosen source packages to chosen target packages, so that project-specific boundaries such as a legacy package are enforced from Level 1.
The system SHALL report every direct dependency from a class in a ban's source packages to a class matching its banned packages, except dependencies matching one of that ban's own `ignoring(source, target)` pairs, and SHALL keep each ban's exceptions scoped to that ban.

#### Scenario: Banned dependency
- **WHEN** a class under a ban's source packages depends on a type under its banned packages
- **THEN** the architecture rule reports the dependency

#### Scenario: Scoped exception
- **WHEN** the only dependency into the banned packages matches the ban's `ignoring` pair
- **THEN** the ban passes

### Story: Domain and application point inward
As a library consumer, I want the domain layer and application layer kept free of outer dependencies from Level 2, so that business behavior does not depend on delivery or technical code.
The system SHALL reject dependencies from the domain group on the application/core, API, infrastructure or shared library groups, and from the application/core group on the API, infrastructure or shared library groups. Level 1 SHALL NOT check this direction.

#### Scenario: Domain depends on application
- **WHEN** a domain class depends on an application class under `domainOriented(...)`
- **THEN** the architecture rule reports the dependency

#### Scenario: Application depends on API
- **WHEN** an application class depends on an API class under `domainOriented(...)`
- **THEN** the architecture rule reports the dependency

#### Scenario: Baseline ignores direction
- **WHEN** the same domain-to-application dependency is checked with `baseline(...)`
- **THEN** no direction violation is reported

### Story: API and infrastructure stay apart
As a library consumer, I want API code kept off infrastructure and infrastructure kept off API code, so that inbound delivery and outbound mechanisms do not couple.
The system SHALL let API classes depend on application and domain classes but not infrastructure, and let infrastructure depend on domain and application but not API. At Level 3, inbound adapters SHALL count as API and outbound and mixed adapters as infrastructure.

#### Scenario: API translates into domain types
- **WHEN** an API class depends directly on a domain type
- **THEN** the direction check passes

#### Scenario: Inbound adapter uses infrastructure
- **WHEN** an inbound adapter depends on an infrastructure class under `hexagonal(...)`
- **THEN** the architecture rule reports the dependency

#### Scenario: Infrastructure depends on API
- **WHEN** an infrastructure class depends on an API class
- **THEN** the architecture rule reports the dependency

### Story: Shared library usable only outside the core
As a library consumer, I want technical code shared by API, infrastructure and adapter code in its own group, so that it is reusable at the edges without entering the core.
The system SHALL let API, infrastructure, adapter and composition-root code depend on the shared library package group, reject such dependencies from domain, application and port code, and default the group to `{base}.lib..` and `{base}.*.lib..` at Levels 2 and 3, set by `sharedLibPackages(...)`.

#### Scenario: Adapters use the shared library
- **WHEN** inbound and outbound adapters depend on a class in `lib` under `hexagonal(...)`
- **THEN** the architecture rule passes

#### Scenario: Core uses the shared library
- **WHEN** a domain class, an application service, or a driven port signature uses a class in `lib`
- **THEN** each dependency is reported as an architecture violation

### Story: Shared library is a leaf
As a library consumer, I want the shared library to depend on nothing else in my base package, so that it cannot become a back door between groups.
The system SHALL reject dependencies from shared library classes on any class under `basePackage..` outside the shared library group, SHALL allow dependencies on code outside the base package, and SHALL skip this check for composition roots inside the group.

#### Scenario: Shared library calls a domain type
- **WHEN** a class in `lib` calls a method on a domain class or an inbound adapter
- **THEN** the architecture rule reports each call

#### Scenario: Shared library uses only itself and external code
- **WHEN** a class in `lib` depends only on other `lib` classes and on JDK or third-party types
- **THEN** the leaf check passes

### Story: Model annotations allowed on domain classes
As a library consumer, I want configured model annotations allowed on domain classes, so that pragmatic domain-driven design can keep JPA, validation or Jackson metadata.
The system SHALL allow a domain class to depend on an annotation type from a model-framework package group when that annotation is placed on the class or one of its members, defaulting to JPA, Jakarta/Javax validation and Jackson annotation namespaces, set by `domainModelFrameworkPackages(...)`. Level 3 SHALL keep it.

#### Scenario: Annotated domain model
- **WHEN** a domain class carries an annotation from a configured model-framework namespace
- **THEN** both `domainOriented(...)` and `hexagonal(...)` pass

### Story: Runtime framework types rejected from domain classes
As a library consumer, I want runtime framework types kept out of domain code from Level 2, so that model convenience does not become framework coupling.
The system SHALL reject any domain-class dependency on a framework package that is not a model annotation used as metadata, including non-annotation types from an allowed model-framework namespace. Model-framework namespaces SHALL always count as framework packages, even when `frameworkDependencyPackages(...)` replaces the defaults.

#### Scenario: Runtime type from a model namespace
- **WHEN** a domain class depends on a non-annotation type from a configured model-framework namespace
- **THEN** `domainOriented(...)` reports the dependency

#### Scenario: Framework defaults replaced
- **WHEN** `frameworkDependencyPackages()` is configured with no values
- **THEN** Spring packages are not framework packages, but the model-framework namespaces are

### Story: Java SE javax packages are not frameworks
As a library consumer, I want only Jakarta and legacy Java EE `javax` roots treated as frameworks by default, so that core code can use Java SE APIs such as `javax.sql`.
The system SHALL default the framework package group to Spring, all `jakarta..` packages, Jackson and explicit legacy Java EE `javax` roots such as `javax.persistence..`, `javax.validation..`, `javax.servlet..` and `javax.transaction`, and SHALL NOT include `javax..` as a whole.

#### Scenario: Application service uses a Java SE javax type
- **WHEN** an application service depends on `javax.sql.DataSource` under `hexagonal(...)`
- **THEN** framework isolation passes

### Story: Opt-in transaction annotation placement
As a library consumer, I want to restrict a transaction annotation to chosen packages, so that transaction markers stay on application boundaries without the library assuming one transaction framework.
The system SHALL, only when `transactionAnnotation(...)` and `transactionPackages(...)` are configured, report every class or method declaration under `basePackage..` carrying that exact annotation outside those packages. Level 3 and `toBuilder()` copies SHALL keep it.

#### Scenario: Annotation in an application package
- **WHEN** `@Transactional` is configured for `{base}.application..` and an application service uses it
- **THEN** the placement check passes

#### Scenario: Annotation on an infrastructure class or method
- **WHEN** an infrastructure class, or one of its methods, carries the configured annotation
- **THEN** the architecture rule reports the declaration

### Story: Transaction configuration validated together
As a library consumer, I want incomplete or vague transaction configuration rejected when the layout is built, so that a typo cannot silently disable the check.
The system SHALL reject a layout that configures only one of `transactionAnnotation(...)` and `transactionPackages(...)`, or an empty package list, and SHALL reject an annotation name that is not an exact, qualified Java type name, such as a simple name or a wildcard.

#### Scenario: Annotation without packages
- **WHEN** a layout sets `transactionAnnotation(...)` but no transaction packages
- **THEN** building the layout fails with an illegal argument error

#### Scenario: Wildcard annotation name
- **WHEN** `transactionAnnotation("org.springframework.transaction.annotation.*")` is configured
- **THEN** the builder rejects the value

### Story: Level 3 onion direction
As a library consumer, I want onion direction checked at Level 3, so that adapters depend inward on the application/core and domain and never the other way.
The system SHALL check onion architecture with optional layers: the domain group as domain models, application plus ports as application services, and the effective API, outbound adapter and mixed adapter groups as three separate adapter layers that may not depend on each other.

#### Scenario: Application depends outward
- **WHEN** an application class depends on an adapter class under `hexagonal(...)`
- **THEN** the architecture rule reports the dependency

#### Scenario: Missing layers
- **WHEN** a system has no classes for some onion layers
- **THEN** the onion check still passes

### Story: Framework isolation of domain and application
As a library consumer, I want domain and application/core code free of framework dependencies at Level 3, so that business behavior can be tested without framework infrastructure.
The system SHALL reject dependencies from domain and application/core classes, ports included, on framework packages, except model annotations used as metadata and, when transaction placement is configured, the exact transaction annotation declared on a class or method inside a transaction package.

#### Scenario: Framework type in an application service
- **WHEN** an application service holds a framework type
- **THEN** `hexagonal(...)` reports the dependency

#### Scenario: Transaction annotation plus another framework type
- **WHEN** an application service in a transaction package carries the configured transaction annotation and also uses another framework type
- **THEN** only the other framework dependency is reported

### Story: Composition roots recognized by annotation name
As a library consumer, I want Spring bootstrap classes recognized as composition roots without a Spring dependency, so that the usual Spring Boot setups work as they are.
The system SHALL treat a class as a composition root when it is directly or recursively meta-annotated with `@Configuration`, `@SpringBootConfiguration` or `@SpringBootApplication`, matched by fully qualified annotation name.

#### Scenario: Direct and meta-annotated roots
- **WHEN** roots are annotated directly with `@SpringBootApplication` or `@SpringBootConfiguration`, or with a custom annotation meta-annotated with them, and wire an outbound adapter
- **THEN** `hexagonal(...)` passes with bean creation turned off

### Story: Composition-root exemptions are source-local
As a library consumer, I want only the root's own outgoing dependencies exempt, so that wiring is allowed while framework leakage in ordinary classes and explicit policies are still caught.
The system SHALL exclude composition roots from classification completeness and ignore their outgoing dependencies in direction, shared library leaf, onion, cycle and framework isolation checks. Targets and classes the root calls SHALL stay checked, and dependency bans SHALL still apply to roots.

#### Scenario: Root wires an adapter and framework objects
- **WHEN** a `@Configuration` class in the application group depends on an outbound adapter and framework types
- **THEN** `hexagonal(...)` passes

#### Scenario: Edge from a root closes a cycle
- **WHEN** a package cycle exists only through an outgoing dependency of a composition root
- **THEN** the cycle check passes

#### Scenario: Root-created service leaks a framework type
- **WHEN** an application service created by a composition root holds a framework type
- **THEN** the service is still reported

#### Scenario: Banned dependency from a root
- **WHEN** a dependency ban covers the root's package and the root depends on a banned adapter package
- **THEN** the architecture rule reports the dependency

### Story: Dependency direction ignores
As a library consumer, I want source and target patterns that may bypass direction checks, so that a documented exception needs no rule change.
The system SHALL skip dependencies whose source and target match an `ignoreDependency(source, target)` pair, configured as `dependencyDirectionIgnores`, in the Level 2 direction, shared library leaf and domain model framework checks and in Level 3 onion and framework isolation checks, resolving `{base}` in both patterns.

#### Scenario: Ignored shared library edges
- **WHEN** a shared library class depends on a domain class and an inbound adapter, and both edges are listed as dependency direction ignores
- **THEN** `hexagonal(...)` passes

## Implementation Decisions

- Direction and framework rules belong to the architecture level that introduces them and stay active at every higher level. See ADR-0001
- Composition roots are recognized by annotation name and their exemptions are source-local and non-transitive; dependency bans, bean, configuration, transaction, port and adapter rules stay active for them. See ADR-0004
- The shared library package group is outside the core, a leaf, and defaults to `lib` packages under the base package or a feature package. See ADR-0007
- Package patterns in cycle patterns, cycle ignores, dependency bans, direction ignores, framework namespaces and transaction packages accept the `{base}` token.
- Framework packages are matched by name from imported classes; the library has no Spring, JPA, Validation or Jackson runtime dependency.
- Model-framework namespaces are always added to the framework package group, so allowing an annotation namespace never removes it from framework checks.
- Level 3 runs the lower-level direction checks with effective groups: API plus inbound adapters, infrastructure plus outbound and mixed adapters, application plus ports.
- Empty source or target groups make the matching direction check a no-op.

## Testing Decisions

- Each rule is tested with small fixture packages that pass and fail, imported with ArchUnit and checked through the public tier factories.
- Failures are asserted on the full composite rule; shared library tests also assert on the reported dependency text.
- Composition-root tests cover direct and meta-annotated Boot roots, root-only cycles, ordinary cycles, dependency-ban preservation and a non-transitive framework leak.
- Transaction tests cover class and method placement, partial or invalid configuration, inheritance by Level 3 and promotion through `toBuilder()`.
- Layout tests check the shared library and framework package defaults and replace versus append behavior.

## Out of Scope

- Inferring transaction boundaries, atomicity or rollback behavior; the transaction check only enforces where the annotation is declared.
- Recognizing bootstrap annotations other than `@Configuration`, `@SpringBootConfiguration` and `@SpringBootApplication` as composition roots.
- A shared group that domain and application code may also use (a shared kernel).
- Treating all `javax..` packages as framework packages.
- Requiring API code or inbound adapters to enter only through application use cases.

## Further Notes

- Unsure: the glossary and ADR 0004 describe composition-root recognition as a Level 3 feature, but the code already ignores root edges in Level 1 cycle checks and exempts roots from Level 2 direction, shared library leaf and classification checks.
- Unsure: the Level 2 domain model framework check has no composition-root exemption, so a `@Configuration` class inside the domain group is reported there but not by Level 3 framework isolation; it is unclear whether this is intended.
- Unsure: the transaction placement check reads annotations on class and method declarations only; annotations on constructors or fields are not checked, and no test covers them.
- Unsure: dependency-ban and direction patterns match a target's package name or its fully qualified name, so an exact class name works as a banned target; this is not documented.
- Unsure: no test in either module uses `ignoreCycleDependency` or `cycleDependencyIgnores`, so the cycle-ignore story comes from the code alone.
