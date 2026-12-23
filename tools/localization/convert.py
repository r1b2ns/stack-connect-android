#!/usr/bin/env python3
"""Converts the iOS string catalogs into Compose Multiplatform resources.

    python3 tools/localization/convert.py [--ios-repo ../stack-connect]            write the files
    python3 tools/localization/convert.py --check [--ios-repo ../stack-connect]    fail if they are out of date
    python3 tools/localization/convert.py --verify                                 check the committed files only
                                                                                   (no iOS repository needed: CI)

See README.md in this folder for the rules.
"""
import argparse
import hashlib
import json
import pathlib
import re
import sys
import xml.etree.ElementTree as ET
from collections import defaultdict

import system_strings
from completeness import allowed_english, problems_of
from sentence_case import SentenceCase

ROOT = pathlib.Path(__file__).resolve().parents[2]
TOOL = pathlib.Path(__file__).resolve().parent
OUT = ROOT / "shared/core/resources/src/commonMain/composeResources"
TRANSLATIONS = TOOL / "translations"

# (prefix of the resource name, catalog). A key that is in the first one is not repeated.
CATALOGS = [
    ("", "StackConnect/Resources/Localizable.xcstrings"),
    ("widget_", "StackConnectWidget/Localizable.xcstrings"),
    ("notification_", "StackConnectNotificationService/Localizable.xcstrings"),
]

# Compose Multiplatform picks: language + region, then the language alone, then the default. It has no script
# qualifier, so Traditional Chinese is written for each region that reads it; European Portuguese has no region, so
# that every Portuguese-speaking country but Brazil gets it.
LANGUAGES = {
    "en": ["values"],
    "pt-BR": ["values-pt-rBR"],
    "pt-PT": ["values-pt"],
    "es": ["values-es"],
    "es-MX": ["values-es-rMX"],
    "fr": ["values-fr"],
    "de": ["values-de"],
    "it": ["values-it"],
    "nl": ["values-nl"],
    "sv": ["values-sv"],
    "ru": ["values-ru"],
    "ja": ["values-ja"],
    "ko": ["values-ko"],
    "zh-Hant": ["values-zh-rTW", "values-zh-rHK", "values-zh-rMO"],
}
QUANTITIES = ["zero", "one", "two", "few", "many", "other"]
KEYWORDS = set(
    "as break class continue do else false for fun if in interface is null object package return super this throw "
    "true try typealias typeof val var when while abstract assert boolean byte case catch char const default double "
    "enum extends final finally float goto implements import instanceof int long native new private protected public "
    "short static strictfp switch synchronized throws transient void volatile".split()
)
SPECIFIER = re.compile(r"%(?:(\d+)\$)?(@|lld|ld|d|arg|%|#@(\w+)@)")
# Words of the iOS world. A text that keeps one is either reworded in android_overrides.json or listed in
# reviewed.json because it speaks about a product of Apple that the user manages.
IOS_WORDS = re.compile(
    r"Face ID|Touch ID|Optic ID|Keychain|AirDrop|iCloud|Live Activit|Lock Screen|Dynamic Island|iPhone|iPad|"
    r"\biOS\b|Apple ID ›|Spotlight|Siri\b|Shortcuts app"
)


class Problems(list):
    def add(self, text):
        self.append(text)


def convert(text, problems, where, substitutions=()):
    """iOS specifiers to `%N$s` / `%N$d`. Returns the text and its arguments as {position: type}."""
    arguments, counter, out, last = {}, 0, [], 0
    for match in SPECIFIER.finditer(text):
        out.append(text[last:match.start()])
        last = match.end()
        kind = match[2]
        if kind == "%":
            out.append("%")
            continue
        if match[3]:
            position, letter = substitutions[match[3]], "s"
        else:
            counter += 0 if match[1] else 1
            position = int(match[1]) if match[1] else counter
            letter = "s" if kind == "@" else "d"
        if arguments.get(position, letter) != letter:
            problems.add(f"{where}: argument {position} has two types")
        arguments[position] = letter
        out.append(f"%{position}${letter}")
    out.append(text[last:])
    return "".join(out), arguments


