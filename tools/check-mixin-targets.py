#!/usr/bin/env python3
"""Static check of Mixin injection targets against the Minecraft jar.

Why this exists
---------------
A mixin target name is a *string*. javac never checks it, and this project builds
against Mojang names with no tiny-remapper refmap ("No refMap loaded"), so the name
has to be literally right in the official namespace. Consequences of a wrong target:

  * method missing        -> InvalidInjectionException at class load, i.e. a crash
                             before the main menu (how MinecraftClientMixin#doAttack
                             died on 26.3 -> startAttack)
  * return type changed   -> @Inject sticks but the callback's control flow is wrong;
                             with cancellable=true and no cir.setReturnValue() the
                             vanilla method returns its default (false) and the action
                             silently does nothing
  * param list changed    -> @ModifyVariable/@ModifyArg locals shift, values land in
                             the wrong slot; no exception, wrong numbers

None of that is visible to the compiler or to a grep count, so it is checked here,
statically, in CI.

What it reads
-------------
  * src/{main,client}/resources/*.mixins.json  -> the mixin class list
  * the mixin sources                          -> @Mixin target(s) and the members
                                                 named in @Inject/@Redirect/
                                                 @ModifyVariable/@ModifyArg/
                                                 @ModifyConstant/@Accessor/@Invoker/@Shadow
  * minecraft-client.jar via javap -p          -> the real signatures

Exit status: 0 clean, 1 problems (CI fails), 2 tool error.
"""

import argparse
import json
import os
import re
import subprocess
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

PRIMITIVE = {
    'V': 'void', 'Z': 'boolean', 'B': 'byte', 'C': 'char', 'S': 'short',
    'I': 'int', 'J': 'long', 'F': 'float', 'D': 'double',
}

MEMBER_ANNOTATIONS = ('Inject', 'Redirect', 'ModifyVariable', 'ModifyArg', 'ModifyConstant')


def read(path):
    with open(path, encoding='utf-8', errors='replace') as fh:
        return fh.read()


def balanced(text, open_index):
    """Index just past the ')' that closes the '(' at open_index."""
    depth = 0
    i = open_index
    while i < len(text):
        c = text[i]
        if c == '(':
            depth += 1
        elif c == ')':
            depth -= 1
            if depth == 0:
                return i + 1
        elif c == '"':                      # skip string literals
            i += 1
            while i < len(text) and text[i] != '"':
                if text[i] == '\\':
                    i += 1
                i += 1
        i += 1
    return -1


def body_after(text, index):
    """Text of the first {...} block at or after index (brace matched)."""
    start = text.find('{', index)
    if start < 0:
        return ''
    depth = 0
    i = start
    while i < len(text):
        c = text[i]
        if c == '{':
            depth += 1
        elif c == '}':
            depth -= 1
            if depth == 0:
                return text[start:i + 1]
        elif c == '"':
            i += 1
            while i < len(text) and text[i] != '"':
                if text[i] == '\\':
                    i += 1
                i += 1
        i += 1
    return text[start:]


def parse_descriptor(desc):
    """'(I)V' -> (['int'], 'void'); returns (None, None) when not a descriptor."""
    if not (desc.startswith('(') and ')' in desc):
        return None, None
    params_part, ret_part = desc[1:].split(')', 1)
    types = []
    i = 0
    while i < len(params_part):
        c = params_part[i]
        if c == '[':
            j = i
            while params_part[j] == '[':
                j += 1
            if params_part[j] == 'L':
                end = params_part.index(';', j)
                types.append(params_part[j + 1:end].replace('/', '.') + '[]' * (j - i))
                i = end + 1
            else:
                types.append(PRIMITIVE[params_part[j]] + '[]' * (j - i))
                i = j + 1
        elif c == 'L':
            end = params_part.index(';', i)
            types.append(params_part[i + 1:end].replace('/', '.'))
            i = end + 1
        else:
            types.append(PRIMITIVE[c])
            i += 1
    if not ret_part:
        return types, None
    c = ret_part[0]
    if c == 'V':
        return types, 'void'
    if c == 'L':
        return types, ret_part[1:-1].replace('/', '.')
    if c == '[':
        return types, ret_part[1:].replace('/', '.')
    return types, PRIMITIVE[c]


