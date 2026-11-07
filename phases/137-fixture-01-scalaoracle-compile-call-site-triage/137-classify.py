#!/usr/bin/env python3
"""Ordered-rule classifier for the ScalaOracle.compile call-site triage (Phase 137).

`draft` reads the frozen universe (137-SNAPSHOT-counts.txt) and emits a mechanical,
ordered-rule first-pass classification for every file in it. `render` later merges
Plan 02's hand-read verdicts (137-HANDREAD.tsv) with the draft and writes the
generated block of 137-TRIAGE.md.

Never re-greps for the universe: the snapshot is the only source of the file list.
"""
from __future__ import annotations

import argparse
import re
import sys
from pathlib import Path

PD = Path(__file__).resolve().parent
SNAPSHOT_COUNTS = PD / "137-SNAPSHOT-counts.txt"
DRAFT_TSV = PD / "137-classify-draft.tsv"
QUEUE_TXT = PD / "137-HANDREAD-QUEUE.txt"
HANDREAD_TSV = PD / "137-HANDREAD.tsv"
TRIAGE_MD = PD / "137-TRIAGE.md"

REPO_ROOT = PD.parents[2]

BEGIN_MARKER = "<!-- BEGIN GENERATED -->"
END_MARKER = "<!-- END GENERATED -->"

S1_RE = re.compile(r"KettleEmittedClasspath\.(from|fromFiles)|ArrowEmittedClasspath")
S2_RE = re.compile(r"compilePlainFixtureJar|DerivedJarAssembler\.assemble")
S3_RE = re.compile(r"writeUnits\(|Scala3TreePickler|TastyFileWriter")
S3B_RE = re.compile(r"\bScala3(ClassDef|SourceUnit|Trait|CaseClass|EnumRoot|ObjectDef|DefDef|TypeAlias|Enum)\(")
S4_RE = re.compile(r"AstDecoder|TastyDump")

FROMFILES_RE = re.compile(r"KettleEmittedClasspath\.fromFiles")
ARROW_RE = re.compile(r"ArrowEmittedClasspath")
RUN_RE = re.compile(r"invokeObjectMethod")
NEG_RE = re.compile(r"assertFalse\(\w+\.success")
TEST_RE = re.compile(r"@Test\b")

SIGNAL_ORDER = ["S1", "S2", "S3", "S3b", "S4"]
CLUSTERS = ["C1", "C2", "C3", "C4", "C5", "C6"]

DEFAULT_REASON = {
    "C1": "no compiler-plugin-derivation folder family exists today; targets the "
    "new ConsumerFixture-family FIXTURE-02a/Phase 138 builds.",
    "C3": 'kettle-test-authoring: "Typed model inputs stay in Kotlin, not declarative '
    'folders"; RuntimeBackingSpecFixture revert (62282ed0) precedent.',
    "C4": "fits the existing TastyDumpFixture(SCALA)/ScalaExecFixture family; no new infra needed.",
    "C5": "fixture-runner plumbing; the mechanism itself, not a migration target.",
    "C6": "historical phase-evidence file under .planning/, not live test source.",
}
DEFAULT_TARGET = {
    "C1": "new-plugin-derive",
    "C3": "none",
    "C4": "TastyDumpFixture(SCALA)|ScalaExecFixture",
    "C5": "none",
    "C6": "none",
}
DEFAULT_VERDICT = {"C1": "a", "C3": "b", "C4": "a", "C5": "c", "C6": "c"}

TAG_ORDER = ["fromFiles", "arrow", "run", "neg", "also-S3", "also-S2"]


def read_snapshot() -> list[tuple[str, int]]:
    rows = []
    for line in SNAPSHOT_COUNTS.read_text().splitlines():
        if not line:
            continue
        path, count = line.rsplit(":", 1)
        rows.append((path, int(count)))
    return rows


def module_of(path: str) -> str:
    return path.split("/", 1)[0]


def signals_for(text: str) -> dict[str, bool]:
    return {
        "S1": bool(S1_RE.search(text)),
        "S2": bool(S2_RE.search(text)),
        "S3": bool(S3_RE.search(text)),
        "S3b": bool(S3B_RE.search(text)),
        "S4": bool(S4_RE.search(text)),
    }


