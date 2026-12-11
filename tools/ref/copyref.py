#!/usr/bin/env python3
"""Copy a list of ref-relative java files into the repo client source tree."""
import os, shutil, sys

_HERE = os.path.dirname(os.path.abspath(__file__))
_REPO_ROOT = os.path.dirname(os.path.dirname(_HERE))

REF = os.environ.get("BBS2_REF") or os.path.join(
    os.path.dirname(_REPO_ROOT), "_tmp", "_ref", "bbs244_sources")

DST = os.path.join(_REPO_ROOT, "src", "client", "java")


def main():
    args = sys.argv[1:]
    files = []
    for a in args:
        p = os.path.join(REF, a)
        if os.path.isdir(p):
            for dp, dn, fn in os.walk(p):
                for f in fn:
                    if f.endswith(".java"):
                        files.append(os.path.relpath(os.path.join(dp, f), REF))
        elif os.path.isfile(p):
            files.append(a)
        else:
            print("!! missing", a)
    for rel in sorted(files):
        src = os.path.join(REF, rel)
        dst = os.path.join(DST, rel)
        os.makedirs(os.path.dirname(dst), exist_ok=True)
        shutil.copy2(src, dst)
        print("copied", rel)


if __name__ == "__main__":
    main()
