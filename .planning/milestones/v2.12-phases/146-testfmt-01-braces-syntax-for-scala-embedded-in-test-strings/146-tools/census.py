#!/usr/bin/env python3
"""Phase 146 census of Scala source embedded in Kotlin strings.

  census.py [--tsv | --detail | --summary] [--root DIR]

Run from the repo root of a checkout (or pass --root). Reads tracked .kt files under src/test, src/testFixtures and
kettle-testkit/src/main (git ls-files) and extracts every triple-quoted string. A string is classified:
  SCALA-MARKED   preceded within 3 lines by `//language=Scala` or `@Language("Scala")`
  SCALA-HEUR     no marker, contains Scala-only syntax (def, extends, case class, given, extension, new T(...), `=>`-less
                 `import x.*` alone is NOT enough) and no Kotlin-only syntax (fun, data class, interface, val x: T =)
  KOTLIN         marker Kotlin, or Kotlin-only syntax
  OTHER          anything else (JSON, build scripts, text); never touched
Only SCALA-* strings are measured. Per string:
  lines              number of lines
  collapsed          lines where an indentation-block header and its first body statement share one line
  colon_open         lines whose code part ends with `:` and starts a template or lambda block
                     (class/object/trait/enum/extension/given/new .../`xs.map:`)
  with_open          `given ... with` lines
  eq_block           lines ending with `=` whose body on the next lines is a block (>1 body line or a body that starts with a
                     definition)
  lambda_open        `xs.map: x =>` / `xs.foreach: (a, b) =>` lambda-colon headers with a deeper body
  ctl_block          if/else/while/for/try/finally/match/catch/then/do lines without a brace whose body is a multi-line block
  end_marker         `end X` lines
  braces_tail        lines ending with `{` (already braces; informational)
  interp             1 if the string contains a Kotlin template (`$name` or `${`), else 0
  raw_dollar         number of `${'$'}` escapes
  trim               trimIndent / trimMargin / none after the closing quotes
  sink               COMPILED if the file references a Scala-compiling fixture API, TEXT otherwise (file level hint;
                     per-string classification is done by the executor, see 146-RULES.md section 4)
  pos                1 if the FILE also matches a position-sensitivity pattern
Output: --tsv one row per file (path, module, scale counters, flags), --detail one row per string (path, start line, class,
counters), --summary the totals per module (default).
"""
import collections
import os
import re
import subprocess
import sys

SCOPES = ("/src/test/", "/src/testFixtures/", "kettle-testkit/src/main/")
RAW = re.compile(r'"""(.*?)"""', re.S)
MARK_SCALA = re.compile(r'//\s*language\s*=\s*Scala|@Language\(\s*"Scala"', re.I)
MARK_KOTLIN = re.compile(r'//\s*language\s*=\s*(kotlin|java|json|kts)|@Language\(\s*"(kotlin|java|JSON|kts)', re.I)
SCALA_ONLY = re.compile(
    r"^\s*(def |case class |case object |given |extension |enum |object \w+ extends |class \w+.* extends |trait \w+|"
    r"inline def |transparent |opaque type |using |import scala\.)|\bnew \w[\w.]*\(|\bextends \w|=> ", re.M)
KOTLIN_ONLY = re.compile(r"^\s*(fun |data class |interface |override fun |suspend fun |@file:|companion object)", re.M)
SINKS = re.compile(
    r"ScalaExecFixture|TastyDumpFixture|ScalaOracle|ScalaCompile|scala-cli|ScalaFixtures|\.scala\"|writeScala|scalac|"
    r"ConsumerFixture|PluginDeriveFixture|compileScala|ScalaCompiler|dotty\.tools")
POS = re.compile(
    r"\bline(Number|s)?\b|LineNumber|Position|[a-zA-Z]\.scala:\d+|:\d+:\d+|startLine|sourcePos|\.pos\b|\.line\b|\bcolumn\b", re.I)
ESC_OPEN = re.compile(r'"\s*(?:(?:private|final|sealed|abstract|case|open|inline|transparent) )*(?:class|object|trait|enum|extension|given)\b[^"\n]*(?:\:|\bwith)\s*(?:\\n)?"')
ESC_NL = re.compile(r'"[^"\n]*\\n[^"\n]*(?:\bdef |\bobject |\bclass |\btrait |\bgiven |\bextension )[^"\n]*"')
TEMPLATE = re.compile(r"\$(\w|\{)")
RAW_DOLLAR = re.compile(r"\$\{'\$'\}")
DEF_START = re.compile(r"^(val|var|def|lazy val|given|import|type|class|object|trait|case class|enum|extension|inline def|private|protected|final|override|opaque)\b")
HEADER_COLLAPSE = [
    re.compile(r"^\s*(?:(?:private|final|sealed|abstract|case|open|inline|transparent) )*(?:class|object|trait|enum|extension|given)\b[^{}]*?(?<![=!<>])\: +(?:def|val|var|case|class|object|trait|type|import|private|override|inline|final)\b"),
    re.compile(r"^\s*(?:(?:private|override|inline|final|transparent) )*def \w+[^=\n{]*=[ ]+(?:val|var|def|import|type|class|object|trait)\b"),
    re.compile(r"^\s*(?:(?:private|override|inline|final) )*(?:val|var) \w+[^=\n{]*=[ ]+(?:val|var|def)\b"),
    re.compile(r"\bgiven\b[^{}\n]*\bwith +(?:def|val|type)\b"),
    re.compile(r"\bobject \w+[^{}\n:]*:[ ]+(?:def|val)\b"),
]


