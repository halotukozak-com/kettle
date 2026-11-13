#!/usr/bin/env python3
"""Move the named `when (spec)` arms of RuntimeBackingPass.run() into private apply<Variant> functions.

usage: extract_arm.py <variant> [<variant> ...]       (run from the repo root; edits the file in place)

For each variant, in the order given:
  - the arm `is RuntimeBackingSpec.<V> -> { <body> }` becomes the three-line arm
    `is RuntimeBackingSpec.<V> -> {` / `apply<V>(spec, <params>)` / `}`;
  - `private fun apply<V>(spec: RuntimeBackingSpec.<V>, <params>) { <body> }` is appended just before the
    object's closing brace, so functions land after run() in the order they are extracted;
  - the body is moved line for line; the only change is removing the 20 spaces of indent the arm had
    over a function body (arm body at 28 spaces -> function body at 8). Blank lines stay blank.
Parameter lists come from arm_body_check.PARAMS, so the extraction and its proof share one table.
"""
import importlib.util
import os
import sys

sys.dont_write_bytecode = True
HERE = os.path.dirname(os.path.abspath(__file__))
_spec = importlib.util.spec_from_file_location("arm_body_check", os.path.join(HERE, "arm_body_check.py"))
abc = importlib.util.module_from_spec(_spec)
_spec.loader.exec_module(abc)


def extract(lines, variant):
    header = f"is RuntimeBackingSpec.{variant} -> {{"
    hits = [k for k, line in enumerate(lines) if line.strip() == header]
    if len(hits) != 1:
        raise SystemExit(f"{variant}: expected one `{header}`, found {len(hits)}")
    i = hits[0]
    ind = abc.indent(lines[i])
    j = i + 1
    while not (lines[j].strip() == "}" and abc.indent(lines[j]) == ind):
        j += 1
    body = lines[i + 1 : j]
    if lines[i + 1].strip().startswith(f"apply{variant}("):
        raise SystemExit(f"{variant}: already extracted")
    shift = ind + 4 - 8
    for line in body:
        if line.strip() and abc.indent(line) < ind + 4:
            raise SystemExit(f"{variant}: body line under-indented: {line!r}")
    params = abc.PARAMS[variant]
    arm = [
        " " * ind + header,
        " " * (ind + 4) + f"apply{variant}(spec, " + ", ".join(params) + ")",
        " " * ind + "}",
    ]
    lines = lines[:i] + arm + lines[j + 1 :]
    fun = ["", f"    private fun apply{variant}(", f"        spec: RuntimeBackingSpec.{variant},"]
    fun += [f"        {p}: {abc.TYPES[p]}," for p in params]
    fun += ["    ) {"]
    fun += [line[shift:] if line.strip() else "" for line in body]
    fun += ["    }"]
    close = max(k for k, line in enumerate(lines) if line == "}")
    return lines[:close] + fun + lines[close:]


def main() -> int:
    if len(sys.argv) < 2:
        print(__doc__)
        return 2
    with open(abc.PATH, encoding="utf-8") as handle:
        text = handle.read()
    trailing_newline = text.endswith("\n")
    lines = text.splitlines()
    for variant in sys.argv[1:]:
        if variant not in abc.PARAMS:
            raise SystemExit(f"unknown variant {variant}")
        lines = extract(lines, variant)
        print(f"EXTRACTED {variant}")
    with open(abc.PATH, "w", encoding="utf-8") as handle:
        handle.write("\n".join(lines) + ("\n" if trailing_newline else ""))
    return 0


if __name__ == "__main__":
    sys.exit(main())
