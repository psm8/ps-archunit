# Ports And Adapters

The Hexagonal (Level 3) port and adapter rules keep driving and driven ports visible, named and framework independent, and keep adapters wired to ports, package-private and inside configured adapter groups.

## Problem Statement

A dependency-inverted domain architecture depends on application-owned contracts. Without checks, port packages fill up with classes, ports get named inconsistently, framework or adapter types leak into port signatures, outbound adapters bypass the contracts they should implement, and adapter implementations become accidental public API or drift into packages no rule covers.

## Solution

The Hexagonal tier rule adds port and adapter rules on top of the lower tiers. Driving ports are non-sealed interfaces with the `UseCase` suffix in the inbound port group; driven ports are non-sealed interfaces with the `Port` suffix in the outbound port group. Ports must be public and their method signatures free of framework and adapter types and annotations. Directional outbound adapters must implement a driven port, adapter implementations must be package-private, and adapter-suffixed classes under adapter roots must sit in a configured adapter group. Mixed adapter groups support a direction-neutral layout without the outbound port requirement. Suffixes, port groups and adapter groups are configurable on the hexagonal layout.

## User Stories

### Story: Driving ports end with the UseCase suffix

As a library consumer, I want driving ports named consistently, so that application capabilities invoked from outside are easy to find.

The system SHALL require every non-sealed interface in the inbound port group (default `application.port.in`) to end with the configured use case suffix, `UseCase` by default.

#### Scenario: Wrongly named driving port
- **WHEN** a non-sealed interface `WrongInboundName` sits in `application.port.in`
- **THEN** the Hexagonal tier rule reports an architecture violation

#### Scenario: Correctly named driving port
- **WHEN** a public interface `PlaceOrderUseCase` sits in `application.port.in`
- **THEN** the port naming check passes

### Story: Driven ports end with the Port suffix

As a library consumer, I want driven ports named consistently, so that application-owned contracts for external capabilities are recognisable.

The system SHALL require every non-sealed interface in the outbound port group (default `application.port.out`) to end with the configured port suffix, `Port` by default.

#### Scenario: Wrongly named driven port
- **WHEN** a non-sealed interface `WrongOutboundName` sits in `application.port.out`
- **THEN** the Hexagonal tier rule reports an architecture violation

### Story: Port-suffixed types in port packages are interfaces

As a library consumer, I want a class named like a port rejected, so that ports stay contracts rather than implementations.

The system SHALL require every type in the inbound port group whose name ends with the use case suffix, and every type in the outbound port group whose name ends with the port suffix, to be an interface.

#### Scenario: Final class named like a driving port
- **WHEN** a final class `NotAUseCase` sits in `application.port.in`
- **THEN** the Hexagonal tier rule reports an architecture violation

### Story: Sealed boundary types allowed beside ports

As a library consumer, I want sealed result types and package-info in port packages, so that ports can return closed result hierarchies without naming them as ports.

The system SHALL exclude sealed interfaces and `package-info` from port naming, visibility and signature checks, while records and other types without the port suffix in port packages are not treated as ports.

#### Scenario: Sealed result interface in a port package
- **WHEN** a sealed interface `AuthenticationResult` with record permits sits in `application.port.in`
- **THEN** the Hexagonal tier rule passes

#### Scenario: Port package with package-info
- **WHEN** a port package contains a `package-info` class
- **THEN** it is not reported as a wrongly named port

### Story: Ports are public contracts

As a library consumer, I want ports to be public, so that adapters and composition roots in other packages can depend on them.

The system SHALL require every driving and driven port to be public.

#### Scenario: Package-private driven port
- **WHEN** a package-private interface `OrderRepositoryPort` sits in `application.port.out`
- **THEN** the Hexagonal tier rule reports an architecture violation

### Story: Framework-free port signatures

As a library consumer, I want port methods free of framework and adapter types, so that the port contract does not tie the application to an external mechanism.

The system SHALL report every port method whose involved types, method annotations or parameter declaration annotations come from the framework dependency namespaces or from any adapter group, naming the method and the offending type.

