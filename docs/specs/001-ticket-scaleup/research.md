# Research: Ticket Scale-up

The full decision record is in [`docs/research/decision-log.md`](../../research/decision-log.md). The measured facts are in [`docs/research/2026-10-30-scaleup-research.md`](../../research/2026-10-30-scaleup-research.md). This file lists the Phase 0 decisions in the spec-kit format. No NEEDS CLARIFICATION item remains.

| Topic | Decision | Rationale | Alternatives considered |
|---|---|---|---|
| Server | Groovy with Javalin, in the `ai-worklog` JVM | Method calls to operators and state; no 0.31 s process start per read; SSE built in | JDK `HttpServer`, Jetty, Netty, Node.js |
| UI | Bulma, htmx 2 with SSE extension, Bootstrap Icons, `MarkupTemplateEngine` | No JavaScript framework, no build step, calm look | Bootstrap, Tabler, AdminLTE 4, Pico, Tailwind |
| Local only | Vendored assets with SHA-256, CSP `self`, bind `127.0.0.1` | The browser enforces "no external request" | CDN, WebJars |
| Change detection | `POST /events` from writers plus 250 ms mtime poll of state files | JDK on macOS uses `PollingWatchService` with a delay of seconds | `WatchService`, JNA native events |
| Lock | SQLite `BEGIN EXCLUSIVE` per ticket file, held by the worker process | OS releases the lock on process exit (rea `run-exclusive-command.mjs`) | PID files, lock directories |
| Queue | SQLite table in `.ai-worklog/queue.sqlite` | Atomic claim; same library as the lock | JSON file, in-memory only |
| Background resume | `claude --bg --resume <id>`; `cursor-agent -p --resume <id>` from the versioned install path | Claude supports it; Cursor IDE IDs do not work (T003, D-38): new session instead | Clipboard prompt |
| Jira lists | New read-only operator calls: Agile `board`, `backlog`, `quickfilter` | Fixed JQL cannot read a backlog | Hand-written JQL per board |
| Progress | Phase weights plus checkbox ratio, cap below 100 on unknowns | Owner-approved | Phase only, checkboxes only |
| State version | `schema_version` (v1 = current; v2 adds scale-up fields with migration) | `additionalProperties: false` blocks new fields | Second state file |
| Summaries | Agent writes, local checker measures STE % and lists the remaining 20% | Measured, not hoped | Prompt rules only |

## Summary (STE)

All Phase 0 questions have a decision. The server, UI, lock, queue, resume, Jira lists, progress, state version and summary checks each have one chosen method and a reason.

**Remaining 20% (not STE100):** product, command and path names; the words "queue", "lock", "poll", "vendored" and "backlog"; the table.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
