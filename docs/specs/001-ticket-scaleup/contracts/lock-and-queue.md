# Contract: Lock and Queue

## Lock (one per ticket)

- File: `.ai-worklog/locks/<KEY>.sqlite`. The holder opens it with `transaction_mode=EXCLUSIVE`, `busy_timeout=0`, auto-commit off, and runs one statement; this takes the exclusive file lock and keeps it until `close()`.
- A second process cannot even read the database while the lock is held. The lease details therefore live in a mirror file `.ai-worklog/locks/<KEY>.lease.json` with `{holder, pid, host, acquired_at, heartbeat_at}`.
- Acquire: success returns a `TicketLock` and writes the lease file. `SQLITE_BUSY` (or "locked") throws `LockBusyException` with the text "Ticket <KEY> is held by <holder> (pid <pid>, since <acquired_at>). Wait." (read from the lease file); there is no retry. A key that is not `[A-Za-z0-9][A-Za-z0-9._-]{0,127}` is rejected.
- Heartbeat: the holder rewrites `heartbeat_at` in the lease file every 10 s from a daemon thread.
- Release: `close()` stops the heartbeat, deletes the lease file, rolls back and closes. A crashed or killed holder releases the file lock automatically (tested with a child JVM that is killed), and the lease file that it leaves behind is overwritten by the next holder.
- The dashboard shows a lane as running when the lease file exists.
- Never delete a lock file while any process runs.
- Holders in this build: `dashboard` (for "continue"), `orchestrator` (for "start next"), and any process that calls `TicketLock.acquire`. Manual Claude and Cursor sessions take the lock with `bin/ticket-lock` (task T034, decision D-36); hooks are not used.
- Limit of the background resume: `claude --bg` returns at once, so the dashboard releases the lock when the launcher returns (the lock covers the launch, not the whole session). For `cursor-agent -p` the lock stays until that process exits.

## Queue (shared)

- File: `.ai-worklog/queue.sqlite`, table `queue(ticket_key TEXT PRIMARY KEY, tier INTEGER, priority INTEGER, enqueued_at TEXT, claimed_by TEXT, claimed_at TEXT)`.
- Enqueue: after "Pick up" (tier 1 for assigned tickets, tier 2 for backlog tickets; priority from the Jira priority weight) and after an answered decision. `INSERT OR IGNORE`, so a ticket is queued once.
- Claim: select unclaimed rows ordered by `priority DESC, enqueued_at`; for each row try the ticket lock; the first success marks `claimed_by` and returns the open lock; a busy ticket is skipped. The lock is the real guard, so two claimers can never both win a ticket.
- After a successful launch the dashboard removes the row; after a failed launch it clears `claimed_by` again.
- Limit: "start next" refuses when `maxWorkers` (default 10) lanes are already running. There is no automatic loop; the engineer presses "Start next from queue", or presses Continue on a lane.

## Shared journal

Built in `repos/ai-memory-ingester` and `repos/ai-vault` (task T018). The lock file is `.ai-worklog/locks/_journal.sqlite`. `record_turn.py` holds it while it runs `record-event` and appends `prompt.log`; the sweep holds it only while it writes `RESUME.md` and the ticket resumes. The wait is 10 seconds; a busy lock ends `record_turn.py` with exit code 75 and nothing is recorded. `AI_MEMORY_LOCK=0` turns the lock off.

## Session lock command (T034)

- `bin/ticket-lock acquire <KEY> --holder <name> [--watch-pid <pid>] [--ttl-seconds <n>]` starts a detached holder process (`LockMain hold`). It exits 0 when the ticket is locked and 3 when it is held, with the text of the lease.
- The holder releases the lock when `release` stops it, when the watched process is gone, or after the TTL (default 12 hours). The operating system frees the lock if the holder is killed.
- `bin/ticket-lock release <KEY>` stops the holder, but only when the lease process is a `LockMain` process. A lock that the dashboard holds is refused with exit code 4. A stale lease (dead process) is removed.
- `bin/ticket-lock status <KEY>` prints the lease and exits 0 when it is held; `status --all` lists every lease.

## Summary (STE)

Each ticket has one lock file. Only one process can hold it. The lock stays until the process stops or finishes. A second process gets a "wait" message at once. One queue gives tickets to workers and sessions. The journal lock is only proposed.

**Remaining 20% (not STE100):** file, table, column and pragma names; the words "lock", "lease", "heartbeat", "queue" and "orchestrator".

---

Created using Anthropic Claude. Internal only until a person has reviewed and verified it.
