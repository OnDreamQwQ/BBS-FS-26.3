#!/usr/bin/env python3
"""Closure checker: for a set of ref java files, list imports not satisfied by repo."""
import os, sys, re, collections

_HERE = os.path.dirname(os.path.abspath(__file__))
_REPO_ROOT = os.path.dirname(os.path.dirname(_HERE))

REF = os.environ.get("BBS2_REF") or os.path.join(
    os.path.dirname(_REPO_ROOT), "_tmp", "_ref", "bbs244_sources")

REPO = os.path.join(_REPO_ROOT, "src")
ROOTS = [os.path.join(REPO, "client", "java"), os.path.join(REPO, "main", "java")]
REFROOT = os.path.join(REF, "mchorse")

IMPORT_RE = re.compile(r"^import\s+(static\s+)?([\w.]+)\s*;", re.M)
OWNED = ("mchorse.bbs_mod.", "com.afrobama.", "com.blenderbridge.", "com.davincilink.")


def repo_has_class(fqn):
    rel = fqn.replace(".", os.sep) + ".java"
    return any(os.path.isfile(os.path.join(r, rel)) for r in ROOTS)


def repo_has_pkg(pkg):
    rel = pkg.replace(".", os.sep)
    return any(os.path.isdir(os.path.join(r, rel)) for r in ROOTS)


def ref_has_class(fqn):
    rel = fqn.replace(".", os.sep) + ".java"
    return os.path.isfile(os.path.join(REF, rel))


def expand(items):
    out = []
    for it in items:
        p = os.path.join(REF, it)
        if os.path.isdir(p):
            for dp, dn, fn in os.walk(p):
                for f in fn:
                    if f.endswith(".java"):
                        out.append(os.path.relpath(os.path.join(dp, f), REF).replace(os.sep, "/"))
        elif os.path.isfile(p):
            out.append(it.replace(os.sep, "/"))
        else:
            print("!! not found:", it)
    return sorted(set(out))


def main():
    items = [a for a in sys.argv[1:] if not a.startswith("-")]
    files = expand(items)
    print(f"== {len(files)} files")
    miss = collections.Counter()
    detail = collections.defaultdict(list)
    for f in files:
        s = open(os.path.join(REF, f), encoding="utf-8", errors="replace").read()
        for static, fqn in IMPORT_RE.findall(s):
            if not fqn.startswith(OWNED):
                continue
            parts = fqn.split(".")
            ok = False
            # try longest-prefix: class
            for cut in range(len(parts), 0, -1):
                cand = ".".join(parts[:cut])
                if repo_has_class(cand):
                    ok = True
                    break
                if repo_has_pkg(cand) and cut < len(parts):
                    # package exists but member unknown -> treat as satisfied-ish
                    ok = True
                    break
            if not ok:
                miss[fqn] += 1
                detail[fqn].append(f)
    print(f"== unsatisfied imports: {len(miss)}")
    for fqn, n in miss.most_common():
        tag = "REF-EXISTS" if ref_has_class(fqn) else "ref-missing"
        if ".".join(fqn.split(".")[:-1]) and ref_has_class(fqn):
            pass
        print(f"{n:3d}  {fqn}   [{tag}]")
        for f in detail[fqn][:3]:
            print(f"       <- {f}")


if __name__ == "__main__":
    main()
