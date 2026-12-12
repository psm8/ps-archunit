# ps-archunit

Reusable ArchUnit rules for Java 21 applications using layered, domain-oriented,
or ports-and-adapters architecture.

## Architecture tiers

The public factories are cumulative:

| Factory          | Level | Protects                                                                                          |
|------------------|-------|---------------------------------------------------------------------------------------------------|
| `baseline`       | 1     | cycles, explicit dependency bans, configuration, beans, and boundary outputs                      |
| `domainOriented` | 2     | Level 1 plus domain/application/API/infrastructure direction and model-only framework annotations |
| `hexagonal`      | 3     | Level 2 plus onion direction, framework isolation, ports, and adapters                           |

Choose the lowest tier that protects the system's likely changes. A higher
tier includes every lower-tier rule.

```java
import static io.github.psm8.archunit.DomainOrientedArchitectureRules.domainOriented;

domainOriented("com.acme.orders").check(CLASSES);
```

`strictHexagonal(String)` and `laxHexagonal(String)` remain available on
`HexagonalArchitectureRules` as Level 3 convenience factories. New code can
use `hexagonal` with either a base package or a configured `HexagonalLayout`.

## Install

Artifact coordinates:

```xml
<dependency>
    <groupId>io.github.psm8</groupId>
    <artifactId>ps-archunit</artifactId>
    <version>0.6.0</version>
    <scope>test</scope>
</dependency>
```

The library returns ArchUnit `ArchRule` objects. ArchUnit is therefore a
compile-visible dependency of the library and is available to the consumer's
architecture tests.

The repository also publishes `ps-archunit-cli`. The CLI owns YAML parsing;
SnakeYAML is not a dependency of the core `ps-archunit` JAR.
CLI coordinates: `io.github.psm8:ps-archunit-cli:0.6.0`.

## Architecture verification CLI

Repository contributors can build the executable shaded artifact:

```shell
mvn -B -pl ps-archunit-cli -am package
```

Example `architecture.yml`:

```yaml
schemaVersion: 1
tier: hexagonal
basePackage: com.acme.orders
hexagonal:
  adapterMode: strict
  replace:
    outputs: ["{base}.."]
    domain: ["{base}.domain.."]
    applicationPackages: ["{base}.application.."]
    apiPackages: ["{base}.api.."]
    infrastructurePackages: ["{base}.infrastructure.."]
    # configurationVisibility: packagePrivate
  append:
    dependencyDirectionIgnores:
      - source: "{base}.application.LegacyBridge"
        target: "{base}.api.LegacyController"
```

Run it against compiled bytecode:

```shell
java -jar ps-archunit-cli/target/ps-archunit-cli-0.6.0-all.jar \
  --config architecture.yml \
  --classes target/classes \
  --classpath dependency-a.jar \
  --classpath dependency-b.jar \
  --format text \
  --output architecture-report.txt
```

`--config` is required except with `--version`. `--classes` accepts directories
or JARs; it may be repeated and accepts comma-separated paths. Without it, the
runner uses existing `target/classes` and `target/test-classes`. Repeat
`--classpath` for additional JAR or directory inputs, or use
`--classpath-file` with one path per line. Every `--classes`, `--classpath`,
and `--classpath-file` entry is imported and checked as part of the effective
architecture input; these options are not resolution-only. `--format` defaults
to `text`; `json` emits stable
`version`, `tier`, `input`, `pass`, `violations`, and `advisories` fields.
Advisories never change `pass` or the exit code. Reports go to stdout unless
`--output` names a file. `--version` reads Maven artifact metadata.

### Freezing existing violations

`--freeze-store <dir>` tolerates violations already recorded in a violation
store and fails only on new ones. Commit the store directory to the consumer
repository. Create or re-record it explicitly with `--refreeze`:

```shell
java -jar ps-archunit-cli-0.6.0-all.jar --config architecture.yml \
  --freeze-store architecture-store --refreeze
```

A missing store fails the run with exit code `2` instead of being created
silently. The store has one entry per tier rule, keyed by its description, so
checks that a release adds to a tier rule report new violations under the
existing entry. A tier rule without an entry (after changing `tier` or
`basePackage`) has no frozen violations: all of its violations are new and
fail the run. The store is not changed; record them with `--refreeze` when
they are accepted.
Fixed violations drop out of the store automatically. Only violations are
frozen; advisories are always reported. Frozen entries are matched by
violation message text, so ps-archunit treats a reworded violation message as
a breaking change, as is rewording a tier's rule description, which keys the
store (see
[ADR 0006](docs/adr/0006-freezing-and-stable-violation-messages.md)).

