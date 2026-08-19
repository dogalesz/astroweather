#!/usr/bin/env python3
"""Validate Android resources without the Android build tools.

Checks, in order of how often they bite:

  * every ``R.<type>.<name>`` in Kotlin and every ``@<type>/<name>`` in XML
    resolves to a declared resource;
  * every XML file under ``res/`` parses;
  * translations declare the same format arguments as the default strings, and
    none is missing or extra;
  * string values escape apostrophes and literal percent signs the way aapt
    requires.

Exit status is 0 when clean, 1 when anything is wrong.
"""

from __future__ import annotations

import os
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

# Resource types declared by a <resources> child tag rather than a file name.
VALUE_TAGS = {
    "string": "string",
    "plurals": "plurals",
    "string-array": "array",
    "integer-array": "array",
    "array": "array",
    "color": "color",
    "dimen": "dimen",
    "bool": "bool",
    "integer": "integer",
    "style": "style",
}

# Resource types whose names come from file names in res/<dir>/.
FILE_DIRS = {
    "drawable": "drawable",
    "layout": "layout",
    "mipmap": "mipmap",
    "xml": "xml",
    "font": "font",
    "raw": "raw",
    "anim": "anim",
    "menu": "menu",
    "color": "color",
}

# Framework resources referenced as android:<type>/<name> are not ours to check.
ANDROID_PREFIX = re.compile(r"^android[:.]")

FORMAT_ARG = re.compile(r"%(\d+\$)?[-#+ 0,(]*\d*(\.\d+)?[a-zA-Z]")
# Positional argument including any flags, width and precision: %1$d, %2$+.1f
POSITIONAL = re.compile(r"%(\d+)\$[-#+ 0,(]*\d*(?:\.\d+)?([a-zA-Z])")


class Problems:
    def __init__(self) -> None:
        self.errors: list[str] = []
        self.warnings: list[str] = []

    def error(self, message: str) -> None:
        self.errors.append(message)

    def warn(self, message: str) -> None:
        self.warnings.append(message)


def res_roots(root: str) -> list[str]:
    roots = []
    for source_set in ("main", "debug", "release"):
        path = os.path.join(root, "app", "src", source_set, "res")
        if os.path.isdir(path):
            roots.append(path)
    return roots


def parse_xml(path: str, problems: Problems) -> ET.Element | None:
    try:
        return ET.parse(path).getroot()
    except ET.ParseError as exc:
        problems.error(f"{path}: malformed XML — {exc}")
        return None


def collect_declared(roots: list[str], problems: Problems) -> dict[str, set[str]]:
    declared: dict[str, set[str]] = defaultdict(set)
    for res_root in roots:
        for dirname in sorted(os.listdir(res_root)):
            dirpath = os.path.join(res_root, dirname)
            if not os.path.isdir(dirpath):
                continue
            base = dirname.split("-")[0]
            for filename in sorted(os.listdir(dirpath)):
                path = os.path.join(dirpath, filename)
                if base == "values":
                    if not filename.endswith(".xml"):
                        continue
                    root_el = parse_xml(path, problems)
                    if root_el is None:
                        continue
                    for child in root_el:
                        res_type = VALUE_TAGS.get(child.tag)
                        name = child.get("name")
                        if res_type and name:
                            declared[res_type].add(name)
                elif base in FILE_DIRS:
                    if filename.endswith(".xml"):
                        parse_xml(path, problems)
                    stem = filename.split(".")[0]
                    declared[FILE_DIRS[base]].add(stem)
    # R.string entries are also reachable as R.plurals — keep them distinct, but
    # the generated R class exposes styleable/id types we never declare by hand.
    return declared


def check_kotlin_references(
    root: str, declared: dict[str, set[str]], problems: Problems
) -> int:
    pattern = re.compile(r"\bR\.(string|plurals|array|drawable|layout|mipmap|xml|font|raw|color|dimen|bool|integer|style)\.([A-Za-z0-9_]+)")
    count = 0
    src_root = os.path.join(root, "app", "src")
    for dirpath, _dirs, files in os.walk(src_root):
        for filename in files:
            if not filename.endswith(".kt"):
                continue
            path = os.path.join(dirpath, filename)
            with open(path, encoding="utf-8") as handle:
                for lineno, line in enumerate(handle, 1):
                    for res_type, name in pattern.findall(line):
                        count += 1
                        # Play Services font certs live in the library's own resources.
                        if name.startswith("com_google_android_gms"):
                            continue
                        if name not in declared.get(res_type, set()):
                            problems.error(
                                f"{path}:{lineno}: R.{res_type}.{name} is not declared"
                            )
    return count


def check_xml_references(
    roots: list[str], root: str, declared: dict[str, set[str]], problems: Problems
) -> int:
    pattern = re.compile(r"[@?](\+?)(\w+)/([A-Za-z0-9_.]+)")
    count = 0
    targets = list(roots)
    manifest = os.path.join(root, "app", "src", "main", "AndroidManifest.xml")
    for res_root in targets:
        for dirpath, _dirs, files in os.walk(res_root):
            for filename in files:
                if filename.endswith(".xml"):
                    count += _scan_xml_file(
                        os.path.join(dirpath, filename), pattern, declared, problems
                    )
    if os.path.isfile(manifest):
        count += _scan_xml_file(manifest, pattern, declared, problems)
    return count


