package ai.worklog.scaleup

import ai.worklog.scaleup.model.Json
import java.time.Instant

class Fixtures {
    static File workspace() {
        File dir = File.createTempDir('scaleup-', '-ws')
        new File(dir, '.ai-worklog/state').mkdirs()
        new File(dir, 'worklog/done').mkdirs()
        dir
    }

    static Config config(File workspace) {
        Config config = new Config(workspace)
        config.cursorAgentPath = null
        config
    }

    static Map state(String key, Map overrides = [:]) {
        String now = Instant.now().toString()
        Map base = [
            schema_version: 2, ticket_key: key, created_at: now, updated_at: now,
            summary: "Summary of ${key}".toString(), governance_mode: 'research',
            investigation: [state: 'not_started'], implementation: [state: 'not_started'],
            verification: [state: 'not_started', checks: []], closeout: [:],
            decisions: [], blockers: [], next_action: 'Read the worklog.', lifecycle: 'active',
            phase: 'research', jira: [priority: 'Medium'], progress: [percent: 0], sessions: [], summary_ste: [:]
        ]
        base + overrides
    }

    static File writeState(File workspace, String key, Map overrides = [:]) {
        File file = new File(workspace, ".ai-worklog/state/${key}.json")
        Json.write(file, state(key, overrides))
        file
    }

    static File writeWorklog(File workspace, String key, String actions, String status = 'RESEARCH') {
        File file = new File(workspace, "worklog/2026-10-30_${key}.log")
        String rule = '=' * 80
        file.text = """${rule}
  TICKET: ${key}
${rule}


${rule}
  PROPOSED ACTIONS
${rule}
${actions}

${rule}
  STATUS
${rule}
  CURRENT: ${status}
"""
        file
    }

    static Map decision(String id, Map extra = [:]) {
        [id: id, description: "Question ${id}".toString(), status: 'open', resolution: '', owner: 'Owner'] + extra
    }

    static void deleteTree(File dir) {
        dir?.deleteDir()
    }
}