LAMBDA_COLON = re.compile(r"\w[\w)\]]*:\s*(?:\w+|\([^)]*\))(?:\s*:\s*[\w\[\], .]+)?\s*=>$")
ESC_HEADER = re.compile(r"^\s*(?:(?:private|final|sealed|abstract|case|open|inline|transparent|override) )*(?:class|object|trait|enum|extension|given|def|package)\b")
ESC_LIT = re.compile(r'"((?:\\.|[^"\\\n])*)"')


def mask_raw(src):
    return RAW.sub(lambda m: re.sub(r"[^\n]", " ", m.group(0)), src)


def esc_scan(src):
    """Regular string literals (outside triple-quoted strings) that carry Scala block headers.

    Returns (line, text, Counter) per candidate. esc_open: a header that opens an indentation block (single-line header ending in
    `:` or `with`, or a multi-line literal for which measure() finds a construct); esc_eq: a `def ... =` header ending the literal
    (body on the next appended line, to be braced or ledgered); esc_nl: the literal contains an escaped newline."""
    out = []
    masked = mask_raw(src)
    for m in ESC_LIT.finditer(masked):
        text = m.group(1)
        parts = text.split("\\n")
        if not any(ESC_HEADER.match(x) for x in parts):
            continue
        body = "\n".join(parts)
        c = measure(body)
        last = parts[-1] if parts[-1].strip() else (parts[-2] if len(parts) > 1 else "")
        lastcode = code_part(last).strip()
        open_ = sum(c[k] for k in ("collapsed", "colon_open", "with_open", "eq_block", "ctl_block", "lambda_open", "end_marker"))
        header = ESC_HEADER.match(last) is not None
        if header and (lastcode.endswith(":") or re.search(r"\bwith$", lastcode)) and not lastcode.endswith("::"):
            open_ += 1
        r = collections.Counter()
        r["esc_open"] = 1 if open_ else 0
        r["esc_eq"] = 1 if header and lastcode.endswith("=") and re.match(r"^\s*(?:\w+ )*def\b", last) else 0
        r["esc_nl"] = 1 if len(parts) > 1 else 0
        out.append((src.count("\n", 0, m.start()) + 1, text, r))
    return out


def code_part(line):
    i = line.find("//")
    if i >= 0 and line.count('"', 0, i) % 2 == 0:
        line = line[:i]
    return line.rstrip()


def indent(line):
    return len(line) - len(line.lstrip())


def classify(prefix, body):
    tail = prefix[-240:]
    if MARK_KOTLIN.search(tail):
        return "KOTLIN"
    if MARK_SCALA.search(tail):
        return "SCALA-MARKED"
    if KOTLIN_ONLY.search(body):
        return "KOTLIN"
    if SCALA_ONLY.search(body):
        return "SCALA-HEUR"
    return "OTHER"


def measure(body):
    lines = body.split("\n")
    c = collections.Counter()
    c["lines"] = len(lines)
    nonblank = [i for i, l in enumerate(lines) if l.strip()]
    for k, i in enumerate(nonblank):
        raw = lines[i]
        code = code_part(raw).strip()
        if not code:
            continue
        nxt = lines[nonblank[k + 1]] if k + 1 < len(nonblank) else ""
        deeper = bool(nxt.strip()) and indent(nxt) > indent(raw)
        if any(p.search(code) for p in HEADER_COLLAPSE):
            c["collapsed"] += 1
        if re.match(r"^end \w+", code) or code == "end":
            c["end_marker"] += 1
        if code.endswith("{"):
            c["braces_tail"] += 1
            continue
        if deeper and LAMBDA_COLON.search(code) and "{" not in code and not re.match(r"^(case|catch|val|var|def|type)\b", code):
            c["lambda_open"] += 1
        elif re.search(r"\bgiven\b.*\bwith$", code) or code == "with":
            c["with_open"] += 1
        elif code.endswith(":") and not code.endswith("::") and (
                re.match(r"^(?:(?:private|final|sealed|abstract|case|open|inline|transparent|implicit) )*(class|object|trait|enum|extension|given|new|package)\b", code)
                or re.search(r"\w[\w)\]]*:$", code) and not re.match(r"^(case|val|var|def|type)\b", code)) and deeper:
            c["colon_open"] += 1
        elif code.endswith("=") and deeper:
            body_lines = []
            j = k + 1
            while j < len(nonblank) and indent(lines[nonblank[j]]) > indent(raw):
                body_lines.append(lines[nonblank[j]].strip())
                j += 1
            if len(body_lines) > 1 or (body_lines and DEF_START.match(body_lines[0])):
                c["eq_block"] += 1
        elif deeper and re.search(r"(\bthen|\bdo|\belse|\btry|\bfinally|\bmatch|\bcatch)$", code):
            c["ctl_block"] += 1
        elif deeper and re.match(r"^(if|while|for)\b", code) and not code.endswith(("(", ",")) and "then" not in code and "do" not in code and "{" not in code:
            c["ctl_block"] += 1
    return c


