package ai.worklog.scaleup.server

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.events.EventHub
import ai.worklog.scaleup.events.MtimePoller
import ai.worklog.scaleup.jira.CliRunner
import ai.worklog.scaleup.jira.Intake
import ai.worklog.scaleup.jira.TicketLists
import ai.worklog.scaleup.launch.Launchers
import ai.worklog.scaleup.launch.Worktrees
import ai.worklog.scaleup.model.ApprovalStore
import ai.worklog.scaleup.model.DashboardState
import ai.worklog.scaleup.model.Json
import ai.worklog.scaleup.queue.TicketQueue
import java.time.Instant
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

class DashboardMain {
    static void main(String[] args) {
        Map options = parse(args.toList())
        Config config = new Config(new File((options.workspace ?: System.getenv('AI_WORKLOG_WORKSPACE') ?: '.') as String))
        config.port = (options.port ?: Config.DEFAULT_PORT) as int
        File existing = config.dashboardFile()
        if (existing.isFile()) {
            Object info = Json.read(existing, [:])
            if (info instanceof Map && info.pid && ProcessHandle.of(info.pid as long).map { it.isAlive() }.orElse(false)) {
                println "Dashboard already running: http://127.0.0.1:${info.port} (pid ${info.pid})"
                System.exit(1)
            }
        }
        Running running = start(config)
        Json.write(config.dashboardFile(), [
            pid: ProcessHandle.current().pid(), port: running.server.app.port(), started_at: Instant.now().toString()
        ])
        Runtime.runtime.addShutdownHook(new Thread({ running.stop(); config.dashboardFile().delete() }))
        String url = "http://127.0.0.1:${running.server.app.port()}"
        println "Dashboard: ${url}"
        if (!options.no_open) {
            try {
                new ProcessBuilder('open', url).start()
            } catch (IOException ignored) {
            }
        }
        Thread.currentThread().join()
    }

    static Running start(Config config, Closure<Map> cliExecutor = null, Launchers launchers = null,
                         boolean refreshLists = true, Worktrees worktrees = null) {
        CliRunner cli = new CliRunner(config, cliExecutor)
        TicketQueue queue = new TicketQueue(config.queueFile(), config.locksDir())
        TicketLists lists = new TicketLists(config, cli)
        DashboardState state = new DashboardState(config, new ApprovalStore(config.approvalsDir()), lists)
        state.reloadAll()
        EventHub hub = new EventHub()
        Intake intake = new Intake(config, cli, queue)
        Actions actions = new Actions(config, state, hub, cli, intake, launchers ?: new Launchers(config), queue, worktrees)
        DashboardServer server = new DashboardServer(config, state, hub, actions)
        server.start(config.port)
        MtimePoller poller = new MtimePoller(config,
            { Set<String> keys -> keys.each { state.reload(it) }; actions.broadcastAll() },
            { actions.broadcastAll() })
        poller.start()
        def scheduler = Executors.newSingleThreadScheduledExecutor { Runnable r ->
            Thread thread = new Thread(r, 'tier-refresh')
            thread.daemon = true
            thread
        }
        if (refreshLists) scheduler.scheduleWithFixedDelay({
            try {
                lists.refresh(state.knownKeys())
                actions.broadcastAll()
            } catch (Exception ignored) {
            }
        }, 1, config.tierRefreshSeconds, TimeUnit.SECONDS)
        new Running(server: server, poller: poller, hub: hub, actions: actions, scheduler: scheduler, state: state, lists: lists)
    }

    static Map parse(List<String> args) {
        Map options = [:]
        for (int i = 0; i < args.size(); i++) {
            switch (args[i]) {
                case '--workspace': options.workspace = args[++i]; break
                case '--port': options.port = args[++i]; break
                case '--no-open': options.no_open = true; break
                default: throw new IllegalArgumentException("Unknown option: ${args[i]}")
            }
        }
        options
    }

    static class Running {
        DashboardServer server
        MtimePoller poller
        EventHub hub
        Actions actions
        DashboardState state
        TicketLists lists
        java.util.concurrent.ScheduledExecutorService scheduler

        void stop() {
            poller.stop()
            scheduler.shutdownNow()
            actions.shutdown()
            hub.shutdown()
            server.stop()
        }
    }
}
