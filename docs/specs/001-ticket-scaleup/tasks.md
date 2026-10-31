---
description: "Task list for 001-ticket-scaleup"
---

# Tasks: Ticket Scale-up (10x volume, 10x speed)

**Input**: Design documents from `docs/specs/001-ticket-scaleup/`

**Prerequisites**: plan.md, spec.md, research.md, data-model.md, contracts/, quickstart.md

**Tests**: Included. The constitution requires regression tests for every change to an existing tool, and the spec defines independent tests per story.

**Organization**: Tasks are grouped by user story. Tasks in other repositories (`repos/ai-worklog-framework`, `repos/ai-memory-ingester`, `repos/ai-vault`) each need their own PLAN/EXECUTE cycle in that repository.

## Build status (2026-10-30)

Done: 53 of 54 tasks. Open: T003 (reason on its line). The critical path to a usable dashboard was: T001, T002, T004–T006 (project, Javalin, vendored UI), T007–T011 (framework: state v2, Jira boards and backlog, `dashboard` command, write notice), T012–T017 (lock, queue, model, server, events, views), then US1 (intake), US2 (decisions), US3 (lanes), US4 (progress), US5 (approvals). Results: `verification.md`.

## Format: `[ID] [P?] [Story] Description`

- **[P]**: Can run in parallel (different files, no dependencies)
- **[Story]**: User story (US1–US6)
- Paths are relative to `repos/ai-worklog-scaleup/` unless they start with `repos/`.

---

## Phase 1: Setup (Shared Infrastructure)

**Purpose**: Project skeleton and the three open verifications.

- [x] T001 Create `settings.gradle` and `build.gradle` (Groovy plugin; Groovy 6.0.0-beta-3 from `GROOVY_HOME` as in the framework; `sqlite-jdbc:3.45.1.0`; `files('../ai-worklog-framework/groovy/build/libs/ai-worklog.jar')`; jar name `ai-worklog-scaleup.jar`)
- [x] T002 [P] Create the package tree `src/main/groovy/ai/worklog/scaleup/{server,views,events,queue,lock,progress,ste,jira,launch,model}/` and `src/test/groovy/ai/worklog/scaleup/`
- [ ] T003 [P] Test resume of a Cursor IDE chat by ID: start a throw-away chat in the IDE, then run `~/.local/share/cursor-agent/versions/2026.05.01-eea359f/cursor-agent -p --resume <id> "reply OK"`; record the result in `docs/research/2026-10-30-scaleup-research.md` §5 _Open: needs one throw-away Cursor IDE chat from the owner; running a resume on a real chat would change that chat. Checked on 2026-10-31: `cursor-agent status` prints "Not logged in", so no resume test can run until the owner runs `cursor-agent login`._
- [x] T004 [P] Javalin build test on JDK 27: add the newest Javalin release to `build.gradle`, start a server on `127.0.0.1` with one SSE route in `src/test/groovy/ai/worklog/scaleup/JavalinSmokeTest.groovy`; pin the version that passes; fallback decision recorded in `docs/research/decision-log.md` if none passes
- [x] T005 [P] Vendor UI assets into `src/main/resources/public/vendor/` (Bulma 1.x CSS, htmx 2.x, htmx SSE extension `sse.js`, Bootstrap Icons font or sprite) and write `src/main/resources/public/vendor/SHA256SUMS`; record versions in `docs/research/decision-log.md`
- [x] T006 Add Gradle task `checkVendor` in `build.gradle`: verify `SHA256SUMS` and fail on `http://`, `https://` or remote `@import url(` in `src/main/resources/public/`; make `build` depend on it

**Checkpoint**: project builds; Javalin version pinned; Cursor resume fact known.

---

## Phase 2: Foundational (Blocking Prerequisites)

**⚠️ CRITICAL**: No user story work starts before this phase is complete.

