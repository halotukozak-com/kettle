---
phase: 137
slug: fixture-01-scalaoracle-compile-call-site-triage
status: draft
nyquist_compliant: false
wave_0_complete: false
created: 2026-11-07
---

# Phase 137 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

This phase produces a document, not code. No `src/main` or `src/test` file changes, and no JUnit/Gradle test
is added or run. The "test" is the triage document's internal arithmetic consistency against a frozen
call-site snapshot, checked by `137-check.sh`. That script is written RED in Plan 01, before the document
exists (see 137-RESEARCH.md "Validation Architecture").

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | None (bash + awk arithmetic checker over a markdown document; Python 3 stdlib classifier run with `python3 -B`) |
| **Config file** | none |
| **Quick run command** | `grep -rnF 'ScalaOracle.compile(' --include='*.kt' . \| grep -v '/build/' \| wc -l` (must equal N_SITES in 137-SNAPSHOT.txt, expected 292) |
| **Full suite command** | `bash .planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage/137-check.sh` (must end `TRIAGE COMPLETE`) |
| **Estimated runtime** | ~5 seconds |

---

## Sampling Rate

- **After every task commit:** Run the quick command. It must still equal the snapshot (or the drift must be disclosed as foreign).
- **After every plan wave:** Run the full suite command. It is expected RED (`FAIL no triage doc`) after Wave 1, and GREEN (`TRIAGE COMPLETE`) after Waves 2 and 3.
- **Before `/gsd:verify-work`:** The full suite must be green.
- **Max feedback latency:** 10 seconds

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 137-01-01 | 01 | 1 | FIXTURE-01 | snapshot arithmetic | `wc -l < $PD/137-SNAPSHOT-counts.txt && awk -F: '{s+=$NF} END{print s}' $PD/137-SNAPSHOT-counts.txt && grep -E '^(PHASE_BASE\|N_FILES\|N_SITES\|DRIFT)=' $PD/137-SNAPSHOT.txt` | ❌ W1 creates | ⬜ pending |
| 137-01-02 | 01 | 1 | FIXTURE-01 | classifier draft + checker RED | `python3 -B $PD/137-classify.py draft && test "$(($(wc -l < $PD/137-classify-draft.tsv) - 1))" = "$(wc -l < $PD/137-SNAPSHOT-counts.txt \| tr -d ' ')" && ! bash $PD/137-check.sh && test -z "$(find $PD -name __pycache__)"` | ❌ W1 creates | ⬜ pending |
| 137-02-01 | 02 | 2 | FIXTURE-01 | hand-read coverage (plugin) | `diff <(grep '^kettle-compiler-plugin/' $PD/137-HANDREAD-QUEUE.txt \| cut -f1 \| LC_ALL=C sort) <(awk -F'\t' 'NR>1 && $1 ~ /^kettle-compiler-plugin\//{print $1}' $PD/137-HANDREAD.tsv \| LC_ALL=C sort)` | ❌ W2 creates | ⬜ pending |
| 137-02-02 | 02 | 2 | FIXTURE-01 | hand-read coverage (all) | `diff <(cut -f1 $PD/137-HANDREAD-QUEUE.txt \| LC_ALL=C sort) <(awk -F'\t' 'NR>1{print $1}' $PD/137-HANDREAD.tsv \| LC_ALL=C sort)` | ❌ W2 creates | ⬜ pending |
| 137-02-03 | 02 | 2 | FIXTURE-01 | document arithmetic completeness | `bash $PD/137-check.sh` | ❌ W2 creates | ⬜ pending |
| 137-03-01 | 03 | 3 | FIXTURE-01 | closing gate + scope guard | `bash $PD/137-check.sh && test -z "$(git log --format=%H $BASE..HEAD --grep='(137-0' \| xargs -n1 git show --name-only --format= \| grep -v '^$' \| grep -v "^$PD/")"` | ✅ (after W2) | ⬜ pending |
| 137-03-02 | 03 | 3 | FIXTURE-01 | bookkeeping greps | `grep -c '^- \[x\] \*\*FIXTURE-01\*\*' .planning/REQUIREMENTS.md && grep -c '137. FIXTURE-01 -- ScalaOracle.compile Call-Site Triage \| 3/3 \| Complete' .planning/ROADMAP.md` | ✅ | ⬜ pending |

`PD=.planning/phases/137-fixture-01-scalaoracle-compile-call-site-triage`. `BASE` = `PHASE_BASE` from `$PD/137-SNAPSHOT.txt`. Run everything from the repo root.

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

- [ ] `137-check.sh`: the arithmetic completeness checker. It is written and confirmed RED in Plan 01 Task 2, before the triage document exists, so it serves as this phase's Wave-0 test scaffold.

*No framework install or test-source scaffold is needed. This phase edits no `*.kt` file.*

---

## Manual-Only Verifications

| Behavior | Requirement | Why Manual | Test Instructions |
|----------|-------------|------------|-------------------|
| Hand-read cluster/verdict decisions are correct per site | FIXTURE-01 | Classifying how a call site's classpath was produced needs a code read. The checker proves completeness and consistency, not semantic correctness. | Spot-check 5 H-rows in 137-TRIAGE.md: open the cited `file:line` evidence and confirm the classpath producer matches the recorded cluster. |

---

## Validation Sign-Off

- [ ] All tasks have `<automated>` verify or Wave 0 dependencies
- [ ] Sampling continuity: no 3 consecutive tasks without automated verify
- [ ] Wave 0 covers all MISSING references
- [ ] No watch-mode flags
- [ ] Feedback latency < 10s
- [ ] `nyquist_compliant: true` set in frontmatter

**Approval:** pending
