"""One-shot triage of IDEA lint_files output (JSON {"items": [...]}) into a routed TSV.

Usage: python3 -I triage.py RAW.json [RAW2.json ...] > 185-inspection.tsv
The IDE tool reports no inspection ids, so the `category` column is the description with quoted names
replaced by X. Rules are ordered; the first match wins. Every row gets a route and a reason.
"""
import json
import re
import sys

COLUMNS = ["module", "file", "line", "severity", "category", "kind", "routed_to", "reason", "description"]

IDE_NOISE = "IDE could not resolve the Scala 3 compiler/stdlib classes on its classpath; cascade of unresolved types, not a source defect"
STYLE = "style-only; stays with v0.30 (idiomatic Kotlin)"


def module_of(path):
    return path.split("/", 1)[0]


def category(description):
    return re.sub(r"'[^']*'|\"[^\"]*\"", "X", description)


def classify(path, severity, description, line_text):
    """Return (kind, routed_to, reason)."""
    name = path.rsplit("/", 1)[-1]
    if severity == "ERROR" or "Unreachable code" in description:
        if "Value class cannot have properties" in description:
            return "other", "dropped", "false positive: IDE does not model `companion { }` blocks, so companion vals read as value-class fields"
        return "other", "dropped", IDE_NOISE
    if "is never used" in description and "Receiver parameter" not in description:
        if name == "KettleScalafmt.kt":
            return "dead-code", "dropped", "false positive: called from the root build.gradle.kts, which the IDE does not index as a use"
        if "/emitter/asm/" in path:
            return "dead-code", "dropped", "complete typed facade over ASM; member has no consumer, member-level removal is a Phase 189 (CLEAN-01) decision"
        if "standaloneNestedModuleSpecsFor" in description:
            return "dead-code", "186", "private forwarder with no call site (referenced only from KDoc); delete with the slice that touches RuntimeBackingSpecBuilders.kt"
        return "dead-code", "dropped", "unreviewed unused member; see 185-INSPECTION.md"
    if "Receiver parameter is never used" in description:
        return "other", "dropped", "false positive: companion-block member syntax, the receiver is the companion by construction"
    if "Value of parameter" in description and "is always" in description:
        return "dead-code", "186", "redundant argument: a private helper always receives the same constant"
    if "Unused import directive" in description:
        return "dead-code", "186", "unused import; fold into the slice that touches the file"
    if "Duplicated code fragment" in description:
        return "duplicate", "186", "IDE-detected duplicate; confirm and extract when the slice touches the file"
    if "Property with" in description and "Array" in description:
        return "other", "188", "ByteArray in a data class without equals/hashCode; address with the Scala3TreePickler split (188-01)"
    if "Declaration name mismatch" in description:
        return "other", "188", "destructuring names differ from component names in Scala3TreePickler; address with 188-01"
    if "Cannot resolve link" in description:
        return "other", "dropped", "KDoc link text, not code; comment hygiene belongs to Phase 190"
    if "should start with a lowercase letter" in description or "should not contain underscores" in description \
            or "should not start with an uppercase" in description:
        return "other", "dropped", "naming style of a deliberate constant or factory: " + STYLE
    return "other", "dropped", STYLE


def rows(raw_paths):
    for raw in raw_paths:
        with open(raw, encoding="utf-8") as handle:
            data = json.load(handle)
        for item in data["items"]:
            path = item["filePath"]
            for problem in item["problems"]:
                description = problem["description"]
                kind, route, reason = classify(path, problem["severity"], description, problem.get("lineText", ""))
                yield [module_of(path), path, str(problem["line"]), problem["severity"], category(description),
                       kind, route, reason, description.replace("\t", " ").replace("\n", " ")]


def main(argv):
    print("\t".join(COLUMNS))
    for row in sorted(rows(argv[1:])):
        print("\t".join(row))


if __name__ == "__main__":
    main(sys.argv)
