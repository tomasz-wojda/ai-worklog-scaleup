# Future Ideas

Ideas that are not in the plan yet. Each idea needs its own PLAN and the owner's approval before any code.

## FI-001: Worker limit slider

**Status:** idea, raised by the owner on 2026-10-31. Not planned. Not built.

### Why

- The dashboard runs at most `maxWorkers` tickets at the same time. The value is 10 and it is fixed in `Config.groovy`.
- **Start next from queue** refuses to start another ticket at the limit. The message is "Worker limit reached".
- The owner runs 10 tickets now and wants to change the limit without a code change.

### Idea

- A slider with a number next to it, from 1 to 30. It shows "running 10 / limit 10".
- The place is the top bar or above **Active lanes**.
- The value is saved in `.ai-worklog/dashboard-settings.json`. A restart keeps it. The default stays 10.
- `Actions.startNext` reads the saved value. A lower limit never stops a running ticket. It only blocks new starts.
- Each change is one line in `.ai-worklog/logs/dashboard-actions.jsonl`. It is not written to a ticket worklog, because it belongs to no ticket.
- The POST uses the same checks as the other actions: loopback Host and Origin, and the `X-Ai-Worklog` header.

### Tests to write

- The value is saved and loaded again.
- The limit is enforced with the new value.
- Values below 1 and above 30 are rejected.
- The page contains the control.

### Risks and open points

- A higher limit helps only if the computer and the Claude and Cursor usage can take it. No real `claude --bg` or `cursor-agent` run has been tested yet.
- The owner has not said whether the slider should also cover the number of lanes on the page or a "start N more" button. Only the worker limit is described here.
- Related: [overlap warning](../../research/decision-log.md) (D-35). More parallel tickets give more repository overlap.

## Summary (STE)

The dashboard stops at 10 running tickets because the limit is fixed in the code. This idea adds a slider that sets the limit and saves it. Nothing is planned or built yet.

**Remaining 20% (not STE100):** file, command and header names; the words "worker", "loopback" and "POST"; some sentences over 20 words.

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
