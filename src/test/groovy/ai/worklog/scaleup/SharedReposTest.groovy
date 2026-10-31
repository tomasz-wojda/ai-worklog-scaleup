package ai.worklog.scaleup

import ai.worklog.scaleup.model.SharedRepos
import groovy.test.GroovyTestCase

class SharedReposTest extends GroovyTestCase {
    private static Map lane(String key, List repos, String lifecycle = 'active', boolean running = false) {
        [key: key, repositories: repos, lifecycle: lifecycle, running: running]
    }

    void testSameRepositoryInDifferentSpellingsIsShared() {
        List<Map> result = SharedRepos.annotate([
            lane('KD-1', ['owner/TVN-a', 'TVN-b']),
            lane('KD-2', ['TVN-a'], 'active', true),
            lane('KD-3', ['TVN-c'])
        ])
        assertEquals([[repo: 'TVN-a', tickets: ['KD-2'], running: true]], result[0].shared_repos)
        assertEquals([[repo: 'TVN-a', tickets: ['KD-1'], running: false]], result[1].shared_repos)
        assertEquals([], result[2].shared_repos)
    }

    void testQueuedLaneDoesNotCountUnlessRunning() {
        List<Map> result = SharedRepos.annotate([lane('KD-1', ['TVN-a']), lane('KD-2', ['TVN-a'], 'queued')])
        assertEquals([], result[0].shared_repos)
        assertEquals(1, result[1].shared_repos.size())
    }

    void testMissingRepositoriesAreIgnored() {
        List<Map> result = SharedRepos.annotate([[key: 'KD-1', lifecycle: 'active'], lane('KD-2', [])])
        assertEquals([], result[0].shared_repos)
        assertEquals([], result[1].shared_repos)
    }
}
