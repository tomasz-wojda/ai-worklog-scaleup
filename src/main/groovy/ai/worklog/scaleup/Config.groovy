package ai.worklog.scaleup

class Config {
    static final int DEFAULT_PORT = 8765

    File workspace
    int port = DEFAULT_PORT
    int maxWorkers = 10
    long tierRefreshSeconds = 300
    List<Map> backlogBoards = [
        [id: 336, quickFilter: null, columns: ['Do zrobienia']],
        [id: 480, quickFilter: 3021, columns: ['Otwarty', 'Do Podjęcia']]
    ]
    String cliPath
    String claudeBin = 'claude'
    String cursorAgentPath

    Config(File workspace) {
        this.workspace = workspace.canonicalFile
        this.cliPath = System.getenv('AI_WORKLOG_BIN') ?:
            new File(this.workspace, 'repos/ai-worklog-framework/bin/ai-worklog').path
        this.cursorAgentPath = System.getenv('CURSOR_AGENT') ?: discoverCursorAgent()
    }

    File stateDir() { new File(workspace, '.ai-worklog/state') }
    File locksDir() { new File(workspace, '.ai-worklog/locks') }
    File approvalsDir() { new File(workspace, '.ai-worklog/approvals') }
    File logsDir() { new File(workspace, '.ai-worklog/logs') }
    File actionLogFile() { new File(logsDir(), 'dashboard-actions.jsonl') }
    File metricsDir() { new File(workspace, '.ai-worklog/metrics') }
    File worklogDir() { new File(workspace, 'worklog') }
    File doneDir() { new File(worklogDir(), 'done') }
    File queueFile() { new File(workspace, '.ai-worklog/queue.sqlite') }
    File dashboardFile() { new File(workspace, '.ai-worklog/dashboard.json') }
    File worktreesDir() { new File(System.getProperty('user.home'), '.ai-worklog/worktrees') }

    private static String discoverCursorAgent() {
        File versions = new File(System.getProperty('user.home'), '.local/share/cursor-agent/versions')
        File[] dirs = versions.listFiles()
        if (!dirs) {
            return null
        }
        File newest = dirs.findAll { new File(it, 'cursor-agent').isFile() }.sort { it.name }.reverse().find()
        newest ? new File(newest, 'cursor-agent').path : null
    }
}
