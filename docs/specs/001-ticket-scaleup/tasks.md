---
description: "Task list for 001-ticket-scaleup"
---

# Tasks: Ticket Scale-up (10x volume, 10x speed)

**Input**: Design documents from `docs/specs/001-ticket-scaleup/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Included. The constitution requires regression tests for every change to an existing tool, and the spec defines independent tests per story.

**Organization**: Tasks are grouped by user story. Tasks in other repositories (`repos/ai-worklog-framework`, `repos/ai-memory-ingester`, `repos/ai-vault`) each need their own PLAN/EXECUTE cycle in that repository.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story (US1–US6)
- Paths are relative to `repos/ai-worklog-scaleup/` unless they start with `repos/`.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project skeleton and the three open verifications.

- [ ] T001 Create `settings.gradle` and `build.gradle` (Groovy plugin; Groovy 6.0.0-beta-3 from `GROOVY_HOME` as in the framework; `sqlite-jdbc:3.45.1.0`; `files('../ai-worklog-framework/groovy/build/libs/ai-worklog.jar')`; jar name `ai-worklog-scaleup.jar`)
- [ ] T002 [P] Create the package tree `src/main/groovy/ai/worklog/scaleup/{server,views,events,queue,lock,progress,ste,jira,launch,model}/` and `src/test/groovy/ai/worklog/scaleup/`
- [ ] T003 [P] Test resume of a Cursor IDE chat by ID: start a throw-away chat in the IDE, then run `~/.local/share/cursor-agent/versions/2026.05.01-eea359f/cursor-agent -p --resume <id> "reply OK"`; record the result in `docs/research/2026-10-30-scaleup-research.md` §5
- [ ] T004 [P] Javalin build test on JDK 27: add the newest Javalin release to `build.gradle`, start a server on `127.0.0.1` with one SSE route in `src/test/groovy/ai/worklog/scaleup/JavalinSmokeTest.groovy`; pin the version that passes; fallback decision recorded in `docs/research/decision-log.md` if none passes
- [ ] T005 [P] Vendor UI assets into `src/main/resources/public/vendor/` (Bulma 1.x CSS, htmx 2.x, htmx SSE extension `sse.js`, Bootstrap Icons font or sprite) and write `src/main/resources/public/vendor/SHA256SUMS`; record versions in `docs/research/decision-log.md`
- [ ] T006 Add Gradle task `checkVendor` in `build.gradle`: verify `SHA256SUMS` and fail on `http://`, `https://` or remote `@import url(` in `src/main/resources/public/`; make `build` depend on it

**Checkpoint**: project builds; Javalin version pinned; Cursor resume fact known.

---

## Phase 2: Foundational (Blocking Prerequisites)

**⚠️ CRITICAL**: No user story work starts before this phase is complete.

- [ ] T007 [repos/ai-worklog-framework] Ticket-state schema v2 (fields in `data-model.md`), `supported_schema_versions: [1, 2]`, `current_schema_version: 2`, one-time v1→v2 migration in `StateManager`, tests in `groovy/src/test/groovy/ai/worklog/framework/TicketStateVersionTest.groovy`; regression of all `state` commands
- [ ] T008 [P] [repos/ai-worklog-framework] Jira operator read operations `board`, `backlog`, quick-filter JQL (`contracts/cli.md`) in `JiraOperatorAdapter.groovy`, `JiraCommands.groovy`, `shared/command-contract.json`, tests in `JiraOperatorTest.groovy`
- [ ] T009 Verify the board mapping with `ai-worklog service jira board 336` and `... board 480` (depends on T008); record DEVOPS/KD mapping in `docs/research/2026-10-30-scaleup-research.md` §4
- [ ] T010 [P] [repos/ai-worklog-framework] `case 'dashboard'` in `Main.groovy` delegating to `ai.worklog.scaleup.server.DashboardMain`; `config set-scaleup-root`; contract entries; tests in `CommandContractTest.groovy`
- [ ] T011 [repos/ai-worklog-framework] After each successful `--apply` state or worklog write, send `POST /events` when `.ai-worklog/dashboard.json` exists (200 ms timeout, failure ignored); test with a stub server
- [ ] T012 [P] `src/main/groovy/ai/worklog/scaleup/lock/TicketLock.groovy` per `contracts/lock-and-queue.md`; tests `src/test/groovy/ai/worklog/scaleup/TicketLockTest.groovy` (acquire, busy → "Wait.", release on close, release on process exit through a child JVM)
- [ ] T013 [P] `src/main/groovy/ai/worklog/scaleup/queue/TicketQueue.groovy` (enqueue, claim with lock, unclaim, worker limit); tests `TicketQueueTest.groovy`
- [ ] T014 [P] `src/main/groovy/ai/worklog/scaleup/model/TicketModel.groovy`: load all state files into memory through the framework `StateManager`, reload one ticket on event; tests `TicketModelTest.groovy`
- [ ] T015 `src/main/groovy/ai/worklog/scaleup/server/DashboardMain.groovy` and `DashboardServer.groovy`: bind `127.0.0.1`, headers from `contracts/http-api.md`, origin check, `/healthz`, `/vendor/*`, `.ai-worklog/dashboard.json`; contract test `DashboardServerTest.groovy`
- [ ] T016 `src/main/groovy/ai/worklog/scaleup/events/EventHub.groovy` (SSE, 15 s heartbeat), `events/EventIntake.groovy` (`POST /events`), `events/MtimePoller.groovy` (250 ms); tests `EventHubTest.groovy`
- [ ] T017 [P] Base views: `src/main/resources/templates/layout.tpl`, `src/main/resources/public/app.css` (palette and calm-update rules from `contracts/ui.md`), `src/main/resources/public/keys.js` (shortcuts only); `views/Views.groovy`
- [ ] T018 [P] [repos/ai-memory-ingester] Per-ticket memory split per `repos/ai-memory-ingester/docs/per-ticket-memory-split-specification.md` (own PLAN/EXECUTE)
- [ ] T019 [P] [repos/ai-vault] Governance addendum: per-ticket mode, ungated intake scope, approval inbox; references to changed R-numbers (own PLAN/EXECUTE)

