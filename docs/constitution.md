<!--
Sync Impact Report
- Version change: none → 1.0.0 (initial ratification)
- Modified principles: none (first version)
- Added sections: Core Principles I–VII; Technology and Security Constraints; Workflow and Quality Gates; Governance
- Removed sections: none
- Follow-up TODOs: none
- Location note: the docs-root preset maps the constitution to docs/constitution.md
-->
# ai-worklog-scaleup Constitution

## Core Principles

### I. Governed Autonomy

- Each ticket has its own governance mode (`research`, `innovate`, `plan`, `execute`), stored in its state file. One session-wide mode MUST NOT block other tickets.
- Ticket intake MUST run without a Write Gate: read-only calls to external systems, then local creation of the worklog file and the ticket state file only.
- Every write to an external system (Jira, Jenkins, Automox, GitHub, Argo CD, Tempo, New Relic) MUST pass through the approval inbox and an explicit human approval. Approvals can be batched.

Rationale: the human is the slowest part of the system. Safe steps run alone; risky steps stay gated.

### II. Parallel Safety

- One lock per ticket. A ticket MUST have at most one active holder (orchestrator worker, Claude session or Cursor session). The lock MUST release when the holding process stops.
- One git worktree per ticket and repository. A worker MUST NOT change another ticket's checkout.
- Memory files are per ticket. Shared records (`journal.db`, `prompt.log`) MUST be written under an exclusive lock with a short retry.
- State files carry `schema_version`. A tool MUST stop with a clear message on an unknown version.

Rationale: ten parallel workers on shared files lose or damage data without these rules.

### III. Evidence Honesty

- Findings keep observed, derived, inferred and unknown facts apart.
- Missing information is reported as `NOT_ENOUGH_INFO`; an unknown MUST NOT be reported as "none".
- Unknown, skipped, truncated or unsupported checks MUST NOT count as passed, and progress MUST NOT show 100% while they exist.
- Reports list only commands that actually ran, with their results.

Rationale: parallel work reduces human review per step, so each status must be true.

### IV. Decision Latency First

- The critical decision path (open decisions and blockers that need a human) is the first section of the dashboard.
- Each decision item MUST show its ticket, question, owner, age, the tasks it stops and a proposed answer with evidence.
- The median age of open decisions is tracked as the main speed metric.

Rationale: at 10x volume, waiting for decisions is the largest delay.

### V. Local Only and Privacy

- The dashboard MUST bind to `127.0.0.1` only and MUST send a Content-Security-Policy of `default-src 'self'; connect-src 'self'`.
- All UI assets (Bulma, htmx, the htmx SSE extension, Bootstrap Icons) MUST be vendored with SHA-256 checksums. No CDN and no web fonts.
- Credentials MUST NOT appear in the UI, logs, state files or documents. Operators read them from `integrations/` as today.
- Worklogs and state contain personal data of staff and vendors. Any access by other people needs Privacy Legal approval first.

Rationale: the data stays on this machine, and the guarantee is enforced by the browser.

### VI. Plain Language

- Every summary follows `docs/standards/ste100-summaries.md`: about 80% ASD-STE100.
- Every summary ends with a "Remaining 20%" line that names what does not follow STE100.

Rationale: short, exact text is faster to read 24/7 and has fewer wrong readings.

### VII. Simple and Fast

- The dashboard runs as Groovy with Javalin, started by `ai-worklog dashboard start`. It reads state files and writes only through the framework command line.
- The UI uses Bulma, htmx with server-sent events, Bootstrap Icons and server-built HTML. No UI build step and no client framework.
- The UI follows the low-fatigue rules: light grey page, white cards, near-black text, light-blue accent, calm updates without row jumps, keyboard shortcuts.

Rationale: an in-memory model with pushed fragments answers in milliseconds and stays easy to read.

## Technology and Security Constraints

- Runtime: JDK 27, Groovy 6.0.0-beta-3 (pinned), Gradle, sqlite-jdbc.
- The framework (`ai-worklog-framework`) stays the only owner of operators and state rules. This repository owns the server, UI, queue, locks, progress and STE logic.
- Third-party skill resources under `docs/resources/skills/` keep their `LICENSE` files. Any edit of an MIT-licensed copy is reported to the owner and marked with a notice.
- All project text (plans, designs, specifications, standards, research) lives under `docs/`.

## Workflow and Quality Gates

- Changes follow the developer protocol: RESEARCH, INNOVATE, PLAN, EXECUTE, with mode changes by explicit `MODE:` phrases.
- A change to an existing tool MUST include regression tests for all of its existing commands.
- Repositories are never committed or pushed by an agent. Each change ends with a commit handoff from `repos/ai-vault/scripts/commit_handoff.py`.
- Features are specified with spec-kit under `docs/specs/NNN-name/` through the docs-root preset.

## Governance

- This constitution has priority over other practices in this repository. The ai-vault `.rules` and skills stay the governing source for workspace-wide behaviour.
- Amendments are made only through an approved PLAN. Each amendment updates the version and the Sync Impact Report.
- Versioning: MAJOR for removed or redefined principles, MINOR for new principles or sections, PATCH for wording.
- Every plan includes a Constitution Check against principles I–VII.

**Version**: 1.0.0 | **Ratified**: 2026-10-30 | **Last Amended**: 2026-10-30

## Summary (STE)

This constitution sets seven principles for the project. Each ticket has its own mode. Intake runs without approval, but external writes need approval. Each ticket has one lock, one worktree per repository and its own memory files. Reports show only true and tested facts. The dashboard shows open decisions first, stays local and uses simple, calm design. All project text stays under `docs/`.

**Remaining 20% (not STE100):** product, file and command names; the words "governance", "worktree", "orchestrator", "inbox", "vendored", "checksum" and "dashboard"; the MUST/SHOULD rule keywords; some sentences over 20 words.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
