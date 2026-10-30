package ai.worklog.scaleup.progress

class WorklogSections {
    private static final java.util.regex.Pattern RULE = ~/^={20,}\s*$/
    private static final java.util.regex.Pattern CHECK = ~/^\s*(?:[-*]\s*)?\[( |x|X|~)\]/
    private static final java.util.regex.Pattern CURRENT = ~/^\s*CURRENT:\s*(.+)$/

    static Map<String, List<String>> split(String text) {
        Map<String, List<String>> sections = [:]
        List<String> lines = text.readLines()
        String current = null
        int index = 0
        while (index < lines.size()) {
            String line = lines[index]
            if (RULE.matcher(line).matches() && index + 2 < lines.size() &&
                RULE.matcher(lines[index + 2]).matches() &&
                lines[index + 1].trim() && !RULE.matcher(lines[index + 1]).matches()) {
                current = lines[index + 1].trim()
                if (!sections.containsKey(current)) {
                    sections[current] = []
                }
                index += 3
                continue
            }
            if (current != null) {
                sections[current] << line
            }
            index++
        }
        sections
    }

    static Map checklist(List<String> lines) {
        int done = 0
        int partial = 0
        int open = 0
        lines.each { String line ->
            def matcher = CHECK.matcher(line)
            if (matcher.find()) {
                String mark = matcher.group(1)
                if (mark == 'x' || mark == 'X') {
                    done++
                } else if (mark == '~') {
                    partial++
                } else {
                    open++
                }
            }
        }
        int total = done + partial + open
        [done: done, partial: partial, open: open, total: total,
         fraction: total ? (done + partial * 0.5d) / total : 0d]
    }

    static String currentStatus(Map<String, List<String>> sections) {
        List<String> lines = sections['STATUS'] ?: []
        for (String line : lines) {
            def matcher = CURRENT.matcher(line)
            if (matcher.find()) {
                return matcher.group(1).trim()
            }
        }
        ''
    }
}
