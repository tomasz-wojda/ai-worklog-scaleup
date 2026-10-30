package ai.worklog.scaleup

import ai.worklog.scaleup.progress.ProgressCalculator
import ai.worklog.scaleup.progress.WorklogSections
import groovy.test.GroovyTestCase

class ProgressCalculatorTest extends GroovyTestCase {
    void testPlanWithHalfTheItemsGivesFiftyTwoPercent() {
        Map result = ProgressCalculator.calculate('plan', 0.5d)
        assertEquals(52, result.percent)
        assertEquals(45d, result.phase_base, 0d)
        assertNull(result.capped_reason)
    }

    void testPhaseBoundaries() {
        assertEquals(0, ProgressCalculator.calculate('intake', 0d).percent)
        assertEquals(10, ProgressCalculator.calculate('research', 0d).percent)
        assertEquals(35, ProgressCalculator.calculate('innovate', 0d).percent)
        assertEquals(45, ProgressCalculator.calculate('plan', 0d).percent)
        assertEquals(60, ProgressCalculator.calculate('execute', 0d).percent)
        assertEquals(85, ProgressCalculator.calculate('verify', 0d).percent)
        assertEquals(95, ProgressCalculator.calculate('closeout', 0d).percent)
        assertEquals(100, ProgressCalculator.calculate('closeout', 1d).percent)
    }

    void testUnknownChecksCapBelowOneHundred() {
        Map result = ProgressCalculator.calculate('closeout', 1d, ['verification partial'])
        assertEquals(99, result.percent)
        assertEquals('verification partial', result.capped_reason)
        assertNull(ProgressCalculator.calculate('plan', 0.5d, ['x']).capped_reason)
    }

    void testFractionIsBoundedAndUnknownPhaseFallsBackToIntake() {
        assertEquals(10, ProgressCalculator.calculate('intake', 5d).percent)
        assertEquals(0, ProgressCalculator.calculate('intake', -1d).percent)
        assertEquals(5, ProgressCalculator.calculate('nonsense', 0.5d).percent)
    }

    void testChecklistCountsDoneAndPartialItems() {
        List<String> lines = ['[x] one', '[~] two', '[ ] three', '  - [X] four', 'plain text', '[ ] five']
        Map counts = WorklogSections.checklist(lines)
        assertEquals(2, counts.done)
        assertEquals(1, counts.partial)
        assertEquals(2, counts.open)
        assertEquals(5, counts.total)
        assertEquals(2.5d / 5d, counts.fraction, 1e-9d)
        assertEquals(0d, WorklogSections.checklist([]).fraction, 0d)
    }

    void testSectionsAndCurrentStatusAreParsed() {
        String rule = '=' * 80
        String text = "${rule}\n  TICKET: X-1\n${rule}\n\n${rule}\n  PROPOSED ACTIONS\n${rule}\n[x] a\n[ ] b\n\n${rule}\n  STATUS\n${rule}\n  CURRENT: PLAN (steps 1-3)\n"
        Map<String, List<String>> sections = WorklogSections.split(text)
        assertTrue(sections.containsKey('PROPOSED ACTIONS'))
        assertEquals(1, WorklogSections.checklist(sections['PROPOSED ACTIONS']).done)
        assertEquals('PLAN (steps 1-3)', WorklogSections.currentStatus(sections))
    }
}
