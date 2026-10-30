package ai.worklog.scaleup.model

import ai.worklog.scaleup.Config
import ai.worklog.scaleup.progress.ProgressCalculator
import ai.worklog.scaleup.progress.WorklogSections
import ai.worklog.scaleup.ste.SteChecker
import java.time.Instant

class TicketReader {
    static final Map<String, String> MODE_TO_PHASE = [
        research: 'research', innovate: 'innovate', plan: 'plan', execute: 'execute'
    ]
    static final java.util.regex.Pattern KEY_PATTERN = ~/[A-Za-z0-9][A-Za-z0-9._-]{0,127}/

    final Config config

    TicketReader(Config config) {
        this.config = config
    }

    Map read(String key) {
        File stateFile = new File(config.stateDir(), "${key}.json")
        Object loaded = Json.read(stateFile, null)
        Map state = loaded instanceof Map ? (Map) loaded : null
        String stateError = null
        if (state != null) {
            Object version = state.containsKey('schema_version') ? state.schema_version : 1
            if (!(version in [1, 2])) {
                stateError = "Unsupported ticket state schema_version ${version}"
            }
        } else if (stateFile.isFile()) {
            stateError = 'State file cannot be read as JSON'
        }
        state = state ?: [:]
        File worklog = findWorklog(key)
        boolean archived = findArchived(key) != null && worklog == null
        String worklogText = worklog ? worklog.getText('UTF-8') : ''
        Map<String, List<String>> sections = worklogText ? WorklogSections.split(worklogText) : [:]
        String statusLine = WorklogSections.currentStatus(sections)
        Map checklist = WorklogSections.checklist(sections['PROPOSED ACTIONS'] ?: [])

        List<Map> decisions = ((state.decisions instanceof List ? state.decisions : []) as List<Map>)
            .findAll { it instanceof Map && it.status == 'open' }
            .collect { Map d -> decisionView(key, d, state) }
        List<Map> blockers = ((state.blockers instanceof List ? state.blockers : []) as List<Map>)
            .withIndex()
            .findAll { Object b, int i -> b instanceof Map && b.status == 'active' }
            .collect { Map b, int i -> blockerView(key, b, i, state) }

        String lifecycle = lifecycleOf(state, statusLine, archived, decisions, blockers)
        String phase = phaseOf(state, lifecycle)
        List<String> unknown = unknownChecks(state)
        Map progress = ProgressCalculator.calculate(phase, (double) checklist.fraction, unknown)
        String text = [state.summary, state.next_action].findAll { it }.join('. ')
        Map ste = state.summary_ste instanceof Map && state.summary_ste.ste_percent != null ?
            (Map) state.summary_ste : steView(text)

        [
            key: key,
            summary: (state.summary ?: '').toString(),
            lifecycle: lifecycle,
            phase: phase,
            governance_mode: (state.governance_mode ?: '').toString(),
            progress: progress,
            checklist: checklist,
            next_action: (state.next_action ?: '').toString(),
            decisions: decisions,
            blockers: blockers,
            jira: state.jira instanceof Map ? state.jira : [:],
            sessions: state.sessions instanceof List ? state.sessions : [],
            repositories: state.repositories instanceof List ? state.repositories : [],
            lock: state.lock,
            ste: ste,
            status_line: statusLine,
            worklog: worklog?.name,
            has_state: stateFile.isFile(),
            state_error: stateError,
            updated_at: (state.updated_at ?: '').toString(),
            state_mtime: stateFile.isFile() ? stateFile.lastModified() : 0L
        ]
    }

    List<String> keys() {
        File dir = config.stateDir()
        if (!dir.isDirectory()) {
            return []
        }
        dir.listFiles()
            .findAll { it.isFile() && it.name.endsWith('.json') }
            .collect { it.name.substring(0, it.name.length() - 5) }
            .findAll { KEY_PATTERN.matcher(it).matches() }
            .sort()
    }

    File findWorklog(String key) {
        File dir = config.worklogDir()
        if (!dir.isDirectory()) {
            return null
        }
        List<File> matches = dir.listFiles().findAll {
            it.isFile() && it.name.endsWith('.log') && matchesKey(it.name, key) &&
                !it.name.endsWith('_raw.log') && !it.name.endsWith('_jira.log')
        }
        matches ? matches.sort { it.lastModified() }.last() : null
    }

