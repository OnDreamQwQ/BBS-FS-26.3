import os, re, sys, collections

_HERE = os.path.dirname(os.path.abspath(__file__))
_REPO_ROOT = os.path.dirname(os.path.dirname(_HERE))

DST = os.path.join(_REPO_ROOT, "src", "client", "java")
REF = os.environ.get("BBS2_REF") or os.path.join(
    os.path.dirname(_REPO_ROOT), "_tmp", "_ref", "bbs244_sources")

ROOTS = [DST, os.path.join(_REPO_ROOT, "src", "main", "java")]

def allclassnames(root):
    s = set()
    for dp, dn, fn in os.walk(root):
        for f in fn:
            if f.endswith(".java"):
                s.add(f[:-5])
    return s

REPO = allclassnames(DST) | allclassnames(ROOTS[1])
REFALL = allclassnames(REF)

USES = re.compile(r"\b([A-Z][A-Za-z0-9_]{2,})\b")

def main(dirs):
    missing = collections.defaultdict(set)
    for d in dirs:
        p = os.path.join(DST, d)
        for dp, dn, fn in os.walk(p):
            for f in fn:
                if not f.endswith(".java"):
                    continue
                fp = os.path.join(dp, f)
                src = open(fp, encoding="utf-8", errors="replace").read()
                # strip comments and strings crudely
                body = re.sub(r"/\*.*?\*/", " ", src, flags=re.S)
                body = re.sub(r"//[^\n]*", " ", body)
                body = re.sub(r'"(?:[^"\\]|\\.)*"', '""', body)
                imported = set(re.findall(r"^import\s+(?:static\s+)?[\w.]*?(\w+)\s*;", body, re.M))
                local = {f[:-5]} | {x[:-5] for x in fn if x.endswith(".java")}
                for name in set(USES.findall(body)):
                    if name in REPO or name in imported or name in local:
                        continue
                    if name in REFALL:
                        missing[name].add(os.path.relpath(fp, DST))
    print(f"== sibling/ref classes used but absent from repo: {len(missing)}")
    for k, v in sorted(missing.items(), key=lambda kv: -len(kv[1])):
        print(f"  {k}  <- {len(v)} files: {', '.join(sorted(v)[:2])}")

if __name__ == "__main__":
    main(sys.argv[1:])
