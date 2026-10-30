package ai.worklog.scaleup.model

import groovy.json.JsonOutput
import groovy.json.JsonSlurper
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption

class Json {
    static Object read(File file, Object fallback = [:]) {
        if (!file.isFile()) {
            return fallback
        }
        try {
            return new JsonSlurper().parse(file, 'UTF-8')
        } catch (Exception ignored) {
            return fallback
        }
    }

    static Object parse(String text, Object fallback = [:]) {
        try {
            return new JsonSlurper().parseText(text)
        } catch (Exception ignored) {
            return fallback
        }
    }

    static void write(File file, Object value) {
        file.parentFile?.mkdirs()
        File temporary = File.createTempFile(".${file.name}.", '.tmp', file.parentFile)
        temporary.setText(JsonOutput.prettyPrint(JsonOutput.toJson(value)) + '\n', 'UTF-8')
        try {
            Files.move(
                temporary.toPath(), file.toPath(),
                StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING
            )
        } catch (AtomicMoveNotSupportedException ignored) {
            Files.move(temporary.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
