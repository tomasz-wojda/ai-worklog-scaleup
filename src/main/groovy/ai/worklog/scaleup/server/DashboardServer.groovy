package ai.worklog.scaleup.server

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.events.EventHub
import ai.worklog.scaleup.model.DashboardState
import ai.worklog.scaleup.model.Json
import ai.worklog.scaleup.views.Views
import io.javalin.Javalin
import io.javalin.http.Context
import io.javalin.http.HttpStatus
import io.javalin.http.staticfiles.Location

class DashboardServer {
    final Config config
    final DashboardState state
    final EventHub hub
    final Actions actions
    Javalin app

    DashboardServer(Config config, DashboardState state, EventHub hub, Actions actions) {
        this.config = config
        this.state = state
        this.hub = hub
        this.actions = actions
    }

    static Map<String, String> securityHeaders() {
        [
            'Content-Security-Policy': Views.CSP,
            'X-Content-Type-Options': 'nosniff',
            'Referrer-Policy': 'no-referrer'
        ]
    }

    Javalin start(int port) {
        app = Javalin.create { c ->
            c.showJavalinBanner = false
            c.useVirtualThreads = true
            c.jetty.defaultHost = '127.0.0.1'
            c.staticFiles.add { sf ->
                sf.hostedPath = '/'
                sf.directory = '/public'
                sf.location = Location.CLASSPATH
                sf.headers = securityHeaders() + ['Cache-Control': 'no-cache']
            }
        }
        app.before { Context ctx ->
            securityHeaders().each { name, value -> ctx.header(name, value) }
            ctx.header('Cache-Control', 'no-store')
            if (!hostOk(ctx)) {
                ctx.status(HttpStatus.MISDIRECTED_REQUEST).result('Misdirected request')
                ctx.skipRemainingHandlers()
                return
            }
            if (ctx.method().name() == 'POST' && !sameOriginOk(ctx)) {
                ctx.status(HttpStatus.FORBIDDEN).result('Forbidden')
                ctx.skipRemainingHandlers()
            }
        }
        app.get('/') { ctx -> ctx.contentType('text/html; charset=utf-8').result(Views.page(state.snapshot())) }
        app.get('/healthz') { ctx ->
            Map counts = state.snapshot().counts as Map
            jsonResult(ctx, [
                status: 'ok', uptime_s: (System.currentTimeMillis() - state.startedAt).intdiv(1000),
                tickets: counts.tickets, lanes: counts.lanes, clients: hub.size(),
                last_jira_refresh: state.lists.tier1.fetched_at
            ])
        }
        app.sse('/events') { client ->
            client.keepAlive()
            hub.register(client)
        }
        app.post('/events') { ctx ->
            if (!loopback(ctx) || ctx.header('X-Ai-Worklog') != '1') {
                ctx.status(HttpStatus.FORBIDDEN).result('Forbidden')
                return
            }
            Object body = Json.parse(ctx.body(), [:])
            String key = body instanceof Map ? (body.ticket_key ?: '').toString() : ''
            if (key ==~ /[A-Za-z0-9][A-Za-z0-9._-]{0,127}/) {
                actions.ticketChanged(key)
            } else {
                actions.broadcastAll()
            }
            ctx.status(HttpStatus.NO_CONTENT)
        }
        app.post('/approvals') { ctx ->
            if (!loopback(ctx) || ctx.header('X-Ai-Worklog') != '1') {
                ctx.status(HttpStatus.FORBIDDEN).result('Forbidden')
                return
            }
            Object body = Json.parse(ctx.body(), [:])
            try {
                ctx.status(HttpStatus.CREATED)
                jsonResult(ctx, actions.createApproval(body instanceof Map ? (Map) body : [:]))
            } catch (IllegalArgumentException error) {
                ctx.status(HttpStatus.BAD_REQUEST).result(error.message)
            }
        }
        app.post('/tickets/{key}/pickup') { ctx -> fragment(ctx, actions.pickUp(ctx.pathParam('key'))) }
        app.post('/tickets/{key}/continue') { ctx ->
            fragment(ctx, actions.continueTicket(ctx.pathParam('key'), ctx.formParam('tool')))
        }
        app.post('/decisions/{key}/{id}/answer') { ctx ->
            fragment(ctx, actions.answer(ctx.pathParam('key'), ctx.pathParam('id'),
                ctx.formParam('answer') ?: '', ctx.formParam('accept') == '1'))
        }
        app.post('/tickets/{key}/worktrees') { ctx -> fragment(ctx, actions.prepareWorktrees(ctx.pathParam('key'))) }
        app.post('/tickets/{key}/archive-request') { ctx -> fragment(ctx, actions.requestArchive(ctx.pathParam('key'))) }
        app.post('/decisions/{key}/{id}/ask') { ctx ->
            fragment(ctx, actions.ask(ctx.pathParam('key'), ctx.pathParam('id'), ctx.formParam('person') ?: ''))
        }
        app.post('/queue/next') { ctx -> fragment(ctx, actions.startNext()) }
        app.post('/approvals/approve') { ctx -> fragment(ctx, actions.approve(ctx.formParams('ids'))) }
        app.post('/approvals/reject') { ctx -> fragment(ctx, actions.reject(ctx.formParams('ids'))) }
        app.start('127.0.0.1', port)
        app
    }

    private static void jsonResult(Context ctx, Object value) {
        ctx.contentType('application/json').result(groovy.json.JsonOutput.toJson(value))
    }

    private static void fragment(Context ctx, String html) {
        ctx.contentType('text/html; charset=utf-8').result(html)
    }

    static boolean loopback(Context ctx) {
        String remote = ctx.req().remoteAddr
        remote in ['127.0.0.1', '0:0:0:0:0:0:0:1', '::1']
    }

    boolean hostOk(Context ctx) {
        int port = app?.port() ?: config.port
        ctx.header('Host') in ["127.0.0.1:${port}".toString(), "localhost:${port}".toString()]
    }

    boolean sameOriginOk(Context ctx) {
        if (!loopback(ctx)) {
            return false
        }
        String origin = ctx.header('Origin')
        int port = app?.port() ?: config.port
        if (origin) {
            return origin in ["http://127.0.0.1:${port}".toString(), "http://localhost:${port}".toString()]
        }
        ctx.header('X-Ai-Worklog') == '1'
    }

    void stop() {
        app?.stop()
    }
}
