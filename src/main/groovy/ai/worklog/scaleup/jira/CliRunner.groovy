package ai.worklog.scaleup.jira

import ai.worklog.scaleup.Config
import java.util.concurrent.TimeUnit

class CliRunner {
    final Config config
    final Closure<Map> executor

    CliRunner(Config config, Closure<Map> executor = null) {
        this.config = config
        this.executor = executor
    }

    Map run(List<String> args, int timeoutSeconds = 60) {
        List<String> command = [config.cliPath, '--workspace', config.workspace.path] + args
        if (executor) {
            return executor.call(command)
        }
        ProcessBuilder builder = new ProcessBuilder(command.collect { it.toString() })
        builder.directory(config.workspace)
        builder.environment().put('AI_WORKLOG_DASHBOARD_NOTIFY', '0')
        Process process = builder.start()
        StringBuilder out = new StringBuilder()
        StringBuilder err = new StringBuilder()
        Thread outThread = Thread.start { out << process.inputStream.getText('UTF-8') }
        Thread errThread = Thread.start { err << process.errorStream.getText('UTF-8') }
        if (!process.waitFor(timeoutSeconds, TimeUnit.SECONDS)) {
            process.destroyForcibly()
            return [rc: 124, out: out.toString(), err: 'Timed out']
        }
        outThread.join(2000)
        errThread.join(2000)
        [rc: process.exitValue(), out: out.toString(), err: err.toString()]
    }
}
