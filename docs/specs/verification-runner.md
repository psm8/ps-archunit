# Verification Runner

The architecture verification runner is a standalone command-line tool that runs a selected architecture level against a system's compiled architecture input, driven by an external verification configuration, and reports the outcome for local or continuous-integration use.

## Problem Statement

The library returns ArchUnit rules, so using it otherwise needs consumer-written JUnit tests that import classes, build a layout in Java and rely on the test process exit status. Teams that want architecture verification as a plain CI step, without test glue, need a neutral entry point with a stable configuration format, a stable failure contract, and a way to adopt a stricter architecture level in a system that already has many architecture violations.

## Solution

A separate executable JAR reads a versioned YAML verification configuration, translates it into the same layout builders the Java API exposes, imports compiled classes and JARs without starting consumer code, evaluates the selected tier rule and its advisory rule set, and writes a text or JSON report. Exit codes separate a passing architecture, architecture violations, and runner failures. An optional committed violation store freezes existing architecture violations so only new ones fail the run.

## User Stories

### Story: Versioned verification configuration with a selected tier

As a CI pipeline, I want one YAML file that names the schema version, the architecture level and the base package, so that the architecture policy is versioned with the system.

The system SHALL require `schemaVersion: 1`, a `tier` of `baseline`, `domainOriented` or `hexagonal`, and a non-blank `basePackage`, and SHALL build the matching cumulative layout before any class is imported.

#### Scenario: Valid hexagonal configuration
- **WHEN** the configuration has `schemaVersion: 1`, `tier: hexagonal` and `basePackage: com.acme.orders`
- **THEN** the runner evaluates the Hexagonal tier rule for that base package

#### Scenario: Unsupported schema version or tier
- **WHEN** `schemaVersion` is not 1, or `tier` is not one of the three level names
- **THEN** the run stops with exit code 2 and a configuration error on stderr

### Story: Replace and append sections for layout options

As a library consumer, I want to replace or extend any layout builder option from YAML, so that the configuration expresses the same vocabulary as the Java layout builders.

The system SHALL accept `replace` and `append` sections at top level and nested under `baseline`, `domainOriented` and `hexagonal` (up to the selected tier), where `replace` sets an option and `append` adds to its defaults, and SHALL reject a key defined twice across the merged `replace` or `append` sections.

#### Scenario: Replace and append together
- **WHEN** `hexagonal.replace.sharedLibPackages` sets one pattern and `hexagonal.append.sharedLibPackages` adds another
- **THEN** the layout's shared library package group contains both patterns

#### Scenario: Same key in two replace sections
- **WHEN** `replace.outputs` and `baseline.replace.outputs` are both set
- **THEN** the run stops with exit code 2 reporting that `replace` defines `outputs` more than once

### Story: Unknown configuration keys are rejected

As a library consumer, I want typos and options from a higher level to be rejected, so that a mistaken configuration never silently weakens verification.

The system SHALL reject unknown top-level keys, unknown keys inside tier sections, and `replace` or `append` keys that do not belong to the selected tier or a lower one, before building the layout.

#### Scenario: Misspelled key
- **WHEN** the configuration contains `replace.outputz`
- **THEN** the run stops with exit code 2 and the error names the unknown key

#### Scenario: Higher-level key at a lower tier
- **WHEN** `tier` is `baseline` and `replace.domain` is set
- **THEN** the run stops with exit code 2 because `domain` is not a Baseline key

### Story: Scalar configuration keys support replace only

As a library consumer, I want single-valued options to be settable only by replacement, so that the meaning of each key is unambiguous.

The system SHALL reject `configurationVisibility`, `outputSuffix`, `transactionAnnotation`, `useCaseSuffix`, `portSuffix`, `adapterSuffix` and every switchable rule mode key when they appear under `append`, and SHALL reject values outside each key's allowed set.

#### Scenario: Rule mode under append
- **WHEN** `append.setterMode` is set
- **THEN** the run stops with exit code 2 reporting that `setterMode` supports replace only

#### Scenario: Invalid configuration visibility
- **WHEN** `replace.configurationVisibility` is neither `unrestricted` nor `packagePrivate`
- **THEN** the run stops with exit code 2

### Story: Hexagonal adapter mode in configuration

As a library consumer, I want to choose strict or lax adapter defaults in YAML, so that the runner covers both Level 3 convenience variants.

The system SHALL accept `hexagonal.adapterMode` of `strict` or `lax`, where `lax` clears the directional adapter defaults and uses mixed `{base}.adapter..` and `{base}.*.adapter..` roots before `replace` and `append` are applied, and SHALL reject any other value.

