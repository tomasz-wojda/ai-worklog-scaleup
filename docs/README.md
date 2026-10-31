# ai-worklog-scaleup Documentation

All project text for ai-worklog-scaleup lives in this folder.

## Governance and standards

| Document | Purpose |
|---|---|
| [constitution.md](constitution.md) | Seven project principles, constraints, quality gates and governance (v1.0.0) |
| [standards/ste100-summaries.md](standards/ste100-summaries.md) | Writing rules for all summaries (about 80% STE100 plus the "Remaining 20%" line) |

## Research

| Document | Purpose |
|---|---|
| [research/2026-10-30-scaleup-research.md](research/2026-10-30-scaleup-research.md) | Measured facts: bottlenecks, existing state, Jira access, agent CLIs, rea methods, spec-kit |
| [research/decision-log.md](research/decision-log.md) | 37 dated decisions with options and reasons |

## Specification 001: Ticket scale-up

| Document | Purpose |
|---|---|
| [specs/001-ticket-scaleup/spec.md](specs/001-ticket-scaleup/spec.md) | User stories US1–US6, FR-001–FR-024, SC-001–SC-007 |
| [specs/001-ticket-scaleup/checklists/requirements.md](specs/001-ticket-scaleup/checklists/requirements.md) | Specification quality checklist |
| [specs/001-ticket-scaleup/plan.md](specs/001-ticket-scaleup/plan.md) | Technical context, constitution check, structure, risks |
| [specs/001-ticket-scaleup/research.md](specs/001-ticket-scaleup/research.md) | Phase 0 decisions |
| [specs/001-ticket-scaleup/data-model.md](specs/001-ticket-scaleup/data-model.md) | Ticket state v2, progress formula, queue, lock, approvals, events |
| [specs/001-ticket-scaleup/contracts/http-api.md](specs/001-ticket-scaleup/contracts/http-api.md) | Dashboard endpoints, headers, SSE events |
| [specs/001-ticket-scaleup/contracts/cli.md](specs/001-ticket-scaleup/contracts/cli.md) | `ai-worklog dashboard`, Jira boards, board and backlog, write notice |
| [specs/001-ticket-scaleup/contracts/lock-and-queue.md](specs/001-ticket-scaleup/contracts/lock-and-queue.md) | Per-ticket lock, shared queue, journal lock |
| [specs/001-ticket-scaleup/contracts/ui.md](specs/001-ticket-scaleup/contracts/ui.md) | Palette, type, section order, calm updates, shortcuts |
| [specs/001-ticket-scaleup/quickstart.md](specs/001-ticket-scaleup/quickstart.md) | Start, stop, launchd, validation scenarios V1–V13 |
| [specs/001-ticket-scaleup/tasks.md](specs/001-ticket-scaleup/tasks.md) | 54 tasks in 9 phases; 53 done, 1 open (status on each line) |
| [specs/001-ticket-scaleup/future-ideas.md](specs/001-ticket-scaleup/future-ideas.md) | Ideas that are not planned yet (FI-001: worker limit slider) |
| [specs/001-ticket-scaleup/verification.md](specs/001-ticket-scaleup/verification.md) | Test results, real-workspace run, analysis findings, security review, what was not verified |

## Tooling and resources

| Path | Purpose |
|---|---|
| [tooling/speckit-preset-docs-root/](tooling/speckit-preset-docs-root/) | spec-kit preset that maps the constitution and specs under `docs/` (installed with priority 5) |
| [resources/skills/SKILL-MAP.md](resources/skills/SKILL-MAP.md) | Map of 73 copied skills and 3 spec-kit command folders |
| [resources/skills/manifest.json](resources/skills/manifest.json) | Source commit, licence and SHA-256 per copied file; verify with `python3 tools/check_skill_resources.py --check` |

## Source code (outside `docs/`)

| Path | Purpose |
|---|---|
| `build.gradle`, `settings.gradle` | Gradle project: Javalin 6.7.0, sqlite-jdbc, Groovy from `GROOVY_HOME`; `checkVendor` task |
| `src/main/groovy/ai/worklog/scaleup/` | `server` (Javalin app, actions, main), `views`, `events` (SSE hub, file check), `model` (state reader, ranking, hygiene, approvals), `lock`, `queue`, `progress`, `ste`, `jira` (CLI runner, tier lists, intake), `launch` (Claude and Cursor launchers) |
| `src/main/resources/public/` | `app.css`, `keys.js`, and `vendor/` (Bulma, htmx, htmx SSE extension, Bootstrap Icons with `SHA256SUMS`) |
| `src/test/groovy/ai/worklog/scaleup/` | 80 tests |
| `tools/launchd/com.ai-worklog.dashboard.plist` | `launchd` agent for 24/7 use |
| `tools/check_skill_resources.py` | Copy and verify the skill resources |
| `bin/ste-check` | Print the STE percentage and the "Remaining 20%" line of a text as JSON |

Build and start: see `specs/001-ticket-scaleup/quickstart.md`.

## Related documents in other repositories

- `repos/ai-memory-ingester/docs/per-ticket-memory-split-specification.md` (with `-checklist.md` and `-evidence.md`)
- `repos/ai-worklog-framework`: `schemas/ticket-state.schema.json` (`schema_version`, version 2 fields), `commands/DashboardCommands.groovy`, `adapters/JiraBoardAdapter.groovy` (`boards`, `board`, `backlog`), `docs/operators/jira.md`

## spec-kit usage in this repository

Run spec-kit scripts with the spec-kit venv on `PATH`, because template composition needs PyYAML:

`PATH=~/.local/share/ai-worklog-scaleup/speckit-venv/bin:$PATH`

## Summary (STE)

This index lists every document of the project. Start with the constitution and the STE standard. Research, the specification and the tools follow. The memory proposal and the state schema are in other repositories.

**Remaining 20% (not STE100):** file, path and tool names; the words "governance", "preset", "manifest" and "venv"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
