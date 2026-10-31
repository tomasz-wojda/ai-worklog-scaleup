package ai.worklog.scaleup

import ai.worklog.scaleup.launch.Launchers
import ai.worklog.scaleup.launch.Worktrees
import ai.worklog.scaleup.lock.TicketLock
import ai.worklog.scaleup.model.Json
import ai.worklog.scaleup.server.DashboardMain
import groovy.json.JsonOutput
import groovy.test.GroovyTestCase

class DashboardServerTest extends GroovyTestCase {
    File workspace
    Config config
    DashboardMain.Running running
    int port
    List<List<String>> cliCalls = []
    List<List<String>> launched = []
    java.net.http.HttpClient client = java.net.http.HttpClient.newHttpClient()

    void setUp() {
        workspace = Fixtures.workspace()
        config = Fixtures.config(workspace)
        config.port = 0
    }

    void tearDown() {
        running?.stop()
        Fixtures.deleteTree(workspace)
    }

    private void startServer(Closure<Map> extra = null) {
        Closure<Map> executor = { List<String> command ->
            List<String> args = command.drop(3)
            cliCalls << args
            Map handled = extra ? extra.call(args) : null
            handled ?: [rc: 0, out: JsonOutput.toJson([status: 'ready', items: []]), err: '']
        }
        Launchers launchers = new Launchers(config, { List<String> command ->
            launched << command
            [ok: true, out: 'started 11111111-2222-3333-4444-555555555555', message: 'Started in background']
        })
        running = DashboardMain.start(config, executor, launchers, false)
        port = running.server.app.port()
    }

    private Map http(String method, String path, Map headers = [:], String body = null) {
        java.net.http.HttpRequest.Builder builder = java.net.http.HttpRequest
            .newBuilder(URI.create("http://127.0.0.1:${port}${path}"))
            .timeout(java.time.Duration.ofSeconds(10))
        headers.each { k, v -> builder.header(k.toString(), v.toString()) }
        builder.method(method, body == null ? java.net.http.HttpRequest.BodyPublishers.noBody() :
            java.net.http.HttpRequest.BodyPublishers.ofString(body))
        java.net.http.HttpResponse<String> response = client.send(builder.build(),
            java.net.http.HttpResponse.BodyHandlers.ofString())
        [code: response.statusCode(), body: response.body(),
         headers: response.headers().map().collectEntries { k, v -> [(k.toLowerCase()): v.first()] }]
    }

    private Map post(String path, Map form = [:], Map headers = [:]) {
        String body = form.collect { k, v -> (v instanceof List ? v : [v]).collect { "${URLEncoder.encode(k.toString(), 'UTF-8')}=${URLEncoder.encode(it.toString(), 'UTF-8')}" } }.flatten().join('&')
        http('POST', path, [
            'Content-Type': 'application/x-www-form-urlencoded', 'HX-Request': 'true', 'X-Ai-Worklog': '1',
            'Origin': "http://127.0.0.1:${port}"
        ] + headers, body)
    }

    private boolean waitFor(long millis, Closure<Boolean> condition) {
        long deadline = System.currentTimeMillis() + millis
        while (System.currentTimeMillis() < deadline) {
            if (condition.call()) {
                return true
            }
            Thread.sleep(25)
        }
        condition.call()
    }

    void testPageHasSecurityHeadersAndLoadsOnlyLocalResources() {
        Fixtures.writeState(workspace, 'KD-1')
        startServer()
        Map page = http('GET', '/')
        assertEquals(200, page.code)
        assertTrue(page.headers['content-security-policy'].contains("default-src 'self'"))
        assertTrue(page.headers['content-security-policy'].contains("connect-src 'self'"))
        assertEquals('nosniff', page.headers['x-content-type-options'])
        assertEquals('no-referrer', page.headers['referrer-policy'])
        List<String> urls = (page.body =~ /(?:src|href|action|hx-post|hx-get|sse-connect)=["']([^"']+)["']/).collect { it[1] }
        assertFalse(urls.isEmpty())
        urls.each { String url -> assertTrue("external or relative URL: ${url}", url.startsWith('/') && !url.startsWith('//')) }
        assertFalse(page.body.toLowerCase().contains('http://') || page.body.toLowerCase().contains('https://'))
        ['h-decisions', 'h-approvals', 'h-lanes', 'h-tier1', 'h-tier2', 'h-hygiene'].each { assertTrue(it, page.body.contains(it)) }
    }

