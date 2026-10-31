package ai.worklog.scaleup.views

import ai.worklog.scaleup.model.DecisionRanking

class Views {
    static final String CSP = "default-src 'self'; connect-src 'self'; img-src 'self' data:; " +
        "style-src 'self'; script-src 'self'; font-src 'self'; frame-ancestors 'none'; base-uri 'none'; form-action 'self'"

    static String esc(Object value) {
        if (value == null) {
            return ''
        }
        value.toString()
            .replace('&', '&amp;').replace('<', '&lt;').replace('>', '&gt;')
            .replace('"', '&quot;').replace("'", '&#39;')
    }

    static String clip(Object value, int max) {
        String text = (value ?: '').toString()
        text.length() > max ? text.substring(0, max - 1) + '…' : text
    }

    static String icon(String name) {
        "<i class=\"bi bi-${esc(name)}\" aria-hidden=\"true\"></i>"
    }

    static String page(Map snapshot) {
        """<!doctype html>
<html lang="en" data-theme="light">
<head>
<meta name="color-scheme" content="light">
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<meta name="htmx-config" content='{"includeIndicatorStyles":false,"allowEval":false,"allowScriptTags":false,"selfRequestsOnly":true}'>
<title>(${snapshot.counts.decisions}) Worklog</title>
<link rel="stylesheet" href="/vendor/bulma/bulma.min.css">
<link rel="stylesheet" href="/vendor/bootstrap-icons/bootstrap-icons.min.css">
<link rel="stylesheet" href="/app.css">
</head>
<body hx-headers='{"X-Ai-Worklog":"1"}'>
<div hx-ext="sse" sse-connect="/events">
<nav class="navbar app-bar" aria-label="Main">
  <div class="navbar-brand"><span class="navbar-item has-text-weight-semibold">${icon('kanban')}&nbsp;Worklog</span></div>
  <div class="navbar-item"><input id="search" class="input is-small" type="search" placeholder="Search  ( / )" autocomplete="off" aria-label="Search"></div>
  <div class="navbar-end"><div class="navbar-item" id="counts" sse-swap="counts" hx-swap="innerHTML settle:1s">${counts(snapshot)}</div></div>
</nav>
<div id="notice" class="notice-area" sse-swap="notice" hx-swap="innerHTML" aria-live="polite"></div>
<main class="container is-fluid">
<section class="block" aria-labelledby="h-decisions">
  <h2 id="h-decisions" class="title is-5">${icon('exclamation-diamond')}&nbsp;Critical decision path</h2>
  <div id="decisions" sse-swap="decisions" hx-swap="innerHTML settle:1s">${decisions(snapshot)}</div>
</section>
<section class="block" aria-labelledby="h-approvals">
  <h2 id="h-approvals" class="title is-5">${icon('shield-check')}&nbsp;Approval inbox</h2>
  <div id="approvals" sse-swap="approvals" hx-swap="innerHTML settle:1s">${approvals(snapshot)}</div>
</section>
<section class="block" aria-labelledby="h-lanes">
  <div class="level is-mobile"><div class="level-left"><h2 id="h-lanes" class="title is-5 mb-0">${icon('diagram-3')}&nbsp;Active lanes</h2></div>
  <div class="level-right"><button class="button is-small is-link is-light" hx-post="/queue/next" hx-target="#notice" hx-swap="innerHTML" title="Claim the next queued ticket and continue it in the background">${icon('skip-forward')}&nbsp;Start next from queue</button></div></div>
  <div id="lanes" sse-swap="lanes" hx-swap="innerHTML settle:1s">${lanes(snapshot)}</div>
</section>
<section class="block" aria-labelledby="h-tier1">
  <h2 id="h-tier1" class="title is-5">${icon('person-check')}&nbsp;Tier 1: assigned to me, not started</h2>
  <div id="tier1" sse-swap="tier1" hx-swap="innerHTML settle:1s">${tier(snapshot.tier1 as Map, 'tier1')}</div>
</section>
<section class="block" aria-labelledby="h-tier2">
  <h2 id="h-tier2" class="title is-5">${icon('inbox')}&nbsp;Tier 2: backlog (boards 336 and 480)</h2>
  <div id="tier2" sse-swap="tier2" hx-swap="innerHTML settle:1s">${tier(snapshot.tier2 as Map, 'tier2')}</div>
</section>
<section class="block" aria-labelledby="h-activity">
  <h2 id="h-activity" class="title is-5">${icon('clock-history')}&nbsp;Recent actions (log: .ai-worklog/logs/dashboard-actions.jsonl)</h2>
  <div id="activity" sse-swap="activity" hx-swap="innerHTML settle:1s">${activity(snapshot.activity as List<Map>)}</div>
</section>
<section class="block" aria-labelledby="h-hygiene">
  <h2 id="h-hygiene" class="title is-5">${icon('wrench')}&nbsp;Hygiene</h2>
  <div id="hygiene" sse-swap="hygiene" hx-swap="innerHTML settle:1s">${hygiene(snapshot)}</div>
</section>
</main>
</div>
<script src="/vendor/htmx/htmx.min.js"></script>
<script src="/vendor/htmx/sse.min.js"></script>
<script src="/keys.js"></script>
</body>
</html>
"""
    }