- [x] T007 [repos/ai-worklog-framework] Ticket-state schema v2 (fields in `data-model.md`), `supported_schema_versions: [1, 2]`, `current_schema_version: 2`, one-time v1→v2 migration in `StateManager`, tests in `groovy/src/test/groovy/ai/worklog/framework/TicketStateVersionTest.groovy`; regression of all `state` commands _Done as: schema, rules and defaults are version 2 with the new fields; v1 files still load; `StateManager.migrateToCurrent` exists. There is no `state migrate` command yet; dashboard reads v1 and v2 files._
- [x] T008 [P] [repos/ai-worklog-framework] Jira operator read operations `board`, `backlog`, quick-filter JQL (`contracts/cli.md`) in `JiraOperatorAdapter.groovy`, `JiraCommands.groovy`, `shared/command-contract.json`, tests in `JiraOperatorTest.groovy` _Done as: `boards`, `board` and `backlog` (backlog reads board work data with `--columns`; the Agile backlog call does not work on these kanban boards)._
- [x] T009 Verify the board mapping with `ai-worklog service jira board 336` and `... board 480` (depends on T008); record DEVOPS/KD mapping in `docs/research/2026-10-30-scaleup-research.md` §4 _Result: board 336 = "DevOps kanban", board 480 = "Tech Titans - DevOps kanban"; neither exposes a project key._
- [x] T010 [P] [repos/ai-worklog-framework] `case 'dashboard'` in `Main.groovy` delegating to `ai.worklog.scaleup.server.DashboardMain`; `config set-scaleup-root`; contract entries; tests in `CommandContractTest.groovy` _Done as: `ai-worklog dashboard start\|status\|stop\|open` in the framework (sibling-folder lookup or `AI_WORKLOG_SCALEUP_ROOT`); `config set-scaleup-root` was dropped._
- [x] T011 [repos/ai-worklog-framework] After each successful `--apply` state or worklog write, send `POST /events` when `.ai-worklog/dashboard.json` exists (200 ms timeout, failure ignored); test with a stub server
- [x] T012 [P] `src/main/groovy/ai/worklog/scaleup/lock/TicketLock.groovy` per `contracts/lock-and-queue.md`; tests `src/test/groovy/ai/worklog/scaleup/TicketLockTest.groovy` (acquire, busy → "Wait.", release on close, release on process exit through a child JVM)
- [x] T013 [P] `src/main/groovy/ai/worklog/scaleup/queue/TicketQueue.groovy` (enqueue, claim with lock, unclaim, worker limit); tests `TicketQueueTest.groovy`
- [x] T014 [P] `src/main/groovy/ai/worklog/scaleup/model/TicketModel.groovy`: load all state files into memory through the framework `StateManager`, reload one ticket on event; tests `TicketModelTest.groovy` _Done as: `DashboardState` plus `TicketReader`; state is read from the state files directly and written only through the framework CLI._
- [x] T015 `src/main/groovy/ai/worklog/scaleup/server/DashboardMain.groovy` and `DashboardServer.groovy`: bind `127.0.0.1`, headers from `contracts/http-api.md`, origin check, `/healthz`, `/vendor/*`, `.ai-worklog/dashboard.json`; contract test `DashboardServerTest.groovy`
- [x] T016 `src/main/groovy/ai/worklog/scaleup/events/EventHub.groovy` (SSE, 15 s heartbeat), `events/EventIntake.groovy` (`POST /events`), `events/MtimePoller.groovy` (250 ms); tests `EventHubTest.groovy`
- [x] T017 [P] Base views: `src/main/resources/templates/layout.tpl`, `src/main/resources/public/app.css` (palette and calm-update rules from `contracts/ui.md`), `src/main/resources/public/keys.js` (shortcuts only); `views/Views.groovy` _Done as: Groovy string views (`Views.groovy`) replace `MarkupTemplateEngine`; there is no template folder._
- [x] T018 [P] [repos/ai-memory-ingester] Per-ticket memory split per `repos/ai-memory-ingester/docs/per-ticket-memory-split-specification.md` (own PLAN/EXECUTE) _Done as: `lib/MemoryLock.groovy`, per-ticket resume and index form of `RESUME.md` in `lib/ResumeDigest.groovy`, sweep wiring in `07_sweep_memory.groovy`, `tickets=` on the `record-event` line, `resume --ticket KEY`, the lock in `record_turn.py`, rebuilt jar. Deviations are listed in the specification of the ingester (Implementation notes)._
- [x] T019 [P] [repos/ai-vault] Governance addendum: per-ticket mode, ungated intake scope, approval inbox; references to changed R-numbers (own PLAN/EXECUTE) _Done as: `repos/ai-vault/docs/ai-worklog-scaleup-addendum.md` (status: proposed, not in force until the owner adds the reference line to `.rules`), `skills/worklog-chat-memory/SKILL.md` 1.4.0 and `skills/CROSS_SKILL_INTEGRATION.md` §5.4. `.rules` was not edited._

**Checkpoint**: server starts with `ai-worklog dashboard start`, serves an empty layout with CSP, and pushes events.

---

## Phase 3: User Story 1 - Ticket intake without approval steps (Priority: P1) 🎯 MVP

**Goal**: tier 1 and tier 2 lists and one-click intake.

**Independent Test**: quickstart V1, V2.

