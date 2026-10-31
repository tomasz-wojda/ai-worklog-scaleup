package ai.worklog.scaleup.lock

import groovy.json.JsonOutput

class LockMain {
    static final String MAIN_CLASS = 'ai.worklog.scaleup.lock.LockMain'
    static final long READY_TIMEOUT_MILLIS = 15_000L
    static final long RELEASE_TIMEOUT_MILLIS = 5_000L
    static final long DEFAULT_TTL_SECONDS = 43_200L
    static final int EXIT_OK = 0
    static final int EXIT_FAILED = 1
    static final int EXIT_USAGE = 2
    static final int EXIT_BUSY = 3
    static final int EXIT_NOT_OURS = 4

    static final String USAGE = '''Usage: ticket-lock <command> [options]
  acquire <KEY> --holder <name> [--watch-pid <pid>] [--ttl-seconds <n>]
  release <KEY>
  status <KEY>
  status --all
Options: --workspace <dir> (default: AI_WORKLOG_WORKSPACE, MEMORY_WORKSPACE_ROOT, then the current directory)
acquire exits 0 when locked, 3 when the ticket is held. release exits 4 when the lock is not held by ticket-lock.'''

    static void main(String[] args) {
        System.exit(run(args as List<String>, System.out, System.err))
    }

    static int run(List<String> args, PrintStream out, PrintStream err) {
        Map options = parse(args)
        if (options.error) {
            err.println(options.error)
            err.println(USAGE)
            return EXIT_USAGE
        }
        File locksDir = new File(workspace(options), '.ai-worklog/locks')
        switch (options.command) {
            case 'acquire': return acquire(options, locksDir, out, err)
            case 'hold': return hold(options, locksDir, out)
            case 'release': return release(options, locksDir, out, err)
            case 'status': return status(options, locksDir, out)
            default:
                err.println(USAGE)
                return EXIT_USAGE
        }
    }

    static Map parse(List<String> args) {
        Map options = [command: args ? args[0] : null, holder: 'session', watchPid: 0L, ttlSeconds: DEFAULT_TTL_SECONDS, all: false]
        if (!(options.command in ['acquire', 'hold', 'release', 'status'])) {
            return options + [error: 'Unknown or missing command']
        }
        List<String> rest = args.drop(1)
        for (int i = 0; i < rest.size(); i++) {
            String arg = rest[i]
            try {
                switch (arg) {
                    case '--holder': options.holder = rest[++i]; break
                    case '--watch-pid': options.watchPid = rest[++i] as long; break
                    case '--ttl-seconds': options.ttlSeconds = rest[++i] as long; break
                    case '--workspace': options.workspace = rest[++i]; break
                    case '--all': options.all = true; break
                    default:
                        if (arg.startsWith('--') || options.key) {
                            return options + [error: "Unexpected argument: ${arg}"]
                        }
                        options.key = arg
                }
            } catch (IndexOutOfBoundsException | NumberFormatException ignored) {
                return options + [error: "Missing or invalid value for ${arg}"]
            }
        }
        boolean keyless = options.command == 'status' && options.all
        if (!keyless && !options.key) {
            return options + [error: 'A ticket key is required']
        }
        if (options.key && !(options.key ==~ /[A-Za-z0-9][A-Za-z0-9._-]{0,127}/)) {
            return options + [error: "Invalid ticket key: ${options.key}"]
        }
        if (!options.holder || (options.ttlSeconds as long) < 1L) {
            return options + [error: 'The holder must not be empty and the ttl must be at least 1 second']
        }
        options
    }

    private static File workspace(Map options) {
        new File((options.workspace ?: System.getenv('AI_WORKLOG_WORKSPACE') ?: System.getenv('MEMORY_WORKSPACE_ROOT') ?: '.') as String).canonicalFile
    }

    private static int acquire(Map options, File locksDir, PrintStream out, PrintStream err) {
        locksDir.mkdirs()
        String key = options.key
        File ready = File.createTempFile('.hold-', '.out', locksDir)
        try {
            List<String> command = detach() + holdCommand(options, workspace(options))
            new ProcessBuilder(command)
                .redirectOutput(ready)
                .redirectError(new File(locksDir, "${key}.hold.log"))
                .start()
            long deadline = System.currentTimeMillis() + READY_TIMEOUT_MILLIS
            while (System.currentTimeMillis() < deadline) {
                String line = ready.exists() ? ready.text.readLines().find { it.trim() } : null
                if (line?.startsWith('LOCKED')) {
                    out.println("Ticket ${key} locked by ${options.holder} (${line.substring('LOCKED'.length()).trim()}).")
                    return EXIT_OK
                }
                if (line?.startsWith('BUSY')) {
                    err.println(line.substring('BUSY'.length()).trim())
                    return EXIT_BUSY
                }
                Thread.sleep(50)
            }
            err.println("Ticket ${key}: the lock holder did not start within ${READY_TIMEOUT_MILLIS / 1000} s. See ${key}.hold.log in ${locksDir}.")
            return EXIT_FAILED
        } finally {
            ready.delete()
        }
    }

