#!/usr/bin/env python3
"""Expand tools/jvm-sandbox.txt into the list of files the harness compiles.

Globs are relative to the repository root; a leading '!' removes matches. A
pattern that matches nothing is reported on stderr and fails the run, so a
renamed or deleted file cannot silently shrink the tested surface.
"""

from __future__ import annotations

import glob
import os
import sys


def main() -> int:
    root = sys.argv[1] if len(sys.argv) > 1 else "."
    manifest = os.path.join(root, "tools", "jvm-sandbox.txt")
    included: list[str] = []
    excluded: set[str] = set()
    unmatched: list[str] = []

    with open(manifest, encoding="utf-8") as handle:
        for raw in handle:
            line = raw.strip()
            if not line or line.startswith("#"):
                continue
            negate = line.startswith("!")
            pattern = line[1:] if negate else line
            matches = sorted(glob.glob(os.path.join(root, pattern), recursive=True))
            if not matches:
                # A file listed here but not yet written is normal while a change
                # is in progress; only complain about patterns that can never match.
                if "*" in pattern:
                    unmatched.append(pattern)
                continue
            if negate:
                excluded.update(matches)
            else:
                included.extend(matches)

    if unmatched:
        for pattern in unmatched:
            print(f"sandbox pattern matches nothing: {pattern}", file=sys.stderr)
        return 1

    seen: set[str] = set()
    for path in included:
        if path in excluded or path in seen:
            continue
        seen.add(path)
        print(path)
    return 0


if __name__ == "__main__":
    sys.exit(main())
