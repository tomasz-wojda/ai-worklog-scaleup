package ai.worklog.scaleup.model

import java.security.SecureRandom
import java.time.Instant

class ApprovalStore {
    static final List<String> SYSTEMS = ['jira', 'jenkins', 'automox', 'github', 'argocd', 'tempo', 'newrelic']
    static final java.util.regex.Pattern ID = ~/[0-9]{8}T[0-9]{6}Z-[0-9a-f]{8}/

    final File dir

    ApprovalStore(File dir) {
        this.dir = dir
    }

    Map create(String ticketKey, String system, String operation, String preview, List<String> command) {
        if (!(system in SYSTEMS)) {
            throw new IllegalArgumentException("Unknown system: ${system}")
        }
        String stamp = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(java.time.ZoneOffset.UTC).format(Instant.now())
        byte[] random = new byte[4]
        new SecureRandom().nextBytes(random)
        String id = "${stamp}-${random.encodeHex()}"
        Map item = [
            id: id, ticket_key: ticketKey, system: system, operation: operation,
            preview: preview, command: command, created_at: Instant.now().toString(),
            status: 'pending', result: '', decided_at: ''
        ]
        Json.write(new File(dir, "${id}.json"), item)
        item
    }

    Map createLocal(String ticketKey, String operation, String preview) {
        if (operation != 'archive') {
            throw new IllegalArgumentException("Unknown local operation: ${operation}")
        }
        String stamp = java.time.format.DateTimeFormatter.ofPattern("yyyyMMdd'T'HHmmss'Z'")
            .withZone(java.time.ZoneOffset.UTC).format(Instant.now())
        byte[] random = new byte[4]
        new SecureRandom().nextBytes(random)
        String id = "${stamp}-${random.encodeHex()}"
        Map item = [
            id: id, ticket_key: ticketKey, system: 'local', operation: operation,
            preview: preview, command: [], created_at: Instant.now().toString(),
            status: 'pending', result: '', decided_at: ''
        ]
        Json.write(new File(dir, "${id}.json"), item)
        item
    }

    Map get(String id) {
        if (!ID.matcher(id).matches()) {
            return null
        }
        Object value = Json.read(new File(dir, "${id}.json"), null)
        value instanceof Map ? (Map) value : null
    }

    List<Map> all() {
        if (!dir.isDirectory()) {
            return []
        }
        dir.listFiles().findAll { it.name.endsWith('.json') }.sort { it.name }.collect {
            Object value = Json.read(it, null)
            value instanceof Map ? (Map) value : null
        }.findAll { it != null }
    }

    List<Map> pending() {
        all().findAll { it.status == 'pending' }
    }

    Map decide(String id, String status, String result = '') {
        Map item = get(id)
        if (item == null) {
            throw new IllegalArgumentException("Approval not found: ${id}")
        }
        item.status = status
        item.result = result
        item.decided_at = Instant.now().toString()
        Json.write(new File(dir, "${id}.json"), item)
        item
    }
}
