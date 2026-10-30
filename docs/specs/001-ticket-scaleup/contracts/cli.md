# Contract: Command Line

All commands go through `ai-worklog` (`repos/ai-worklog-framework/bin/ai-worklog`). New entries are added to `shared/command-contract.json` and covered by `CommandContractTest`.

## `ai-worklog dashboard`

| Command | Behaviour | Exit codes |
|---|---|---|
| `dashboard start [--port N] [--no-open] [--daemon]` | Starts the server for the current workspace. Without `--daemon` it runs in the foreground (used by `launchd`). With `--daemon` it starts a background process (log `.ai-worklog/logs/dashboard.log`), waits up to 15 s for `.ai-worklog/dashboard.json`, prints the URL. Opens the browser unless `--no-open` | 0 started (or foreground process ended normally); 1 already running, not built, or bad `--port`; 2 start failed |
| `dashboard status [--json]` | Reads `.ai-worklog/dashboard.json`, checks the process and calls `/healthz`; prints URL, PID, uptime, tickets, lanes, clients, last Jira refresh | 0 running and healthy; 1 not running; 2 running but health check failed |
| `dashboard stop` | Sends a normal stop (SIGTERM) to the process, waits up to 10 s, then forces it; removes `dashboard.json` | 0 stopped; 1 not running |
| `dashboard open` | Opens the browser at the running URL | 0; 1 not running |

The command exists only in the Groovy runtime. It finds the scaleup project at `<workspace>/repos/ai-worklog-scaleup` (override: environment variable `AI_WORKLOG_SCALEUP_ROOT`) and runs `ai.worklog.scaleup.server.DashboardMain` with the class path file `build/ai-worklog-scaleup.classpath`. If that file is missing it prints `Dashboard is not built. Run: gradle -p <root> jar` and exits 1. (The planned `config set-scaleup-root` command was dropped: the sibling-folder default and the environment variable are enough.)

Server options (`ai.worklog.scaleup.server.DashboardMain`): `--workspace PATH`, `--port N` (default 8765; 0 picks a free port), `--no-open`.

## `ai-worklog service jira` (read-only additions in the framework)

| Command | Source | Output |
|---|---|---|
| `service jira boards [--project P] [--name TEXT] [--limit N] [--json]` | Agile REST `/rest/agile/1.0/board` | boards with type and project |
| `service jira board <id> [--json]` | Agile REST `board/{id}`, `configuration`, `/rest/api/2/status`, active sprints | columns with statuses, filter, `status_ids` |
| `service jira backlog <id> [--quick-filter <qf>] [--columns "A,B"] [--limit N] [--json]` | Board work data `/rest/greenhopper/1.0/xboard/work/allData.json?rapidViewId=<id>[&activeQuickFilters=<qf>]` | issues that wait in the chosen board columns (default: first column): key, summary, status, status_id, status_category, column, type, priority, project, assignee, board_id |

Why work data: boards 336 and 480 are kanban boards. Their Agile `/backlog` call answers HTTP 400, and the quick filter JQL is not available through the Agile API on this Jira. The work data call applies the quick filter exactly like the board page. A column name that the board does not have is a user error ("Board column not found: X"). All three commands only read, and they use the existing credential handling.

Boards used by the dashboard (Jira, read on 2026-10-30): board 336 is "DevOps kanban" (columns Backlog, Do zrobienia, Zablokowane, W trakcie, Testy, Gotowe, Odrzucone). Tier 2 uses its column "Do zrobienia". Board 480 is "Tech Titans - DevOps kanban" (columns Backlog, Zawieszone, Otwarty, Do Podjecia, W toku, Code Review, Do Testow, Testy, Do wdrozenia). Tier 2 uses its columns "Otwarty" and "Do Podjecia" with quick filter 3021 ("OnlyDevOps": KD projects, label DevOps, no epics, not closed). The board "Backlog" column holds no mapped statuses, so "waiting" columns replace it.

## Write notification

After every successful `state ... --apply` write, the framework sends `POST http://127.0.0.1:<port>/events` with `{ticket_key, kind}` if `.ai-worklog/dashboard.json` exists (class `DashboardNotifier`). Timeout 200 ms; a failure is ignored; the environment variable `AI_WORKLOG_DASHBOARD_NOTIFY=0` turns it off (the dashboard sets it for its own CLI calls). Worklog and state file changes are also found by the 250 ms file check, so the notice only makes the update faster.

## Summary (STE)

The `dashboard` command starts, checks, stops and opens the dashboard. The framework finds the dashboard build in the sibling folder. Three Jira commands read boards, one board, and the tickets that wait in a board. They do not write. After each state write, the framework tells the dashboard.

**Remaining 20% (not STE100):** command, option, path and class names; the words "daemon", "kanban", "quick filter" and "SIGTERM"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
