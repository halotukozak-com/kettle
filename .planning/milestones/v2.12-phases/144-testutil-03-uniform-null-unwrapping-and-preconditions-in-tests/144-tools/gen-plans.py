#!/usr/bin/env python3
"""Render the Phase 144 batch plans (03..18) from batch-lists.tsv.

  gen-plans.py <batch-lists.tsv> <phase-dir>

Writes <phase-dir>/144-NN-PLAN.md for every numeric plan in the TSV. The file lists, site counts and module sets come only
from the TSV, so the plans can be regenerated after a batch-lists.py rerun. Wave numbers come from WAVES below.
"""
import ast
import json
import collections
import os
import sys

PHASE = "144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests"
P = f".planning/phases/{PHASE}"
# Per-module gates: the Phase 150 batch plans that edit the same module's test files. A Phase 144 batch for a module may start
# when all of them have landed (their SUMMARY exists), never earlier and never concurrently with one of them.
GATES = {
    "kettle-tasty-emitter": ["150-07", "150-08", "150-09", "150-10"],
    "kettle-mapper": ["150-11", "150-12", "150-13"],
    "kettle-compiler-plugin": ["150-14", "150-15"],
    "kettle-testkit": ["150-16", "150-17"],
    "kettle-model": ["150-18"],
    "kettle-metadata-frontend": ["150-19"],
    "kettle-gradle-plugin": ["150-20"],
    "kettle-consumer": ["150-21"],
    "kettle-consumer-support": ["150-21"],
    "kettle-util": ["150-21"],
}
# Modules whose batches use the matcher plan 144-02 (compiler-plugin: KModule lookups; testkit: AnnotationNode matchers).
NEEDS_MATCHERS = {"kettle-compiler-plugin", "kettle-testkit"}
MATCHER_PLAN = "144-02"

# Parity-only modules: plan -> modules whose test classes consume a migrated testFixtures file (scope-tests.py selects the
# consumer classes that mention the file's declarations). Found by `git grep` of the fixture's declaration names.
EXTRA_PARITY = {18: [("kettle-gradle-plugin", "kettle-util/src/testFixtures/kotlin/dev/kettle/util/JarEntries.kt")]}

HARD = """<hard_constraints>
1. NEVER run gsd-tools write subcommands (state advance-plan / update-progress / record-session / record-metric, roadmap update-plan-progress, phase complete, milestone complete, commit). Never edit ROADMAP.md, REQUIREMENTS.md, STATE.md. Never push. Never post GitHub comments.
2. Gradle runs ONLY in your own detached worktrees under the session scratchpad, never in /Users/bartlomiejkozak/IdeaProjects/kettle. At most 3 executors run per wave.
3. Foreign dirty/staged files in the main tree are OFF-LIMITS (144-RULES.md section 2 item 3 and 144-tools/foreign-dirty.txt): snapshot `git status --short` first; never edit, stage, restore or commit a path you did not create. A listed file that is dirty in the main tree at commit time stays unmigrated and is picked up by plan 144-19.
4. Commit ONLY with the temp-index/commit-tree recipe in 144-RULES.md section 4 (literal paths, compare-and-swap update-ref, never `git commit -- $VAR`, no --amend). Every commit message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. Verify with `git show --stat --format=%h HEAD`.
5. No emojis. No GSD phase/plan/requirement IDs in code comments; cut comment volume. Never weaken a test; never delete or rename a test method; per-testcase PASS/FAIL/ERROR/SKIP must be unchanged. Never edit a production (`src/main`) file (a matcher plan adds NEW files only where its action says so).
6. This plan may start only after the Phase 150 batch plans of its own module have landed (the `ls` lines in Preconditions) and never runs concurrently with a plan that edits the same files (144-RULES.md section 0 scheduling table, script-checked). If any precondition `ls` fails, STOP and report to the orchestrator without editing anything.
</hard_constraints>"""


def kinds_text(c):
    names = [("bang", "!!"), ("reqnn", "requireNotNull"), ("check", "check"), ("require", "require"), ("error", "error"), ("elvis_fail", "?: fail")]
    parts = [f"{label} {c[k]}" for k, label in names if c.get(k)]
    if c.get("elvis_err"):
        parts.append(f"of which `?: error` {c['elvis_err']}")
    return ", ".join(parts)


