package ai.worklog.scaleup.lock

class LockBusyException extends Exception {
    final String ticketKey
    final Map lease

    LockBusyException(String ticketKey, Map lease) {
        super(message(ticketKey, lease))
        this.ticketKey = ticketKey
        this.lease = lease
    }

    private static String message(String ticketKey, Map lease) {
        if (lease) {
            return "Ticket ${ticketKey} is held by ${lease.holder} (pid ${lease.pid}, since ${lease.acquired_at}). Wait."
        }
        "Ticket ${ticketKey} is held by another process. Wait."
    }
}