    static String counts(Map snapshot) {
        Map c = snapshot.counts as Map
        String median = c.decisions ? DecisionRanking.humanAge(snapshot.median_age as long) : '-'
        """<span class="tag is-link is-light" data-open="${c.decisions}" title="Open decisions and blockers">${icon('exclamation-diamond')}&nbsp;${c.decisions} decisions</span>
<span class="tag is-light" title="Median age of open decisions">${icon('hourglass-split')}&nbsp;median ${esc(median)}</span>
<span class="tag is-light" title="Pending approvals">${icon('shield-check')}&nbsp;${c.approvals} approvals</span>
<span class="tag is-light" title="Active lanes, running">${icon('diagram-3')}&nbsp;${c.lanes} lanes (${c.running} running)</span>"""
    }

    static String decisions(Map snapshot) {
        List<Map> items = snapshot.decisions as List<Map>
        if (!items) {
            return '<p class="empty">No open decisions or blockers.</p>'
        }
        StringBuilder html = new StringBuilder('<div id="decisions-body">')
        items.each { Map d ->
            boolean blocker = d.kind == 'blocker'
            String tag = esc(d.ticket)
            String id = esc(d.id)
            html << """<article class="box critical" data-item data-ticket="${tag}">
<div class="level is-mobile mb-2">
  <div class="level-left"><span class="tag is-link">${tag}</span>&nbsp;<span class="tag is-light">${blocker ? 'blocker' : 'decision'}</span>
  ${d.waiting_on ? "&nbsp;<span class=\"tag is-warning is-light\">${icon('person')}&nbsp;waiting on ${esc(d.waiting_on)}</span>" : ''}</div>
  <div class="level-right"><span class="meta" title="Tasks stopped, score">${icon('stop-circle')}&nbsp;stops ${d.stops} &middot; score ${d.score} &middot; ${icon('clock')}&nbsp;${esc(DecisionRanking.humanAge(d.age_seconds as long))}</span></div>
</div>
<p class="question">${esc(d.question)}</p>
${d.owner ? "<p class=\"meta\">Owner: ${esc(d.owner)}</p>" : ''}
${d.proposed_answer ? "<p class=\"proposed\">${icon('lightbulb')}&nbsp;Proposed: ${esc(d.proposed_answer)}</p>" : ''}
<form class="answer-form" hx-post="/decisions/${tag}/${id}/answer" hx-target="#notice" hx-swap="innerHTML">
  <div class="field has-addons">
    <div class="control is-expanded"><input class="input is-small js-answer" type="text" name="answer" placeholder="${blocker ? 'Resolution note (optional)' : 'Your answer'}" ${blocker ? '' : 'required'} autocomplete="off"></div>
    ${d.proposed_answer ? "<div class=\"control\"><button class=\"button is-small is-link is-light\" name=\"accept\" value=\"1\" type=\"submit\" formnovalidate>Accept proposed</button></div>" : ''}
    <div class="control"><button class="button is-small is-link" type="submit" data-primary>${blocker ? 'Resolve' : 'Answer'}</button></div>
  </div>
</form>
${blocker ? '' : "<form class=\"ask-form\" hx-post=\"/decisions/${tag}/${id}/ask\" hx-target=\"#notice\" hx-swap=\"innerHTML\"><div class=\"field has-addons\"><div class=\"control is-expanded\"><input class=\"input is-small\" type=\"text\" name=\"person\" placeholder=\"Ask another person (name)\" required autocomplete=\"off\"></div><div class=\"control\"><button class=\"button is-small is-light\" type=\"submit\">${icon('envelope')}&nbsp;Prepare questionnaire</button></div></div></form>"}
</article>"""
        }
        html << '</div>'
        html.toString()
    }

