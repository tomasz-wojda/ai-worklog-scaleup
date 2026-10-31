# Verification: 001-ticket-scaleup

Date: 2026-10-30. Environment: macOS, OpenJDK 27, Groovy 6.0.0-beta-3, Gradle 9.8.2, Javalin 6.7.0.

## Commands that ran and their results

| Command | Result |
|---|---|
| `gradle clean test jar` in `repos/ai-worklog-scaleup` | 80 tests, 0 failures, 0 errors; `checkVendor` passed; jar and class path file written |
| `gradle -p groovy test` in `repos/ai-worklog-framework` | 489 tests, 0 failures, 0 errors |
| `.venv/bin/python -m pytest -c python/pyproject.toml tests/ -q` in the framework | 335 passed, 190 skipped (the parity tests are skipped by design) |
| `ai-worklog dashboard start --daemon --no-open --port 8765` (real workspace) | started; `status` exit 0; second `start` exit 1 ("already running"); `status --json` showed `healthy: true`, 16 tickets, 10 lanes; `stop` exit 0 |
| Page request on the real workspace | HTTP 200 in about 6 ms; title `(26) Worklog`; 26 open decisions and blockers ranked; 10 lanes; hygiene table with 8 rows |
| Tier lists on the real workspace (real Jira, read-only calls) | tier 1: 13 tickets; tier 2: 70 tickets from boards 336 and 480 |
| `ai-worklog service jira board 336` and `board 480` | READY: 336 = "DevOps kanban", 480 = "Tech Titans - DevOps kanban" |
| `ai-worklog service jira backlog 480 --quick-filter 3021 --columns "Otwarty,Do Podjęcia" --limit 5` | READY with 5 issues (truncated), columns and priorities filled |
| `ai-worklog service jira backlog 336 --columns "Do zrobienia" --limit 3` | READY with 3 issues |
| Framework CLI regression in a temporary workspace | `state init`, `list`, `show`, `set` (summary, lifecycle, phase, sessions), `blocker add/resolve`, `decision add/resolve`, `day start`, `day end`, `delivery status`, `closeout report`: rc 0. Rejected as designed (rc 1): `lifecycle bogus`, `schema_version 3`. `dashboard status` and an unknown action: rc 1 |
| Read-only checks on the real workspace | `state show` for all 16 state files: rc 0; `day start`: rc 0; no real state or worklog file changed |
| STE checker over the "Summary (STE)" section of every document in `docs/` | 100% for every document; the checker is a heuristic and has false positives (for example "are open" counts as passive) |

## Validation scenarios (quickstart V1–V13)

Each scenario has an automated test (named in `quickstart.md`) and all pass. Measured values from those tests:

| Scenario | Measured |
|---|---|
| V7 progress | PLAN with half the items: 52% |
| V11 speed | 1,000 requests with 10 lanes: p95 under 50 ms (test asserts it) |
| V12 push | a state file change reaches the SSE stream in under 1 s (test asserts it; the file check runs every 250 ms) |
| V5 lock | a killed holder process frees the lock (child JVM test) |

## Fixes after the first real use (2026-10-30)

- The page followed the system dark mode and used small text. Fixed: light theme forced, 17px base size, explicit colours (13 colour pairs tested for WCAG AA).
- Resolving a blocker left no trace: the note was dropped, nothing reached the worklog, and no action log existed. Fixed: every action is logged (`dashboard-actions.jsonl`, "Recent actions"), successful actions add a line to the worklog ACTION LOG, and a blocker note is stored in the blocker.
- The blocker index counted only active blockers, while the CLI counts all of them, so a resolved blocker in front could make the dashboard close the wrong one. Fixed and tested.

## Open tasks

None. T003 finished on 2026-10-31 (see below). All 54 tasks are done (see `tasks.md`).

## Success criteria (SC-001 to SC-007)

| SC | Status | Evidence |
|---|---|---|
| SC-001 10 tickets, no lock conflict | Tested in parts | Different tickets do not block each other (`LockAndQueueTest`); the page and the p95 test run with 10 lanes. Ten real sessions were not run. |
| SC-002 p95 under 50 ms | Met | `testResponseTimeP95...` asserts it with 10 lanes and 1,000 requests |
| SC-003 change visible in under 1 s | Met | `testWriteIsPushedOverSseWithinOneSecond`, `MtimePollerTest` |
| SC-004 intake without a human step, under 2 minutes | Not measured | Intake is tested with a stub of the command line. No real ticket was picked up, so the real time is unknown. |
| SC-005 zero requests to other hosts | Met | CSP `default-src 'self'` and a test that rejects any external URL in the page |
| SC-006 every summary at 80% STE or more | Tool built, rule not yet met by old text | The checker runs on every lane card and shows the percentage and the "Remaining 20%" line. Summaries that sessions wrote before the standard measure 0% to 100%. New summaries must pass. |
| SC-007 median age shown and recorded each day | Met since 2026-10-31 | Shown in the top bar; recorded in `.ai-worklog/metrics/decision-age.jsonl` (`DecisionMetricsTest`, 3 tests). The baseline of 2026-10-30 was not recorded, because the record did not exist yet. |

## Analysis findings from the planning run

