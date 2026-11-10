#!/usr/bin/env python3
"""Prove one `when (spec)` arm of RuntimeBackingPass.run() moved verbatim into its own apply<Variant> function.

usage: arm_body_check.py <git-ref> <variant>      check one variant
       arm_body_check.py <git-ref> --all          check all 12, plus run()-is-dispatch-only, order, max indent

Run from the repo root. <git-ref> is the pre-extraction ref (the old file is read with `git show`).
Per variant it checks, against the working-tree file:
  1. the old arm body (lines between `is RuntimeBackingSpec.<V> -> {` and its closing `}` at the same
     indent) equals the new `private fun apply<V>(...)` body, line by line after strip(), blank lines ignored;
  2. the signature is exactly the expected one (parameter names, order and types below);
  3. run() holds the three-line braced arm `is RuntimeBackingSpec.<V> -> {` / `apply<V>(spec, <params in order>)` / `}`
     (braced because ktlint's when-entry-bracing rejects a two-line unbraced entry, and no single-line
     form fits max_line_length=120 at that indent);
  4. `apply<V>(` occurs exactly twice in the file (one declaration, one call).
Prints `ARM-BODY-IDENTICAL <V> lines=<n>` per passing variant; exits 1 on the first failure.
"""
import subprocess
import sys

PATH = "kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt"

ORDER = [
    "CaseClass",
    "PlainAccessors",
    "DefaultForward",
    "OperatorAliasRoot",
    "DirectBoxBridgeRoot",
    "CtorDefaultForward",
    "EnumClass",
    "SuspendForward",
    "ValueClass",
    "ValueClassMemberBridgeRoot",
    "ValueClassErasureBridge",
    "ModuleFacade",
]

ROOT_ONLY = ["rootClassFile", "backedFiles", "skippedReasons"]
ROOT_AND_DIR = ["rootDir", "rootClassFile", "backedFiles", "skippedReasons"]
DIR_ONLY = ["rootDir", "backedFiles", "skippedReasons"]

PARAMS = {
    "CaseClass": ROOT_AND_DIR,
    "PlainAccessors": ROOT_AND_DIR,
    "DefaultForward": ROOT_AND_DIR,
    "OperatorAliasRoot": ROOT_ONLY,
    "DirectBoxBridgeRoot": ROOT_ONLY,
    "CtorDefaultForward": ROOT_ONLY,
    "EnumClass": ROOT_AND_DIR,
    "SuspendForward": ["rootClassFile", "skippedReasons", "verifiedMembers"],
    "ValueClass": DIR_ONLY,
    "ValueClassMemberBridgeRoot": ROOT_ONLY,
    "ValueClassErasureBridge": ROOT_ONLY,
    "ModuleFacade": DIR_ONLY,
}

TYPES = {
    "rootDir": "Path",
    "rootClassFile": "Path",
    "backedFiles": "MutableList<Path>",
    "skippedReasons": "MutableList<String>",
    "verifiedMembers": "MutableList<String>",
}

FORBIDDEN_IN_RUN = [
    "BackingResult",
    "RuntimeBacking.apply",
    "RuntimeBacking.verify",
    "Files.write",
    "Files.readAllBytes",
    "addPermittedSubclass",
    "for (parent",
    "for (forwarder",
    "requireNotNull",
]


def indent(line: str) -> int:
    return len(line) - len(line.lstrip(" "))


def block_after(lines, header_index):
    """Stripped non-blank lines after header_index up to the `}` at the header's own indent."""
    base = indent(lines[header_index])
    body = []
    for k in range(header_index + 1, len(lines)):
        if lines[k].strip() == "}" and indent(lines[k]) == base:
            return body, k
        if lines[k].strip():
            body.append(lines[k].strip())
    raise SystemExit(f"no closing brace for line {header_index + 1}")


def fail(msg: str) -> int:
    print(f"FAIL {msg}")
    return 1