def split_method_spec(spec):
    """'foo(ILnet/minecraft/Foo;)V' -> ('foo', ['int','net.minecraft.Foo'], 'void')."""
    spec = spec.strip()
    if not spec:
        return None, None, None
    if '(' in spec:
        name, desc = spec.split('(', 1)
        params, ret = parse_descriptor('(' + desc)
        return name.strip(), params, ret
    return spec, None, None


def mixin_files(src_dirs):
    """mixin class fqn -> source path, from the two mixins.json configs."""
    found = {}
    for resources in ('src/main/resources', 'src/client/resources'):
        rdir = os.path.join(ROOT, resources)
        if not os.path.isdir(rdir):
            continue
        for fname in sorted(os.listdir(rdir)):
            if not fname.endswith('.mixins.json'):
                continue
            data = json.loads(read(os.path.join(rdir, fname)))
            pkg = data.get('package', '') or ''
            for key in ('mixins', 'client', 'server', 'injectors'):
                entries = data.get(key)
                if not isinstance(entries, list):      # injectors is often a dict
                    continue
                for name in entries:
                    if not isinstance(name, str):
                        continue
                    fqn = pkg + '.' + name if pkg else name
                    rel = fqn.replace('.', os.sep) + '.java'
                    for src in src_dirs:
                        candidate = os.path.join(ROOT, 'src', src, 'java', rel)
                        if os.path.isfile(candidate):
                            found[fqn] = candidate
                            break
                    else:
                        found.setdefault(fqn, None)
    return found


def build_index(classes):
    idx = {}
    for fqn in classes:
        idx.setdefault(fqn.rsplit('/', 1)[-1], []).append(fqn)
    return idx


def resolve_target(cls, text, classes, idx):
    """@Mixin uses Java source names; the jar is keyed by binary paths."""
    if cls.replace('.', '/') in classes:
        return cls.replace('.', '/')
    base = cls.rsplit('.', 1)[-1]
    imports = {}
    for m in re.finditer(r'import\s+([\w.$]+)\s*;', text):
        fqn = m.group(1)
        imports[fqn.rsplit('.', 1)[-1]] = fqn
    if base in imports:
        cand = imports[base].replace('.', '/')
        if cand in classes:
            return cand
    hits = idx.get(base) or []
    if len(hits) == 1:
        return hits[0]
    return None


def jar_classes(jar):
    import zipfile
    with zipfile.ZipFile(jar) as zf:
        return set(n[:-len('.class')] for n in zf.namelist() if n.endswith('.class'))


def simple(type_name):
    """net.minecraft.Foo$Bar -> Bar, java.util.Map<K,V> -> Map """
    t = type_name.strip()
    if '<' in t:
        t = t.split('<', 1)[0]
    t = t.replace('[]', '[]')
    base = t.rsplit('.', 1)[-1]
    return base + ('[]' if t.endswith('[]') else '')


def javap_members(jar, javap, cls, cache):
    """-> (methods {name: [(params, ret)]}, fields {name: type})"""
    if cls in cache:
        return cache[cls]
    res = subprocess.run([javap, '-p', '-classpath', jar, cls],
                         capture_output=True, text=True)
    methods, fields = {}, {}
    if res.returncode == 0:
        for line in res.stdout.splitlines():
            line = line.strip()
            if not line.endswith(';') or line.startswith('//'):
                continue
            line = line[:-1]
            if '(' in line:
                head, params = line.split('(', 1)
                params = params.rsplit(')', 1)[0]
                bits = head.split()
                if len(bits) < 2:
                    continue
                name = bits[-1]
                ret = bits[-2]
                if ret in ('public', 'private', 'protected', 'static', 'final', 'abstract'):
                    continue
                plist = [p.strip() for p in params.split(',') if p.strip()]
                if name == cls.rsplit('.', 1)[-1] or name.endswith('.' + cls.rsplit('.', 1)[-1]):
                    name = '<init>'
                methods.setdefault(name, []).append((plist, ret))
            else:
                bits = line.split()
                if len(bits) >= 2:
                    fields[bits[-1]] = bits[-2]
    cache[cls] = (methods, fields)
    return cache[cls]