The schema accepts `baseline`, `domainOriented`, and `hexagonal` tiers. Every
layout builder option is available under explicit `replace` and `append`
sections, including dependency-ban scoped exceptions and transaction policy.
`@Configuration` class visibility is unrestricted by default. Set
`replace.configurationVisibility` to the exact value `packagePrivate` to
enforce package-private configuration classes; `unrestricted` disables that
check. `@ConfigurationProperties` visibility remains package-private by
default and uses `publicConfigurationProperties` for exact exceptions.
Hexagonal `adapterMode` is `strict` or `lax`; lax mode clears directional
adapter defaults and uses mixed `adapter..` roots.

Switchable rules take a mode under `replace` (`fail`, `advisory`, or `off`)
and exceptions under `replace` or `append`:

```yaml
replace:
  setterMode: fail            # default: advisory
  staticFieldMode: fail       # default: fail
  defaultMethodMode: advisory # default: fail; domainOriented and hexagonal only
  builderMode: fail           # default: advisory
  beanCreationMode: advisory  # default: off / advisory / fail by tier
  configurationPerPackageMode: fail # default: fail
  beanMethodLimitMode: fail   # default: fail
  maxBeanMethods: 15          # default: 15; replace only
append:
  setterExceptions: ["{base}.config.LegacyProperties", "{base}.legacy.."]
  staticFieldExceptions: []
  defaultMethodExceptions: []
  builderExceptions: []
  beanCreationExceptions: ["{base}.OrdersApplication"]
  configurationPerPackageExceptions: ["{base}.legacy.."]
  beanMethodLimitExceptions: ["{base}.legacy.LegacyConfiguration"]
```

Exit codes:

- `0`: architecture passes;
- `1`: architecture violations;
- `2`: configuration, input, import, runtime, or reporting failure.

Consumer CI downloads the shaded artifact from Maven Central using the
coordinates and `all` classifier:

```shell
mkdir -p target/ps-archunit
mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy \
  -Dartifact=io.github.psm8:ps-archunit-cli:0.6.0:jar:all \
  -DoutputDirectory=target/ps-archunit
java -jar target/ps-archunit/ps-archunit-cli-0.6.0-all.jar \
  --config architecture.yml
```

GitHub Actions example (add to a consumer workflow):

```yaml
- name: Verify architecture
  run: |
    mkdir -p target/ps-archunit
    mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy \
      -Dartifact=io.github.psm8:ps-archunit-cli:0.6.0:jar:all \
      -DoutputDirectory=target/ps-archunit
    java -jar target/ps-archunit/ps-archunit-cli-0.6.0-all.jar \
      --config architecture.yml
```

GitLab CI example:

```yaml
architecture:
  image: maven:3.9.9-eclipse-temurin-21
  script:
    - mkdir -p target/ps-archunit
    - mvn -B org.apache.maven.plugins:maven-dependency-plugin:3.8.1:copy -Dartifact=io.github.psm8:ps-archunit-cli:0.6.0:jar:all -DoutputDirectory=target/ps-archunit
    - java -jar target/ps-archunit/ps-archunit-cli-0.6.0-all.jar --config architecture.yml
```

The snippets are consumer-side examples. Release publishing is handled by
`.github/workflows/publish-release.yml` when a GitHub Release is published
with a `v0.6.0` tag.

## Consumer package contract

Replace `com.acme.orders` with the consumer's root package:

```text
com.acme.orders.domain..
com.acme.orders.application..
com.acme.orders.api..
com.acme.orders.infrastructure..
com.acme.orders.application.port.in..
com.acme.orders.application.port.out..
com.acme.orders.adapter.in..
com.acme.orders.adapter.out..
```

The default selectors also include one-feature vertical variants:

```text
com.acme.orders.*.domain..
com.acme.orders.*.application..
com.acme.orders.*.api..
com.acme.orders.*.infrastructure..
com.acme.orders.*.application.port.in..
com.acme.orders.*.application.port.out..
com.acme.orders.*.adapter.in..
com.acme.orders.*.adapter.out..
```

This supports layouts such as
`com.acme.orders.messaging.domain` and
`com.acme.orders.messaging.adapter.out`. The `*` matcher represents exactly
one package segment; `..` matches descendants below that point.

