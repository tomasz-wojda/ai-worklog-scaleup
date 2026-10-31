# Implementation Plan: Ticket Scale-up (10x volume, 10x speed)

**Branch**: `001-ticket-scaleup` | **Date**: 2026-10-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `docs/specs/001-ticket-scaleup/spec.md`

## Summary

One engineer works on about 10 tickets at the same time. A local dashboard, started by `ai-worklog dashboard start`, shows the critical decision path first, then the approval inbox, the active lanes, the tier 1 and tier 2 ticket lists and hygiene. A Groovy server with Javalin runs in the same JVM as `ai-worklog.jar`, keeps the ticket model in memory and pushes HTML fragments to the browser over server-sent events with htmx. A shared queue with one SQLite lock per ticket feeds background workers, Claude sessions and Cursor sessions. Intake is read-only on external systems and creates only the local worklog and state.

## Technical Context

**Language/Version**: Groovy 6.0.0-beta-3 (pinned) on OpenJDK 27; `@CompileStatic` on hot paths

**Primary Dependencies**: Javalin 6.7.0 (JDK 27 test passed); sqlite-jdbc 3.45.1.0; groovy, groovy-json and groovy-sql 6.0.0-beta-3 from `GROOVY_HOME`; vendored UI assets (SHA-256 in `SHA256SUMS`): Bulma 1.0.4, htmx 2.0.11, htmx SSE extension 2.2.4, Bootstrap Icons 1.13.2. The server reads state files itself and calls the `ai-worklog` command line for every write and every external read; it does not link `ai-worklog.jar`

**Storage**: files: `.ai-worklog/state/<KEY>.json` (schema v1 or v2), `worklog/*.log`, `.ai-worklog/locks/<KEY>.sqlite` and `<KEY>.lease.json`, `.ai-worklog/queue.sqlite`, `.ai-worklog/approvals/<id>.json`, `.ai-worklog/dashboard.json`, `.ai-worklog/logs/`. The per-ticket memory files and the shared `journal.db` lock are proposals (T018)

**Testing**: Groovy unit tests (`groovy.test.GroovyTestCase`, JUnit 4) through `gradle test`; HTTP contract tests against an in-process Javalin instance; framework regression suite in `repos/ai-worklog-framework`

**Target Platform**: macOS (Apple silicon), local only; `launchd` user agent for 24/7

**Project Type**: local web service plus CLI integration

**Performance Goals**: p95 under 50 ms for pages and actions on `127.0.0.1`; state change visible in under 1 s; 10 parallel tickets

**Constraints**: bind `127.0.0.1`; CSP `default-src 'self'; connect-src 'self'`; no CDN, no web fonts; credentials never in UI or logs; Jira API budget per refresh cycle; macOS `PollingWatchService` (use `POST /events` plus a 250 ms mtime poll)

**Scale/Scope**: 1 engineer; up to about 60 tracked tickets; 10 active lanes; 2 boards (336, 480 with quick filter 3021)

## Constitution Check

*GATE: Must pass before Phase 0 research. Re-check after Phase 1 design.*

| Principle | Check | Result |
|---|---|---|
| I. Governed Autonomy | Per-ticket mode in state; ungated intake is read-only plus local files; external writes only through the approval inbox | Pass |
| II. Parallel Safety | One lock per ticket; worktree per ticket and repository; per-ticket memory; locked journal writes; `schema_version` | Pass |
| III. Evidence Honesty | Unknown and skipped checks cap progress; Jira failures show stale data with age, never "none" | Pass |
| IV. Decision Latency First | Critical decision path is section 1; median decision age shown | Pass |
| V. Local Only and Privacy | 127.0.0.1, CSP, vendored assets, no credentials in UI or logs | Pass |
| VI. Plain Language | STE checker and "Remaining 20%" line on every summary | Pass |
| VII. Simple and Fast | Javalin in-process, Bulma, htmx, no build step | Pass |

Post-design re-check (after Phase 1): Pass. No violations, so Complexity Tracking lists risks only.

## Project Structure

### Documentation (this feature)

```text
docs/specs/001-ticket-scaleup/
├── plan.md
├── research.md
├── data-model.md
├── quickstart.md
├── contracts/
│   ├── http-api.md
│   ├── cli.md
│   ├── lock-and-queue.md
│   └── ui.md
├── checklists/requirements.md
└── tasks.md
```

### Source Code (repository root)

```text
ai-worklog-scaleup/
├── build.gradle
├── settings.gradle
├── src/main/groovy/ai/worklog/scaleup/
│   ├── server/      # Javalin app, routes, CSP, bind address
│   ├── views/       # string views and fragments (escaped)
│   ├── events/      # SSE hub, POST /events intake, mtime poller
│   ├── queue/       # shared queue
│   ├── lock/        # per-ticket SQLite lease
│   ├── progress/    # progress formula
│   ├── ste/         # STE checker
│   ├── jira/        # tier 1 and tier 2 lists through the framework operator
│   ├── launch/      # claude / cursor-agent background resume
│   └── model/       # in-memory ticket model
├── src/main/resources/
│   ├── public/vendor/   # bulma, htmx, sse.min.js, bootstrap-icons (+ SHA256SUMS)
│   └── public/          # app.css, keys.js
├── src/test/groovy/ai/worklog/scaleup/
├── tools/
│   └── check_skill_resources.py
└── docs/
```

Changes in other repositories (each through its own PLAN/EXECUTE):

- `repos/ai-worklog-framework` (done): `ai-worklog dashboard start|status|stop|open` (`DashboardCommands`), the contract entry, `DashboardNotifier` after state writes, ticket state schema version 2 fields with `migrateToCurrent`, and the Jira operator reads `boards`, `board` and `backlog`.
- `repos/ai-memory-ingester` (done, T018): per-ticket memory split (`docs/per-ticket-memory-split-specification.md`).
- `repos/ai-vault` (done, T019): governance addendum for per-ticket mode and the approval inbox (proposed, not in force until the owner references it).

**Structure Decision**: single Groovy project in this repository. It reads state files itself and calls the `ai-worklog` command line for writes and external reads; the framework keeps ownership of operators and state rules (decision D-26).

## Complexity Tracking

| Risk | Why accepted | Mitigation |
|---|---|---|
| Groovy 6.0.0-beta-3 is a beta | Same runtime as the framework | Pin the version; `@CompileStatic` on hot paths; tests |
| Javalin on JDK 27 untested | Best fit for SSE and static files | Build test first (T004); fallback JDK `HttpServer` |
| Jira rate limits | Two boards plus assigned list | Fixed refresh interval, call budget per cycle, stale data with age |
| Cursor IDE chat resume | Owner wanted Cursor resume | Tested (T003): not possible; the fallback is in use: a new background session with the ticket resume (D-38) |

## Summary (STE)

This plan builds one local Groovy server that the `ai-worklog dashboard` command starts. The server keeps all tickets in memory and sends small page updates to the browser. A queue and one lock per ticket keep parallel work safe. The plan also lists the changes in the framework, the memory tool and ai-vault. Four risks have a test or a fallback.

**Remaining 20% (not STE100):** product, library, path and command names; the words "dashboard", "queue", "lock", "lease", "fragment", "worktree" and "beta"; the tables and the tree.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
