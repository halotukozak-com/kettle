#!/usr/bin/env python3
"""One-shot TASTY byte-equality snapshot helper.

  apply <Scala3TreePickler.kt>   install a temporary hash-dump hook around `pickle` (env KETTLE_TASTY_DUMP)
  revert <Scala3TreePickler.kt>  remove the hook again
  normalize <raw> <out.tsv>      sort -u the raw dump into a snapshot
  compare <before.tsv> <after.tsv>  exit non-zero on any differing, missing or extra unit
"""
import sys

SIG = "    fun pickle(unit: Scala3SourceUnit): ByteArray {"
HOOKED_SIG = "    private fun pickleUnhooked(unit: Scala3SourceUnit): ByteArray {"
MARK = "    // TASTY-HASH-HOOK-BEGIN"
END = "    // TASTY-HASH-HOOK-END\n"
HOOK = MARK + """
    fun pickle(unit: Scala3SourceUnit): ByteArray {
        val bytes = pickleUnhooked(unit)
        val path = System.getenv("KETTLE_TASTY_DUMP")
        if (path != null) {
            val md = java.security.MessageDigest.getInstance("SHA-256")
            md.update(bytes)
            md.update(names.toByteArray())
            val key = unit.packageName.toString() + "/" + unit.classDef?.simpleName + "/" + unit.objectDef?.simpleName
            val line = key + "\\t" + md.digest().joinToString("") { "%02x".format(it) } + "\\n"
            java.io.FileOutputStream(path, true).use { it.write(line.toByteArray()) }
        }
        return bytes
    }
""" + END


def apply(text):
    if MARK in text:
        raise SystemExit("hook already applied")
    if SIG not in text:
        raise SystemExit("pickle signature not found")
    return text.replace(SIG, HOOK + HOOKED_SIG, 1)


def revert(text):
    i = text.find(MARK)
    if i < 0:
        raise SystemExit("hook not present")
    j = text.index(END) + len(END)
    return text[:i] + text[j:].replace(HOOKED_SIG, SIG, 1)


def normalize(lines):
    out = sorted({l.rstrip("\n") for l in lines if l.strip()})
    return out


def parse(lines):
    pairs = set()
    for l in lines:
        if not l.strip():
            continue
        key, h = l.rstrip("\n").split("\t")
        pairs.add((key, h))
    return pairs


def compare(before, after):
    b, a = parse(before), parse(after)
    problems = []
    for p in sorted(b - a):
        problems.append("MISSING-OR-DIFFERENT " + "\t".join(p))
    for p in sorted(a - b):
        problems.append("EXTRA-OR-DIFFERENT " + "\t".join(p))
    return problems


def main(argv):
    cmd = argv[1]
    if cmd in ("apply", "revert"):
        p = argv[2]
        t = open(p).read()
        open(p, "w").write(apply(t) if cmd == "apply" else revert(t))
    elif cmd == "normalize":
        res = normalize(open(argv[2]).readlines())
        open(argv[3], "w").write("\n".join(res) + "\n")
        print("units=%d" % len(res))
    elif cmd == "compare":
        probs = compare(open(argv[2]).readlines(), open(argv[3]).readlines())
        for p in probs:
            print(p)
        n = len(parse(open(argv[2]).readlines()))
        m = len(parse(open(argv[3]).readlines()))
        print("before=%d after=%d differences=%d" % (n, m, len(probs)))
        return 1 if probs else 0
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv))
