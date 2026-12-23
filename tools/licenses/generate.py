#!/usr/bin/env python3
"""Writes the list behind Settings > Open-source licenses, and the license files of its libraries.

    ./gradlew -q :androidApp:dependencies --configuration releaseRuntimeClasspath > dependencies.txt
    tools/licenses/generate.py dependencies.txt ../stack-connect-core

The licenses come from the POM files, in the Gradle cache or in the public Maven repositories, and from the metadata of
Cargo. The texts come from the files that ship with each library, and from its official repository where it ships none
(upstream.py). It stops at a library whose license or copyright notice it cannot find, so that none is left out. A
library under the Apache License without any file gets the standard text and is printed as such.
"""
import collections
import glob
import json
import os
import re
import subprocess
import sys
import urllib.error
import urllib.request
import xml.etree.ElementTree as ElementTree

import texts
import upstream

ROOT = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
TARGET = (
    ROOT + "/shared/feature/settings/src/commonMain/kotlin/one/zerosixteen/stackconnect/feature/settings/license/generated/"
    "OpenSourceLibraries.kt"
)
TEXTS = ROOT + "/shared/feature/settings/src/commonMain/composeResources/files/licenses"
CACHE = os.path.expanduser("~/.gradle/caches/modules-2/files-2.1")
REPOSITORIES = ["https://dl.google.com/android/maven2", "https://repo.maven.apache.org/maven2"]
OWN_GROUP = "io.github.r1b2ns.stackconnect"
ANDROID_TARGET = "aarch64-linux-android"
PLATFORMS = ["android", "jvm", "desktop"]

# How the POM files and Cargo call the same license.
NAMES = [
    (r"apache.*2|^apache-2\.0$|asl 2", "Apache License 2.0"),
    (r"^mit( license)?$|the mit license", "MIT License"),
    (r"mpl.*2|mozilla", "Mozilla Public License 2.0"),
    (r"bsd.*3|new bsd|revised bsd", "BSD 3-Clause License"),
    (r"bsd.*2|simplified bsd", "BSD 2-Clause License"),
    (r"^isc", "ISC License"),
    (r"^unicode", "Unicode License 3.0"),
    (r"^zlib", "zlib License"),
    (r"^cdla-permissive-2", "CDLA Permissive 2.0"),
    (r"android software development kit license|android sdk license", "Android Software Development Kit License"),
    (r"^ml kit terms", "ML Kit Terms of Service"),
    (r"^play integrity api terms", "Play Integrity API Terms of Service"),
    (r"play core software development kit", "Play Core Software Development Kit Terms of Service"),
]

# Libraries whose POM lists licenses to choose from, not licenses that all count.
CHOICES = {"net.java.dev.jna:jna": "Apache License 2.0"}

# Of a crate with a choice, the one this app takes: the first of these.
PREFERRED = ["Apache-2.0", "MIT", "Zlib", "ISC"]


def readable(name):
    for pattern, value in NAMES:
        if re.search(pattern, name.strip(), re.IGNORECASE):
            return value
    return None


def pom(group, artifact, version):
    files = glob.glob(f"{CACHE}/{group}/{artifact}/{version}/*/{artifact}-{version}.pom")
    if files:
        return ElementTree.parse(files[0]).getroot()
    for repository in REPOSITORIES:
        url = f"{repository}/{group.replace('.', '/')}/{artifact}/{version}/{artifact}-{version}.pom"
        try:
            with urllib.request.urlopen(url, timeout=30) as response:
                return ElementTree.fromstring(response.read())
        except urllib.error.HTTPError:
            continue
    return None


def pom_licenses(group, artifact, version):
    """Of the library, or of the nearest parent that says it."""
    root = pom(group, artifact, version)
    while root is not None:
        space = {"m": root.tag[1:].split("}")[0]} if root.tag.startswith("{") else {"m": ""}
        names = [name.text for name in root.findall("m:licenses/m:license/m:name", space) if name.text]
        if names:
            return names
        parent = root.find("m:parent", space)
        if parent is None:
            return []
        root = pom(*(parent.findtext("m:" + key, "", space).strip() for key in ("groupId", "artifactId", "version")))
    return []


def gradle_libraries(path):
    found = set()
    for line in open(path, encoding="utf-8"):
        match = re.search(r"--- ([\w.-]+):([\w.-]+)(?::([\w.+-]+))?(?: -> (?:([\w.-]+):([\w.-]+):)?([\w.+-]+))?", line)
        if not match or " project " in line:
            continue
        group, artifact, asked, other_group, other_artifact, chosen = match.groups()
        found.add((other_group or group, other_artifact or artifact, chosen or asked))
    for group, artifact, version in sorted(library for library in found if library[2]):
        # A list of versions, not code.
        if artifact.endswith("-bom") or artifact == "bom" or group == OWN_GROUP:
            continue
        if f"{group}:{artifact}" in CHOICES:
            yield group, artifact, version, CHOICES[f"{group}:{artifact}"]
            continue
        names = {readable(name) for name in pom_licenses(group, artifact, version)}
        if not names or None in names:
            sys.exit(f"No known license: {group}:{artifact}:{version} {pom_licenses(group, artifact, version)}")
        yield group, artifact, version, " and ".join(sorted(names))