#### Scenario: Framework annotation on a port parameter
- **WHEN** a driving port declares `execute(@FrameworkParameter String value)` and that annotation is in a framework namespace
- **THEN** the Hexagonal tier rule reports that the method uses the annotation on a parameter

#### Scenario: Adapter annotation on a port parameter
- **WHEN** a driving port parameter is annotated with an annotation type from `adapter.in`
- **THEN** the Hexagonal tier rule reports an architecture violation

#### Scenario: No framework namespaces configured
- **WHEN** the framework dependency namespaces are empty
- **THEN** the port signature check is a no-op

### Story: Whole-port signature exceptions

As a library consumer, I want to exempt a named port from signature checks, so that a deliberate, documented exception does not block the build.

The system SHALL skip every signature check, including parameter annotation checks, for ports matching `portSignatureExceptions(...)` exact names or package patterns, with `{base}` resolved, and SHALL keep all other port rules active for them.

#### Scenario: Exempted port with an adapter parameter annotation
- **WHEN** `AdapterAnnotatedUseCase` is listed in `portSignatureExceptions` and its dependency on the adapter annotation is ignored
- **THEN** the Hexagonal tier rule passes

### Story: Custom port groups and suffixes

As a library consumer, I want to place ports in my own packages and pick my own suffixes, so that the port rules follow an existing naming scheme.

The system SHALL apply port rules to the configured `inboundPortPackages(...)` and `outboundPortPackages(...)` groups and the configured `useCaseSuffix`, `portSuffix` and `adapterSuffix`, treat configured port groups as application/core, and fall back to `UseCase`, `Port` and `Adapter` when a suffix is blank.

#### Scenario: Ports under a contract package
- **WHEN** inbound and outbound port groups are set to `contract.in..` and `contract.out..` and `CustomUseCase` sits in `contract.in`
- **THEN** the Hexagonal tier rule passes

### Story: Outbound adapters implement a driven port

As a library consumer, I want directional outbound adapters checked against driven ports, so that adapters cannot silently bypass application contracts.

The system SHALL require every class with the adapter suffix in the outbound adapter group to implement, directly or through a supertype, a non-sealed interface with the port suffix in the outbound port group, and SHALL skip this check when either group is empty.

#### Scenario: Unwired outbound adapter
- **WHEN** `UnwiredAdapter` in `adapter.out` implements no driven port
- **THEN** the Hexagonal tier rule reports that it does not implement an outbound port

#### Scenario: Wired outbound adapter
- **WHEN** package-private `InMemoryOrderAdapter` in `adapter.out` implements `OrderRepositoryPort`
- **THEN** the adapter wiring check passes

### Story: Adapter implementations are package-private

As a library consumer, I want adapter implementations hidden, so that they do not become accidental public API and are reached only through ports or composition roots.

The system SHALL require every class with the adapter suffix in an inbound, outbound or mixed adapter group to be package-private, except classes matching `nonAdapterClasses(...)` exact names or package patterns.

#### Scenario: Public adapter
- **WHEN** a public class `OrderControllerAdapter` sits in `adapter.in`
- **THEN** the Hexagonal tier rule reports an architecture violation

#### Scenario: Class listed as a non-adapter
- **WHEN** a public class ending in `Adapter` in an adapter group matches `nonAdapterClasses`
- **THEN** the visibility check does not report it

### Story: Adapters contained in configured adapter groups

As a library consumer, I want adapter implementations under adapter roots to sit in a configured adapter group, so that no adapter escapes the adapter rules.

The system SHALL require every class with the adapter suffix under `{base}.adapter..` or `{base}.*.adapter..` to reside in a configured inbound, outbound or mixed adapter group, and SHALL skip the check when no adapter group is configured.

#### Scenario: Adapter in an unconfigured adapter package
- **WHEN** `OrphanAdapter` sits in `adapter.other` with only `adapter.in` and `adapter.out` configured
- **THEN** the Hexagonal tier rule reports an architecture violation