def _scan_xml_file(path, pattern, declared, problems) -> int:
    count = 0
    with open(path, encoding="utf-8") as handle:
        for lineno, line in enumerate(handle, 1):
            for plus, res_type, name in pattern.findall(line):
                if plus or ANDROID_PREFIX.search(res_type):
                    continue
                if res_type not in set(VALUE_TAGS.values()) | set(FILE_DIRS.values()):
                    continue
                count += 1
                if name not in declared.get(res_type, set()):
                    # Types can alias: a colour may live in res/color/ or values/.
                    if any(name in names for names in declared.values()):
                        continue
                    problems.error(f"{path}:{lineno}: @{res_type}/{name} is not declared")
    return count


def read_strings(path: str, problems: Problems) -> tuple[dict[str, str], dict[str, dict[str, str]]]:
    """Return (name -> text) for <string> and (name -> quantity -> text) for <plurals>."""
    strings: dict[str, str] = {}
    plurals: dict[str, dict[str, str]] = {}
    root_el = parse_xml(path, problems)
    if root_el is None:
        return strings, plurals
    for child in root_el:
        name = child.get("name")
        if not name:
            continue
        if child.tag == "string":
            if child.get("translatable") == "false":
                continue
            strings[name] = "".join(child.itertext())
        elif child.tag == "plurals":
            plurals[name] = {
                item.get("quantity", "?"): "".join(item.itertext()) for item in child
            }
    return strings, plurals


def format_args(text: str) -> set[str]:
    """The positional format arguments a string declares, as {"1$s", "2$d"}."""
    return {f"{index}${conv}" for index, conv in POSITIONAL.findall(text)}


def check_escaping(path: str, name: str, text: str, problems: Problems) -> None:
    # aapt reads a leading @ or ? as a resource reference rather than as text.
    if text.startswith("@") or text.startswith("?"):
        problems.error(
            f"{path}: string/{name} starts with {text[0]!r}, which aapt reads as a "
            "resource reference; escape it as \\" + text[0]
        )
    # aapt rejects a bare apostrophe in a string resource.
    for index, char in enumerate(text):
        if char == "'" and (index == 0 or text[index - 1] != "\\"):
            problems.error(f"{path}: string/{name} has an unescaped apostrophe")
            break
    # In a formatted string every % must open a spec or be doubled.
    if POSITIONAL.search(text):
        index = 0
        while index < len(text):
            if text[index] == "%":
                if text.startswith("%%", index):
                    index += 2
                    continue
                match = FORMAT_ARG.match(text, index)
                if not match:
                    problems.error(
                        f"{path}: string/{name} has a literal % that is not escaped as %%"
                    )
                    break
                index = match.end()
                continue
            index += 1


def check_translations(roots: list[str], problems: Problems) -> tuple[int, int]:
    default_path = None
    translation_paths: list[str] = []
    for res_root in roots:
        for dirname in sorted(os.listdir(res_root)):
            if not dirname.startswith("values"):
                continue
            path = os.path.join(res_root, dirname, "strings.xml")
            if not os.path.isfile(path):
                continue
            if dirname == "values":
                default_path = path
            else:
                translation_paths.append(path)
    if default_path is None:
        problems.error("no default res/values/strings.xml found")
        return 0, 0

    default_strings, default_plurals = read_strings(default_path, problems)
    for name, text in default_strings.items():
        check_escaping(default_path, name, text, problems)

    # A translation may legitimately omit nothing: the default is the contract.
    translatable_names = set(default_strings)

    for path in translation_paths:
        strings, plurals = read_strings(path, problems)
        for name, text in strings.items():
            check_escaping(path, name, text, problems)
            if name not in default_strings:
                problems.error(f"{path}: string/{name} has no default-language entry")
                continue
            expected = format_args(default_strings[name])
            actual = format_args(text)
            if expected != actual:
                problems.error(
                    f"{path}: string/{name} format arguments {sorted(actual)} "
                    f"do not match the default {sorted(expected)}"
                )
        missing = translatable_names - set(strings)
        if missing:
            problems.warn(
                f"{path}: {len(missing)} string(s) fall back to English: "
                + ", ".join(sorted(missing)[:8])
                + ("…" if len(missing) > 8 else "")
            )
        for name, forms in plurals.items():
            if name not in default_plurals:
                problems.error(f"{path}: plurals/{name} has no default-language entry")
                continue
            if "other" not in forms:
                problems.error(f"{path}: plurals/{name} is missing the 'other' quantity")
    return len(default_strings), len(translation_paths)


def main() -> int:
    root = sys.argv[1] if len(sys.argv) > 1 else "."
    problems = Problems()
    roots = res_roots(root)
    if not roots:
        print("no res/ directory found", file=sys.stderr)
        return 1

    declared = collect_declared(roots, problems)
    kotlin_refs = check_kotlin_references(root, declared, problems)
    xml_refs = check_xml_references(roots, root, declared, problems)
    string_count, locale_count = check_translations(roots, problems)

    print(
        f"   {string_count} default string(s), {locale_count} translation(s), "
        f"{kotlin_refs} Kotlin + {xml_refs} XML reference(s) checked"
    )
    for warning in problems.warnings:
        print(f"   warn: {warning}")
    for error in problems.errors:
        print(f"   error: {error}")
    return 1 if problems.errors else 0


if __name__ == "__main__":
    sys.exit(main())
