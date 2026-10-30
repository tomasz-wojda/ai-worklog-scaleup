package ai.worklog.scaleup

import ai.worklog.scaleup.lock.LockBusyException
import ai.worklog.scaleup.lock.TicketLock
import ai.worklog.scaleup.queue.TicketQueue
import groovy.test.GroovyTestCase
import java.util.concurrent.TimeUnit

class LockAndQueueTest extends GroovyTestCase {
    File dir

    void setUp() {
        dir = File.createTempDir('scaleup-locks-', '')
    }

    void tearDown() {
        dir.deleteDir()
    }

    void testSecondHolderGetsWaitMessageAndReleaseFreesTheLock() {
        TicketLock first = TicketLock.acquire(dir, 'KD-1', 'claude')
        String message = shouldFail(LockBusyException) {
            TicketLock.acquire(dir, 'KD-1', 'cursor')
        }
        assertTrue(message, message.startsWith('Ticket KD-1 is held by claude (pid '))
        assertTrue(message.endsWith('Wait.'))
        assertEquals('claude', TicketLock.readLease(dir, 'KD-1').holder)
        first.close()
        assertTrue(TicketLock.readLease(dir, 'KD-1').isEmpty())
        TicketLock.acquire(dir, 'KD-1', 'cursor').close()
    }

    void testDifferentTicketsDoNotBlockEachOther() {
        TicketLock a = TicketLock.acquire(dir, 'KD-1', 'claude')
        TicketLock b = TicketLock.acquire(dir, 'KD-2', 'claude')
        a.close()
        b.close()
    }

    void testInvalidKeyIsRejected() {
        shouldFail(IllegalArgumentException) { TicketLock.acquire(dir, '../x', 'claude') }
    }

    void testKilledHolderProcessReleasesTheLock() {
        String javaBin = new File(System.getProperty('java.home'), 'bin/java').path
        Process child = new ProcessBuilder(javaBin, '--enable-native-access=ALL-UNNAMED', '-cp',
            System.getProperty('java.class.path'), 'ai.worklog.scaleup.LockHolderMain', dir.path, 'KD-9')
            .redirectErrorStream(true).start()
        try {
            String line = child.inputStream.newReader().readLine()
            assertEquals('LOCKED', line)
            String message = shouldFail(LockBusyException) { TicketLock.acquire(dir, 'KD-9', 'other') }
            assertTrue(message, message.contains('test-holder'))
            child.destroyForcibly()
            assertTrue(child.waitFor(10, TimeUnit.SECONDS))
            TicketLock.acquire(dir, 'KD-9', 'other').close()
        } finally {
            child.destroyForcibly()
        }
    }

    void testQueueClaimsHighestPriorityFirstAndSkipsLockedTickets() {
        TicketQueue queue = new TicketQueue(new File(dir, 'queue.sqlite'), dir)
        queue.enqueue('KD-1', 1, 2)
        queue.enqueue('KD-2', 1, 5)
        queue.enqueue('KD-3', 2, 4)
        queue.enqueue('KD-2', 1, 1)
        assertEquals(3, queue.list().size())
        TicketLock blocker = TicketLock.acquire(dir, 'KD-2', 'someone')
        Map claim = queue.claim('worker-1')
        assertEquals('KD-3', claim.ticket_key)
        assertEquals('worker-1', queue.list().find { it.ticket_key == 'KD-3' }.claimed_by)
        blocker.close()
        Map second = queue.claim('worker-2')
        assertEquals('KD-2', second.ticket_key)
        ((TicketLock) claim.lock).close()
        ((TicketLock) second.lock).close()
        queue.release('KD-3')
        assertNull(queue.list().find { it.ticket_key == 'KD-3' }.claimed_by)
        queue.remove('KD-3')
        assertEquals(2, queue.list().size())
    }

    void testNothingToClaimReturnsNull() {
        TicketQueue queue = new TicketQueue(new File(dir, 'queue.sqlite'), dir)
        assertNull(queue.claim('worker'))
    }
}
