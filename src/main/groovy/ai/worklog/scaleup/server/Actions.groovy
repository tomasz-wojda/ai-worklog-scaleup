package ai.worklog.scaleup.server

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.events.EventHub
import ai.worklog.scaleup.jira.CliRunner
import ai.worklog.scaleup.jira.Intake
import ai.worklog.scaleup.launch.Launchers
import ai.worklog.scaleup.lock.LockBusyException
import ai.worklog.scaleup.lock.TicketLock
import ai.worklog.scaleup.model.DashboardState
import ai.worklog.scaleup.model.Json
import ai.worklog.scaleup.queue.TicketQueue
import ai.worklog.scaleup.views.Views
import groovy.json.JsonOutput
import java.time.Instant
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class Actions {
    static final java.util.regex.Pattern ID = ~/[A-Za-z0-9._-]{1,64}/

    final Config config
    final DashboardState state
    final EventHub hub
    final CliRunner cli
    final Intake intake
    final Launchers launchers
    final TicketQueue queue
    private final ExecutorService executor = Executors.newFixedThreadPool(4) { Runnable r ->
        Thread thread = new Thread(r, 'dashboard-action')
        thread.daemon = true
        thread
    }

    Actions(Config config, DashboardState state, EventHub hub, CliRunner cli, Intake intake,
            Launchers launchers, TicketQueue queue) {
        this.config = config
        this.state = state
        this.hub = hub
        this.cli = cli
        this.intake = intake
        this.launchers = launchers
        this.queue = queue
    }

    void broadcastAll() {
        Map snapshot = state.snapshot()
        hub.broadcast('counts', Views.counts(snapshot))
        hub.broadcast('decisions', Views.decisions(snapshot))
        hub.broadcast('approvals', Views.approvals(snapshot))
        hub.broadcast('lanes', Views.lanes(snapshot))
        hub.broadcast('tier1', Views.tier(snapshot.tier1 as Map, 'tier1'))
        hub.broadcast('tier2', Views.tier(snapshot.tier2 as Map, 'tier2'))
        hub.broadcast('hygiene', Views.hygiene(snapshot))
    }

    void ticketChanged(String key) {
        state.reload(key)
        broadcastAll()
    }

    String pickUp(String key) {
        if (!Intake.KEY.matcher(key).matches()) {
            return Views.notice(false, "Invalid ticket key: ${key}")
        }
        if (state.tickets.containsKey(key)) {
            return Views.notice(false, "${key} is already active")
        }
        Map hint = [tier1: state.lists.tier1, tier2: state.lists.tier2].values()
            .collectMany { (it.items ?: []) as List<Map> }.find { it.key == key } ?: [:]
        executor.submit {
            try {
                Map result = intake.pickUp(key, hint)
                state.reload(key)
                state.lists.tier1 = state.lists.tier1 + [items: (state.lists.tier1.items as List<Map>).findAll { it.key != key }]
                state.lists.tier2 = state.lists.tier2 + [items: (state.lists.tier2.items as List<Map>).findAll { it.key != key }]
                broadcastAll()
                hub.broadcast('notice', Views.notice(result.ok as boolean, "${key}: ${result.message}"))
            } catch (Exception error) {
                hub.broadcast('notice', Views.notice(false, "${key}: ${error.message}"))
            }
        }
        Views.notice(true, "Pick up started for ${key}")
    }

    String answer(String key, String id, String answer, boolean acceptProposed) {
        if (!ID.matcher(id).matches() || !state.tickets.containsKey(key)) {
            return Views.notice(false, 'Unknown ticket or decision')
        }
        Map ticket = state.tickets[key]
        Map result
        if (id.startsWith('B') && id.substring(1).isInteger()) {
            Map blocker = (ticket.blockers as List<Map>).find { it.id == id }
            if (!blocker) {
                return Views.notice(false, "Blocker ${id} is not open")
            }
            result = cli.run(['state', 'blocker', 'resolve', key, '--index', blocker.index.toString(), '--apply'], 60)
        } else {
            Map decision = (ticket.decisions as List<Map>).find { it.id == id }
            if (!decision) {
                return Views.notice(false, "Decision ${id} is not open")
            }
            String text = acceptProposed ? decision.proposed_answer : answer
            if (!text?.trim()) {
                return Views.notice(false, 'An answer is required')
            }
            result = cli.run(['state', 'decision', 'resolve', key, '--id', id, '--resolution', text.trim(), '--apply'], 60)
        }
        if ((result.rc as int) != 0) {
            return Views.notice(false, "Not saved: ${((result.out ?: result.err ?: '') as String).readLines().find { it.trim() } ?: 'command failed'}")
        }
        queue.enqueue(key)
        ticketChanged(key)
        Views.notice(true, "${key}: ${id} resolved")
    }

    String startNext() {
        int running = state.tickets.values().count { it.running }
        if (running >= config.maxWorkers) {
            return Views.notice(false, "Worker limit reached (${config.maxWorkers} running)")
        }
        Map claimed = queue.claim('orchestrator')
        if (claimed == null) {
            return Views.notice(false, 'The queue is empty or every queued ticket is held')
        }
        String key = claimed.ticket_key.toString()
        TicketLock lock = (TicketLock) claimed.lock
        Map ticket = state.tickets[key]
        if (ticket == null) {
            lock.close()
            queue.remove(key)
            return Views.notice(false, "${key} has no state file; removed from the queue")
        }
        Map result
        try {
            result = launchers.continueTicket(ticket, null)
        } catch (Exception error) {
            lock.close()
            queue.release(key)
            return Views.notice(false, "${key}: ${error.message}")
        }
        Process process = result.process as Process
        if (process != null) {
            process.onExit().thenRun {
                lock.close()
                queue.remove(key)
                ticketChanged(key)
            }
        } else {
            lock.close()
            result.ok ? queue.remove(key) : queue.release(key)
        }
        if (result.ok && result.session_id) {
            recordSession(ticket, result.tool.toString(), result.session_id.toString())
        }
        ticketChanged(key)
        Views.notice(result.ok as boolean, "${key}: ${result.message}")
    }

    String continueTicket(String key, String tool) {
        Map ticket = state.tickets[key]
        if (ticket == null) {
            return Views.notice(false, "Unknown ticket ${key}")
        }
        TicketLock lock
        try {
            lock = TicketLock.acquire(config.locksDir(), key, 'dashboard')
        } catch (LockBusyException busy) {
            return Views.notice(false, busy.message)
        }
        Map result
        try {
            result = launchers.continueTicket(ticket, tool)
        } catch (Exception error) {
            lock.close()
            return Views.notice(false, "${key}: ${error.message}")
        }
        Process process = result.process as Process
        if (process != null) {
            process.onExit().thenRun {
                lock.close()
                ticketChanged(key)
            }
        } else {
            lock.close()
        }
        if (result.ok && result.session_id) {
            recordSession(ticket, result.tool.toString(), result.session_id.toString())
        }
        ticketChanged(key)
        Views.notice(result.ok as boolean, "${key}: ${result.message}")
    }

    void recordSession(Map ticket, String tool, String sessionId) {
        List<Map> sessions = ((ticket.sessions ?: []) as List<Map>).collect { new LinkedHashMap(it) }
        Map existing = sessions.find { it.tool == tool && it.id == sessionId }
        String now = Instant.now().toString()
        if (existing) {
            existing.last_resume_at = now
        } else {
            sessions << [tool: tool, id: sessionId, worktree: '', started_at: now, last_resume_at: now]
        }
        cli.run(['state', 'set', ticket.key.toString(), '--path', 'sessions', '--value',
                 JsonOutput.toJson(sessions), '--apply'], 60)
    }

    String approve(List<String> ids) {
        if (!ids) {
            return Views.notice(false, 'Nothing selected')
        }
        int done = 0
        List<String> problems = []
        ids.each { String id ->
            Map item = state.approvals.get(id)
            if (item == null || item.status != 'pending') {
                problems << "${id}: not pending"
                return
            }
            List<String> command = (item.command ?: []) as List<String>
            if (!command || command[0] != 'service' || !command.contains('--apply')) {
                state.approvals.decide(id, 'failed', 'Rejected by policy: only "service ... --apply" commands can run')
                problems << "${id}: command not allowed"
                return
            }
            Map result = cli.run(command, 120)
            boolean ok = (result.rc as int) == 0
            state.approvals.decide(id, ok ? 'done' : 'failed', ((result.out ?: result.err ?: '') as String).take(500))
            ok ? done++ : problems << "${id}: failed"
        }
        broadcastAll()
        Views.notice(problems.isEmpty(), "Approved ${done} of ${ids.size()}" + (problems ? " (${problems.join('; ')})" : ''))
    }

    String reject(List<String> ids) {
        ids.each { state.approvals.get(it)?.status == 'pending' ? state.approvals.decide(it, 'rejected') : null }
        broadcastAll()
        Views.notice(true, "Rejected ${ids.size()}")
    }

    Map createApproval(Map body) {
        String key = (body.ticket_key ?: '').toString()
        if (!(key ==~ /[A-Za-z0-9][A-Za-z0-9._-]{0,127}/)) {
            throw new IllegalArgumentException('Invalid ticket_key')
        }
        List<String> command = ((body.command ?: []) as List).collect { it.toString() }
        Map item = state.approvals.create(key, (body.system ?: '').toString(), (body.operation ?: '').toString(),
            redact((body.preview ?: command.join(' ')).toString()), command.collect { redact(it) })
        broadcastAll()
        item
    }

    static String redact(String text) {
        text.replaceAll(/(?i)Bearer\s+\S+/, 'Bearer ***')
            .replaceAll(/(?i)((?:token|password|passwd|secret|authorization|api[_-]?key)\s*[=:]\s*)\S+/, '$1***')
    }

    void shutdown() {
        executor.shutdownNow()
    }
}