def crate_license(expression):
    parts = []
    for part in re.split(r" AND ", expression.replace("/", " OR ")):
        choices = [choice.strip(" ()") for choice in part.split(" OR ")]
        chosen = next((name for name in PREFERRED if name in choices), choices[0])
        parts.append(readable(chosen) or sys.exit(f"No known license: {expression}"))
    return " and ".join(sorted(set(parts)))


def crates(folder):
    metadata = json.loads(
        subprocess.check_output(
            ["cargo", "metadata", "--offline", "--format-version", "1", "--filter-platform", ANDROID_TARGET], cwd=folder,
        ),
    )
    packages = {package["id"]: package for package in metadata["packages"]}
    nodes = {node["id"]: node for node in metadata["resolve"]["nodes"]}
    waiting = [package["id"] for package in metadata["packages"] if package["name"] == "stack_core"]
    seen = set(waiting)
    while waiting:
        for dependency in nodes[waiting.pop()]["deps"]:
            is_linked = any(kind["kind"] is None for kind in dependency["dep_kinds"])
            if is_linked and dependency["pkg"] not in seen:
                seen.add(dependency["pkg"])
                waiting.append(dependency["pkg"])
    for identifier in sorted(seen):
        package = packages[identifier]
        if package["source"] is not None:
            yield package


def rust_version(folder):
    with open(folder + "/rust-toolchain.toml", encoding="utf-8") as file:
        return re.search(r'channel = "([^"]+)"', file.read()).group(1)


def main():
    libraries = collections.defaultdict(set)
    found = texts.Texts()
    gradle = list(gradle_libraries(sys.argv[1]))
    names = {f"{group}:{artifact}" for group, artifact, _, _ in gradle}
    for group, artifact, version, license_name in gradle:
        name = f"{group}:{artifact}"
        libraries[license_name].add(name)
        own = list(texts.library_files(CACHE, group, artifact, version))
        # The code and its files are in the library for the platform.
        if own or not names & {f"{name}-{platform}" for platform in PLATFORMS}:
            found.collect(name, version, license_name, own, name in CHOICES)
    for package in crates(sys.argv[2]):
        name, expression = package["name"], package["license"] or ""
        license_name = crate_license(expression)
        libraries[license_name].add(name)
        own = texts.crate_files(os.path.dirname(package["manifest_path"]))
        has_choice = " OR " in expression or "/" in expression
        found.collect(name, package["version"], license_name, own, has_choice)
        # This license asks to say where the source is.
        if license_name == "Mozilla Public License 2.0":
            found.sources[name] = package["repository"]
    for name, license_name, paths in upstream.EXTRA:
        libraries[license_name].add(name)
        urls = [upstream.address(path, rust_version(sys.argv[2])) for path in paths]
        found.add(name, [texts.Text(texts.download(url), None) for url in urls])
    found.add_from_google()
    for names in libraries.values():
        # The same library for one platform.
        for name in sorted(names):
            base = re.sub(rf"-({'|'.join(PLATFORMS)})$", "", name)
            if base != name and base in names:
                found.merge(name, base)
                names.remove(name)
    lines = [
        "package one.zerosixteen.stackconnect.feature.settings.license.generated",
        "",
        "// Written by tools/licenses/generate.py. Do not change it by hand.",
        "",
        "/** The libraries of the app, by the name of their license. */",
        "internal val openSourceLibraries: Map<String, List<String>> = mapOf(",
    ]
    for license_name in sorted(libraries, key=lambda key: (-len(libraries[key]), key)):
        lines.append(f'    "{license_name}" to listOf(')
        lines += [f'        "{name}",' for name in sorted(libraries[license_name], key=str.lower)]
        lines.append("    ),")
    lines += [")", ""]
    os.makedirs(os.path.dirname(TARGET), exist_ok=True)
    with open(TARGET, "w", encoding="utf-8") as file:
        file.write("\n".join(lines))
    count, size = found.write(TEXTS)
    print({name: len(items) for name, items in libraries.items()})
    print(f"{count} texts, {size} bytes")
    print("No copyright line, neither upstream:", ", ".join(sorted(upstream.WITHOUT_COPYRIGHT & found.of.keys())))
    print("Unresolved, with the standard text only:", ", ".join(found.standard) or "none")


if __name__ == "__main__":
    main()