def collect(root):
    out = subprocess.check_output(["git", "ls-files", "*.kt"], cwd=root, text=True).split("\n")
    files = [p for p in out if p and any(s in "/" + p for s in SCOPES)]
    rows = []
    for p in files:
        src = open(os.path.join(root, p), encoding="utf-8").read()
        sink = "COMPILED" if SINKS.search(src) else "TEXT"
        pos = 1 if POS.search(src) else 0
        c = collections.Counter()
        for _, _, r in esc_scan(src):
            c.update(r)
        if c["esc_open"] or c["esc_eq"] or c["esc_nl"]:
            rows.append((p, 0, "ESCAPED", c, "none", sink, pos))
        for m in RAW.finditer(src):
            body = m.group(1)
            kind = classify(src[: m.start()], body)
            if kind not in ("SCALA-MARKED", "SCALA-HEUR"):
                continue
            line = src.count("\n", 0, m.start()) + 1
            after = src[m.end(): m.end() + 40]
            trim = "trimIndent" if after.startswith(".trimIndent") else "trimMargin" if after.startswith(".trimMargin") else "none"
            c = measure(body)
            c["interp"] = 1 if TEMPLATE.search(RAW_DOLLAR.sub("", body)) else 0
            c["raw_dollar"] = len(RAW_DOLLAR.findall(body))
            rows.append((p, line, kind, c, trim, sink, pos))
    return rows


def module_of(p):
    return p.split("/")[0]


COUNTERS = ["lines", "collapsed", "colon_open", "with_open", "eq_block", "ctl_block", "end_marker", "braces_tail", "interp", "raw_dollar", "esc_open", "esc_eq", "esc_nl", "lambda_open"]


def main(argv):
    root = "."
    if "--root" in argv:
        root = argv[argv.index("--root") + 1]
    rows = collect(root)
    if "--detail" in argv:
        print("path\tline\tclass\ttrim\tsink\tpos\t" + "\t".join(COUNTERS))
        for p, line, kind, c, trim, sink, pos in rows:
            print(f"{p}\t{line}\t{kind}\t{trim}\t{sink}\t{pos}\t" + "\t".join(str(c[k]) for k in COUNTERS))
        return
    per = collections.OrderedDict()
    for p, line, kind, c, trim, sink, pos in rows:
        d = per.setdefault(p, collections.Counter())
        d["strings"] += 0 if kind == "ESCAPED" else 1
        for k in COUNTERS:
            d[k] += c[k]
        d["heur"] += 1 if kind == "SCALA-HEUR" else 0
        d["compiled"] = 1 if sink == "COMPILED" else 0
        d["pos"] = pos
    if "--tsv" in argv:
        print("path\tmodule\twork\tstrings\theur\tcompiled\tpos\t" + "\t".join(COUNTERS))
        for p, d in sorted(per.items()):
            work = d["collapsed"] + d["colon_open"] + d["with_open"] + d["eq_block"] + d["ctl_block"] + d["lambda_open"] + d["esc_open"] + d["esc_eq"]
            print(f"{p}\t{module_of(p)}\t{work}\t{d['strings']}\t{d['heur']}\t{d['compiled']}\t{d['pos']}\t" + "\t".join(str(d[k]) for k in COUNTERS))
        return
    tot = collections.defaultdict(collections.Counter)
    for p, d in per.items():
        t = tot[module_of(p)]
        t["files"] += 1
        for k in ["strings", "heur", "collapsed", "colon_open", "with_open", "eq_block", "ctl_block", "end_marker", "lambda_open", "esc_open", "esc_eq", "esc_nl", "interp", "compiled", "pos"]:
            t[k] += d[k]
        t["work_files"] += 1 if (d["collapsed"] + d["colon_open"] + d["with_open"] + d["eq_block"] + d["ctl_block"] + d["lambda_open"] + d["esc_open"] + d["esc_eq"]) else 0
    keys = ["files", "work_files", "strings", "heur", "collapsed", "colon_open", "with_open", "eq_block", "ctl_block", "end_marker", "lambda_open", "esc_open", "esc_eq", "esc_nl", "interp", "compiled", "pos"]
    print("module\t" + "\t".join(keys))
    allt = collections.Counter()
    for m, t in sorted(tot.items()):
        print(m + "\t" + "\t".join(str(t[k]) for k in keys))
        allt.update(t)
    print("TOTAL\t" + "\t".join(str(allt[k]) for k in keys))


if __name__ == "__main__":
    main(sys.argv[1:])
