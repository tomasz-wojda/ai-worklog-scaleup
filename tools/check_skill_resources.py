#!/usr/bin/env python3
from __future__ import annotations

import argparse
import hashlib
import json
import shutil
import subprocess
import sys
from datetime import datetime, timezone
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parents[1]
DEST_ROOT = REPO_ROOT / "docs" / "resources" / "skills"
MANIFEST = DEST_ROOT / "manifest.json"
SOURCE_REPOS = [
    "archify",
    "rea",
    "matt-pocock-skills",
    "security-audit-skill",
    "spec-kit",
    "superpowers",
    "ai-vault",
]
SPEC_KIT_COMMAND_DIRS = [
    "templates/commands",
    "extensions/assess/commands",
    "extensions/bug/commands",
]
EXCLUDED_PREFIXES = {"archify": ["archify/examples/"]}


def git(repo: Path, *args: str) -> str:
    return subprocess.run(
        ["git", "-C", str(repo), *args],
        check=True,
        capture_output=True,
        text=True,
    ).stdout


def sha256(path: Path) -> str:
    return hashlib.sha256(path.read_bytes()).hexdigest()


def licence_of(repo: Path) -> tuple[str, str, str | None]:
    path = repo / "LICENSE"
    if not path.is_file():
        return "none (owner's internal repository)", "", None
    lines = path.read_text(encoding="utf-8").splitlines()
    licence = "MIT" if lines and lines[0].strip() == "MIT License" else lines[0].strip()
    copyright_line = next((line.strip() for line in lines if line.lower().startswith("copyright")), "")
    return licence, copyright_line, "LICENSE"


def source_dirs(name: str, repo: Path) -> list[str]:
    skill_files = git(repo, "ls-files", "--", "*SKILL.md").splitlines()
    dirs = sorted({str(Path(path).parent) for path in skill_files})
    if name == "spec-kit":
        dirs += [path for path in SPEC_KIT_COMMAND_DIRS if (repo / path).is_dir()]
    return dirs


def tracked_files(name: str, repo: Path, directory: str) -> tuple[list[str], list[str]]:
    files = git(repo, "ls-files", "--", directory).splitlines()
    excluded_prefixes = [prefix for prefix in EXCLUDED_PREFIXES.get(name, []) if prefix.startswith(directory + "/")]
    kept = [path for path in files if not any(path.startswith(prefix) for prefix in excluded_prefixes)]
    if directory in SPEC_KIT_COMMAND_DIRS:
        kept = [path for path in kept if str(Path(path).parent) == directory]
    return kept, excluded_prefixes


def write(source_root: Path) -> int:
    entries = []
    licences = []
    for name in SOURCE_REPOS:
        repo = source_root / name
        dest_repo = DEST_ROOT / name
        if dest_repo.exists():
            shutil.rmtree(dest_repo)
        commit = git(repo, "rev-parse", "HEAD").strip()
        licence, copyright_line, licence_file = licence_of(repo)
        if licence_file:
            target = dest_repo / licence_file
            target.parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(repo / licence_file, target)
            licences.append({
                "repo": name,
                "path": str(target.relative_to(REPO_ROOT)),
                "sha256": sha256(target),
            })
        for directory in source_dirs(name, repo):
            files, excluded = tracked_files(name, repo, directory)
            records = []
            for relative in files:
                source = repo / relative
                if not source.is_file():
                    continue
                target = dest_repo / relative
                target.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(source, target)
                records.append({
                    "path": str(target.relative_to(REPO_ROOT)),
                    "sha256": sha256(target),
                })
            entries.append({
                "repo": name,
                "source_path": f"repos/{name}/{directory}",
                "dest_path": str((dest_repo / directory).relative_to(REPO_ROOT)),
                "source_commit": commit,
                "source_dirty": bool(git(repo, "status", "--porcelain", "--", directory).strip()),
                "licence": licence,
                "copyright": copyright_line,
                "excluded": excluded,
                "files": records,
                "modified": False,
            })
    manifest = {
        "generated_at": datetime.now(timezone.utc).isoformat(timespec="seconds"),
        "licences": licences,
        "entries": entries,
    }
    MANIFEST.write_text(json.dumps(manifest, indent=2) + "\n", encoding="utf-8")
    skills = sum(1 for entry in entries if any(f["path"].endswith("SKILL.md") for f in entry["files"]))
    print(f"Copied {len(entries)} resource folders ({skills} skills, {sum(len(e['files']) for e in entries)} files)")
    print(f"Manifest: {MANIFEST.relative_to(REPO_ROOT)}")
    return 0


def check() -> int:
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    changed = []
    for record in manifest["licences"]:
        path = REPO_ROOT / record["path"]
        if not path.is_file() or sha256(path) != record["sha256"]:
            changed.append(("MIT", record["repo"], record["path"]))
    for entry in manifest["entries"]:
        for record in entry["files"]:
            path = REPO_ROOT / record["path"]
            if not path.is_file() or sha256(path) != record["sha256"]:
                changed.append((entry["licence"], entry["repo"], record["path"]))
    if not changed:
        print(f"OK: {sum(len(e['files']) for e in manifest['entries'])} files match the manifest")
        return 0
    for licence, repo, path in changed:
        marker = "MIT-LICENSED" if licence == "MIT" else licence
        print(f"CHANGED [{marker}] {repo}: {path}")
    return 1


def main() -> int:
    parser = argparse.ArgumentParser(description="Copy and verify skill resources under docs/resources/skills.")
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--write", action="store_true")
    mode.add_argument("--check", action="store_true")
    parser.add_argument("--source-root", default=str(REPO_ROOT.parent))
    args = parser.parse_args()
    if args.write:
        return write(Path(args.source_root))
    return check()


if __name__ == "__main__":
    sys.exit(main())
