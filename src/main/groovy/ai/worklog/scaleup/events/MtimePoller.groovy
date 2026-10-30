package ai.worklog.scaleup.events

import ai.worklog.scaleup.Config

class MtimePoller {
    static final long INTERVAL_MILLIS = 250L

    final Config config
    final Closure onTicketChanged
    final Closure onApprovalsChanged
    private Map<String, Long> known = [:]
    private volatile boolean running
    private Thread thread

    MtimePoller(Config config, Closure onTicketChanged, Closure onApprovalsChanged) {
        this.config = config
        this.onTicketChanged = onTicketChanged
        this.onApprovalsChanged = onApprovalsChanged
    }

    Map<String, Long> scan() {
        Map<String, Long> current = [:]
        File state = config.stateDir()
        state.listFiles()?.each { File f ->
            if (f.isFile() && f.name.endsWith('.json')) {
                current["state/${f.name.substring(0, f.name.length() - 5)}".toString()] = f.lastModified()
            }
        }
        config.worklogDir().listFiles()?.each { File f ->
            if (f.isFile() && f.name.endsWith('.log')) {
                def matcher = (f.name =~ /^\d{4}-\d{2}-\d{2}_([A-Za-z0-9][A-Za-z0-9.-]*?)(?:_[^.]*)?\.log$/)
                if (matcher.matches()) {
                    current["worklog/${f.name}".toString()] = f.lastModified()
                }
            }
        }
        config.approvalsDir().listFiles()?.each { File f ->
            if (f.isFile() && f.name.endsWith('.json')) {
                current["approvals/${f.name}".toString()] = f.lastModified()
            }
        }
        config.locksDir().listFiles()?.each { File f ->
            if (f.name.endsWith('.lease.json')) {
                current["lock/${f.name.substring(0, f.name.length() - 11)}".toString()] = f.lastModified()
            }
        }
        current
    }

    Set<String> changedKeys(Map<String, Long> previous, Map<String, Long> current) {
        Set<String> changed = [] as Set
        (previous.keySet() + current.keySet()).each { String name ->
            if (previous[name] != current[name]) {
                changed << name
            }
        }
        changed
    }

    void poll() {
        Map<String, Long> current = scan()
        Set<String> changed = changedKeys(known, current)
        known = current
        if (!changed) {
            return
        }
        Set<String> tickets = [] as Set
        boolean approvals = false
        changed.each { String name ->
            if (name.startsWith('state/') || name.startsWith('lock/')) {
                tickets << name.substring(name.indexOf('/') + 1)
            } else if (name.startsWith('worklog/')) {
                def matcher = (name.substring(8) =~ /^\d{4}-\d{2}-\d{2}_(.+?)(?:_[^_.]+)?\.log$/)
                if (matcher.matches()) {
                    tickets << matcher.group(1)
                }
            } else if (name.startsWith('approvals/')) {
                approvals = true
            }
        }
        if (tickets) {
            onTicketChanged.call(tickets)
        }
        if (approvals) {
            onApprovalsChanged.call()
        }
    }

    void start() {
        known = scan()
        running = true
        thread = Thread.startDaemon('mtime-poller') {
            while (running) {
                try {
                    poll()
                    Thread.sleep(INTERVAL_MILLIS)
                } catch (InterruptedException ignored) {
                    return
                } catch (Exception ignored) {
                    Thread.sleep(INTERVAL_MILLIS)
                }
            }
        }
    }

    void stop() {
        running = false
        thread?.interrupt()
    }
}
