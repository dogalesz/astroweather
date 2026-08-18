#!/usr/bin/env python3
"""Kotlin/Compose idiom checks that a resource or syntax pass cannot see.

Each rule here exists because the mistake it catches is invisible until the
Android toolchain runs, and each has actually bitten this codebase:

  * ``by remember { … }`` needs ``androidx.compose.runtime.getValue`` (and
    ``setValue`` for a ``var``). These are operator imports, so the delegating
    name never appears in the body — which means an "unused import" sweep will
    happily delete them and break the build in a way nothing else notices.

  * ``String.format`` and ``"%…".format(…)`` without an explicit ``Locale`` use
    the default one. That is right for text shown to the user and wrong for
    anything parsed back, and Turkish locale rules famously turn ``%d`` output
    into something a later parse rejects. Requiring the locale to be stated
    makes the choice deliberate.

  * A user-facing string literal passed straight to ``Text(`` defeats
    translation. Anything genuinely not translatable can say so with a
    ``// notranslate`` comment on the line.

Exit status is 0 when clean, 1 when anything is wrong.
"""

from __future__ import annotations

import os
import re
import sys

DELEGATION = re.compile(r"\b(va[lr])\s+\w+\s+by\s")
VAR_DELEGATION = re.compile(r"\bvar\s+\w+\s+by\s")
RUNTIME_STAR = "import androidx.compose.runtime.*"
GET_VALUE = "import androidx.compose.runtime.getValue"
SET_VALUE = "import androidx.compose.runtime.setValue"

# "%.1f".format(x) — the extension always uses the default locale — and
# String.format("…") whose first argument is a format string rather than a
# Locale. Matched per occurrence, not per line: one corrected call on a line
# must not excuse an uncorrected one beside it.
FORMAT_EXTENSION = re.compile(r'"[^"\n]*%[^"\n]*"\s*\.format\s*\(')
FORMAT_STATIC = re.compile(r'String\.format\s*\(\s*"')

# Text("literal") or text = "literal", excluding empty strings and single glyphs.
TEXT_LITERAL = re.compile(r'(?:\bText\s*\(\s*|\btext\s*=\s*)"([^"\n]{2,})"')

ALLOWED_LITERALS = {"--:--", "\\u00D7"}


def check_file(path: str, source: str) -> list[str]:
    problems: list[str] = []
    lines = source.split("\n")
    imports = [line for line in lines if line.startswith("import ")]
    body_lines = [line for line in lines if not line.startswith("import ")]
    body = "\n".join(body_lines)
    has_star = any(line.strip() == RUNTIME_STAR for line in imports)

    if not has_star:
        if DELEGATION.search(body) and GET_VALUE not in source:
            problems.append(
                f"{path}: uses `by` delegation but does not import "
                "androidx.compose.runtime.getValue"
            )
        if VAR_DELEGATION.search(body) and SET_VALUE not in source:
            problems.append(
                f"{path}: uses `var … by` delegation but does not import "
                "androidx.compose.runtime.setValue"
            )

    for number, line in enumerate(body_lines, 1):
        if "notranslate" in line:
            continue
        stripped = line.strip()
        if stripped.startswith("//") or stripped.startswith("*"):
            continue

        offenders = len(FORMAT_EXTENSION.findall(line)) + len(FORMAT_STATIC.findall(line))
        for _ in range(offenders):
            problems.append(
                f"{path}:{number}: format call without an explicit Locale"
            )

        for literal in TEXT_LITERAL.findall(line):
            if literal in ALLOWED_LITERALS:
                continue
            # Interpolated values and resource lookups are not raw literals.
            if "$" in literal:
                continue
            problems.append(
                f"{path}:{number}: user-facing literal \"{literal}\" is not a "
                "string resource"
            )

    return problems


def main() -> int:
    root = sys.argv[1] if len(sys.argv) > 1 else "."
    source_root = os.path.join(root, "app", "src", "main", "java")
    problems: list[str] = []
    checked = 0

    for dirpath, _dirs, files in os.walk(source_root):
        for filename in files:
            if not filename.endswith(".kt"):
                continue
            path = os.path.join(dirpath, filename)
            with open(path, encoding="utf-8") as handle:
                problems.extend(check_file(path, handle.read()))
            checked += 1

    print(f"   {checked} file(s) checked, {len(problems)} problem(s)")
    for problem in problems:
        print(f"   error: {problem}")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())
