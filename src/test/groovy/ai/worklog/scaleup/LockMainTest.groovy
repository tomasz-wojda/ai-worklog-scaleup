package ai.worklog.scaleup

import ai.worklog.scaleup.lock.LockMain
import ai.worklog.scaleup.lock.TicketLock
import groovy.json.JsonSlurper
import groovy.test.GroovyTestCase

class LockMainTest extends GroovyTestCase {
    File workspace
    File locksDir

    void setUp() {
        workspace = File.createTempDir('scaleup-ticket-lock-', '')
        locksDir = new File(workspace, '.ai-worklog/locks')
    }

    void tearDown() {
        ProcessHandle.allProcesses().filter { it.info().commandLine().orElse('').contains(workspace.path) }.forEach { it.destroyForcibly() }
        Thread.sleep(200)
        workspace.deleteDir()
    }

    private Map run(String... args) {
        ByteArrayOutputStream out = new ByteArrayOutputStream()
        ByteArrayOutputStream err = new ByteArrayOutputStream()
        int code = LockMain.run((args as List<String>) + ['--workspace', workspace.path], new PrintStream(out, true), new PrintStream(err, true))
        [code: code, out: out.toString('UTF-8').trim(), err: err.toString('UTF-8').trim()]
    }

    private boolean waitFor(long millis, Closure<Boolean> condition) {
        long deadline = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < deadline) {
            if (condition.call()) {
                return true
            }
            Thread.sleep(50)
        }
        condition.call()
    }

    void testAcquireHoldsTheLockUntilRelease() {
        Map first = run('acquire', 'KD-1', '--holder', 'claude-chat')
        assertEquals(first.toString(), 0, first.code)
        assertTrue(first.out, first.out.startsWith('Ticket KD-1 locked by claude-chat (pid '))
        assertEquals('claude-chat', TicketLock.readLease(locksDir, 'KD-1').holder)

        Map second = run('acquire', 'KD-1', '--holder', 'cursor-chat')
        assertEquals(3, second.code)
        assertTrue(second.err, second.err.startsWith('Ticket KD-1 is held by claude-chat (pid '))

        Map status = run('status', 'KD-1')
        assertEquals(0, status.code)
        Map parsed = new JsonSlurper().parseText(status.out) as Map
        assertTrue(parsed.held)
        assertFalse(parsed.stale)

        Map released = run('release', 'KD-1')
        assertEquals(released.toString(), 0, released.code)
        assertEquals('Ticket KD-1 released.', released.out)
        assertTrue(TicketLock.readLease(locksDir, 'KD-1').isEmpty())
        assertEquals(1, run('status', 'KD-1').code)

        Map again = run('acquire', 'KD-1', '--holder', 'cursor-chat')
        assertEquals(again.toString(), 0, again.code)
        assertEquals(0, run('release', 'KD-1').code)
    }

    void testLockEndsWhenTheWatchedProcessStops() {
        Process session = new ProcessBuilder('sleep', '60').start()
        try {
            Map result = run('acquire', 'KD-2', '--holder', 'session', '--watch-pid', session.pid().toString())
            assertEquals(result.toString(), 0, result.code)
            assertFalse(TicketLock.readLease(locksDir, 'KD-2').isEmpty())
            session.destroyForcibly()
            session.waitFor()
            assertTrue('lease should disappear', waitFor(8000) { TicketLock.readLease(locksDir, 'KD-2').isEmpty() })
        } finally {
            session.destroyForcibly()
        }
    }

    void testLockEndsAfterTheTtl() {
        assertEquals(0, run('acquire', 'KD-3', '--holder', 'session', '--ttl-seconds', '2').code)
        assertTrue('lease should disappear', waitFor(10000) { TicketLock.readLease(locksDir, 'KD-3').isEmpty() })
    }

    void testReleaseRefusesALockThatTicketLockDoesNotHold() {
        TicketLock dashboard = TicketLock.acquire(locksDir, 'KD-4', 'dashboard')
        try {
            Map result = run('release', 'KD-4')
            assertEquals(result.toString(), 4, result.code)
            assertTrue(result.err, result.err.contains('not by ticket-lock'))
            assertFalse(TicketLock.readLease(locksDir, 'KD-4').isEmpty())
        } finally {
            dashboard.close()
        }
    }

    void testReleaseRemovesAStaleLeaseAndAcceptsAFreeTicket() {
        locksDir.mkdirs()
        new File(locksDir, 'KD-5.lease.json').text = '{"holder":"gone","pid":999999,"acquired_at":"2026-10-30T10:00:00Z"}'
        Map stale = run('release', 'KD-5')
        assertEquals(0, stale.code)
        assertTrue(stale.out, stale.out.contains('removed a stale lease'))
        assertFalse(new File(locksDir, 'KD-5.lease.json').exists())
        assertEquals('Ticket KD-6 is not locked.', run('release', 'KD-6').out)
    }

    void testStatusAllListsEveryLease() {
        assertEquals(0, run('acquire', 'KD-7', '--holder', 'claude-chat').code)
        try {
            List rows = new JsonSlurper().parseText(run('status', '--all').out) as List
            assertEquals(['KD-7'], rows*.ticket)
            assertTrue(rows[0].held)
        } finally {
            run('release', 'KD-7')
        }
    }

    void testUsageErrorsReturnTwo() {
        assertEquals(2, LockMain.run([], new PrintStream(new ByteArrayOutputStream()), new PrintStream(new ByteArrayOutputStream())))
        assertEquals(2, run('acquire').code)
        assertEquals(2, run('acquire', '../x').code)
        assertEquals(2, run('acquire', 'KD-1', '--watch-pid', 'abc').code)
        assertEquals(2, run('release', 'KD-1', 'extra').code)
        assertEquals(2, run('status').code)
    }
}
