# Research: Scale-up of Ticket Work (2026-10-30)

Workspace: `/Users/twojda/workspace` (WS). Every fact has its source. Facts marked "unverified" need one more test.

## 1. Why work runs one ticket at a time

The current design states it: "Multiple agent instances write simultaneously | Not supported. One agent session per workspace at a time" (`WS/repos/ai-vault/skills/CROSS_SKILL_INTEGRATION.md` §5.4).

| # | Cause | Source |
|---|---|---|
| 1 | Mode (RESEARCH, INNOVATE, PLAN, EXECUTE) applies to the whole session; each change needs a typed `MODE: X` | `.rules` §3, R-01 |
| 2 | Write Gate: every write waits for "Proceed? (yes/no)"; one gate at a time; a mode change cancels it | R-05, R-06, R-07 |
| 3 | Shared files: `prompt.log` (7.4 MB), `PR.log`, `worklog-chat/RESUME.md` (22 KB budget), `journal.db` (one writer, global `sequence UNIQUE`, hash chain) | `WS/prompt.log`, `WS/worklog-chat/RESUME.md`, `repos/ai-memory-ingester/data/journal.db` |
| 4 | State writes: temp file plus atomic rename, but no lock | `groovy/.../core/JsonFiles.groovy`, `StateManager.groovy` |
| 5 | Flat scratch area: `WS/tmp/` has 292 entries; `tmp/journal-turns/` has 3,044 files | `WS/tmp/` |
| 6 | Very large worklogs edited by search/replace (KD-6945: 151 KB, about 1,500 lines of ACTION LOG) | `WS/worklog/2026-06-11_KD-6945.log` |
| 7 | `day start` and `day end` print text only: no Jira join, rank, progress or closed filter | `groovy/.../commands/DailyCommands.groovy` |
| 8 | `service` operators exist only in Groovy; each CLI call starts a JVM | `bin/ai-worklog-groovy` |

## 2. Existing state and index data

- Ticket state: `WS/.ai-worklog/state/<KEY>.json`, schema `repos/ai-worklog-framework/schemas/ticket-state.schema.json` (`additionalProperties: false`, no version field before this work).
- 16 state files and 29 active worklogs; about 13 worklogs have no state file.
- KD-7289 has an invalid enum value (`"passed"`).
- Done but not archived: KD-7242, KD-7289, KD-6999, KD-7136, KD-6863, DEVOPS-658.
- Progress signals today: `[ ]`, `[~]`, `[x]` marks in PROPOSED ACTIONS and gates G0–G4, plus the free-text `STATUS: CURRENT:` line.
- Per-ticket index: 50 capsules in `WS/worklog-chat/ticket-state/*.md` and `WS/worklog-chat/.index/worklog-state.json`.
- `worklog/tickets.log` is specified as the board snapshot but does not exist.

## 3. Measurements

| Item | Value | Source |
|---|---|---|
| `prompt.log` turns, 2026-09-11 to 2026-10-30 | 3,870 | `grep -c '^--- PROMPT LOG ENTRY' WS/prompt.log` |
| Turns that were only `MODE: X` | 269 (7%) | `grep -cE '^USER: MODE: '` |
| `ai-worklog help` with AOT cache | 0.31 s | `time bin/ai-worklog help` |
| Java | OpenJDK 27 (Homebrew) | `java -version` |
| Groovy | 6.0.0-beta-3 | `groovy --version` |
| Node.js / npm | 26.7.0 / 11.19.0 | `node -v`, `npm -v` |
| JDK file watch on macOS | `sun.nio.fs.PollingWatchService` (no native events) | probe class in session scratch |
| Python | 3.15.0rc1 | `python3 --version` |

## 4. Jira access

- Only `ai-worklog service jira summary` lists tickets, with fixed JQL `assignee = currentUser() ORDER BY status ASC, updated DESC` (`shared/jira-operator-rules.json`).
- No JQL parameter, no Agile (board, backlog, sprint) API, no change polling.
- Board columns in `WS/integrations/jira/jira-operator.json`: Do zrobienia, Zablokowane, W trakcie, Testy, Gotowe, Odrzucone, Inne. No backlog column and no board ID.
- Backlog boards given by the owner: rapidView 336 and rapidView 480 with quickFilter 3021. Verified on 2026-10-30 with `service jira board`: 336 = "DevOps kanban", 480 = "Tech Titans - DevOps kanban"; both are kanban boards and neither returns a project key. Agile `/backlog` answers HTTP 400 for them; the board work data call works (see `contracts/cli.md`).
- No Jira MCP is configured. ServiceNow SCTASK tickets have no `ai-worklog` operator.

## 5. Agent CLIs for background work

