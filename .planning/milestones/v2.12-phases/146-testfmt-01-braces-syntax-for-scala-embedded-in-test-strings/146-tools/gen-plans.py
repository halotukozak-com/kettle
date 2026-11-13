#!/usr/bin/env python3
"""Render the Phase 146 batch plans (02..05) from batch-lists.tsv.

  gen-plans.py <batch-lists.tsv> <phase-dir>

Writes <phase-dir>/146-NN-PLAN.md for every numeric plan in the TSV. File lists, work counts and module sets come only from the
TSV, so the plans can be regenerated after a batch-lists.py rerun. Plans 01 and 06 are hand-written.
"""
import collections
import sys

PHASE = "146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings"
P = f".planning/phases/{PHASE}"
WAVES = {2: 2, 3: 2, 4: 2, 5: 3}

HARD = """<hard_constraints>
1. NEVER run gsd-tools write subcommands (state advance-plan / update-progress / record-session / record-metric, roadmap update-plan-progress, phase complete, milestone complete, commit). Never edit ROADMAP.md, REQUIREMENTS.md, STATE.md. Never push. Never post GitHub comments.
2. Gradle runs ONLY in your own detached worktrees under the session scratchpad, never in /Users/bartlomiejkozak/IdeaProjects/kettle. At most 3 executors run per wave.
3. Foreign dirty/staged files in the main tree are OFF-LIMITS (list in 146-RULES.md section 2 item 3 and 146-tools/foreign-dirty.txt): snapshot `git status --short` first; never edit, stage, restore or commit a path you did not create.
4. Commit ONLY with the temp-index/commit-tree recipe in 146-RULES.md section 8 (literal paths, compare-and-swap update-ref, never `git commit -- $VAR`, no --amend). Every commit message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`. Verify with `git show --stat --format=%h HEAD`. Never commit __pycache__ (run python as `python3 -B -I`).
5. No emojis. No GSD phase/plan/requirement IDs in code comments; no explanatory comment for the rewrite. Never weaken a test; never delete, rename or reorder a test method; per-testcase PASS/FAIL/ERROR/SKIP must be unchanged. Edit only Scala text inside strings (plus pure expected line numbers under 146-RULES.md section 6). Never edit a production (`src/main`) file.
6. Phase 146 executes LAST (after Phases 138-144 and 150, which rewrite or move the same strings and files): the Preconditions below gate on that. If any precondition `ls` fails, STOP and report to the orchestrator without editing anything.
</hard_constraints>"""

PRE = """## Preconditions

Phase 146 depends on Phases 138-144 and 150 being complete (user ordering decision: this phase is LAST). Run from the main tree; any `ls` error means a dependency has not landed: STOP and report to the orchestrator without editing anything.

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
ls .planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-VERIFICATION.md
ls .planning/phases/144-testutil-03-uniform-null-unwrapping-and-preconditions-in-tests/144-18-SUMMARY.md
ls .planning/phases/138-fixture-02a-new-compiler-plugin-derive-fixture-infra/138-VERIFICATION.md .planning/phases/139-fixture-02b-bulk-migration-wave/139-VERIFICATION.md .planning/phases/140-fixture-02b-closing-final-re-grep/140-VERIFICATION.md
ls .planning/phases/141-comment-02-comment-citation-re-sweep/141-04-SUMMARY.md .planning/phases/142-dedup-11-repo-wide-helper-deduplication/142-VERIFICATION.md .planning/phases/143-testutil-02-kotest-matchers/143-VERIFICATION.md
ls .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-RULES.md .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-MEASUREMENTS.md .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-01-SUMMARY.md
ls .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-tools/check-braces.py .planning/phases/146-testfmt-01-braces-syntax-for-scala-embedded-in-test-strings/146-tools/scope-tests.py
ls .planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py
```"""


