package ai.worklog.scaleup

import ai.worklog.scaleup.model.HygieneScanner
import ai.worklog.scaleup.model.Json
import ai.worklog.scaleup.model.TicketReader
import groovy.test.GroovyTestCase

class TicketReaderTest extends GroovyTestCase {
    File workspace
    Config config
    TicketReader reader

    void setUp() {
        workspace = Fixtures.workspace()
        config = Fixtures.config(workspace)
        reader = new TicketReader(config)
    }

    void tearDown() {
        Fixtures.deleteTree(workspace)
    }

    void testReadsDecisionsBlockersProgressAndLifecycle() {
        Fixtures.writeState(workspace, 'KD-1', [
            governance_mode: 'plan', phase: 'plan', lifecycle: 'active',
            decisions: [Fixtures.decision('D1'), Fixtures.decision('D2', [status: 'resolved'])],
            blockers: [[description: 'Waiting for PR', status: 'active', owner: 'Dev', since: '2026-10-01T10:00:00Z'],
                       [description: 'Old', status: 'resolved']]
        ])
        Fixtures.writeWorklog(workspace, 'KD-1', '[x] one\n[ ] two\n[~] three\n[ ] four', 'PLAN')
        Map ticket = reader.read('KD-1')
        assertEquals('waiting_decision', ticket.lifecycle)
        assertEquals('plan', ticket.phase)
        assertEquals(['D1'], ticket.decisions*.id)
        assertEquals(['B0'], ticket.blockers*.id)
        assertEquals(0, ticket.blockers[0].index)
        assertEquals(45 + (int) Math.floor(15 * (1.5d / 4d)), ticket.progress.percent)
        assertEquals('PLAN', ticket.status_line)
        assertEquals('2026-10-30_KD-1.log', ticket.worklog)
    }

    void testVersionOneStateWithoutNewFieldsIsDerived() {
        File file = Fixtures.writeState(workspace, 'KD-2', [governance_mode: 'execute'])
        Map raw = (Map) Json.read(file)
        ['schema_version', 'lifecycle', 'phase', 'jira', 'progress', 'sessions', 'summary_ste'].each { raw.remove(it) }
        raw.implementation = [state: 'complete']
        raw.verification = [state: 'partial', checks: []]
        Json.write(file, raw)
        Map ticket = reader.read('KD-2')
        assertNull(ticket.state_error)
        assertEquals('verify', ticket.phase)
        assertEquals('active', ticket.lifecycle)
        assertTrue(ticket.progress.percent < 100)
    }

    void testStatusLineMakesTicketDoneOrParked() {
        Fixtures.writeState(workspace, 'KD-3', [lifecycle: 'queued'])
        Fixtures.writeWorklog(workspace, 'KD-3', '[x] a', 'DONE - deployed')
        assertEquals('done', reader.read('KD-3').lifecycle)
        Fixtures.writeState(workspace, 'KD-4', [lifecycle: 'queued'])
        Fixtures.writeWorklog(workspace, 'KD-4', '[ ] a', 'ZAWIESZONE')
        assertEquals('parked', reader.read('KD-4').lifecycle)
    }

    void testUnsupportedVersionIsReportedAndNotChanged() {
        File file = Fixtures.writeState(workspace, 'KD-5', [schema_version: 99])
        String before = file.text
        Map ticket = reader.read('KD-5')
        assertEquals('Unsupported ticket state schema_version 99', ticket.state_error)
        assertEquals(before, file.text)
    }

    void testUnknownCheckCapsProgress() {
        Fixtures.writeState(workspace, 'KD-6', [
            phase: 'closeout', verification: [state: 'partial', checks: [[name: 'smoke', passed: null]]]
        ])
        Fixtures.writeWorklog(workspace, 'KD-6', '[x] a\n[x] b', 'CLOSEOUT')
        Map ticket = reader.read('KD-6')
        assertEquals(99, ticket.progress.percent)
        assertTrue(ticket.progress.capped_reason.contains('verification partial'))
    }

    void testKeysAreListedSortedAndOnlyValidNames() {
        Fixtures.writeState(workspace, 'KD-9')
        Fixtures.writeState(workspace, 'KD-10')
        new File(workspace, '.ai-worklog/state/bad name.json').text = '{}'
        assertEquals(['KD-10', 'KD-9'], reader.keys())
    }

    void testArchivedAndHygiene() {
        Fixtures.writeState(workspace, 'KD-7', [lifecycle: 'queued'])
        Fixtures.writeWorklog(workspace, 'KD-7', '[x] a', 'DONE')
        Fixtures.writeState(workspace, 'KD-8', [schema_version: 7])
        Map tickets = ['KD-7': reader.read('KD-7'), 'KD-8': reader.read('KD-8')]
        List<Map> findings = new HygieneScanner(config, reader).scan(tickets)
        assertEquals(['done_not_archived', 'invalid'], findings*.kind.sort())
        new File(workspace, 'worklog/done').mkdirs()
        new File(workspace, 'worklog/KD-7-removed').text = ''
        File moved = new File(workspace, 'worklog/done/2026-10-30_KD-7.log')
        new File(workspace, 'worklog/2026-10-30_KD-7.log').renameTo(moved)
        assertTrue(new HygieneScanner(config, reader).scan(['KD-7': reader.read('KD-7')]).isEmpty())
    }

    void testStaleActiveTicketIsFlagged() {
        File file = Fixtures.writeState(workspace, 'KD-11')
        file.setLastModified(System.currentTimeMillis() - 20L * 86400_000L)
        List<Map> findings = new HygieneScanner(config, reader).scan(['KD-11': reader.read('KD-11')])
        assertEquals(['stale'], findings*.kind)
    }
}
