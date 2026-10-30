package ai.worklog.scaleup.ste

import groovy.json.JsonOutput

class SteMain {
    static String render(String text) {
        Map result = SteChecker.check(text)
        JsonOutput.toJson([
            text: text.trim(),
            ste_percent: result.ste_percent,
            remaining: result.remaining
        ])
    }

    static void main(String[] args) {
        String text = args ? args.join(' ') : System.in.getText('UTF-8')
        println render(text)
    }
}
