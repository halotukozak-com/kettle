"""Classify and rewrite occurrences of the `dev.kettle` token (Phase 156, PKG-RENAME-01).

Usage (python3 -I): classify.py {census|apply|draft-prose} <worktree-root>

One token, several meanings: Kotlin/Scala package, Maven group, Gradle plugin id. Every hit
is classified by POSITIVE patterns only. A hit no rule claims is UNCLASSIFIED and the script
exits 1; there is no default-to-package fallthrough.

Classes and replacements (sep is the separator found in the text: `.`, `/`, `\\.` or `_`):
  PACKAGE      dev<sep>kettle -> halotukozak<sep>kettle
  MAVEN-GROUP  dev<sep>kettle -> com<sep>halotukozak
  PLUGIN-ID    dev<sep>kettle -> com<sep>halotukozak<sep>kettle   (.consumer suffix is kept)
  CONST-EXACT  same replacement as PLUGIN-ID / MAVEN-GROUP, selected by an exact file rule
  PROSE-*      bare token on a comment/markdown line, resolved ONLY through prose-overrides.tsv
"""

import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path

TOOLS = Path(__file__).resolve().parent
OVERRIDES = TOOLS / "prose-overrides.tsv"

TOKEN = re.compile(r"dev(\\\\\.|\\\.|[./_])kettle")
PROSE_TARGETS = {"group", "plugin-id", "plugin-id-consumer", "package"}
PROSE_CLASS = {
    "group": "PROSE-GROUP",
    "plugin-id": "PROSE-PLUGIN-ID",
    "plugin-id-consumer": "PROSE-PLUGIN-ID",
    "package": "PROSE-PACKAGE",
}
KIND_OF_CLASS = {
    "PACKAGE": "package",
    "PROSE-PACKAGE": "package",
    "MAVEN-GROUP": "group",
    "PROSE-GROUP": "group",
    "PLUGIN-ID": "plugin-id",
    "PROSE-PLUGIN-ID": "plugin-id",
}

# CONST-EXACT: (path suffix, line regex) -> kind. The regex must match the line and the token
# must lie inside the matched span.
CONST_EXACT = [
    ("kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt", r'const val GROUP_ID: String = "dev\.kettle"', "group"),
    ("kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt", r'const val GRADLE_PLUGIN_ID: String = "dev\.kettle"', "plugin-id"),
    ("kettle-model/src/main/kotlin/dev/kettle/model/KettlePluginCoordinates.kt", r'const val PLUGIN_ID: String = "dev\.kettle\.kettle-compiler-plugin"', "plugin-id"),
    ("kettle-model/src/test/kotlin/dev/kettle/model/KettlePluginCoordinatesTest.kt", r'PLUGIN_ID shouldBe "dev\.kettle\.kettle-compiler-plugin"', "plugin-id"),
    ("kettle-model/src/test/kotlin/dev/kettle/model/KettlePluginCoordinatesTest.kt", r'GROUP_ID shouldBe "dev\.kettle"', "group"),
    ("kettle-model/src/test/kotlin/dev/kettle/model/KettlePluginCoordinatesTest.kt", r'GRADLE_PLUGIN_ID shouldBe "dev\.kettle"', "plugin-id"),
    ("kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/MillPluginFixture.kt", r'const val ORG = "dev\.kettle"', "group"),
    ("kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/SbtPluginFixture.kt", r'const val ORG = "dev\.kettle"', "group"),
    ("kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/KettleGradlePluginTest.kt", r'groupId shouldBe "dev\.kettle"', "group"),
    # ToyFixtureHygieneTest greps the testkit build script for dependency lines, i.e. group text.
    ("kettle-testkit/src/test/kotlin/dev/kettle/testkit/ToyFixtureHygieneTest.kt", r'Regex\("""toyFixture\.\*dev\\\.kettle"""\)', "group"),
    # Gradle repository content filter regex: excludes the project's Maven group from the mirror.
    (".github/actions/maven-mirror/mirror.init.gradle", r"excludeGroupByRegex\('\(dev\\\\\.kettle\|", "group"),
]
CONST_EXACT = [(p, re.compile(r), k) for p, r, k in CONST_EXACT]

PLUGIN_ID_RES = [
    re.compile(r'id\(\s*"dev\.kettle(\.consumer)?"\)'),
    re.compile(r'id\s*=\s*"dev\.kettle(\.consumer)?"'),
]
# Compiler plugin id string (never a package, even though it is dotted).
COMPILER_PLUGIN_ID = re.compile(r"dev\.kettle\.kettle-compiler-plugin")

