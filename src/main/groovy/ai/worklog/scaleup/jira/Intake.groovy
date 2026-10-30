package ai.worklog.scaleup.jira

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.model.DecisionRanking
import ai.worklog.scaleup.queue.TicketQueue
import groovy.json.JsonOutput
import java.time.LocalDate

class Intake {
    static final java.util.regex.Pattern KEY = ~/[A-Z][A-Z0-9]+-\d+|[A-Z]{3,}\d+/

    final Config config
    final CliRunner cli
    final TicketQueue queue

    Intake(Config config, CliRunner cli, TicketQueue queue) {
        this.config = config
        this.cli = cli
        this.queue = queue
    }

    Map pickUp(String key, Map hint = [:]) {
        if (!KEY.matcher(key).matches()) {
            throw new IllegalArgumentException("Invalid ticket key: ${key}")
        }
        if (new File(config.stateDir(), "${key}.json").exists()) {
            return [ok: false, key: key, message: "State already exists: ${key}"]
        }
        Map jira = [:]
        String jiraProblem = null
        Map report = TicketLists.parse(cli.run(['service', 'jira', 'ticket', key, '--json'], 90))
        if (report.error) {
            jiraProblem = report.error.toString()
        } else {
            Object first = (report.items instanceof List && report.items) ? report.items[0] : report
            jira = first instanceof Map ? (Map) first : [:]
        }
        Map prepare = cli.run(['ticket', 'prepare', key], 90)
        String prepareText = (prepare.rc as int) == 0 ?
            ((prepare.out ?: '') as String).readLines().take(60).join('\n') : ''

        String summary = (jira.summary ?: hint.summary ?: '').toString()
        String status = (jira.status ?: hint.status ?: '').toString()
        String priority = (jira.priority ?: hint.priority ?: '').toString()
        String shownSummary = summary ?: '(Jira data unavailable)'
        File worklog = createWorklog(key, shownSummary, status, priority, prepareText)

        Map initResult = cli.run(['state', 'init', key, '--summary', shownSummary, '--apply'], 60)
        if ((initResult.rc as int) != 0) {
            return [ok: false, key: key,
                    message: "state init failed: ${(initResult.out ?: initResult.err ?: '').toString().take(200)}"]
        }
        Map jiraState = [status: status, priority: priority, updated: (jira.updated ?: hint.updated ?: '').toString()]
        if (hint.board) {
            jiraState.board = hint.board as int
        }
        cli.run(['state', 'set', key, '--path', 'jira', '--value', JsonOutput.toJson(jiraState), '--apply'], 60)
        if (jiraProblem) {
            cli.run(['state', 'blocker', 'add', key, '--description',
                     "Jira data unavailable at intake: ${jiraProblem}", '--apply'], 60)
        }
        cli.run(['state', 'set', key, '--path', 'next_action', '--value',
                 JsonOutput.toJson('Research the ticket: read the worklog and the Jira description.'), '--apply'], 60)
        queue.enqueue(key, hint.board ? 2 : 1, DecisionRanking.weight(priority))
        [ok: true, key: key, worklog: worklog.name, jira_problem: jiraProblem,
         message: jiraProblem ? "Picked up with missing Jira data: ${jiraProblem}" : 'Picked up']
    }

    File createWorklog(String key, String summary, String status, String priority, String prepareText) {
        File target = new File(config.worklogDir(), "${LocalDate.now()}_${key}.log")
        if (target.exists()) {
            return target
        }
        String body = loadTemplate()
            .replace('<TICKET-KEY>', key)
            .replace('<summary>', summary)
            .replace('<status>', status ?: 'unknown')
            .replace('<priority>', priority ?: 'unknown')
        if (prepareText) {
            String block = '\n' + prepareText.readLines().collect { "  ${it}" }.join('\n') + '\n'
            body = body.replaceFirst(/(?s)(REFERENCED REPOSITORIES\n=+\n)/) { all, head -> head + block }
        }
        config.worklogDir().mkdirs()
        target.setText(body, 'UTF-8')
        target
    }

    private String loadTemplate() {
        File found = [
            new File(config.workspace, 'repos/ai-vault/skills/jira-worklog-processor/worklog.template'),
            new File(config.worklogDir(), 'TEMPLATE.log')
        ].find { it.isFile() }
        if (found) {
            return found.getText('UTF-8')
        }
        '''================================================================================
  TICKET: <TICKET-KEY>
  Summary:    <summary>
  Status:     <status>
  Priority:   <priority>
================================================================================


================================================================================
  REFERENCED REPOSITORIES
================================================================================


================================================================================
  FINDINGS
================================================================================


================================================================================
  PROPOSED ACTIONS
================================================================================


================================================================================
  STATUS
================================================================================
  CURRENT: RESEARCH
'''
    }
}
