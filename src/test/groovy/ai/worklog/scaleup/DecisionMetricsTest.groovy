package ai.worklog.scaleup

import ai.worklog.scaleup.model.DecisionMetrics
import ai.worklog.scaleup.model.DashboardState
import groovy.json.JsonSlurper
import groovy.test.GroovyTestCase

class DecisionMetricsTest extends GroovyTestCase {
    File dir

    void setUp() {
        dir = File.createTempDir('scaleup-metrics-', '')
    }

    void tearDown() {
        Fixtures.deleteTree(dir)
    }

    private List<Map> lines(File file) {
        file.exists() ? file.readLines().findAll { it }.collect { new JsonSlurper().parseText(it) as Map } : []
    }

    void testFirstRecordIsWrittenWithDateAndValues() {
        File file = new File(dir, 'metrics/decision-age.jsonl')
        DecisionMetrics metrics = new DecisionMetrics(file)
        assertTrue(metrics.record([decisions: 3, lanes: 10, running: 4], 7200L, 1_000_000L))
        Map entry = lines(file).first()
        assertEquals(7200, entry.median_age_seconds)
        assertEquals(3, entry.open_decisions)
        assertEquals(10, entry.lanes)
        assertEquals(4, entry.running)
        assertTrue(entry.date ==~ /\d{4}-\d{2}-\d{2}/)
    }

    void testUnchangedValuesAndShortIntervalsAreNotWritten() {
        File file = new File(dir, 'decision-age.jsonl')
        DecisionMetrics metrics = new DecisionMetrics(file)
        long start = 1_000_000L
        assertTrue(metrics.record([decisions: 3, lanes: 10, running: 4], 100L, start))
        assertFalse(metrics.record([decisions: 3, lanes: 10, running: 4], 100L, start + DecisionMetrics.MIN_INTERVAL_MILLIS + 1))
        assertFalse(metrics.record([decisions: 4, lanes: 10, running: 4], 200L, start + 1000L))
        assertTrue(metrics.record([decisions: 4, lanes: 10, running: 4], 200L, start + DecisionMetrics.MIN_INTERVAL_MILLIS + 1))
        assertEquals(2, lines(file).size())
    }

    void testSnapshotRecordsTheMedianAgeInTheWorkspace() {
        File workspace = Fixtures.workspace()
        try {
            Fixtures.writeState(workspace, 'KD-1', [decisions: [[id: 'D1', description: 'Pick', status: 'open']]])
            Config config = Fixtures.config(workspace)
            DashboardState state = new DashboardState(config, new ai.worklog.scaleup.model.ApprovalStore(config.approvalsDir()), new ai.worklog.scaleup.jira.TicketLists(config, null))
            state.reloadAll()
            state.snapshot()
            List<Map> recorded = lines(new File(config.metricsDir(), 'decision-age.jsonl'))
            assertEquals(1, recorded.size())
            assertEquals(1, recorded.first().open_decisions)
        } finally {
            Fixtures.deleteTree(workspace)
        }
    }
}
