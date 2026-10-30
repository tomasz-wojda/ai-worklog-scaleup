# Contract: Lock and Queue

## Lock (one per ticket)

- File: `.ai-worklog/locks/<KEY>.sqlite`, table `lease(holder TEXT, pid INTEGER, host TEXT, acquired_at TEXT, heartbeat_at TEXT)`.
- Acquire: open the file, `PRAGMA busy_timeout = 0`, `BEGIN EXCLUSIVE`. Success → write the lease row and keep the transaction open for the whole work on the ticket. `SQLITE_BUSY` → return "Ticket <KEY> is held by <holder> (pid <pid>, since <acquired_at>). Wait." without retry.
- Heartbeat: the holder updates `heartbeat_at` every 10 s inside the open transaction. The dashboard reads the mirror field `lock` in ticket state.
- Release: commit and close, or process exit (the OS releases the file lock). A crashed holder never blocks the next holder.
- Never delete a lock file while any process runs (rea `CONTRIBUTING.md` rule).
- Holders: `orchestrator` (worker started by the dashboard), `claude` (session hook), `cursor` (session hook or `cursor-agent` wrapper).

## Queue (shared)

- File: `.ai-worklog/queue.sqlite`, table `queue(ticket_key TEXT PRIMARY KEY, tier INTEGER, priority INTEGER, enqueued_at TEXT, claimed_by TEXT, claimed_at TEXT)`.
- Enqueue: on "Pick up" and on an answered decision that wakes a ticket.
- Claim: `BEGIN IMMEDIATE`; select the first row with `claimed_by IS NULL` ordered by `priority DESC, enqueued_at`; acquire the ticket lock; on success set `claimed_by`, `claimed_at`, commit; on lock failure skip to the next row.
- Unclaim: when the holder releases the lock, it clears `claimed_by`.
- Limit: at most `dashboard.max_workers` (default 10) orchestrator workers at a time; sessions from Claude or Cursor count toward the active lanes but not toward the worker limit.

## Shared journal

`journal.db` writes from `record-event` use a named lock `.ai-worklog/locks/_journal.sqlite` with `BEGIN EXCLUSIVE` and `busy_timeout` 2000 ms, then retry once. See `repos/ai-memory-ingester/docs/per-ticket-memory-split-specification.md`.

## Summary (STE)

Each ticket has one lock file. Only one process can hold it. The lock stays until the process stops or finishes. A second process gets a "wait" message at once. One queue gives tickets to workers and sessions. Journal writes use their own lock and one retry.

**Remaining 20% (not STE100):** file, table, column and pragma names; the words "lock", "lease", "heartbeat", "queue" and "orchestrator".

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
