"""Fetches pinned artifacts into a Maven-layout directory and verifies each against a committed sha256.

Manifest: tab-separated `<relative path>  <arch>  <sha256>` rows, `#` comment lines, and a mandatory first
`# provenance: ...` line saying where the digests came from. `arch` is `any` or a runner architecture (ARM64, X64).
Each file is requested once: the first missing file, unreachable URL or digest mismatch fails the run.
"""

import argparse
import hashlib
import sys
import urllib.error
import urllib.request
from pathlib import Path, PurePosixPath

TIMEOUT_SECONDS = 120
PROVENANCE_PREFIX = "# provenance:"


class PinError(Exception):
    pass


class NotFound(PinError):
    pass


def digest(data, algorithm):
    return hashlib.new(algorithm, data).hexdigest()


def verify(file, expected_sha256):
    actual = digest(Path(file).read_bytes(), "sha256")
    if actual != expected_sha256.lower():
        raise PinError(f"sha256 mismatch for {file}: expected {expected_sha256}, got {actual}")


def parse_manifest(manifest):
    lines = Path(manifest).read_text().splitlines()
    provenance = next((line[len(PROVENANCE_PREFIX):].strip() for line in lines if line.startswith(PROVENANCE_PREFIX)), None)
    if not provenance:
        raise PinError(f"{manifest} has no '{PROVENANCE_PREFIX} ...' line")
    entries = []
    for number, line in enumerate(lines, start=1):
        if not line.strip() or line.startswith("#"):
            continue
        fields = line.split("\t")
        if len(fields) != 3 or not all(fields):
            raise PinError(f"{manifest}:{number} is not '<path><TAB><arch><TAB><sha256>'")
        relative = PurePosixPath(fields[0])
        if relative.is_absolute() or ".." in relative.parts:
            raise PinError(f"{manifest}:{number} path {fields[0]} leaves the destination directory")
        entries.append((fields[0], fields[1], fields[2]))
    return provenance, entries


def download(url):
    try:
        with urllib.request.urlopen(url, timeout=TIMEOUT_SECONDS) as response:
            return response.read()
    except urllib.error.HTTPError as error:
        raise (NotFound if error.code == 404 else PinError)(f"cannot download {url}: {error}") from error
    except urllib.error.URLError as error:
        raise (NotFound if isinstance(error.reason, FileNotFoundError) else PinError)(
            f"cannot download {url}: {error}"
        ) from error
    except OSError as error:
        raise PinError(f"cannot download {url}: {error}") from error


def fetch(manifest, base_url, dest, arch):
    _, entries = parse_manifest(manifest)
    selected = [entry for entry in entries if entry[1] == "any" or entry[1].upper() == arch.upper()]
    if not selected:
        raise PinError(f"{manifest} has no entry for architecture {arch} (it lists {sorted({e[1] for e in entries})})")
    base = base_url.rstrip("/")
    dest = Path(dest)
    for relative, _, expected in selected:
        target = dest / relative
        if target.exists():
            verify(target, expected)
            continue
        data = download(f"{base}/{relative}")
        actual = digest(data, "sha256")
        if actual != expected.lower():
            raise PinError(f"sha256 mismatch for {base}/{relative}: expected {expected}, got {actual}")
        target.parent.mkdir(parents=True, exist_ok=True)
        part = target.with_name(target.name + ".part")
        part.write_bytes(data)
        part.replace(target)
    return len(selected)


def refresh(paths_file, central_base, mirror_base, out, mirror_only=False):
    """Writes the manifest for the paths listed in `paths_file`; nothing is written unless every check passes."""
    paths = [line.strip() for line in Path(paths_file).read_text().splitlines() if line.strip()]
    rows = []
    sha1_checked = 0
    for relative in paths:
        mirror_data = download(f"{mirror_base.rstrip('/')}/{relative}")
        if not mirror_only:
            central_data = download(f"{central_base.rstrip('/')}/{relative}")
            if central_data != mirror_data:
                raise PinError(f"{relative} differs between Maven Central and the mirror")
            sha1_checked += check_published_sha1(central_base, relative, central_data)
        rows.append(f"{relative}\tany\t{digest(mirror_data, 'sha256')}")
    if mirror_only:
        provenance = "mirror-served, NOT independent (Maven Central was not consulted)"
    else:
        provenance = f"central-direct, mirror-compared, sha1-checked for {sha1_checked} of {len(paths)} files"
    Path(out).write_text("\n".join([f"{PROVENANCE_PREFIX} {provenance}", *rows]) + "\n")


def check_published_sha1(central_base, relative, data):
    """1 when Central publishes a .sha1 next to the file and it matches, 0 when there is none; a mismatch fails."""
    try:
        published = download(f"{central_base.rstrip('/')}/{relative}.sha1")
    except NotFound:
        return 0
    expected = published.decode("ascii", "replace").split()[0].lower() if published.strip() else ""
    actual = digest(data, "sha1")
    if expected != actual:
        raise PinError(f"published sha1 for {relative} is {expected}, the downloaded file has {actual}")
    return 1


def main(argv=None):
    parser = argparse.ArgumentParser(description=__doc__)
    commands = parser.add_subparsers(dest="command", required=True)
    verify_command = commands.add_parser("verify")
    verify_command.add_argument("--file", required=True)
    verify_command.add_argument("--sha256", required=True)
    fetch_command = commands.add_parser("fetch")
    fetch_command.add_argument("--manifest", required=True)
    fetch_command.add_argument("--base", required=True, help="base URL of a Maven-layout repository (http, https or file)")
    fetch_command.add_argument("--dest", required=True)
    fetch_command.add_argument("--arch", required=True, help="runner architecture, for example ARM64 or X64")
    refresh_command = commands.add_parser("refresh", help="maintainer use: writes a manifest; never run in CI")
    refresh_command.add_argument("--paths", required=True, help="file with one relative Maven path per line")
    refresh_command.add_argument("--central", default="https://repo1.maven.org/maven2")
    refresh_command.add_argument("--mirror", required=True)
    refresh_command.add_argument("--out", required=True)
    refresh_command.add_argument("--mirror-only", action="store_true", help="record mirror digests without consulting Central")
    args = parser.parse_args(argv)
    try:
        if args.command == "verify":
            verify(args.file, args.sha256)
        elif args.command == "fetch":
            count = fetch(args.manifest, args.base, args.dest, args.arch)
            print(f"verified {count} files under {args.dest}")
        else:
            refresh(args.paths, args.central, args.mirror, args.out, args.mirror_only)
    except PinError as error:
        print(f"::error::{error}")
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())
