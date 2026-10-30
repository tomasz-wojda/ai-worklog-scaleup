package ai.worklog.scaleup

import ai.worklog.scaleup.model.ApprovalStore
import groovy.test.GroovyTestCase

class ApprovalStoreTest extends GroovyTestCase {
    File dir

    void setUp() {
        dir = File.createTempDir('scaleup-approvals-', '')
    }

    void tearDown() {
        dir.deleteDir()
    }

    void testCreateListDecide() {
        ApprovalStore store = new ApprovalStore(dir)
        Map item = store.create('KD-1', 'jira', 'comment', 'Add comment', ['service', 'jira', 'comment', 'KD-1', 'x', '--apply'])
        assertTrue(item.id ==~ /[0-9]{8}T[0-9]{6}Z-[0-9a-f]{8}/)
        assertEquals(1, store.pending().size())
        Map done = store.decide(item.id, 'done', 'ok')
        assertEquals('done', done.status)
        assertTrue(store.pending().isEmpty())
        assertEquals('done', store.get(item.id).status)
    }

    void testUnknownSystemAndBadIdsAreRejected() {
        ApprovalStore store = new ApprovalStore(dir)
        shouldFail(IllegalArgumentException) { store.create('KD-1', 'shell', 'rm', 'x', []) }
        assertNull(store.get('../etc/passwd'))
        shouldFail(IllegalArgumentException) { store.decide('20260101T000000Z-deadbeef', 'done') }
    }
}
