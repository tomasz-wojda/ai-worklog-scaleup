package ai.worklog.scaleup.launch

import ai.worklog.scaleup.Config
import java.time.Instant

class Launchers {
    static final java.util.regex.Pattern SESSION_ID = ~/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}/

    final Config config
    final Closure<Map> starter

    Launchers(Config config, Closure<Map> starter = null) {
        this.config = config
        this.starter = starter
    }

    static String prompt(Map ticket) {
        String next = ticket.next_action ? " Next action: ${ticket.next_action}" : ''
        "Continue ticket ${ticket.key}. Read worklog-chat/ticket-state/${ticket.key}.md and the ticket worklog first." +
            " The mode for this ticket comes from its state file (${ticket.governance_mode ?: 'research'}).${next}"
    }

    Map continueTicket(Map ticket, String tool = null) {
        List<Map> sessions = (ticket.sessions ?: []) as List<Map>
        String chosen = tool ?: (sessions ? sessions.last().tool : 'claude')
        Map last = sessions.reverse().find { it.tool == chosen }
        chosen == 'cursor' ? cursor(ticket, last?.id) : claude(ticket, last?.id)
    }

    Map claude(Map ticket, String sessionId) {
        List<String> command = [config.claudeBin, '--bg']
        if (sessionId) {
            command += ['--resume', sessionId]
        } else {
            command += ['-n', ticket.key.toString()]
        }
        command << prompt(ticket)
        Map result = start(command, config.workspace, "${ticket.key}-claude", true)
        String found = ((result.out ?: '') as String).find(SESSION_ID)
        result + [tool: 'claude', session_id: sessionId ?: found]
    }

    Map cursor(Map ticket, String sessionId) {
        if (!config.cursorAgentPath) {
            return [ok: false, tool: 'cursor', message: 'cursor-agent binary not found; set CURSOR_AGENT']
        }
        if (!sessionId) {
            return [ok: false, tool: 'cursor', message: 'No recorded Cursor session for this ticket']
        }
        List<String> command = [config.cursorAgentPath, '-p', '--resume', sessionId,
                                '--workspace', config.workspace.path, '--trust', prompt(ticket)]
        start(command, config.workspace, "${ticket.key}-cursor", false) + [tool: 'cursor', session_id: sessionId]
    }

    Map start(List<String> command, File directory, String logName, boolean waitForExit) {
        if (starter) {
            return starter.call(command)
        }
        File logDir = new File(config.workspace, '.ai-worklog/logs')
        logDir.mkdirs()
        File log = new File(logDir, "${logName}.log")
        ProcessBuilder builder = new ProcessBuilder(command.collect { it.toString() })
        builder.directory(directory)
        builder.redirectErrorStream(true)
        if (!waitForExit) {
            builder.redirectOutput(ProcessBuilder.Redirect.appendTo(log))
        }
        try {
            Process process = builder.start()
            if (!waitForExit) {
                return [ok: true, pid: process.pid(), process: process,
                        message: "Started in background (pid ${process.pid()})"]
            }
            String output = process.inputStream.getText('UTF-8')
            boolean finished = process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)
            log.append("[${Instant.now()}] ${command.take(3).join(' ')}\n${output}\n")
            boolean ok = finished && process.exitValue() == 0
            return [ok: ok, out: output,
                    message: ok ? 'Started in background' : (finished ? "Exit ${process.exitValue()}: ${output.take(160)}" : 'Timed out')]
        } catch (IOException error) {
            return [ok: false, message: "Cannot start ${command[0]}: ${error.message}"]
        }
    }
}
