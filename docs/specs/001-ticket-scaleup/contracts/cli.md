# Contract: Command Line

All commands go through `ai-worklog` (`repos/ai-worklog-framework/bin/ai-worklog`). New entries are added to `shared/command-contract.json` and covered by `CommandContractTest`.

## `ai-worklog dashboard`

| Command | Behaviour | Exit codes |
|---|---|---|
| `dashboard start [--port N] [--no-open]` | Starts the server in this JVM (foreground) or, with `--daemon`, as a background process; writes `.ai-worklog/dashboard.json` `{pid, port, started_at}`; opens the browser unless `--no-open` | 0 started; 1 already running (prints URL); 2 system error |
| `dashboard status [--json]` | Calls `/healthz`; prints URL, PID, uptime, tickets, lanes, last Jira refresh | 0 running; 1 not running |
| `dashboard stop` | Graceful stop: releases locks held by the dashboard process, closes SSE streams | 0 stopped; 1 not running |
| `dashboard open` | Opens the browser at the running URL | 0; 1 not running |

The framework command loads the scaleup jar from the path in global config key `scaleup_root` and calls its entry class `ai.worklog.scaleup.server.DashboardMain`. If the key is not set, it prints `Run 'ai-worklog config set-scaleup-root <path>'` and exits 1.

## `ai-worklog config set-scaleup-root <path>`

Stores `scaleup_root` in the global config. Validates that `<path>/build/libs/ai-worklog-scaleup.jar` exists. Exit 0 or 1.

## `ai-worklog service jira` (new read-only operations)

| Command | REST call | Output |
|---|---|---|
| `service jira board <id> [--json]` | `GET /rest/agile/1.0/board/{id}` | board name, type, `location.projectKey` |
| `service jira backlog <id> [--quick-filter <qf>] [--limit N] [--json]` | `GET /rest/agile/1.0/board/{id}/backlog` with `jql` from `GET /rest/agile/1.0/board/{id}/quickfilter/{qf}` | issues: key, summary, status, priority, assignee, updated |

Both follow the existing operator report schema (`schemas/jira-operator-report.schema.json`) and the existing credential handling. No write.

## Write notification

After every successful `--apply` write of state or worklog, the framework sends `POST http://127.0.0.1:<port>/events` with `{ticket_key, kind}` if `.ai-worklog/dashboard.json` exists. Timeout 200 ms; failure is ignored.

## Summary (STE)

The `dashboard` command starts, checks, stops and opens the dashboard. One config command tells the framework where the dashboard jar is. Two new Jira commands read a board and its backlog. They do not write. After each write, the framework tells the dashboard.

**Remaining 20% (not STE100):** command, option, path and class names; the words "config", "backlog", "daemon" and "graceful"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
