# Skill Map

Copies of all mapped skills from 7 repositories, taken on 2026-10-30. The exact source commit, licence and SHA-256 of every file are in [`manifest.json`](manifest.json). Verify the copies with `python3 tools/check_skill_resources.py --check`.

- 73 skills plus 3 spec-kit command folders = 76 resource folders, 440 files.
- **Linked** = installed in the workspace today (`.claude/skills`, `.agents/skills`, `.cursor/skills`). These copies are not loaded by any agent.
- **Relevance** to parallel ticket work: H = high, M = medium, L = low.
- Licence: MIT for all third-party repositories (the `LICENSE` file is next to each copy); ai-vault has no `LICENSE` (owner's internal repository).
- Excluded: `archify/archify/examples/` (12.6 MB rendered demos).
- `source_dirty` in the manifest: `ai-vault/skills/devops-daily-protocol` and `ai-vault/skills/jira-worklog-processor` had uncommitted changes at copy time; the copies hold the working-tree content.

## archify (MIT, © 2026 tt-a1i (Archify); `archify/LICENSE` also names Cocoon AI 2025)

| Skill | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| archify | `archify/archify/` | No | Validated architecture, sequence, data-flow, ERD and state diagrams as HTML/SVG | M |
| archify-review | `archify/.agents/skills/archify-review/` | No | Value and cost review of Archify issues and PRs | L |
| archify-tuning | `archify/.agents/skills/archify-tuning/` | No | Tune Archify layout and output quality | L |
| simplify-codebase | `archify/.agents/skills/simplify-codebase/` | No | Evidence-backed removal of dead code | L |
| test-value | `archify/.agents/skills/test-value/` | No | Audit slow, flaky or redundant tests | L |

## rea (MIT, © 2026 morluto)

| Skill | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| reverse-engineer-anything | `rea/.agents/skills/reverse-engineer-anything/` | No | Reverse engineering with REA; staged investigation loop | L (method: H) |
| rea-ci-tests-audit | `rea/.agents/skills/rea-ci-tests-audit/` | No | CI and test audit for false passes | L (method: M) |
| rea-analysis-optimization | `rea/.agents/skills/rea-analysis-optimization/` | No | Find and remove unnecessary analysis work | L |
| rea-changelog-update | `rea/.agents/skills/rea-changelog-update/` | No | Release notes from pinned history | L |
| rea-tool-design | `rea/.agents/skills/rea-tool-design/` | No | Design CLI/MCP tool contracts | L |

## matt-pocock-skills (MIT, © 2026 Matt Pocock)

| Skill | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| triage | `skills/engineering/triage/` | No | Issue state machine and agent-ready briefs | H |
| to-tickets | `skills/engineering/to-tickets/` | No | Split a plan into tickets with blocking edges | H |
| wayfinder | `skills/engineering/wayfinder/` | No | Multi-session work as a map of decision tickets | H |
| research | `skills/engineering/research/` | No | Primary-source research into a Markdown file | H |
| code-review | `skills/engineering/code-review/` | No | Review a diff against standards and its spec | H |
| to-spec | `skills/engineering/to-spec/` | No | Conversation to spec | M |
| implement | `skills/engineering/implement/` | No | Implement from a spec or tickets | M |
| diagnosing-bugs | `skills/engineering/diagnosing-bugs/` | No | Diagnosis loop for hard bugs | M |
| wizard | `skills/engineering/wizard/` | No | Bash wizard for human-only steps | M |
| setup-matt-pocock-skills | `skills/engineering/setup-matt-pocock-skills/` | No | Repository setup for the engineering skills | M |
| ask-matt | `skills/engineering/ask-matt/` | No | Pick the right skill | L |
| grill-with-docs | `skills/engineering/grill-with-docs/` | No | Interview a plan; write ADRs and glossary | M |
| improve-codebase-architecture | `skills/engineering/improve-codebase-architecture/` | No | Architecture improvement report | M |
| domain-modeling | `skills/engineering/domain-modeling/` | No | CONTEXT.md and ADRs | M |
| codebase-design | `skills/engineering/codebase-design/` | No | Deep-module design vocabulary | L |
| tdd | `skills/engineering/tdd/` | No | Red-green-refactor | L |
| prototype | `skills/engineering/prototype/` | No | Throwaway prototype for a design question | L |
| resolving-merge-conflicts | `skills/engineering/resolving-merge-conflicts/` | No | Resolve merge or rebase conflicts | M |
| claude-handoff | `skills/in-progress/claude-handoff/` | No | Hand a conversation to a background agent | H |
| implement-spec | `skills/in-progress/implement-spec/` | No | Implement a spec | L |
| loop-me | `skills/in-progress/loop-me/` | No | Interview to design workflows | L |
| pr | `skills/in-progress/pr/` | No | Write a PR body | M |
| retro | `skills/in-progress/retro/` | No | Session retrospective | L |
| setup-ts-deep-modules | `skills/in-progress/setup-ts-deep-modules/` | No | dependency-cruiser setup | L |
| writing-beats | `skills/in-progress/writing-beats/` | No | Writing: beats | L |
| writing-fragments | `skills/in-progress/writing-fragments/` | No | Writing: fragments | L |
| writing-shape | `skills/in-progress/writing-shape/` | No | Writing: shape an article | L |
| git-guardrails-claude-code | `skills/misc/git-guardrails-claude-code/` | No | Hooks that block destructive git commands | M |
| migrate-to-shoehorn | `skills/misc/migrate-to-shoehorn/` | No | TypeScript test migration | L |
| scaffold-exercises | `skills/misc/scaffold-exercises/` | No | Course exercise scaffolds | L |
| setup-pre-commit | `skills/misc/setup-pre-commit/` | No | Husky and lint-staged setup | L |
| grill-me | `skills/productivity/grill-me/` | No | Interview to sharpen a plan | L |
| grilling | `skills/productivity/grilling/` | No | Stress-test a plan | L |
| handoff | `skills/productivity/handoff/` | No | Compact a conversation into a handoff document | H |
| teach | `skills/productivity/teach/` | No | Teach a concept | L |
| to-questionnaire | `skills/productivity/to-questionnaire/` | No | Turn an open decision into a questionnaire | M (decision path: H) |
| wait-what | `skills/productivity/wait-what/` | No | Re-pitch an unclear message | L |
| writing-for-agents | `skills/productivity/writing-for-agents/` | No | Write skills and agent instructions | M |

## security-audit-skill (MIT, © 2025–2026 Cloudflare, Inc.)

| Skill | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| security-audit | `skills/security-audit/` | No | Security reviews, vulnerability research, audits | H |

## spec-kit (MIT, © GitHub, Inc.)

| Resource | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| code-review (skill) | `.github/skills/code-review/` | No | Review Spec Kit diffs | L |
| add-community-extension (skill) | `.github/skills/add-community-extension/` | No | Add catalog extensions | L |
| core commands (10) | `templates/commands/` | Installed in this repo as `.claude/skills/speckit-*` | constitution, specify, clarify, plan, tasks, analyze, checklist, implement, converge, taskstoissues | H |
| assess commands (5) | `extensions/assess/commands/` | No | Intake, define, research, shape, decide | H |
| bug commands (3) | `extensions/bug/commands/` | No | Assess, fix, test a bug | M |

## superpowers (MIT, © 2025 Jesse Vincent)

| Skill | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| dispatching-parallel-agents | `skills/dispatching-parallel-agents/` | No | Fan out independent tasks to parallel agents | H |
| using-git-worktrees | `skills/using-git-worktrees/` | No | Isolated worktree per feature | H |
| subagent-driven-development | `skills/subagent-driven-development/` | No | Plan tasks through subagents with reviews | H |
| writing-plans | `skills/writing-plans/` | No | Spec to step plan | H |
| executing-plans | `skills/executing-plans/` | No | Execute a plan in a separate session | H |
| requesting-code-review | `skills/requesting-code-review/` | No | Dispatch a reviewer before merge | H |
| verification-before-completion | `skills/verification-before-completion/` | No | Evidence before "done" | H |
| receiving-code-review | `skills/receiving-code-review/` | No | Handle review feedback | M |
| finishing-a-development-branch | `skills/finishing-a-development-branch/` | No | Merge, PR or clean up a branch | M |
| systematic-debugging | `skills/systematic-debugging/` | No | Root-cause-first debugging | M |
| brainstorming | `skills/brainstorming/` | No | Explore intent before building | M |
| test-driven-development | `skills/test-driven-development/` | No | TDD discipline | L |
| using-superpowers | `skills/using-superpowers/` | No | Meta-skill with session-start hook | L (conflicts with developer-protocol) |
| writing-skills | `skills/writing-skills/` | No | Author and test skills | M |

## ai-vault (no LICENSE, owner's internal repository)

| Skill | Path | Linked | Purpose | Rel. |
|---|---|---|---|---|
| devops-daily-protocol | `skills/devops-daily-protocol/` | Yes | Jira intake, worklogs, New Relic, Tempo | H |
| jira-worklog-processor | `skills/jira-worklog-processor/` | Yes | Research-first worklog per ticket; PR review against the plan | H |
| worklog-chat-memory | `skills/worklog-chat-memory/` | Yes | SQLite journal and memory | H |
| pr-review-comments | `skills/pr-review-comments/` | Yes | Evidence-backed PR comments and gated review | H |
| developer-protocol | `skills/developer-protocol/` | Yes | RESEARCH / INNOVATE / PLAN / EXECUTE | M |
| system-diagram-architect | `skills/system-diagram-architect/` | **No** | Mermaid diagrams or Miro boards | H |
| jenkins-pipeline-architect | `skills/jenkins-pipeline-architect/` | Yes | Jenkinsfile and Groovy CI/CD | M |
| creating-presentation-decks | `skills/creating-presentation-decks/` | Yes | Slide decks and PDFs | L |

## Top 15 for parallel ticket work

1. devops-daily-protocol (ai-vault)
2. jira-worklog-processor (ai-vault)
3. worklog-chat-memory (ai-vault)
4. dispatching-parallel-agents (superpowers)
5. using-git-worktrees (superpowers)
6. subagent-driven-development (superpowers)
7. pr-review-comments (ai-vault)
8. security-audit (security-audit-skill)
9. system-diagram-architect (ai-vault)
10. writing-plans and executing-plans (superpowers)
11. verification-before-completion (superpowers)
12. triage (matt-pocock-skills)
13. to-tickets and wayfinder (matt-pocock-skills)
14. handoff and claude-handoff (matt-pocock-skills)
15. requesting-code-review (superpowers) or code-review (matt-pocock-skills); spec-kit assess commands for intake

## Name collisions

- `code-review` exists in matt-pocock-skills, in spec-kit and as a built-in Claude Code command. Link only one, under a different name.
- `using-superpowers` installs a session-start hook that conflicts with `developer-protocol`. Do not link it.

## Summary (STE)

This folder holds copies of 73 skills and 3 spec-kit command folders. The manifest records the source, the licence and a checksum for each file. Most third-party skills are not linked today. The high-value skills for parallel work are listed above. Do not link `using-superpowers`, and link only one `code-review`.

**Remaining 20% (not STE100):** skill, repository and path names; the words "manifest", "checksum", "worktree", "subagent", "hook" and "triage"; the tables.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