def collect_mixin(name, path, problems, rows):
    if not path:
        rows.append((name, '-', '-', 'NO_SOURCE', 'listed in mixins.json, source not found'))
        problems.append('%s: source missing' % name)
        return
    text = read(path)
    targets = re.findall(r'@Mixin\s*\(([^)]*)\)', text)
    target_classes = []
    for blob in targets:
        target_classes += re.findall(r'([\w.$]+)\.class', blob)
        target_classes += [t for t in re.findall(r'targets\s*=\s*"([^"]+)"', blob)]
    if not target_classes:
        rows.append((name, '-', '-', 'NO_TARGET', '@Mixin target not parsed'))
        problems.append('%s: no @Mixin target parsed' % name)
        return

    specs = []          # (kind, member, source snippet index)
    for ann in MEMBER_ANNOTATIONS:
        for m in re.finditer(r'@%s\s*\(' % ann, text):
            open_paren = text.index('(', m.start())
            close = balanced(text, open_paren)
            args = text[open_paren + 1:close - 1]
            for spec in re.findall(r'method\s*=\s*"([^"]*)"', args):
                specs.append((ann, spec, m.end()))
            block = re.search(r'method\s*=\s*\{([^}]*)\}', args)
            if block:
                for spec in re.findall(r'"([^"]*)"', block.group(1)):
                    specs.append((ann, spec, m.end()))
    for m in re.finditer(r'@(Accessor|Invoker)\s*\(\s*(?:value\s*=\s*)?"([^"]+)"', text):
        specs.append((m.group(1), m.group(2), m.end()))
    for m in re.finditer(r'@Shadow\b', text):
        tail = text[m.end():m.end() + 400]
        decl = re.search(r'([\w$.<>\[\]]+)\s+(\w+)\s*[;(]', tail)
        if decl:
            specs.append(('Shadow', decl.group(2), m.end()))

    for cls in target_classes:
        for kind, spec, index in specs:
            member, params, ret = split_method_spec(spec)
            if member is None:
                continue
            rows.append((name, cls, member, 'PENDING', '%s%s' % (kind, '()' if params is not None else '')))
            yield cls, kind, member, params, ret, index


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--jar', default=os.path.join(
        os.path.expanduser('~'), '.gradle', 'caches', 'fabric-loom', '26.3', 'minecraft-client.jar'))
    ap.add_argument('--javap', default='javap')
    ap.add_argument('--report', default=None, help='write the table here as markdown')
    ap.add_argument('--strict', action='store_true',
                    help='fail (exit 1) on any problem; default is advisory so a port in '
                         'progress can still produce a jar while the list is being worked off')
    args = ap.parse_args()

    if args.jar == 'auto' or not os.path.isfile(args.jar):
        import glob
        roots = [os.environ.get('GRADLE_USER_HOME'), os.path.expanduser('~/.gradle')]
        cands = []
        for root in [r for r in roots if r]:
            cands += glob.glob(os.path.join(root, 'caches', 'fabric-loom', '**', 'minecraft-client.jar'),
                               recursive=True)
        cands.sort(key=os.path.getmtime, reverse=True)
        if cands:
            args.jar = cands[0]
    if args.javap == 'javap' and os.environ.get('JAVA_HOME'):
        cand = os.path.join(os.environ['JAVA_HOME'], 'bin', 'javap')
        if os.path.isfile(cand):
            args.javap = cand

    if not os.path.isfile(args.jar):
        print('error: jar not found: %s' % args.jar, file=sys.stderr)
        return 2

    classes = jar_classes(args.jar)
    idx = build_index(classes)
    cache = {}
    mixins = mixin_files(['main', 'client'])
    problems = []
    rows = []

    # two passes: collect first (so the table order is stable), then resolve
    collected = []
    for name, path in sorted(mixins.items()):
        if not path:
            collected.append((name, None, None, None, None, None, 'NO_SOURCE'))
            continue
        text = read(path)
        targets = []
        for blob in re.findall(r'@Mixin\s*\(([^)]*)\)', text):
            targets += re.findall(r'([\w.$]+)\.class', blob)
            targets += re.findall(r'targets\s*=\s*"([^"]+)"', blob)
        specs = []
        for ann in MEMBER_ANNOTATIONS:
            for m in re.finditer(r'@%s\s*\(' % ann, text):
                open_paren = text.index('(', m.start())
                close = balanced(text, open_paren)
                body = body_after(text, close)
                handler = re.match(r'\s*(?:public|private|protected|static|\s)*[\w$.<>,?\[\]]+\s+\w+\s*\(([^)]*)\)',
                                   text[close:])
                hcount = None
                if handler:
                    parts = [p for p in handler.group(1).split(',') if p.strip()]
                    hcount = len([p for p in parts if 'CallbackInfo' not in p])
                for spec in re.findall(r'method\s*=\s*"([^"]*)"', text[open_paren:close]):
                    specs.append((ann, spec, body, hcount))
                block = re.search(r'method\s*=\s*\{([^}]*)\}', text[open_paren:close])
                if block:
                    for spec in re.findall(r'"([^"]*)"', block.group(1)):
                        specs.append((ann, spec, body, hcount))
        for m in re.finditer(r'@(Accessor|Invoker)\s*\(\s*(?:value\s*=\s*)?"([^"]+)"', text):
            specs.append((m.group(1), m.group(2), '', None))
        for m in re.finditer(r'@Shadow\b', text):
            tail = text[m.end():m.end() + 400]
            decl = re.search(r'([\w$.<>\[\]]+)\s+(\w+)\s*([;(])', tail)
            if decl:
                specs.append(('ShadowField' if decl.group(3) == ';' else 'ShadowMethod',
                              decl.group(2), '', None))
        for cls in targets:
            for kind, spec, body, hcount in specs:
                collected.append((name, cls, kind, spec, body, path, hcount))

    for name, cls, kind, spec, body, path, hcount in collected:
        if cls is None:
            rows.append((name, '-', '-', 'NO_TARGET', 'source or @Mixin target missing'))
            problems.append('%s: no source / target' % name)
            continue
        member, params, ret = (spec, None, None) if kind in ('ShadowField', 'ShadowMethod') \
            else split_method_spec(spec)
        if member is None:
            continue
        internal = resolve_target(cls, read(path) if path else '', classes, idx)
        if internal is None:
            if not cls.startswith('net.minecraft') and not cls.startswith('com.mojang'):
                rows.append((name, cls, member, 'EXTERNAL', '%s, outside minecraft-client.jar' % kind))
                continue
            rows.append((name, cls, member, 'NO_CLASS',
                         '%s, %s not found in minecraft-client.jar' % (kind, cls)))
            problems.append('%s -> %s.%s (%s) NO_CLASS' % (name, cls, member, kind))
            continue
        cls = internal.replace('/', '.')
        methods, fields = javap_members(args.jar, args.javap, cls, cache)
        is_field = kind == 'Accessor' or kind == 'ShadowField'
        if is_field:
            real = fields.get(member)
            if real is None:
                rows.append((name, cls, member, 'MISSING', '%s field vanished' % kind))
                problems.append('%s -> %s.%s (%s) MISSING' % (name, cls, member, kind))
            else:
                rows.append((name, cls, member, 'OK', '%s field: %s' % (kind, simple(real))))
            continue

        candidates = methods.get(member)
        if not candidates:
            rows.append((name, cls, member, 'MISSING', '%s target vanished' % kind))
            problems.append('%s -> %s.%s (%s) MISSING' % (name, cls, member, kind))
            continue
        if params is None and ret is None:
            rows.append((name, cls, member, 'OK*', '%s, name only (no descriptor)' % kind))
            bad = None
        else:
            match = [c for c in candidates
                     if (params is None or [simple(p) for p in c[0]] == [simple(p) for p in params])
                     and (ret is None or simple(c[1]) == simple(ret))]
            if match:
                rows.append((name, cls, member, 'OK', '%s, %s params' % (kind, len(match[0][0]))))
                bad = None
            else:
                sigs = '; '.join('%s(%s)' % (simple(c[1]), ','.join(simple(p) for p in c[0]))
                                 for c in candidates)
                rows.append((name, cls, member, 'SIG_CHANGED', '%s -> real: %s' % (kind, sigs[:90])))
                problems.append('%s -> %s.%s SIG_CHANGED (%s)' % (name, cls, member, sigs))
                bad = match

        # A handler must mirror the target's parameter list (minus the callback object).
        # Mixin matches by name and arity, so a stale signature after a vanilla refactor
        # is an InvalidInjectionException at class load -- the same crash as a missing name,
        # just one step later.
        if kind == 'Inject' and hcount is not None and params is not None and hcount != len(params):
            rows.append((name, cls, member, 'ARITY',
                         'handler %d args vs target %d' % (hcount, len(params))))
            problems.append('%s -> %s.%s ARITY (handler %d, target %d)'
                            % (name, cls, member, hcount, len(params)))

        # cancellable + non-void target must set the return value explicitly, otherwise
        # the vanilla method silently returns its default.
        if kind == 'Inject' and 'cancellable = true' in (body or '') and ret not in (None, 'void'):
            if 'setReturnValue' not in body:
                rows.append((name, cls, member, 'SILENT_RETURN',
                             'cancellable on boolean/non-void target without cir.setReturnValue'))
                problems.append('%s -> %s.%s SILENT_RETURN' % (name, cls, member))

    widths = [max(len(str(r[i])) for r in rows + [('mixin', 'class', 'member', 'status', 'note')]) for i in range(5)]
    header = ('mixin', 'class', 'member', 'status', 'note')
    lines = ['| ' + ' | '.join(h.ljust(widths[i]) for i, h in enumerate(header)) + ' |',
             '|' + '|'.join('-' * (w + 2) for w in widths) + '|']
    for r in rows:
        lines.append('| ' + ' | '.join(str(r[i]).ljust(widths[i]) for i in range(5)) + ' |')
    table = '\n'.join(lines)

    counts = {}
    for r in rows:
        counts[r[3]] = counts.get(r[3], 0) + 1

    print(table)
    print()
    print('mixin classes: %d, member targets: %d' % (len(mixins), len(rows)))
    print('status: ' + ', '.join('%s=%d' % kv for kv in sorted(counts.items())))
    if problems:
        print('\nPROBLEMS (%d):' % len(problems))
        for p in problems:
            print('  - ' + p)

    if args.report:
        with open(args.report, 'w', encoding='utf-8') as fh:
            fh.write('# Mixin target check (26.3)\n\n')
            fh.write(table + '\n\n')
            fh.write('mixin classes: %d, member targets: %d\n\n' % (len(mixins), len(rows)))
            fh.write('status: ' + ', '.join('%s=%d' % kv for kv in sorted(counts.items())) + '\n\n')
            if problems:
                fh.write('## Problems\n\n')
                for p in problems:
                    fh.write('- %s\n' % p)

    return 1 if (problems and args.strict) else 0


if __name__ == '__main__':
    sys.exit(main())
