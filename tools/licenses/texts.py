"""Collects the license files of the libraries and writes them as resources, each text once."""
import base64
import codecs
import collections
import functools
import glob
import hashlib
import io
import json
import os
import re
import sys
import urllib.request
import zipfile

import upstream

LICENSE_FILE = re.compile(r"^(licen[sc]e|copying|notice|copyright|unlicense|al2\.0)", re.IGNORECASE)
# Not compiled into the library.
IGNORED_FOLDERS = {"tests", "test", "benches", "examples", "docs", "target"}
COPYRIGHT = re.compile(r"copyright\s*(\(c\)|©|\d{4}|\[?\d{4})|(\(c\)|©)\s*\d{4}|^\s*copyright .*(authors|contributors|developers)", re.I | re.M)

# What tells one license from another in its text.
MARKS = {
    "Apache License 2.0": r"apache license.*terms and conditions for use, reproduction",
    "MIT License": r"permission is hereby granted, free of charge.*the software is provided .as is.",
    "BSD 3-Clause License": r"redistribution and use in source and binary forms.*(neither the name|may not be used to endorse|be used to endorse)",
    "BSD 2-Clause License": r"redistribution and use in source and binary forms(?!.*(neither the name|used to endorse))",
    "ISC License": r"permission to use, copy, modify, and(/or)? distribute this software",
    "zlib License": r"altered source versions must be plainly marked",
    "Mozilla Public License 2.0": r"mozilla public license.*1\. definitions",
    "Unicode License 3.0": r"unicode license v3|data files and software",
    "CDLA Permissive 2.0": r"community data license agreement",
    "Boost": r"boost software license - version 1",
    "Unlicense": r"free and unencumbered software",
    "LLVM exception": r"llvm exceptions to the apache",
    "LGPL": r"gnu lesser general public license.*terms and conditions for copying",
}
# These ask for the copyright notice, not only for the license.
NEEDS_COPYRIGHT = {"MIT License", "BSD 3-Clause License", "BSD 2-Clause License", "ISC License", "zlib License"}

Text = collections.namedtuple("Text", "body part")


# Some old files have names in Latin-1.
codecs.register_error("latin1", lambda error: (error.object[error.start:error.end].decode("latin-1"), error.end))


def words(body):
    return " ".join(body.split())


def identifier_of(body):
    """The same words with other line breaks are the same text."""
    return hashlib.sha256(words(body).encode()).hexdigest()[:12]


def licenses_in(body):
    flat = words(body).lower()
    return {name for name, mark in MARKS.items() if re.search(mark, flat)}


def clean(data):
    lines = data.decode("utf-8-sig", "latin1").replace("\r\n", "\n").replace("\r", "\n").replace("\f", "\n").split("\n")
    return "\n".join(line.rstrip() for line in lines).strip("\n") + "\n"


@functools.lru_cache(maxsize=None)
def download(url):
    request = urllib.request.Request(url, headers={"User-Agent": "license-list"})
    with urllib.request.urlopen(request, timeout=60) as response:
        data = response.read()
    return clean(base64.b64decode(data) if url.endswith("?format=TEXT") else data)


def crate_files(folder):
    for path, folders, files in os.walk(folder):
        folders[:] = sorted(name for name in folders if name.lower() not in IGNORED_FOLDERS)
        for name in sorted(files):
            if LICENSE_FILE.match(name) and not name.endswith(".rs"):
                with open(os.path.join(path, name), "rb") as file:
                    yield Text(clean(file.read()), None)


def archive_files(data):
    """The license files of a jar or an aar, and the notices that Google puts in one file with an index."""
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        names = sorted(archive.namelist())
        notices = archive.read("third_party_licenses.txt") if "third_party_licenses.txt" in names else b""
        for name in names:
            base = os.path.basename(name)
            if base == "classes.jar":
                yield from archive_files(archive.read(name))
            elif LICENSE_FILE.match(base) and not name.endswith(".class") and archive.read(name) != notices:
                yield Text(clean(archive.read(name)), None)
        if notices:
            index = json.loads(archive.read("third_party_licenses.json"))
            for part, place in sorted(index.items(), key=lambda item: item[0].lower()):
                yield Text(clean(notices[place["start"]:place["start"] + place["length"]]), part)


