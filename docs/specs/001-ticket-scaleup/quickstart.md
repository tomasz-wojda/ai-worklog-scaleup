# Quickstart: Ticket Scale-up

Validation guide for the finished feature. Commands refer to [contracts/cli.md](contracts/cli.md); data to [data-model.md](data-model.md).

## Prerequisites

1. JDK 27 and Groovy 6.0.0-beta-3 are installed.
2. `repos/ai-worklog-framework` is built: `gradle -p groovy classes`.
3. This repository is built: `gradle build` (produces `build/libs/ai-worklog-scaleup.jar`).
4. Tell the framework where the jar is: `ai-worklog config set-scaleup-root ~/workspace/repos/ai-worklog-scaleup`.

## Start, use, stop

1. Start: `ai-worklog dashboard start`. Expected: the browser opens `http://127.0.0.1:8765`.
2. Check: `ai-worklog dashboard status`. Expected: URL, PID, uptime, ticket count.
3. Stop: `ai-worklog dashboard stop`. Expected: exit 0; `status` then exits 1.

## Run 24/7 with launchd

1. Create `~/Library/LaunchAgents/com.ai-worklog.dashboard.plist` with `ProgramArguments` = `ai-worklog dashboard start --no-open`, `RunAtLoad` = true, `KeepAlive` = true.
2. Load it: `launchctl load ~/Library/LaunchAgents/com.ai-worklog.dashboard.plist`.
3. Expected: after a login or a crash, `ai-worklog dashboard status` exits 0.

## Validation scenarios

| # | Scenario | Expected result | Spec |
|---|---|---|---|
| V1 | Pick up a tier 1 ticket | Worklog and state exist in under 2 minutes; no external write in the audit | US1, SC-004 |
| V2 | Pick up a tier 2 ticket from board 480 | Same as V1; `jira.board` = 480 | US1 |
| V3 | Three tickets with open decisions | Order by stopped tasks × priority × age; answer stored in under 1 s | US2, SC-003 |
| V4 | Two sessions claim the same ticket | Second gets HTTP 409 / "Wait." | US3 |
| V5 | Kill the holder process | Next claim succeeds | US3 |
| V6 | Continue a Claude ticket | `claude --bg --resume <id>` runs; lane shows running | US3 |
| V7 | Ticket in PLAN with 3 of 6 items checked | Progress 52% | US4 |
| V8 | Approve 2 of 3 pending writes | Only 2 run | US5 |
| V9 | State file with `schema_version: 99` | Listed in hygiene; file unchanged | US6 |
| V10 | Open browser dev tools, reload | Zero requests to other hosts; CSP header present | SC-005 |
| V11 | 10 lanes active, 1,000 page requests | p95 under 50 ms | SC-001, SC-002 |

## Summary (STE)

Build both projects. Start the dashboard with one command. Use `launchd` to keep it on all day. Then do the 11 checks in the table to prove that the feature works.

**Remaining 20% (not STE100):** command, file and key names; the words "launchd", "plist", "dashboard" and "lane"; the table.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
