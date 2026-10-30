package ai.worklog.scaleup.model

import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class WorklogEntries {
    private static final java.util.regex.Pattern RULE = ~/^={20,}\s*$/
    private static final DateTimeFormatter STAMP = DateTimeFormatter.ofPattern('yyyy-MM-dd HH:mm')
    static final String HEADING = 'ACTION LOG'

    static String entry(String text, LocalDateTime at = LocalDateTime.now()) {
        "${STAMP.format(at)} - Dashboard: ${text.replaceAll(/\s+/, ' ').trim()}"
    }

    static synchronized void append(File worklog, String text, LocalDateTime at = LocalDateTime.now()) {
        String original = worklog.getText('UTF-8')
        List<String> lines = original.readLines()
        String line = entry(text, at)
        int heading = -1
        for (int i = 0; i + 2 < lines.size(); i++) {
            if (RULE.matcher(lines[i]).matches() && lines[i + 1].trim() == HEADING && RULE.matcher(lines[i + 2]).matches()) {
                heading = i
                break
            }
        }
        if (heading < 0) {
            lines += ['', '=' * 80, "  ${HEADING}", '=' * 80, line]
        } else {
            int end = lines.size()
            for (int j = heading + 3; j + 2 < lines.size(); j++) {
                if (RULE.matcher(lines[j]).matches() && lines[j + 1].trim() && !RULE.matcher(lines[j + 1]).matches() &&
                    RULE.matcher(lines[j + 2]).matches()) {
                    end = j
                    break
                }
            }
            int insertAt = end
            while (insertAt > heading + 3 && !lines[insertAt - 1].trim()) {
                insertAt--
            }
            lines.add(insertAt, line)
        }
        write(worklog, lines.join('\n') + '\n')
    }

    private static void write(File target, String content) {
        File temporary = File.createTempFile(".${target.name}.", '.tmp', target.parentFile)
        temporary.setText(content, 'UTF-8')
        try {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(temporary.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
