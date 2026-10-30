<!-- docs-root preset: project path rules (prepended) -->
## Project path rules (ai-worklog-scaleup, docs-root preset)

These rules take priority over any path named later in this file.

1. The constitution is `docs/constitution.md`. Every reference to `/memory/constitution.md` or `.specify/memory/constitution.md` below means `docs/constitution.md`.
2. Feature directories live under `docs/specs/`. Every reference to `specs/` below means `docs/specs/`.
3. Set `SPECIFY_FEATURE_DIRECTORY` to `docs/specs/<NNN-short-name>`. Find NNN by a scan of `docs/specs/`.
4. All project text goes under `docs/`.
5. All summaries follow `docs/standards/ste100-summaries.md`.

