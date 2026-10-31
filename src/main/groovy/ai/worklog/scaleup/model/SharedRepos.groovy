package ai.worklog.scaleup.model

import ai.worklog.scaleup.launch.Worktrees

class SharedRepos {
    static List<Map> annotate(List<Map> lanes) {
        List<Map> counted = lanes.findAll { it.running || it.lifecycle in ['active', 'waiting_decision'] }
        lanes.collect { Map lane ->
            Set<String> own = repoNames(lane)
            List<Map> shared = own.collect { String repo ->
                List<Map> others = counted.findAll { Map other -> other.key != lane.key && repo in repoNames(other) }
                others ? [repo: repo, tickets: others.collect { it.key }.sort(), running: others.any { it.running }] : null
            }.findAll { it != null }
            lane + [shared_repos: shared]
        }
    }

    private static Set<String> repoNames(Map ticket) {
        ((ticket.repositories ?: []) as List).collect { Worktrees.repoName(it.toString()) }.findAll { it != null } as Set
    }
}