def tags_for(text: str, sig: dict[str, bool]) -> list[str]:
    tags = []
    if FROMFILES_RE.search(text):
        tags.append("fromFiles")
    if ARROW_RE.search(text):
        tags.append("arrow")
    if RUN_RE.search(text):
        tags.append("run")
    if NEG_RE.search(text):
        tags.append("neg")
    if sig["S3"] or sig["S3b"]:
        tags.append("also-S3")
    if sig["S2"]:
        tags.append("also-S2")
    return tags


def classify(path: str, module: str, sig: dict[str, bool]) -> tuple[str, str, str]:
    """Ordered rules, first match wins. Path rules (R6/R5) beat content rules."""
    if path.startswith(".planning/"):
        return "C6", "c", "none"
    if "/src/main/" in path or "/fixture/" in path:
        return "C5", "c", "none"
    if sig["S1"]:
        return "C1", "a", "new-plugin-derive"
    if sig["S2"]:
        return "C2", "?", "-"
    if sig["S3"] or sig["S3b"]:
        return "C3", "b", "none"
    if sig["S4"] and module == "kettle-tasty-emitter":
        return "C4", "a", "TastyDumpFixture(SCALA)|ScalaExecFixture"
    return "C2", "?", "-"


def queue_reasons_for(path: str, cluster: str, sig: dict[str, bool]) -> list[str]:
    """Only files NOT decided by R6/R5 are ever queued."""
    if path.startswith(".planning/") or "/src/main/" in path or "/fixture/" in path:
        return []
    reasons = []
    categories = [sig["S1"], sig["S2"], sig["S3"] or sig["S3b"], sig["S4"]]
    matched = sum(1 for c in categories if c)
    if matched >= 2:
        reasons.append("multi")
    if matched == 0:
        reasons.append("zero")
    if cluster == "C2":
        reasons.append("residue")
    if cluster == "C4":
        reasons.append("c4-confirm")
    if path.endswith("GroundTruthTest.kt") and cluster != "C4":
        reasons.append("groundtruth-name")
    return reasons


def join_or_dash(items: list[str]) -> str:
    return ",".join(items) if items else "-"


def build_draft_rows() -> list[dict[str, str]]:
    rows = []
    for path, count in read_snapshot():
        module = module_of(path)
        text = (REPO_ROOT / path).read_text(encoding="utf-8", errors="replace")
        sig = signals_for(text)
        cluster, verdict, target = classify(path, module, sig)
        tags = tags_for(text, sig)
        methods = len(TEST_RE.findall(text))
        reasons = queue_reasons_for(path, cluster, sig)
        rows.append(
            {
                "path": path,
                "module": module,
                "count": str(count),
                "signals": join_or_dash([s for s in SIGNAL_ORDER if sig.get(s)]),
                "draft_cluster": cluster,
                "draft_verdict": verdict,
                "draft_target": target,
                "tags": join_or_dash(tags),
                "methods": str(methods),
                "queue_reasons": join_or_dash(reasons),
            }
        )
    return rows


DRAFT_COLUMNS = [
    "path",
    "module",
    "count",
    "signals",
    "draft_cluster",
    "draft_verdict",
    "draft_target",
    "tags",
    "methods",
    "queue_reasons",
]


def cmd_draft(_args: argparse.Namespace) -> int:
    rows = build_draft_rows()

    with DRAFT_TSV.open("w", encoding="utf-8") as f:
        f.write("\t".join(DRAFT_COLUMNS) + "\n")
        for row in rows:
            f.write("\t".join(row[c] for c in DRAFT_COLUMNS) + "\n")

    queued = [r for r in rows if r["queue_reasons"] != "-"]
    with QUEUE_TXT.open("w", encoding="utf-8") as f:
        for row in sorted(queued, key=lambda r: r["path"]):
            f.write(f"{row['path']}\t{row['queue_reasons']}\n")

    print(f"draft rows: {len(rows)}")
    for cluster in CLUSTERS:
        in_cluster = [r for r in rows if r["draft_cluster"] == cluster]
        sites = sum(int(r["count"]) for r in in_cluster)
        print(f"  {cluster}: files={len(in_cluster)} sites={sites}")
    print(f"hand-read queue: {len(queued)}")
    reason_counts: dict[str, int] = {}
    for row in queued:
        for reason in row["queue_reasons"].split(","):
            reason_counts[reason] = reason_counts.get(reason, 0) + 1
    for reason, n in sorted(reason_counts.items()):
        print(f"  {reason}: {n}")
    return 0