    static String approvals(Map snapshot) {
        List<Map> items = snapshot.approvals as List<Map>
        if (!items) {
            return '<p class="empty">No writes waiting for approval.</p>'
        }
        Map<String, List<Map>> byTicket = items.groupBy { it.ticket_key }
        StringBuilder html = new StringBuilder('<form id="approval-form" hx-post="/approvals/approve" hx-target="#notice" hx-swap="innerHTML">')
        byTicket.keySet().sort().each { String key ->
            html << "<div class=\"box approval-group\" data-item><p class=\"has-text-weight-semibold\"><span class=\"tag is-link\">${esc(key)}</span></p>"
            byTicket[key].each { Map a ->
                html << """<label class="approval-row"><input type="checkbox" name="ids" value="${esc(a.id)}">
<span class="tag is-light">${esc(a.system)}</span> <strong>${esc(a.operation)}</strong>
<code class="preview">${esc(clip(a.preview, 240))}</code></label>"""
            }
            html << '</div>'
        }
        html << '<div class="buttons"><button class="button is-link js-approve" type="submit" data-primary>Approve selected</button>'
        html << '<button class="button is-light" type="submit" hx-post="/approvals/reject">Reject selected</button></div></form>'
        html.toString()
    }

    static String lanes(Map snapshot) {
        List<Map> items = snapshot.lanes as List<Map>
        if (!items) {
            return '<p class="empty">No active tickets. Pick one up from the lists below.</p>'
        }
        StringBuilder html = new StringBuilder('<div class="lanes">')
        items.each { Map t -> html << lane(t) }
        html << '</div>'
        html.toString()
    }

    static String lane(Map t) {
        Map progress = t.progress as Map
        Map ste = t.ste as Map
        String key = esc(t.key)
        String lock = t.running ? "<span class=\"tag is-success is-light\">${icon('play-circle')}&nbsp;${esc((t.lock instanceof Map ? t.lock.holder : 'running'))}</span>" : ''
        String lifecycle = esc(t.lifecycle)
        String capped = progress.capped_reason ? " title=\"Capped below 100%: ${esc(progress.capped_reason)}\"" : ''
        String error = t.state_error ? "<p class=\"has-text-danger\">${icon('x-octagon')}&nbsp;${esc(t.state_error)}</p>" : ''
        String shared = sharedRepos(t)
        """<article class="box lane" data-item data-ticket="${key}">
<div class="lane-head"><span class="tag is-link">${key}</span><span class="tag is-light">${esc(t.phase)}</span><span class="tag ${lifecycle == 'waiting_decision' ? 'is-warning' : 'is-light'}">${lifecycle.replace('_', ' ')}</span>${lock}</div>
<p class="lane-title">${esc(clip(t.summary, 120))}</p>
<div class="progress-row"${capped}><progress class="progress is-link is-small" value="${progress.percent}" max="100">${progress.percent}%</progress><span class="percent">${progress.percent}%</span></div>
${error}
<p class="summary">${esc(clip(ste.text ?: t.summary, 220))}</p>
<p class="meta"><span class="tag is-light">STE ${ste.ste_percent}%</span> ${esc(clip(ste.remaining, 200))}</p>
<p class="next">${icon('arrow-right-circle')}&nbsp;<strong>Next:</strong> ${esc(clip(t.next_action ?: 'not set', 200))}</p>
${shared}<div class="lane-actions"><button class="button is-small is-link js-continue" hx-post="/tickets/${key}/continue" hx-target="#notice" hx-swap="innerHTML" data-primary>${icon('play')}&nbsp;Continue</button><button class="button is-small is-light" hx-post="/tickets/${key}/worktrees" hx-target="#notice" hx-swap="innerHTML" title="Create one git worktree per repository listed in the state file">${icon('folder-plus')}&nbsp;Worktrees</button></div>
</article>"""
    }

