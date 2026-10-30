package ai.worklog.scaleup

import ai.worklog.scaleup.model.ActionLog
import ai.worklog.scaleup.model.WorklogEntries
import groovy.test.GroovyTestCase
import java.time.LocalDateTime

class WorklogEntriesTest extends GroovyTestCase {
    File dir
    private static final LocalDateTime AT = LocalDateTime.of(2026, 10, 30, 22, 31)

    void setUp() {
        dir = File.createTempDir('scaleup-worklog-', '')
    }

    void tearDown() {
        dir.deleteDir()
    }

    private static String rule() { '=' * 80 }

    void testEntryIsInsertedAtTheEndOfTheActionLogSection() {
        File file = new File(dir, 'w.log')
        file.text = "${rule()}\n  FINDINGS\n${rule()}\nfinding\n\n${rule()}\n  ACTION LOG\n${rule()}\n2026-10-30 10:00 - first\n\n\n${rule()}\n  STATUS\n${rule()}\n  CURRENT: PLAN\n"
        WorklogEntries.append(file, 'blocker B0 resolved on KD-1: PR merged. Note: check the merged scripts on Monday', AT)
        List<String> lines = file.readLines()
        int log = lines.indexOf('2026-10-30 10:00 - first')
        assertEquals('2026-10-30 22:31 - Dashboard: blocker B0 resolved on KD-1: PR merged. Note: check the merged scripts on Monday', lines[log + 1])
        assertEquals('', lines[log + 2])
        assertTrue(lines.indexOf('  STATUS') > log + 1)
        assertEquals('  CURRENT: PLAN', lines.last())
        assertEquals(1, lines.count { it.contains('FINDINGS') })
    }

    void testMissingSectionIsCreatedAtTheEndAndMultilineTextIsCollapsed() {
        File file = new File(dir, 'w.log')
        file.text = "${rule()}\n  FINDINGS\n${rule()}\nfinding\n"
        WorklogEntries.append(file, "line one\n   line two", AT)
        List<String> lines = file.readLines()
        assertEquals('  ACTION LOG', lines[lines.size() - 3])
        assertEquals('2026-10-30 22:31 - Dashboard: line one line two', lines.last())
        WorklogEntries.append(file, 'second', AT)
        assertEquals('2026-10-30 22:31 - Dashboard: second', file.readLines().last())
        assertEquals(1, file.readLines().count { it == '  ACTION LOG' })
    }

    void testNoTemporaryFilesAreLeftBehind() {
        File file = new File(dir, 'w.log')
        file.text = 'x\n'
        WorklogEntries.append(file, 'a', AT)
        assertEquals(['w.log'], dir.list().toList())
    }

    void testActionLogKeepsTheLatestEntriesAndWritesJsonLines() {
        File logFile = new File(dir, 'logs/actions.jsonl')
        ActionLog log = new ActionLog(logFile)
        60.times { log.record('answer', 'KD-1', "D${it}", it % 2 == 0, "message ${it}") }
        assertEquals(15, log.latest().size())
        assertEquals('D59', log.latest()[0].id)
        assertEquals(50, log.latest(100).size())
        List<String> lines = logFile.readLines()
        assertEquals(60, lines.size())
        Map first = (Map) new groovy.json.JsonSlurper().parseText(lines[0])
        assertEquals('answer', first.action)
        assertEquals('KD-1', first.ticket)
        assertTrue(first.ok)
    }
}
