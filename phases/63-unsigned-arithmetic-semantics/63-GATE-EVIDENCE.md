# Phase 63 Gate Evidence — Unsigned Arithmetic Semantics

**Measured:** 2026-09-29 (gate run and frozen-boundary proof captured during plan 63-02's Task 1, prior to a
context compaction; this document synthesizes that already-committed evidence, not a fresh gate run).
**Requirements:** UNSIGNED-01.
**Tools:** Gradle (`./scripts/blanket-gate.sh`, both-legs mode), real `kotlinc` 2.4.0 (via
`KettlePluginRegistrar`'s `IrGenerationExtension`), real `javap`, Scala 3 LTS leg (3.3.8) and latest leg
(3.9.0), real JVM execution throughout — no typecheck-only claims.
**63-01's commits:** `3617ea28` (test: port unsigned-arithmetic boundary-value, direct-position-broken, and
nullable-position-correct fixtures), `0983d5d9` (docs: complete unsigned-arithmetic acceptance-test porting
plan).

---

## SC1 — boundary-value comparison correct

> ROADMAP (verbatim): "A boundary-value comparison (an operand ≥ `Int.MAX_VALUE`/`Long.MAX_VALUE` read as
> unsigned) returns the correct unsigned result on a real JVM, not the naive-signed-backwards result."

Real `javap`-verified forwarder targets (`evidence/63-01-shape1-forwarder-boundary-values.txt`), the exact
mangled-name host methods kotlinc itself compiled and Kettle's forwarder dispatches into:

- `uintLess-feOb9K0(int, int)` → `invokestatic java/lang/Integer.compareUnsigned:(II)I`
- `ulongLess-PWzV0Is(long, long)` → `invokestatic java/lang/Long.compareUnsigned:(JJ)I`
- `ubyteLess-YVftJsw(byte, byte)` → zero-extend both operands (`iand 255`), then
  `invokestatic kotlin/jvm/internal/Intrinsics.compare:(II)I`
- `ushortLess-HQPci0I(short, short)` → zero-extend both operands (`iand 65535`), then
  `invokestatic kotlin/jvm/internal/Intrinsics.compare:(II)I`

Real Scala-consumer, real-JVM-executed boundary values (operand = `Int.MinValue`/`Long.MinValue`'s raw bit
pattern, i.e. `2147483648u`/`9223372036854775808u`):

| Case | Result | Correct unsigned? |
|---|---|---|
| `uintLessBoundary` | `false` | yes (naive-signed would give `true`) |
| `uintCompareBoundary` | `1` | yes |
| `ulongLessBoundary` | `false` | yes |
| `ulongCompareBoundary` | `1` | yes |
| `ubyteLessBoundary` | `false` | yes (naive-signed `-128 < 1` would give `true`) |
| `ushortLessBoundary` | `false` | yes (naive-signed would give `true`) |

`UnsignedArithmeticAcceptanceTest`'s ported assertions for all of the above are green, zero failures/skips,
on BOTH Scala legs (see `## Gate` below — real JUnit XML, LTS: `tests="3" failures="0"`, latest:
re-verified `tests="3" failures="0"` after a targeted re-run).

### Verdict: PASS

---

## SC2 — division/remainder correct

> ROADMAP (verbatim): "Unsigned division/remainder at the same sign-bit boundary produces the correct
> result, forwarding to Kotlin's real compiled unsigned-division method."

Real `javap`-verified forwarder targets:

- `uintDiv-feOb9K0(int, int)` → `invokestatic java/lang/Integer.divideUnsigned:(II)I`
- `uintRem-feOb9K0(int, int)` → `invokestatic java/lang/Integer.remainderUnsigned:(II)I`
- `ulongDiv-PWzV0Is(long, long)` → `invokestatic java/lang/Long.divideUnsigned:(JJ)J`

Real-JVM-executed boundary values:

| Case | Result | Correct unsigned? |
|---|---|---|
| `uintDivBoundary` (`2147483648u / 2u`) | `1073741824` | yes (naive-signed would give `-1073741824`) |
| `uintRemBoundary` (`2147483649u % 10u`) | `9` | yes (naive-signed would give `-7`) |
| `ulongDivBoundary` (`9223372036854775808u / 2u`) | `4611686018427387904` | yes (naive-signed would give
  a negative value) |

`UnsignedArithmeticAcceptanceTest`'s `uintDivBoundary`/`uintRemBoundary`/`ulongDivBoundary` assertions are
green, zero failures/skips, both legs (same `tests="3"` count and zero-failure XML block SC1 cites — all
shape-1 assertions, comparison and division/remainder, live in the same `@Test` method / test class).

### Verdict: PASS

---

## SC3 — +/- regression

> ROADMAP (verbatim): "`+`/`-` continue to work correctly (already representation-invariant;
> regression-only check)."