    void testLaneShowsSharedRepositoryWarning() {
        Fixtures.writeState(workspace, 'KD-1', [repositories: ['owner/TVN-a']])
        Fixtures.writeState(workspace, 'KD-2', [repositories: ['TVN-a']])
        Fixtures.writeState(workspace, 'KD-3', [repositories: ['TVN-z']])
        startServer()
        String body = http('GET', '/').body
        assertTrue(body.contains('Shares repo TVN-a with KD-2'))
        assertTrue(body.contains('Shares repo TVN-a with KD-1'))
        assertEquals(2, body.split('class="lane-shared"').length - 1)
    }

    void testPageForcesTheLightThemeAndCssKeepsTextLargeAndDark() {
        startServer()
        String page = http('GET', '/').body
        assertTrue(page.contains('<html lang="en" data-theme="light">'))
        assertTrue(page.contains('<meta name="color-scheme" content="light">'))
        String css = http('GET', '/app.css').body
        assertTrue(css.contains('color-scheme: light'))
        assertTrue(css.find(/html \{ font-size: (1[7-9]|[2-9]\d)px;/) != null)
        assertFalse(css.contains('prefers-color-scheme: dark'))
        assertTrue(css.contains('.button, .button.is-small, .input, .input.is-small { font-size: 1rem; }'))
        assertTrue(css.contains('.tag, .tag:not(body) { font-size: .9rem;'))
    }

    void testContrastOfTheMainColourPairsMeetsWcagAa() {
        Closure<Double> luminance = { String hex ->
            List<Double> channels = (0..2).collect { int i ->
                double c = Integer.parseInt(hex.substring(1 + 2 * i, 3 + 2 * i), 16) / 255d
                c <= 0.03928d ? c / 12.92d : Math.pow((c + 0.055d) / 1.055d, 2.4d)
            }
            0.2126d * channels[0] + 0.7152d * channels[1] + 0.0722d * channels[2]
        }
        Closure<Double> contrast = { String a, String b ->
            double l1 = luminance(a)
            double l2 = luminance(b)
            (Math.max(l1, l2) + 0.05d) / (Math.min(l1, l2) + 0.05d)
        }
        [['#1f2328', '#ffffff'], ['#1f2328', '#eef1f4'], ['#3d4650', '#ffffff'], ['#3d4650', '#eef1f4'],
         ['#ffffff', '#0b4fb3'], ['#0b3f8f', '#dbe9fb'], ['#1f2328', '#e6e9ed'], ['#1f2328', '#dbeafe'],
         ['#7a4600', '#fdebc8'], ['#1b5e20', '#dcf1de'], ['#8e1b1b', '#fde4e4'], ['#57606a', '#ffffff'],
         ['#0b4fb3', '#ffffff']].each { List<String> pair ->
            double ratio = contrast(pair[0], pair[1])
            assertTrue("${pair} = ${ratio}", ratio >= 4.5d)
        }
    }

    void testStaticAssetsAreServedLocallyWithSecurityHeaders() {
        startServer()
        ['/vendor/htmx/htmx.min.js', '/vendor/htmx/sse.min.js', '/vendor/bulma/bulma.min.css',
         '/vendor/bootstrap-icons/bootstrap-icons.min.css', '/vendor/bootstrap-icons/fonts/bootstrap-icons.woff2',
         '/app.css', '/keys.js'].each { String path ->
            Map response = http('GET', path)
            assertEquals(path, 200, response.code)
            assertTrue(path, response.headers['content-security-policy'].contains("'self'"))
        }
        assertTrue(http('GET', '/vendor/%2e%2e/%2e%2e/etc/passwd').code in [400, 404])
    }

    void testHealthzReportsCounts() {
        Fixtures.writeState(workspace, 'KD-1')
        startServer()
        Map health = Json.parse(http('GET', '/healthz').body)
        assertEquals('ok', health.status)
        assertEquals(1, health.tickets)
        assertEquals(1, health.lanes)
    }

    void testPostsNeedSameOriginAndHeader() {
        startServer()
        assertEquals(403, http('POST', '/tickets/KD-1/pickup', ['Content-Type': 'application/x-www-form-urlencoded']).code)
        assertEquals(403, post('/tickets/KD-1/pickup', [:], ['Origin': 'http://evil.example']).code)
        assertEquals(403, post('/tickets/KD-1/pickup', [:], ['Origin': "http://127.0.0.1:${port + 1}"]).code)
        assertEquals(200, post('/tickets/KD-1/continue').code)
    }

    void testForeignHostHeaderIsRejectedAgainstDnsRebinding() {
        startServer()
        Socket socket = new Socket('127.0.0.1', port)
        try {
            socket.outputStream.write("GET / HTTP/1.1\r\nHost: evil.example:${port}\r\nConnection: close\r\n\r\n".getBytes('UTF-8'))
            String status = socket.inputStream.newReader('UTF-8').readLine()
            assertTrue(status, status.contains('421'))
        } finally {
            socket.close()
        }
        assertEquals(200, http('GET', '/healthz').code)
    }

    void testWriteIsPushedOverSseWithinOneSecond() {
        startServer()
        HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:${port}/events").openConnection()
        connection.setRequestProperty('Accept', 'text/event-stream')
        connection.readTimeout = 5000
        List<String> lines = []
        Thread reader = Thread.start {
            try {
                connection.inputStream.withReader('UTF-8') { r ->
                    String line
                    while ((line = r.readLine()) != null) {
                        synchronized (lines) { lines << line }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        assertTrue(waitFor(3000) { running.hub.size() == 1 })
        long start = System.nanoTime()
        Fixtures.writeState(workspace, 'KD-5', [summary: 'Brand new lane'])
        boolean seen = waitFor(3000) { synchronized (lines) { lines.any { it.contains('KD-5') && it.startsWith('data:') } } }
        long elapsedMillis = (System.nanoTime() - start) / 1_000_000
        connection.disconnect()
        assertTrue("event not pushed; lines=${lines.take(5)}", seen)
        assertTrue("took ${elapsedMillis} ms", elapsedMillis < 1000)
        synchronized (lines) {
            assertTrue(lines.contains('event: lanes'))
            assertTrue(lines.contains('event: counts'))
        }
    }

    void testEventsPostFromLoopbackReloadsTicket() {
        Fixtures.writeState(workspace, 'KD-1')
        startServer()
        assertEquals(204, http('POST', '/events', ['Content-Type': 'application/json', 'X-Ai-Worklog': '1'], '{"ticket_key":"KD-1","kind":"state"}').code)
        assertEquals(403, http('POST', '/events', ['Content-Type': 'application/json'], '{}').code)
    }

    void testAnswerDecisionWritesThroughCliAndRemovesItFromThePage() {
        Fixtures.writeState(workspace, 'KD-1', [decisions: [Fixtures.decision('D1', [proposed_answer: 'Use option A'])]])
        startServer { List<String> args ->
            if (args[0..2] == ['state', 'decision', 'resolve']) {
                File file = new File(workspace, ".ai-worklog/state/${args[3]}.json")
                Map state = (Map) Json.read(file)
                state.decisions[0].status = 'resolved'
                state.decisions[0].resolution = args[args.indexOf('--resolution') + 1]
                Json.write(file, state)
                return [rc: 0, out: 'Saved', err: '']
            }
            null
        }
        assertTrue(http('GET', '/').body.contains('Question D1'))
        Map response = post('/decisions/KD-1/D1/answer', [accept: '1', answer: ''])
        assertEquals(200, response.code)
        assertTrue(response.body, response.body.contains('KD-1: D1 resolved'))
        assertEquals(['state', 'decision', 'resolve', 'KD-1', '--id', 'D1', '--resolution', 'Use option A', '--apply'],
            cliCalls.find { it[0..2] == ['state', 'decision', 'resolve'] })
        assertFalse(http('GET', '/').body.contains('Question D1'))
        assertTrue(response.body.contains('is-link'))
    }

    void testAnswerValidationAndBlockerResolution() {
        Fixtures.writeState(workspace, 'KD-1', [decisions: [Fixtures.decision('D1')],
                                                 blockers: [[description: 'Blocked by PR', status: 'active', owner: 'Dev']]])
        startServer()
        assertTrue(post('/decisions/KD-1/D1/answer', [answer: '  ']).body.contains('An answer is required'))
        assertTrue(post('/decisions/KD-1/D9/answer', [answer: 'x']).body.contains('is not open'))
        assertTrue(post('/decisions/NOPE-1/D1/answer', [answer: 'x']).body.contains('Unknown ticket'))
        Map resolved = post('/decisions/KD-1/B0/answer', [answer: ''])
        assertTrue(resolved.body, resolved.body.contains('B0 resolved'))
        assertEquals(['state', 'blocker', 'resolve', 'KD-1', '--index', '0', '--apply'], cliCalls.last())
    }

    void testBlockerNoteIsStoredLoggedAndWrittenToTheWorklogAndTheRawIndexIsUsed() {
        Fixtures.writeState(workspace, 'KD-1', [blockers: [
            [description: 'Old blocker', status: 'resolved', owner: 'X'],
            [description: 'PR 732 not merged', status: 'active', owner: 'Dev', since: '2026-10-30T10:00:00Z']
        ]])
        Fixtures.writeWorklog(workspace, 'KD-1', '[ ] a')
        startServer { List<String> args ->
            if (args[0..2] == ['state', 'blocker', 'resolve']) {
                File file = new File(workspace, '.ai-worklog/state/KD-1.json')
                Map state = (Map) Json.read(file)
                state.blockers[args[args.indexOf('--index') + 1] as int].status = 'resolved'
                Json.write(file, state)
                return [rc: 0, out: 'Saved', err: '']
            }
            if (args[0..2] == ['state', 'set', 'KD-1'] && args[4] == 'blockers') {
                File file = new File(workspace, '.ai-worklog/state/KD-1.json')
                Map state = (Map) Json.read(file)
                state.blockers = Json.parse(args[6])
                Json.write(file, state)
                return [rc: 0, out: 'Saved', err: '']
            }
            null
        }
        assertTrue(http('GET', '/').body.contains('PR 732 not merged'))
        Map response = post('/decisions/KD-1/B1/answer', [answer: 'we will check the merged scripts on Monday'])
        assertTrue(response.body, response.body.contains('KD-1: B1 resolved'))
        List<String> resolve = cliCalls.find { it[0..2] == ['state', 'blocker', 'resolve'] }
        assertEquals('1', resolve[resolve.indexOf('--index') + 1])
        Map saved = (Map) Json.read(new File(workspace, '.ai-worklog/state/KD-1.json'))
        assertEquals('resolved', saved.blockers[1].status)
        assertEquals('we will check the merged scripts on Monday', saved.blockers[1].resolution)
        assertNotNull(saved.blockers[1].resolved_at)
        assertNull(saved.blockers[0].resolution)
        String worklog = new File(workspace, 'worklog/2026-10-30_KD-1.log').text
        assertTrue(worklog, worklog.contains('Dashboard: blocker B1 resolved on KD-1: PR 732 not merged Note: we will check the merged scripts on Monday'))
        assertTrue(worklog.contains('  ACTION LOG'))
        List<String> auditLines = config.actionLogFile().readLines()
        Map audit = (Map) new groovy.json.JsonSlurper().parseText(auditLines.last())
        assertEquals('answer', audit.action)
        assertEquals('KD-1', audit.ticket)
        assertEquals('B1', audit.id)
        assertTrue(audit.ok)
        String page = http('GET', '/').body
        assertTrue(page.contains('Recent actions'))
        assertTrue(page.contains('KD-1 B1'))
    }

    void testFailedActionsAreLoggedToo() {
        Fixtures.writeState(workspace, 'KD-1', [decisions: [Fixtures.decision('D1')]])
        startServer { List<String> args -> [rc: 1, out: 'Decision not found: D1', err: ''] }
        post('/decisions/KD-1/D1/answer', [answer: 'yes'])
        Map audit = (Map) new groovy.json.JsonSlurper().parseText(config.actionLogFile().readLines().last())
        assertFalse(audit.ok)
        assertTrue(audit.message.contains('Not saved'))
    }

    void testCliFailureIsShownAndDecisionStaysOpen() {
        Fixtures.writeState(workspace, 'KD-1', [decisions: [Fixtures.decision('D1')]])
        startServer { List<String> args -> [rc: 1, out: 'Decision not found: D1', err: ''] }
        Map response = post('/decisions/KD-1/D1/answer', [answer: 'yes'])
        assertTrue(response.body.contains('Not saved: Decision not found'))
        assertTrue(http('GET', '/').body.contains('Question D1'))
    }

    void testPickUpRunsIntakeAndShowsNewLane() {
        startServer { List<String> args ->
            if (args[0] == 'service') {
                return [rc: 0, out: JsonOutput.toJson([status: 'ready', items: [[key: 'KD-77', summary: 'Picked ticket', status: 'Nowe', priority: 'Wysoki']]]), err: '']
            }
            if (args[0..1] == ['state', 'init']) {
                Fixtures.writeState(workspace, 'KD-77', [summary: 'Picked ticket', lifecycle: 'queued'])
            }
            [rc: 0, out: 'ok', err: '']
        }
        Map response = post('/tickets/KD-77/pickup')
        assertTrue(response.body, response.body.contains('Pick up started for KD-77'))
        assertTrue(waitFor(5000) { http('GET', '/').body.contains('Picked ticket') })
        assertNotNull(config.worklogDir().listFiles().find { it.name.endsWith('_KD-77.log') })
        assertFalse(cliCalls.any { it[0] == 'service' && it.contains('--apply') })
    }

    void testApprovalInboxRunsOnlySelectedServiceWritesAndRedactsPreview() {
        startServer { List<String> args -> args[0] == 'service' ? [rc: 0, out: 'Comment added', err: ''] : null }
        Map first = Json.parse(http('POST', '/approvals', ['Content-Type': 'application/json', 'X-Ai-Worklog': '1'],
            JsonOutput.toJson([ticket_key: 'KD-1', system: 'jira', operation: 'comment', preview: 'Add comment token=abc123 Bearer xyz',
                               command: ['service', 'jira', 'comment', 'KD-1', 'Done', '--apply']])).body)
        Map second = Json.parse(http('POST', '/approvals', ['Content-Type': 'application/json', 'X-Ai-Worklog': '1'],
            JsonOutput.toJson([ticket_key: 'KD-2', system: 'jira', operation: 'comment', preview: 'Other',
                               command: ['service', 'jira', 'comment', 'KD-2', 'Later', '--apply']])).body)
        Map hostile = Json.parse(http('POST', '/approvals', ['Content-Type': 'application/json', 'X-Ai-Worklog': '1'],
            JsonOutput.toJson([ticket_key: 'KD-3', system: 'jira', operation: 'x', preview: 'Hostile',
                               command: ['state', 'set', 'KD-3', '--path', 'summary', '--value', 'x', '--apply']])).body)
        assertFalse(first.preview.contains('abc123'))
        assertFalse(first.preview.contains('xyz'))
        String page = http('GET', '/').body
        assertTrue(page.contains('Approve selected'))
        assertFalse(page.contains('abc123'))
        Map result = post('/approvals/approve', [ids: [first.id, hostile.id]])
        assertTrue(result.body, result.body.contains('Approved 1 of 2'))
        assertEquals('done', running.state.approvals.get(first.id).status)
        assertEquals('pending', running.state.approvals.get(second.id).status)
        assertEquals('failed', running.state.approvals.get(hostile.id).status)
        assertEquals(1, cliCalls.count { it[0] == 'service' })
        assertFalse(cliCalls.any { it[0] == 'state' && it.contains('--apply') })
        assertEquals(403, http('POST', '/approvals', ['Content-Type': 'application/json'], '{}').code)
        assertEquals(400, http('POST', '/approvals', ['Content-Type': 'application/json', 'X-Ai-Worklog': '1'], '{"ticket_key":"../x"}').code)
        post('/approvals/reject', [ids: [second.id]])
        assertEquals('rejected', running.state.approvals.get(second.id).status)
    }

    void testContinueUsesTheLockAndRecordsTheSession() {
        Fixtures.writeState(workspace, 'KD-1')
        startServer()
        Map response = post('/tickets/KD-1/continue', [tool: 'claude'])
        assertTrue(response.body, response.body.contains('Started in background'))
        assertEquals(['claude', '--bg', '-n', 'KD-1'], launched[0].take(4))
        List<String> record = cliCalls.find { it[0..2] == ['state', 'set', 'KD-1'] && it.contains('sessions') }
        assertNotNull(record)
        assertTrue(record.last() == '--apply' && record[record.indexOf('--value') + 1].contains('11111111-2222-3333-4444-555555555555'))
        TicketLock held = TicketLock.acquire(config.locksDir(), 'KD-1', 'cursor')
        try {
            Map busy = post('/tickets/KD-1/continue', [tool: 'claude'])
            assertTrue(busy.body, busy.body.contains('Wait.'))
            assertEquals(1, launched.size())
        } finally {
            held.close()
        }
        assertTrue(post('/tickets/KD-404/continue').body.contains('Unknown ticket'))
    }

    void testStartNextClaimsQueuedTicketLaunchesItAndEmptiesTheQueue() {
        Fixtures.writeState(workspace, 'KD-1')
        Fixtures.writeState(workspace, 'KD-2')
        startServer()
        running.actions.queue.enqueue('KD-1', 1, 2)
        running.actions.queue.enqueue('KD-2', 1, 5)
        Map first = post('/queue/next')
        assertTrue(first.body, first.body.contains('KD-2: Started in background'))
        assertEquals('KD-2', launched[0][3])
        assertEquals(['KD-1'], running.actions.queue.list()*.ticket_key)
        assertTrue(post('/queue/next').body.contains('KD-1: Started'))
        Map empty = post('/queue/next')
        assertTrue(empty.body, empty.body.contains('The queue is empty'))
        assertEquals(2, launched.size())
    }

    void testStartNextRespectsTheWorkerLimitAndHeldTickets() {
        Fixtures.writeState(workspace, 'KD-1')
        config.maxWorkers = 1
        startServer()
        running.actions.queue.enqueue('KD-1')
        TicketLock held = TicketLock.acquire(config.locksDir(), 'KD-1', 'cursor')
        try {
            assertTrue(post('/queue/next').body.contains('empty or every queued ticket is held'))
            running.state.reload('KD-1')
            assertTrue(post('/queue/next').body.contains('Worker limit reached (1 running)'))
        } finally {
            held.close()
        }
        assertTrue(launched.isEmpty())
    }

    void testAskWritesQuestionnaireAndMarksDecisionWaiting() {
        Fixtures.writeState(workspace, 'KD-1', [decisions: [Fixtures.decision('D1', [proposed_answer: 'Use A'])]])
        startServer { List<String> args ->
            if (args[0..2] == ['state', 'set', 'KD-1'] && args[4] == 'decisions') {
                File file = new File(workspace, '.ai-worklog/state/KD-1.json')
                Map state = (Map) Json.read(file)
                state.decisions = Json.parse(args[6])
                Json.write(file, state)
                return [rc: 0, out: 'Saved', err: '']
            }
            null
        }
        String page = http('GET', '/').body
        assertTrue(page.contains('Prepare questionnaire'))
        Map response = post('/decisions/KD-1/D1/ask', [person: 'Jane Doe'])
        assertTrue(response.body, response.body.contains('waiting on Jane Doe'))
        File file = new File(workspace, 'worklog/questionnaires/KD-1_D1.md')
        assertTrue(file.isFile())
        assertTrue(file.text.contains('# Questionnaire for Jane Doe: KD-1 D1'))
        assertTrue(file.text.contains('Question: Question D1'))
        assertTrue(file.text.contains('Proposed answer: Use A'))
        assertEquals('Jane Doe', ((Map) Json.read(new File(workspace, '.ai-worklog/state/KD-1.json'))).decisions[0].waiting_on)
        assertTrue(waitFor(3000) { http('GET', '/').body.contains('waiting on Jane Doe') })
        assertTrue(post('/decisions/KD-1/D1/ask', [person: '  ']).body.contains('A person'))
        assertTrue(post('/decisions/KD-1/D9/ask', [person: 'X']).body.contains('is not open'))
    }

    void testArchiveGoesThroughTheInboxAndMovesTheWorklog() {
        Fixtures.writeState(workspace, 'KD-1', [lifecycle: 'queued'])
        Fixtures.writeWorklog(workspace, 'KD-1', '[x] a', 'DONE')
        startServer()
        assertTrue(http('GET', '/').body.contains('Queue archive'))
        Map request = post('/tickets/KD-1/archive-request')
        assertTrue(request.body, request.body.contains('waiting in the approval inbox'))
        assertTrue(new File(workspace, 'worklog/2026-10-30_KD-1.log').isFile())
        assertTrue(post('/tickets/KD-1/archive-request').body.contains('already waiting'))
        Map item = running.state.approvals.pending()[0]
        assertEquals('local', item.system)
        assertEquals('archive', item.operation)
        Map approved = post('/approvals/approve', [ids: [item.id]])
        assertTrue(approved.body, approved.body.contains('Approved 1 of 1'))
        assertFalse(new File(workspace, 'worklog/2026-10-30_KD-1.log').exists())
        assertTrue(new File(workspace, 'worklog/done/2026-10-30_KD-1.log').isFile())
        assertNotNull(cliCalls.find { it.contains('lifecycle') && it.contains('"archived"') })
        assertNotNull(cliCalls.find { it.contains('closeout.worklog_archived') })
        assertEquals('done', running.state.approvals.get(item.id).status)
        assertTrue(post('/tickets/KD-404/archive-request').body.contains('Unknown ticket'))
        assertEquals(400, http('POST', '/approvals', ['Content-Type': 'application/json', 'X-Ai-Worklog': '1'],
            '{"ticket_key":"KD-1","system":"local","operation":"archive","command":[]}').code)
    }

    void testWorktreeButtonUsesTheRepositoriesOfTheState() {
        Fixtures.writeState(workspace, 'KD-1', [repositories: ['repo-a', 'repo-b']])
        Fixtures.writeState(workspace, 'KD-2')
        List<List<String>> gitCalls = []
        Worktrees fake = new Worktrees(config, { List<String> command -> gitCalls << command; [rc: 0, out: ''] })
        running = DashboardMain.start(config, { List<String> c -> [rc: 0, out: '{}', err: ''] }, null, false, fake)
        port = running.server.app.port()
        assertTrue(post('/tickets/KD-2/worktrees').body.contains('lists no repositories'))
        assertTrue(post('/tickets/KD-404/worktrees').body.contains('Unknown ticket'))
        Map response = post('/tickets/KD-1/worktrees')
        assertTrue(response.body, response.body.contains('Repository not found: repos/repo-a'))
        assertTrue(gitCalls.isEmpty())
    }

    void testPageNeverShowsCredentialLikeStateFields() {
        Fixtures.writeState(workspace, 'KD-1', [jira_token: 'SECRET-TOKEN-123', password: 'hunter2',
                                                 jira: [priority: 'High', token: 'SECRET-TOKEN-456']])
        startServer()
        String page = http('GET', '/').body
        assertFalse(page.contains('SECRET-TOKEN'))
        assertFalse(page.contains('hunter2'))
    }

    void testResponseTimeP95StaysUnderFiftyMillisecondsWithTenLanes() {
        (1..10).each { int n ->
            Fixtures.writeState(workspace, "KD-${n}", [decisions: [Fixtures.decision('D1')], next_action: "Step ${n}"])
            Fixtures.writeWorklog(workspace, "KD-${n}", '[x] a\n[ ] b\n[~] c')
        }
        startServer()
        200.times { http('GET', '/') }
        List<Long> times = []
        1000.times {
            long start = System.nanoTime()
            Map r = http('GET', it % 4 == 0 ? '/healthz' : '/')
            times << (System.nanoTime() - start)
            assertEquals(200, r.code)
        }
        times.sort()
        double p95 = times[(int) (times.size() * 0.95)] / 1_000_000d
        assertTrue("p95 ${p95} ms", p95 < 50d)
    }
}
