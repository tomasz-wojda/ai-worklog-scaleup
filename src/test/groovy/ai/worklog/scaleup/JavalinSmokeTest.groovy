package ai.worklog.scaleup

import groovy.test.GroovyTestCase
import io.javalin.Javalin

class JavalinSmokeTest extends GroovyTestCase {
    void testServerAnswersOnLoopbackAndStreamsSse() {
        Javalin app = Javalin.create { config ->
            config.showJavalinBanner = false
        }
        app.get('/ping') { ctx -> ctx.result('pong') }
        app.sse('/events') { client ->
            client.keepAlive()
            client.sendEvent('hello', 'world')
        }
        app.start('127.0.0.1', 0)
        try {
            int port = app.port()
            assertEquals('pong', new URL("http://127.0.0.1:${port}/ping").text)
            HttpURLConnection connection = (HttpURLConnection) new URL("http://127.0.0.1:${port}/events").openConnection()
            connection.readTimeout = 3000
            connection.setRequestProperty('Accept', 'text/event-stream')
            List<String> lines = []
            connection.inputStream.withReader('UTF-8') { reader ->
                while (lines.size() < 2) {
                    String line = reader.readLine()
                    if (line == null) {
                        break
                    }
                    lines << line
                }
            }
            assertTrue(lines.toString(), lines.contains('event: hello'))
            assertTrue(lines.toString(), lines.contains('data: world'))
        } finally {
            app.stop()
        }
    }
}