# ---------------------------------------------------------------------------
# render
# ---------------------------------------------------------------------------


def read_draft_tsv() -> list[dict[str, str]]:
    lines = DRAFT_TSV.read_text(encoding="utf-8").splitlines()
    header = lines[0].split("\t")
    rows = []
    for line in lines[1:]:
        if not line:
            continue
        cells = line.split("\t")
        rows.append(dict(zip(header, cells)))
    return rows


HANDREAD_COLUMNS = [
    "path",
    "cluster",
    "verdict",
    "target",
    "reason",
    "subnote",
    "site_split",
    "evidence",
]


def read_handread_tsv() -> dict[str, dict[str, str]]:
    if not HANDREAD_TSV.exists():
        return {}
    lines = HANDREAD_TSV.read_text(encoding="utf-8").splitlines()
    header = lines[0].split("\t")
    out = {}
    for line in lines[1:]:
        if not line:
            continue
        cells = line.split("\t")
        row = dict(zip(header, cells))
        out[row["path"]] = row
    return out


def read_queue() -> list[tuple[str, str]]:
    if not QUEUE_TXT.exists():
        return []
    out = []
    for line in QUEUE_TXT.read_text(encoding="utf-8").splitlines():
        if not line:
            continue
        path, reasons = line.split("\t", 1)
        out.append((path, reasons))
    return out


def parse_site_split(site_split: str) -> dict[str, int]:
    out: dict[str, int] = {}
    if site_split in ("-", ""):
        return out
    for part in site_split.split(","):
        cluster, n = part.split("=")
        out[cluster] = int(n)
    return out


def subnote_for(tags: str, methods: str) -> str:
    base = f"methods={methods}"
    if tags != "-":
        base += f"; tags={tags}"
    return base


def md_cell(value: str) -> str:
    return value if value not in ("", None) else "-"


def md_row(cells: list[str]) -> str:
    return "| " + " | ".join(md_cell(c) for c in cells) + " |"


