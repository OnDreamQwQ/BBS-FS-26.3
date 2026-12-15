#!/usr/bin/env python3
"""Find methods in our port that are neither overrides nor called from anywhere.

Why this exists: this port has been repaired against compiler errors, and twice the
failure mode was a hook whose *name* changed in 26.3 (GuiElementRenderer.render ->
extractRenderState, EntityRenderer.updateRenderState -> extractRenderState,
PictureInPictureRenderer.getYOffset -> getTranslateY). Such a method compiles fine --
it is just an extra method that nothing ever calls, so the feature silently does
nothing.

The detector is a three-way test per declared method of one of our classes:

  1. is it declared anywhere in the supertype chain (ours + the MC jar)?  -> real override, fine
  2. does the reference build of the same mod on the same MC version declare it?  -> fine
  3. is the name referenced by any invoke* in our own jar?               -> used somewhere, fine

A method that fails all three is a prime suspect: the port kept the old name and lost
the behaviour. This cannot prove a bug on its own (reflection, lambdas and @Inject
targets are invisible here), so the output is a review list, not a verdict.

Usage:
  python deadmethods.py OURS.jar REF.jar MCDIR --md out.md [--limit 200]
"""

import sys
import zipfile
import argparse
from collections import OrderedDict

CP_EXTRA = {3: 4, 4: 4, 5: 8, 6: 8, 7: 2, 8: 2, 9: 4, 10: 4, 11: 4,
            12: 4, 15: 3, 16: 2, 17: 4, 18: 4, 19: 2, 20: 2}


def u1(d, i):
    return d[i], i + 1


def u2(d, i):
    return (d[i] << 8) | d[i + 1], i + 2


def u4(d, i):
    return int.from_bytes(d[i:i + 4], "big"), i + 4


def parse(d):
    """-> (name, super_name, [interfaces], [(method_name, flags, descriptor)])"""
    if d[:4] != b"\xca\xfe\xba\xbe":
        raise ValueError("not a class file")
    i = 8
    cp_count, i = u2(d, i)
    utf8, cls_idx = {}, {}
    idx = 1
    while idx < cp_count:
        tag, i = u1(d, i)
        if tag == 1:
            ln, i = u2(d, i)
            utf8[idx] = d[i:i + ln].decode("utf-8", "replace")
            i += ln
        elif tag in (7, 8, 16, 19, 20):
            ref, i = u2(d, i)
            if tag == 7:
                cls_idx[idx] = ref
        else:
            i += CP_EXTRA.get(tag, 0)
        idx += 2 if tag in (5, 6) else 1

    cls_ref = {k: utf8.get(v, "?") for k, v in cls_idx.items()}

    _, i = u2(d, i)
    this_idx, i = u2(d, i)
    super_idx, i = u2(d, i)
    n_if, i = u2(d, i)
    ifaces = []
    for _ in range(n_if):
        x, i = u2(d, i)
        ifaces.append(cls_ref.get(x, "?"))

    name = cls_ref.get(this_idx, "?")
    super_name = cls_ref.get(super_idx, "?")

    methods = []
    for section in range(2):  # fields then methods
        count, i = u2(d, i)
        for _ in range(count):
            flags, i = u2(d, i)
            n_idx, i = u2(d, i)
            d_idx, i = u2(d, i)
            n_attr, i = u2(d, i)
            for _a in range(n_attr):
                _, i = u2(d, i)
                ln, i = u4(d, i)
                i += ln
            if section == 1:
                methods.append((utf8.get(n_idx, "?"), flags, utf8.get(d_idx, "?")))
    return name, super_name, ifaces, methods


def scan_jar(path, prefix):
    out = OrderedDict()
    with zipfile.ZipFile(path) as z:
        for e in z.namelist():
            if not e.endswith(".class"):
                continue
            if prefix and not e.startswith(prefix):
                continue
            try:
                n, s, f, m = parse(z.read(e))
            except Exception as ex:  # noqa: BLE001
                print(f"  ! skip {e}: {ex}", file=sys.stderr)
                continue
            out[n] = (s, f, m)
    return out


