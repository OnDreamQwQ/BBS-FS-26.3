#!/usr/bin/env python3
"""Static check of Mixin injection targets against the Minecraft jar.

Why this exists
---------------
A mixin target name is a *string*. javac never checks it, and this project builds against
Mojang names with no tiny-remapper refmap, so the name has to be literally right in the
official namespace. Consequences of a wrong target:

  * method missing        -> InvalidInjectionException at class load: a crash before the main
                             menu (how MinecraftClientMixin#doAttack died on 26.3 -> startAttack)
  * return type changed   -> @Inject sticks but control flow is wrong; with cancellable=true and
                             no cir.setReturnValue() the vanilla method returns its default and
                             the action silently does nothing
  * param list changed    -> @ModifyVariable/@ModifyArg locals shift, values land in the wrong
                             slot; no exception, wrong numbers
  * handler arity off     -> InvalidInjectionException at load

None of that is visible to the compiler or to a grep count, so it is checked here, statically,
and wired into CI next to check-source-sync.py.

Members are resolved through the superclass chain because @Inject targets may be inherited;
javap -p alone would report those as MISSING and drown the real breakage.

Exit status: 0 clean, 1 problems (CI fails), 2 tool error.
"""

import argparse
import json
import os
import re
import subprocess
import sys
import zipfile

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))

PRIMITIVE = {
    'V': 'void', 'Z': 'boolean', 'B': 'byte', 'C': 'char', 'S': 'short',
    'I': 'int', 'J': 'long', 'F': 'float', 'D': 'double',
}

MEMBER_ANNOTATIONS = ('Inject', 'Redirect', 'ModifyVariable', 'ModifyArg', 'ModifyConstant')
JAVA_LANG = ('java.lang.Object',)


def read(path):
    with open(path, encoding='utf-8', errors='replace') as fh:
        return fh.read()


def balanced(text, open_index):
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
        elif c == '"':
            i += 1
            while i < len(text) and text[i] != '"':
                if text[i] == '\\':
                    i += 1
                i += 1
        i += 1
    return -1


def body_after(text, index):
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
    spec = spec.strip()
    if not spec:
        return None, None, None
    if '(' in spec:
        name, desc = spec.split('(', 1)
        params, ret = parse_descriptor('(' + desc)
        return name.strip(), params, ret
    return spec, None, None


def mixin_files():
    found = {}
    for resources in ('src/main/resources', 'src/client/resources'):
        base = os.path.join(ROOT, resources)
        if not os.path.isdir(base):
            continue
        for name in sorted(os.listdir(base)):
            if not name.endswith('.mixins.json'):
                continue
            data = json.loads(read(os.path.join(base, name)))
            pkg = data.get('package', '')
            for key in ('mixins', 'client', 'server'):
                entries = data.get(key) or []
                if not isinstance(entries, list):
                    continue
                for cls in entries:
                    fqn = (pkg + '.' + cls) if pkg and not cls.startswith(pkg) else cls
                    rel = fqn.replace('.', os.sep) + '.java'
                    for src in ('main', 'client'):
                        candidate = os.path.join(ROOT, 'src', src, 'java', rel)
                        if os.path.isfile(candidate):
                            found[fqn] = candidate
                            break
                    else:
                        found.setdefault(fqn, None)
    return found