def resource_name(key, prefix, taken):
    if re.fullmatch(r"[A-Za-z][A-Za-z0-9]*(\.[A-Za-z0-9_-]+)+", key):
        name = re.sub(r"(?<=[a-z0-9])(?=[A-Z])", "_", key).lower()
        name = re.sub(r"[^a-z0-9]+", "_", name).strip("_")
    else:
        name = ""
        for word in re.findall(r"[a-z0-9]+", SPECIFIER.sub(" ", key).lower().replace("'", "").replace("’", "")):
            if len(name) + len(word) + 1 > 40:
                break
            name = f"{name}_{word}".strip("_")
        if not name:
            name = "text"
        if name[0].isdigit():
            name = f"text_{name}"
    if name in KEYWORDS:
        name += "_text"
    name = prefix + name
    if name in taken or name == "text":
        name = f"{name}_{hashlib.sha256((prefix + key).encode()).hexdigest()[:4]}"
    if name in taken:
        name = f"{name}{hashlib.sha256((prefix + key).encode()).hexdigest()[4:8]}"
    return name


def escape(text):
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    return text.replace("\\", "\\\\").replace("\n", "\\n").replace("\t", "\\t")


def unit(localization):
    """The text, or None when there is none yet (an entry of the state `new` can be empty)."""
    return localization.get("stringUnit", {}).get("value") or None


def plural_forms(variations, problems, where):
    forms = {q: unit(v) for q, v in variations["plural"].items() if unit(v) is not None}
    if "other" not in forms:
        problems.add(f"{where}: a plural without `other`")
    return forms


def entries(key, name, localizations, override, problems, rejected):
    """[(resource name, {language: text or {quantity: text}}, {position: type})] for one key."""
    result = []
    source = localizations.get("en") or {"stringUnit": {"value": key}}
    localizations = {**localizations, "en": source}
    if override is not None:
        localizations = {language: {"stringUnit": {"value": text}} if isinstance(text, str) else
                         {"variations": {"plural": {q: {"stringUnit": {"value": t}} for q, t in text.items()}}}
                         for language, text in override.items()}
        source = localizations["en"]
    substitutions = {n: s["argNum"] for n, s in source.get("substitutions", {}).items()}
    if any("variations" in v and "plural" not in v["variations"] for v in localizations.values()):
        problems.add(f"{key}: only plural variations are supported")
    is_plural = any("variations" in v for v in localizations.values())
    texts, arguments = {}, None

    def checked(language, text, subs=substitutions):
        nonlocal arguments
        converted, found = convert(text, problems, f"{key} [{language}]", subs)
        if language == "en":
            arguments = {**(arguments or {}), **found}
        return converted, found

    for language in sorted(localizations, key=lambda code: code != "en"):
        if language not in LANGUAGES:
            continue
        value = localizations[language]
        if is_plural:
            forms = plural_forms(value["variations"], problems, f"{key} [{language}]") if "variations" in value \
                else {"other": unit(value)}
            converted = {}
            for quantity, text in forms.items():
                converted[quantity], found = checked(language, text)
                # "One account" may leave the number out; nothing may ask for an argument English does not have.
                if set(found.items()) - set(arguments.items()):
                    problems.add(f"{key} [{language}]: other arguments than English")
            texts[language] = converted
        else:
            text = unit(value)
            if text is None:
                continue
            converted, found = checked(language, text)
            if found == arguments:
                texts[language] = converted
            elif override is not None:
                problems.add(f"{key} [{language}]: arguments {found}, English has {arguments}")
            else:
                # A mistake of the iOS catalog (words reordered without numbering the arguments): the text has to come
                # from translations/ until it is fixed there.
                rejected.append((language, name, key))
    result.append((name, texts, arguments or {}))
    for part in substitutions:
        forms = {}
        for language, value in localizations.items():
            variations = value.get("substitutions", {}).get(part, {}).get("variations")
            if variations:
                forms[language] = {q: convert(t, problems, key)[0]
                                   for q, t in plural_forms(variations, problems, f"{key} [{language}]").items()}
        result.append((f"{name}_{part.lower()}", forms, {1: "d"}))
    return result