#### Scenario: Feature-local adapter outside the configured groups
- **WHEN** `OrphanAdapter` sits in `feature.adapter.other`
- **THEN** the Hexagonal tier rule reports an architecture violation

### Story: Strict directional adapters by default

As a library consumer, I want separate inbound and outbound adapter groups by default, so that driving and driven sides of the hexagon stay apart.

The system SHALL default to inbound adapters under `adapter.in` and outbound adapters under `adapter.out` (direct and one-feature), with no mixed adapter group, treating inbound adapters as API code and outbound adapters as infrastructure code.

#### Scenario: Valid directional layout
- **WHEN** a system has a controller adapter in `adapter.in` calling a driving port and a package-private adapter in `adapter.out` implementing a driven port
- **THEN** the Hexagonal tier rule passes

#### Scenario: Feature-local directional layout
- **WHEN** adapters sit in `messaging.adapter.in` and `messaging.adapter.out`
- **THEN** the Hexagonal tier rule passes

### Story: Lax mixed adapters without a port requirement

As a library consumer, I want a direction-neutral adapter group, so that a system without directional adapter packages can still adopt Level 3.

The system SHALL treat classes in `mixedAdapterPackages(...)` as a third adapter layer and as infrastructure code, apply visibility and containment to them, and not require them to implement a driven port.

#### Scenario: Mixed adapter with no port
- **WHEN** package-private `MixedConnectorAdapter` sits in `adapter` with the lax adapter layout
- **THEN** the Hexagonal tier rule passes

#### Scenario: Mixed group beside directional groups
- **WHEN** `adapter.mixed..` is configured as a mixed adapter group next to the default directional groups
- **THEN** the Hexagonal tier rule passes

### Story: Component annotations are not package selectors

As a library consumer, I want `@Component`, `@Service` and my own stereotypes allowed in outer code, so that annotations never decide which architecture group a class belongs to.

The system SHALL classify classes only by configured package groups and SHALL not reject component annotations in API, adapter or infrastructure code under the Level 3 layer and port rules.

#### Scenario: Stereotypes in infrastructure
- **WHEN** classes annotated with `@Component`, `@Service` and a custom stereotype sit in an infrastructure group and the bean creation rule is off
- **THEN** the Hexagonal tier rule passes

## Implementation Decisions

- Port and adapter rules belong only to the Hexagonal tier; Levels 1 and 2 never require ports or adapters. See ADR-0001
- Composition-root exemptions do not relax port signature or adapter rules. See ADR-0004
- A port is recognised by group plus suffix plus being a non-sealed interface; sealed interfaces in port packages are boundary result types, not ports.
- Port signature checks reuse the domain-oriented framework dependency namespaces and add every adapter group as forbidden.
- Inbound adapters join the effective API group and outbound and mixed adapters join the effective infrastructure group for lower-tier checks; ports join application/core.
- Adapter rules match classes by the adapter suffix; classes without it in adapter groups are not checked for wiring, visibility or containment.
- Every port and adapter rule is a no-op when its groups are empty.
- Annotations are matched by name, so no framework runtime dependency is needed.

## Testing Decisions

- Tests drive the public tier factories and layout builders against imported fixture packages, one fixture package per passing or failing case.
- Each failing rule has a minimal invalid fixture (wrong names, non-interface port, parameter annotation, unwired adapter, adapter outside groups).
- Exceptions are tested by a fixture that fails without them and passes with them.

## Out of Scope

- Type-use annotations in port signatures are not inspected.
- Inbound adapters are not required to reach the domain through a driving port.
- Classifying classes by component annotations instead of package groups.

## Further Notes

- Unsure: no test covers a public adapter failing the visibility check alone or the `nonAdapterClasses` exemption; the stories rely on the rule code.
- Unsure: `nonAdapterClasses` exempts only from adapter visibility, not from outbound wiring or containment, which its name may suggest.
- Unsure: classes ending in the adapter suffix outside `adapter..` roots and outside adapter groups (for example in infrastructure) are not checked by any adapter rule.
- Unsure: the README says Level 3 checks "framework-free public port signatures", but the code checks all methods of the port interface, not only public ones.