| Case | Result |
|---|---|
| `uintPlusRegression` (`Int.MaxValue + 1`) | `-2147483648` (bit-identical wraparound, correct under either
  signed or unsigned interpretation) |
| `uintMinusRegression` (`0 - 1`) | `-1` (bit-identical wraparound) |

`+`/`-` are representation-invariant by construction — the raw bit pattern is identical whether read as
signed or unsigned — so this is a regression-only check, not a new correctness claim. Both assertions are
green, zero failures/skips, both legs (same test class/XML block).

### Verdict: PASS

---

## Shape 2 disclosure (not a ROADMAP SC, disclosed per research)

None of SC1–SC3 requires shape 2: ROADMAP's own Goal text names only the forwarder-mediated mechanism
(shape 1), and SC1's "boundary-value comparison ... returns the correct unsigned result" is fully satisfied
by shape-1's own Kotlin-authored-function-called-from-Scala fixtures. Shape 2 — a comparison written
directly in NEW Scala code against two separately-obtained, already-erased `UInt` values, with no Kettle
forwarder call at the comparison expression itself — splits into two sub-cases, both measured and disclosed
here rather than silently fixed or silently dropped.

### Shape 2a — direct position, permanently broken by design

From `evidence/63-02-shape2-direct-position-broken.txt`'s own DECISION lines (quoted verbatim):

> DECISION shape2-direct-position-is-broken: CONFIRMED BROKEN, real kotlinc-compiled +
> real-JVM-executed. A Scala consumer's own native comparison of two separately-obtained,
> direct-position-erased UInt values gives the naive-signed-backwards answer (measured: true, correct:
> false). This is not a bug in Kettle's forwarder (there is no forwarder call at this expression to be
> buggy) -- it is an inherent, structural consequence of SANCTIONED_UNSIGNED_PRIMITIVES' own
> by-design erase-at-direct-position exemption, unfixable without reversing that exemption entirely.
>
> DECISION shape2-not-in-roadmap-scope: ROADMAP's own Phase 63 Goal text names the fix mechanism
> explicitly as "verifying the mangled-name forwarder routes to Kotlin's own real compiled operator
> method" -- a description that only matches shape 1 (63-01). Nothing in ROADMAP's Goal or its three
> Success Criteria describes a Scala-authored direct comparison of two obtained UInt values; SC1's
> "boundary-value comparison ... returns the correct unsigned result on a real JVM" is fully satisfiable
> by 63-01's own shape-1 fixtures alone ... Shape 2 is therefore NOT required by ROADMAP's literal text,
> and is not fixable within this phase's own locked scope regardless.

Measured: `directLess` (comparing `bigUInt()` = `2147483648u` against `smallUInt()` = `1u` via Scala's
native `<`) returns `true` — the wrong, naive-signed-backwards answer — and `UnsignedArithmeticAcceptanceTest`
pins this KNOWN-WRONG value on purpose, with a disclosing comment, not a passing correctness claim.

### Shape 2b — nullable position, already correct via Phase 62

From `evidence/63-04-shape2b-nullable-position-already-correct.txt`'s own DECISION lines (quoted verbatim):

> DECISION shape2b-already-correct-via-phase62: CONFIRMED, real kotlinc-compiled + real-JVM-executed.
> A Scala consumer comparing two separately-obtained UInt values IS already correct TODAY, with ZERO
> new engineering, PROVIDED the values are obtained at a NULLABLE/generic/Any position (not a direct
> position) and compared via `.compareTo(...)` (not the native `<` operator ...). This is not a
> new capability Phase 63 needs to build -- it already works, riding entirely on Phase 62's own
> pre-existing "box an external stdlib value class at a non-direct position, dispatch through its real
> interface bridge" mechanism (VALCLASS-04's own Duration precedent) ...
>
> DECISION phase62-does-not-change-shape2-for-the-direct-position: this finding does NOT contradict
> 63-02's own verdict. The direct (non-nullable, non-generic) position is DELIBERATELY, permanently
> excluded from Phase 62's class-derivation path ... The two sub-cases (direct vs. nullable/generic/Any)
> are answered independently, and 63-02's direct-position verdict stays BROKEN/unfixable-without-a-
> design-reversal.

Measured: `rawBigToString` (nullable `bigUIntN()`) = `"2147483648"` — the real `kotlin.UInt.toString()`,
proving a genuine boxed `kotlin.UInt` instance, not a bare erased `Int` — and `dispatchedCompare`
(`x.compareTo(y)`) = `1`, the correct unsigned answer, dispatched through the real `kotlin.UInt.compareTo`
bridge. This is a bonus finding: an already-working capability this phase discovered and pinned with a
regression fixture, not new engineering it performed.

---

## Gate