`basePackage` must be a concrete Java package name. It cannot contain
wildcards or a trailing dot. Configured package patterns support the `{base}`
macro. It is replaced exactly with the configured base package when the layout
is built, so `{base}.*.application..` resolves to
`com.acme.orders.*.application..` for the base package above.

Level 2 declares API and infrastructure groups independently. Level 3
effectively treats inbound adapters as API code and outbound or mixed adapters
as infrastructure, and treats inbound and outbound ports as application/core.
Configuration is also infrastructure, but configuration rules find
`@Configuration`, `@ConfigurationProperties`, and `@Bean` declarations by
annotation rather than by a configuration package selector. `@Configuration`
visibility is unrestricted by default and can opt into package-private
enforcement; `@ConfigurationProperties` remains package-private by default.
API and inbound adapter code may depend on application and domain types, but
not on infrastructure types. This permits translation adapters to normalize
external representations without coupling delivery code to technical
mechanisms.

Bean exposure uses each `@Bean` method's declared return type. Concrete
application-owned types, external interfaces, and interfaces annotated with
`@FunctionalInterface` pass. Other application-owned interfaces fail unless
their exact fully qualified name is configured with
`allowedApplicationInterfaceBeanTypes(...)`. Selector values reject null, blank,
simple, wildcard, and package-pattern forms.

## Configured layouts

Each tier has its own immutable cumulative snapshot and mutable builder:

```java
BaselineLayout baseline = BaselineLayout.builder("com.acme.orders")
    .outputs("com.acme.orders.api..")
    .build();

DomainOrientedLayout domain = DomainOrientedLayout.builder(baseline)
    .applicationPackages("com.acme.orders.orders..") // replaces default
    .addApplicationPackages("com.acme.orders.shared..")
    .apiPackages("com.acme.orders.http..")
    .infrastructurePackages("com.acme.orders.persistence..")
    .domainModelFrameworkPackages(
        "jakarta.persistence..",
        "jakarta.validation..",
        "com.fasterxml.jackson.annotation..")
    .transactionAnnotation(
        "org.springframework.transaction.annotation.Transactional")
    .transactionPackages("com.acme.orders.application..")
    .dependencyBans(BaselineLayout.DependencyBan.of(
        "com.acme.orders.application..",
        "com.acme.orders.legacy.."))
    .build();

HexagonalLayout layout = HexagonalLayout.builder(domain)
    .inboundAdapterPackages("com.acme.orders.http.adapter..")
    .outboundAdapterPackages("com.acme.orders.persistence.adapter..")
    .build();

HexagonalArchitectureRules.hexagonal(layout).check(CLASSES);
```

API package customization belongs to `DomainOrientedLayout`. A hexagonal layout
inherits that snapshot through promotion and uses it internally, but does not
expose `apiPackages(...)` methods on its public API.

Level 1 defaults:

- Outputs: `basePackage..`
- Cycle pattern: `basePackage.(**)`

Standalone Level 2 defaults:

- Domain: `basePackage.domain..`, `basePackage.*.domain..`
- Application: `basePackage.application..`, `basePackage.*.application..`
- API: `basePackage.api..`, `basePackage.*.api..`
- Infrastructure: `basePackage.infrastructure..`,
  `basePackage.*.infrastructure..`
- Shared library: `basePackage.lib..`, `basePackage.*.lib..`
- Model framework namespaces: JPA, Jakarta/Javax validation, and Jackson annotations

Standalone Level 3 adds:

- Inbound ports: `basePackage.application.port.in..`,
  `basePackage.*.application.port.in..`
- Outbound ports: `basePackage.application.port.out..`,
  `basePackage.*.application.port.out..`
- Inbound adapters: `basePackage.adapter.in..`,
  `basePackage.*.adapter.in..`
- Outbound adapters: `basePackage.adapter.out..`,
  `basePackage.*.adapter.out..`

The `laxHexagonal` convenience factory uses
`basePackage.adapter..` and `basePackage.*.adapter..` as mixed adapter roots.

Each configurable package group has replacement and append semantics. For
example, domain-oriented API configuration uses `apiPackages(...)` to replace
the group and `addApiPackages(...)` to append paths.
The same pattern applies to `infrastructurePackages(...)`,
`sharedLibPackages(...)`, `domainModelFrameworkPackages(...)`, application
groups, adapter groups, `domain(...)`, and `outputs(...)`. Builders accepting a lower-tier layout copy
that snapshot; `toBuilder()` starts an independent builder.

Level 3 lower-layer checks use effective groups internally: declared API plus
inbound adapters; declared infrastructure plus outbound and mixed adapters;
and declared application plus inbound and outbound ports as application/core.
The hexagonal layout exposes the inherited API boundary through rule behavior,
not through a repeated public API selector.