def add_translations(tables, report, problems):
    """Puts the texts of translations/<language>.json over the ones of iOS and takes them off the report."""
    for path in sorted(TRANSLATIONS.glob("*.json")):
        language, texts = path.stem, json.loads(path.read_text())
        if language not in LANGUAGES or language == "en":
            problems.add(f"{path.name}: not one of the languages")
            continue
        for name in texts:
            if name not in tables["en"]:
                problems.add(f"{path.name}: no text has the name {name!r}")
        tables[language].update(texts)
        for kind in ("Missing", "Android wording not translated"):
            title = f"{kind}: {language}"
            report[title] = [name for name in report[title] if name not in texts]
        report["Wrong arguments"] = [item for item in report["Wrong arguments"]
                                     if item[0] != language or item[1] not in texts]


def build(ios, problems):
    names = json.loads((TOOL / "keys.json").read_text()) if (TOOL / "keys.json").exists() else {}
    overrides = json.loads((TOOL / "android_overrides.json").read_text())
    reviewed = set(json.loads((TOOL / "reviewed.json").read_text()))
    taken = set(names.values())
    tables = {language: {} for language in LANGUAGES}
    report = defaultdict(list)
    seen, used_names = set(), {}
    for prefix, path in CATALOGS:
        strings = json.loads((ios / path).read_text())["strings"]
        for key in sorted(strings):
            entry = strings[key]
            if not key.strip() or entry.get("extractionState") == "stale" or entry.get("shouldTranslate") is False:
                continue
            if prefix and key in seen:
                continue
            seen.add(key)
            override = overrides.get(key)
            if key in overrides and override is None:
                report["Left out on Android"].append(key)
                continue
            store_key = prefix + key
            if store_key not in names:
                names[store_key] = resource_name(key, prefix, taken)
                taken.add(names[store_key])
                report["New names"].append(names[store_key])
            for name, texts, arguments in entries(key, names[store_key], entry.get("localizations", {}), override,
                                                  problems, report["Wrong arguments"]):
                if used_names.setdefault(name, store_key) != store_key:
                    problems.add(f"{name}: used by two keys")
                english = texts["en"]
                flat = english if isinstance(english, str) else " ".join(english.values())
                if IOS_WORDS.search(flat) and store_key not in reviewed:
                    problems.add(f"iOS wording, reword it or add it to reviewed.json: {store_key!r}: {flat!r}")
                for language in LANGUAGES:
                    if language in texts:
                        tables[language][name] = texts[language]
                    else:
                        kind = "Android wording not translated" if override is not None else "Missing"
                        report[f"{kind}: {language}"].append(name)
    tables["en"] = SentenceCase.load().apply(tables["en"])
    add_translations(tables, report, problems)
    for key in overrides:
        if key not in seen:
            problems.add(f"android_overrides.json: no such key: {key!r}")
    for key in sorted(k for k in names if used_names.get(names[k]) != k):
        report["Names kept for keys that are gone"].append(names[key])
    return names, tables, report


def xml(table):
    lines = ['<?xml version="1.0" encoding="utf-8"?>', "<!-- Generated by tools/localization/convert.py. Do not edit. -->", "<resources>"]
    for name in sorted(table):
        value = table[name]
        if isinstance(value, str):
            lines.append(f'    <string name="{name}">{escape(value)}</string>')
        else:
            lines.append(f'    <plurals name="{name}">')
            lines += [f'        <item quantity="{q}">{escape(value[q])}</item>' for q in QUANTITIES if q in value]
            lines.append("    </plurals>")
    return "\n".join([*lines, "</resources>", ""])