class Jar:
    def __init__(self, path, javap):
        self.path = path
        self.javap = javap
        # zipfile rather than `jar tf`: the CI image has no JDK bin on PATH beyond javap itself.
        with zipfile.ZipFile(path) as zf:
            names = [n for n in zf.namelist() if n.endswith('.class')]
        self.classes = set(n[:-6] for n in names)
        self._cache = {}

    def declared(self, cls):
        if cls in self._cache:
            return self._cache[cls]
        res = subprocess.run([self.javap, '-p', '-classpath', self.path, cls],
                             capture_output=True, text=True)
        members, parent = {}, None
        if res.returncode == 0:
            for line in res.stdout.splitlines():
                if parent is None:
                    m = re.search(r'extends\s+([\w.$]+)', line)
                    if m:
                        parent = m.group(1)
                line = line.strip()
                if not line.endswith(';'):
                    continue
                if '(' not in line:
                    # fields matter too: @Shadow/@Accessor on a field is resolved here
                    bits = line[:-1].split()
                    if len(bits) >= 2 and bits[-2] not in ('public', 'private', 'protected', 'static', 'final'):
                        members.setdefault(bits[-1], []).append(([], bits[-2], cls))
                    continue
                head = line[:-1].split('(', 1)[0]
                bits = head.split()
                if len(bits) < 2:
                    continue
                ret, name = bits[-2], bits[-1]
                # javap prints constructors as `public pkg.Cls(args)`: one name token whose last
                # segment equals the simple class name. Register them as <init> so @Inject(target=
                # "<init>") resolves instead of reporting a false MISSING.
                if (len(bits) == 2 and bits[-1].split('.')[-1] == cls.split('.')[-1]):
                    ret, name = cls.split('.')[-1], '<init>'
                if ret in ('public', 'private', 'protected', 'static', 'final', 'abstract'):
                    continue
                params = line[:-1].split('(', 1)[1].rsplit(')', 1)[0]
                plist = [p.strip() for p in params.split(',') if p.strip()]
                members.setdefault(name, []).append((plist, ret, cls))
        self._cache[cls] = (members, parent)
        return members, parent

    def lookup(self, cls, member, depth=0):
        """Members named `member` from cls up the superclass chain."""
        if depth > 8 or cls in JAVA_LANG:
            return []
        members, parent = self.declared(cls)
        found = members.get(member)
        if found:
            return found
        if parent:
            return self.lookup(parent, member, depth + 1)
        return []

    def has(self, cls):
        return cls.replace('.', '/') in self.classes


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--jar', default=os.path.join(
        os.path.expanduser('~'), '.gradle', 'caches', 'fabric-loom', '26.3', 'minecraft-client.jar'))
    ap.add_argument('--javap', default='javap')
    ap.add_argument('--report', default=None)
    ap.add_argument('--budget', type=int, default=None,
                    help='tolerated outstanding problem count; CI fails only when it grows')
    ap.add_argument('--budget-file', default=os.path.join(ROOT, '.mixin-target-budget'))
    args = ap.parse_args()

    if not os.path.isfile(args.jar):
        print('error: jar not found: %s' % args.jar, file=sys.stderr)
        return 2

    jar = Jar(args.jar, args.javap)
    mixins = mixin_files()
    rows, problems = [], []

    for name, path in sorted(mixins.items()):
        if not path:
            rows.append((name, '-', '-', 'NO_SOURCE', 'in mixins.json, source not found'))
            problems.append('%s: source missing' % name)
            continue
        text = read(path)
        # strip comments first: javadoc in this codebase mentions annotations like {@code @Shadow},
        # and a regex that sees those invents targets that the class never declares
        text = re.sub(r'/\*.*?\*/', '', text, flags=re.S)
        text = re.sub(r'//[^\n]*', '', text)
        # @Mixin uses the simple name from an import in almost every file, so the package has
        # to come from the import list; a bare simple name would look like a missing class.
        imports = {}
        for imp in re.findall(r'^\s*import\s+([\w.]+);', text, re.M):
            imports[imp.rsplit('.', 1)[-1]] = imp
        targets = []
        for blob in re.findall(r'@Mixin\s*\(([^)]*)\)', text):
            raw = re.findall(r'([\w.$]+)\.class', blob) + re.findall(r'targets\s*=\s*"([^"]+)"', blob)
            for t in raw:
                targets.append(imports.get(t, t))
        if not targets:
            rows.append((name, '-', '-', 'NO_TARGET', '@Mixin target not parsed'))
            problems.append('%s: no @Mixin target' % name)
            continue

        specs = []
        for ann in MEMBER_ANNOTATIONS:
            for m in re.finditer(r'@%s\s*\(' % ann, text):
                open_paren = text.index('(', m.start())
                close = balanced(text, open_paren)
                args_text = text[open_paren:close]
                body = body_after(text, close)
                for spec in re.findall(r'method\s*=\s*"([^"]*)"', args_text):
                    specs.append((ann, spec, body))
                block = re.search(r'method\s*=\s*\{([^}]*)\}', args_text)
                if block:
                    for spec in re.findall(r'"([^"]*)"', block.group(1)):
                        specs.append((ann, spec, body))
        for m in re.finditer(r'@(Accessor|Invoker)\s*\(\s*(?:value\s*=\s*)?"([^"]+)"', text):
            specs.append((m.group(1), m.group(2), ''))
        for m in re.finditer(r'@Shadow\b', text):
            tail = text[m.end():m.end() + 400]
            decl = re.search(r'([\w$.<>\[\]]+)\s+(\w+)\s*[;(]', tail)
            if decl:
                specs.append(('Shadow', decl.group(2), ''))

        for cls in targets:
            if not jar.has(cls):
                rows.append((name, cls, '-', 'EXTERNAL', 'not in minecraft-client.jar'))
                continue
            for kind, spec, body in specs:
                member, params, ret = split_method_spec(spec)
                if member is None:
                    continue
                if kind == 'Shadow' and ret is None:
                    member, params, ret = spec, None, None
                cands = jar.lookup(cls, member)
                if not cands:
                    rows.append((name, cls, member, 'MISSING', '%s target vanished' % kind))
                    problems.append('%s -> %s.%s (%s) MISSING' % (name, cls, member, kind))
                    continue
                if params is None and ret is None:
                    rows.append((name, cls, member, 'OK*', '%s, name only' % kind))
                else:
                    match = [c for c in cands
                             if (params is None or len(c[0]) == len(params)) and (ret is None or c[1] == ret)]
                    if match:
                        rows.append((name, cls, member, 'OK', '%s on %s' % (kind, match[0][2].rsplit('.', 1)[-1])))
                    else:
                        sigs = '; '.join('%s(%s)' % (c[1], ','.join(c[0])) for c in cands)
                        rows.append((name, cls, member, 'SIG_CHANGED', '%s -> real: %s' % (kind, sigs[:100])))
                        problems.append('%s -> %s.%s SIG_CHANGED (%s)' % (name, cls, member, sigs))

                if kind == 'Inject' and 'cancellable = true' in (body or '') and ret not in (None, 'void'):
                    if 'setReturnValue' not in body:
                        rows.append((name, cls, member, 'SILENT_RETURN',
                                     'cancellable on non-void target, no cir.setReturnValue'))
                        problems.append('%s -> %s.%s SILENT_RETURN' % (name, cls, member))

    widths = [max(len(str(r[i])) for r in rows + [('mixin', 'class', 'member', 'status', 'note')])
              for i in range(5)]
    header = ('mixin', 'class', 'member', 'status', 'note')
    lines = ['| ' + ' | '.join(h.ljust(widths[i]) for i, h in enumerate(header)) + ' |',
             '|' + '|'.join('-' * (w + 2) for w in widths) + '|']
    for r in rows:
        lines.append('| ' + ' | '.join(str(r[i]).ljust(widths[i]) for i in range(5)) + ' |')
    table = '\n'.join(lines)

    counts = {}
    for r in rows:
        counts[r[3]] = counts.get(r[3], 0) + 1

    print('mixin classes: %d, member targets: %d' % (len(mixins), len(rows)))
    print('status: ' + ', '.join('%s=%d' % kv for kv in sorted(counts.items())))
    print('problems by kind: ' + ', '.join(
        '%s=%d' % (k, sum(1 for x in problems if k in x)) for k in ('MISSING', 'SIG_CHANGED', 'SILENT_RETURN')))
    if problems:
        print('\nPROBLEMS (%d):' % len(problems))
        for p in problems:
            print('  - ' + p)

    if args.report:
        with open(args.report, 'w', encoding='utf-8') as fh:
            fh.write('# Mixin target check (26.3)\n\n' + table + '\n\n')
            fh.write('mixin classes: %d, member targets: %d\n\n' % (len(mixins), len(rows)))
            fh.write('status: ' + ', '.join('%s=%d' % kv for kv in sorted(counts.items())) + '\n\n')
            if problems:
                fh.write('## Problems\n\n')
                for p in problems:
                    fh.write('- %s\n' % p)

    # A ratchet, not a pass: the tolerated count only goes down, and CI turns red the moment a
    # new broken target appears. Burning the backlog down is batch work; calling it fine is not.
    if args.budget is None and os.path.isfile(args.budget_file):
        try:
            args.budget = int(read(args.budget_file).strip() or '0')
        except ValueError:
            args.budget = None
    if problems and args.budget is not None:
        print('\nbudget: %d outstanding, %d tolerated' % (len(problems), args.budget))
        return 0 if len(problems) <= args.budget else 1
    return 1 if problems else 0


if __name__ == '__main__':
    sys.exit(main())
