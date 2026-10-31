package ai.worklog.scaleup.model

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.jira.TicketLists
import ai.worklog.scaleup.lock.TicketLock
import java.util.concurrent.ConcurrentHashMap

class DashboardState {
    final Config config
    final TicketReader reader
    final ApprovalStore approvals
    final TicketLists lists
    final HygieneScanner hygiene
    final ConcurrentHashMap<String, Map> tickets = new ConcurrentHashMap<>()
    final long startedAt = System.currentTimeMillis()
    ActionLog actionLog
    final DecisionMetrics metrics

    DashboardState(Config config, ApprovalStore approvals, TicketLists lists) {
        this.config = config
        this.reader = new TicketReader(config)
        this.approvals = approvals
        this.lists = lists
        this.hygiene = new HygieneScanner(config, reader)
        this.metrics = new DecisionMetrics(new File(config.metricsDir(), 'decision-age.jsonl'))
    }

    void reloadAll() {
        Set<String> keys = reader.keys() as Set
        tickets.keySet().findAll { !(it in keys) }.each { tickets.remove(it) }
        keys.each { reload(it) }
    }

    Map reload(String key) {
        File file = new File(config.stateDir(), "${key}.json")
        if (!file.exists()) {
            tickets.remove(key)
            return null
        }
        Map ticket = reader.read(key)
        Map lease = TicketLock.readLease(config.locksDir(), key)
        ticket.lock = lease ?: ticket.lock
        ticket.running = !lease.isEmpty()
        tickets[key] = ticket
        ticket
    }

    Set<String> knownKeys() {
        tickets.keySet() as Set
    }

    Map snapshot() {
        List<Map> all = tickets.values().toList()
        List<Map> decisionItems = all.findAll { it.lifecycle in ['active', 'waiting_decision', 'queued'] }
            .collectMany { Map t -> (t.decisions as List<Map>) + (t.blockers as List<Map>) }
        List<Map> ranked = DecisionRanking.rank(decisionItems)
        List<Map> lanes = SharedRepos.annotate(all.findAll { it.lifecycle in ['queued', 'active', 'waiting_decision'] }
            .sort { it.key })
        List<Map> pending = approvals.pending()
        long medianAge = DecisionRanking.medianAgeSeconds(ranked)
        metrics.record([decisions: ranked.size(), lanes: lanes.size(), running: lanes.count { it.running }], medianAge)
        [
            decisions: ranked,
            median_age: medianAge,
            lanes: lanes,
            approvals: pending,
            tier1: lists.tier1,
            tier2: lists.tier2,
            hygiene: hygiene.scan(tickets),
            activity: actionLog ? actionLog.latest() : [],
            counts: [
                decisions: ranked.size(),
                approvals: pending.size(),
                lanes: lanes.size(),
                running: lanes.count { it.running },
                tickets: all.size()
            ]
        ]
    }
}
