# Code Shape
Checks the shape of classes and interfaces under the base package: no setters, no static non-final fields, no builders, no default methods on core interfaces, and immutable boundary outputs.

## Problem Statement

Package and dependency rules say where code may live and what it may depend on, but not how its types are shaped. Setters, shared static state, builders that accept any subset of fields, and default methods that hide implementations in core contracts all weaken the guarantees the architecture levels are meant to protect. Types returned at a boundary should not be mutable. Some of these are clear defects; others are matters of design judgement that a team wants reported but not enforced.

## Solution

The Baseline tier carries a setter rule, a static non-final field rule, and a builder rule over every imported class under `basePackage..`, plus an always-failing boundary output shape rule over the configured `outputs` groups. The domain-oriented and hexagonal tiers add an interface default method rule over the domain and application/core groups. The setter, static field, builder, and default method rules are switchable, each with its own mode and rule exceptions; the output shape rule is not switchable. Findings name the offending method, field, or class so that a consumer can fix it directly.

## User Stories

### Story: Named setters reported
As a library consumer, I want methods named like setters to be reported, so that state changes go through behaviour instead of setters.
The system SHALL report every non-private, non-static method of a class under the base package whose name is `set` followed by an uppercase letter and that takes exactly one parameter, as "`<method>` is a setter". Private and static setters, getters, constructors, and behaviour methods are not reported.

#### Scenario: Public setter reported as an advisory by default
- **WHEN** a class under the base package declares `setName(String)` and the layout keeps the default `setterMode`
- **THEN** `baseline(layout)` passes and `baselineAdvisories(layout)` reports `Account.setName(java.lang.String) is a setter`

#### Scenario: Private and static setters ignored
- **WHEN** a class declares a private `setSecret(String)` and a static `setGlobalDefault(String)`
- **THEN** neither method is reported by the setter rule

### Story: Fluent setters reported
As a library consumer, I want fluent accessors that write a field to be reported, so that setters generated for fluent accessors do not slip through.
The system SHALL report a non-private, non-static, one-parameter method `x(T)` that writes the field `x` of its own class as "`<method>` is a fluent setter of field x". A same-named getter without a parameter is not reported.

#### Scenario: Fluent setter writing its own field
- **WHEN** a class declares `name(String)` that assigns its own field `name`, and a getter `name()`
- **THEN** the setter rule reports `Account.name(java.lang.String) is a fluent setter of field name` and does not report `name()`

### Story: Setter overrides of supertypes the system does not own
As a library consumer, I want setters that implement a framework or JDK contract to be exempt, so that I am not told to remove methods I cannot change.
The system SHALL exempt a setter that overrides a visible, non-static method of a supertype outside the base package, matching by name and parameter count, including generic methods. A package-private method in another package is not overridden. JDK supertypes are inspected by reflection when their classes are not imported.

#### Scenario: Override of a framework method
- **WHEN** a class in the base package implements a framework interface's `setBeanName(String)` and `setterMode(RuleMode.FAIL)` is set
- **THEN** `baseline(layout)` passes

#### Scenario: Package-private method in another package is not overridden
- **WHEN** a subclass in another package declares `setLevel(int)` with the same name as a package-private method of its base-package superclass
- **THEN** the setter rule reports `Sub.setLevel(int) is a setter`

### Story: Setter reported once at its base-package declaration
As a library consumer, I want a setter declared by a supertype in the base package to be reported only where it is declared, so that one design choice gives one finding.
The system SHALL report a setter at its declaration in a base-package supertype and exempt implementations that override it. An abstract fluent method is not itself reported, so the concrete fluent setters implementing it are reported.

#### Scenario: Interface setter reported, implementation exempt
- **WHEN** a base-package interface `Named` declares `setName(String)` and `NamedAccount` implements it
- **THEN** the setter rule reports `Named.setName(java.lang.String) is a setter` and does not report `NamedAccount.setName`

#### Scenario: Implementation of an abstract fluent method reported
- **WHEN** a base-package contract declares an abstract fluent method `name(String)` and `FluentAccount` implements it by writing its field `name`
- **THEN** the setter rule reports `FluentAccount.name(java.lang.String) is a fluent setter of field name`

### Story: Setters of classes with uninspectable supertypes treated as overrides
As a CI pipeline, I want setters whose supertype bytecode is missing to be skipped rather than reported, so that a partial classpath does not produce false findings.
The system SHALL treat every setter of a class as a possible override when one of its non-JDK supertypes was not imported, or when a JDK supertype cannot be reflected. Setters of classes whose supertypes are all inspectable are still reported when missing dependencies are not resolved.

#### Scenario: Inherited JDK method recognised without resolved dependencies
- **WHEN** missing dependencies are not resolved from the classpath and a class extends a JDK handler type, overriding `setFormatter` and declaring its own `setOwn(String)`
- **THEN** the setter rule reports `LogHandler.setOwn(java.lang.String) is a setter` and does not report `setFormatter`