    private static int hold(Map options, File locksDir, PrintStream out) {
        TicketLock lock
        try {
            lock = TicketLock.acquire(locksDir, options.key as String, options.holder as String)
        } catch (LockBusyException busy) {
            out.println("BUSY ${busy.message}")
            out.flush()
            return EXIT_BUSY
        }
        Runtime.runtime.addShutdownHook(new Thread({ lock.close() } as Runnable))
        out.println("LOCKED pid ${ProcessHandle.current().pid()}")
        out.flush()
        long watched = options.watchPid as long
        long deadline = System.currentTimeMillis() + (options.ttlSeconds as long) * 1000L
        while (System.currentTimeMillis() < deadline) {
            if (watched > 0L && !ProcessHandle.of(watched).map { it.isAlive() }.orElse(false)) {
                break
            }
            Thread.sleep(500)
        }
        lock.close()
        EXIT_OK
    }

    private static int release(Map options, File locksDir, PrintStream out, PrintStream err) {
        String key = options.key
        Map lease = TicketLock.readLease(locksDir, key)
        if (lease.isEmpty()) {
            out.println("Ticket ${key} is not locked.")
            return EXIT_OK
        }
        Optional<ProcessHandle> handle = ProcessHandle.of(lease.pid as long)
        if (!handle.present || !handle.get().isAlive()) {
            new File(locksDir, "${key}.lease.json").delete()
            out.println("Ticket ${key}: removed a stale lease (pid ${lease.pid} is gone).")
            return EXIT_OK
        }
        String command = handle.get().info().commandLine().orElse('')
        if (!command.contains(MAIN_CLASS)) {
            err.println("Ticket ${key} is held by ${lease.holder} (pid ${lease.pid}), not by ticket-lock. Release it where it was taken.")
            return EXIT_NOT_OURS
        }
        handle.get().destroy()
        long deadline = System.currentTimeMillis() + RELEASE_TIMEOUT_MILLIS
        while (System.currentTimeMillis() < deadline) {
            if (!handle.get().isAlive() && TicketLock.readLease(locksDir, key).isEmpty()) {
                out.println("Ticket ${key} released.")
                return EXIT_OK
            }
            Thread.sleep(50)
        }
        err.println("Ticket ${key}: the holder (pid ${lease.pid}) did not stop within ${RELEASE_TIMEOUT_MILLIS / 1000} s.")
        EXIT_FAILED
    }

    private static int status(Map options, File locksDir, PrintStream out) {
        if (options.all) {
            List<Map> rows = []
            locksDir.listFiles({ File f -> f.name.endsWith('.lease.json') } as FileFilter)?.sort { it.name }?.each { File file ->
                rows << describe(file.name.replace('.lease.json', ''), locksDir)
            }
            out.println(JsonOutput.prettyPrint(JsonOutput.toJson(rows)))
            return EXIT_OK
        }
        Map row = describe(options.key as String, locksDir)
        out.println(JsonOutput.prettyPrint(JsonOutput.toJson(row)))
        row.held ? EXIT_OK : EXIT_FAILED
    }

    private static Map describe(String key, File locksDir) {
        Map lease = TicketLock.readLease(locksDir, key)
        boolean alive = !lease.isEmpty() && ProcessHandle.of(lease.pid as long).map { it.isAlive() }.orElse(false)
        [ticket: key, held: alive, stale: !lease.isEmpty() && !alive, lease: lease]
    }

    private static List<String> detach() {
        File perl = ['/usr/bin/perl', '/bin/perl'].collect { new File(it) }.find { it.canExecute() }
        perl ? [perl.path, '-MPOSIX', '-e', 'POSIX::setsid(); exec @ARGV'] : []
    }

    private static List<String> holdCommand(Map options, File workspace) {
        [new File(System.getProperty('java.home'), 'bin/java').path, '-XX:TieredStopAtLevel=1', '-XX:+UseSerialGC',
         '--enable-native-access=ALL-UNNAMED', '-cp', System.getProperty('java.class.path'), MAIN_CLASS,
         'hold', options.key as String, '--holder', options.holder as String, '--watch-pid', "${options.watchPid}".toString(),
         '--ttl-seconds', "${options.ttlSeconds}".toString(), '--workspace', workspace.path]
    }
}
