#!/usr/bin/env python3
"""Drift check: API present in ref's version of a class but missing in repo's version,
restricted to member names actually used by the newly added files."""
import os, re, sys, collections

_HERE = os.path.dirname(os.path.abspath(__file__))
_REPO_ROOT = os.path.dirname(os.path.dirname(_HERE))

REF = os.environ.get("BBS2_REF") or os.path.join(
    os.path.dirname(_REPO_ROOT), "_tmp", "_ref", "bbs244_sources")

DST = os.path.join(_REPO_ROOT, "src", "client", "java")
ROOTS = [DST, os.path.join(_REPO_ROOT, "src", "main", "java")]

IMPORT_RE = re.compile(r"^import\s+(static\s+)?([\w.]+)\s*;", re.M)
OWNED = ("mchorse.bbs_mod.", "com.afrobama.", "com.blenderbridge.", "com.davincilink.")
METHOD_RE = re.compile(r"\b(?:public|protected)\s+(?:static\s+)?(?:final\s+)?[\w<>\[\], .?]+?\s+(\w+)\s*\(")


def resolve(fqn, bases):
    rel = fqn.replace(".", os.sep) + ".java"
    for b in bases:
        p = os.path.join(b, rel)
        if os.path.isfile(p):
            return p
    return None


def methods(path):
    if not path:
        return set()
    s = open(path, encoding="utf-8", errors="replace").read()
    return set(METHOD_RE.findall(s))


def main(added):
    drift = collections.defaultdict(set)
    for rel in added:
        p = os.path.join(DST, rel)
        src = open(p, encoding="utf-8", errors="replace").read()
        for _static, fqn in IMPORT_RE.findall(src):
            if not fqn.startswith(OWNED):
                continue
            rp = resolve(fqn, [REF])
            dp = resolve(fqn, ROOTS)
            if not rp or not dp:
                continue
            if os.path.normcase(rp) == os.path.normcase(dp):
                continue
            missing = methods(rp) - methods(dp)
            used = {m for m in missing if re.search(r"\b" + re.escape(m) + r"\b", src)}
            for m in used:
                drift[f"{fqn}#{m}"].add(rel)
    print(f"== drift (ref has, repo lacks, added file uses): {len(drift)}")
    for k, v in sorted(drift.items()):
        print(f"  {k}   <- {', '.join(sorted(v)[:3])}")


if __name__ == "__main__":
    items = []
    for a in sys.argv[1:]:
        p = os.path.join(DST, a)
        if os.path.isdir(p):
            for dp, dn, fn in os.walk(p):
                for f in fn:
                    if f.endswith(".java"):
                        items.append(os.path.relpath(os.path.join(dp, f), DST))
        else:
            items.append(a)
    main(items)
