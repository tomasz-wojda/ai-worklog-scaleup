package ai.worklog.scaleup.lock

import ai.worklog.scaleup.model.Json
import java.sql.Connection
import java.sql.DriverManager
import java.time.Instant
import org.sqlite.SQLiteConfig

class TicketLock implements Closeable {
    static final long HEARTBEAT_MILLIS = 10_000L

    final String ticketKey
    final String holder
    private final File leaseFile
    private final Connection connection
    private final Thread heartbeat
    private volatile boolean closed
    private final String acquiredAt

    private TicketLock(String ticketKey, String holder, File leaseFile, Connection connection) {
        this.ticketKey = ticketKey
        this.holder = holder
        this.leaseFile = leaseFile
        this.connection = connection
        this.acquiredAt = Instant.now().toString()
        writeLease()
        heartbeat = Thread.startDaemon("lock-heartbeat-${ticketKey}") {
            while (!closed) {
                try {
                    Thread.sleep(HEARTBEAT_MILLIS)
                } catch (InterruptedException ignored) {
                    return
                }
                if (!closed) {
                    writeLease()
                }
            }
        }
    }

    static TicketLock acquire(File locksDir, String ticketKey, String holder) throws LockBusyException {
        if (!(ticketKey ==~ /[A-Za-z0-9][A-Za-z0-9._-]{0,127}/)) {
            throw new IllegalArgumentException("Invalid ticket key: ${ticketKey}")
        }
        locksDir.mkdirs()
        File dbFile = new File(locksDir, "${ticketKey}.sqlite")
        File leaseFile = new File(locksDir, "${ticketKey}.lease.json")
        SQLiteConfig config = new SQLiteConfig()
        config.setBusyTimeout(0)
        config.setTransactionMode(SQLiteConfig.TransactionMode.EXCLUSIVE)
        Connection connection = DriverManager.getConnection("jdbc:sqlite:${dbFile.path}", config.toProperties())
        try {
            connection.autoCommit = false
            connection.createStatement().withCloseable { it.execute('CREATE TABLE IF NOT EXISTS lease (holder TEXT)') }
        } catch (java.sql.SQLException error) {
            connection.close()
            String message = (error.message ?: '').toLowerCase()
            if (message.contains('locked') || message.contains('busy')) {
                Object lease = Json.read(leaseFile, [:])
                throw new LockBusyException(ticketKey, lease instanceof Map ? (Map) lease : [:])
            }
            throw error
        }
        new TicketLock(ticketKey, holder, leaseFile, connection)
    }

    static Map readLease(File locksDir, String ticketKey) {
        Object lease = Json.read(new File(locksDir, "${ticketKey}.lease.json"), [:])
        lease instanceof Map ? (Map) lease : [:]
    }

    private void writeLease() {
        Json.write(leaseFile, [
            holder: holder,
            pid: ProcessHandle.current().pid(),
            host: InetHostName.name(),
            acquired_at: acquiredAt,
            heartbeat_at: Instant.now().toString()
        ])
    }

    @Override
    void close() {
        if (closed) {
            return
        }
        closed = true
        heartbeat.interrupt()
        leaseFile.delete()
        try {
            connection.rollback()
        } catch (Exception ignored) {
        }
        connection.close()
    }

    static class InetHostName {
        static String name() {
            try {
                return java.net.InetAddress.localHost.hostName
            } catch (Exception ignored) {
                return 'localhost'
            }
        }
    }
}
