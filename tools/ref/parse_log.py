"""Turn a GitHub Actions verify run into a deduplicated "file:line -> symbol" table.

Why this exists
---------------
`gh run view <id> --log` prints javac output twice (once for the `mixin-targets`
job and once for the real `compileClientJava` job) and splits every message over
several lines (`error:` header, then `symbol:` / `location:`). Counting with
grep therefore overstates every problem by roughly 2x and never shows the type
of the missing symbol. This script rebuilds the records and deduplicates them.

Usage
-----
    # newest run on the current branch
    python tools/ref/parse_log.py

    # a specific run id (downloads the log itself via gh)
    python tools/ref/parse_log.py 48785832135

    # a log file that is already on disk (no gh call)
    python tools/ref/parse_log.py --log _tmp/full.log

Output
------
* `_tmp/errs.json` — every unique record as
  `{file, line, msg, symbol, location}`, `file` relative to `src/`.
* on stdout: the record count, the worst files, and the most frequent symbols.

Requires `gh` to be authenticated when a run id is given.
"""

import collections
import json
import os
import re
import subprocess
import sys

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
OUT = os.path.join(os.path.dirname(REPO), "_tmp", "errs.json")

# "job\tstep\t2026-12-11T12:49:05.1581109Z <javac line>"
PREFIX = re.compile(r"^[^\t]*\t[^\t]*\t\S+Z (.*)$")
HEADER = re.compile(r"^(/.*?\.java):(\d+): error: (.*)$")
SYMBOL = re.compile(r"symbol:\s+(.*)$")
LOCATION = re.compile(r"location:\s+(.*)$")
CONTINUATION = ("required:", "found:", "reason:")


def fetch(run_id):
    args = ["gh", "run", "view", str(run_id), "--log"] if run_id else ["gh", "run", "view", "--log"]
    return subprocess.run(args, capture_output=True, text=True, encoding="utf-8", errors="replace").stdout.splitlines()


def parse(lines):
    records = []
    current = None

    for raw in lines:
        match = PREFIX.match(raw)
        body = match.group(1) if match else raw
        body = re.sub(r"^\s{1,4}", "", body)

        header = HEADER.match(body)

        if header:
            current = {
                "file": header.group(1).split("/src/")[-1],
                "line": int(header.group(2)),
                "msg": header.group(3),
                "symbol": None,
                "location": None,
            }
            records.append(current)
            continue

        if current is None:
            continue

        symbol = SYMBOL.match(body)

        if symbol:
            current["symbol"] = symbol.group(1).strip()
            continue

        location = LOCATION.match(body)

        if location:
            current["location"] = location.group(1).strip()
            continue

        if body.startswith(CONTINUATION):
            current["msg"] += " | " + body.strip()

    unique = []
    seen = set()

    for record in records:
        key = (record["file"], record["line"], record["symbol"], record["msg"][:50])

        if key in seen:
            continue

        seen.add(key)
        unique.append(record)

    return unique


def main(argv):
    log_path = None
    run_id = None

    index = 0

    while index < len(argv):
        if argv[index] == "--log":
            log_path = argv[index + 1]
            index += 2
        else:
            run_id = argv[index]
            index += 1

    if log_path:
        with open(log_path, encoding="utf-8", errors="replace") as stream:
            lines = stream.read().splitlines()
    else:
        lines = fetch(run_id)

    unique = parse(lines)

    os.makedirs(os.path.dirname(OUT), exist_ok=True)

    with open(OUT, "w", encoding="utf-8") as stream:
        json.dump(unique, stream, ensure_ascii=False, indent=1)

    print("records", len(unique), "->", OUT)

    by_file = collections.Counter(record["file"] for record in unique)

    print("=== worst files ===")

    for name, count in by_file.most_common(15):
        print(count, name)

    by_symbol = collections.Counter(record["symbol"] or record["msg"][:50] for record in unique)

    print("=== most frequent symbols ===")

    for name, count in by_symbol.most_common(20):
        print(count, name)


if __name__ == "__main__":
    main(sys.argv[1:])