The shared library group holds technical code, such as request correlation or
log field names, that API, infrastructure, and adapter code share. It is
outside the core: domain, application, and port classes may not depend on it,
and it may use frameworks. It is a leaf: its classes depend only on the group
itself and on code outside `basePackage..`. A composition root inside it keeps
its source-local exemption. Configure it with `sharedLibPackages(...)` or the
`sharedLibPackages` key; see
[ADR 0007](docs/adr/0007-shared-library-package-group.md). The default
`basePackage.*.lib..` also matches `lib` packages inside other groups, such as
`basePackage.domain.lib..`; such a class belongs to both groups and gets both
sets of rules.

For Level 2 and Level 3, every imported class in `basePackage..` must belong
to at least one configured domain, application/core, API, infrastructure, or
shared library group. An empty group remains a no-op when no in-scope class
uses it. Level 1 does not apply this completeness check. Group overlap is allowed, and imported
classes outside `basePackage..` are ignored by classification.

Model-framework allowances apply only to annotation types used as metadata on
domain classes. A runtime service, client, or other non-annotation type from
an allowlisted namespace is still rejected by `domainOriented` and
`hexagonal`.

Default framework isolation includes all `jakarta..` packages and explicit
legacy Java EE roots under `javax`, such as `javax.persistence..`,
`javax.validation..`, `javax.servlet..`, and `javax.transaction`. It does not
classify all `javax..` packages as frameworks because Java SE also provides
packages such as `javax.sql`, `javax.naming`, and `javax.lang.model`.

Transaction placement is an opt-in Level 2 policy. Configure both an exact
annotation type name with `transactionAnnotation(...)` and explicit package
patterns with `transactionPackages(...)`. The builder rejects partial
configuration. The rule checks declaration annotations on classes and methods
and only enforces placement; it does not infer transaction boundaries or
prove atomicity. Package patterns support the `{base}` macro.

Level 3 inherits the transaction policy from `DomainOrientedLayout`. When it
is configured, the exact transaction annotation is the only additional
framework annotation allowed on class or method declarations in the configured
packages for domain and application/core framework isolation. All other
framework dependencies remain violations.

Adapters are split into `inboundAdapterPackages(...)`,
`outboundAdapterPackages(...)`, and the direction-neutral third layer
`mixedAdapterPackages(...)`. Directional outbound adapters must implement an
outbound port. Mixed adapters preserve the lax compatibility behavior and do
not require an outbound port.

The library has no Spring, JPA, Validation, or Jackson runtime dependency.
Framework names are matched from imported ArchUnit classes.

Dependency bans accept arbitrary source groups and scoped exceptions:

```java
import java.util.List;

BaselineLayout.DependencyBan ban = BaselineLayout.DependencyBan
    .of(
        List.of("com.acme.orders.feature..", "com.acme.orders.workflow.."),
        List.of("com.acme.orders.legacy.."))
    .ignoring(
        "com.acme.orders.feature.LegacyBridge",
        "com.acme.orders.legacy.LegacyType");

BaselineLayout layout = BaselineLayout.builder("com.acme.orders")
    .dependencyBans(ban)
    .build();
```

## Rules by tier

### Level 1: `baseline`

- package-slice cycle checks;
- explicit dependency bans;
- unrestricted `@Configuration` classes by default, with opt-in package-private
  enforcement;
- package-private internal `@ConfigurationProperties` classes;
- lite Spring configuration (`proxyBeanMethods = false`);
- declared return-type exposure policy for `@Bean` methods;
- record or sealed-interface boundary outputs;
- switchable: no static non-final fields (default `FAIL`). The CLI also reads
  `target/test-classes` by default; exempt test fixtures with a pattern such
  as `{base}..*Test` in `staticFieldExceptions`;
- switchable: no non-private setters (default `ADVISORY`). A setter is a
  non-static method named `set` + uppercase letter with one parameter, or a
  fluent accessor `x(T)` that writes the field `x` (as generated by Lombok
  `@Accessors(fluent = true)`). An override is allowed when the overridden
  method is itself reported (a `set…` method or a concrete fluent setter of a
  supertype in the base package), or when it belongs to a supertype outside
  the base package. When a supertype's bytecode is not part of the run (such
  as a framework interface declaring `setValue`), every setter of that class
  is treated as a possible override and skipped. JDK supertypes are inspected
  by reflection instead; if reflection fails, they are treated the same way.
  Pass dependencies with `--classpath` or `--classpath-file` for a
  precise result. An abstract fluent method in the base package is not
  reported, so its implementations are. Supertypes excluded by
  `setterExceptions`, or not imported in a JUnit test, hide the setters that
  override them. Builder types are not checked for setters; the builder rule
  reports them;
