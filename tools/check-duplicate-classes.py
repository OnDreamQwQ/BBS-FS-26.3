#!/usr/bin/env python3
"""Guard: no fully-qualified class name may be defined twice across the split source sets.

`splitEnvironmentSourceSets()` compiles src/main/java and src/client/java into one jar, and the
client set sees the main one (never the other way round). A class that exists in both is a
*duplicate entry*: javac happily compiles each copy, then `:jar` fails with

    Entry mchorse/bbs_mod/... is a duplicate but no duplicate handling strategy has been set

which is how the render port found out on 2026-12-11, after `compileClientJava` had already gone
green, that `actions/types/**` had been filled in on the client side while the same classes
already lived in main. The build only complains at packaging time, and if someone "fixes" it by
setting `duplicatesStrategy`, one of the two versions silently disappears from the jar instead.

Two failure kinds, both fatal here:

  1. cross-set   -- the same FQN in src/main/java and src/client/java (the 14 `actions/types`
                    classes of 2026-12-11).
  2. intra-set   -- the same FQN twice inside ONE source set. javac keeps whichever it reads
                    first, and the file that "does not compile" is a lottery; a copy left behind
                    by a package move (new directory, old file) lands here.

The FQN is taken from the file's own `package` declaration, not from its directory: a file whose
directory and package disagree is exactly the case javac accepts and a path-only check misses.
Files without a package declaration (default package) are counted separately.

Usage: python3 tools/check-duplicate-classes.py [repo-root]
Exit code 0 = no duplicate class, 1 = at least one duplicate, 2 = source set missing.
"""
import os
import re
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
SOURCE_SETS = (
    ("main", os.path.join(ROOT, "src", "main", "java")),
    ("client", os.path.join(ROOT, "src", "client", "java")),
)
PACKAGE = re.compile(r"^\s*package\s+([\w.$]+)\s*;")
HEAD_LINES = 80


def declared_package(path):
    """The `package` declaration of a .java file, or None if it has none."""
    try:
        with open(path, encoding="utf-8", errors="replace") as handle:
            for _, line in zip(range(HEAD_LINES), handle):
                match = PACKAGE.match(line)
                if match:
                    return match.group(1)
    except OSError as error:
        print(f"check-duplicate-classes: cannot read {path}: {error}", file=sys.stderr)
    return None


def classes(root):
    """Map fully-qualified class name -> [paths] for every .java file under `root`."""
    found = {}
    default_package = 0
    for current, _, files in os.walk(root):
        for name in files:
            if not name.endswith(".java"):
                continue
            path = os.path.join(current, name)
            package = declared_package(path)
            if package is None:
                default_package += 1
                continue
            found.setdefault(package + "." + name[: -len(".java")], []).append(path)
    return found, default_package


def main():
    scanned = {}
    default_package = 0
    for name, root in SOURCE_SETS:
        if not os.path.isdir(root):
            print(f"check-duplicate-classes: no {name} source set at {root}", file=sys.stderr)
            return 2
        scanned[name], skipped = classes(root)
        default_package += skipped

    shared = sorted(set(scanned["main"]) & set(scanned["client"]))
    inside = sorted(
        (set_name, fqn, paths)
        for set_name, found in scanned.items()
        for fqn, paths in found.items()
        if len(paths) > 1
    )
    failures = 0

    for class_name in shared:
        failures += 1
        print(f"duplicate class across source sets: {class_name}")
        for path in scanned["main"][class_name]:
            print(f"    main:   {os.path.relpath(path, ROOT)}")
        for path in scanned["client"][class_name]:
            print(f"    client: {os.path.relpath(path, ROOT)}")

    for set_name, fqn, paths in inside:
        failures += 1
        print(f"duplicate class inside {set_name}: {fqn}")
        for path in paths:
            print(f"    {set_name}: {os.path.relpath(path, ROOT)}")

    if failures:
        if shared:
            print(f"\n{len(shared)} class(es) exist in both src/main/java and src/client/java.")
            print("Both copies compile; :jar then refuses the duplicate entry. Move the class to main,")
            print("merge the client-only hunks into it, and delete the client copy.")
        if inside:
            print(f"\n{len(inside)} class(es) are defined twice inside one source set.")
            print("javac silently keeps one of them. Delete the stale copy - a leftover from a")
            print("package move is the usual cause.")
        return 1

    note = f", {default_package} without package declaration skipped" if default_package else ""
    print(
        f"no duplicate class ({sum(len(v) for v in scanned['main'].values())} main, "
        f"{sum(len(v) for v in scanned['client'].values())} client{note})"
    )
    return 0


if __name__ == "__main__":
    sys.exit(main())