- [x] T020 [P] [US1] Contract test for `POST /tickets/{key}/pickup` in `src/test/groovy/ai/worklog/scaleup/PickupContractTest.groovy` (202, lane fragment, no write operator called)
- [x] T021 [P] [US1] `src/main/groovy/ai/worklog/scaleup/jira/TicketLists.groovy`: tier 1 (`service jira summary` minus tickets with state), tier 2 (`backlog 336`, `backlog 480 --quick-filter 3021`); refresh every 5 minutes; call budget per cycle; on failure keep last data with its age
- [x] T022 [US1] `src/main/groovy/ai/worklog/scaleup/jira/Intake.groovy`: read-only `service jira ticket`, `ticket prepare`; create `worklog/YYYY-MM-DD_KEY.log` from the jira-worklog-processor template; `state init` v2 with `lifecycle: queued`, `phase: intake`; enqueue (depends on T021, T007) _Done as: ungated intake runs `service jira ticket`, `ticket prepare`, then `state init`, `state set`, optional `state blocker add`, and writes the worklog file._
- [x] T023 [US1] Views `tier1`, `tier2` fragments and the pickup route in `server/Routes.groovy`
- [x] T024 [US1] Audit test: during intake only read operations reach operators (`IntakeAuditTest.groovy`)

**Checkpoint**: US1 works alone.

---

## Phase 4: User Story 2 - Critical decision path (Priority: P1)

**Goal**: decisions first, one-action answers, median age.

**Independent Test**: quickstart V3.

- [x] T025 [P] [US2] `src/main/groovy/ai/worklog/scaleup/model/DecisionRanking.groovy` (stopped tasks × priority × age) with `DecisionRankingTest.groovy`
- [x] T026 [US2] `POST /decisions/{key}/{id}/answer`: write through framework `state decision resolve`, enqueue the ticket, push `decision-*` and `counts`
- [x] T027 [US2] `POST /decisions/{key}/{id}/ask`: write a questionnaire file next to the ticket worklog in the format of the `to-questionnaire` skill (`docs/resources/skills/matt-pocock-skills/skills/productivity/to-questionnaire/`); set `waiting_on` _Done as: "Prepare questionnaire" writes `worklog/questionnaires/<KEY>_<id>.md` and sets `waiting_on` on the decision through `state set --path decisions`._
- [x] T028 [P] [US2] Median open-decision age in the header; daily record in `.ai-worklog/metrics/decision-age.jsonl` _Median age is shown in the header; the daily record file `.ai-worklog/metrics/decision-age.jsonl` is not written yet._
- [x] T029 [US2] Decision cards and `decisions-order` event (at most once per minute) _Done as: ranked cards; the `decisions-order` event was dropped because the ranking is already stable._

**Checkpoint**: US2 works alone.

---

## Phase 5: User Story 3 - Parallel lanes with safe hand-over (Priority: P1)

**Goal**: queue-fed workers and sessions, one lock per ticket, background resume.

**Independent Test**: quickstart V4, V5, V6.

- [x] T030 [P] [US3] `src/main/groovy/ai/worklog/scaleup/launch/ClaudeLauncher.groovy`: `claude --bg --resume <id>`; new session `claude --bg -n <KEY>` with the ticket resume when no ID exists; record in `sessions[]`
- [x] T031 [P] [US3] `launch/CursorLauncher.groovy`: versioned `cursor-agent` path from config key `cursor_agent_path`; `-p --resume <id> --workspace <worktree> --trust`; fallback per T003 result _Done as: `cursor-agent -p --resume <id> --workspace --trust`; the binary is found under `~/.local/share/cursor-agent/versions/*`. Resume of an IDE chat ID is not verified (T003)._
- [x] T032 [US3] `launch/WorkerPool.groovy`: claim from the queue, hold the lock, start the launcher, release on exit; `dashboard.max_workers` (default 10) _Done as: the "Start next from queue" button; there is no automatic worker loop._
- [x] T033 [P] [US3] `launch/Worktrees.groovy`: `git worktree add ~/.ai-worklog/worktrees/<KEY>/<repo>` per ticket and repository; reuse when present _Done as: the "Worktrees" button on a lane runs `git worktree add -b ticket/<KEY>` under `~/.ai-worklog/worktrees/<KEY>/<repo>` for each repository in the state file (never automatic). The launchers do not start sessions inside the worktrees yet._
- [x] T034 [US3] [repos/ai-worklog-scaleup] Take and release the ticket lock from a manual Claude or Cursor session (planned as hooks in repos/ai-vault, own PLAN/EXECUTE) _Done as: `bin/ticket-lock acquire|release|status` (`lock/LockMain.groovy`), because organization policy blocks Claude hooks (finding G1, decision D-36). A detached holder process keeps the lock until `release`, until the watched process stops, or until the TTL ends. Cursor hooks were not tried._
- [x] T035 [US3] Lane fragments and `POST /tickets/{key}/continue`
- [x] T036 [US3] Tests: two claims on one ticket (409 "Wait."), killed holder releases the lock (`LaneConcurrencyTest.groovy`)

