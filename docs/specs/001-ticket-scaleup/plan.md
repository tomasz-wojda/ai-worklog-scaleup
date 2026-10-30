# Implementation Plan: Ticket Scale-up (10x volume, 10x speed)

**Branch**: `001-ticket-scaleup` | **Date**: 2026-10-30 | **Spec**: [spec.md](spec.md)

**Input**: Feature specification from `docs/specs/001-ticket-scaleup/spec.md`

## Summary

One engineer works on about 10 tickets at the same time. A local dashboard, started by `ai-worklog dashboard start`, shows the critical decision path first, then the approval inbox, the active lanes, the tier 1 and tier 2 ticket lists and hygiene. A Groovy server with Javalin runs in the same JVM as `ai-worklog.jar`, keeps the ticket model in memory and pushes HTML fragments to the browser over server-sent events with htmx. A shared queue with one SQLite lock per ticket feeds background workers, Claude sessions and Cursor sessions. Intake is read-only on external systems and creates only the local worklog and state.

## Technical Context

**Language/Version**: Groovy 6.0.0-beta-3 (pinned) on OpenJDK 27; `@CompileStatic` on hot paths

**Primary Dependencies**: `ai-worklog.jar` (library, from `repos/ai-worklog-framework`); Javalin (version pinned after the JDK 27 build test, task T004); sqlite-jdbc 3.45.1.0; Groovy `MarkupTemplateEngine`; vendored UI assets: Bulma 1.x, htmx 2.x, htmx SSE extension, Bootstrap Icons (versions pinned with SHA-256 at vendoring, task T006)

**Storage**: files: `.ai-worklog/state/<KEY>.json` (schema v2), `worklog/*.log`, `.ai-worklog/locks/<KEY>.sqlite`, `.ai-worklog/queue.sqlite`, `.ai-worklog/approvals/`; per-ticket memory `worklog-chat/ticket-state/<KEY>.md`; shared `journal.db` under lock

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
│   ├── views/       # MarkupTemplateEngine views and fragments
│   ├── events/      # SSE hub, POST /events intake, mtime poller
│   ├── queue/       # shared queue
│   ├── lock/        # per-ticket SQLite lease
│   ├── progress/    # progress formula
│   ├── ste/         # STE checker
│   ├── jira/        # tier 1 and tier 2 lists through the framework operator
│   ├── launch/      # claude / cursor-agent background resume
│   └── model/       # in-memory ticket model
├── src/main/resources/
│   ├── public/vendor/   # bulma, htmx, sse.js, bootstrap-icons (+ SHA256SUMS)
│   └── templates/
├── src/test/groovy/ai/worklog/scaleup/
├── tools/
│   └── check_skill_resources.py
└── docs/
```

Changes in other repositories (each through its own PLAN/EXECUTE):

- `repos/ai-worklog-framework`: `case 'dashboard'` in `Main.groovy` that delegates to the scaleup jar; `config set-scaleup-root`; `command-contract.json` entries; ticket-state schema v2 fields and v1→v2 migration; jira operator `board` and `backlog` reads.
- `repos/ai-memory-ingester`: per-ticket memory split (`docs/per-ticket-memory-split-specification.md`).
- `repos/ai-vault`: governance addendum for per-ticket mode and the approval inbox.

**Structure Decision**: single Groovy project in this repository, using `ai-worklog.jar` as a library; the framework keeps ownership of operators and state rules.

## Complexity Tracking

| Risk | Why accepted | Mitigation |
|---|---|---|
| Groovy 6.0.0-beta-3 is a beta | Same runtime as the framework | Pin the version; `@CompileStatic` on hot paths; tests |
| Javalin on JDK 27 untested | Best fit for SSE and static files | Build test first (T004); fallback JDK `HttpServer` |
| Jira rate limits | Two boards plus assigned list | Fixed refresh interval, call budget per cycle, stale data with age |
| Cursor IDE chat resume unverified | Owner wants Cursor resume | Test first (T003); fallback: new background session with ticket resume |

## Summary (STE)

This plan builds one local Groovy server inside the `ai-worklog` process. The server keeps all tickets in memory and sends small page updates to the browser. A queue and one lock per ticket keep parallel work safe. The plan also lists the changes in the framework, the memory tool and ai-vault. Four risks have a test or a fallback.

**Remaining 20% (not STE100):** product, library, path and command names; the words "dashboard", "queue", "lock", "lease", "fragment", "worktree" and "beta"; the tables and the tree.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