### Story: Setter rule mode and exceptions
As a library consumer, I want to choose the setter rule's mode and exempt legacy classes, so that I can adopt the rule at my own pace.
The system SHALL run the setter rule in the mode set by `setterMode` (default `ADVISORY`) and skip classes matched by `setterExceptions`, given as exact class names or package patterns with `{base}` resolved. The CLI reads `setterMode` and `setterExceptions`.

#### Scenario: Excepted class passes in fail mode
- **WHEN** a layout sets `setterMode(RuleMode.FAIL)` and `setterExceptions("{base}.model.Account")`, and only `Account` has setters
- **THEN** `baseline(layout)` passes

### Story: Static non-final fields fail by default
As a library consumer, I want static non-final fields reported, so that shared mutable global state does not enter the system.
The system SHALL report every static, non-final, non-synthetic field of a class under the base package as "`<field>` is a static non-final field", in fail mode by default. Constants and enums pass. `staticFieldMode` and `staticFieldExceptions` change the mode and exempt classes.

#### Scenario: Mutable static counter fails the baseline
- **WHEN** a class under the base package declares `static int count`
- **THEN** `baseline(basePackage)` fails with `Counter.count is a static non-final field`

#### Scenario: Constants and enums pass
- **WHEN** the only static fields are `static final` constants and enum constants
- **THEN** `baseline(basePackage)` passes

#### Scenario: Static field rule as advisory
- **WHEN** a layout sets `staticFieldMode(RuleMode.ADVISORY)`
- **THEN** `baseline(layout)` passes and `baselineAdvisories(layout)` reports the static non-final field

### Story: Builders reported once per class
As a library consumer, I want each builder reported once with a fix, so that over-flexible construction APIs show without one finding per field.
The system SHALL report, once per class, every builder type and every class whose simple name ends in `Builder` as "`<class>` is a builder; prefer a constructor or factory method". A builder type has a parameterless non-static `build()` returning a non-primitive type other than itself and at least one non-static method returning itself.

#### Scenario: Generated builder reported once
- **WHEN** a class `Order` has a nested generated builder `Order$OrderBuilder` with fluent field methods and `build()`
- **THEN** `baselineAdvisories(basePackage)` reports `Order$OrderBuilder is a builder; prefer a constructor or factory method` exactly once and reports no fluent setter

#### Scenario: Builder recognised by shape without the name
- **WHEN** a class `InvoiceAssembler` has fluent methods returning itself and a `build()` returning another type
- **THEN** the builder rule reports `InvoiceAssembler is a builder`

#### Scenario: Build method without a result
- **WHEN** a class has a fluent method `step(String)` writing its own field and a `build()` that returns nothing
- **THEN** the builder rule does not report it and the setter rule reports `Workflow.step(java.lang.String) is a fluent setter`

### Story: Builder types skipped by the setter rule
As a library consumer, I want builder methods not to be reported as setters, so that a construction API is not confused with mutation.
The system SHALL skip builder types in the setter rule whatever the builder rule's mode. A class that matches only by its `Builder` name is not a builder type, so it keeps its setter findings.

#### Scenario: Name-only builder keeps setter findings
- **WHEN** a class `ResponseBuilder` has no builder shape and declares `setPrefix(String)`
- **THEN** the advisories report both `ResponseBuilder is a builder` and `ResponseBuilder.setPrefix(java.lang.String) is a setter`

#### Scenario: Builder rule off still skips builder setters
- **WHEN** a layout sets `builderMode(RuleMode.OFF)` and the only candidate setters are methods of a generated builder
- **THEN** `baselineAdvisories(layout)` passes

### Story: Builder rule mode and exceptions
As a library consumer, I want to choose the builder rule's mode and exempt specific builders, so that I can enforce it where it matters.
The system SHALL run the builder rule in the mode set by `builderMode` (default `ADVISORY`) and skip classes matched by `builderExceptions`, where a nested builder is named by its binary name. The CLI reads `builderMode` and `builderExceptions`.

#### Scenario: Excepted nested builder in fail mode
- **WHEN** a layout sets `builderMode(RuleMode.FAIL)` and `builderExceptions("{base}.model.Order$OrderBuilder")`
- **THEN** `baseline(layout)` passes

### Story: Default methods rejected on domain and application interfaces
As a domain modeler, I want default methods on core interfaces rejected, so that contracts in the core do not carry hidden implementations.
The system SHALL, at Level 2 and above, report each default method of an interface in the domain or application/core groups as "`<method>` is a default interface method", in fail mode by default. Level 1 does not check default methods, and the rule is a no-op when those groups are empty.

#### Scenario: Default methods in domain and application fail
- **WHEN** a domain interface declares default `withTax()` and an application interface declares default `findOrUnknown(String)`
- **THEN** `domainOriented(basePackage)` fails reporting both as default interface methods

#### Scenario: Baseline ignores default methods
- **WHEN** the same classes are checked with `baseline(basePackage)`
- **THEN** the check passes

