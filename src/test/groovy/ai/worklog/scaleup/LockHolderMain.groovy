package ai.worklog.scaleup

import ai.worklog.scaleup.lock.TicketLock

class LockHolderMain {
    static void main(String[] args) {
        TicketLock lock = TicketLock.acquire(new File(args[0]), args[1], 'test-holder')
        println 'LOCKED'
        System.out.flush()
        Thread.sleep(600_000L)
        lock.close()
    }
}
