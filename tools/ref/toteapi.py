#!/usr/bin/env python3
"""toteapi.py — find ref sources that touch Minecraft API that no longer exists.

Why this exists: `MobKnochen` / `MobMatrizen` / `MobPickNetz` were copied whole and then had to be
reverted, because BBS2 2.4.4 was written against a Minecraft that still had `ModelPart.children`,
`MatrixStack.compile(...)` and `bbs$setupRotations`. Copying them again would fail the same way.

So before porting any ref file, run this against the 26.3 client jar. Everything it lists is
"ref code that cannot compile here as written" — those files get the *minimal interface* treatment
(add the members our own version needs to the FS class) instead of a wholesale copy.

Usage
-----
    python tools/ref/toteapi.py --mc-jar <path to 26.3 client jar>
    python tools/ref/toteapi.py --mc-jar <jar> --file forms/renderers/MobFormRenderer.java
    python tools/ref/toteapi.py --mc-jar <jar> --json toteapi.json --quiet

Exit code is 0 when no dead access was found, 1 when it was, so CI/scripts can gate on it.

What it checks (and what it does not)
-------------------------------------
* It resolves `Type.member` where `Type` is a class imported from `net.minecraft` / `com.mojang`,
  and asks `javap -p` whether that class (or a supertype, to depth 6) declares the member.
* It does not type-check arguments, generics or overload resolution — a member that exists with a
  different signature still counts as present. Those show up as ordinary compile errors, which is
  cheaper than this tool guessing.
* Static imports (`import static net.minecraft.Foo.bar;`) are reported as unchecked, not as dead.
"""

from __future__ import annotations

import argparse
import json
import os
import re
import subprocess
import sys
import zipfile
from collections import defaultdict

HERE = os.path.dirname(os.path.abspath(__file__))
REPO_ROOT = os.path.dirname(os.path.dirname(HERE))
DEFAULT_REF = r"D:\Minecraft\_packs\bbsfs\_tmp\_ref\bbs244_sources"
CACHE_PATH = os.path.join(HERE, ".toteapi_cache.json")
JAVAP = r"C:\Program Files\Microsoft\jdk-21.0.8.9-hotspot\bin\javap.exe"

MC_PREFIXES = ("net.minecraft.", "com.mojang.")
IMPORT_RE = re.compile(r"^\s*import\s+(static\s+)?([\w.]+)\s*;", re.M)
STATIC_CALL = re.compile(r"\b([A-Z][A-Za-z0-9_]*)\s*\.\s*([a-zA-Z_$][A-Za-z0-9_$]*)\b")
JAVA_KEYWORDS = {
    "if", "for", "while", "switch", "catch", "return", "new", "else", "try", "do", "case",
    "this", "super", "throw", "synchronized", "assert", "instanceof",
}
# Matches javap's declaration lines: fields ("  public int foo;") and methods ("  public void foo();")
DECL_FIELD = re.compile(r"^\s*(?:[\w$.\[\]<>, ?]+)\s+([a-zA-Z_$][\w$]*)\s*;\s*$")
DECL_METHOD = re.compile(r"^\s*(?:[\w$.\[\]<>, ?]+)\s+([a-zA-Z_$][\w$]*)\s*\([^)]*\)\s*(?:throws [\w., ]+)?;\s*$")
DECL_TYPE = re.compile(r"^(?:[\w$]+\.)*([\w$]+)\.(\w+)")  # e.g. "public class Foo extends Bar"


def find_jar(explicit: str | None) -> str | None:
    if explicit:
        return explicit if os.path.isfile(explicit) else None
    env = os.environ.get("MC_JAR")
    if env and os.path.isfile(env):
        return env
    return None