def report_text(tables, report):
    total = len(tables["en"])
    lines = ["# Localization report", "", "Generated by `tools/localization/convert.py`. Do not edit.", "",
             "A missing translation shows the English text.", "",
             f"Resources: {total}.", "", "| Language | Present | Missing | Android wording in English |", "|---|---|---|---|"]
    for language in LANGUAGES:
        lines.append(f"| {language} | {len(tables[language])} | {len(report[f'Missing: {language}'])} | "
                     f"{len(report[f'Android wording not translated: {language}'])} |")
    groups = defaultdict(list)
    for title in report:
        if title.startswith(("Missing: ", "Android wording not translated: ")) and report[title]:
            kind, language = title.split(": ")
            groups[(kind, tuple(sorted(report[title])))].append(language)
    for (kind, missing), languages in sorted(groups.items(), key=lambda g: (g[0][0], g[1])):
        lines += ["", f"## {kind}: {', '.join(languages)} ({len(missing)})", "", *(f"- `{name}`" for name in missing)]
    wrong = report["Wrong arguments"]
    lines += ["", f"## Dropped: other arguments than English, fix them in the iOS catalog ({len(wrong)})", "",
              *(f"- {language}: {key}" for language, _, key in sorted(wrong))]
    left = report["Left out on Android"]
    lines += ["", f"## Left out on Android ({len(left)})", "", *(f"- {key}" for key in left)]
    gone = report["Names kept for keys that are gone"]
    if gone:
        lines += ["", f"## Names kept for keys that are gone ({len(gone)})", "", *(f"- `{name}`" for name in gone)]
    return "\n".join([*lines, ""])


def unescape(text):
    return re.sub(r"\\([nt\\])", lambda match: {"n": "\n", "t": "\t"}.get(match[1], match[1]), text or "")


def read(path, problems):
    """{name: text or {quantity: text}} of a resource file."""
    table = {}
    for node in ET.parse(path).getroot():
        name = node.get("name")
        if name in table:
            problems.add(f"{path.parent.name}/{path.name}: {name} twice")
        table[name] = {item.get("quantity"): unescape(item.text) for item in node} if node.tag == "plurals" \
            else unescape(node.text)
    return table


def verify():
    """What can be checked without the iOS repository: every language is complete in the committed files."""
    problems, allowed, case = Problems(), allowed_english(), SentenceCase.load()
    for file in ("strings.xml", "strings_android.xml"):
        english = read(OUT / "values" / file, problems)
        for name, value in english.items():
            for text in [value] if isinstance(value, str) else value.values():
                if left := case.capitals_left(text):
                    problems.add(f"values/{file}: {name}: {', '.join(left)} not in sentence case (a name goes in "
                                 "sentence_case.json)")
        for language, directories in LANGUAGES.items():
            for directory in directories:
                path = OUT / directory / file
                table = read(path, problems) if path.exists() else {}
                for problem in problems_of(language, english, table, allowed):
                    problems.add(f"{directory}/{file}: {problem}")
    for path, text in system_strings.files().items():
        if not path.exists() or path.read_text(encoding="utf-8") != text:
            problems.add(f"{path.relative_to(ROOT)}: out of date, run tools/localization/system_strings.py")
    names = json.loads((TOOL / "keys.json").read_text())
    if len(set(names.values())) != len(names):
        problems.add("keys.json: two keys share a name")
    return problems


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--ios-repo", default=str(ROOT.parent / "stack-connect"))
    parser.add_argument("--check", action="store_true")
    parser.add_argument("--verify", action="store_true")
    options = parser.parse_args()
    if options.verify:
        problems = verify()
        sys.exit("\n".join(problems) if problems else 0)
    problems = Problems()
    names, tables, report = build(pathlib.Path(options.ios_repo), problems)
    if problems:
        sys.exit("\n".join(problems) + f"\n{len(problems)} problem(s): nothing was written")
    files = {TOOL / "keys.json": json.dumps(names, ensure_ascii=False, indent=0) + "\n",
             TOOL / "REPORT.md": report_text(tables, report)}
    for language, directories in LANGUAGES.items():
        for directory in directories:
            files[OUT / directory / "strings.xml"] = xml(tables[language])
    changed = [path for path, text in files.items() if not path.exists() or path.read_text() != text]
    if options.check:
        sys.exit("Out of date:\n" + "\n".join(map(str, changed)) if changed else 0)
    for path, text in files.items():
        path.parent.mkdir(parents=True, exist_ok=True)
        path.write_text(text)
    print(f"{len(tables['en'])} resources, {len(report['New names'])} new names, {len(changed)} files changed")


if __name__ == "__main__":
    main()
