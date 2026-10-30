package ai.worklog.scaleup.launch

import ai.worklog.scaleup.Config

class Worktrees {
    static final java.util.regex.Pattern NAME = ~/[A-Za-z0-9][A-Za-z0-9._-]{0,127}/

    final Config config
    final Closure<Map> git

    Worktrees(Config config, Closure<Map> git = null) {
        this.config = config
        this.git = git
    }

    File target(String ticketKey, String repoName) {
        new File(new File(config.worktreesDir(), ticketKey), repoName)
    }

    Map ensure(String ticketKey, String repoName) {
        if (!NAME.matcher(ticketKey).matches() || !NAME.matcher(repoName).matches()) {
            return [ok: false, repo: repoName, message: "Invalid name: ${repoName}"]
        }
        File repo = new File(config.workspace, "repos/${repoName}")
        if (!new File(repo, '.git').exists()) {
            return [ok: false, repo: repoName, message: "Repository not found: repos/${repoName}"]
        }
        File target = target(ticketKey, repoName)
        if (target.exists()) {
            return [ok: true, repo: repoName, path: target.path, message: 'Worktree already exists']
        }
        target.parentFile.mkdirs()
        String branch = "ticket/${ticketKey}"
        boolean branchExists = run(['git', '-C', repo.path, 'rev-parse', '--verify', '--quiet', "refs/heads/${branch}"]).rc == 0
        List<String> command = ['git', '-C', repo.path, 'worktree', 'add']
        command += branchExists ? [target.path, branch] : ['-b', branch, target.path]
        Map result = run(command)
        [ok: (result.rc as int) == 0, repo: repoName, path: target.path,
         message: (result.rc as int) == 0 ? 'Worktree created' : "git worktree add failed: ${(result.out ?: '').toString().readLines().find { it.trim() } ?: ''}"]
    }

    List<Map> ensureAll(String ticketKey, List<String> repositories) {
        repositories.collect { ensure(ticketKey, it.toString()) }
    }

    private Map run(List<String> command) {
        if (git) {
            return git.call(command)
        }
        Process process = new ProcessBuilder(command.collect { it.toString() }).redirectErrorStream(true).start()
        String out = process.inputStream.getText('UTF-8')
        boolean finished = process.waitFor(60, java.util.concurrent.TimeUnit.SECONDS)
        [rc: finished ? process.exitValue() : 124, out: out]
    }
}