def main(tsv, phase_dir):
    rows = collections.defaultdict(list)
    for line in list(open(tsv, encoding="utf-8"))[1:]:
        plan, module, p, work, compiled, pos = line.rstrip("\n").split("\t")
        if plan == "DEFER":
            continue
        rows[int(plan)].append((module, p, int(work), compiled, pos))
    for plan, files in sorted(rows.items()):
        nn = f"{plan:02d}"
        modules = []
        for m, *_ in files:
            if m not in modules:
                modules.append(m)
        total = sum(f[2] for f in files)
        half, acc, cut = total / 2.0, 0, 0
        for i, f in enumerate(files):
            acc += f[2]
            cut = i + 1
            if acc >= half:
                break
        if cut >= len(files):
            cut = max(1, len(files) - 1)
        first, second = files[:cut], files[cut:]
        baselines = []
        for m in modules:
            for side in ("before", "after"):
                for ext in ("totals", "cases"):
                    baselines.append(f"  - {P}/146-baselines/{m}-146-{nn}.{side}.{ext}")
        fm_files = "\n".join(f"  - {f[1]}" for f in files)

        def listing(fs):
            return "\n".join(f"    - {f[1]} ({f[2]} openers; census sink hint {f[3]}, position hint {f[4]})" for f in fs)

        def paths(fs):
            return " ".join(f[1] for f in fs)

        parity = "\n".join(
            f"    - {m}: `FILTERS=$(python3 -B -I $TOOLS/scope-tests.py {m} {' '.join(f[1] for f in files if f[0] == m)})`" for m in modules)
        compare_cmds = "\n".join(
            f"    <automated>python3 -B -I /Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py compare $SCR/wt-146-{nn}-after/{P}/146-baselines/{m}-146-{nn}.before $SCR/wt-146-{nn}-after/{P}/146-baselines/{m}-146-{nn}.after</automated>"
            for m in modules)
        compile_cmd = " && ".join(f"./gradlew :{m}:compileTestKotlin --console=plain" for m in modules)
        check = (f"cd $SCR/wt-146-{nn}-after && python3 -B -I {P}/146-tools/check-braces.py --balance --tokens $SCR/wt-146-{nn}-before "
                 f"--ledger {P}/146-{nn}-keep.tsv {paths(files)}")
        wavenote = ("\nWave note: this plan lists only 146-01 in depends_on and has no file overlap with 146-02..04, but it is wave 3 because at most 3 executors run per wave (146-02, 146-03 and 146-04 fill wave 2).\n" if plan == 5 else "")
        check_first = check.replace(paths(files), paths(first))
        text = f"""---
phase: {PHASE}
plan: {nn}
type: execute
wave: {WAVES[plan]}
depends_on: ["146-01"]
external_dependencies: ["Phases 138-144 and 150 complete: 150-VERIFICATION.md and 144-18-SUMMARY.md exist (user placed Phase 146 LAST; same test files and strings)"]
files_modified:
{fm_files}
{chr(10).join(baselines)}
  - {P}/146-{nn}-keep.tsv
  - {P}/146-{nn}-SUMMARY.md
autonomous: true
requirements: [TESTFMT-01]
must_haves:
  truths:
    - "No indentation-significant construct (colon opener, `given ... with`, multi-line `=` / control block, lambda colon, `end` marker, collapsed one-line fixture) remains in any Scala string of this plan's {len(files)} files except the rows in {P}/146-{nn}-keep.tsv (GOLDEN-STAYS, NOT-SCALA)"
    - "Every converted string is braces-balanced and token-identical to its before form apart from braces, `end` markers and a header's trailing colon/with/then/do (check-braces.py exits 0)"
    - "The class-scoped before/after per-testcase run of the affected test classes in {', '.join(modules)} is identical (compare exits 0 per module)"
    - "Expected line/column numbers that depend on a rewritten string are re-measured and listed in the Position ledger; no test method is added, removed, renamed or reordered; no production file is edited"
  artifacts:
    - path: "{P}/146-{nn}-SUMMARY.md"
      provides: "string ledger, position ledger, residual check output, parity evidence, not-proven-locally list"
    - path: "{P}/146-{nn}-keep.tsv"
      provides: "strings that stay (GOLDEN-STAYS, NOT-SCALA), matched by check-braces.py"
  key_links:
    - from: "each converted string"
      to: "real Scala compiler / textual expectation in the same test"
      via: "class-scoped parity run"
---

<objective>
Braces syntax for embedded Scala, batch {nn}: {len(files)} files in {', '.join(modules)}, {total} census openers (planning-time count), rewritten per 146-RULES.md section 3 with the compiled-versus-textual handling of section 4, the template/margin rules of section 5 and the position rules of section 6, with class-scoped per-testcase before/after parity.

Purpose: the Scala fixtures survive IntelliJ re-formatting (TESTFMT-01); the real compiler (COMPILED strings) or the same-test equality (TEXT-INPUT strings) proves each rewrite.
Output: rewritten test sources, the plan's keep file, committed per-plan SUMMARY, class-scoped baseline artifacts under {P}/146-baselines/.
{wavenote}</objective>

<execution_context>
@$HOME/.claude/get-shit-done/workflows/execute-plan.md
@$HOME/.claude/get-shit-done/templates/summary.md
</execution_context>

<context>
@{P}/146-CONTEXT.md
@{P}/146-RULES.md
@{P}/146-MEASUREMENTS.md
@{P}/146-DRIFT.md
@.claude/skills/kettle-test-authoring/SKILL.md
@.claude/skills/kettle-gradle-build-hygiene/SKILL.md
@.claude/skills/shared-worktree-foreign-dirty-files/SKILL.md
@.claude/skills/kettle-subagent-handback-verification/SKILL.md
@.claude/skills/kettle-gsd-phase-workflow/SKILL.md
</context>

{HARD}

{PRE}

<tasks>

<task type="auto">
  <name>Task 1: Setup, before-runs, string classification, first half of the files</name>
  <files>{paths(first)}</files>
  <read_first>
    - {P}/146-RULES.md sections 3-9 (mapping, sink classes, templates, positions, check script, method)
    - {P}/146-MEASUREMENTS.md and 146-DRIFT.md (live census for these files; if a listed file is MISSING or CHANGED there, follow the live numbers)
    - {P}/146-sinks.tsv and 146-positions.tsv rows for these files (plan 146-01's per-file sink and position survey)
  </read_first>
  <action>
Setup per 146-RULES section 8 with NN = {nn} (two worktrees). Start the class-scoped BEFORE runs in the background at once, one per module, after computing the filters from the AFTER worktree:
{parity}
Also take the pre-edit compile logs. Before editing, build the string ledger for ALL of this plan's files (not only the first half): for each Scala string record census class, sink class (COMPILED / EXTERNAL-TOOL / TEXT-INPUT / GOLDEN-STAYS / NOT-SCALA, 146-RULES section 4, by tracing the value to its consumer and, for TEXT-INPUT, finding the expected strings derived from it) and the position-dependent assertions of its file (section 6: grep `line`, `column`, `:\\d+`, `Position`, `.scala:` in the file and in the helpers it calls). Run the census detail for the files (`python3 -B -I {P}/146-tools/census.py --detail`, filtered to the plan's paths) so every counted opener is accounted for.
Then rewrite the first half of the file list by hand per 146-RULES section 3, one file at a time, re-running `check-braces.py --balance --tokens` on each file right after editing it and fixing every finding before the next file. Files of this task (the executor reads each string in full before touching it):
{listing(first)}
Apply D1-style discipline from CONTEXT: braces for every block listed in the mapping table; one-line collapsed fixtures become the multi-line braced form; `end` markers are deleted; GOLDEN-STAYS and NOT-SCALA strings are left and recorded in `146-{nn}-keep.tsv`. Honour trimIndent/trimMargin margins and Kotlin templates (section 5). Do not touch test methods or Kotlin outside string literals except pure position numbers (section 6, recorded). Compile the touched modules after every 3-5 files.
  </action>
  <verify>
    <automated>{check_first}</automated>
  </verify>
  <acceptance_criteria>
    - check-braces.py prints no RESIDUAL, UNBALANCED or TOKENS line for the first half of the files (the verify command covers exactly those files).
    - The string ledger covers every Scala string of the plan's files.
  </acceptance_criteria>
  <done>First half rewritten and individually checked; string ledger and position survey complete for the whole plan.</done>
</task>

<task type="auto">
  <name>Task 2: Second half of the files, residual check, compile</name>
  <files>{paths(second)}</files>
  <read_first>
    - {P}/146-RULES.md sections 3-7
    - the string ledger and position survey from Task 1
  </read_first>
  <action>
Rewrite the second half of the file list the same way (same per-file loop: edit, run check-braces on the file, fix, next file):
{listing(second)}
Then run `check-braces.py --selftest` (it must print every form FLAGGED, `0 missed, 0 false positives`; paste the output into the SUMMARY) and the full residual check for all of the plan's files (the verify command). The check also scans escaped one-line strings and `appendLine("...:")` / `def ... =` builder lines (`esc_open`, `esc_eq`): rewrite them in the same braces style (one more `appendLine("}}")` for each block) or ledger them. It must exit 0; every row that remains is a legitimate keep and goes into `146-{nn}-keep.tsv` with its reason (the ledger rows are matched by path and string start line, so write them after the final edit). Compile hygiene: {compile_cmd} in the after worktree, `e:` count 0, the multiset of `w:` lines not larger than the pre-edit log. Do not run the class-scoped AFTER test run until the residual check and compile are clean.
  </action>
  <verify>
    <automated>{check}</automated>
    <automated>cd $SCR/wt-146-{nn}-after && python3 -B -I {P}/146-tools/check-braces.py --selftest</automated>
    <automated>cd $SCR/wt-146-{nn}-after && {compile_cmd}</automated>
  </verify>
  <acceptance_criteria>
    - check-braces.py exits 0 for all of the plan's files (apart from keep-file rows) and compile has zero `e:` lines.
    - `git diff --stat` in the after worktree lists only this plan's source files.
  </acceptance_criteria>
  <done>All files rewritten, residual and compile clean.</done>
</task>

<task type="auto">
  <name>Task 3: Class-scoped parity, position re-measure, SUMMARY, commit</name>
  <files>{P}/146-baselines/ {P}/146-{nn}-keep.tsv {P}/146-{nn}-SUMMARY.md</files>
  <read_first>
    - {P}/146-RULES.md sections 6, 8, 9, 10
  </read_first>
  <action>
After the BEFORE runs finish (snapshot to `$BL/<module>-146-{nn}.before`), run the same scoped sets in the AFTER worktree and snapshot to `$BL/<module>-146-{nn}.after`; compare every module (exit 0). If a position-dependent assertion fails, apply 146-RULES section 6 (re-measure from the AFTER output, change only the expected number, record in the Position ledger) and rerun the class; any other failure, or any testcase whose outcome differs, means a wrong rewrite: fix the string, never the assertion. Record classes skipped in both runs as "Not proven locally" together with the strings they would have exercised. Write the SUMMARY in the section order of 146-RULES section 10 with the ledgers of section 9. Commit per 146-RULES section 8 with literal paths: the plan's source files that are clean in the main tree, `146-{nn}-keep.tsv`, `146-{nn}-SUMMARY.md` and the baseline files for {', '.join(modules)} (before/after x totals/cases per module). Never commit __pycache__. Remove the worktrees.
  </action>
  <verify>
{compare_cmds}
    <automated>cd /Users/bartlomiejkozak/IdeaProjects/kettle && git show --name-only --format= HEAD | grep -c '__pycache__'</automated>
  </verify>
  <acceptance_criteria>
    - Every compare exits 0; the last command prints 0.
    - `git show --stat HEAD` lists only this plan's source files, keep file, SUMMARY and baselines.
  </acceptance_criteria>
  <done>Parity proven, SUMMARY and commit in place.</done>
</task>

</tasks>

<threat_model>
## Trust Boundaries

| Boundary | Description |
|----------|-------------|
| test source -> Scala compiler / sbt / mill / scala-cli | edited fixture text is fed to external tools inside test runs only |
| main working tree -> shared git index | foreign-dirty files and a staged deletion share the tree |

## STRIDE Threat Register

| Threat ID | Category | Component | Disposition | Mitigation Plan |
|-----------|----------|-----------|-------------|-----------------|
| T-146-{nn}-01 | Tampering | rewritten Scala changes meaning silently (textual-only strings) | mitigate | check-braces.py `--tokens` proves token identity apart from braces; compiled strings run through the real compiler; GOLDEN-STAYS rule |
| T-146-{nn}-02 | Tampering | foreign-dirty file swept into the commit | mitigate | temp-index commit-tree recipe with literal paths; `git show --stat HEAD` check; status snapshots before/after |
| T-146-{nn}-03 | Repudiation | position expectations edited to hide a regression | mitigate | Position ledger with old/new/cause, only layout-explained numbers allowed (146-RULES section 6) |
| T-146-{nn}-04 | Denial of service | Gradle in the main tree locks the daemon or clobbers build output | mitigate | Gradle only in detached worktrees under the scratchpad |
| T-146-{nn}-SC | Tampering | package installs | accept | no package-manager install in this plan |
</threat_model>

<verification>
- check-braces.py (balance, tokens, residual) exits 0 for the plan's files; compare exits 0 for {', '.join(modules)}; compile clean
</verification>

<success_criteria>
- Every Scala string of the plan's files is braces syntax (or a recorded keep), proven by the compiler or same-test equality, with unchanged per-testcase outcomes
</success_criteria>

<output>
Create {P}/146-{nn}-SUMMARY.md when done (committed with the plan's other files).
</output>
"""
        open(f"{phase_dir}/146-{nn}-PLAN.md", "w", encoding="utf-8").write(text)
        print(nn, len(files), "files", total, "openers")


if __name__ == "__main__":
    main(sys.argv[1], sys.argv[2])
