---
name: matt-bootstrap
description: Draft the first living specs (docs/specs/<capability>.md) for an existing codebase from its code, tests, GLOSSARY.md and ADRs. Use once, when adopting openspec-matt in a repo that has no living specs yet.
---

# Bootstrap living specs

Living specs describe what the system does now, one file per capability, for business readers and new developers. This skill writes the first drafts; a human reviews them in one MR.

1. **Find the capabilities.** Read the code's top-level structure, the tests, `GLOSSARY.md` and `docs/adr/`. Propose a list of kebab-case capabilities named after durable behaviour (`checkout`, `user-auth`), not code modules. Aim for 3–10. Show the list and wait for the user to confirm or edit it.
2. **Create the files:** `npx openspec-matt bootstrap <capability...>` creates empty specs with every section.
3. **Fill each spec, one file at a time.** Say which capability you are on.
   - Title description: one or two sentences on what the capability is for.
   - **Problem Statement / Solution**: why the capability exists and how it works, in broad strokes.
   - **User Stories**: one `### Story: <name>` per observable behaviour the code and tests actually show. Each has `As a <actor>, I want <feature>, so that <benefit>.`, a `The system SHALL …` line, and at least one `#### Scenario:` with **WHEN** / **THEN** steps. Describe what the code does today, not what it should do. Mark anything you are unsure of in Further Notes instead of guessing.
   - **Implementation Decisions / Testing Decisions**: high level, no file paths or code. A decision that has an ADR appears only as `- <decision>. See ADR-NNNN`.
   - **Out of Scope**: only what the code or ADRs clearly exclude.
   - Use the terms in `GLOSSARY.md`.
4. **Check:** `npx openspec-matt lint` must pass.
5. Tell the user to review the drafts in one MR. After that, specs change only through OpenSpec changes or deliberate hand edits.

If `docs/specs/` already holds per-change specs (for example `0001-some-feature.md`), treat them as input: fold what they say about current behaviour into the capability specs, and ask the user whether to delete the old files in the same MR.
