#!/usr/bin/env python3
"""Static member check: for added files, verify Class.member( references resolve in repo."""
import os, re, sys, collections

_HERE = os.path.dirname(os.path.abspath(__file__))
_REPO_ROOT = os.path.dirname(os.path.dirname(_HERE))

DST = os.path.join(_REPO_ROOT, "src", "client", "java")
ROOTS = [DST, os.path.join(_REPO_ROOT, "src", "main", "java")]

# index simple class name -> list of file paths
INDEX = collections.defaultdict(list)
for root in ROOTS:
    if not os.path.isdir(root):
        continue
    for dp, dn, fn in os.walk(root):
        for f in fn:
            if f.endswith(".java"):
                INDEX[f[:-5]].append(os.path.join(dp, f))

CALL = re.compile(r"\b([A-Z][A-Za-z0-9_]*)\.([a-zA-Z_][A-Za-z0-9_]*)\s*\(")


def main(added):
    problems = collections.Counter()
    detail = collections.defaultdict(set)
    for rel in added:
        p = os.path.join(DST, rel)
        src = open(p, encoding="utf-8", errors="replace").read()
        for cls, member in CALL.findall(src):
            if cls in ("System", "Math", "Objects", "List", "Map", "Set", "String", "Integer",
                       "Long", "Float", "Double", "Boolean", "Byte", "Character", "Arrays",
                       "Collections", "Optional", "Stream", "CompletableFuture", "Thread",
                       "Class", "Exception", "IllegalStateException", "RuntimeException",
                       "StringBuilder", "Charset", "StandardCharsets", "Files", "Paths",
                       "ByteBuffer", "FloatBuffer", "IntBuffer", "MemoryUtil", "Matrix4f",
                       "Vector3f", "Vector4f", "Quaternionf", "Random", "UUID", "TimeUnit"):
                continue
            cands = INDEX.get(cls)
            if not cands:
                continue
            found = False
            for c in cands:
                body = open(c, encoding="utf-8", errors="replace").read()
                if re.search(r"\b" + re.escape(member) + r"\b", body):
                    found = True
                    break
            if not found:
                key = f"{cls}.{member}"
                problems[key] += 1
                detail[key].add(rel)
    print(f"== unresolved Class.member( refs: {len(problems)}")
    for k, n in problems.most_common():
        print(f"  {k}  ({n})  in: {', '.join(sorted(detail[k])[:3])}")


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