    static String sharedRepos(Map t) {
        List<Map> shared = (t.shared_repos ?: []) as List<Map>
        if (!shared) {
            return ''
        }
        String shown = shared.take(3).collect { Map s ->
            "${esc(s.repo)} with ${esc((s.tickets as List).join(', '))}${s.running ? ' (running)' : ''}"
        }.join('; ')
        String more = shared.size() > 3 ? " +${shared.size() - 3} more" : ''
        "<p class=\"lane-shared\">${icon('exclamation-triangle')}&nbsp;Shares repo ${shown}${more}</p>\n"
    }

    static String tier(Map list, String name) {
        List<Map> items = (list.items ?: []) as List<Map>
        StringBuilder html = new StringBuilder()
        if (list.error) {
            html << "<p class=\"notification is-warning is-light\">${icon('exclamation-triangle')}&nbsp;${esc(clip(list.error, 240))}" +
                (list.fetched_at ? " Showing data from ${esc(list.fetched_at)}." : ' No data yet.') + '</p>'
        }
        if (!items) {
            if (!list.error) {
                html << '<p class="empty">Nothing to pick up.</p>'
            }
            return html.toString()
        }
        html << '<table class="table is-fullwidth is-hoverable tier-table"><thead><tr><th>Key</th><th>Summary</th><th>Status</th><th>Priority</th><th>Board</th><th></th></tr></thead><tbody>'
        items.each { Map i ->
            String key = esc(i.key)
            html << """<tr data-item data-ticket="${key}"><td><span class="tag is-link">${key}</span></td><td>${esc(clip(i.summary, 110))}</td>
<td>${esc(i.status)}</td><td>${esc(i.priority)}</td><td>${i.board ? esc(i.board) : '-'}</td>
<td><button class="button is-small is-link is-light" hx-post="/tickets/${key}/pickup" hx-target="#notice" hx-swap="innerHTML" data-primary>${icon('box-arrow-in-right')}&nbsp;Pick up</button></td></tr>"""
        }
        html << '</tbody></table>'
        if (list.fetched_at) {
            html << "<p class=\"meta\">Fetched ${esc(list.fetched_at)}</p>"
        }
        html.toString()
    }

    static String hygiene(Map snapshot) {
        List<Map> items = snapshot.hygiene as List<Map>
        if (!items) {
            return '<p class="empty">Nothing to clean up.</p>'
        }
        StringBuilder html = new StringBuilder('<table class="table is-fullwidth"><thead><tr><th>Ticket</th><th>Kind</th><th>Detail</th><th></th></tr></thead><tbody>')
        items.each { Map i ->
            String action = i.kind == 'done_not_archived' ?
                "<button class=\"button is-small is-light\" hx-post=\"/tickets/${esc(i.ticket)}/archive-request\" hx-target=\"#notice\" hx-swap=\"innerHTML\" data-primary>${icon('archive')}&nbsp;Queue archive</button>" : ''
            html << "<tr data-item><td><span class=\"tag is-link\">${esc(i.ticket)}</span></td><td>${esc((i.kind as String).replace('_', ' '))}</td><td>${esc(i.message)}</td><td>${action}</td></tr>"
        }
        html << '</tbody></table>'
        html.toString()
    }

    static String activity(List<Map> items) {
        if (!items) {
            return '<p class="empty">No actions yet in this session.</p>'
        }
        StringBuilder html = new StringBuilder('<table class="table is-fullwidth"><thead><tr><th>Time</th><th>Action</th><th>Ticket</th><th>Result</th></tr></thead><tbody>')
        items.each { Map a ->
            String time = (a.at ?: '').toString().replaceFirst(/^\d{4}-\d{2}-\d{2}T/, '').replaceFirst(/\..*$/, '').replace('Z', '')
            html << "<tr data-item><td>${esc(time)}</td><td>${esc(a.action)}</td><td>${a.ticket ? esc(a.ticket) + (a.id ? ' ' + esc(a.id) : '') : '-'}</td><td>${a.ok ? icon('check-circle') : icon('x-circle')}&nbsp;${esc(clip(a.message, 160))}</td></tr>"
        }
        html << '</tbody></table>'
        html.toString()
    }

    static String notice(boolean ok, String message) {
        "<div class=\"notification ${ok ? 'is-link is-light' : 'is-danger is-light'}\" role=\"status\">${icon(ok ? 'check-circle' : 'x-circle')}&nbsp;${esc(message)}</div>"
    }
}