def invoked_names(path, prefix):
    """Every method name mentioned by a constant-pool Methodref in our jar."""
    names = set()
    with zipfile.ZipFile(path) as z:
        for e in z.namelist():
            if not e.endswith(".class") or (prefix and not e.startswith(prefix)):
                continue
            d = z.read(e)
            try:
                i = 8
                cp_count, i = u2(d, i)
                utf8, nat, nat_name = {}, set(), {}
                idx = 1
                while idx < cp_count:
                    tag, i = u1(d, i)
                    if tag == 1:
                        ln, i = u2(d, i)
                        utf8[idx] = d[i:i + ln].decode("utf-8", "replace")
                        i += ln
                    elif tag in (7, 8, 16, 19, 20):
                        _, i = u2(d, i)
                    elif tag in (9, 10, 11):
                        _, i = u2(d, i)
                        n, i = u2(d, i)
                        nat.add(n)
                    elif tag == 12:  # NameAndType: two u2 (name, descriptor)
                        n_name, i = u2(d, i)
                        _n_desc, i = u2(d, i)
                        nat_name[n] = n_name
                    else:
                        i += CP_EXTRA.get(tag, 0)
                    idx += 2 if tag in (5, 6) else 1
                for n in nat:
                    raw = utf8.get(nat_name.get(n, -1), "")
                    if raw:
                        names.add(raw)
            except Exception:  # noqa: BLE001
                continue
    return names


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("ours")
    ap.add_argument("reference")
    ap.add_argument("minecraft")
    ap.add_argument("--prefix", default="mchorse/bbs_mod/")
    ap.add_argument("--md")
    ap.add_argument("--limit", type=int, default=200)
    args = ap.parse_args()

    ours = scan_jar(args.ours, args.prefix)
    ref = scan_jar(args.reference, args.prefix)
    mc = scan_jar(args.minecraft, "")
    print(f"ours={len(ours)} ref={len(ref)} mc={len(mc)}")
    called = invoked_names(args.ours, args.prefix)

    def chain_methods(name):
        """Method names declared anywhere up the supertype chain (ours + MC)."""
        seen, out, guard = set(), set(), 0
        todo = [name]
        while todo and guard < 40:
            guard += 1
            cur = todo.pop()
            if cur in seen:
                continue
            seen.add(cur)
            entry = ours.get(cur) or mc.get(cur)
            if not entry:
                continue
            sup, ifaces, meths = entry
            out.update(m.split("(")[0] for m, _f, _d in meths)
            todo.extend([sup] + list(ifaces) if sup else list(ifaces))
        return out

    suspects = []
    for cls, (sup, _ifaces, meths) in ours.items():
        if "$" in cls:
            continue
        ref_meths = ref.get(cls, (None, [], []))[2]
        ref_names = {m.split("(")[0] for m, _f, _d in ref_meths}
        # A class can implement an MC interface while extending java/lang/Object (most of our
        # render-world / view shims do), so the parent test has to look at the interfaces too.
        has_mc_parent = (sup in mc or sup in ours) or any(i in mc or i in ours for i in _ifaces)
        hierarchy = chain_methods(cls) if has_mc_parent else set()
        for m, flags, desc in meths:
            name = m.split("(")[0]
            if name in ("<init>", "<clinit>"):
                continue
            acc = flags & 0x0007  # public/protected/private
            if acc == 0x0002:     # private
                continue
            if flags & 0x0008:    # static
                continue
            if name in hierarchy or name in ref_names or name in called:
                continue
            suspects.append((cls, name, desc))
    print(f"suspects={len(suspects)}")

    lines = ["# 只在本类声明、既不是覆盖也没人调用的方法", "",
             "判定：不在父类/接口链上（自研 + 26.3 jar），参考构建里也没有同名方法，"
             "本 jar 内没有任何 invoke 引用。三者全中才列出来。", "",
             f"ours={len(ours)} ref={len(ref)} mc={len(mc)} suspects={len(suspects)}", ""]
    lines.append("| 类 | 方法 | 描述符 |")
    lines.append("|---|---|---|")
    for cls, name, desc in suspects[: args.limit]:
        lines.append(f"| `{cls}` | `{name}` | `{desc}` |")
    md = "\n".join(lines) + "\n"
    if args.md:
        with open(args.md, "w", encoding="utf-8") as fh:
            fh.write(md)
        print(f"wrote {args.md}")
    else:
        print(md)


if __name__ == "__main__":
    main()
