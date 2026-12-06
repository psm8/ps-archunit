# Proposal

## Why

Packages that collect several `@Configuration` classes, or one oversized configuration, make it hard to see where a bean is wired. Two strict-by-default rules make that a conscious, recorded choice rather than drift.

## What Changes

- Add the configuration per package rule: at most one top-level class directly annotated with `@Configuration` per package, reported per class. Switchable mode, FAIL by default at every level, with exact-name or package-pattern exceptions.
- Add the bean method limit rule: the `@Bean` methods of a top-level class and all its nested classes must not exceed `maxBeanMethods` (default 15). Switchable mode, FAIL by default at every level, with exceptions.
- Expose both rules on the Baseline layout builder, carry them through the domain-oriented and hexagonal layouts, and accept them as CLI configuration keys.
- **BREAKING**: systems upgrading to 0.6.0 fail until they fix, except, switch or freeze the new violations.
- Document both rules in the README and the glossary; record the decision in ADR 0010.

## Capabilities

### New Capabilities

### Modified Capabilities
- `0001-cumulative-architecture-rule-tiers`: Baseline gains the configuration per package and bean method limit rules.

## Impact

- `ps-archunit`: `BaselineLayout` (+ builder), `DomainOrientedLayout`, `HexagonalLayout`, `SwitchableRuleSupport`, `BaselineArchitectureRules`.
- `ps-archunit-cli`: `ConfigurationParser` keys and validation.
- README, GLOSSARY.md, docs/adr/0010, release notes for 0.6.0.
- Consumers: new build failures on upgrade (pos-connector has packages with about five configurations).
