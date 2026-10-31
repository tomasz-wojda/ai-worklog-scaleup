package ai.worklog.scaleup

import ai.worklog.scaleup.jira.CliRunner
import ai.worklog.scaleup.jira.Intake
import ai.worklog.scaleup.jira.TicketLists
import ai.worklog.scaleup.launch.Launchers
import ai.worklog.scaleup.queue.TicketQueue
import groovy.json.JsonOutput
import groovy.test.GroovyTestCase

class JiraListsAndIntakeTest extends GroovyTestCase {
    File workspace
    Config config
    List<List<String>> calls

    void setUp() {
        workspace = Fixtures.workspace()
        config = Fixtures.config(workspace)
        calls = []
    }

    void tearDown() {
        Fixtures.deleteTree(workspace)
    }

    private CliRunner cli(Closure<Map> handler) {
        new CliRunner(config, { List<String> command ->
            List<String> args = command.drop(3)
            calls << args
            handler.call(args)
        })
    }

    private static Map ok(Object payload) {
        [rc: 0, out: JsonOutput.toJson(payload), err: '']
    }

    void testTierOneDropsClosedAndKnownTickets() {
        TicketLists lists = new TicketLists(config, cli { List<String> args ->
            ok([status: 'ready', items: [
                [key: 'KD-1', summary: 'Open one', status: 'Nowe', priority: 'Wysoki', project: 'KD', board_column: 'Do zrobienia', status_category: 'Do zrobienia'],
                [key: 'KD-2', summary: 'Closed', status: 'Gotowe', board_column: 'Gotowe', status_category: 'Gotowe'],
                [key: 'KD-3', summary: 'Known', status: 'Nowe', board_column: 'Do zrobienia', status_category: 'Do zrobienia']
            ]])
        })
        lists.refreshTier1(['KD-3'] as Set)
        assertEquals(['KD-1'], lists.tier1.items*.key)
        assertNull(lists.tier1.error)
        assertEquals(['service', 'jira', 'summary', '--limit', '200', '--json'], calls[0])
    }

    void testTierOneKeepsLastDataAndShowsErrorOnFailure() {
        int round = 0
        TicketLists lists = new TicketLists(config, cli { List<String> args ->
            round++ == 0 ? ok([status: 'ready', items: [[key: 'KD-1', summary: 's', status_category: 'x']]]) :
                [rc: 2, out: '', err: 'Jira credentials unavailable\nmore']
        })
        lists.refreshTier1([] as Set)
        lists.refreshTier1([] as Set)
        assertEquals(['KD-1'], lists.tier1.items*.key)
        assertEquals('Jira credentials unavailable', lists.tier1.error)
    }

    void testTierTwoMergesBoardsAndDeduplicates() {
        TicketLists lists = new TicketLists(config, cli { List<String> args ->
            if (args[2] == 'backlog' && args[3] == '336') {
                return ok([status: 'ready', items: [[key: 'DEVOPS-1', summary: 'a', priority: 'Normalny', project: 'DEVOPS'],
                                                     [key: 'KD-5', summary: 'dup', project: 'KD']]])
            }
            ok([status: 'ready', items: [[key: 'KD-5', summary: 'dup', project: 'KD', assignee: 'X'],
                                          [key: 'KD-6', summary: 'b', project: 'KD']]])
        })
        lists.tier1 = [items: [[key: 'DEVOPS-9']], fetched_at: 'x', error: null]
        lists.refreshTier2(['KD-6'] as Set)
        assertEquals(['DEVOPS-1', 'KD-5'], lists.tier2.items*.key)
        assertEquals([336, 336], lists.tier2.items*.board)
        List<String> second = calls.find { it[3] == '480' }
        assertEquals(['service', 'jira', 'backlog', '480', '--quick-filter', '3021', '--columns', 'Otwarty,Do Podjęcia', '--json'], second)
        assertEquals(['service', 'jira', 'backlog', '336', '--columns', 'Do zrobienia', '--json'], calls.find { it[3] == '336' })
    }

    void testTierTwoFailureOfOneBoardIsReportedAndOtherBoardKept() {
        TicketLists lists = new TicketLists(config, cli { List<String> args ->
            args[3] == '336' ? [rc: 1, out: '', err: 'Jira returned HTTP 500'] :
                ok([status: 'ready', items: [[key: 'KD-6', summary: 'b', project: 'KD']]])
        })
        lists.refreshTier2([] as Set)
        assertEquals(['KD-6'], lists.tier2.items*.key)
        assertTrue(lists.tier2.error.contains('board 336'))
    }

