package ai.worklog.scaleup

import ai.worklog.scaleup.model.DecisionRanking
import groovy.test.GroovyTestCase

class DecisionRankingTest extends GroovyTestCase {
    private static Map item(String ticket, String id, int stops, String priority, long age) {
        [ticket: ticket, id: id, stops: stops, priority: priority, age_seconds: age]
    }

    void testRankedByStopsTimesPriorityThenAge() {
        List<Map> ranked = DecisionRanking.rank([
            item('A-1', 'D1', 1, 'Low', 5000),
            item('B-1', 'D1', 3, 'Medium', 10),
            item('C-1', 'D1', 1, 'High', 100),
            item('D-1', 'D1', 1, 'High', 900)
        ])
        assertEquals(['B-1', 'D-1', 'C-1', 'A-1'], ranked*.ticket)
        assertEquals(9, ranked[0].score)
    }

    void testTiesAreOrderedByTicketAndId() {
        List<Map> ranked = DecisionRanking.rank([
            item('B-1', 'D2', 1, 'Medium', 10),
            item('B-1', 'D1', 1, 'Medium', 10),
            item('A-1', 'D9', 1, 'Medium', 10)
        ])
        assertEquals(['A-1/D9', 'B-1/D1', 'B-1/D2'], ranked.collect { "${it.ticket}/${it.id}".toString() })
    }

    void testMedianAgeHandlesOddEvenAndEmpty() {
        assertEquals(0L, DecisionRanking.medianAgeSeconds([]))
        assertEquals(20L, DecisionRanking.medianAgeSeconds([[age_seconds: 5L], [age_seconds: 20L], [age_seconds: 90L]]))
        assertEquals(15L, DecisionRanking.medianAgeSeconds([[age_seconds: 10L], [age_seconds: 20L]]))
    }

    void testPriorityWeightsIncludePolishAndDefault() {
        assertEquals(5, DecisionRanking.weight('Highest'))
        assertEquals(3, DecisionRanking.weight('unknown'))
        assertEquals(3, DecisionRanking.weight(null))
    }

    void testHumanAge() {
        assertEquals('now', DecisionRanking.humanAge(30))
        assertEquals('10 min', DecisionRanking.humanAge(600))
        assertEquals('3 h', DecisionRanking.humanAge(3 * 3600))
        assertEquals('15 d', DecisionRanking.humanAge(15 * 86400))
    }
}