#### Scenario: Lax adapter mode
- **WHEN** `hexagonal.adapterMode` is `lax`
- **THEN** inbound and outbound adapter groups are empty and the mixed adapter group uses the `adapter..` roots

#### Scenario: Unknown adapter mode
- **WHEN** `hexagonal.adapterMode` is `loose`
- **THEN** the run stops with exit code 2

### Story: Compiled architecture input from classes and classpath

As a CI pipeline, I want to point the runner at compiled classes and dependency JARs, so that verification needs no source compilation and no application startup.

The system SHALL import every `--classes`, `--classpath` and `--classpath-file` entry as an architecture subject, accept directories and JARs, allow repeated and comma-separated `--classes`, and default to existing `target/classes` and `target/test-classes` when `--classes` is absent.

#### Scenario: Classpath entries are analysed
- **WHEN** a JAR is passed with `--classpath`
- **THEN** its classes are checked and its path appears in the report input list

#### Scenario: Classpath file
- **WHEN** `--classpath-file` names a file with one path per line, blank lines and `#` comment lines
- **THEN** each listed path is imported and blank and comment lines are skipped

### Story: Invalid or empty input fails the run

As a CI pipeline, I want missing or empty input to fail, so that a misconfigured job never passes by checking nothing.

The system SHALL exit with code 2 when an input path does not exist, is neither a directory nor a JAR, or when the effective input contains no class files, and SHALL suggest `--classpath` when a class needed by the analysed classes cannot be loaded.

#### Scenario: Missing input path
- **WHEN** `--classes` names a directory that does not exist
- **THEN** the run exits with code 2 naming the missing input

#### Scenario: Unresolvable supertype
- **WHEN** a checked interface extends a type that is not in the input
- **THEN** the run exits with code 2 and stderr asks to add the class with `--classpath`

### Story: Text and JSON verification reports

As a CI pipeline, I want a readable or machine-readable report, so that people and tools can both consume the outcome.

The system SHALL write a report with `version`, `tier`, `input`, `pass`, `violations` and `advisories`, as text by default or as JSON with `--format json`, to stdout or to the file named by `--output`, and SHALL reject other formats.

#### Scenario: JSON report of a passing architecture
- **WHEN** a passing system is verified with `--format json`
- **THEN** stdout holds one JSON object with `"pass":true` and an empty `violations` list

#### Scenario: Report written to a file
- **WHEN** `--output architecture-report.txt` is given
- **THEN** the report is written to that file instead of stdout

### Story: Architecture advisories listed without failing the run

As a library consumer, I want advisory findings in their own report list, so that I can see them without breaking the build.

The system SHALL evaluate the selected level's advisory rule set alongside the tier rule and list its findings under `advisories`, and architecture advisories SHALL never change `pass` or the exit code.

#### Scenario: Advisories only
- **WHEN** the system has architecture advisories but no architecture violations
- **THEN** the report lists them under `advisories`, `pass` is true and the exit code is 0

### Story: Exit codes for automation

As a CI pipeline, I want distinct exit codes, so that a job can tell an architecture failure from a broken setup.

The system SHALL exit with 0 when there are no architecture violations, 1 when there are architecture violations, and 2 for configuration, argument, input, import, class-loading or reporting failures, writing failure messages to stderr.

#### Scenario: Architecture violations
- **WHEN** the selected tier rule reports an architecture violation
- **THEN** the report has `pass` false and the exit code is 1

#### Scenario: Unknown option
- **WHEN** an unrecognised option such as `--colour` is passed
- **THEN** the run exits with code 2

### Story: Runner version without configuration

As a library maintainer, I want to print the runner version on its own, so that a CI log shows which rule release ran.

The system SHALL print the version read from the artifact metadata and exit with code 0 when `--version` is given, without requiring `--config`, and SHALL otherwise require `--config`.

#### Scenario: Version only
- **WHEN** the runner is started with only `--version`
- **THEN** it prints the version and exits with code 0

#### Scenario: Missing configuration
- **WHEN** the runner is started without `--config` and without `--version`
- **THEN** it exits with code 2 reporting that `--config` is required

### Story: Recording frozen violations with refreeze

As a library consumer, I want to record the current architecture violations in a committed store, so that I can adopt a stricter level and fail only on new violations.

The system SHALL, with `--freeze-store <dir> --refreeze`, record the current architecture violations of every tier rule in that directory and pass, SHALL tolerate recorded violations in later runs with `--freeze-store`, and SHALL reject `--refreeze` without `--freeze-store`.

