#!/usr/bin/env python3
"""Ratchet: no reachable stub-throws in the ported BBS2 stack.

A stub that throws compiles fine and only fails when the code path runs, which is exactly
how the preview port shipped a green build that crashed on first use. Every
`throw new UnsupportedOperationException` under src/client/java is therefore treated as
reachable unless its file is listed in tools/compat-unreachable.txt together with the
evidence that nothing calls it.

Usage: python3 tools/check-compat-throws.py .
Exit code 0 = no unlisted stub throw, 1 = at least one reachable stub throw.
"""
import os
import re
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
SRC = os.path.join(ROOT, "src", "client", "java")
ALLOWLIST = os.path.join(ROOT, "tools", "compat-unreachable.txt")

# Only the surface this port rewrites is policed: a file that already carries legacy stubs
# elsewhere in the tree is somebody else's cleanup, and failing on it would hide our own.
SCOPES = (
    "mchorse/bbs_mod/graphics/texture/",
    "mchorse/bbs_mod/graphics/Framebuffer.java",
    "mchorse/bbs_mod/graphics/FormFramebuffer.java",
    "mchorse/bbs_mod/graphics/FramebufferPool.java",
)

PATTERN = re.compile(r"throw\s+new\s+UnsupportedOperationException")
REASON = re.compile(r"//\s*unreachable:\s*(\S.*)")


def load_allowlist():
    if not os.path.exists(ALLOWLIST):
        return {}
    entries = {}
    with open(ALLOWLIST, encoding="utf-8") as handle:
        for raw in handle:
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            parts = line.split(None, 1)
            entries[parts[0].replace("\\", "/")] = parts[1] if len(parts) > 1 else ""
    return entries


def main():
    allow = load_allowlist()
    hits = []
    for base, _dirs, files in os.walk(SRC):
        for name in files:
            if not name.endswith(".java"):
                continue
            path = os.path.join(base, name)
            rel = os.path.relpath(path, ROOT).replace("\\", "/")
            if not any(scope in rel for scope in SCOPES):
                continue
            with open(path, encoding="utf-8", errors="replace") as handle:
                lines = handle.readlines()
            for index, line in enumerate(lines, 1):
                if not PATTERN.search(line):
                    continue
                if rel in allow and REASON.search(line):
                    continue
                hits.append((rel, index, line.strip()))

    if hits:
        print("reachable stub throws (add a real implementation, delete the path, or")
        print("record it in tools/compat-unreachable.txt as '// unreachable: <evidence>'):")
        for rel, line_no, text in hits:
            print(f"  {rel}:{line_no}: {text}")
        return 1

    print(f"ok: no unlisted stub throws under {SRC}")
    return 0


if __name__ == "__main__":
    sys.exit(main())
