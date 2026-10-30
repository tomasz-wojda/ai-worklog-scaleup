# Standard: STE100 Summaries

Version 1.0.0, 2026-10-30.

## Purpose

This standard applies to every summary in this project: ticket status, next step, research results, plans, specifications and dashboard text. Each summary uses about 80% ASD-STE100 Simplified Technical English. Each summary also states what the other 20% contains.

## Rules (the 80%)

| # | Rule | Limit |
|---|---|---|
| R1 | Procedural sentence (an instruction) | 20 words or fewer |
| R2 | Descriptive sentence | 25 words or fewer |
| R3 | Voice | Active voice in procedures; active voice where possible in descriptions |
| R4 | Tense | Simple present, simple past or simple future only |
| R5 | Verbs | Simple approved verbs: do, make, use, start, stop, show, find, get, give, keep, put, read, write, set, move, open, close, add, remove, check, send, change, tell |
| R6 | One topic | One instruction or one fact per sentence |
| R7 | -ing forms | Not as verbs or nouns, only inside technical names |
| R8 | Paragraph | 6 sentences or fewer, one topic |
| R9 | Steps | Numbered list, one action per step, the expected result after the action |
| R10 | Articles | Use "the", "a" and "an"; do not drop them for short text |
| R11 | Words | One meaning for each word in a document; no synonyms for the same thing |
| R12 | Warnings | The warning comes before the step it applies to |

## The remaining 20%

Text that does not follow the rules above is allowed if it is necessary. Typical categories:

- **Technical names:** product, library, command, flag, file, path, field, class, URL and colour names.
- **Unapproved words:** domain words that STE does not list, for example "orchestrator", "worktree", "backlog", "lease", "heartbeat", "dashboard".
- **Long sentences:** sentences over the limit, because a shorter sentence loses an exact meaning.
- **Tables and code:** table cells, inline code and code blocks.

## Required statement

Every summary ends with one line in this format:

`**Remaining 20% (not STE100):** <categories, with the unapproved words listed>.`

The line names the real categories in that summary. It does not use a fixed text.

## Checker (planned)

Spec `docs/specs/001-ticket-scaleup/` contains a task for a local checker. The checker measures:

| Metric | Method |
|---|---|
| Sentence length | Words per sentence; count over R1 and R2 limits |
| Passive voice | Pattern match of "be" forms followed by a past participle |
| -ing forms | Words that end in "-ing" outside code spans and names |
| Unapproved words | Words not in the local approved list and not in a technical-name list |
| STE percentage | Sentences with no rule violation ÷ all sentences, as a percentage |

The checker reports the STE percentage and the list for the remaining-20% line. The dashboard shows both values for each ticket summary.

## Summary (STE)

This standard sets the writing rules for all summaries in this project. Each summary uses short, active sentences with simple words. Each summary ends with a line that names the parts that do not follow the rules. A local checker will measure the STE percentage later.

**Remaining 20% (not STE100):** rule names and limits in tables; the words "checker", "pattern", "participle" and "dashboard"; the table cells.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
