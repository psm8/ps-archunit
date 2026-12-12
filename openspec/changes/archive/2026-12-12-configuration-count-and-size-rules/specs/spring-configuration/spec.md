## ADDED Requirements

### Requirement: One configuration per package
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

### Requirement: Bean method limit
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

### Requirement: Configuration rule modes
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