Command: `KETTLE_GATE_KEEP_WORKTREES=1 KETTLE_GATE_ALLOW_DIRTY=1 ./scripts/blanket-gate.sh` (both legs), run
against HEAD `df9a716c` (63-01's own commits plus 7 concurrently-landed, unrelated Phase 62.2 commits — see
`## Frozen boundary`). `KETTLE_GATE_ALLOW_DIRTY=1` was required only because a concurrently-executing
sibling agent (Phase 62.2-03) had uncommitted, in-progress changes sitting in this same shared working tree
at launch time — irrelevant to what was actually tested, since the gate's ephemeral worktrees are built
from `HEAD`, never from the working tree.

```
==================== BLANKET GATE SUMMARY ====================
head=df9a716c3281db392988e0ae8d2872f09223b727
args=check --rerun-tasks --max-workers=5
leg=lts     scala=3.3.8     verdict=FAIL      duration=00:39:21
leg=latest  scala=3.9.0     verdict=CANCELLED duration=00:39:38
wall-clock-both-legs=00:39:38
OVERALL: FAIL
==============================================================
```

`OVERALL: FAIL` is entirely attributable to a live, independently-confirmed, pre-existing/environmental
Maven-Central-and-Gradle-Plugin-Portal rate-limiting outage (HTTP 429) confined to
`:kettle-gradle-plugin:test`'s own nested-build integration tests, which need live network dependency
resolution — 51/69 failures, identical root cause and identical count on both legs, re-confirmed live via a
direct `curl` re-check at evidence-capture time (still `429` on the exact failing URL). Zero relation to any
Phase 63 file: Phase 63's own frozen-boundary proof (below) shows its commits touch zero files under
`kettle-gradle-plugin` at all. This matches Phase 60/61's own precedent for this exact class of finding.

Per this plan's own verdict rule, SC1–SC3 are judged from the targeted, SC-critical test evidence, not from
this overall exit code. Both SC-critical classes, read from real JUnit XML (not console-log line-counting):

- LTS leg: `TEST-dev.kettle.plugin.UnsignedArithmeticAcceptanceTest.xml` — `tests="3" skipped="0"
  failures="0" errors="0"`; `TEST-dev.kettle.plugin.UnsignedPrimitiveAcceptanceTest.xml` — `tests="4"
  skipped="0" failures="0" errors="0"`.
- Latest leg: the leg's own `kettle-compiler-plugin:test` task was mid-flight when cancellation arrived
  (console log already showed all 7 target methods PASSED, but the JUnit-XML write step never ran — a
  script-cancellation artifact, not a test failure). A targeted, zero-network, `--offline` re-run was
  performed in the same kept worktree (same `GRADLE_USER_HOME`, same compiled classes, 1 task executed / 19
  up-to-date) to honor the "read from JUnit XML" instruction rather than accept the console-only signal:
  `BUILD SUCCESSFUL in 2m 10s`, both XML files re-written — `UnsignedArithmeticAcceptanceTest tests="3"
  failures="0"`, `UnsignedPrimitiveAcceptanceTest tests="4" failures="0"`.

Confirmed both legs, real JUnit XML: `UnsignedArithmeticAcceptanceTest` 3/0/0/0
(tests/skipped/failures/errors), `UnsignedPrimitiveAcceptanceTest` 4/0/0/0. `git worktree list` after the
run equalled the list from immediately before it (main + `.gate-worktrees/lts` + `.gate-worktrees/latest`,
the two worktrees kept for this evidence).

Full raw evidence: `evidence/63-02-blanket-gate.txt`.

---

## Frozen boundary

`BASE` (immediately before 63-01's own first commit) = `3617ea28^` = `873fdad6`.

```
$ git log --oneline "$BASE"..HEAD   (at evidence-capture time)
f5df3988 test(62.2-03): kettle-runtime regression coverage for Result-declared crashes
402d1ba6 test(62.2-03): real end-to-end round-trip for suspend-Result bridge
1dd47f46 feat(62.2-03): reuse Result box/unbox bridge in suspend forwarder's sync fast path
df9a716c docs(62.2-02): complete direct-position kotlin.Result bridge plan
afa7ce87 test(62.2-02): real end-to-end round-trip for ordinary-function Result bridge
19b43890 feat(62.2-02): new RESULT_DIRECT_BRIDGE runtime-backing kind
b264d415 feat(62.2-02): detect direct-position kotlin.Result parameters/return
0983d5d9 docs(63-01): complete unsigned-arithmetic acceptance-test porting plan
3617ea28 test(63-01): port unsigned-arithmetic boundary-value, direct-position-broken, and
          nullable-position-correct fixtures
```

7 of these 9 commits (`f5df3988`, `402d1ba6`, `1dd47f46`, `df9a716c`, `afa7ce87`, `19b43890`, `b264d415`)
are FOREIGN — a concurrently-executing sibling agent's own Phase 62.2 work (`kotlin.Result` direct-position
box/unbox bridge and suspend-forwarder reuse), landing in this same shared working tree during this plan's
own gate-run window. Disclosed here by hash, not reverted — entirely unrelated to Phase 63's own scope
(`kotlin.Result` vs. unsigned-arithmetic semantics). Only `3617ea28` and `0983d5d9` are Phase 63's own.

