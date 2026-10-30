package ai.worklog.scaleup

import ai.worklog.scaleup.events.MtimePoller
import groovy.test.GroovyTestCase

class MtimePollerTest extends GroovyTestCase {
    File workspace
    Config config

    void setUp() {
        workspace = Fixtures.workspace()
        config = Fixtures.config(workspace)
    }

    void tearDown() {
        Fixtures.deleteTree(workspace)
    }

    void testStateWorklogApprovalAndLeaseChangesAreMapped() {
        Set<String> tickets = [] as Set
        int approvals = 0
        MtimePoller poller = new MtimePoller(config, { Set<String> keys -> tickets.addAll(keys) }, { approvals++ })
        poller.known = poller.scan()
        File state = Fixtures.writeState(workspace, 'KD-1')
        Fixtures.writeWorklog(workspace, 'KD-2', '[ ] a')
        new File(config.approvalsDir(), 'x.json').with { parentFile.mkdirs(); text = '{}' }
        new File(config.locksDir(), 'KD-3.lease.json').with { parentFile.mkdirs(); text = '{}' }
        poller.poll()
        assertEquals(['KD-1', 'KD-2', 'KD-3'] as Set, tickets)
        assertEquals(1, approvals)
        tickets.clear()
        poller.poll()
        assertTrue(tickets.isEmpty())
        state.setLastModified(state.lastModified() + 5000)
        poller.poll()
        assertEquals(['KD-1'] as Set, tickets)
        state.delete()
        poller.poll()
        assertEquals(['KD-1'] as Set, tickets)
    }

    void testBackgroundThreadDetectsChangeWithinOneSecond() {
        long seen = 0
        long started
        MtimePoller poller = new MtimePoller(config, { Set<String> keys -> seen = System.nanoTime() }, { })
        poller.start()
        try {
            started = System.nanoTime()
            Fixtures.writeState(workspace, 'KD-1')
            long deadline = System.currentTimeMillis() + 3000
            while (seen == 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(20)
            }
            assertTrue('change not detected', seen != 0)
            assertTrue("detected after ${(seen - started) / 1_000_000} ms", (seen - started) < 1_000_000_000L)
        } finally {
            poller.stop()
        }
    }
}