MAVEN_GROUP_RES = [
    re.compile(r'"dev\.kettle"\s*%%?\s*"'),
    re.compile(r'organization\s*:?=\s*"dev\.kettle"'),
    re.compile(r'addSbtPlugin\(\s*"dev\.kettle"'),
    re.compile(r'\bgroup\s*=\s*"dev\.kettle"'),
    re.compile(r"dev\.kettle:kettle-"),
    re.compile(r"dev\.kettle:\*"),
    re.compile(r"\.m2/repository/dev/kettle"),
    re.compile(r"kettle-test-repo/dev/kettle"),
    re.compile(r'\.resolve\("dev/kettle"\)'),
    re.compile(r'\.resolve\("dev\.kettle/'),
    re.compile(r"dev/kettle/kettle-"),
    re.compile(r"<repo>/dev\.kettle/"),
    re.compile(r"no dev/kettle dir under"),
]
PACKAGE_LINE = re.compile(r"^\s*(package|import) dev\.kettle\b")
DOTTED_NEXT = re.compile(r"(\\\\\.|\\\.|\.)[A-Za-z_*]")
CONSUMER_BARE = re.compile(r"dev\.kettle\.consumer(?!\.[A-Za-z_*]|/|[A-Za-z0-9_-])")

SOURCE_COMMENT_START = ("//", "*", "/*", "#", "<!--")
PROSE_EXTENSIONS = (".md", ".txt")


@dataclass
class Hit:
    path: str
    line: int
    cls: str
    old: str
    new: str
    start: int
    end: int
    text: str


def new_text(kind: str, sep: str) -> str:
    if kind == "package":
        return "halotukozak" + sep + "kettle"
    if kind == "group":
        return "com" + sep + "halotukozak"
    return "com" + sep + "halotukozak" + sep + "kettle"


def covered(spans: list[tuple[int, int]], pos: int) -> bool:
    return any(s <= pos < e for s, e in spans)


def span_matches(regexes, line):
    for rx in regexes:
        for m in rx.finditer(line):
            yield m.start(), m.end()


def is_comment_line(path: str, line: str) -> bool:
    return path.endswith(PROSE_EXTENSIONS) or line.lstrip().startswith(SOURCE_COMMENT_START)


def load_overrides(path: Path = OVERRIDES) -> dict[tuple[str, int], str]:
    table: dict[tuple[str, int], str] = {}
    if not path.exists():
        return table
    for raw in path.read_text().splitlines():
        if not raw.strip() or raw.startswith("#"):
            continue
        f, ln, target = raw.split("\t")[:3]
        table[(f, int(ln))] = target
    return table


def classify_line(path: str, lineno: int, line: str, overrides: dict) -> list[Hit]:
    hits: list[Hit] = []
    const_spans = []
    for suffix, rx, kind in CONST_EXACT:
        if path == suffix:
            const_spans += [(m.start(), m.end(), kind) for m in rx.finditer(line)]
    plugin_spans = list(span_matches(PLUGIN_ID_RES, line)) + list(span_matches([COMPILER_PLUGIN_ID], line))
    group_spans = list(span_matches(MAVEN_GROUP_RES, line))
    package_line = PACKAGE_LINE.match(line)
    prose = is_comment_line(path, line)
    for m in TOKEN.finditer(line):
        sep = m.group(1)
        pos, end = m.start(), m.end()
        rest = line[end:]
        cls: str | None = None
        kind: str | None = None
        for s, e, k in const_spans:
            if s <= pos < e:
                cls, kind = "CONST-EXACT", k
                break
        if cls is None and covered(plugin_spans, pos):
            cls, kind = "PLUGIN-ID", "plugin-id"
        if cls is None and covered(group_spans, pos):
            cls, kind = "MAVEN-GROUP", "group"
        if cls is None and package_line and line.find("dev.kettle") == pos:
            cls, kind = "PACKAGE", "package"
        if cls is None and sep == "_":
            cls, kind = "PACKAGE", "package"
        if cls is None and sep == "/" and (rest.startswith("/") or rest[:1] in ('"', "]", "`")):
            cls, kind = "PACKAGE", "package"
        if cls is None and sep not in ("/", "_") and DOTTED_NEXT.match(rest):
            if not (prose and CONSUMER_BARE.match(line, pos)):
                cls, kind = "PACKAGE", "package"
        if cls is None and prose:
            target = overrides.get((path, lineno))
            if target in PROSE_TARGETS:
                cls, kind = PROSE_CLASS[target], KIND_OF_CLASS[PROSE_CLASS[target]]
        if cls is None:
            hits.append(Hit(path, lineno, "UNCLASSIFIED", m.group(0), "", pos, end, line))
        else:
            hits.append(Hit(path, lineno, cls, m.group(0), new_text(kind, sep), pos, end, line))
    return hits


