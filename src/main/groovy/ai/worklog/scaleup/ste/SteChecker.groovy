package ai.worklog.scaleup.ste

class SteChecker {
    static final int PROCEDURAL_LIMIT = 20
    static final int DESCRIPTIVE_LIMIT = 25
    static final int LONG_WORD = 14

    private static final java.util.regex.Pattern CODE = ~/`[^`]*`/
    private static final java.util.regex.Pattern PASSIVE = ~/(?i)\b(?:is|are|was|were|be|been|being)\s+(?:\w+(?:ed|en)|shown|written|made|kept|sent|found|given|taken|seen|known|built|held|done|run|set|put|read)\b/
    private static final java.util.regex.Pattern ING = ~/(?i)\b[a-z]{3,}ing\b/
    private static final java.util.regex.Pattern TECHNICAL = ~/\b(?:[a-z]+[A-Z][A-Za-z]*|[A-Za-z0-9][\w-]*(?:[\/_.][\w-]+)+|[A-Z]{2,}[-\w]*)\b/
    private static final Set<String> ING_ALLOWED = ['during', 'string', 'thing', 'nothing', 'something',
        'anything', 'everything', 'morning', 'evening', 'ceiling', 'spring', 'king', 'ring', 'sibling',
        'bring', 'string', 'wing'] as Set
    private static final java.util.regex.Pattern IMPERATIVE_START = ~/(?i)^(?:use|do|make|start|stop|show|find|get|give|keep|put|read|write|set|move|open|close|add|remove|check|send|change|tell|run|create|delete|click|select|press)\b/

    static List<String> sentences(String text) {
        String cleaned = text.replaceAll(/\*\*|__|^#+\s*/, '')
        cleaned = CODE.matcher(cleaned).replaceAll('this')
        List<String> parts = []
        cleaned.eachLine { String line ->
            String trimmed = line.trim().replaceFirst(/^(?:[-*]|\d+\.)\s+/, '')
            if (trimmed) {
                trimmed.split(/(?<=[.!?])\s+/).each { String piece ->
                    if (piece.trim()) {
                        parts << piece.trim()
                    }
                }
            }
        }
        parts
    }

    static Map check(String text) {
        List<String> all = sentences(text ?: '')
        int ok = 0
        int tooLong = 0
        int passive = 0
        int ingCount = 0
        Set<String> ingWords = []
        Set<String> technical = []
        Set<String> longWords = []
        def codeMatcher = CODE.matcher(text ?: '')
        while (codeMatcher.find()) {
            String code = codeMatcher.group().replace('`', '').trim()
            if (code) {
                technical << code
            }
        }
        all.each { String sentence ->
            int words = sentence.split(/\s+/).length
            int limit = IMPERATIVE_START.matcher(sentence).find() ? PROCEDURAL_LIMIT : DESCRIPTIVE_LIMIT
            boolean violation = false
            if (words > limit) {
                tooLong++
                violation = true
            }
            if (PASSIVE.matcher(sentence).find()) {
                passive++
                violation = true
            }
            def ingMatcher = ING.matcher(CODE.matcher(sentence).replaceAll(''))
            boolean hasIng = false
            while (ingMatcher.find()) {
                String word = ingMatcher.group().toLowerCase()
                if (!(word in ING_ALLOWED)) {
                    ingWords << word
                    hasIng = true
                }
            }
            if (hasIng) {
                ingCount++
                violation = true
            }
            def technicalMatcher = TECHNICAL.matcher(sentence)
            while (technicalMatcher.find()) {
                technical << technicalMatcher.group()
            }
            sentence.split(/[^A-Za-z]+/).each { String word ->
                if (word.length() >= LONG_WORD) {
                    longWords << word.toLowerCase()
                }
            }
            if (!violation) {
                ok++
            }
        }
        int percent = all ? Math.round(100d * ok / all.size()) as int : 100
        [
            sentences: all.size(),
            ste_percent: percent,
            too_long: tooLong,
            passive: passive,
            ing_sentences: ingCount,
            ing_words: ingWords.sort(),
            technical_names: technical.sort().take(8),
            long_words: longWords.sort().take(8),
            remaining: remainingLine(tooLong, passive, ingWords, technical, longWords)
        ]
    }

    static String remainingLine(int tooLong, int passive, Set<String> ingWords,
                                Set<String> technical, Set<String> longWords) {
        List<String> parts = []
        if (technical) {
            parts << "technical names (${technical.sort().take(6).join(', ')})"
        }
        List<String> unapproved = (ingWords + longWords).toList().sort().take(6)
        if (unapproved) {
            parts << "unapproved words (${unapproved.join(', ')})"
        }
        if (tooLong) {
            parts << "${tooLong} long sentence${tooLong == 1 ? '' : 's'}"
        }
        if (passive) {
            parts << "${passive} passive sentence${passive == 1 ? '' : 's'}"
        }
        parts ? "Remaining 20% (not STE100): ${parts.join('; ')}." :
            'Remaining 20% (not STE100): none found by the checker.'
    }
}
