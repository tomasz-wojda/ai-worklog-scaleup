package ai.worklog.scaleup.jira

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.model.Json
import java.time.Instant

class TicketLists {
    final Config config
    final CliRunner cli
    volatile Map tier1 = [items: [], fetched_at: null, error: null]
    volatile Map tier2 = [items: [], fetched_at: null, error: null]

    TicketLists(Config config, CliRunner cli) {
        this.config = config
        this.cli = cli
    }

    void refresh(Set<String> knownKeys) {
        refreshTier1(knownKeys)
        refreshTier2(knownKeys)
    }

    void refreshTier1(Set<String> knownKeys) {
        Map result = cli.run(['service', 'jira', 'summary', '--limit', '200', '--json'], 90)
        Map report = parse(result)
        if (report.error) {
            tier1 = [items: tier1.items, fetched_at: tier1.fetched_at, error: report.error]
            return
        }
        List<Map> items = ((report.items ?: []) as List<Map>)
            .findAll { !(isClosed(it)) && !(it.key in knownKeys) }
            .collect { Map issue -> view(issue, 0) }
        tier1 = [items: items, fetched_at: Instant.now().toString(), error: null]
    }

    void refreshTier2(Set<String> knownKeys) {
        Set<String> tier1Keys = (tier1.items as List<Map>).collect { it.key.toString() } as Set
        List<Map> items = []
        List<String> errors = []
        config.backlogBoards.each { Map board ->
            List<String> args = ['service', 'jira', 'backlog', board.id.toString()]
            if (board.quickFilter) {
                args += ['--quick-filter', board.quickFilter.toString()]
            }
            if (board.columns) {
                args += ['--columns', (board.columns as List).join(',')]
            }
            args << '--json'
            Map report = parse(cli.run(args, 90))
            if (report.error) {
                errors << "board ${board.id}: ${report.error}"
                return
            }
            ((report.items ?: []) as List<Map>).each { Map issue ->
                String key = issue.key?.toString()
                if (key && !(key in knownKeys) && !(key in tier1Keys) && !items.any { it.key == key }) {
                    items << view(issue, board.id as int)
                }
            }
        }
        boolean allFailed = errors.size() == config.backlogBoards.size()
        tier2 = [
            items: allFailed ? tier2.items : items,
            fetched_at: allFailed ? tier2.fetched_at : Instant.now().toString(),
            error: errors ? errors.join('; ') : null
        ]
    }

    static final Set<String> CLOSED = ['Gotowe', 'Odrzucone', 'Done', 'Closed', 'Rejected'] as Set

    static boolean isClosed(Map issue) {
        [issue.board_column, issue.status_category].any { it && (it.toString() in CLOSED) }
    }

    static Map parse(Map result) {
        if ((result.rc as int) != 0) {
            String text = ((result.err ?: result.out ?: 'command failed') as String).readLines().find { it.trim() } ?: 'command failed'
            return [error: text.take(200)]
        }
        Object report = Json.parse((result.out ?: '') as String, null)
        if (!(report instanceof Map)) {
            return [error: 'Unreadable JSON from Jira operator']
        }
        Map map = (Map) report
        if (map.status in ['blocked', 'error']) {
            return [error: (map.message ?: "Jira operator status ${map.status}").toString().take(200)]
        }
        map
    }

    private static Map view(Map issue, int board) {
        [
            key: issue.key.toString(),
            summary: (issue.summary ?: '').toString(),
            status: (issue.status ?: '').toString(),
            priority: (issue.priority ?: '').toString(),
            project: (issue.project ?: '').toString(),
            updated: (issue.updated ?: '').toString(),
            assignee: (issue.assignee ?: '').toString(),
            board: board
        ]
    }
}