Phase 63's own isolated diff (`3617ea28^..0983d5d9`):

```
 .../plugin/UnsignedArithmeticAcceptanceTest.kt     | 242 +++++++++++++++++++++
 .../plugin/UnsignedPrimitiveAcceptanceTest.kt      |   3 +-
 2 files changed, 244 insertions(+), 1 deletion(-)
```

Exactly the two files `63-01-SUMMARY.md` names, both under
`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/` — test-only.

```
$ git diff --stat 3617ea28^..0983d5d9 -- kettle-mapper/src/main kettle-tasty-emitter/src/main kettle-runtime/src/main
(empty)
```

**`kettle-mapper/src/main`, `kettle-tasty-emitter/src/main`, and `kettle-runtime/src/main` are all
untouched by Phase 63's own commits** — confirming this phase's own "verification only, zero production
code" finding held in practice. (The raw, un-isolated `BASE..HEAD` range is NOT empty for these directories
— 5 files, 684 lines — but every line there is attributable to the 7 foreign Phase 62.2 commits, confirmed
by the isolated diff above showing zero overlap.)

```
$ git diff --stat 3617ea28^..0983d5d9 -- '*/src/test/resources' '*golden*'
(empty)
```

Zero test-resource/golden-byte movement in Phase 63's own commits.

Full raw evidence: `evidence/63-02-frozen-boundary.txt`.

---

## New findings

Shape 2b (nullable-position `.compareTo` dispatch already correct via Phase 62's mechanism) was not named
in `63-CONTEXT.md`'s original scoping — it is a new finding from this session's own additional measurement,
beyond research's own predictions (which anticipated only shape 1 correct and shape 2/direct-position
broken). It required zero new engineering to discover: `kotlin.UInt` already satisfies every precondition
Phase 62's "box an external stdlib value class at a non-direct position" mechanism requires (no own type
parameter, implements `Comparable<UInt>`, no nested-interface-chain issue), riding the same path
VALCLASS-04's `Duration` precedent already proved.

Beyond that, nothing in `63-01-SUMMARY.md` diverges from research's own predictions: all eleven shape-1
values, both shape-2 raw values, the shape-2 known-wrong `directLess`, and both shape-2b values matched the
plan's own interfaces table and the evidence files character-for-character on the first test run.

---

## What this phase did NOT do

- No fix for shape 2a (direct-position native comparison) — explicitly, permanently out of scope by design.
  Fixing it would require reversing `SANCTIONED_UNSIGNED_PRIMITIVES`' own erase-at-direct-position
  exemption, a structurally different and much larger change explicitly named by `63-CONTEXT.md` as out of
  this phase's locked scope.
- No new `kettle-mapper`/`kettle-tasty-emitter`/`kettle-runtime` production code of any kind — the frozen
  boundary proof above confirms this measured, not merely assumed from research.

---

## Structurally open

**Shape 2a (direct-position native comparison of two separately-obtained `UInt` values) is the one
permanent, disclosed residual.** It is genuinely broken (measured: `directLess` returns `true`, the
naive-signed-backwards answer; correct unsigned value is `false`), not fixable without reversing
`SANCTIONED_UNSIGNED_PRIMITIVES`' own by-design erase-at-direct-position exemption, and not required by
ROADMAP's literal text (SC1–SC3 are fully satisfiable by shape 1 alone, per
`evidence/63-02-shape2-direct-position-broken.txt`'s own DECISION lines). This residual is pinned by a
permanent, disclosed, known-WRONG regression assertion in `UnsignedArithmeticAcceptanceTest`, not silently
worked around.

---

## Bookkeeping call

`REQUIREMENTS.md`'s UNSIGNED-01, verbatim as written before this plan's edit:

> **UNSIGNED-01**: Unsigned arithmetic (`+`, `-`, comparison) on `UInt`/`ULong`/`UByte`/`UShort` is
> semantically correct (not just raw pass-through) — including boundary-value cases where an operand's
> signed representation is negative but its unsigned value is not.

UNSIGNED-01 backed by SC1+SC2+SC3 PASS (shape 1, the literal ROADMAP-named mechanism); shape 2a is named as
a permanent, disclosed, out-of-requirement-scope residual, not a partial fix; shape 2b is named as an
already-working bonus capability.