    File findArchived(String key) {
        File dir = config.doneDir()
        if (!dir.isDirectory()) {
            return null
        }
        dir.listFiles().find { it.isFile() && matchesKey(it.name, key) }
    }

    static boolean matchesKey(String fileName, String key) {
        fileName ==~ /\d{4}-\d{2}-\d{2}_${java.util.regex.Pattern.quote(key)}(?:_.*)?\.log/
    }

    static String lifecycleOf(Map state, String statusLine, boolean archived,
                              List<Map> decisions, List<Map> blockers) {
        String explicit = state.lifecycle?.toString()
        if (explicit && explicit != 'queued' && explicit != 'active') {
            return explicit
        }
        if (archived) {
            return 'archived'
        }
        String upper = statusLine.toUpperCase()
        if (upper.startsWith('DONE') || upper.contains('DEPLOYED ON PROD')) {
            return 'done'
        }
        if (upper.startsWith('PARKED') || upper.startsWith('ZAWIESZONE') || upper.contains('ZAWIESZONE')) {
            return 'parked'
        }
        if (decisions || blockers) {
            return 'waiting_decision'
        }
        explicit ?: 'active'
    }

    static String phaseOf(Map state, String lifecycle) {
        String explicit = state.phase?.toString()
        if (explicit && ProgressCalculator.WEIGHTS.containsKey(explicit)) {
            return explicit
        }
        Map closeout = state.closeout instanceof Map ? (Map) state.closeout : [:]
        if (lifecycle in ['done', 'archived'] || closeout.tempo_logged == true) {
            return 'closeout'
        }
        String verification = ((state.verification instanceof Map ? state.verification : [:]).state ?: '').toString()
        String implementation = ((state.implementation instanceof Map ? state.implementation : [:]).state ?: '').toString()
        if (implementation == 'complete' && verification in ['partial', 'complete', 'failed']) {
            return 'verify'
        }
        MODE_TO_PHASE[(state.governance_mode ?: '').toString()] ?: 'intake'
    }

    static List<String> unknownChecks(Map state) {
        Map verification = state.verification instanceof Map ? (Map) state.verification : [:]
        List<String> unknown = []
        String stateName = (verification.state ?: '').toString()
        if (stateName in ['partial', 'failed']) {
            unknown << "verification ${stateName}"
        }
        (verification.checks instanceof List ? verification.checks : []).each { check ->
            if (check instanceof Map && check.passed == null) {
                unknown << "check ${check.name ?: '?'} unknown"
            }
        }
        unknown
    }

    static Map steView(String text) {
        Map result = SteChecker.check(text)
        [text: text, ste_percent: result.ste_percent, remaining: result.remaining]
    }

    private static Map decisionView(String key, Map d, Map state) {
        String asked = (d.asked_at ?: state.created_at ?: state.updated_at ?: '').toString()
        [
            ticket: key,
            id: (d.id ?: '').toString(),
            kind: 'decision',
            question: (d.description ?: '').toString(),
            owner: (d.owner ?: '').toString(),
            asked_at: asked,
            stops: d.stops instanceof List ? ((List) d.stops).size() : 1,
            proposed_answer: (d.proposed_answer ?: '').toString(),
            evidence_refs: d.evidence_refs instanceof List ? d.evidence_refs : [],
            waiting_on: d.waiting_on,
            priority: ((state.jira instanceof Map ? state.jira : [:]).priority ?: '').toString(),
            age_seconds: ageSeconds(asked)
        ]
    }

    private static Map blockerView(String key, Map b, int index, Map state) {
        String since = (b.since ?: state.updated_at ?: '').toString()
        [
            ticket: key,
            id: "B${index}",
            index: index,
            kind: 'blocker',
            question: (b.description ?: '').toString(),
            owner: (b.owner ?: '').toString(),
            asked_at: since,
            stops: 1,
            proposed_answer: '',
            evidence_refs: [],
            waiting_on: null,
            priority: ((state.jira instanceof Map ? state.jira : [:]).priority ?: '').toString(),
            age_seconds: ageSeconds(since)
        ]
    }

    static long ageSeconds(String iso) {
        if (!iso) {
            return 0L
        }
        try {
            return Math.max(0L, Instant.now().epochSecond - Instant.parse(iso).epochSecond)
        } catch (Exception ignored) {
            return 0L
        }
    }
}