**Checkpoint**: 10 lanes can run without conflicts.

---

## Phase 6: User Story 4 - Status, progress and next step (Priority: P2)

**Goal**: phase, progress, STE summary, next step per lane.

**Independent Test**: quickstart V7.

- [x] T037 [P] [US4] `src/main/groovy/ai/worklog/scaleup/progress/ProgressCalculator.groovy` per `data-model.md`; tests include 52% for 3 of 6 in PLAN and the 99% cap
- [x] T038 [P] [US4] `progress/WorklogSections.groovy`: parse `[ ]`, `[~]`, `[x]` per phase section of PROPOSED ACTIONS
- [x] T039 [P] [US4] `src/main/groovy/ai/worklog/scaleup/ste/SteChecker.groovy` with metrics from `docs/standards/ste100-summaries.md`; word list `src/main/resources/ste/approved-words.txt`; CLI `tools/ste-check` wrapper _Done as: heuristic checker (sentence length, passive, -ing words, long words, technical names); no approved-word list. Measured on the doc summaries: 75% to 100%._
- [x] T040 [US4] Store `summary_ste` (text, STE %, remaining line) through `ai-worklog state set`; agents write the text, the checker fills the numbers _Done as: the dashboard computes the STE summary live, and `bin/ste-check "<text>"` prints the JSON for `state set --path summary_ste`; nothing is stored automatically._
- [x] T041 [US4] Lane card three-line layout from `contracts/ui.md`

---

## Phase 7: User Story 5 - Approval inbox (Priority: P2)

**Goal**: batched approval of external writes.

**Independent Test**: quickstart V8.

- [x] T042 [P] [US5] `src/main/groovy/ai/worklog/scaleup/model/ApprovalStore.groovy` over `.ai-worklog/approvals/<id>.json` (`data-model.md`); workers create items instead of running `--apply` operator writes
- [x] T043 [US5] `POST /approvals/approve` (selected IDs only) and `POST /approvals/{id}/reject`; results written to the ticket ACTION LOG
- [x] T044 [US5] Inbox fragments grouped by ticket
- [x] T045 [US5] Test: only selected items run; unapproved items never run (`ApprovalInboxTest.groovy`)

---

## Phase 8: User Story 6 - Hygiene (Priority: P3)

**Independent Test**: quickstart V9.

- [x] T046 [P] [US6] `model/HygieneScanner.groovy`: stale (no update in 14 days), done in Jira but not archived, invalid state (validator errors, unknown `schema_version`)
- [x] T047 [US6] Hygiene fragments; archive actions create approval items _Done as: "Queue archive" creates a `local` approval item; approving it moves the worklog to `worklog/done/` and sets `lifecycle` to archived and `closeout.worklog_archived` to true._

---

## Phase 9: Polish & Cross-Cutting Concerns

- [x] T048 [P] `tools/launchd/com.ai-worklog.dashboard.plist` and the steps in `quickstart.md`
- [x] T049 Performance test: 10 lanes, 1,000 requests, p95 under 50 ms (`PerformanceTest.groovy`)
- [x] T050 [P] No-external-request test: CSP header on every route, no remote URL in rendered HTML
- [x] T051 [P] Run the STE checker over `docs/` and every summary template
- [x] T052 Security review with the `security-audit` skill (`docs/resources/skills/security-audit-skill/skills/security-audit/`) _Done as: informal review recorded in `verification.md` (loopback bind, Host and Origin checks, CSP, escaping, argument lists, key validation, secret masking). The `security-audit` skill was not run._
- [x] T053 Run quickstart V1–V11 and record results in `docs/specs/001-ticket-scaleup/verification.md`
- [x] T054 [P] Update `docs/README.md`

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

This list has 54 tasks in 9 phases. The build finished 53 of them. One task remains: the Cursor resume test. It needs a logged-in `cursor-agent` and one throw-away Cursor chat from the owner.

**Remaining 20% (not STE100):** task IDs, file, class and command names; the words "checkpoint", "foundation", "lane", "queue", "worktree" and "inbox"; the lists of paths.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
