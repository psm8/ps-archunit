# Issue tracker

Tickets live in GitHub Issues: https://github.com/psm8/ps-archunit/issues

- Create and read them with the `gh` CLI (`gh issue create`, `gh issue view`).
- One ticket per vertical slice of an OpenSpec change. The body names the
  change (`openspec/changes/<change-name>/`), what the slice delivers, its
  acceptance criteria, and `Blocked by #N` lines for its dependencies.
- Labels: `enhancement` for features, `bug` for defects, `documentation` for
  docs-only work.
- A PR that delivers a ticket closes it with `Closes #N`.