class JarIndex:
    """class simple-name -> [fully qualified names] plus a javap member cache."""

    def __init__(self, jar: str):
        self.jar = jar
        self.by_simple = defaultdict(list)
        with zipfile.ZipFile(jar) as zf:
            for name in zf.namelist():
                if not name.endswith(".class") or name.startswith("META-INF/"):
                    continue
                fqn = name[:-6].replace("/", ".")
                simple = fqn.rsplit(".", 1)[-1].split("$")[-1]
                self.by_simple[simple].append(fqn)
        self.cache = load_cache(jar)
        self._dirty = False

    def close(self):
        if self._dirty:
            save_cache(self.jar, self.cache)

    def resolve(self, simple: str, hint: str | None) -> str | None:
        if hint:
            return hint
        cands = self.by_simple.get(simple) or []
        return cands[0] if len(cands) == 1 else None

    def members(self, fqn: str) -> dict | None:
        if fqn in self.cache:
            return self.cache[fqn]
        out = javap_members(self.jar, fqn)
        if out is not None:
            self.cache[fqn] = out
            self._dirty = True
        return out

    def has_member(self, fqn: str, member: str, depth: int = 6) -> bool | None:
        """True/False, or None when javap could not answer (missing class, no javap)."""
        seen = set()
        queue = [(fqn, 0)]
        answered = False
        while queue:
            cur, level = queue.pop(0)
            if cur in seen or level > depth:
                continue
            seen.add(cur)
            info = self.members(cur)
            if info is None:
                continue
            answered = True
            if member in info["members"]:
                return True
            queue.extend((sup, level + 1) for sup in info["supers"])
        return False if answered else None


def javap_members(jar: str, fqn: str) -> dict | None:
    try:
        proc = subprocess.run(
            [JAVAP, "-p", "-classpath", jar, fqn],
            capture_output=True, text=True, timeout=60,
        )
    except (OSError, subprocess.TimeoutExpired):
        return None
    if proc.returncode != 0 or not proc.stdout.strip():
        return None
    members = set()
    supers = []
    for line in proc.stdout.splitlines():
        line = line.rstrip()
        m = DECL_FIELD.match(line)
        if m:
            members.add(m.group(1))
            continue
        m = DECL_METHOD.match(line)
        if m:
            members.add(m.group(1))
            continue
        if re.match(r"^(public |final |abstract |non-sealed |sealed )*(class|interface|enum|record)\s", line):
            # "public class Foo extends Bar implements Baz, Qux"
            head = re.sub(r"^.*?\b(class|interface|enum|record)\s+[\w$]+", "", line)
            for part in re.split(r"\bimplements\b", head):
                for bit in part.replace("extends", ",").split(","):
                    bit = bit.strip()
                    if re.fullmatch(r"[\w$.]+", bit):
                        supers.append(bit)
    return {"members": sorted(members), "supers": supers}


def load_cache(jar: str) -> dict:
    try:
        with open(CACHE_PATH, encoding="utf-8") as fp:
            data = json.load(fp)
    except (OSError, ValueError):
        return {}
    if data.get("jar") != jar:
        return {}
    return data.get("classes", {})


def save_cache(jar: str, classes: dict) -> None:
    payload = {"jar": jar, "classes": classes}
    with open(CACHE_PATH, "w", encoding="utf-8") as fp:
        json.dump(payload, fp, ensure_ascii=False, separators=(",", ":"))


def iter_sources(ref_root: str, only_file: str | None):
    if only_file:
        path = only_file if os.path.isabs(only_file) else os.path.join(ref_root, only_file)
        if os.path.isfile(path):
            yield path
        return
    for dirpath, _, files in os.walk(ref_root):
        for name in files:
            if name.endswith(".java"):
                yield os.path.join(dirpath, name)


def strip_comments(src: str) -> str:
    """Blank out comments while keeping line numbers — dead mentions in prose are not imports."""
    out = []
    i, n = 0, len(src)
    state = None  # None | 'line' | 'block' | 'str' | 'char'
    while i < n:
        c = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if state is None:
            if c == "/" and nxt == "/":
                state = "line"
                out.append("  ")
                i += 2
                continue
            if c == "/" and nxt == "*":
                state = "block"
                out.append("  ")
                i += 2
                continue
            if c == '"':
                state = "str"
            elif c == "'":
                state = "char"
            out.append(c)
        elif state == "line":
            if c == "\n":
                state = None
                out.append(c)
            else:
                out.append(" ")
        elif state == "block":
            if c == "*" and nxt == "/":
                state = None
                out.append("  ")
                i += 2
                continue
            out.append("\n" if c == "\n" else " ")
        elif state == "str":
            out.append(c)
            if c == "\\":
                out.append(nxt)
                i += 2
                continue
            if c == '"':
                state = None
        elif state == "char":
            out.append(c)
            if c == "\\":
                out.append(nxt)
                i += 2
                continue
            if c == "'":
                state = None
        i += 1
    return "".join(out)


