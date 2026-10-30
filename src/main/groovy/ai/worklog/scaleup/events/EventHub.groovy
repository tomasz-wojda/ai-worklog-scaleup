package ai.worklog.scaleup.events

import io.javalin.http.sse.SseClient
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.ScheduledExecutorService
import java.util.concurrent.TimeUnit

class EventHub {
    private final CopyOnWriteArrayList<SseClient> clients = new CopyOnWriteArrayList<>()
    private final ScheduledExecutorService heartbeat = Executors.newSingleThreadScheduledExecutor { Runnable r ->
        Thread thread = new Thread(r, 'sse-heartbeat')
        thread.daemon = true
        thread
    }

    EventHub() {
        heartbeat.scheduleAtFixedRate({ sendComment('hb') }, 15, 15, TimeUnit.SECONDS)
    }

    void register(SseClient client) {
        clients.add(client)
        client.onClose { clients.remove(client) }
    }

    int size() {
        clients.size()
    }

    void broadcast(String name, String html) {
        String single = html.replaceAll(/\r?\n/, ' ')
        clients.each { SseClient client ->
            try {
                client.sendEvent(name, single)
            } catch (Exception ignored) {
                clients.remove(client)
            }
        }
    }

    private void sendComment(String text) {
        clients.each { SseClient client ->
            try {
                client.sendComment(text)
            } catch (Exception ignored) {
                clients.remove(client)
            }
        }
    }

    void shutdown() {
        heartbeat.shutdownNow()
    }
}
