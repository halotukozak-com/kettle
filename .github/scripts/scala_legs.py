#!/usr/bin/env python3
"""Validates the Scala leg lists in gradle.properties and resolves `next` and nightly versions."""

import argparse
import json
import re
import sys
import time
import urllib.request

CENTRAL_METADATA = [
    "https://repo1.maven.org/maven2/org/scala-lang/scala3-compiler_3/maven-metadata.xml",
    "https://maven-central.storage-download.googleapis.com/maven2/org/scala-lang/scala3-compiler_3/maven-metadata.xml",
]
NIGHTLY_METADATA = (
    "https://repo.scala-lang.org/artifactory/maven-nightlies/org/scala-lang/scala3-compiler_3/maven-metadata.xml"
)

FLOOR_PREFIX = "3.3."
NEXT = "next"
KEY_PUSH = "kettleScalaPushLegs"
KEY_NONBLOCKING = "kettleScalaNonBlockingLegs"
KEY_LTS = "kettleScalaLtsVersion"
KEY_LATEST = "kettleScalaLatestVersion"
REQUIRED_KEYS = [KEY_PUSH, KEY_NONBLOCKING, KEY_LTS, KEY_LATEST]

LEG_TOKEN = re.compile(r"^3\.\d+\.\d+$")
CONCRETE_VERSION = re.compile(r"^(\d+)\.(\d+)\.(\d+)(?:-RC(\d+))?$")
NIGHTLY_VERSION = re.compile(r"^(\d+)\.(\d+)\.(\d+)(?:-RC\d+)?-bin-(\d{8})-[0-9a-f]+-NIGHTLY$")
VERSION_ELEMENT = re.compile(r"<version>([^<]*)</version>")
NIGHTLY_SELECTORS = ["nightly-3.3", "nightly-3.9", "nightly-main"]


def parse_properties(text):
    values = {}
    for line in text.splitlines():
        stripped = line.strip()
        if not stripped or stripped.startswith(("#", "!")) or "=" not in stripped:
            continue
        key, value = stripped.split("=", 1)
        values[key.strip()] = value.strip()
    return values


def split_list(value):
    return value.split(",") if value else []


def validate(values):
    errors = []
    for key in REQUIRED_KEYS:
        if key not in values:
            errors.append(f"{key}: key is missing")
    if errors:
        return errors

    legs = split_list(values[KEY_PUSH])
    if not legs:
        errors.append(f"{KEY_PUSH}: list is empty")
    for token in legs:
        if token != NEXT and not LEG_TOKEN.match(token):
            errors.append(f"{KEY_PUSH}: invalid token '{token}' (expected 3.N.P or {NEXT})")
    for token in sorted(set(legs)):
        if legs.count(token) > 1:
            errors.append(f"{KEY_PUSH}: duplicate token '{token}'")
    if legs and not legs[0].startswith(FLOOR_PREFIX):
        errors.append(f"{KEY_PUSH}: first token '{legs[0]}' must be the {FLOOR_PREFIX}x floor leg")
    if legs and not any(t.startswith(FLOOR_PREFIX) for t in legs):
        errors.append(f"{KEY_PUSH}: no {FLOOR_PREFIX}x floor leg")

    lts = values[KEY_LTS]
    for key in (KEY_LTS, KEY_LATEST):
        if values[key] not in legs:
            errors.append(f"{key}: value '{values[key]}' is not in {KEY_PUSH}")

    floor = legs[0] if legs else None
    for token in split_list(values[KEY_NONBLOCKING]):
        if token not in legs:
            errors.append(f"{KEY_NONBLOCKING}: token '{token}' is not a leg in {KEY_PUSH}")
        elif token == floor or token == lts:
            errors.append(f"{KEY_NONBLOCKING}: token '{token}' is the floor or LTS leg and must block")
    return errors


def version_key(version):
    match = CONCRETE_VERSION.match(version)
    major, minor, patch, rc = match.groups()
    qualifier = (0, int(rc)) if rc else (1, 0)
    return int(major), int(minor), int(patch), *qualifier


def line_of(version):
    match = CONCRETE_VERSION.match(version)
    return int(match.group(1)), int(match.group(2))


def metadata_versions(xml_text):
    return VERSION_ELEMENT.findall(xml_text)


def pick_next(xml_text, lts):
    lts_line = line_of(lts)
    candidates = [
        v for v in metadata_versions(xml_text)
        if CONCRETE_VERSION.match(v) and line_of(v) > lts_line
    ]
    return max(candidates, key=version_key, default=None)


