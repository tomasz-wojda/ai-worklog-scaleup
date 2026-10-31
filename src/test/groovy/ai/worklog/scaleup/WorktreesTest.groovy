package ai.worklog.scaleup

import ai.worklog.scaleup.launch.Worktrees
import groovy.test.GroovyTestCase

class WorktreesTest extends GroovyTestCase {
    File workspace
    Config config

    void setUp() {
        workspace = Fixtures.workspace()
        config = Fixtures.config(workspace)
        config.metaClass.worktreesDir = { -> new File(workspace, 'wt') }
    }

    void tearDown() {
        Fixtures.deleteTree(workspace)
    }

    private File initRepo(String name) {
        File repo = new File(workspace, "repos/${name}")
        repo.mkdirs()
        ['git', 'init', '-q', '-b', 'main', repo.path].execute().waitFor()
        new File(repo, 'a.txt').text = 'a'
        ['git', '-C', repo.path, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', 'add', '.'].execute().waitFor()
        ['git', '-C', repo.path, '-c', 'user.name=t', '-c', 'user.email=t@example.invalid', 'commit', '-q', '-m', 'init'].execute().waitFor()
        repo
    }

    void testCreatesOneWorktreeAndBranchPerTicketAndRepository() {
        File repo = initRepo('demo-repo')
        Worktrees worktrees = new Worktrees(config)
        Map first = worktrees.ensure('KD-1', 'demo-repo')
        assertTrue(first.message, first.ok)
        assertEquals('Worktree created', first.message)
        assertTrue(new File(workspace, 'wt/KD-1/demo-repo/a.txt').isFile())
        String branches = ['git', '-C', repo.path, 'branch', '--list', 'ticket/KD-1'].execute().text
        assertTrue(branches.contains('ticket/KD-1'))
        assertEquals('Worktree already exists', worktrees.ensure('KD-1', 'demo-repo').message)
        assertTrue(worktrees.ensure('KD-2', 'demo-repo').ok)
        assertTrue(new File(workspace, 'wt/KD-2/demo-repo').isDirectory())
    }

    void testOwnerQualifiedRepositoryUsesTheRepositoryName() {
        initRepo('demo-repo')
        Map result = new Worktrees(config).ensure('KD-4', 'some-owner/demo-repo')
        assertTrue(result.message, result.ok)
        assertTrue(new File(workspace, 'wt/KD-4/demo-repo/a.txt').isFile())
        assertEquals('demo-repo', Worktrees.repoName('some-owner/demo-repo'))
        assertNull(Worktrees.repoName('a/b/c'))
        assertNull(Worktrees.repoName('../x'))
    }

    void testRejectsBadNamesAndMissingRepositories() {
        Worktrees worktrees = new Worktrees(config)
        assertFalse(worktrees.ensure('KD-1', '../x').ok)
        assertFalse(worktrees.ensure('bad key', 'demo').ok)
        Map missing = worktrees.ensure('KD-1', 'nope')
        assertFalse(missing.ok)
        assertTrue(missing.message.startsWith('Repository not found'))
    }

    void testGitFailureIsReported() {
        initRepo('demo-repo')
        Worktrees worktrees = new Worktrees(config, { List<String> command ->
            command.contains('worktree') ? [rc: 128, out: 'fatal: nope'] : [rc: 1, out: '']
        })
        Map result = worktrees.ensure('KD-3', 'demo-repo')
        assertFalse(result.ok)
        assertEquals('git worktree add failed: fatal: nope', result.message)
    }
}
