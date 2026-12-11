#!/usr/bin/env python3
"""Copy ref (BBS2 2.4.4-26.3) java files into this repo's source tree.

Why the guard rails: on 2026-12-11 this tool was invoked as
``copyref.py --dest . --files a b c`` while it silently treated every argument as a
ref-relative path. ``--dest`` was simply "missing", but ``.`` resolved to the ref root
and the tool copied all 2568 java files over ``src/client/java`` (1248 changed paths).
Recovery was a full-tree rewrite from HEAD. It must never be able to do that again, so:

  * ``--dest`` is a real option, validated: it must be an existing directory, and it may
    not be the source root or its parent. Empty, "." and "src" are refused.
  * Every positional argument must be an explicit ref-relative FILE. A directory still
    works, but only if it is named deliberately and has at least one path separator.
  * Default is a DRY RUN: it prints "would overwrite N / would add M / skipped K" and
    the per-file plan. Nothing is written without ``--apply``.

Usage:
    python tools/ref/copyref.py mchorse/bbs_mod/cubic/ModelInstance.java
    python tools/ref/copyref.py mchorse/bbs_mod/graphics --apply
    python tools/ref/copyref.py --dest src/main/java mchorse/bbs_mod/cubic/Model.java --apply
"""
import argparse
import os
import shutil
import sys

_HERE = os.path.dirname(os.path.abspath(__file__))
_REPO_ROOT = os.path.dirname(os.path.dirname(_HERE))

REF = os.environ.get("BBS2_REF") or os.path.join(
    os.path.dirname(_REPO_ROOT), "_tmp", "_ref", "bbs244_sources")

DEFAULT_DEST = os.path.join("src", "client", "java")

# A whole-ref copy is the accident this tool caused; refuse anything that would walk it.
REFUSED_DEST = {"", ".", "./", "src", "src/", os.sep, ".."}


def _rel(path, base):
    try:
        return os.path.relpath(path, base).replace("\\", "/")
    except ValueError:
        return path.replace("\\", "/")


def resolve_dest(raw):
    dest = os.path.abspath(os.path.join(_REPO_ROOT, raw))
    norm = raw.strip().replace("\\", "/").rstrip("/")
    if norm in REFUSED_DEST:
        sys.exit("refuse --dest %r: dest must be an explicit subdirectory, "
                 "e.g. src/client/java/mchorse/bbs_mod/graphics" % raw)
    if not os.path.isdir(dest):
        sys.exit("refuse --dest %r: not an existing directory" % raw)
    if not dest.startswith(_REPO_ROOT + os.sep):
        sys.exit("refuse --dest %r: outside the repo (%s)" % (raw, _REPO_ROOT))
    if dest == os.path.join(_REPO_ROOT, "src"):
        sys.exit("refuse --dest %r: that is the whole source root" % raw)
    return dest


def collect(args):
    files = []
    for a in args:
        if a.startswith("-"):
            sys.exit("refuse argument %r: this tool takes ref-relative FILE paths; "
                     "options go before the paths (--dest/--apply/--dry-run)" % a)
        p = os.path.abspath(os.path.join(REF, a))
        if p == os.path.abspath(REF):
            sys.exit("refuse %r: that is the ref root itself, i.e. all 2568 files. "
                     "Name the directories you actually mean." % a)
        if os.path.isdir(p):
            if "/" not in a.replace("\\", "/"):
                sys.exit("refuse %r: a top-level package directory is too broad; "
                         "pass an explicit subdirectory" % a)
            n = 0
            for dp, _dn, fn in os.walk(p):
                for f in fn:
                    if f.endswith(".java"):
                        files.append(_rel(os.path.join(dp, f), REF))
                        n += 1
            print("note: %r is a directory -> %d java file(s)" % (a, n))
        elif os.path.isfile(p):
            files.append(a.replace("\\", "/"))
        else:
            print("!! missing in ref:", a)
    return sorted(set(files))


def main():
    ap = argparse.ArgumentParser(description="Copy ref java files into this repo (dry run by default).")
    ap.add_argument("paths", nargs="+", help="ref-relative java files (or an explicit subdirectory)")
    ap.add_argument("--dest", default=os.path.join("src", "client", "java"),
                    help="target directory inside the repo (default: src/client/java)")
    ap.add_argument("--apply", action="store_true", help="actually write; without it nothing is touched")
    args = ap.parse_args()

    dest = resolve_dest(args.dest)
    files = collect(args.paths)

    plan = []
    overwrite = added = skipped = 0
    for rel in files:
        src = os.path.join(REF, rel)
        dst = os.path.join(dest, rel)
        if not os.path.isfile(src):
            skipped += 1
            continue
        exists = os.path.isfile(dst)
        plan.append((rel, dst, exists))
        if exists:
            overwrite += 1
        else:
            added += 1

    verb = "overwrite" if args.apply else "would overwrite"
    print("%s %d / %s %d / skipped %d  ->  %s"
          % (verb, overwrite, "add" if args.apply else "would add", added, skipped,
             _rel(dest, _REPO_ROOT)))
    for rel, dst, exists in plan:
        print("  %-6s %s" % ("over" if exists else "add", _rel(dst, _REPO_ROOT)))

    if not args.apply:
        print("dry run: nothing written. re-run with --apply to copy these %d file(s)." % len(plan))
        return 0

    for rel, dst, _exists in plan:
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(os.path.join(REF, rel), dst)
    print("applied: %d copied (%d overwritten, %d added), %d skipped"
          % (len(plan), overwrite, added, skipped))
    return 0


if __name__ == "__main__":
    sys.exit(main())