def tracked_files(root: Path) -> list[str]:
    out = subprocess.run(
        ["git", "-C", str(root), "ls-files", "-z", "--", ".", ":!.planning"],
        check=True, capture_output=True,
    ).stdout.decode()
    return [p for p in out.split("\0") if p]


def scan(root: Path, overrides: dict) -> list[Hit]:
    hits: list[Hit] = []
    for rel in tracked_files(root):
        file = root / rel
        try:
            text = file.read_text(encoding="utf-8")
        except (UnicodeDecodeError, FileNotFoundError, IsADirectoryError):
            continue
        if "kettle" not in text:
            continue
        for i, line in enumerate(text.split("\n"), start=1):
            if TOKEN.search(line):
                hits += classify_line(rel, i, line, overrides)
    return hits


def apply(root: Path, hits: list[Hit]) -> None:
    by_file: dict[str, list[Hit]] = {}
    for h in hits:
        by_file.setdefault(h.path, []).append(h)
    for rel, file_hits in by_file.items():
        file = root / rel
        lines = file.read_text(encoding="utf-8").split("\n")
        for h in sorted(file_hits, key=lambda x: (x.line, -x.start)):
            ln = lines[h.line - 1]
            lines[h.line - 1] = ln[: h.start] + h.new + ln[h.end :]
        file.write_text("\n".join(lines), encoding="utf-8")


def draft_prose(root: Path) -> None:
    """Write the draft prose-overrides.tsv: bare hits on comment/markdown lines, with defaults."""
    rows = []
    for h in scan(root, {}):
        if h.cls != "UNCLASSIFIED":
            continue
        line = h.text
        if not is_comment_line(h.path, line):
            continue
        low = line.lower()
        if CONSUMER_BARE.match(line, h.start) and re.search(r"plugin|consumer-side|inert", low):
            target = "plugin-id-consumer"
        elif re.search(r"group|artifact|organization|coordinate", low):
            target = "group"
        elif re.search(r"plugin|\bid\b|marker|publication", low):
            target = "plugin-id"
        else:
            target = "TODO"
        rows.append((h.path, h.line, target, line.strip()[:160]))
    seen = set()
    out = ["# file\tline\ttarget\ttext   (target in: group, plugin-id, plugin-id-consumer, package)"]
    for r in rows:
        if (r[0], r[1]) in seen:
            continue
        seen.add((r[0], r[1]))
        out.append("\t".join(str(c) for c in r))
    OVERRIDES.write_text("\n".join(out) + "\n")
    print(f"draft written: {len(seen)} rows")


NON_PACKAGE = {"CONST-EXACT", "PLUGIN-ID", "MAVEN-GROUP", "PROSE-GROUP", "PROSE-PLUGIN-ID"}


def census(root: Path) -> int:
    hits = scan(root, load_overrides())
    totals: dict[str, int] = {}
    for h in hits:
        totals[h.cls] = totals.get(h.cls, 0) + 1
    with open(TOOLS / "occurrences.tsv", "w") as f:
        f.write("# file\tline\tclass\told\tnew\n")
        for h in hits:
            f.write(f"{h.path}\t{h.line}\t{h.cls}\t{h.old}\t{h.new}\n")
    with open(TOOLS / "non-package-hits.tsv", "w") as f:
        f.write("# file\tline\tclass\told\tnew\ttext\n")
        for h in hits:
            if h.cls in NON_PACKAGE:
                f.write(f"{h.path}\t{h.line}\t{h.cls}\t{h.old}\t{h.new}\t{h.text.strip()[:140]}\n")
    for cls, n in sorted(totals.items()):
        print(f"{cls}\t{n}")
    print(f"TOTAL\t{len(hits)}")
    bad = [h for h in hits if h.cls == "UNCLASSIFIED"]
    for h in bad:
        print(f"UNCLASSIFIED {h.path}:{h.line}: {h.text.strip()[:140]}", file=sys.stderr)
    if bad:
        return 1
    for need in ("CONST-EXACT", "PLUGIN-ID", "MAVEN-GROUP"):
        if totals.get(need, 0) == 0:
            print(f"FAIL: no {need} hits found (gate is vacuous)", file=sys.stderr)
            return 1
    return 0


def main() -> int:
    mode, root = sys.argv[1], Path(sys.argv[2])
    if mode == "draft-prose":
        draft_prose(root)
        return 0
    if mode == "census":
        return census(root)
    if mode == "apply":
        hits = scan(root, load_overrides())
        bad = [h for h in hits if h.cls == "UNCLASSIFIED"]
        for h in bad:
            print(f"UNCLASSIFIED {h.path}:{h.line}: {h.text.strip()[:140]}", file=sys.stderr)
        if bad:
            return 1
        apply(root, hits)
        return 0
    print(__doc__)
    return 2


if __name__ == "__main__":
    sys.exit(main())