**Checkpoint**: server starts with `ai-worklog dashboard start`, serves an empty layout with CSP, and pushes events.

---

## Phase 3: User Story 1 - Ticket intake without approval steps (Priority: P1) 🎯 MVP

**Goal**: tier 1 and tier 2 lists and one-click intake.

**Independent Test**: quickstart V1, V2.

- [ ] T020 [P] [US1] Contract test for `POST /tickets/{key}/pickup` in `src/test/groovy/ai/worklog/scaleup/PickupContractTest.groovy` (202, lane fragment, no write operator called)
- [ ] T021 [P] [US1] `src/main/groovy/ai/worklog/scaleup/jira/TicketLists.groovy`: tier 1 (`service jira summary` minus tickets with state), tier 2 (`backlog 336`, `backlog 480 --quick-filter 3021`); refresh every 5 minutes; call budget per cycle; on failure keep last data with its age
- [ ] T022 [US1] `src/main/groovy/ai/worklog/scaleup/jira/Intake.groovy`: read-only `service jira ticket`, `ticket prepare`; create `worklog/YYYY-MM-DD_KEY.log` from the jira-worklog-processor template; `state init` v2 with `lifecycle: queued`, `phase: intake`; enqueue (depends on T021, T007)
- [ ] T023 [US1] Views `tier1`, `tier2` fragments and the pickup route in `server/Routes.groovy`
- [ ] T024 [US1] Audit test: during intake only read operations reach operators (`IntakeAuditTest.groovy`)

**Checkpoint**: US1 works alone.

---

## Phase 4: User Story 2 - Critical decision path (Priority: P1)

**Goal**: decisions first, one-action answers, median age.

**Independent Test**: quickstart V3.

- [ ] T025 [P] [US2] `src/main/groovy/ai/worklog/scaleup/model/DecisionRanking.groovy` (stopped tasks × priority × age) with `DecisionRankingTest.groovy`
- [ ] T026 [US2] `POST /decisions/{key}/{id}/answer`: write through framework `state decision resolve`, enqueue the ticket, push `decision-*` and `counts`
- [ ] T027 [US2] `POST /decisions/{key}/{id}/ask`: write a questionnaire file next to the ticket worklog in the format of the `to-questionnaire` skill (`docs/resources/skills/matt-pocock-skills/skills/productivity/to-questionnaire/`); set `waiting_on`
- [ ] T028 [P] [US2] Median open-decision age in the header; daily record in `.ai-worklog/metrics/decision-age.jsonl`
- [ ] T029 [US2] Decision cards and `decisions-order` event (at most once per minute)

**Checkpoint**: US2 works alone.

---

## Phase 5: User Story 3 - Parallel lanes with safe hand-over (Priority: P1)

**Goal**: queue-fed workers and sessions, one lock per ticket, background resume.

**Independent Test**: quickstart V4, V5, V6.

- [ ] T030 [P] [US3] `src/main/groovy/ai/worklog/scaleup/launch/ClaudeLauncher.groovy`: `claude --bg --resume <id>`; new session `claude --bg -n <KEY>` with the ticket resume when no ID exists; record in `sessions[]`
- [ ] T031 [P] [US3] `launch/CursorLauncher.groovy`: versioned `cursor-agent` path from config key `cursor_agent_path`; `-p --resume <id> --workspace <worktree> --trust`; fallback per T003 result
- [ ] T032 [US3] `launch/WorkerPool.groovy`: claim from the queue, hold the lock, start the launcher, release on exit; `dashboard.max_workers` (default 10)
- [ ] T033 [P] [US3] `launch/Worktrees.groovy`: `git worktree add ~/.ai-worklog/worktrees/<KEY>/<repo>` per ticket and repository; reuse when present
- [ ] T034 [US3] [repos/ai-vault] Claude and Cursor session hooks that take the ticket lock at session start and release it at stop (own PLAN/EXECUTE)
- [ ] T035 [US3] Lane fragments and `POST /tickets/{key}/continue`
- [ ] T036 [US3] Tests: two claims on one ticket (409 "Wait."), killed holder releases the lock (`LaneConcurrencyTest.groovy`)