def check(old, new, variant) -> int:
    header = f"is RuntimeBackingSpec.{variant} -> {{"
    old_h = [k for k, line in enumerate(old) if line.strip() == header]
    if len(old_h) != 1:
        return fail(f"{variant}: expected one `{header}` at the old ref, found {len(old_h)}")
    old_body, _ = block_after(old, old_h[0])

    decl = f"private fun apply{variant}("
    new_d = [k for k, line in enumerate(new) if line.strip().startswith(decl)]
    if len(new_d) != 1:
        return fail(f"{variant}: expected one `{decl}` in the working tree, found {len(new_d)}")
    d = new_d[0]
    k = d
    while not new[k].rstrip().endswith("{"):
        k += 1
    signature = " ".join(line.strip() for line in new[d : k + 1])
    signature = signature.replace("( ", "(").replace(", )", ")").replace(",)", ")")
    params = PARAMS[variant]
    want_sig = (
        f"private fun apply{variant}(spec: RuntimeBackingSpec.{variant}, "
        + ", ".join(f"{p}: {TYPES[p]}" for p in params)
        + ") {"
    )
    if signature != want_sig:
        return fail(f"{variant}: signature\n  got:  {signature}\n  want: {want_sig}")
    new_body = []
    for j in range(k + 1, len(new)):
        if new[j].strip() == "}" and indent(new[j]) == indent(new[d]):
            break
        if new[j].strip():
            new_body.append(new[j].strip())
    if new_body != old_body:
        import difflib

        print("\n".join(difflib.unified_diff(old_body, new_body, "old-arm", "new-fun", lineterm="")))
        return fail(f"{variant}: body differs")

    arm = [j for j, line in enumerate(new) if line.strip() == header]
    want_call = f"apply{variant}(spec, " + ", ".join(params) + ")"
    if len(arm) != 1 or new[arm[0] + 1].strip() != want_call or new[arm[0] + 2].strip() != "}":
        got = new[arm[0] + 1].strip() if len(arm) == 1 else f"{len(arm)} arm lines"
        return fail(f"{variant}: arm call\n  got:  {got}\n  want: {want_call}")
    uses = sum(line.count(f"apply{variant}(") for line in new)
    if uses != 2:
        return fail(f"{variant}: `apply{variant}(` occurs {uses} times, want 2")
    print(f"ARM-BODY-IDENTICAL {variant} lines={len(old_body)}")
    return 0


def check_all(new) -> int:
    run_start = next(k for k, line in enumerate(new) if line.strip().startswith("fun run(rootDir: Path)"))
    run_end = next(
        k for k in range(run_start, len(new)) if new[k].strip() == "return Report(backedFiles, skippedReasons, verifiedMembers)"
    )
    run_body = new[run_start : run_end + 1]
    for token in FORBIDDEN_IN_RUN:
        hits = [line.strip() for line in run_body if token in line]
        if hits:
            return fail(f"run() still contains `{token}`: {hits[0]}")
    arms = [line for line in run_body if line.strip().startswith("is RuntimeBackingSpec.") and line.strip().endswith(" -> {")]
    if len(arms) != 12:
        return fail(f"run() has {len(arms)} dispatch arms, want 12")
    decl_lines = []
    for variant in ORDER:
        decl_lines.append(next(k for k, line in enumerate(new) if line.strip().startswith(f"private fun apply{variant}(")))
    if decl_lines != sorted(decl_lines) or decl_lines[0] < run_end:
        return fail(f"apply functions are not declared after run() in branch order: {decl_lines}")
    max_indent = max(indent(line) for line in new if line.strip())
    print(f"RUN-DISPATCH-ONLY arms=12 run_lines={run_end - run_start + 2} max_indent={max_indent}")
    if max_indent > 28:
        return fail(f"max indent {max_indent} > 28")
    return 0


def main() -> int:
    if len(sys.argv) != 3:
        print(__doc__)
        return 2
    ref, what = sys.argv[1:3]
    old = subprocess.run(["git", "show", f"{ref}:{PATH}"], capture_output=True, text=True, check=True).stdout.splitlines()
    with open(PATH, encoding="utf-8") as handle:
        new = handle.read().splitlines()
    variants = ORDER if what == "--all" else [what]
    for variant in variants:
        if variant not in PARAMS:
            return fail(f"unknown variant {variant}")
        if check(old, new, variant):
            return 1
    if what == "--all":
        return check_all(new)
    return 0


if __name__ == "__main__":
    sys.exit(main())
