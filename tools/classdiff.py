#!/usr/bin/env python3
"""Compare the member surface of two jars (our port vs a reference build).

Why this exists: the port was repaired against compiler errors, which produces
code that compiles but does nothing (empty bodies, whole classes missing). A
reference build of the same mod on the same MC version is the ground truth for
"what should exist". This walks the .class files directly (no javap, no JVM) and
reports, per class:

  only_in_ref     class missing from ours            -> port gap
  only_in_ours    class we added / renamed           -> probably a shim
  missing_members reference methods ours lacks       -> dropped behaviour
  extra_members   ours has, reference does not       -> invented API

Usage:
  python classdiff.py OURS.jar REF.jar --prefix mchorse/bbs_mod/ --md out.md
"""

import sys
import zipfile
import argparse
from collections import OrderedDict

# constant-pool tag -> extra bytes after the tag byte
CP_EXTRA = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4,
            12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}


def read_u1(d, i):
    return d[i], i + 1


def read_u2(d, i):
    return (d[i] << 8) | d[i + 1], i + 2


def read_u4(d, i):
    return int.from_bytes(d[i:i + 4], "big"), i + 4


def parse_class(d):
    """Return (name, {member_key: access_flags}) for one .class payload."""
    if d[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("not a class file")
    i = 8  # magic + minor + major
    cp_count, i = read_u2(d, i)
    utf8 = {}
    cls_name_idx = {}   # pool index -> Utf8 index (resolved after the pool is read:
                        # a Class entry may point at a Utf8 that appears later in the pool)
    idx = 1
    while idx < cp_count:
        tag, i = read_u1(d, i)
        if tag == 1:  # Utf8
            ln, i = read_u2(d, i)
            utf8[idx] = d[i:i + ln].decode("utf-8", "replace")
            i += ln
        elif tag in (7, 8, 16, 19, 20):  # Class/String/ModuleRef/PackageRef/MethodType
            ref, i = read_u2(d, i)
            if tag == 7:
                cls_name_idx[idx] = ref
        else:
            i += CP_EXTRA.get(tag, 0)
        idx += 2 if tag in (5, 6) else 1

    cls_ref = {k: utf8.get(v, "?") for k, v in cls_name_idx.items()}

    _, i = read_u2(d, i)          # access_flags
    this_idx, i = read_u2(d, i)   # this_class
    name = cls_ref.get(this_idx, "?")
    i += 2                        # super_class
    n_if, i = read_u2(d, i)
    i += 2 * n_if                 # interfaces

    members = OrderedDict()
    for _section in range(2):     # fields, then methods
        count, i = read_u2(d, i)
        for _ in range(count):
            flags, i = read_u2(d, i)
            n_idx, i = read_u2(d, i)
            d_idx, i = read_u2(d, i)
            n_attr, i = read_u2(d, i)
            for _a in range(n_attr):
                _, i = read_u2(d, i)
                ln, i = read_u4(d, i)
                i += ln
            n = utf8.get(n_idx, "?")
            ds = utf8.get(d_idx, "?")
            members[f"{n}{ds}"] = flags
    return name, members


def load_jar(path, prefix):
    out = {}
    with zipfile.ZipFile(path) as z:
        for e in z.namelist():
            if not e.endswith(".class") or not e.startswith(prefix):
                continue
            try:
                name, members = parse_class(z.read(e))
            except Exception as ex:  # noqa: BLE001 - report, don't die
                print(f"  ! skip {e}: {ex}", file=sys.stderr)
                continue
            out[name] = members
    return out


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("ours")
    ap.add_argument("reference")
    ap.add_argument("--prefix", default="mchorse/")
    ap.add_argument("--md")
    ap.add_argument("--top", type=int, default=40)
    ap.add_argument("--names-only", action="store_true",
                    help="compare method/field names only (needed across mapping generations)")
    args = ap.parse_args()

    ours = load_jar(args.ours, args.prefix)
    ref = load_jar(args.reference, args.prefix)
    if args.names_only:
        # descriptors embed MC type names, which differ between mapping generations
        ours = {k: {m.split("(")[0]: f for m, f in v.items()} for k, v in ours.items()}
        ref = {k: {m.split("(")[0]: f for m, f in v.items()} for k, v in ref.items()}
    print(f"ours={len(ours)} classes  reference={len(ref)} classes  prefix={args.prefix}")

    only_ref = sorted(set(ref) - set(ours))
    only_ours = sorted(set(ours) - set(ref))
    rows = []
    for name in sorted(set(ours) & set(ref)):
        miss = sorted(set(ref[name]) - set(ours[name]))
        extra = sorted(set(ours[name]) - set(ref[name]))
        if miss or extra:
            rows.append((name, miss, extra))
    rows.sort(key=lambda r: (-len(r[1]), r[0]))

    print(f"only_in_ref={len(only_ref)}  only_in_ours={len(only_ours)}  differing_common={len(rows)}")
    print(f"missing members total={sum(len(r[1]) for r in rows)}")

    if args.md:
        with open(args.md, "w", encoding="utf-8") as f:
            f.write(f"# class diff: {args.ours.split(chr(92))[-1]} vs {args.reference.split(chr(92))[-1]}\n\n")
            f.write(f"prefix `{args.prefix}` · ours {len(ours)} · reference {len(ref)}\n\n")
            f.write(f"## 整类缺失（reference 有、我们没有）：{len(only_ref)}\n\n")
            for n in only_ref:
                f.write(f"- `{n}`  ({len(ref[n])} members)\n")
            f.write(f"\n## 我们多出来的类：{len(only_ours)}\n\n")
            for n in only_ours:
                f.write(f"- `{n}`\n")
            f.write(f"\n## 同类但成员不一致：{len(rows)} 类 / 缺 {sum(len(r[1]) for r in rows)} 个成员\n\n")
            for name, miss, extra in rows[: args.top]:
                f.write(f"### `{name}`  missing {len(miss)} / extra {len(extra)}\n\n")
                for m in miss:
                    f.write(f"- missing: `{m}`\n")
                for m in extra:
                    f.write(f"- extra:   `{m}`\n")
                f.write("\n")
        print(f"report -> {args.md}")


if __name__ == "__main__":
    main()
