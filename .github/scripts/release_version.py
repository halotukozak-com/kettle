#!/usr/bin/env python3
"""Maps a release git tag (`v1.0.0`, `v1.0.0-rc.1`) to the version the build publishes."""

import argparse
import re
import sys

NUMBER = r"(?:0|[1-9]\d*)"
IDENTIFIER = r"(?:0|[1-9]\d*|\d*[A-Za-z-][0-9A-Za-z-]*)"
TAG = re.compile(rf"^v({NUMBER}\.{NUMBER}\.{NUMBER}(?:-{IDENTIFIER}(?:\.{IDENTIFIER})*)?)$")


def version_from_tag(tag):
    match = TAG.match(tag)
    if not match:
        raise ValueError(f"tag '{tag}' is not of the form vMAJOR.MINOR.PATCH[-prerelease]")
    version = match.group(1)
    if version.upper().endswith("-SNAPSHOT"):
        raise ValueError(f"tag '{tag}' must not name a snapshot")
    return version


def is_prerelease(version):
    return "-" in version


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("tag", help="git tag without the refs/tags/ prefix")
    parser.add_argument("--is-prerelease", action="store_true", help="print true/false instead of the version")
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    try:
        version = version_from_tag(args.tag)
    except ValueError as error:
        print(f"ERROR: {error}", file=sys.stderr)
        return 1
    print(str(is_prerelease(version)).lower() if args.is_prerelease else version)
    return 0


if __name__ == "__main__":
    sys.exit(main())
