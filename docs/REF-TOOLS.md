# Reference-port tooling (`tools/ref/`)

Four small scripts that answer "is this file actually portable?" **without a Gradle run**.
Every one of them reads the BBS2 reference tree and this repo side by side and prints only
what disagrees. They exist because CI is the only compiler here: each expensive round trip
used to cost ~60 s and one commit.

    python tools/ref/closure.py      <ref-relative path or dir> ...
    python tools/ref/missingsibling.py <ref-relative dir> ...
    python tools/ref/drift.py        <ref-relative path> ...
    python tools/ref/copyref.py      <ref-relative path or dir> ...
    python tools/ref/membercheck.py  <ref-relative path> ...

All of them resolve the repo root from their own location (`tools/ref/` → repo root), so run
them from anywhere. The reference tree defaults to `<repo-parent>/_tmp/_ref/bbs244_sources`
and can be pointed elsewhere with `BBS2_REF=/path/to/bbs244_sources`. Paths given on the
command line are **ref-relative**, e.g. `mchorse/bbs_mod/film/capture` or
`mchorse/bbs_mod/ui/film/blocks/UIBlockClip.java`. A directory expands to every `*.java`
under it.

## What each one catches

**`closure.py`** — for each given file, the imports that point into our own namespace
(`mchorse.bbs_mod.*`, `com.afrobama.*`, `com.blenderbridge.*`, `com.davincilink.*`) but whose
target class does not exist in this repo. This is the first check after a copy, and it is
purely textual: it sees imports, nothing else.

**`missingsibling.py`** — the blind spot `closure.py` has. Same-package references are
unqualified, so a file that uses `GuiRecordingClip` without importing it looks clean to the
import checker while javac fails 30 times. This walks each file's capitalised identifiers,
and reports the ones that resolve to neither the file's package nor any import **but do exist
in the reference tree**. That is what "the ref has it, we never copied it" looks like.
The `actions/types` disaster (34 of 46 errors) was invisible to `closure.py` for exactly this
reason.

**`drift.py`** — the important one. For a copied file, take each own-namespace import, compare
the reference version of that class against the repo version, and report members the reference
version declares but ours does not, **restricted to names the new file actually mentions**.
This is the difference between "we forgot a file" and "our fork changed the class's shape":
`EntityState` is the second kind. Everything this prints is a compile error after the next
push.

**`membercheck.py`** — weaker cousin of `drift.py` for static calls written as
`Class.member(...)`: it reports a `Class` whose repo file contains no such member. Useful when
the class is not imported (fully-qualified call) and `drift.py` therefore skips it. It has a
JDK allow-list to stay quiet about `Math`, `Objects` and friends.

**`copyref.py`** — copies ref-relative files or whole directories into
`src/client/java/`, creating directories and preserving bytes. Refuses nothing; it is the
mechanical half of a port batch, so reviewing the diff afterwards is on you.

## Working order for a batch

1. `copyref.py` the directory or the explicit file list.
2. `closure.py` — missing imports. Copy those too, or note them.
3. `missingsibling.py` on the same set — missing same-package classes.
4. `drift.py` — members our fork does not have. Classify each: additive (port the member)
   or design conflict (`EntityState`: adapt the ported file to our shape, never the reverse).
5. Commit **with the tool results pasted into the message**, so the next person can tell a
   green CI run from an unverified one.

## What these do not do

They parse Java text, not Java. They know nothing about overload resolution, generics
inference, `@Mixin` target validity, or whether the vanilla API behind an accessor still
has the field name. A clean run of all four means "no missing declarations I can see", not
"it compiles". CI stays the judge.

Measured on this port: 1022 → 870 → 818 → 756 errors, with `drift.py` naming the responsible
symbols for every batch after the first.

## parse_log.py — turning a CI run into a worklist

gh run view <id> --log prints the javac output twice (the mixin-targets job compiles
the same sources again) and splits each message over three lines (rror: header, then
symbol:, then location:). Grepping that log therefore counts every problem twice and
never says *what* is missing. 	ools/ref/parse_log.py rebuilds the records and folds the
duplicates:

    python tools/ref/parse_log.py                    # newest run on this branch
    python tools/ref/parse_log.py 48786078804        # one specific run
    python tools/ref/parse_log.py --log _tmp/full.log  # a log already on disk

It writes _tmp/errs.json (one entry per {file, line, msg, symbol, location}, ile
relative to src/) and prints the worst files plus the most frequent symbols. That is the
list the batches are built from: "missing class" clusters go to missingsibling.py, member
drift inside an existing class goes to drift.py, and a symbol that only *sounds* like it
should exist goes to 	oteapi.py before anyone copies it.
