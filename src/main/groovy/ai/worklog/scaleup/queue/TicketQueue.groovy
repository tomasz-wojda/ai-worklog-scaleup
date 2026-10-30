package ai.worklog.scaleup.queue

import ai.worklog.scaleup.lock.LockBusyException
import ai.worklog.scaleup.lock.TicketLock
import groovy.sql.Sql
import java.time.Instant

class TicketQueue {
    final File dbFile
    final File locksDir

    TicketQueue(File dbFile, File locksDir) {
        this.dbFile = dbFile
        this.locksDir = locksDir
        withSql { Sql sql ->
            sql.execute('''CREATE TABLE IF NOT EXISTS queue (
                ticket_key TEXT PRIMARY KEY, tier INTEGER, priority INTEGER,
                enqueued_at TEXT, claimed_by TEXT, claimed_at TEXT)''')
        }
    }

    private Object withSql(Closure closure) {
        dbFile.parentFile?.mkdirs()
        Sql sql = Sql.newInstance("jdbc:sqlite:${dbFile.path}", 'org.sqlite.JDBC')
        try {
            sql.execute('PRAGMA busy_timeout = 2000')
            return closure.call(sql)
        } finally {
            sql.close()
        }
    }

    void enqueue(String ticketKey, int tier = 1, int priority = 3) {
        withSql { Sql sql ->
            sql.execute('INSERT OR IGNORE INTO queue (ticket_key, tier, priority, enqueued_at) VALUES (?, ?, ?, ?)',
                [ticketKey, tier, priority, Instant.now().toString()])
        }
    }

    Map claim(String holder) {
        List<String> candidates = (List<String>) withSql { Sql sql ->
            sql.rows('SELECT ticket_key FROM queue WHERE claimed_by IS NULL ORDER BY priority DESC, enqueued_at')
                .collect { it.ticket_key.toString() }
        }
        for (String key : candidates) {
            try {
                TicketLock lock = TicketLock.acquire(locksDir, key, holder)
                withSql { Sql sql ->
                    sql.execute('UPDATE queue SET claimed_by = ?, claimed_at = ? WHERE ticket_key = ?',
                        [holder, Instant.now().toString(), key])
                }
                return [ticket_key: key, lock: lock]
            } catch (LockBusyException ignored) {
            }
        }
        null
    }

    void release(String ticketKey) {
        withSql { Sql sql ->
            sql.execute('UPDATE queue SET claimed_by = NULL, claimed_at = NULL WHERE ticket_key = ?', [ticketKey])
        }
    }

    void remove(String ticketKey) {
        withSql { Sql sql -> sql.execute('DELETE FROM queue WHERE ticket_key = ?', [ticketKey]) }
    }

    List<Map> list() {
        (List<Map>) withSql { Sql sql ->
            sql.rows('SELECT * FROM queue ORDER BY priority DESC, enqueued_at').collect { new LinkedHashMap(it) }
        }
    }
}
