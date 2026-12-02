#!/usr/bin/env python3
"""Checks a Maven-layout repository: every artifact has jar, sources, javadoc and POM, valid checksums and
(with --require-signatures) an OpenPGP signature per file; with --verify-gpg the signatures are also checked by gpg."""

import argparse
import base64
import binascii
import hashlib
import subprocess
import sys
from pathlib import Path

SIGNATURE_TAG = 2


def armored_body(text):
    lines = text.strip().splitlines()
    if not lines or lines[0] != "-----BEGIN PGP SIGNATURE-----" or lines[-1] != "-----END PGP SIGNATURE-----":
        raise ValueError("not an armored PGP signature")
    body = []
    in_headers = True
    for line in lines[1:-1]:
        if in_headers:
            if line.strip() == "":
                in_headers = False
            elif ":" not in line:
                in_headers = False
                body.append(line)
            continue
        if line.startswith("="):
            break
        body.append(line)
    try:
        return base64.b64decode("".join(body), validate=True)
    except binascii.Error as error:
        raise ValueError(f"bad base64: {error}") from error


def first_packet_tag(data):
    if not data or not data[0] & 0x80:
        raise ValueError("not an OpenPGP packet")
    header = data[0]
    return header & 0x3F if header & 0x40 else (header >> 2) & 0x0F


def signature_problem(path):
    try:
        tag = first_packet_tag(armored_body(path.read_text(errors="replace")))
    except ValueError as error:
        return str(error)
    return None if tag == SIGNATURE_TAG else f"first packet has tag {tag}, not a signature"


def checksum_problems(file):
    problems = []
    data = file.read_bytes()
    for ext, algorithm in (("md5", hashlib.md5), ("sha1", hashlib.sha1)):
        sidecar = file.with_name(f"{file.name}.{ext}")
        if not sidecar.is_file():
            problems.append(f"missing {sidecar.name}")
        elif sidecar.read_text().split()[0].lower() != algorithm(data).hexdigest():
            problems.append(f"wrong checksum in {sidecar.name}")
    return problems


def version_dirs(repo, group):
    root = repo / group.replace(".", "/")
    if not root.is_dir():
        return []
    return sorted(p.parent for p in root.rglob("*.pom"))


def check_version_dir(directory, require_signatures, verify_gpg, full=False):
    version = directory.name
    artifact = directory.parent.name
    base = f"{artifact}-{version}"
    problems = [f"{file.name} is not named after {base}" for file in sorted(directory.iterdir())
                if file.is_file() and not file.name.startswith(f"{base}.") and not file.name.startswith(f"{base}-")]
    jars = (f"{base}.jar", f"{base}-sources.jar", f"{base}-javadoc.jar")
    pom_only = not full and not any((directory / jar).is_file() for jar in jars)
    required = (f"{base}.pom",) if pom_only else (*jars, f"{base}.pom")
    for name in required:
        file = directory / name
        if not file.is_file():
            problems.append(f"missing {name}")
            continue
        problems += checksum_problems(file)
        signature = directory / f"{name}.asc"
        if not signature.is_file():
            if require_signatures:
                problems.append(f"missing {signature.name}")
            continue
        problem = signature_problem(signature)
        if problem is None and verify_gpg:
            result = subprocess.run(
                ["gpg", "--batch", "--verify", str(signature), str(file)], capture_output=True, text=True
            )
            if result.returncode != 0:
                problem = "gpg --verify failed"
        if problem:
            problems.append(f"bad signature {signature.name}: {problem}")
    return artifact, problems


def required_problems(directories, required):
    versions = {name: {d.name for d in directories if d.parent.name == name} for name in required}
    problems = [f"required artifact {name} is not published" for name, found in versions.items() if not found]
    published = [found for found in versions.values() if found]
    union = set().union(*published)
    for name, found in versions.items():
        if found and found != union:
            problems.append(f"{name} has versions {sorted(found)}, the other required artifacts {sorted(union)}")
    return problems


def build_parser():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", required=True, type=Path, help="Maven-layout repository root")
    parser.add_argument("--group", required=True, help="group id to check, e.g. com.halotukozak")
    parser.add_argument("--docs", type=Path, help="document that must name every artifact as group:artifact")
    parser.add_argument("--require-artifact", action="append", default=[], metavar="ARTIFACT",
                        help="artifact id that must be published with jar, sources, javadoc and POM, in the same "
                             "versions as every other required artifact (repeatable)")
    parser.add_argument("--require-signatures", action="store_true", help="every file needs a .asc")
    parser.add_argument("--verify-gpg", action="store_true", help="verify every .asc with gpg")
    return parser


def main(argv=None):
    args = build_parser().parse_args(argv)
    directories = version_dirs(args.repo, args.group)
    if not directories:
        print(f"ERROR: no artifacts of {args.group} under {args.repo}", file=sys.stderr)
        return 1
    docs = args.docs.read_text() if args.docs else None
    failed = False
    for problem in required_problems(directories, args.require_artifact):
        failed = True
        print(f"ERROR: {problem}", file=sys.stderr)
    for directory in directories:
        full = directory.parent.name in args.require_artifact
        artifact, problems = check_version_dir(directory, args.require_signatures, args.verify_gpg, full)
        if docs is not None and f"{args.group}:{artifact}" not in docs:
            problems.append(f"{args.group}:{artifact} is not named in {args.docs}")
        if problems:
            failed = True
            for problem in problems:
                print(f"ERROR: {artifact}/{directory.name}: {problem}", file=sys.stderr)
        else:
            print(f"OK: {args.group}:{artifact}:{directory.name}")
    return 1 if failed else 0


if __name__ == "__main__":
    sys.exit(main())