def cmd_render(_args: argparse.Namespace) -> int:
    draft_rows = read_draft_tsv()
    handread = read_handread_tsv()
    queue = read_queue()
    queue_paths = {p for p, _ in queue}

    errors = []

    for path in queue_paths:
        if path not in handread:
            errors.append(f"queued path has no HANDREAD row: {path}")

    final_rows = []
    for row in draft_rows:
        path = row["path"]
        hr = handread.get(path)
        if hr is not None:
            cluster = hr["cluster"]
            verdict = hr["verdict"]
            target = hr["target"]
            reason = hr["reason"]
            subnote = hr["subnote"]
            site_split = hr.get("site_split", "-")
            evidence = hr.get("evidence", "-")
        else:
            cluster = row["draft_cluster"]
            verdict = row["draft_verdict"]
            target = row["draft_target"]
            reason = DEFAULT_REASON.get(cluster, "-")
            subnote = subnote_for(row["tags"], row["methods"])
            site_split = "-"
            evidence = "-"

        if cluster == "C2" and verdict == "?":
            errors.append(f"unresolved C2 verdict for {path}")

        split_map = parse_site_split(site_split)
        if split_map:
            total = sum(split_map.values())
            if total != int(row["count"]):
                errors.append(
                    f"site_split sum {total} != count {row['count']} for {path}"
                )

        final_rows.append(
            {
                "path": path,
                "module": row["module"],
                "count": row["count"],
                "cluster": cluster,
                "verdict": verdict,
                "target": target,
                "reason": reason,
                "subnote": subnote,
                "site_split": site_split,
                "evidence": evidence,
                "tags": row["tags"],
            }
        )

    for row in final_rows:
        for key in ("reason", "subnote", "target", "evidence"):
            if " | " in row[key]:
                errors.append(f"cell contains ' | ' in {key} for {row['path']}")

    if errors:
        for e in errors:
            print(f"RENDER FAIL: {e}", file=sys.stderr)
        return 1

    lines: list[str] = []

    # (1) Cluster Summary
    lines.append("## Cluster Summary")
    lines.append("| Cluster | Files | File-primary sites | Site-level sites | Default verdict | Target |")
    lines.append("|---|---|---|---|---|---|")
    for i, cluster in enumerate(CLUSTERS, start=1):
        in_cluster = [r for r in final_rows if r["cluster"] == cluster]
        files = len(in_cluster)
        primary_sites = sum(int(r["count"]) for r in in_cluster)
        site_level = 0
        for r in final_rows:
            split_map = parse_site_split(r["site_split"])
            if split_map:
                site_level += split_map.get(cluster, 0)
            elif r["cluster"] == cluster:
                site_level += int(r["count"])
        default_verdict = DEFAULT_VERDICT.get(cluster, "-")
        default_target = DEFAULT_TARGET.get(cluster, "-")
        lines.append(
            md_row([f"S-C{i}", str(files), str(primary_sites), str(site_level), default_verdict, default_target])
        )
    lines.append("")

    # (2) Verdict Summary
    lines.append("## Verdict Summary")
    lines.append("| Verdict | Files | Sites |")
    lines.append("|---|---|---|")
    for letter in ("a", "b", "c"):
        in_verdict = [r for r in final_rows if r["verdict"] == letter]
        lines.append(md_row([f"V-{letter}", str(len(in_verdict)), str(sum(int(r["count"]) for r in in_verdict))]))
    lines.append("")

    # (3) Per-File Triage
    lines.append("## Per-File Triage")
    lines.append("| ID | Path | Module | Count | Cluster | Verdict | Target | Reason | Subnote |")
    lines.append("|---|---|---|---|---|---|---|---|---|")
    for i, r in enumerate(final_rows, start=1):
        tid = f"T-{i:03d}"
        lines.append(
            md_row(
                [
                    tid,
                    r["path"],
                    r["module"],
                    r["count"],
                    r["cluster"],
                    r["verdict"],
                    r["target"],
                    r["reason"],
                    r["subnote"],
                ]
            )
        )
    lines.append("")

    # (4) Mixed-Shape Site Splits
    lines.append("## Mixed-Shape Site Splits")
    lines.append("| ID | Path | Split | Note |")
    lines.append("|---|---|---|---|")
    mi = 0
    for r in final_rows:
        if r["site_split"] not in ("-", ""):
            mi += 1
            lines.append(md_row([f"M-{mi:03d}", r["path"], r["site_split"], r["evidence"]]))
    lines.append("")

    # (5) Hand-Read Log
    lines.append("## Hand-Read Log")
    lines.append("| ID | Path | Queue Reasons | Evidence | Decision |")
    lines.append("|---|---|---|---|---|")
    for i, (path, reasons) in enumerate(sorted(queue, key=lambda t: t[0]), start=1):
        hr = handread.get(path, {})
        decision = f"{hr.get('cluster', '-')}/{hr.get('verdict', '-')}/{hr.get('target', '-')}"
        lines.append(md_row([f"H-{i:03d}", path, reasons, hr.get("evidence", "-"), decision]))
    lines.append("")

    # (6) Cluster 1 Shape Variety
    lines.append("## Cluster 1 Shape Variety")
    lines.append("| Tag | Files | Sites |")
    lines.append("|---|---|---|")
    c1_rows = [r for r in final_rows if r["cluster"] == "C1"]
    for tag in TAG_ORDER:
        tagged = [r for r in c1_rows if tag in r["tags"].split(",")]
        lines.append(md_row([tag, str(len(tagged)), str(sum(int(r["count"]) for r in tagged))]))
    lines.append("")

    block = "\n".join(lines)

    if TRIAGE_MD.exists():
        content = TRIAGE_MD.read_text(encoding="utf-8")
        if BEGIN_MARKER in content and END_MARKER in content:
            pre = content.split(BEGIN_MARKER)[0]
            post = content.split(END_MARKER)[1]
            new_content = pre + BEGIN_MARKER + "\n" + block + "\n" + END_MARKER + post
        else:
            new_content = content + f"\n{BEGIN_MARKER}\n{block}\n{END_MARKER}\n"
    else:
        new_content = f"{BEGIN_MARKER}\n{block}\n{END_MARKER}\n"

    TRIAGE_MD.write_text(new_content, encoding="utf-8")
    print(f"rendered {len(final_rows)} rows into {TRIAGE_MD}")
    return 0


def main() -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("draft", help="Emit the mechanical ordered-rule draft classification.")
    sub.add_parser("render", help="Merge HANDREAD overrides into 137-TRIAGE.md's generated block.")
    args = parser.parse_args()

    if args.command == "draft":
        return cmd_draft(args)
    if args.command == "render":
        return cmd_render(args)
    parser.error(f"unknown command {args.command!r}")
    return 2


if __name__ == "__main__":
    raise SystemExit(main())
