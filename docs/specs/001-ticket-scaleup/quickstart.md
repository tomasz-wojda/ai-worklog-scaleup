# Quickstart: Ticket Scale-up

Validation guide for the finished feature. Commands refer to [contracts/cli.md](contracts/cli.md); data to [data-model.md](data-model.md). Results of the last run are in [verification.md](verification.md).

## Prerequisites

1. JDK 27, Gradle and Groovy 6.0.0-beta-3 (`GROOVY_HOME=/opt/groovy/current`).
2. Build the framework: `gradle -p ~/workspace/repos/ai-worklog-framework/groovy classes`.
3. Build this project: `gradle -p ~/workspace/repos/ai-worklog-scaleup jar`. This writes `build/libs/ai-worklog-scaleup.jar` and `build/ai-worklog-scaleup.classpath`.
4. The Jira credentials of the `ai-worklog` Jira operator must work (`ai-worklog service jira whoami`).

## Start, use, stop

1. Start: `ai-worklog dashboard start --daemon`. Expected: the URL `http://127.0.0.1:8765`, and the browser opens (add `--no-open` to prevent that).
2. Check: `ai-worklog dashboard status`. Expected: URL, PID, uptime, ticket count; exit code 0.
3. Open again: `ai-worklog dashboard open`.
4. Stop: `ai-worklog dashboard stop`. Expected: exit 0; `status` then exits 1.

Keys in the page: `j` and `k` move, `Enter` presses the main button, `c` continues the selected ticket, `a` approves the selected inbox items, `d` goes to the answer field, `/` searches.

## Logs

- `.ai-worklog/logs/dashboard-actions.jsonl` records every action, including failures. The page shows the latest 15 in "Recent actions".
- The ticket worklog gets a line in its `ACTION LOG` section for every successful action.
- `.ai-worklog/logs/dashboard.log` holds the process output and Java errors.
- `.ai-worklog/metrics/decision-age.jsonl` records the median age of open decisions (SC-007). One line is written when a value changes, at most every 30 minutes. Each line has the time, the date, `median_age_seconds`, `open_decisions`, `lanes` and `running`.

## Lock a ticket from a manual session

Use this when you work on a ticket in a Claude or Cursor chat and the dashboard must not start it a second time.

1. Take the lock: `bin/ticket-lock acquire KD-1234 --holder claude-chat --workspace ~/workspace`. Add `--watch-pid <pid>` to release it when that process stops.
2. The lane of the ticket shows as running. "Continue" and "Start next" skip it.
3. Release it: `bin/ticket-lock release KD-1234 --workspace ~/workspace`.
4. Check it: `bin/ticket-lock status KD-1234 --workspace ~/workspace`.

A lock that nobody releases ends after 12 hours.

## Run 24/7 with launchd

1. Copy `tools/launchd/com.ai-worklog.dashboard.plist` to `~/Library/LaunchAgents/` (it runs `ai-worklog --workspace /Users/twojda/workspace dashboard start --no-open` in the foreground, with `RunAtLoad` and `KeepAlive`; the log is `.ai-worklog/logs/dashboard.launchd.log`).
2. Load it: `launchctl load ~/Library/LaunchAgents/com.ai-worklog.dashboard.plist`.
3. Expected: after a login or a crash, `ai-worklog dashboard status` exits 0 within about 15 seconds.
4. Remove it: `launchctl unload ~/Library/LaunchAgents/com.ai-worklog.dashboard.plist`.

## Validation scenarios

| # | Scenario | Expected result | Spec | Automated test |
|---|---|---|---|---|
| V1 | Pick up a tier 1 ticket | Worklog and state exist; no external write in the audit | US1, SC-004 | `JiraListsAndIntakeTest`, `DashboardServerTest.testPickUp...` |
| V2 | Pick up a tier 2 ticket from board 480 | Same as V1; `jira.board` = 480 | US1 | `JiraListsAndIntakeTest.testIntakeUsesReadOnlyCalls...` |
| V3 | Three tickets with open decisions | Ranked by stops × priority × age; the answer is stored in under 1 s | US2, SC-003 | `DecisionRankingTest`, `DashboardServerTest.testAnswerDecision...` |
| V4 | Two sessions claim the same ticket | The second gets "Ticket KEY is held by ... Wait." | US3 | `LockAndQueueTest`, `DashboardServerTest.testContinueUsesTheLock...` |
| V5 | Kill the holder process | The next claim succeeds | US3 | `LockAndQueueTest.testKilledHolderProcessReleasesTheLock` |
| V6 | Continue a Claude ticket | `claude --bg --resume <id>` (or `-n KEY` for a new session) runs; the session is recorded | US3 | `JiraListsAndIntakeTest.testLauncherCommandShapes` |
| V7 | Ticket in PLAN with 3 of 6 items checked | Progress 52% | US4 | `ProgressCalculatorTest.testPlanWithHalfTheItemsGivesFiftyTwoPercent` |
| V8 | Approve 2 of 3 pending writes | Only the selected `service ... --apply` items run | US5 | `DashboardServerTest.testApprovalInbox...` |
| V9 | State file with `schema_version: 99` | Listed in hygiene; file unchanged | US6 | `TicketReaderTest.testUnsupportedVersion...` |
| V10 | Reload with the browser tools open | Zero requests to other hosts; CSP header present | SC-005 | `DashboardServerTest.testPageHasSecurityHeaders...` |
| V11 | 10 lanes active, 1,000 requests | p95 under 50 ms | SC-001, SC-002 | `DashboardServerTest.testResponseTimeP95...` |
| V12 | Change a state file | The page section changes in under 1 s | FR-016, SC-003 | `DashboardServerTest.testWriteIsPushed...`, `MtimePollerTest` |
| V13 | State with credential-like fields | The page shows none of them | FR-018 | `DashboardServerTest.testPageNeverShowsCredentialLikeStateFields` |

## Summary (STE)

Build both projects. Start the dashboard with one command. Use `launchd` to keep it on all day. The table lists 13 checks, and each one has an automated test.

**Remaining 20% (not STE100):** command, file, test and key names; the words "launchd", "plist", "dashboard" and "lane"; the table.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