def library_files(cache, group, artifact, version):
    for path in sorted(glob.glob(f"{cache}/{group}/{artifact}/{version}/*/*")):
        if path.endswith((".jar", ".aar")) and not path.endswith(("-sources.jar", "-javadoc.jar")):
            with open(path, "rb") as file:
                yield from archive_files(file.read())


class Texts:
    def __init__(self):
        self.of = collections.defaultdict(list)
        self.sources = {}
        self.standard = []

    def add(self, name, texts):
        """Each text once, and none that is a part of another one."""
        for text in texts:
            flat = words(text.body)
            others = [other for other in self.of[name] if other.part == text.part]
            if not flat or any(flat in words(other.body) for other in others):
                continue
            self.of[name] = [other for other in self.of[name] if other not in others or words(other.body) not in flat]
            self.of[name].append(text)

    def collect(self, name, version, license_name, own, has_choice):
        """[own] are the files that came with the library. Of licenses to choose from, only the chosen one is kept."""
        wanted = set(license_name.split(" and "))
        own = list(own)
        if has_choice:
            own = [text for text in own if text.part or not licenses_in(text.body) or licenses_in(text.body) & wanted]
            if any(licenses_in(text.body) == wanted for text in own):
                own = [text for text in own if "LLVM exception" not in licenses_in(text.body)]
        texts = list(own)
        missing = self.missing(texts, wanted)
        if missing:
            texts += [Text(download(url), None) for url in upstream.files_of(name, version)]
            # The complete file takes the place of the one without its copyright notice.
            found = (missing - self.missing(texts, wanted)) & NEEDS_COPYRIGHT
            texts = [text for text in texts if not licenses_in(text.body) & found or COPYRIGHT.search(text.body)]
        for part, urls in upstream.parts_of(name, version):
            texts += [Text(download(url), part) for url in urls]
        self.add(name, texts)
        missing = self.missing(texts, wanted)
        # Its text is the same for everyone: a library may only point to it.
        if missing == {"Apache License 2.0"}:
            if not [text for text in texts if not text.part] and name not in upstream.IN_GOOGLE_NOTICES:
                self.standard.append(name)
            self.add(name, [Text(download(upstream.APACHE), None)])
        elif missing and not (name in upstream.WITHOUT_COPYRIGHT and any(licenses_in(text.body) & missing for text in texts)):
            sys.exit(f"No text of its own: {name} {version}: {', '.join(sorted(missing))}")

    @staticmethod
    def missing(texts, wanted):
        """The licenses without a text, or without the copyright notice that they ask for."""
        own = [text.body for text in texts if not text.part]
        found = set()
        for body in own:
            found |= {name for name in licenses_in(body) if name not in NEEDS_COPYRIGHT or COPYRIGHT.search(body)}
        return {name for name in wanted if name in MARKS and name not in found}

    def add_from_google(self):
        notices = {text.part: text for texts in list(self.of.values()) for text in texts if text.part}
        for name, part in upstream.IN_GOOGLE_NOTICES.items():
            if name in self.of:
                self.add(name, [notices[part]])

    def merge(self, name, into):
        self.add(into, self.of.pop(name, []))

    def write(self, folder):
        os.makedirs(folder, exist_ok=True)
        for old in glob.glob(folder + "/*"):
            os.remove(old)
        files = {}
        for name in sorted(self.of):
            for text in self.of[name]:
                files.setdefault(identifier_of(text.body), text.body)
        for identifier, body in files.items():
            with open(f"{folder}/{identifier}.txt", "w", encoding="utf-8") as file:
                file.write(body)
        lines = []
        for name in sorted(self.of, key=str.lower):
            # The own files first. Parts with the same text share it.
            parts = {}
            for text in sorted(self.of[name], key=lambda text: text.part is not None):
                parts.setdefault(identifier_of(text.body), []).append(text.part or name)
            texts = [{"file": key} if value == [name] else {"file": key, "parts": value} for key, value in parts.items()]
            entry = {"texts": texts}
            if name in self.sources:
                entry["source"] = self.sources[name]
            lines.append(f"  {json.dumps(name)}: {json.dumps(entry, ensure_ascii=False)}")
        with open(f"{folder}/index.json", "w", encoding="utf-8") as file:
            file.write("{\n" + ",\n".join(lines) + "\n}\n")
        return len(files), sum(len(body.encode()) for body in files.values())
