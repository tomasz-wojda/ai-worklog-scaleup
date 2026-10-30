# Contract: Dashboard HTTP API

Base URL: `http://127.0.0.1:<port>` (default port 8765; set in workspace config `dashboard.port`). The server binds to `127.0.0.1` only.

## Response headers (every response)

| Header | Value |
|---|---|
| `Content-Security-Policy` | `default-src 'self'; connect-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; font-src 'self'; frame-ancestors 'none'` |
| `X-Content-Type-Options` | `nosniff` |
| `Referrer-Policy` | `no-referrer` |
| `Cache-Control` | `no-store` for HTML, fragments and JSON; `no-cache` for static files (the browser re-checks, so a new build shows at once) |

## Endpoints

| Method | Path | Request | Response | Notes |
|---|---|---|---|---|
| GET | `/` | none | Full HTML page | Sections in order: decisions, approvals, lanes, tier 1, tier 2, hygiene |
| GET | `/events` | none | `text/event-stream` | One stream per tab; heartbeat comment every 15 s; the client must send `Accept: text/event-stream` (browsers do) |
| POST | `/events` | JSON `{ticket_key, kind}` | `204` | Sent by CLI writes and agent hooks; only from `127.0.0.1` and with header `X-Ai-Worklog: 1`; reloads that ticket and pushes all sections |
| POST | `/approvals` | JSON `{ticket_key, system, operation, preview, command[]}` | `201` + the stored item as JSON | How a worker queues an external write (closes analysis finding U1). Same caller rules as `POST /events`. Secrets in `preview` and `command` are masked (`token=`, `password=`, `Bearer ...`). `system` is one of jira, jenkins, automox, github, argocd, tempo, newrelic (`local` items are created only by the dashboard itself). `400` for a bad key or system |
| POST | `/tickets/{key}/pickup` | none | `200` + notice fragment | Starts ungated intake in the background (read-only external calls, then local worklog, state and queue entry) |
| POST | `/tickets/{key}/continue` | form `tool=claude\|cursor` (optional) | `200` + notice fragment | Takes the ticket lock, then resumes or starts the recorded session in the background; records the session in `sessions[]`. A held lock gives "Ticket KEY is held by HOLDER ... Wait." |
| POST | `/tickets/{key}/worktrees` | none | `200` + notice fragment | Runs `git worktree add -b ticket/<KEY>` under `~/.ai-worklog/worktrees/<KEY>/<repo>` for each repository in the state file `repositories` list; an existing worktree is kept |
| POST | `/tickets/{key}/archive-request` | none | `200` + notice fragment | Queues a `local` approval item "archive"; approving it moves the worklog to `worklog/done/` and marks the ticket archived |
| POST | `/decisions/{key}/{id}/ask` | form `person` | `200` + notice fragment | Writes `worklog/questionnaires/<KEY>_<id>.md` and sets `waiting_on` on the decision |
| POST | `/queue/next` | none | `200` + notice fragment | Claims the next queued ticket (priority, then age), launches it like "continue", then removes it from the queue. Refuses above `maxWorkers` (10) running lanes |
| POST | `/decisions/{key}/{id}/answer` | form `answer` or `accept=1` | `200` + notice fragment | Decision `D..`: `state decision resolve`. Blocker `B<n>` (n = position in the full `blockers` list): `state blocker resolve --index n`, then the note is stored in the blocker as `resolution` and `resolved_at`. Both kinds add an entry to the worklog ACTION LOG. Enqueues the ticket |
| POST | `/approvals/approve` | form `ids` (repeated) | `200` + notice fragment | Runs only the selected pending items. Policy: an external item's command must start with `service` and contain `--apply`; anything else is marked failed and not run. A `local` item runs only the built-in archive |
| POST | `/approvals/reject` | form `ids` (repeated) | `200` + notice fragment | Marks the selected pending items rejected |
| GET | `/healthz` | none | JSON `{status, uptime_s, tickets, lanes, clients, last_jira_refresh}` | Used by `ai-worklog dashboard status` |
| GET | `/vendor/*`, `/app.css`, `/keys.js` | none | Static file | Served from the jar; nothing else is served |

Every request must carry `Host: 127.0.0.1:<port>` or `Host: localhost:<port>`; any other host gets `421` (protection against DNS rebinding). Every POST must also come from the loopback address and either send an `Origin` equal to the server's own origin, or (for non-browser callers) send no `Origin` and the header `X-Ai-Worklog: 1`. A foreign `Origin` gets `403`. htmx adds `X-Ai-Worklog: 1` to every request through `hx-headers` on `<body>`.

## SSE event names

| Event | Payload | When |
|---|---|---|
| `counts` | Header tags (open decisions, median age, approvals, lanes) | Any change; the tab title shows `(<open decisions>) Worklog` |
| `decisions` | The whole decision section | Any ticket or decision change |
| `approvals` | The whole inbox | Approval added or decided |
| `lanes` | The whole lane section | Any state, worklog or lock change |
| `tier1`, `tier2` | The list tables | Jira refresh (every 300 s) or a pick up |
| `hygiene` | The hygiene table | Any ticket change |
| `notice` | A notification box | Result of a background action (pick up, resume) |

A change replaces a whole section, not one row. The order is stable because the ranking has no random part. Section HTML is sent on one line, so it does not need multi-line SSE data.

## Logs and the worklog

| Where | What |
|---|---|
| `.ai-worklog/logs/dashboard-actions.jsonl` | One JSON line for every action: `at`, `action`, `ticket`, `id`, `ok`, `message`. Failures are included. Actions: answer, ask, pickup, pickup-result, continue, start-next, worktrees, archive-request, approve, approve-external, approve-local, reject, approval-request, worklog-write |
| Section "Recent actions" on the page | The last 15 entries of that log from this session |
| `.ai-worklog/logs/dashboard.log` | Process output of `dashboard start --daemon` (start line and Java errors) |
| `.ai-worklog/logs/dashboard.launchd.log` | Same, when `launchd` starts the dashboard |
| `.ai-worklog/logs/<KEY>-claude.log`, `<KEY>-cursor.log` | Output of the background launchers |
| The ticket worklog, section `ACTION LOG` | One line per successful action: `YYYY-MM-DD HH:MM - Dashboard: <what happened>` (the section is created at the end of the worklog if it is missing). Answered decisions and blockers, questionnaires, pick up, resume, worktrees, archive and approved external writes are recorded |

## Error format

Action results are returned as a notification fragment (`notification is-link is-light` for success, `is-danger is-light` for a problem) with HTTP `200`, so that htmx shows them. Protocol errors use HTTP status: `400` (bad input), `403` (origin or caller), `421` (host), `404` (unknown path). A held lock is a notification ("Ticket KEY is held by HOLDER (pid P, since T). Wait."), not an HTTP error.

## Summary (STE)

The dashboard listens only on the local address. Every answer has a strict security header. The page loads once, then gets small updates through one event stream. Buttons send short requests. The server rejects requests from other origins.

**Remaining 20% (not STE100):** header, path, status-code and event names; the words "endpoint", "stream", "fragment" and "origin"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
