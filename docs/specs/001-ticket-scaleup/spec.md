# Feature Specification: Ticket Scale-up (10x volume, 10x speed)

**Feature Branch**: `001-ticket-scaleup`
**Created**: 2026-10-30
**Status**: Draft
**Input**: User description: "Scale up ticket work with ai-worklog-framework: many tickets at the same time, a dashboard with ticket states, continue a ticket from the dashboard, list tickets not started, automatic intake up to worklog and state file creation, next-step analysis and progress percentage per ticket, STE100 summaries, a faster critical decision path, 10x more work and 10x faster."

## User Scenarios & Testing *(mandatory)*

### User Story 1 - Ticket intake without approval steps (Priority: P1)

The engineer sees two lists of tickets that have no worklog yet. Tier 1 holds tickets assigned to the engineer. Tier 2 holds the backlog of the two team boards. The engineer selects "Pick up". The system reads the ticket and its context from external systems (read-only), then creates the local worklog and the ticket state. No approval step stops this flow.

**Why this priority**: Intake today needs several manual prompts and approvals per ticket. Automatic intake is the first step to 10x volume.

**Independent Test**: Pick up one tier 1 ticket and one tier 2 ticket. Each gets a worklog and a state file with the ticket facts, and no external system receives a write.

**Acceptance Scenarios**:

1. **Given** a tier 1 ticket without a worklog, **When** the engineer selects "Pick up", **Then** a worklog and a state file exist within 2 minutes and the ticket moves to the active lanes.
2. **Given** a tier 2 ticket, **When** the engineer selects "Pick up", **Then** the same result occurs and the ticket keeps its board and column.
3. **Given** an external system is not reachable during intake, **When** intake runs, **Then** the state records the missing data as unknown and the ticket shows a blocker; no file is half written.
4. **Given** intake runs, **When** it finishes, **Then** an audit of external calls shows read operations only.

---

### User Story 2 - Critical decision path (Priority: P1)

The first section of the dashboard lists every open decision and blocker that needs the engineer. The list is ranked by the number of stopped tasks, the ticket priority and the age. Each item shows the question, a proposed answer with evidence, and the tasks it stops. The engineer answers with one action. The waiting worker continues.

**Why this priority**: With many tickets in parallel, most delay comes from decisions that wait for a human.

**Independent Test**: Create three tickets with open decisions of different age and impact. The order matches the ranking rule, and an answer is stored in the ticket state and wakes the waiting worker.

**Acceptance Scenarios**:

1. **Given** open decisions on several tickets, **When** the dashboard opens, **Then** they appear first, ranked by stopped tasks, priority and age.
2. **Given** a decision with a proposed answer, **When** the engineer accepts it, **Then** the decision is resolved in the ticket state within 1 second and the worker for that ticket continues.
3. **Given** a decision that another person must make, **When** the engineer selects "ask", **Then** the system produces a ready questionnaire for that person and marks the decision as waiting on them.
4. **Given** any open decisions, **When** the dashboard shows them, **Then** it also shows the median age of open decisions.

---

### User Story 3 - Parallel lanes with safe hand-over (Priority: P1)

Many tickets move at the same time. A shared queue gives each ticket to one holder: a background worker, a Claude session or a Cursor session. A ticket has one lock. The lock is released when the holder stops. Each ticket works in its own worktree per repository. The engineer selects "Continue" on a ticket, and the existing session for that ticket continues in the background.

**Why this priority**: Parallel work is the base of the 10x volume target.

**Independent Test**: Start 10 tickets through the queue. No ticket has two holders. Stopping a holder releases its lock. "Continue" resumes the recorded session for the ticket in the background.

**Acceptance Scenarios**:

1. **Given** a ticket held by one session, **When** a second session tries to take it, **Then** the second session gets a "wait" result and does not change the ticket.
2. **Given** the holder process stops, **When** the next holder asks for the ticket, **Then** the lock is free.
3. **Given** a ticket with a recorded Claude or Cursor session, **When** the engineer selects "Continue", **Then** that session continues in the background and the lane shows it as running.
4. **Given** two tickets that change the same repository, **When** both run, **Then** each uses its own worktree.

