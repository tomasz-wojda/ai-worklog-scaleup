package ai.worklog.scaleup.model

import groovy.json.JsonOutput
import java.time.Instant
import java.time.ZoneId

class DecisionMetrics {
    static final long MIN_INTERVAL_MILLIS = 30L * 60L * 1000L

    final File file
    private long lastWrite
    private String lastValue = ''

    DecisionMetrics(File file) {
        this.file = file
    }

    synchronized boolean record(Map counts, long medianAgeSeconds, long nowMillis = System.currentTimeMillis()) {
        String value = "${medianAgeSeconds}/${counts.decisions}/${counts.lanes}/${counts.running}"
        boolean due = lastWrite == 0L || nowMillis - lastWrite >= MIN_INTERVAL_MILLIS
        if (!due || value == lastValue) {
            return false
        }
        Instant at = Instant.ofEpochMilli(nowMillis)
        Map entry = [
            at: at.toString(),
            date: at.atZone(ZoneId.systemDefault()).toLocalDate().toString(),
            median_age_seconds: medianAgeSeconds,
            open_decisions: counts.decisions,
            lanes: counts.lanes,
            running: counts.running
        ]
        try {
            file.parentFile?.mkdirs()
            file.append(JsonOutput.toJson(entry) + '\n', 'UTF-8')
        } catch (IOException ignored) {
            return false
        }
        lastWrite = nowMillis
        lastValue = value
        true
    }
}
