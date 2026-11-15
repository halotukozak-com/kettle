#!/usr/bin/env python3
"""Picks one Arrow release and lists every io.arrow-kt module published at it, straight from Maven Central."""

import argparse
import os
import re
import sys
import urllib.error
import urllib.request
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from email.utils import parsedate_to_datetime

BASE_URL = "https://repo1.maven.org/maven2/io/arrow-kt"
GROUP_PATH = os.path.join("io", "arrow-kt")
RELEASE_ARTIFACT = "arrow-core"
MINIMUM_AGE = timedelta(days=14)
STABLE_VERSION = re.compile(r"^\d+(?:\.\d+)*$")
PLATFORM_SUFFIX = re.compile(
    r"-(?:android|androidnative\w*|ios\w*|js|linux\w*|macos\w*|mingw\w*|tvos\w*|wasm-\w+|watchos\w*)$"
)
DIRECTORY_ENTRY = re.compile(r'<a href="([^"/]+)/"')
PACKAGING = re.compile(r"<packaging>\s*([^<\s]+)\s*</packaging>")
RELEASE = re.compile(r"<release>\s*([^<\s]+)\s*</release>")


class FetchError(Exception):
    def __init__(self, url, status):
        super().__init__(f"GET {url} failed with HTTP status {status}")


@dataclass(frozen=True)
class Response:
    body: str
    last_modified: datetime | None


@dataclass(frozen=True)
class Entry:
    artifact: str
    kind: str
    status: str


class HttpSource:
    def get(self, path):
        url = f"{BASE_URL}/{path}" if path else f"{BASE_URL}/"
        try:
            with urllib.request.urlopen(url, timeout=60) as response:
                header = response.headers.get("Last-Modified")
                body = response.read().decode("utf-8")
        except urllib.error.HTTPError as error:
            if error.code == 404:
                return None
            raise FetchError(url, error.code) from error
        except urllib.error.URLError as error:
            raise FetchError(url, error.reason) from error
        return Response(body, parsedate_to_datetime(header) if header else None)


class FixtureSource:
    def __init__(self, root):
        self.root = os.path.join(root, GROUP_PATH)

    def get(self, path):
        file = os.path.join(self.root, path if path else "listing.html")
        if not os.path.isfile(file):
            return None
        with open(file, encoding="utf-8") as stream:
            body = stream.read()
        return Response(body, self.read_last_modified(file + ".headers"))

    @staticmethod
    def read_last_modified(headers_file):
        if not os.path.isfile(headers_file):
            return None
        with open(headers_file, encoding="utf-8") as stream:
            header = stream.read().partition(":")[2].strip()
        return parsedate_to_datetime(header) if header else None


def pom_path(artifact, release):
    return f"{artifact}/{release}/{artifact}-{release}.pom"


def pick_release(source, now):
    metadata = source.get(f"{RELEASE_ARTIFACT}/maven-metadata.xml")
    if metadata is None:
        raise ValueError(f"{RELEASE_ARTIFACT}/maven-metadata.xml not found")
    match = RELEASE.search(metadata.body)
    if not match:
        raise ValueError(f"{RELEASE_ARTIFACT}/maven-metadata.xml has no <release> element")
    release = match.group(1)
    if not STABLE_VERSION.match(release):
        raise ValueError(f"release {release} is not a stable version")
    pom = source.get(pom_path(RELEASE_ARTIFACT, release))
    if pom is None:
        raise ValueError(f"{pom_path(RELEASE_ARTIFACT, release)} not found")
    if pom.last_modified is None:
        raise ValueError(f"{pom_path(RELEASE_ARTIFACT, release)} has no Last-Modified header")
    age = now - pom.last_modified
    if age < MINIMUM_AGE:
        raise ValueError(f"release {release} is {age.days} days old, younger than {MINIMUM_AGE.days} days")
    return release


def is_platform_artifact(artifact):
    return PLATFORM_SUFFIX.search(artifact) is not None


def list_candidate_artifacts(source):
    listing = source.get("")
    if listing is None:
        raise ValueError("group directory listing not found")
    names = DIRECTORY_ENTRY.findall(listing.body)
    return [name for name in names if name != ".." and not is_platform_artifact(name)]


def classify(artifact, packaging, multiplatform):
    if artifact.endswith("-ksp-plugin"):
        return Entry(artifact, "jvm-only", "excluded:ksp-plugin")
    if artifact.endswith("-compiler-plugin"):
        return Entry(artifact, "jvm-only", "excluded:compiler-plugin")
    if multiplatform:
        return Entry(artifact, "kmp", "candidate")
    if packaging == "toml":
        return Entry(artifact, "toml", "excluded:catalog")
    if packaging == "pom":
        return Entry(artifact, "pom", "excluded:bom")
    return Entry(artifact, "jvm-only", "candidate")


def generate_entries(source, release):
    packagings = {}
    for artifact in list_candidate_artifacts(source):
        pom = source.get(pom_path(artifact, release))
        if pom is not None:
            match = PACKAGING.search(pom.body)
            packagings[artifact] = match.group(1) if match else "jar"
    entries = []
    for artifact, packaging in packagings.items():
        if artifact.endswith("-jvm") and artifact.removesuffix("-jvm") in packagings:
            continue
        entries.append(classify(artifact, packaging, f"{artifact}-jvm" in packagings))
    return sorted(entries, key=lambda entry: entry.artifact)


def render(release, entries):
    lines = [f"release {release}"]
    lines.extend(f"{entry.artifact} {entry.kind} {entry.status}" for entry in entries)
    return "\n".join(lines) + "\n"


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("command", choices=["pick-release", "generate"])
    parser.add_argument("--fixtures-dir", help="read recorded responses from this directory instead of the network")
    parser.add_argument("--release", help="generate for this release instead of picking one")
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    source = FixtureSource(args.fixtures_dir) if args.fixtures_dir else HttpSource()
    try:
        release = args.release or pick_release(source, datetime.now(timezone.utc))
        if args.command == "pick-release":
            print(release)
        else:
            sys.stdout.write(render(release, generate_entries(source, release)))
    except (ValueError, FetchError) as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