def pick_nightly(xml_text, selector):
    entries = []
    for version in metadata_versions(xml_text):
        match = NIGHTLY_VERSION.match(version)
        if match:
            major, minor, patch, date = match.groups()
            entries.append(((int(major), int(minor), int(patch)), int(date), version))
    if selector != "nightly-main":
        line = tuple(int(part) for part in selector.removeprefix("nightly-").split("."))
        entries = [e for e in entries if e[0][:2] == line]
    if not entries:
        return None
    return max(entries, key=lambda e: (e[0], e[1]))[2]


class MetadataUnavailable(ValueError):
    pass


def fetch(url):
    last_error = None
    for attempt in range(3):
        try:
            request = urllib.request.Request(url, headers={"User-Agent": "kettle-scala-legs"})
            with urllib.request.urlopen(request, timeout=30) as response:
                return response.read().decode("utf-8")
        except OSError as error:
            last_error = error
            time.sleep(2 * (attempt + 1))
    raise last_error


def fetch_first(urls):
    errors = []
    for url in urls:
        try:
            return fetch(url)
        except OSError as error:
            errors.append(f"{url}: {error}")
    raise MetadataUnavailable("no metadata source reachable: " + "; ".join(errors))


def log(message):
    print(message, file=sys.stderr)


def resolve_next(values, override):
    if override is not None:
        if override == "none":
            return None
        if not CONCRETE_VERSION.match(override):
            raise ValueError(f"--next-override '{override}' is not a plain or RC version")
        return override
    return pick_next(fetch_first(CENTRAL_METADATA), values[KEY_LTS])


def resolve_nightly(selector, override):
    if override is not None:
        if not NIGHTLY_VERSION.match(override):
            raise ValueError(f"--nightly-override '{override}' is not a NIGHTLY version")
        return override
    try:
        return pick_nightly(fetch(NIGHTLY_METADATA), selector)
    except OSError as error:
        log(f"{selector}: nightly metadata unavailable: {error}")
        return None


def matrix_lines(values, next_version):
    legs = split_list(values[KEY_PUSH])
    nonblocking = split_list(values[KEY_NONBLOCKING])
    resolved_next = next_version
    if NEXT in legs and resolved_next is None:
        log("next: no newer release resolved, leg omitted")
    elif NEXT in legs and resolved_next in legs:
        log(f"next: resolved {resolved_next} is already a leg, leg omitted")
        resolved_next = None

    def concretize(tokens):
        return [resolved_next if t == NEXT else t for t in tokens if t != NEXT or resolved_next]

    return [
        f"scala3-versions={json.dumps(concretize(legs))}",
        f"primary-versions={json.dumps([values[KEY_LTS]])}",
        f"nonblocking-versions={json.dumps(concretize(nonblocking))}",
        f"floor-version={legs[0]}",
        f"next-version={resolved_next or ''}",
    ]


def compat_versions(values):
    concrete = [t for t in split_list(values[KEY_PUSH]) if t != NEXT]
    return list(dict.fromkeys(concrete + [values[KEY_LTS], values[KEY_LATEST]]))


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--properties", required=True)
    parser.add_argument("--next-override")
    parser.add_argument("--nightly-override")
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("validate")
    commands.add_parser("matrix")
    commands.add_parser("compat-versions")
    resolve = commands.add_parser("resolve")
    resolve.add_argument("target", choices=[NEXT, *NIGHTLY_SELECTORS])
    return parser


def run(args):
    with open(args.properties, encoding="utf-8") as handle:
        values = parse_properties(handle.read())
    errors = validate(values)
    if errors:
        for error in errors:
            print(f"ERROR: {error}", file=sys.stderr)
        return 1

    if args.command == "validate":
        print("OK")
    elif args.command == "compat-versions":
        print("\n".join(compat_versions(values)))
    elif args.command == "matrix":
        print("\n".join(matrix_lines(values, resolve_next(values, args.next_override))))
    else:
        if args.target == NEXT:
            version = resolve_next(values, args.next_override)
        else:
            version = resolve_nightly(args.target, args.nightly_override)
        if version is None:
            print(f"ERROR: {args.target} resolved to no version", file=sys.stderr)
            return 1
        print(version)
    return 0


def main(argv=None):
    args = build_parser().parse_args(argv)
    try:
        return run(args)
    except ValueError as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    sys.exit(main())
