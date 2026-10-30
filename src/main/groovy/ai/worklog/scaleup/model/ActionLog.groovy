package ai.worklog.scaleup.model

import groovy.json.JsonOutput
import java.time.Instant

class ActionLog {
    static final int KEEP = 50

    final File file
    private final LinkedList<Map> recent = new LinkedList<>()

    ActionLog(File file) {
        this.file = file
    }

    synchronized Map record(String action, String ticket, String id, boolean ok, String message) {
        Map entry = [at: Instant.now().toString(), action: action, ticket: ticket ?: '', id: id ?: '', ok: ok, message: message ?: '']
        recent.addFirst(entry)
        while (recent.size() > KEEP) {
            recent.removeLast()
        }
        try {
            file.parentFile?.mkdirs()
            file.append(JsonOutput.toJson(entry) + '\n', 'UTF-8')
        } catch (IOException ignored) {
        }
        entry
    }

    synchronized List<Map> latest(int count = 15) {
        recent.take(count).collect { new LinkedHashMap(it) }
    }
}