    void testIntakeUsesReadOnlyCallsThenCreatesLocalFilesOnly() {
        CliRunner runner = cli { List<String> args ->
            if (args[0] == 'service') {
                return ok([status: 'ready', items: [[key: 'KD-7', summary: 'Fix the thing', status: 'Nowe', priority: 'Wysoki', updated: '2026-10-30']]])
            }
            if (args[0] == 'ticket') {
                return [rc: 0, out: 'Prior worklogs: none\nRepos: eks-commons', err: '']
            }
            if (args[0] == 'state' && args[1] == 'init') {
                Fixtures.writeState(workspace, 'KD-7', [lifecycle: 'queued', summary: args[4]])
            }
            [rc: 0, out: 'Saved', err: '']
        }
        TicketQueue queue = new TicketQueue(config.queueFile(), config.locksDir())
        Map result = new Intake(config, runner, queue).pickUp('KD-7', [board: 480])
        assertTrue(result.message, result.ok)
        assertEquals(['service jira ticket KD-7 --json', 'ticket prepare KD-7'], calls.take(2)*.join(' '))
        List<List<String>> writes = calls.findAll { it.contains('--apply') }
        assertTrue(writes.every { it[0] == 'state' })
        assertFalse(calls.any { it[0] == 'service' && it.contains('--apply') })
        File worklog = config.worklogDir().listFiles().find { it.name.endsWith('_KD-7.log') }
        assertNotNull(worklog)
        assertTrue(worklog.text.contains('KD-7'))
        assertTrue(worklog.text.contains('Fix the thing'))
        assertEquals(['KD-7'], queue.list()*.ticket_key)
        assertEquals(2, queue.list()[0].tier)
    }

    void testIntakeWithJiraFailureStillCreatesFilesAndAddsBlocker() {
        CliRunner runner = cli { List<String> args ->
            if (args[0] == 'service') {
                return [rc: 2, out: '', err: 'Jira credentials unavailable']
            }
            if (args[0] == 'state' && args[1] == 'init') {
                Fixtures.writeState(workspace, 'KD-8', [lifecycle: 'queued'])
            }
            [rc: 0, out: '', err: '']
        }
        TicketQueue queue = new TicketQueue(config.queueFile(), config.locksDir())
        Map result = new Intake(config, runner, queue).pickUp('KD-8')
        assertTrue(result.ok)
        assertEquals('Jira credentials unavailable', result.jira_problem)
        assertTrue(calls.any { it[0..2] == ['state', 'blocker', 'add'] && it.join(' ').contains('Jira data unavailable at intake') })
        assertNotNull(config.worklogDir().listFiles().find { it.name.endsWith('_KD-8.log') })
    }

    void testIntakeRejectsBadKeyAndExistingState() {
        TicketQueue queue = new TicketQueue(config.queueFile(), config.locksDir())
        Intake intake = new Intake(config, cli { ok([:]) }, queue)
        shouldFail(IllegalArgumentException) { intake.pickUp('../x') }
        Fixtures.writeState(workspace, 'KD-9')
        assertFalse(intake.pickUp('KD-9').ok)
        assertTrue(calls.isEmpty())
    }

    void testStateInitFailureStopsIntake() {
        CliRunner runner = cli { List<String> args ->
            args[0] == 'state' && args[1] == 'init' ? [rc: 1, out: 'cannot write', err: ''] : ok([status: 'ready', items: [[summary: 's']]])
        }
        Map result = new Intake(config, runner, new TicketQueue(config.queueFile(), config.locksDir())).pickUp('KD-10')
        assertFalse(result.ok)
        assertTrue(result.message.startsWith('state init failed'))
    }

    void testLauncherCommandShapes() {
        List<List<String>> started = []
        Launchers launchers = new Launchers(config, { List<String> command -> started << command; [ok: true, out: 'session 11111111-2222-3333-4444-555555555555', message: 'Started'] })
        Map ticket = [key: 'KD-1', next_action: 'Do it', governance_mode: 'plan', sessions: []]
        Map fresh = launchers.continueTicket(ticket, 'claude')
        assertEquals(['claude', '--bg', '-n', 'KD-1'], started[0].take(4))
        assertTrue(started[0].last().contains('Continue ticket KD-1'))
        assertEquals('11111111-2222-3333-4444-555555555555', fresh.session_id)
        ticket.sessions = [[tool: 'claude', id: 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee']]
        launchers.continueTicket(ticket)
        assertEquals(['claude', '--bg', '--resume', 'aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee'], started[1].take(4))
    }

    void testCursorStartsANewSessionAndNeverResumesAChatId() {
        Launchers launchers = new Launchers(config, { List<String> c -> [ok: true] })
        assertFalse(launchers.cursor([key: 'KD-1'], 'abc').ok)
        config.cursorAgentPath = '/x/cursor-agent'
        List<List<String>> started = []
        Launchers real = new Launchers(config, { List<String> c -> started << c; [ok: true, message: 'Started'] })
        Map result = real.cursor([key: 'KD-1', governance_mode: 'plan'], 'chat-1')
        assertEquals(['/x/cursor-agent', '-p', '--workspace', workspace.canonicalPath, '--trust'], started[0].take(5))
        assertFalse(started[0].contains('--resume'))
        assertFalse(started[0].contains('chat-1'))
        assertNull(result.session_id)
        assertTrue(result.message, result.message.contains('cannot be resumed'))
        assertTrue(real.cursor([key: 'KD-1'], null).ok)
    }
}
