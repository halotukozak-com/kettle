#!/usr/bin/env python3
"""Behaviour-unchanged proof for a formatting-only change.

  javap-parity.py [--raw] <before-module-dir> <after-module-dir> [<before-module-dir> <after-module-dir> ...]

For every .class under <dir>/build/classes/kotlin/{main,test} (and build/classes/java/{main,test} when present) the tool
disassembles the class with `javap -c -p -constants` (no -l, so line-number tables are not compared) and compares the
text between the two trees.

Default mode normalises each method body before comparing: `nop` instructions are dropped, instruction offsets are
replaced by instruction ordinals (branch, switch and exception-table targets included), local-variable slots are renumbered
in first-use order and constant-pool indices are dropped. Opcodes, constants, invoked members, field references and
member order are untouched. A class whose raw text differs but whose normalised text is equal counts as normalised noise;
any other difference is printed as `STRUCTURAL-DIFF <class> <member>` with the first differing lines.

--normalize-rename maps the after side's `halotukozak/kettle` / `halotukozak.kettle` back to `dev/kettle` / `dev.kettle` (and the synthetic
`$com_halotukozak_kettle_<module>` internal-visibility suffix back to `$dev_kettle_kettle_<module>`; class keys and disassembly text) and blanks the 7-char value-class mangling hash (`name-Bxw6faI`), which Kotlin derives from the class FQN, so a
package rename compares as no difference.

--raw compares the literal javap text (any difference is a DISASSEMBLY-DIFF).

Exit 0 only when both trees hold the same class set and no class has a structural or class-set difference.
"""
import concurrent.futures
import os
import re
import subprocess
import sys
from collections import namedtuple

ROOTS = ["build/classes/kotlin/main", "build/classes/kotlin/test", "build/classes/java/main", "build/classes/java/test"]

INSTRUCTION = re.compile(r"^(\s+)(\d+): (\S+)(.*)$")
SWITCH_ENTRY = re.compile(r"^(\s+)(\d+|default): (\d+)\s*$")
EXCEPTION_ROW = re.compile(r"^(\s+)(\d+)(\s+)(\d+)(\s+)(\d+)(\s+)(.*)$")
LOCAL_OP = re.compile(r"^[ilfda](?:load|store)(?:_(\d))?$")
POOL_INDEX = re.compile(r"#\d+")
MEMBER_HEADER = re.compile(r"^  \S")
CODE_LINE = re.compile(r"^\s{4}Code:\s*$")
BRANCH_OPERAND = re.compile(r"^(\s+)(-?\d+)\s*$")

CompareResult = namedtuple("CompareResult", "status diffs")


def classes(module_dir):
    found = {}
    for root in ROOTS:
        base = os.path.join(module_dir, root)
        for dirpath, _, names in os.walk(base):
            for n in names:
                if n.endswith(".class"):
                    full = os.path.join(dirpath, n)
                    found[root + "/" + os.path.relpath(full, base)] = full
    return found


RENAME_PAIRS = (
    ("halotukozak/kettle", "dev/kettle"),
    ("halotukozak.kettle", "dev.kettle"),
    ("com_halotukozak_kettle", "dev_kettle_kettle"),
)


MANGLE_HASH = re.compile(r"-[A-Za-z0-9_-]{7}(?=[(:$\"]|$)|_[A-Za-z0-9_-]{7}(?=\$)", re.MULTILINE)


def blank_mangle_hashes(text):
    """Blank value-class mangling hashes, which Kotlin derives from the class FQN (applied to both sides)."""
    return MANGLE_HASH.sub("<hash>", text)


def undo_rename(text):
    for new, old in RENAME_PAIRS:
        text = text.replace(new, old)
    return blank_mangle_hashes(text)


def disassemble(path):
    out = subprocess.run(["javap", "-c", "-p", "-constants", path], capture_output=True, text=True)
    if out.returncode != 0:
        return "JAVAP-FAILED " + out.stderr
    return "\n".join(l for l in out.stdout.splitlines() if not l.startswith("Compiled from"))


def is_code_line(line):
    return bool(
        INSTRUCTION.match(line)
        or SWITCH_ENTRY.match(line)
        or EXCEPTION_ROW.match(line)
        or re.match(r"^\s+(\}|Exception table:|from\s+to\s+target type)\s*$", line)
        or CODE_LINE.match(line)
    )


def normalise(text):
    """Return the disassembly as a list of lines with every method body normalised."""
    out = []
    code = None
    for line in text.splitlines():
        if CODE_LINE.match(line):
            if code is not None:
                out.extend(normalise_body(code))
            out.append(line)
            code = []
        elif code is not None and is_code_line(line) and (line.startswith("    ") or not line.startswith("}")):
            code.append(line)
        else:
            if code is not None:
                out.extend(normalise_body(code))
                code = None
            out.append(line)
    if code is not None:
        out.extend(normalise_body(code))
    return out


