package ai.worklog.scaleup.model

import ai.worklog.scaleup.Config

class HygieneScanner {
    static final long STALE_DAYS = 14

    final Config config
    final TicketReader reader

    HygieneScanner(Config config, TicketReader reader) {
        this.config = config
        this.reader = reader
    }

    List<Map> scan(Map<String, Map> tickets) {
        List<Map> findings = []
        long now = System.currentTimeMillis()
        tickets.each { String key, Map ticket ->
            if (ticket.state_error) {
                findings << [ticket: key, kind: 'invalid', message: ticket.state_error]
                return
            }
            if (ticket.lifecycle == 'done' && !reader.findArchived(key)) {
                findings << [ticket: key, kind: 'done_not_archived',
                             message: 'Ticket is done but its worklog is not archived']
            }
            if (ticket.lifecycle in ['active', 'waiting_decision', 'queued'] &&
                ticket.state_mtime && now - (ticket.state_mtime as long) > STALE_DAYS * 86400_000L) {
                findings << [ticket: key, kind: 'stale',
                             message: "No update for more than ${STALE_DAYS} days"]
            }
        }
        findings.sort { "${it.kind}/${it.ticket}" }
    }
}
