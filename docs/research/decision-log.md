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
| D-10 | Continue from dashboard: background resume of the existing session (`claude --bg --resume <id>`, `cursor-agent -p --resume <id>`) | Copy prompt to clipboard; new session | Owner choice | Decided |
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

## Summary (STE)

This log lists 23 decisions about the server, the UI, parallel work, state, memory, documents and licences. The owner made most of them. Four are leads that the plan uses until the owner changes them.

**Remaining 20% (not STE100):** product, command, colour and file names; the words "orchestrator", "backlog", "vendored", "preset" and "governance"; the table.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
