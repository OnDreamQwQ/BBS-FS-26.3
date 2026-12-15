#!/usr/bin/env python3
"""Source-tree / mixin-entry consistency gate.

Why this exists: a mixin entry whose class file is gone is not a compile
error - Mixin only fails at startup (or silently never applies). Neither
`javac` nor the build tells you, so the check has to be an assertion over
`HEAD`, not over the working tree (which may be a stale extract).

Checks, against `git archive`-equivalent content of HEAD:
  1. every `mixins` / `client` / `server` entry in bbs.mixins.json and
     bbs.client.mixins.json resolves to an existing .java under src/main|src/client;
  2. every *.java file under src/ that *is* referenced exists too (same test,
     reported per json so the message says which file is stale).

Exit code 0 = consistent, 1 = drift found, 2 = the gate itself could not run.
"""
import json
import subprocess
import sys

JSONS = [
    "src/main/resources/bbs.mixins.json",
    "src/client/resources/bbs.client.mixins.json",
]
ROOTS = ["src/main/java/", "src/client/java/"]


def git(*args):
    return subprocess.run(["git"] + list(args), capture_output=True, text=True, check=False)


def head_files():
    r = git("ls-tree", "-r", "--name-only", "HEAD")
    if r.returncode != 0:
        print("cannot list HEAD: " + r.stderr.strip(), file=sys.stderr)
        sys.exit(2)
    return set(l.strip().replace("\\", "/") for l in r.stdout.splitlines() if l.strip())


def head_text(path):
    r = git("show", "HEAD:" + path)
    if r.returncode != 0:
        return None
    return r.stdout


def main():
    files = head_files()
    problems = []
    checked = 0

    for path in JSONS:
        raw = head_text(path)
        if raw is None:
            print("missing json in HEAD: " + path, file=sys.stderr)
            sys.exit(2)
        try:
            data = json.loads(raw)
        except Exception as e:  # noqa: BLE001 - report and fail, never guess
            print("unparsable %s: %s" % (path, e), file=sys.stderr)
            sys.exit(2)

        package = data.get("package", "")
        entries = []
        for key in ("mixins", "client", "server"):
            entries.extend(data.get(key) or [])

        for entry in entries:
            checked += 1
            rel = entry.replace(".", "/") + ".java"
            candidates = [root + package.replace(".", "/") + "/" + rel for root in ROOTS]
            if not any(c in files for c in candidates):
                problems.append("%s: entry '%s' has no class file (looked for %s)" % (path, entry, candidates[0]))

    if problems:
        print("SOURCE-SYNC DRIFT (%d problem(s), %d entries checked):" % (len(problems), checked), file=sys.stderr)
        for p in problems:
            print("  " + p, file=sys.stderr)
        return 1

    print("source-sync OK: %d mixin entries resolve to existing sources at HEAD" % checked)
    return 0


if __name__ == "__main__":
    sys.exit(main())