#### Scenario: Refreeze then verify
- **WHEN** a system with violations is run with `--refreeze` and later with only `--freeze-store`
- **THEN** both runs exit with code 0 and the later report has `pass` true

#### Scenario: Refreeze without a store
- **WHEN** `--refreeze` is passed without `--freeze-store`
- **THEN** the run exits with code 2

### Story: Missing violation store fails the run

As a CI pipeline, I want a missing violation store to be an error, so that a lost or mistyped store path never re-records everything silently.

The system SHALL exit with code 2 when `--freeze-store` names a directory without a recorded store and `--refreeze` is not given, SHALL point to `--refreeze` in the message, and SHALL not create the store.

#### Scenario: Store directory absent
- **WHEN** `--freeze-store` names a directory that does not exist
- **THEN** the run exits with code 2, stderr mentions `--refreeze`, and no directory is created

### Story: Tier rule without a store entry checks against an empty baseline

As a library consumer, I want a tier rule missing from the store to report all its violations as new, so that changing `tier` or `basePackage` cannot hide violations.

The system SHALL treat a tier rule with no entry in an existing store as having no frozen violations, fail on all of its architecture violations, and leave the store unchanged until `--refreeze` is run.

#### Scenario: Different base package against an existing store
- **WHEN** a store recorded for one base package is used with another base package that has violations
- **THEN** the run exits with code 1, and a second identical run also exits with code 1

### Story: Only architecture violations are frozen

As a library consumer, I want architecture advisories always reported, so that freezing never hides guidance.

The system SHALL apply the violation store only to the tier rule, so architecture advisories are never recorded and are listed in every report.

#### Scenario: Frozen run with advisories
- **WHEN** a run uses `--freeze-store` and the system has architecture advisories
- **THEN** the advisories appear under `advisories` regardless of the store contents

## Implementation Decisions

- The runner is a separate module and executable shaded JAR sharing the core library's version; the core library stays free of YAML parsing. See ADR-0003
- The runner consumes compiled bytecode only and never starts consumer application code, Spring, tests, databases or network clients. See ADR-0003
- Every effective input entry, including classpath entries, is imported and checked as an architecture subject rather than used only for resolution. See ADR-0003
- Empty effective class input is a runner failure, not a pass. See ADR-0003
- The YAML configuration is a translation onto the public layout builders, so rule behaviour lives only in the core library and the schema must grow with new builder options. See ADR-0003
- Freezing uses a consumer-committed store with one entry per tier rule; a missing store fails, a missing entry means no frozen violations, and only `--refreeze` writes the store. See ADR-0006
- Violation message text and tier rule descriptions are a compatibility contract, because the store matches frozen violations by message and keys entries by rule description; changing either is a breaking change. See ADR-0006
- JUnit consumers freeze by wrapping the library's rules in `FreezingArchRule` themselves, as documented in the README; the library adds no freezing API. See ADR-0006
- Consumer classes are made loadable to rules during evaluation, so rules that inspect class modifiers such as sealed work on classes outside the runner's own classpath.
- Unquoted `off` in YAML, which YAML reads as a boolean, is accepted as the off rule mode.

## Testing Decisions

- Argument parsing is tested on its own: repeated and comma-separated inputs, report options, freeze options, and the `--config` and `--refreeze` requirements.
- Configuration parsing is tested by building layouts from YAML strings and asserting the resulting layout values, defaults, and rejection messages.
- End-to-end runs compile small fixture systems or use the core library's compiled fixtures, run the runner in-process, and assert exit codes, stdout reports and stderr messages.
- Freezing is tested end to end with temporary store directories: record then tolerate, missing store, and a tier rule without an entry.

## Out of Scope

- Compiling consumer sources or starting the consumer application.
- A Maven plugin or Gradle plugin wrapper.
- YAML configuration support in the core library.
- A freezing API in the core library for JUnit use.
- Publishing credentials and active CI workflows in consumer repositories; the README only provides copy-paste examples.

## Further Notes

- Unsure: tier sections above the selected tier (for example a `hexagonal` section when `tier` is `baseline`) are skipped without validation rather than rejected; the code does this, but no test or document states whether it is intended.
- Unsure: the README says fixed violations drop out of the store automatically; this is ArchUnit freezing behaviour and is not covered by a runner test.
- Unsure: no test confirms that advisories are unaffected by `--freeze-store`; the story relies on the code applying the store only to the tier rule.
- Unsure: the legacy spec 0001 has no runner-specific behaviour, so nothing was folded from it.
