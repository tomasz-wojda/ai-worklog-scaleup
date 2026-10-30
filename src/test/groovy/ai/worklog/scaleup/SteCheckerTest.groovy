package ai.worklog.scaleup

import ai.worklog.scaleup.ste.SteChecker
import groovy.test.GroovyTestCase

class SteCheckerTest extends GroovyTestCase {
    void testShortActiveSentencesPass() {
        Map result = SteChecker.check('The server starts. Open the page. The page shows the tickets.')
        assertEquals(100, result.ste_percent)
        assertEquals(3, result.sentences)
        assertTrue(result.remaining.contains('none found'))
    }

    void testLongSentenceIsFlagged() {
        String text = 'The server reads every state file that the engineer keeps in the local workspace folder ' +
            'and then it builds the complete in memory model of all tickets for the page.'
        Map result = SteChecker.check(text)
        assertEquals(1, result.too_long)
        assertEquals(0, result.ste_percent)
        assertTrue(result.remaining.contains('1 long sentence'))
    }

    void testProceduralLimitIsTwenty() {
        String twentyOne = 'Open ' + (1..20).collect { 'word' }.join(' ') + '.'
        assertEquals(1, SteChecker.check(twentyOne).too_long)
        String twenty = 'Open ' + (1..19).collect { 'word' }.join(' ') + '.'
        assertEquals(0, SteChecker.check(twenty).too_long)
    }

    void testPassiveAndIngFormsAreFlagged() {
        Map passive = SteChecker.check('The file is written by the server.')
        assertEquals(1, passive.passive)
        Map ing = SteChecker.check('The server is watching the folder.')
        assertTrue(ing.ing_words.contains('watching'))
        assertEquals(0, ing.ste_percent)
    }

    void testTechnicalNamesAndCodeSpansAreReported() {
        Map result = SteChecker.check('Run `ai-worklog state show` and read ticket-state.schema.json now. KD-8130 is open.')
        assertTrue(result.technical_names.contains('ticket-state.schema.json'))
        assertTrue(result.technical_names.contains('KD-8130'))
    }

    void testEmptyTextScoresOneHundred() {
        assertEquals(100, SteChecker.check('').ste_percent)
        assertEquals(0, SteChecker.check(null).sentences)
    }

    void testMixedTextGivesProportionalPercent() {
        Map result = SteChecker.check('Start the server. The file is deleted by the engineer. Stop the server.')
        assertEquals(67, result.ste_percent)
    }

    void testIrregularPassiveIsFlagged() {
        assertEquals(1, SteChecker.check('The tickets are shown by the server.').passive)
        assertEquals(0, SteChecker.check('The server shows the tickets.').passive)
    }

    void testSteMainRendersTheJsonForStateSet() {
        Map parsed = (Map) new groovy.json.JsonSlurper().parseText(
            ai.worklog.scaleup.ste.SteMain.render('Start the server. The file is deleted by the engineer.\n'))
        assertEquals(50, parsed.ste_percent)
        assertEquals('Start the server. The file is deleted by the engineer.', parsed.text)
        assertTrue(parsed.remaining.startsWith('Remaining 20% (not STE100):'))
    }
}