**Checkpoint**: 10 lanes can run without conflicts.

---

## Phase 6: User Story 4 - Status, progress and next step (Priority: P2)

**Goal**: phase, progress, STE summary, next step per lane.

**Independent Test**: quickstart V7.

- [ ] T037 [P] [US4] `src/main/groovy/ai/worklog/scaleup/progress/ProgressCalculator.groovy` per `data-model.md`; tests include 52% for 3 of 6 in PLAN and the 99% cap
- [ ] T038 [P] [US4] `progress/WorklogSections.groovy`: parse `[ ]`, `[~]`, `[x]` per phase section of PROPOSED ACTIONS
- [ ] T039 [P] [US4] `src/main/groovy/ai/worklog/scaleup/ste/SteChecker.groovy` with metrics from `docs/standards/ste100-summaries.md`; word list `src/main/resources/ste/approved-words.txt`; CLI `tools/ste-check` wrapper
- [ ] T040 [US4] Store `summary_ste` (text, STE %, remaining line) through `ai-worklog state set`; agents write the text, the checker fills the numbers
- [ ] T041 [US4] Lane card three-line layout from `contracts/ui.md`

---

## Phase 7: User Story 5 - Approval inbox (Priority: P2)

**Goal**: batched approval of external writes.

**Independent Test**: quickstart V8.

- [ ] T042 [P] [US5] `src/main/groovy/ai/worklog/scaleup/model/ApprovalStore.groovy` over `.ai-worklog/approvals/<id>.json` (`data-model.md`); workers create items instead of running `--apply` operator writes
- [ ] T043 [US5] `POST /approvals/approve` (selected IDs only) and `POST /approvals/{id}/reject`; results written to the ticket ACTION LOG
- [ ] T044 [US5] Inbox fragments grouped by ticket
- [ ] T045 [US5] Test: only selected items run; unapproved items never run (`ApprovalInboxTest.groovy`)

---

## Phase 8: User Story 6 - Hygiene (Priority: P3)

**Independent Test**: quickstart V9.

- [ ] T046 [P] [US6] `model/HygieneScanner.groovy`: stale (no update in 14 days), done in Jira but not archived, invalid state (validator errors, unknown `schema_version`)
- [ ] T047 [US6] Hygiene fragments; archive actions create approval items

---

## Phase 9: Polish & Cross-Cutting Concerns

- [ ] T048 [P] `tools/launchd/com.ai-worklog.dashboard.plist` and the steps in `quickstart.md`
- [ ] T049 Performance test: 10 lanes, 1,000 requests, p95 under 50 ms (`PerformanceTest.groovy`)
- [ ] T050 [P] No-external-request test: CSP header on every route, no remote URL in rendered HTML
- [ ] T051 [P] Run the STE checker over `docs/` and every summary template
- [ ] T052 Security review with the `security-audit` skill (`docs/resources/skills/security-audit-skill/skills/security-audit/`)
- [ ] T053 Run quickstart V1–V11 and record results in `docs/specs/001-ticket-scaleup/verification.md`
- [ ] T054 [P] Update `docs/README.md`

---

## Dependencies & Execution Order

- Phase 1 → Phase 2 → user stories → Phase 9.
- T009 depends on T008. T022 depends on T007 and T021. T032 depends on T012, T013, T030, T031. T026 depends on T013.
- Framework tasks T007, T008, T010, T011 run in `repos/ai-worklog-framework`; T018 in `repos/ai-memory-ingester`; T019 and T034 in `repos/ai-vault`.
- After Phase 2, US1, US2 and US3 (all P1) can run in parallel; US4 and US5 next; US6 last.

## Parallel Example: Phase 2

```text
Task: "T012 TicketLock + TicketLockTest"
Task: "T013 TicketQueue + TicketQueueTest"
Task: "T014 TicketModel + TicketModelTest"
Task: "T017 layout, app.css, keys.js"
Task: "T008 framework Jira board/backlog"   (other repository)
```

## Parallel Example: User Story 3

```text
Task: "T030 ClaudeLauncher"
Task: "T031 CursorLauncher"
Task: "T033 Worktrees"
```

## Implementation Strategy

### MVP First

1. Phase 1 and Phase 2.
2. US1 (intake) and US2 (decision path).
3. Stop and validate with quickstart V1–V3.

### Incremental Delivery

1. Add US3 (parallel lanes) → validate V4–V6 → the 10x volume base.
2. Add US4 and US5 → validate V7–V8.
3. Add US6 and Polish → validate V9–V11.

## Notes

- [P] tasks = different files, no dependencies.
- Agents never commit; each repository change ends with a commit handoff.
- Stop at each checkpoint to validate the story.

## Summary (STE)

This list has 54 tasks in 9 phases. Setup and foundation come first. Then the three P1 stories run in parallel: intake, decisions and parallel lanes. Status, approvals, hygiene and final checks come after. Some tasks change other repositories and need their own plan there.

**Remaining 20% (not STE100):** task IDs, file, class and command names; the words "checkpoint", "foundation", "lane", "queue", "worktree" and "inbox"; the lists of paths.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
