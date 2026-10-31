# Decision Log

All decisions are dated 2026-10-30 and made by the project owner in the INNOVATE and PLAN sessions. Status: **Decided** (owner chose) or **Lead** (proposed, carried into the plan without objection).

| ID | Decision | Options considered | Reason | Status |
|---|---|---|---|---|
| D-01 | Dashboard server: Groovy with Javalin, in the same JVM as `ai-worklog.jar` | JDK `HttpServer`, Javalin, Jetty, Netty, Node.js | In-process calls to operators and state; no 0.31 s CLI start per read; built-in SSE, static files, virtual threads | Decided |
| D-02 | UI framework: Bulma | Bootstrap 5.3, Tabler, AdminLTE 4, Pico CSS, Tailwind/daisyUI | CSS only, so htmx is the only JavaScript; calm look for 24/7 use; palette maps to `--bulma-*` variables; small | Decided |
| D-03 | Icons: Bootstrap Icons, vendored | Tabler Icons, Bootstrap Icons | Owner choice; wide set; local SVG sprite or webfont | Decided |
| D-04 | Interactivity: htmx 2 with the SSE extension | Client framework, plain JS | Server sends HTML fragments; no build step | Decided |
| D-05 | 100% local: vendored assets with SHA-256, CSP `self`, bind `127.0.0.1`, build check for remote URLs, system fonts | CDN, WebJars | No runtime or build-time download of UI assets; browser blocks external requests | Decided |
| D-06 | Look: light default (grey page `#eef1f4`, white cards, near-black text `#1f2328`, light-blue accent `#1f6feb`/`#e7f1fb`), optional dark | Dark default | Owner choice; low glare for 24/7 reading | Decided |
| D-07 | Live updates: writers send `POST /events`; server checks state-file mtimes every 250 ms | JDK `WatchService`, JNA native events | macOS JDK uses `PollingWatchService` with a delay of seconds | Lead |
| D-08 | Ticket lists: tier 1 = assigned to me; tier 2 = backlog of boards 336 and 480 (quick filter 3021) | Assigned only | Owner choice; new work is visible without a search | Decided |
| D-09 | Parallel work: one shared queue for orchestrator, Claude and Cursor sessions; one lock per ticket released on process exit | Sessions only; orchestrator only | Owner choice (both plus Cursor); lock prevents two holders | Decided |
| D-10 | Continue from dashboard (Cursor part superseded by D-38): background resume of the existing session (`claude --bg --resume <id>`, `cursor-agent -p --resume <id>`) | Copy prompt to clipboard; new session | Owner choice | Decided |
| D-11 | Intake without Write Gate: read-only external calls, then local worklog and state creation | Gate per step | Owner choice; removes human wait from intake | Decided |
| D-12 | Progress %: phase weights intake 10, research 25, innovate 10, plan 15, execute 25, verify 10, closeout 5; current phase filled by checkbox ratio; unknown or skipped checks cap below 100 | Phase only; checkboxes only | Owner approved | Decided |
| D-13 | Ticket state gets `schema_version` (current format = 1; absent means 1) | Second state file | Schema has `additionalProperties: false`; tools must know the format | Decided |
| D-14 | Memory split by ticket; `journal.db` stays the single record with a lock; proposal in `repos/ai-memory-ingester/docs/` | Keep global files with lock only | Shared files lose data with parallel writers; 22 KB global resume loses ticket context | Decided |
| D-15 | Usage: `ai-worklog dashboard start|status|stop|open`; `launchd` for 24/7 | Separate launcher only | Owner choice; one long-running JVM | Decided |
| D-16 | Code location: server, UI and queue in `ai-worklog-scaleup`; framework gets a thin `dashboard` command and `config set-scaleup-root` | All in framework | Framework stays owner of operators and state rules | Lead |
| D-17 | Governance: per-ticket mode through a scaleup addendum referenced by ai-vault | Rewrite `.rules` | Smaller change to daily rules; separate plan | Lead |
| D-18 | spec-kit with a custom `docs-root` preset; all project text under `docs/` | Default `specs/` and `.specify/memory/` | Owner choice | Decided |
| D-19 | Skill resources: copies of all mapped skills in `docs/resources/skills/` with manifest and SHA-256 check; loading skills is out of scope | Symlinks, submodules | Fixed, reviewable, traceable | Decided |
| D-20 | Licences: keep each MIT `LICENSE` with the copies; report any edit of an MIT file and add a notice | — | MIT requires the notice in copies | Decided |
| D-21 | `.rules` backup: skipped; ai-vault already versions it | Copy into resources | Owner choice | Decided |
| D-22 | Summaries: about 80% STE100 with a "Remaining 20%" line, always | — | Owner standard | Decided |
| D-23 | Low-fatigue UI rules: stable sort, no row jumps, 1 s soft highlight, no sounds or pop-ups, decision count in tab title, keyboard shortcuts `j k Enter c a d /` | — | 24/7 use | Decided |
| D-24 | Javalin 6.7.0 (not 7.x); JSON built with Groovy `JsonOutput`, no Jackson | Javalin 7.2.4, JDK `HttpServer` | Smoke test on JDK 27 passes (HTTP and SSE); 6.x API is the known one. SSE needs the `Accept: text/event-stream` header, which browsers send | Decided |
| D-25 | HTML is built by plain Groovy string views with escaping, not `MarkupTemplateEngine` | `MarkupTemplateEngine`, jte | No new dependency, fastest to test, one place for escaping (`Views.esc`) | Decided |
| D-26 | The dashboard reads state files directly and writes only through the framework CLI (`state ... --apply`, `service ...`) | Use `ai-worklog.jar` as a library | The framework stays the only owner of state rules and operators; no class path coupling | Decided |
| D-27 | The dashboard finds the scaleup build next to the framework (`repos/ai-worklog-scaleup`, or `AI_WORKLOG_SCALEUP_ROOT`); `config set-scaleup-root` dropped | New global config key | Less code and no change to the strict global config schema | Decided |
| D-28 | Tier 2 reads board work data (`/rest/greenhopper/1.0/xboard/work/allData.json`) with `--columns` | Agile `/backlog`, JQL search | Boards 336 and 480 are kanban; `/backlog` answers 400 and the Agile API has no quick filter JQL on this Jira. Boards: 336 "DevOps kanban" column "Do zrobienia"; 480 "Tech Titans - DevOps kanban" columns "Otwarty" and "Do Podjecia" with quick filter 3021 | Decided |
| D-29 | Ticket lock lease details are mirrored in `<KEY>.lease.json` | Read the lease row from SQLite | A process that holds `BEGIN EXCLUSIVE` blocks every reader, so the row cannot be read | Decided |
| D-30 | Section-level SSE swaps (`decisions`, `lanes`, ...) instead of one event per row | Per-row events and a `decisions-order` event | Simpler and still under 1 s; the ranking has no random part, so the order is stable | Decided |
| D-31 | Security checks: Host header must be `127.0.0.1:<port>` or `localhost:<port>` (421 otherwise); POST needs a same-origin `Origin` or the `X-Ai-Worklog` header from loopback; approvals run only `service ... --apply` commands | CSP only | Protects against DNS rebinding and cross-site POST from the browser | Decided |
| D-32 | `ai-worklog dashboard` exists only in the Groovy runtime; the frozen Python tree is not changed | Add to Python | Matches the rule that `service` operators are Groovy only | Decided |
| D-33 | Archive goes through the inbox as a `local` approval item; "ask" writes a questionnaire file; worktrees are created on demand by a button; `bin/ste-check` prints STE JSON for `state set` | Automatic actions; storing STE data on every change | Every local change that touches git or worklog files stays behind an explicit click, and the dashboard never rewrites state files on its own | Decided |
| D-34 | Every dashboard action is logged to `.ai-worklog/logs/dashboard-actions.jsonl`, shown in "Recent actions", and written to the worklog ACTION LOG; a blocker note is stored in the blocker (`resolution`, `resolved_at`); the blocker index is the position in the full list | Log nothing; keep notes only in the notice | The first real use showed that a resolved blocker left no trace and its note was lost; the old index counted only active blockers and could close the wrong one | Decided |
| D-35 | Worktrees stay an optional button, not a requirement of Continue; a lane card warns when another active lane lists the same repository (owner prefix ignored); the Worktrees button accepts `owner/repo` names | Make worktrees the default for every ticket | The owner commits by hand from `repos/<name>`, most tickets do not edit code, and only a few repositories overlap; a warning covers the same risk at lower cost | Decided |
| D-36 | The session lock for manual Claude and Cursor sessions is a command, `bin/ticket-lock acquire\|release\|status`, not a hook; a detached process holds the lock | Claude and Cursor session hooks (T034 as planned) | Organization policy blocks Claude hooks and `.rules` forbids them for capture; one command works the same in both IDEs and the operating system frees the lock if the holder stops | Decided |
| D-37 | The memory lock waits 10 seconds (not 2) and the sweep builds files before it takes the lock; `AI_MEMORY_LOCK=0` and `AI_MEMORY_RESUME_MODE=global` are the rollback switches | Wait 2 seconds as the proposal said | `record-event` starts a JVM, so a short wait could fail a turn while a sweep writes; a failed lock records nothing (exit 75) | Decided |
| D-38 | A Cursor Continue starts a new headless session with the ticket resume as its prompt and never uses `--resume` with a chat ID | Resume the recorded IDE chat (the owner's first wish) | T003: the resumed chat has no earlier context and its transcript file is overwritten | Decided |

## Summary (STE)

This log lists 38 decisions about the server, the UI, parallel work, state, memory, documents and licences. The owner made most of them. Four are leads that the plan uses until the owner changes them. D-24 to D-38 record choices from the build.

**Remaining 20% (not STE100):** product, command, colour and file names; the words "orchestrator", "backlog", "vendored", "preset" and "governance"; the table.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