| ID | Finding | Status |
|---|---|---|
| U1 | No contract for creating approval items | Closed: `POST /approvals` in `contracts/http-api.md`, tested |
| C1 | No test for "change visible in under 1 s" | Closed: `testWriteIsPushedOverSseWithinOneSecond`, `testBackgroundThreadDetectsChangeWithinOneSecond` |
| C2 | No test that credentials never show | Closed: `testPageNeverShowsCredentialLikeStateFields`; approval previews are masked |
| G1 | Session lock hooks versus the `.rules` ban on Claude hooks | Closed: no hooks; `bin/ticket-lock` (D-36, T034) and addendum rule A4 (T019) |
| A1 | Stale rule only in tasks | Closed: FR-015 now says 14 days |

## Informal security review (T052)

Checked in code and tests: bind to `127.0.0.1` only; Host header check against DNS rebinding (421); POST needs same origin or loopback plus `X-Ai-Worklog`; CSP `default-src 'self'` with no inline script or style; all dynamic text escaped by `Views.esc`; ticket keys and ids validated by regular expressions before use in paths or commands; every external command is started from an argument list (no shell); approvals run only `service ... --apply` commands; secrets in approval previews and commands are masked; no credential file is read by the dashboard (the framework operators read them). Not done: the formal `security-audit` skill run.

## What was not verified

- **The look of the page in a browser.** The owner looked at it on 2026-10-31, found the dark-mode contrast, the small text and the overlapping lane buttons, and confirmed the page after the fixes ("reload looks fine"). No screenshot test exists.
- **A Cursor session started by the dashboard.** The new-session command line is tested through a stub. The dashboard never started a real `cursor-agent` run. Resume of a chat that the command line created is untested (`create-chat` hung).
- **Real `claude --bg` and `cursor-agent` runs.** The command lines are tested; the programs were not started by the tests.
- **Intake and approvals against the real Jira.** They are tested with a stub of the command line. Running "Pick up" on a real ticket would create a real worklog and state file, so it was left for the owner.
- **`launchd`.** The plist passes `plutil -lint`; it was not loaded.
- **The worktree button, the questionnaire action and the archive request** are tested with temporary git repositories and a stub of the command line, not with your real repositories.
- **The addendum is not in force.** `repos/ai-vault/docs/ai-worklog-scaleup-addendum.md` is a proposal until the owner adds the reference line to `.rules`.
- **The new ingester jar and the lock were checked on generated data only.** The copy of the real journal and worklogs into a scratch folder was not done; the first real run is the next sweep and `record_turn.py` call on the real workspace.
- **`ticket-lock` from a Cursor chat.** It was run only from Claude Code. The command is the same, but a Cursor session was not tested.

## Cursor resume test (T003)

- With a throw-away IDE chat, `cursor-agent -p --resume <id> --workspace <workspace> --trust` answered "OK".
- The resumed model did not know the earlier messages of the chat. The IDE transcript file of the chat was rewritten (10,217 to 286 bytes, then 699 bytes after a second call).
- Result: decision D-38. The Cursor launcher starts a new session and never resumes a chat ID. One launcher test was rewritten; 95 tests pass.

## Memory split, addendum and ticket lock (T018, T019, T034)

- `repos/ai-memory-ingester`: new suite `tests/test_memory_lock_suite.groovy` (34 checks: lock, busy lock, active tickets, per-ticket resume, budgets, currency check, index form, atomic write). The existing suites pass unchanged: journal 25, retrieval 31, query 68, chatlog 100, reconciliation 32, shadow validation 44, worklog 42.
- End-to-end on a generated workspace with the rebuilt jar: `sweep-memory` finished with `failures=0` and wrote the ticket resume and the index; a second sweep without changes wrote none (`ticket_resumes=0`); `AI_MEMORY_RESUME_MODE=global` restored the old format; `resume --ticket` printed the ticket resume; 13 other commands exited 0.
- `repos/ai-vault`: `tests/test_harness_record_turn.py` has 4 new tests (busy lock exits 75 and records nothing, wait for a short lock, off switch, 20 parallel entries of 200 KB stay whole). All 105 tests pass. `scripts/validate-skills.sh` passes.
- `repos/ai-worklog-scaleup`: `LockMainTest` has 7 tests (acquire, busy, release, watched process, TTL, refusal of a dashboard lock, stale lease, status, usage errors). Total: 92 tests, 0 failures. `bin/ticket-lock` was run by hand: the holder survived between tool calls.

## Shared repositories and worktree names

- A lane card shows "Shares repo X with KD-Y" when another active or running lane lists the same repository. Names with an owner prefix, such as `owner/repo`, match the plain name.
- The Worktrees button now accepts `owner/repo` names and uses the part after the slash. KD-8130 and SCTASK1759003 list such names.
- Tests: 85 pass in the new project (5 new: name handling, three overlap cases, one page test).
- Not checked: the warning in a browser, and the Worktrees button on the real repositories.

## Summary (STE)

All tests pass: 95 in the new project and 489 plus 335 in the framework. The dashboard ran on the real workspace with real data. The list below the table names what was not checked. The most important gaps are that no real Continue run and no real intake were done, and that Cursor tickets start a new session instead of resuming a chat (T003, D-38).

**Remaining 20% (not STE100):** command, test, file and header names; the words "SSE", "CSP", "stub", "launchd" and "heuristic"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
