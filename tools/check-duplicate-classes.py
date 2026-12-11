#!/usr/bin/env python3
"""Guard: no class may exist in both source sets of the split source set.

`splitEnvironmentSourceSets()` compiles src/main/java and src/client/java into one jar, and the
client set sees the main one (never the other way round). A class that exists in both is a
*duplicate entry*: javac happily compiles each copy, then `:jar` fails with

    Entry mchorse/bbs_mod/... is a duplicate but no duplicate handling strategy has been set

which is how the render port found out on 2026-12-11, after `compileClientJava` had already gone
green, that `actions/types/**` had been filled in on the client side while the same classes
already lived in main. The build only complains at packaging time, and if someone "fixes" it by
setting `duplicatesStrategy`, one of the two versions silently disappears from the jar instead.

So: same fully-qualified class name in both source sets = failure. Move the class to main, delete
the client copy, and merge whatever the client copy had that main did not.

Usage: python3 tools/check-duplicate-classes.py [repo-root]
Exit code 0 = no duplicate class, 1 = at least one class lives in both source sets.
"""
import os
import sys

ROOT = sys.argv[1] if len(sys.argv) > 1 else "."
SOURCE_SETS = (
    ("main", os.path.join(ROOT, "src", "main", "java")),
    ("client", os.path.join(ROOT, "src", "client", "java")),
)


def classes(root):
    """Map fully-qualified class name -> path, for every .java file under `root`."""
    found = {}
    for current, _, files in os.walk(root):
        for name in files:
            if not name.endswith(".java"):
                continue
            path = os.path.join(current, name)
            relative = os.path.relpath(path, root)
            package = os.path.dirname(relative).replace(os.sep, ".")
            found[package + "." + name[:-len(".java")]] = path
    return found


def main():
    scanned = {}
    for name, root in SOURCE_SETS:
        if not os.path.isdir(root):
            print(f"check-duplicate-classes: no {name} source set at {root}", file=sys.stderr)
            return 2
        scanned[name] = classes(root)

    shared = sorted(set(scanned["main"]) & set(scanned["client"]))

    for class_name in shared:
        print(f"duplicate class: {class_name}")
        print(f"    main:   {os.path.relpath(scanned['main'][class_name], ROOT)}")
        print(f"    client: {os.path.relpath(scanned['client'][class_name], ROOT)}")

    if shared:
        print(f"\n{len(shared)} class(es) exist in both src/main/java and src/client/java.")
        print("Both copies compile; :jar then refuses the duplicate entry. Move the class to main,")
        print("merge the client-only hunks into it, and delete the client copy.")
        return 1

    print(f"no duplicate class ({len(scanned['main'])} main, {len(scanned['client'])} client)")
    return 0


if __name__ == "__main__":
    sys.exit(main())