### Story: Default methods on ports rejected at Level 3
As a library consumer, I want default methods on ports rejected too, so that driving and driven ports stay pure contracts.
The system SHALL, at Level 3, include the configured inbound and outbound port groups in the application/core groups checked by the interface default method rule, in both `hexagonal(...)` and `hexagonalAdvisories(...)`.

#### Scenario: Default method on a driven port
- **WHEN** a hexagonal layout sets `outboundPortPackages("{base}.contract..")` and `LoadOrderPort` there declares default `loadOrEmpty(String)`
- **THEN** `hexagonal(layout)` fails with `LoadOrderPort.loadOrEmpty(java.lang.String) is a default interface method`

### Story: Interfaces exempt from the default method rule
As a domain modeler, I want sealed and functional interfaces and outer-layer interfaces left alone, so that closed hierarchies and lambdas can keep their helper methods.
The system SHALL exempt sealed interfaces, interfaces annotated with `@FunctionalInterface`, static and private interface methods, and interfaces in API, infrastructure, and adapter groups from the interface default method rule. `defaultMethodMode` and `defaultMethodExceptions` change its mode and exempt classes.

#### Scenario: Exempt interfaces pass
- **WHEN** default methods appear only on a sealed domain interface, a `@FunctionalInterface` domain interface, or an infrastructure interface, and an application interface has only a static method
- **THEN** `domainOriented(basePackage)` passes

#### Scenario: Default method rule excepted by package
- **WHEN** a layout sets `defaultMethodExceptions("{base}.domain..", "{base}.application.OrderLookup")`
- **THEN** `domainOriented(layout)` passes for those interfaces

### Story: Immutable boundary output shape
As a library consumer, I want boundary outputs to be records or sealed interfaces, so that results crossing a boundary cannot be changed after they are returned.
The system SHALL require every class in the `outputs` groups (default `basePackage..`) whose simple name ends with `outputSuffix` (default `Output`) to be a record or a sealed interface, reporting others as "`<class>` is neither a record nor a sealed interface". This rule always fails and is not switchable.

#### Scenario: Sealed output interface passes
- **WHEN** a sealed interface `MessageOutput` permitting records lies under the base package
- **THEN** the output shape rule passes

#### Scenario: Mutable output class fails
- **WHEN** a plain class named `OrderOutput` lies in a configured `outputs` group
- **THEN** `baseline(layout)` fails with `OrderOutput is neither a record nor a sealed interface`

#### Scenario: Narrowed output groups
- **WHEN** a layout sets `outputs("{base}.*.api..")`
- **THEN** only classes ending with the output suffix in a feature's `api` package are checked

## Implementation Decisions

- Setters run in advisory mode by default and static non-final fields fail by default; both are switchable with their own rule exceptions. See ADR-0005
- Builders are found by shape or by a `Builder` name, reported once per class by their own advisory-by-default rule, and skipped by the setter rule; Lombok's `@Builder` is not used because it is absent from compiled classes. See ADR-0009
- The interface default method rule is new at Level 2, so it is switchable and fails by default. See ADR-0005
- Setter overrides are matched by name and parameter count rather than full signature, so overrides of generic methods are recognised.
- When a supertype cannot be inspected, its subclass's setters are treated as possible overrides; the rule prefers missing a finding to reporting one the consumer cannot fix.
- Sealed-interface checks load the class by reflection, and the default method rule does so only for interfaces that have default methods.
- The boundary output shape rule predates switchable rules and stays always-on.

## Testing Decisions

- Each rule is tested against small compiled fixture packages, asserting on the exact finding messages, since messages are part of the frozen-violation contract.
- Setter tests cover named and fluent setters, private and static methods, base-package and external supertypes, generic overrides, cross-package package-private methods, and runs without resolved missing dependencies.
- Builder tests cover generated nested builders, shape-only builders, name-only builders, a void `build()`, and fail, off, and exception settings.
- Default method tests cover Level 1 exclusion, domain and application interfaces, ports at Level 3, exempt interface kinds, and every mode with exceptions.

## Out of Scope

- Recognising builders by Lombok's `@Builder` annotation.
- Treating builder methods as setters.
- Checking default methods on interfaces in API, infrastructure, or adapter groups.
- Checking default methods at Level 1.
- Making the boundary output shape rule switchable.

## Further Notes

- Unsure: no test shows a failing boundary output; the "Mutable output class fails" scenario is read from the code, not from a test.
- Unsure: a blank `outputSuffix` falls back to `Output` instead of disabling the rule; emptying `outputs` is the only way to turn the output shape rule off, and no test covers that.
- Unsure: the setter rule also counts package-private and protected one-parameter methods as setters, while GLOSSARY.md says "non-private" and README says a setter is "non-static"; both agree with the code, but no test covers a protected setter.
- Unsure: `domainOrientedAdvisories(layout)` uses the declared application group only, while `domainOriented(layout)` uses the effective group; at Level 2 these are the same, so no difference was confirmed.