---

### User Story 4 - Status, progress and next step per ticket (Priority: P2)

Each active ticket shows its phase, a progress percentage, a short status summary and the next step. The summary uses about 80% STE100 and states what the other 20% contains.

**Why this priority**: The engineer must see where every ticket is at a glance, without a read of long worklogs.

**Independent Test**: For a ticket in each phase, the shown percentage matches the formula, and the summary passes the STE checker at 80% or more.

**Acceptance Scenarios**:

1. **Given** a ticket in PLAN with 3 of 6 plan items checked, **When** the lane renders, **Then** progress = 10 + 25 + 10 + 15 × 0.5 = 52.5%, shown as 52%.
2. **Given** a ticket with an unknown or skipped check, **When** all other work is complete, **Then** progress stays below 100% and shows the reason.
3. **Given** any summary, **When** it renders, **Then** it shows its STE percentage and its "Remaining 20%" line.

---

### User Story 5 - Approval inbox (Priority: P2)

Every write to an external system waits in one inbox, grouped by ticket. Each item shows a preview. The engineer selects several items and approves them with one action.

**Why this priority**: Writes stay safe, but the engineer no longer waits on one gate at a time.

**Independent Test**: Queue writes from three tickets. Approve two in one action. Only those two run; the third stays waiting.

**Acceptance Scenarios**:

1. **Given** pending writes, **When** the engineer approves a selection, **Then** only the selected writes run and each result is recorded in its ticket.
2. **Given** a pending write, **When** nobody approves it, **Then** it never runs.

---

### User Story 6 - Hygiene (Priority: P3)

The dashboard lists stale tickets, tickets done but not archived, and state files that fail validation. Archive actions go through the approval inbox.

**Why this priority**: Clean lists keep the view fast and true, but this is not on the critical path.

**Independent Test**: A state file with an invalid value appears in hygiene with the exact error.

**Acceptance Scenarios**:

1. **Given** a ticket with status done in Jira and an unarchived worklog, **When** the dashboard loads, **Then** it appears under hygiene.
2. **Given** a state file with an unknown schema version, **When** the dashboard loads, **Then** it appears under hygiene with a clear message and is not changed.

---

### Edge Cases

- A Jira call fails or hits a rate limit during a list refresh: the list keeps the last good data and shows its age; it never shows "no tickets".
- A holder process stops while it writes state: the atomic write keeps the last complete file, and the lock releases.
- A Cursor IDE chat ID cannot be resumed from the command line: the lane shows "resume not available" and offers a new background session with the ticket resume.
- The dashboard is not running: all command-line tools work as before.
- Two writers update the shared journal at the same time: one waits for the lock and retries; no record is lost.
- A state file has no schema version: it is read as version 1.

## Requirements *(mandatory)*

### Functional Requirements

- **FR-001**: System MUST list tier 1 tickets (assigned to the engineer, no worklog yet) and tier 2 tickets (backlog of the two team boards, with the board quick filter applied).
- **FR-002**: System MUST create the worklog and the ticket state for a picked-up ticket after read-only calls only, with no approval step.
- **FR-003**: System MUST NOT write to any external system without an approved inbox item.
- **FR-004**: System MUST keep a governance mode per ticket, independent of other tickets.
- **FR-005**: System MUST show open decisions and blockers first, ranked by stopped tasks, ticket priority and age.
- **FR-006**: System MUST let the engineer resolve a decision with one action and record it in the ticket state.
- **FR-007**: System MUST show the median age of open decisions.
- **FR-008**: System MUST give each ticket to at most one holder at a time and release the lock when the holder process stops.
- **FR-009**: System MUST use one worktree per ticket and repository for changes.
- **FR-010**: System MUST continue a ticket's recorded Claude or Cursor session in the background on request.
- **FR-011**: System MUST let Claude sessions, Cursor sessions and the background orchestrator take tickets from one shared queue.
- **FR-012**: System MUST compute progress with the approved formula and cap it below 100% while unknown or skipped checks exist.
- **FR-013**: System MUST show for each active ticket: phase, progress, summary, STE percentage, "Remaining 20%" line and next step.
- **FR-014**: System MUST group pending external writes by ticket and allow batch approval of a selection.
- **FR-015**: System MUST list stale tickets (an active, queued or waiting ticket whose state file has not changed for 14 days), tickets done but not archived, and invalid state files.
- **FR-016**: System MUST show a state change in the browser within 1 second.
- **FR-017**: System MUST run fully on the local machine, accept connections from the local machine only, and load no resource from another host.
- **FR-018**: System MUST NOT show or log credentials.
- **FR-019**: System MUST be started, stopped and checked with one command each, and MUST restart after a crash or login for 24/7 use.
- **FR-020**: System MUST keep working when the dashboard is not running.
- **FR-021**: Ticket state MUST carry a schema version; tools MUST stop with a clear message on an unknown version.
- **FR-022**: Memory files MUST be per ticket; the shared journal MUST accept parallel writers without loss.
- **FR-023**: The UI MUST follow the low-fatigue rules: light palette, stable order, no row jumps, no sounds or pop-ups, keyboard shortcuts.
- **FR-024**: Every summary MUST follow `docs/standards/ste100-summaries.md`.