def normalise_body(lines):
    offsets = {}
    ordinal = 0
    for line in lines:
        match = INSTRUCTION.match(line)
        if match is None:
            continue
        offsets[int(match.group(2))] = ordinal
        if match.group(3) != "nop":
            ordinal += 1

    slots = {}

    def local(slot):
        return "L%d" % slots.setdefault(slot, len(slots))

    def target(value):
        return "@%d" % offsets.get(int(value), -1)

    result = []
    in_switch = False
    for line in lines:
        instruction = INSTRUCTION.match(line)
        if instruction is not None and not in_switch:
            op, rest = instruction.group(3), instruction.group(4)
            if op == "nop":
                continue
            result.append("      " + normalise_instruction(op, rest, local, target))
            in_switch = op in ("tableswitch", "lookupswitch")
            continue
        entry = SWITCH_ENTRY.match(line)
        if entry is not None and in_switch:
            result.append("      %s: %s" % (entry.group(2), target(entry.group(3))))
            continue
        if in_switch and line.strip() == "}":
            in_switch = False
            result.append("      }")
            continue
        row = EXCEPTION_ROW.match(line)
        if row is not None and not in_switch:
            result.append("      %s %s %s %s" % (target(row.group(2)), target(row.group(4)), target(row.group(6)), row.group(8)))
            continue
        result.append(line)
    return result


def normalise_instruction(op, rest, local, target):
    rest = re.sub(r"\s+", " ", POOL_INDEX.sub("#", rest))
    local_op = LOCAL_OP.match(op)
    if local_op is not None:
        slot = local_op.group(1)
        if slot is None:
            slot = rest.split()[0]
        return "%s %s" % (op.split("_")[0], local(int(slot)))
    if op == "iinc":
        slot, _, delta = rest.strip().partition(",")
        return "iinc %s,%s" % (local(int(slot)), delta)
    if op == "ret":
        return "ret %s" % local(int(rest.strip()))
    if op.startswith("if") or op in ("goto", "goto_w", "jsr", "jsr_w"):
        operand = BRANCH_OPERAND.match(rest.rstrip())
        if operand is not None:
            return "%s %s" % (op, target(operand.group(2)))
    return (op + rest).rstrip()


def segments(lines):
    """Split a normalised listing into (member header, lines) pairs; header '' precedes the first member."""
    result = [("", [])]
    for line in lines:
        if MEMBER_HEADER.match(line):
            result.append((line.strip(), []))
        else:
            result[-1][1].append(line)
    return result


def first_difference(a, b, width=3):
    for i in range(max(len(a), len(b))):
        left = a[i] if i < len(a) else "<end>"
        right = b[i] if i < len(b) else "<end>"
        if left != right:
            return "before: %s | after: %s" % (" / ".join(map(str.strip, a[i:i + width])), " / ".join(map(str.strip, b[i:i + width])))
    return ""


def compare_class(name, before, after):
    if before == after:
        return CompareResult("IDENTICAL", [])
    left, right = normalise(before), normalise(after)
    if left == right:
        return CompareResult("NOISE", [])
    diffs = []
    left_segments, right_segments = segments(left), segments(right)
    if [h for h, _ in left_segments] != [h for h, _ in right_segments]:
        before_members = [h for h, _ in left_segments]
        after_members = [h for h, _ in right_segments]
        only_before = [h for h in before_members if h not in after_members]
        only_after = [h for h in after_members if h not in before_members]
        detail = "member-set/order differs; only before: %s; only after: %s" % (only_before, only_after)
        diffs.append("STRUCTURAL-DIFF %s %s" % (name, detail))
        return CompareResult("DIFF", diffs)
    for (header, a), (_, b) in zip(left_segments, right_segments):
        if a != b:
            diffs.append("STRUCTURAL-DIFF %s %s %s" % (name, header or "<class header>", first_difference(a, b)))
    return CompareResult("DIFF", diffs)


def totals_line(total, noise, differences):
    return "classes compared=%d normalised-noise=%d differences=%d" % (total, noise, differences)


def exit_code(differences):
    return 1 if differences else 0


def main():
    args = sys.argv[1:]
    raw = "--raw" in args
    renamed = "--normalize-rename" in args
    args = [a for a in args if a not in ("--raw", "--normalize-rename")]
    if len(args) < 2 or len(args) % 2:
        sys.exit(__doc__)
    bad = noise = total = 0
    with concurrent.futures.ThreadPoolExecutor(max_workers=8) as pool:
        for b_dir, a_dir in zip(args[0::2], args[1::2]):
            before, after = classes(b_dir), classes(a_dir)
            if renamed:
                after = {undo_rename(k): v for k, v in after.items()}
            if not before:
                sys.exit("no classes under " + b_dir + "/build/classes: compile first")
            for key in sorted(set(before) ^ set(after)):
                bad += 1
                print("CLASS-SET-DIFF", b_dir, key)
            keys = sorted(set(before) & set(after))
            texts = list(pool.map(disassemble, [before[k] for k in keys] + [after[k] for k in keys]))
            half = len(keys)
            if renamed:
                texts[:half] = [blank_mangle_hashes(t) for t in texts[:half]]
                texts[half:] = [undo_rename(t) for t in texts[half:]]
            for i, key in enumerate(keys):
                total += 1
                if raw:
                    if texts[i] != texts[half + i]:
                        bad += 1
                        if bad <= 50:
                            print("DISASSEMBLY-DIFF", b_dir, key)
                    continue
                result = compare_class(key, texts[i], texts[half + i])
                if result.status == "NOISE":
                    noise += 1
                elif result.status == "DIFF":
                    bad += 1
                    for line in result.diffs:
                        print(line.replace("STRUCTURAL-DIFF " + key, "STRUCTURAL-DIFF " + b_dir + "/" + key, 1))
    print(totals_line(total, noise, bad))
    sys.exit(exit_code(bad))


if __name__ == "__main__":
    main()
