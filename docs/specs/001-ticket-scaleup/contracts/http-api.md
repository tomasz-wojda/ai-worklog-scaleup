# Contract: Dashboard HTTP API

Base URL: `http://127.0.0.1:<port>` (default port 8765; set in workspace config `dashboard.port`). The server binds to `127.0.0.1` only.

## Response headers (every response)

| Header | Value |
|---|---|
| `Content-Security-Policy` | `default-src 'self'; connect-src 'self'; img-src 'self' data:; style-src 'self'; script-src 'self'; font-src 'self'; frame-ancestors 'none'` |
| `X-Content-Type-Options` | `nosniff` |
| `Referrer-Policy` | `no-referrer` |
| `Cache-Control` | `no-store` for HTML and fragments; `max-age=31536000, immutable` for `/vendor/*` |

## Endpoints

| Method | Path | Request | Response | Notes |
|---|---|---|---|---|
| GET | `/` | — | Full HTML page | Sections in order: decisions, approvals, lanes, tier1, tier2, hygiene |
| GET | `/events` | — | `text/event-stream` | One stream per tab; heartbeat comment every 15 s |
| POST | `/events` | JSON `{ticket_key, kind}` | `204` | Sent by CLI writes and agent hooks; only from `127.0.0.1`; triggers a reload of that ticket |
| POST | `/tickets/{key}/pickup` | — | `202` + lane fragment | Runs ungated intake (read-only external, local worklog and state) |
| POST | `/tickets/{key}/continue` | form `tool=claude|cursor` (optional; default = last session tool) | `202` + lane fragment | Background resume of the recorded session |
| POST | `/decisions/{key}/{id}/answer` | form `answer` (text) or `accept=1` (proposed answer) | `200` + decision fragment | Writes `decisions[]` in state; wakes the worker |
| POST | `/decisions/{key}/{id}/ask` | form `person` | `200` + fragment | Creates a questionnaire file under the ticket's worklog folder; sets `waiting_on` |
| POST | `/approvals/approve` | form `ids` (repeated) | `200` + inbox fragment | Runs only the selected pending writes |
| POST | `/approvals/{id}/reject` | — | `200` + inbox fragment | |
| GET | `/healthz` | — | JSON `{status, uptime_s, tickets, lanes, last_jira_refresh}` | Used by `ai-worklog dashboard status` |
| GET | `/vendor/*` | — | Static file | Vendored assets only |

All POST endpoints require the header `HX-Request: true` or `X-Ai-Worklog: 1`, and reject any `Origin` other than the server's own.

## SSE event names

| Event | Payload | When |
|---|---|---|
| `counts` | header fragment (open decisions, pending approvals, active lanes) | Any change; also sets the tab title `(<n>) Worklog` |
| `decision-<KEY>-<id>` | decision card | Decision added, answered or aged |
| `decisions-order` | ordered list of decision IDs | At most once per minute or on refresh (stable order rule) |
| `approval-<id>` | inbox row | Approval added or decided |
| `lane-<KEY>` | lane row | Any state change of the ticket |
| `tier1` | tier 1 list | Jira refresh |
| `tier2` | tier 2 list | Jira refresh |
| `hygiene` | hygiene list | State scan |

## Error format

Fragment with class `notification is-danger` and a text in STE; HTTP status `400` (bad input), `409` (lock held: "Ticket <KEY> is held by <holder>. Wait."), `423` (pending approval required), `500` (system error; details in the server log without credentials).

## Summary (STE)

The dashboard listens only on the local address. Every answer has a strict security header. The page loads once, then gets small updates through one event stream. Buttons send short requests. The server rejects requests from other origins.

**Remaining 20% (not STE100):** header, path, status-code and event names; the words "endpoint", "stream", "fragment" and "origin"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