- `cursor-agent` 2026.05.01-eea359f: `-p/--print`, `--resume [chatId]`, `--output-format stream-json`, `--workspace`, `--trust`, `create-chat`, `ls`, `-w/--worktree`, `--worktree-base`.
- The launchers `~/.local/bin/cursor-agent` and `~/.local/bin/agent` fail: they are copies that look for `~/.local/bin/node`. The binary in `~/.local/share/cursor-agent/versions/2026.05.01-eea359f/` works.
- Cursor IDE transcripts: 133 in `~/.cursor/projects/Users-twojda-workspace/agent-transcripts/`. Resume of an IDE chat ID with `cursor-agent --resume` is unverified. **T003 result (2026-10-31, throw-away IDE chat `825d5ee1-…`, version 2026.05.01-eea359f):** `cursor-agent -p --resume <IDE chat id> --workspace <workspace> --trust "..."` runs and answers, but (1) the model does not see the earlier messages of the IDE chat: asked for the first message of the chat, it quoted the headless prompt; (2) the agent transcript file of the chat (`~/.cursor/projects/<project>/agent-transcripts/<id>/<id>.jsonl`) was rewritten from 10,217 bytes to 286 bytes, so the IDE history on disk was replaced. Decision D-38: never resume an IDE chat ID. `cursor-agent create-chat` gave no output within 300 s and was stopped, so resume of a chat that the command line created is untested.
- Claude Code 2.1.314: `--bg`, `--resume <session-id>` (background continue), `claude agents`, `attach`, `logs`, `stop`, `--fork-session`, `--worktree`, `--tmux`, `-n/--name`.

## 6. Methods taken from rea (`repos/rea`)

| # | Method | Source |
|---|---|---|
| 1 | Unknowns ledger with status `open/investigating/blocked/contradicted/resolved` and `expected_revision` concurrency | `src/domain/residualUnknown.ts` |
| 2 | Statuses that never count as pass (`unknown/unsupported/truncated/skipped`, `deferred`) | `src/domain/evidenceCompletionLedger.ts` |
| 3 | Multi-item status report as JSON plus Markdown table, reason codes, API budget | `scripts/ci/pr-ci-health.mjs` |
| 4 | `reason_code` plus `next_action` on each finding | `src/domain/reconstructionReadinessSchemas.ts` |
| 5 | Folder per item: spec, plan, tasks, verification | `docs/specs/*/` |
| 6 | Checklist-driven investigation loop with parallel workers and a finding ledger | `.agents/skills/reverse-engineer-anything/SKILL.md` |
| 7 | Named exclusive locks: SQLite `BEGIN EXCLUSIVE`, released when the process dies | `scripts/run-exclusive-command.mjs` |
| 8 | One worktree per task; notes outside the checkout | `.agents/skills/rea-ci-tests-audit/SKILL.md`, `CONTRIBUTING.md` |
| 9 | Each skill states its authorization limits, stop condition and sibling hand-off | `.agents/skills/*/SKILL.md` |
| 10 | Generated indexes with a `--check` freshness gate | `scripts/lib/generated-file.mjs` |

No repository contains ASD-STE100 tooling; rea has a plain-language guide only (`website/style-guide.md`).

## 7. Skills

73 `SKILL.md` files in 7 repositories; 7 are linked (all from ai-vault). Full table: `docs/resources/skills/SKILL-MAP.md`.

## 8. spec-kit

- Local clone `repos/spec-kit`, version 1.0.14.dev0 (CHANGELOG top: 1.0.13, 2026-09-29).
- `--ai` and `--no-git` are removed; use `--integration claude --script sh`. Commands install as `.claude/skills/speckit-*`.
- Constitution path is fixed at `.specify/memory/constitution.md`; this project maps it to `docs/constitution.md` with the `docs-root` preset (prepend strategy).
- `resolve-template.sh` needs PyYAML when presets compose; run it with the spec-kit venv on `PATH` (`~/.local/share/ai-worklog-scaleup/speckit-venv/bin`).

## 9. Privacy

Worklogs, state files and memory capsules contain names, emails and Slack quotes of WBD staff and vendors. A dashboard that combines them stays local; access by other people needs Privacy Legal approval.

## Summary (STE)

The current tools work on one ticket at a time. The session mode, the Write Gate and shared files cause this. State data and a per-ticket index exist, but there is no progress value and no ticket list with states. Jira gives only a fixed list of assigned tickets. Claude and Cursor can continue sessions in the background. Ten methods from rea fit this work. spec-kit works with a preset that moves all text to `docs/`.

**Remaining 20% (not STE100):** file, path, command, class and product names; the words "session", "worktree", "backlog", "transcript", "ledger" and "preset"; the tables; some sentences over 20 words.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