### Key Entities

- **Ticket state**: one per ticket; phase, governance mode, lifecycle, Jira facts, progress, lock, sessions, decisions, blockers, next step, summary, schema version.
- **Queue item**: a ticket waiting for a holder, with its priority and the time it was added.
- **Lock**: the single right to work on a ticket, with holder, process, host, start time and last heartbeat.
- **Session**: a recorded Claude or Cursor conversation for a ticket, with its ID and worktree.
- **Decision**: a question that needs a human, with owner, age, stopped tasks, proposed answer and evidence.
- **Approval item**: a pending external write with its preview, ticket and result.
- **Dashboard event**: a change notice that updates one part of the page.

## Success Criteria *(mandatory)*

### Measurable Outcomes

- **SC-001**: 10 tickets are active at the same time without a lock conflict or a lost update.
- **SC-002**: Dashboard pages and actions answer in under 50 ms at the 95th percentile on the local machine.
- **SC-003**: A state change is visible in the browser in under 1 second.
- **SC-004**: Intake of one ticket finishes with no human step, in under 2 minutes.
- **SC-005**: The browser makes zero requests to other hosts (enforced, not only measured).
- **SC-006**: Every summary measures 80% STE or more on the local checker.
- **SC-007**: The median age of open decisions is shown and recorded each day, so that the 10x speed target can be measured against the 2026-10-30 baseline.

## Assumptions

- Owner-fixed technical choices (from `docs/research/decision-log.md`): Groovy with Javalin in the same JVM as `ai-worklog.jar`, Bulma, htmx with SSE, Bootstrap Icons, `ai-worklog dashboard start`, `launchd`.
- Boards: rapidView 336 and rapidView 480 with quickFilter 3021 are the DEVOPS and KD boards; which ID is which project is not verified yet.
- Resume of a Cursor IDE chat by ID through `cursor-agent --resume` does not work (T003, D-38): the context is lost and the chat transcript is rewritten. A Cursor ticket starts a new background session. Claude Code background resume is available (`claude --bg --resume`).
- One engineer uses the system on one machine. Other users are out of scope; their access needs Privacy Legal approval first.
- ServiceNow SCTASK tickets are out of scope for the ticket lists in this feature.
- The ai-vault rules change (per-ticket mode, approval inbox) is delivered by a separate governance addendum.

## Summary (STE)

This feature lets one engineer work on 10 tickets at the same time. Intake runs without approval and creates the worklog and state. Open decisions show first and close with one action. A queue and a lock per ticket keep parallel work safe. Each ticket shows its phase, progress, summary and next step. External writes wait in one inbox for approval. Everything stays on the local machine.

**Remaining 20% (not STE100):** product and command names; the words "dashboard", "backlog", "orchestrator", "worktree", "inbox", "lock", "heartbeat" and "percentile"; the MUST rule keywords; some sentences over 20 words.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