def scan_file(path: str, index: JarIndex, ref_root: str):
    with open(path, encoding="utf-8", errors="replace") as fp:
        src = fp.read()
    clean = strip_comments(src)
    simple_to_fqn = {}
    statics = []
    for m in IMPORT_RE.finditer(clean):
        is_static, fqn = m.group(1), m.group(2)
        if not fqn.startswith(MC_PREFIXES):
            continue
        if is_static:
            statics.append(fqn)
            continue
        simple_to_fqn[fqn.rsplit(".", 1)[-1]] = fqn

    dead = []
    for lineno, line in enumerate(clean.splitlines(), start=1):
        for m in STATIC_CALL.finditer(line):
            simple, member = m.group(1), m.group(2)
            if member in JAVA_KEYWORDS:
                continue
            fqn = simple_to_fqn.get(simple) or index.resolve(simple, None)
            if not fqn or not fqn.startswith(MC_PREFIXES):
                continue
            verdict = index.has_member(fqn, member)
            if verdict is False:
                dead.append({
                    "file": os.path.relpath(path, ref_root).replace("\\", "/"),
                    "line": lineno,
                    "access": f"{simple}.{member}",
                    "class": fqn,
                })
    return dead, statics


def main(argv=None):
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--mc-jar", dest="mc_jar", help="Minecraft client jar to check against (26.3 on the build box)")
    ap.add_argument("--ref", dest="ref", default=DEFAULT_REF, help="ref source tree (default: %(default)s)")
    ap.add_argument("--file", dest="file", help="only this ref file (path relative to --ref)")
    ap.add_argument("--json", dest="json", help="also write the report as JSON")
    ap.add_argument("--quiet", action="store_true", help="only the summary line")
    args = ap.parse_args(argv)

    jar = find_jar(args.mc_jar)
    if not jar:
        print("toteapi: no Minecraft jar. Pass --mc-jar <client jar> (the 26.3 one lives on the build box),\n"
              "         or set MC_JAR. Nothing was checked.", file=sys.stderr)
        return 2
    if not os.path.isdir(args.ref):
        print(f"toteapi: ref tree not found: {args.ref}", file=sys.stderr)
        return 2

    index = JarIndex(jar)
    dead_all = []
    unchecked = []
    try:
        for path in iter_sources(args.ref, args.file):
            dead, statics = scan_file(path, index, args.ref)
            dead_all.extend(dead)
            if statics:
                unchecked.append((os.path.relpath(path, args.ref).replace("\\", "/"), statics))
    finally:
        index.close()

    if not args.quiet:
        for d in dead_all:
            print(f"{d['file']}:{d['line']}\t{d['access']}\tmissing in {d['class']}")
        for f, statics in unchecked:
            print(f"{f}\tstatic-import unchecked: {', '.join(statics)}")

    per_file = defaultdict(int)
    for d in dead_all:
        per_file[d["file"]] += 1
    print(f"\ntoteapi: {len(dead_all)} dead access(es) in {len(per_file)} ref file(s); "
          f"{len(unchecked)} file(s) with static imports unchecked; jar={os.path.basename(jar)}")

    if args.json:
        with open(args.json, "w", encoding="utf-8") as fp:
            json.dump({
                "jar": jar,
                "dead": dead_all,
                "unchecked_static_imports": [{"file": f, "imports": s} for f, s in unchecked],
                "files": dict(sorted(per_file.items(), key=lambda kv: -kv[1])),
            }, fp, ensure_ascii=False, indent=2)

    return 1 if dead_all else 0


if __name__ == "__main__":
    sys.exit(main())