- switchable: no builders (default `ADVISORY`). A builder type has a
  `build()` method that returns another type and at least one fluent method
  that returns the type itself, as Lombok `@Builder` generates. A class whose
  simple name ends in `Builder` is reported too, because the name promises
  the design pattern. Each is reported once: prefer a constructor or factory
  method (see [ADR 0009](docs/adr/0009-builder-rule.md));
- switchable: beans are created explicitly (default `OFF` at Level 1,
  `ADVISORY` at Level 2, `FAIL` at Level 3). Classes directly annotated with
  `@Component`, `@Service`, `@ComponentScan`, or `@SpringBootApplication` are
  reported with the change that fixes them. Annotations that only build on
  `@Component`, such as `@Configuration`, `@RestController`, `@Repository`, or
  your own stereotypes, are not reported (see
  [ADR 0008](docs/adr/0008-bean-creation-rule.md)). The CLI also reads
  `target/test-classes`; exempt test applications with
  `beanCreationExceptions`;
- switchable: one configuration per package (default `FAIL`). A package may
  hold at most one top-level class directly annotated with `@Configuration`.
  Nested classes, `@SpringBootConfiguration`, `@SpringBootApplication`,
  `@AutoConfiguration`, `@TestConfiguration`, and `@ConfigurationProperties`
  classes are not counted, also when they carry `@Configuration`, nor are
  excepted classes. Each configuration in a crowded package
  is reported on its own, so frozen entries survive when one is removed. Fix
  it by splitting the package, merging the configurations, or `@Import`-ing a
  plain class with `@Bean` methods from the package's one configuration. Do
  not nest configurations to get under the count: a nested configuration
  found by component scanning ignores its outer class's `@Conditional`
  annotations. The CLI also reads `target/test-classes`; exempt test
  configurations with `configurationPerPackageExceptions` (see
  [ADR 0010](docs/adr/0010-configuration-count-and-size-rules.md));
- switchable: bean method limit (default `FAIL`, limit 15 set with
  `maxBeanMethods`). The `@Bean` methods declared by a top-level class and
  all its nested classes are summed, whatever the class's annotation. An
  exception names the top-level class and covers its nested classes. The
  message includes the total, so a frozen entry fails again when the class
  grows. The CLI also reads `target/test-classes`; exempt large test
  configurations with `beanMethodLimitExceptions` (see
  [ADR 0010](docs/adr/0010-configuration-count-and-size-rules.md)).

### Level 2: `domainOriented`

- domain does not depend on application, API, infrastructure, or shared
  library;
- application does not depend on API, infrastructure, or shared library;
- shared library depends on nothing else in the base package;
- API may depend on application and domain, but not infrastructure;
- infrastructure does not depend on API;
- infrastructure may depend on domain and application;
- domain may use configured model annotations, but not runtime framework types.
- optionally, the configured transaction annotation may be used only on
  classes and methods in the configured transaction packages.
- every class under the base package belongs to at least one configured
  architecture group;
- switchable: interfaces in the domain and application groups have no default
  methods (default `FAIL`). Sealed interfaces and `@FunctionalInterface`
  types are exempt; API, infrastructure, and adapter interfaces are out of
  scope.

### Level 3: `hexagonal`

- all Level 1 and Level 2 rules;
- onion dependency direction;
- framework isolation for domain and application code;
- inherited opt-in transaction placement from `DomainOrientedLayout`;
- direct or recursively meta-annotated `@Configuration`,
  `@SpringBootConfiguration`, and `@SpringBootApplication` classes are
  recognized as composition roots;
- composition-root exemptions are source-local for classification completeness,
  domain direction, onion direction, package cycles, and framework assembly;
  referenced targets and all non-root classes remain checked;
- explicit dependency bans, bean exposure, configuration
  visibility, `proxyBeanMethods`, transaction placement, and port/adapter rules
  remain active;
- framework-free public port signatures, including parameter declaration
  annotations. Type-use annotations are outside this check;
- `UseCase` and `Port` naming and visibility;
- outbound adapter wiring, visibility, and containment;
- the composition-root exception is not transitive. It applies to the
  recognized root source, not to arbitrary domain or application classes it
  calls.
