# Data Model: Ticket Scale-up

## TicketState (schema v2)

File: `.ai-worklog/state/<KEY>.json`. Owner of the schema: `repos/ai-worklog-framework/schemas/ticket-state.schema.json`. All v1 fields stay. v2 adds:

| Field | Type | Values / rules |
|---|---|---|
| `schema_version` | integer | `2`; immutable through `state set` |
| `lifecycle` | string | `queued`, `active`, `waiting_decision`, `parked`, `done`, `archived` |
| `jira` | object | `status`, `column`, `board` (336 or 480 or null), `priority`, `assignee`, `updated` (ISO time) |
| `phase` | string | `intake`, `research`, `innovate`, `plan`, `execute`, `verify`, `closeout` |
| `progress` | object | `percent` (0–100, integer), `phase_base`, `phase_fraction` (0–1), `capped_reason` (string or null) |
| `lock` | object or null | `holder` (`orchestrator`, `claude`, `cursor`), `pid`, `host`, `acquired_at`, `heartbeat_at` (mirror of the lease, for display) |
| `sessions` | array | items `{tool: claude|cursor, id, worktree, started_at, last_resume_at}` |
| `summary_ste` | object | `text`, `ste_percent` (0–100), `remaining` (the "Remaining 20%" line) |
| `decisions[]` (extended) | object | adds `asked_at`, `stops[]` (task IDs), `proposed_answer`, `evidence_refs[]`, `waiting_on` (person or null) |

Validation:
- `governance_mode` stays per ticket and is the only mode source for that ticket.
- `progress.percent` = 100 only if `capped_reason` is null and `phase` = `closeout` with all checks passed.
- Unknown `schema_version` → the tool stops with `Unsupported ticket state schema_version <n>`.

Migration v1 → v2 (one time, recorded in the ticket ACTION LOG): add `schema_version: 2`, `lifecycle` from the worklog `STATUS: CURRENT:` line (`DONE` → `done`, `PARKED`/`ZAWIESZONE` → `parked`, otherwise `active`), `phase` from `governance_mode`, empty `sessions`, null `lock`, computed `progress`.

## Progress formula

| Phase | Weight |
|---|---|
| intake | 10 |
| research | 25 |
| innovate | 10 |
| plan | 15 |
| execute | 25 |
| verify | 10 |
| closeout | 5 |

`percent = floor(sum(weights of completed phases) + weight(current phase) × fraction)`, where `fraction` = checked items (`[x]` = 1, `[~]` = 0.5) ÷ all items in the current phase section of PROPOSED ACTIONS; no items → 0. If any check is `unknown`, `skipped`, `truncated` or `unsupported`, `percent` is capped at 99 and `capped_reason` names the check.

## QueueItem

Table `queue` in `.ai-worklog/queue.sqlite`: `ticket_key` (primary key), `tier` (1 or 2), `priority`, `enqueued_at`, `claimed_by` (null or holder ID), `claimed_at`. A claim is an atomic update inside a transaction; the per-ticket lock must succeed before the claim commits.

## Lock (lease)

File `.ai-worklog/locks/<KEY>.sqlite`, held open with `BEGIN EXCLUSIVE` by the holder process. Table `lease`: `holder`, `pid`, `host`, `acquired_at`, `heartbeat_at` (updated every 10 s). Release: commit/close, or process exit. See [contracts/lock-and-queue.md](contracts/lock-and-queue.md).

## ApprovalItem

File `.ai-worklog/approvals/<id>.json`: `id`, `ticket_key`, `system` (jira, jenkins, automox, github, argocd, tempo, newrelic), `operation`, `preview` (exact command and payload summary, credentials redacted), `created_at`, `status` (`pending`, `approved`, `rejected`, `done`, `failed`), `result`, `decided_at`.

## DashboardEvent

In memory and over SSE: `name` (see [contracts/http-api.md](contracts/http-api.md)), `ticket_key` or null, `html` (fragment), `at`.

## State transitions (lifecycle)

`queued → active → (waiting_decision ⇄ active) → done → archived`; any state → `parked` and back to `active` by the engineer.

## Summary (STE)

Each ticket keeps one state file, version 2. Version 2 adds the lifecycle, Jira facts, phase, progress, lock view, sessions and the STE summary. A fixed formula gives the progress. The queue, the lock, the approval items and the page events each have a fixed form.

**Remaining 20% (not STE100):** field, file and value names; the words "lifecycle", "queue", "lease", "heartbeat" and "migration"; the tables and the formula.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