def main(tsv, phase_dir):
    rows = collections.defaultdict(list)
    for line in list(open(tsv, encoding="utf-8"))[1:]:
        plan, module, p, n, kinds = line.rstrip("\n").split("\t")
        if plan == "DEFER":
            continue
        rows[int(plan)].append((module, p, int(n), ast.literal_eval(kinds)))
    for plan, files in sorted(rows.items()):
        nn = f"{plan:02d}"
        modules = []
        for m, *_ in files:
            if m not in modules:
                modules.append(m)
        total = sum(f[2] for f in files)
        # split into two halves by cumulative sites, never inside a file
        half, acc, cut = total / 2.0, 0, 0
        for i, f in enumerate(files):
            acc += f[2]
            cut = i + 1
            if acc >= half:
                break
        if cut >= len(files):
            cut = max(1, len(files) - 1)
        first, second = files[:cut], files[cut:]
        mod_list = ", ".join(modules)
        extra = EXTRA_PARITY.get(plan, [])
        parity_modules = modules + [m for m, _ in extra if m not in modules]
        baselines = []
        for m in parity_modules:
            for side in ("before", "after"):
                for ext in ("totals", "cases"):
                    baselines.append(f"  - {P}/144-baselines/{m}-144-{nn}.{side}.{ext}")
        fm_files = "\n".join(f"  - {f[1]}" for f in files)
        gates = []
        for m in modules:
            for g in GATES[m]:
                if g not in gates:
                    gates.append(g)
        needs_matchers = any(m in NEEDS_MATCHERS for m in modules)
        deps144 = json.dumps(["144-01"] + ([MATCHER_PLAN] if needs_matchers else []))
        ext_deps = json.dumps(gates)
        gate_ls = "\n".join(f"ls .planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/{g}-SUMMARY.md" for g in gates)
        matcher_ls = f"\nls {P}/{MATCHER_PLAN}-SUMMARY.md" if needs_matchers else ""

        def listing(fs):
            return "\n".join(f"    - {f[1]} ({f[2]} sites: {kinds_text(f[3])})" for f in fs)

        def paths(fs):
            return " ".join(f[1] for f in fs)

        parity_cmds = []
        for m in modules:
            mf = " ".join(f[1] for f in files if f[0] == m)
            parity_cmds.append(f"{m}: `FILTERS=$(python3 -B -I $TOOLS/scope-tests.py {m} {mf})`")
        for m, fx in extra:
            parity_cmds.append(f"{m} (consumer of the migrated fixture file, parity only, no edits): `FILTERS=$(python3 -B -I $TOOLS/scope-tests.py {m} {fx})`")
        parity_text = "\n".join(f"    - {c}" for c in parity_cmds)
        compare_cmds = "\n".join(
            f"    <automated>python3 -B -I /Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py compare $SCR/wt-144-{nn}-after/{P}/144-baselines/{m}-144-{nn}.before $SCR/wt-144-{nn}-after/{P}/144-baselines/{m}-144-{nn}.after</automated>"
            for m in parity_modules
        )
        compile_cmd = " && ".join(f"./gradlew :{m}:compileTestKotlin --console=plain" for m in parity_modules)
        resid = f"cd $SCR/wt-144-{nn}-after && python3 -B -I {P}/144-tools/residual.py --ledger {P}/144-keep-ledger.tsv --ledger {P}/144-{nn}-keep.tsv"
        text = f"""---
phase: {PHASE}
plan: {nn}
type: execute
wave: 0
depends_on: {deps144}
external_dependencies: {ext_deps}
files_modified:
{fm_files}
{chr(10).join(baselines)}
  - {P}/144-{nn}-keep.tsv
  - {P}/144-{nn}-SUMMARY.md
autonomous: true
requirements: [TESTUTIL-03]
must_haves:
  truths:
    - "No test-side !!, requireNotNull, ?: error, ?: fail, or check/require on a test condition remains in this plan's {len(files)} files and no `error(` call remains except the exception-type-observed sites in {P}/144-{nn}-keep.tsv or the shared keep ledger"
    - "The class-scoped before/after per-testcase run of the affected test classes in {', '.join(parity_modules)} is identical (compare exits 0 per module)"
    - "assume* calls are untouched; no production file is edited; no test method is added, removed, renamed or reordered"
    - "The SUMMARY carries the type ledger, the smart-cast rebinds, the exception-type sites examined and the kept-sites ledger"
  artifacts:
    - path: "{P}/144-{nn}-SUMMARY.md"
      provides: "per-plan summary with ledgers, residual output, evidence"
    - path: "{P}/144-{nn}-keep.tsv"
      provides: "sites that stay in this plan's files, matched by residual.py"
  key_links:
    - from: "each migrated test file"
      to: "io.kotest.matchers / io.kotest.assertions.withClue"
      via: "imports of the matcher used at each rewritten site"
---

<objective>
Uniform null unwrapping and preconditions, batch {nn}: {len(files)} test files in {mod_list}, {total} census sites ({kinds_text(sum((collections.Counter(f[3]) for f in files), collections.Counter()))}), rewritten per 144-RULES.md (decisions D1 shouldNotBeNull instead of `!!`/requireNotNull/`?: error`, D2 Kotest or domain matchers, `fail`/`withClue` instead of check/require/error() with only exception-type-observed sites kept, D3 assume* untouched; amendment 2026-11-11), with class-scoped per-testcase before/after parity.

Purpose: test code states "this is non-null / this holds" one way (TESTUTIL-03).
Output: migrated test sources, the plan's keep ledger, committed per-plan SUMMARY, class-scoped baseline artifacts under {P}/144-baselines/.
</objective>

<execution_context>
@$HOME/.claude/get-shit-done/workflows/execute-plan.md
@$HOME/.claude/get-shit-done/templates/summary.md
</execution_context>

<context>
@{P}/144-CONTEXT.md
@{P}/144-RULES.md
@{P}/144-MEASUREMENTS.md
@{P}/144-exception-types.md
@.planning/STATE.md
@.claude/skills/kettle-test-authoring/SKILL.md
@.claude/skills/kettle-gradle-build-hygiene/SKILL.md
@.claude/skills/kettle-return-value-checker-warnings/SKILL.md
@.claude/skills/shared-worktree-foreign-dirty-files/SKILL.md
@.claude/skills/kettle-subagent-handback-verification/SKILL.md
@.claude/skills/kettle-gsd-phase-workflow/SKILL.md
</context>

{HARD}

## Preconditions

Run from the main tree; any `ls` error means a dependency has not landed: STOP and report to the orchestrator without editing anything. This plan gates per module on the Phase 150 batch plans that edit the same module's test files ({', '.join(gates)}), not on the whole of Phase 150, and on plan 144-01{" and the matcher plan 144-02" if needs_matchers else ""}. Phase 144 plans of a module never run concurrently with a Phase 150 plan that edits the same files (scheduling table in 144-RULES.md section 0).

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
{gate_ls}
ls {P}/144-RULES.md {P}/144-MEASUREMENTS.md {P}/144-01-SUMMARY.md {P}/144-keep-ledger.tsv {P}/144-tools/residual.py {P}/144-tools/scope-tests.py{matcher_ls}
ls .planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py
awk -F'\\t' '$1=="{nn}"{{print $3}}' {P}/144-tools/batch-lists.tsv | wc -l
```

The last command must print {len(files)} (the frozen list below equals the rows of plan {nn} in `144-tools/batch-lists.tsv`, which `batch-lists.py` generated from a census). The census behind the list predates Phase 150; Phase 150 changes site counts. In your after worktree run `python3 -B -I $TOOLS/residual.py <your files>` first (the live per-file inventory is authoritative, the counts below are planning-time): a listed file that no longer exists or no longer has sites is skipped and noted; a file that is foreign-dirty in the main tree at commit time is left unmigrated and recorded; a file with sites that is NOT listed anywhere is not yours (plan 144-19 migrates it).

## Module notes

Modules in this plan: {mod_list}. Read the module's existing Kotest imports in a neighbouring file before adding imports. Keep the rules in `144-RULES.md` sections 5 to 8 in front of you: `shouldNotBeNull()` returns the value (bind it at first use), `!!` inside lambdas and nullable-receiver chains need the receiver kept, `?: error(..)` stays an expression via `withClue("msg") {{ x.shouldNotBeNull() }}`, `check`/`require` become matchers on the underlying value (never `(a == b).shouldBeTrue()`), `assume*` stays, every `error(..)` is replaced (`?: error` by `shouldNotBeNull`, `when` `else -> error(..)` and tail lookups by `fail(..)` from `io.kotest.assertions` or by a domain matcher from the catalogue in 144-RULES section 10; beware a member `fail` that shadows the import, rule 6.12). For every helper whose construct could be observed through an exception type, read `144-exception-types.md` first.

<tasks>

<task type="auto">
  <name>Task 1: Setup, start the before run, migrate the first half of the files</name>
  <files>{paths(first)}</files>
  <read_first>
    - {P}/144-RULES.md (all sections) and {P}/144-MEASUREMENTS.md (it wins over RULES)
    - {P}/144-exception-types.md and {P}/144-DRIFT.md (name clashes)
    - each file listed below, read fully before editing it
  </read_first>
  <action>
Setup per 144-RULES section 3 with NN = {nn}: snapshot the main-tree status, create the two worktrees (before and after) from master, write this plan's complete file list (the two task lists below, one repo-relative path per line) to the file named 144-{nn}-files.txt in the scratchpad, create the empty keep file `{P}/144-{nn}-keep.tsv` (one header comment line starting with `#`) in the after worktree, take the pre-edit compile log of every module of this plan in the before worktree, and start the class-scoped before run in the background immediately, one run per module with `scope-tests.py` over that module's files of this plan, snapshotting to `{P}/144-baselines/<module>-144-{nn}.before` in the after worktree's baseline directory when each finishes:
{parity_text}
Then migrate the files below in the AFTER worktree, one file at a time, with manual per-site edits following 144-RULES sections 5 to 8. Take the site inventory of each file with `residual.py` (and `classify-error.py` for `error`) before editing it. Every `error(` is converted per rule 5.4 (only an EXCEPTION-TYPE site stays); for each helper construct grep the module test tree for exception-type wrappers (rule 6.8) before converting it. Record every EXCEPTION-TYPE or NPE-SUBJECT row that stays in `144-{nn}-keep.tsv` as `path<TAB>kind<TAB>stripped line text<TAB>reason`. Record every `check(a == b)` / `check(a != b)` site's operand static types for the type ledger as you go, every smart-cast rebind (file, count), and every `a || b` boolean fallback. A scripted rewrite is allowed only for a shape proven unambiguous on this module (for example the exact text `x!!` on a single local val followed by no further use) and proven by compile plus the parity run; name the shape and the evidence in the SUMMARY. Compile the plan's modules' test sources after every 3 to 5 files and fix errors before continuing. Add the Kotest imports each file needs and delete imports that became unused (including `org.junit.jupiter.api.Assumptions`-unrelated ones: keep every `Assumptions` import).
    Frozen file list (generated by `144-tools/batch-lists.py` from the census; sorted by module then path; site counts are census counts at the planning HEAD):
{listing(first)}
  </action>
  <verify>
    <automated>cd $SCR/wt-144-{nn}-after && {compile_cmd}</automated>
    <automated>{resid} {paths(first)} | tail -1</automated>
  </verify>
  <acceptance_criteria>
    - compileTestKotlin exits 0 with zero `e:` lines for every module of the plan.
    - The residual command prints `UNEXPLAINED 0` for the first-half files (every remaining site is a ledger row with a reason).
    - No test method deleted, renamed or reordered; no assertion or precondition weakened; no `assume*` call changed.
  </acceptance_criteria>
  <done>All acceptance criteria hold.</done>
</task>

<task type="auto">
  <name>Task 2: Migrate the second half of the files</name>
  <files>{paths(second)}</files>
  <read_first>
    - {P}/144-RULES.md sections 5 to 8 and {P}/144-MEASUREMENTS.md
    - each file listed below, read fully before editing it
  </read_first>
  <action>
Continue in the same AFTER worktree with the same method, the same keep file and the same ledgers. Add the Kotest imports each file needs, delete the imports that became unused, and compile after every 3 to 5 files.
{listing(second)}
  </action>
  <verify>
    <automated>cd $SCR/wt-144-{nn}-after && {compile_cmd}</automated>
    <automated>{resid} {paths(second)} | tail -1</automated>
  </verify>
  <acceptance_criteria>
    - compileTestKotlin exits 0 with zero `e:` lines for every module of the plan.
    - The residual command prints `UNEXPLAINED 0` for the second-half files.
    - No test method deleted, renamed or reordered; no assertion or precondition weakened; no `assume*` call changed.
  </acceptance_criteria>
  <done>All acceptance criteria hold.</done>
</task>

<task type="auto">
  <name>Task 3: Compile hygiene, scoped parity, SUMMARY, commit</name>
  <files>{P}/144-baselines/ {P}/144-{nn}-keep.tsv {P}/144-{nn}-SUMMARY.md</files>
  <read_first>
    - {P}/144-RULES.md sections 3, 4, 7, 9 and 11
    - {P}/144-tools/scope-tests.py (usage in its docstring)
    - the before snapshots produced by the background runs
  </read_first>
  <action>
In the AFTER worktree: final compile of every module of this plan (zero `e:`, the normalised `w:` multiset not larger than the pre-edit log; a new "unused return value" warning from `withClue` is a gain: apply the fallback from 144-MEASUREMENTS). Whole-plan residual (the verify command below) must print `UNEXPLAINED 0` and `ASSUME` must equal the number of `assume*` calls the plan's files had before (compare with the before worktree). Grep the plan's files for stragglers the tool cannot see: `git grep -n '!!' -- <files>` must show only lines inside string literals or comments (explain each). Then run the class-scoped after run (same `scope-tests.py` filters and flags as the before run) for every module, snapshot to `{P}/144-baselines/<module>-144-{nn}.after`, and run the compare tool per module: each must exit 0 (no allowed additions). If one does not, find the cause (usually a lost smart cast, an EXCEPTION-TYPE site converted, a `shouldBe` Int/Long literal, or a `withClue` message that carried a side effect) and fix the test edit, never the baseline. Write the SUMMARY by hand per 144-RULES section 11 and the ledgers of section 9, including the count of `==`/`!=` sites checked for the type ledger. Commit per section 4 with literal paths: every migrated file that was clean in the main tree, the baseline files of this plan, `144-{nn}-keep.tsv` and the SUMMARY. Remove both worktrees.
  </action>
  <verify>
    <automated>{resid} --assume-count $(cat $SCR/144-{nn}-files.txt) | tail -2</automated>
{compare_cmds}
    <automated>cd /Users/bartlomiejkozak/IdeaProjects/kettle && git show --stat --format=%h HEAD | tail -n +2 | grep -c '144-{nn}'</automated>
  </verify>
  <acceptance_criteria>
    - Residual prints `UNEXPLAINED 0`; `ASSUME` equals the pre-edit count of `assume*` calls in the plan's files.
    - Every `compare` exits 0 (identical per-case PASS/FAIL/ERROR/SKIP set and totals, zero allowed additions).
    - `git show --stat HEAD` lists only this plan's migrated files, its baseline files, its keep file and its SUMMARY; the main-tree status snapshot differs from the pre-start snapshot only by those paths.
    - SUMMARY has the type ledger, the smart-cast rebinds, the exception-type sites examined, the kept-sites ledger, the Deferred: foreign-dirty list and an Unverified section.
  </acceptance_criteria>
  <done>All acceptance criteria hold.</done>
</task>

</tasks>

<threat_model>
## Trust Boundaries

| Boundary | Description |
|----------|-------------|
| test source to behaviour | a rewritten precondition changes the failure type and the smart-cast flow of later code |
| worktree to main tree | only literal paths enter the temp-index commit; foreign dirty files are never touched |

## STRIDE Threat Register

| Threat ID | Category | Component | Disposition | Mitigation Plan |
|-----------|----------|-----------|-------------|-----------------|
| T-144-{nn}-01 | Tampering | weakened precondition (message lost, conjunct dropped, `||` mis-split) | mitigate | message rule 144-RULES section 8, one matcher per `&&` conjunct, class-scoped per-testcase parity compare per module |
| T-144-{nn}-02 | Tampering | exception-type change observed by a wrapper | mitigate | 144-exception-types.md read first; keep ledger rows with reason EXCEPTION-TYPE (the only reason that keeps an `error(`); parity compare |
| T-144-{nn}-03 | Tampering | foreign-dirty main-tree files | mitigate | detached worktrees, temp-index commit with literal paths, status snapshots before and after, dirty paths dropped and deferred |
| T-144-{nn}-04 | Information disclosure | none (no secrets, no network) | accept | test sources only |
| T-144-SC | Tampering | package installs | accept | no dependency is added by this plan |
</threat_model>

<verification>
- residual.py over the plan's files: UNEXPLAINED 0, ASSUME unchanged
- per-module compare exits 0; compile `e:` 0
</verification>

<success_criteria>
- The plan's files unwrap nulls with `shouldNotBeNull()` and state conditions as Kotest matchers; per-testcase outcomes are unchanged
</success_criteria>

<output>
Create {P}/144-{nn}-SUMMARY.md when done (committed with the plan's other files).
</output>
"""
        with open(os.path.join(phase_dir, f"144-{nn}-PLAN.md"), "w", encoding="utf-8") as out:
            out.write(text)
        print(nn, len(files), total, modules)


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