- inbound and outbound ports are classified as application/core, so the
  default-method rule covers them;
- every class under the base package belongs to at least one effective
  architecture group, including declared groups and adapter groups.

Component annotations are not package-layout selectors. The bean creation
rule reports `@Component` and `@Service`, but does not classify classes.

### Switchable rules

Switchable rules have a `RuleMode`: `FAIL`, `ADVISORY`, or `OFF`. Failing
rules are part of `baseline(...)`, `domainOriented(...)`, and `hexagonal(...)`.
Advisory rules are returned separately by `baselineAdvisories(...)`,
`domainOrientedAdvisories(...)`, and `hexagonalAdvisories(...)`. Each rule
accepts exceptions as exact fully qualified class names or package patterns
(see [ADR 0005](docs/adr/0005-switchable-rule-modes.md)). A nested class uses
its binary name, such as `{base}.model.Order$OrderBuilder`:

```java
HexagonalLayout layout = HexagonalLayout.builder("com.acme.orders")
    .setterMode(RuleMode.FAIL)
    .setterExceptions("{base}.config.LegacyProperties", "{base}.legacy..")
    .staticFieldMode(RuleMode.ADVISORY)
    .defaultMethodMode(RuleMode.OFF)
    .beanCreationMode(RuleMode.ADVISORY)
    .beanCreationExceptions("{base}.OrdersApplication")
    .builderExceptions("{base}..*TestDataBuilder")
    .configurationPerPackageExceptions("{base}.legacy..")
    .maxBeanMethods(10)
    .build();
```

Every switchable rule has the same default mode at every level, except the
bean creation rule: a layout that does not configure `beanCreationMode` uses
the default of its level, also after promotion to a higher level.

## Use in tests

The consumer owns class importing and test execution:

```java
package com.acme.orders.architecture;

import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.lang.EvaluationResult;
import org.junit.jupiter.api.Test;

import static io.github.psm8.archunit.HexagonalArchitectureRules.hexagonal;
import static io.github.psm8.archunit.HexagonalArchitectureRules.hexagonalAdvisories;

class ArchitectureTest {
    private static final String BASE_PACKAGE = "com.acme.orders";
    private static final JavaClasses CLASSES =
            new ClassFileImporter().importPackages(BASE_PACKAGE);

    @Test
    void hexagonal_architecture_holds() {
        hexagonal(BASE_PACKAGE).check(CLASSES);
    }

    @Test
    void report_architecture_advisories() {
        EvaluationResult advisories = hexagonalAdvisories(BASE_PACKAGE).evaluate(CLASSES);
        advisories.getFailureReport().getDetails().forEach(System.out::println);
    }
}
```

To tolerate existing violations in tests, wrap a rule in ArchUnit's
`FreezingArchRule.freeze(hexagonal(BASE_PACKAGE))` and commit the configured
violation store. ps-archunit adds no freezing API of its own.

Run in GitLab CI with the project's normal Maven test command:

```yaml
architecture:
  image: maven:3.9.9-eclipse-temurin-21
  script:
    - mvn -B verify
```

No CI file is included in this library.

## Architecture vocabulary

The tier owners are `BaselineArchitectureRules`,
`DomainOrientedArchitectureRules`, and `HexagonalArchitectureRules`. See
[ARCHITECTURE-HIERARCHY.md](ARCHITECTURE-HIERARCHY.md) for choosing among the
three architecture levels, [CONTEXT.md](CONTEXT.md) for the shared glossary,
and [docs/adr/0001-cumulative-architecture-rule-tiers.md](docs/adr/0001-cumulative-architecture-rule-tiers.md)
for the public API decision.

## Maven Central release

The POM contains Java 21, source/Javadoc, license, SCM, and Maven Central
metadata. Release profile `release` signs every artifact with GPG and publishes
through the Sonatype Central Portal.

The current release is `0.6.0`. Publish it by creating a GitHub Release with
tag `v0.6.0`. The publishing workflow requires these repository secrets:

- `MAVEN_CENTRAL_USERNAME`: Central Portal user-token username;
- `MAVEN_CENTRAL_TOKEN`: Central Portal user-token password;
- `MAVEN_GPG_PRIVATE_KEY`: ASCII-armored private signing key;
- `MAVEN_GPG_PASSPHRASE`: signing-key passphrase.

Publish the corresponding public GPG key to a public keyserver before creating
the release.

The workflow validates that the release tag matches the Maven project version
before running `mvn -Prelease deploy`.
