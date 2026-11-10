# Phase 134 Disclosure Evidence (plan 134-01)

All verdicts are single Scala leg (3.9.0). The phrase claiming two matrix legs is not used here.

- `PRE_PLAN_SHA`: `664e2eea2f6c76325c25330cf28118e3f537a692`
- `FEATURE_PARITY_COMMIT_SHA`: `8073785e25281780a16d9b311471baf9d09800ce` (touches only `docs/FEATURE_PARITY.md`)
- Method: edits authored on the HEAD copy in a detached worktree, landed through a temporary index
  (`git apply --cached` of the HEAD-based patch), because the main-tree copy of `docs/FEATURE_PARITY.md` carries an
  uncommitted foreign table reformat.

## Disclosure re-confirmation

Step 1: the eight pre-existing bullets, checked at `PRE_PLAN_SHA` with `git show <sha>:docs/FEATURE_PARITY.md | grep -cE '<term>'`
(content search, not line numbers). Re-run at the new HEAD gives the same count (still present).

| # | Gap | grep term | found at HEAD? |
|---|-----|-----------|----------------|
| 1 | Ktor server routing DSL: reified / vararg-not-last refused | `Ktor.s server routing` | 1 |
| 2 | MockK headline `mockk<T>()` / `mockkClass` | `MockK.s headline` | 1 |
| 3 | clikt `by argument()` / `by option()` has no Scala spelling | `clikt.s .by argument` | 1 |
| 4 | arrow-fx-coroutines `parZip` refused | `arrow-fx-coroutines. .parZip` | 1 |
| 5 | Okio primitive `vararg` `ByteString.of` | `Okio.s primitive` | 1 |
| 6 | SQLDelight generic value class `QueryResult.Value<T>` | `SQLDelight.s generic` | 1 |
| 7 | Scala class cannot implement SQLDelight `SqlDriver`/`QueryResult` | `A Scala class cannot yet usefully implement SQLDelight` | 1 |
| 8 | kotest-assertions-core reified matcher overloads | `kotest-assertions-core.s reified` | 1 |

Step 2: counts re-derived from the committed evidence files (entry lists counted per category with a script over the
printed `mapperUnsupported`/`frontEndDiagnostics` blocks; each block total cross-checked against the printed
`...-UNSUPPORTED: N` line). Terms: "entries" for refusals.

| library | category | entries | source evidence file | covered by (bullet name) |
|---------|----------|---------|----------------------|---------------------------|
| Kotest | vararg with JVM-primitive element (32 `expected`, 16 `ts`) | 48 | 133-EVIDENCE-kotest-assertions-core.md (list at line 87, total 127) | COVERED: kotest bullet ("kotest-assertions-core's reified...", library-wide sentence) and the vararg family bullet |
| Kotest | member name collision with synthesized member | 9 (2 each in bytes/ints/longs/short, 1 playback) | same | COVERED: kotest bullet |
| Kotest | default argument | 5 (2 + 1 + 1 + 1 by overload message) | same | COVERED: kotest bullet |
| Kotest | `@JvmInline value class`: suspend (SUSPEND-02) / plain (FUTURE-05) | 6 / 4 | same | COVERED: kotest bullet; suspend-with-default family bullet |
| Kotest | type alias / applied generic type / vararg-not-last | 1 / 1 / 1 | same | COVERED: kotest bullet; vararg family bullet |
| Okio | default argument (FIDELITY-01) | 12 | 133-EVIDENCE-okio.md (`mapperUnsupported (22)`, line 88; 12+7+2+1 = 22) | COVERED: Okio bullet |
| Okio | `@JvmInline value class` (FUTURE-05, `Unsigned.write*`) | 7 | same | COVERED: Okio bullet |
| Okio | sealed with unemittable child (SEALED-01: `BufferedSink`, `BufferedSource`) | 2 | same | COVERED: Okio bullet |
| Okio | front-end: extension property 9, unresolved supertype `kotlin/Cloneable`, `kotlin/Comparable` 3 | 9 + 3 | same (lines 70-75) | COVERED: Okio bullet |
| SQLDelight | suspend with default 2, SEALED-01 1, reified 1; front-end unresolved `kotlin/Throwable` 1 | 2 / 1 / 1 / 1 (of 11 total) | 133-EVIDENCE-sqldelight-runtime.md (line 88) | COVERED: first SQLDelight bullet; suspend-with-default family bullet |
| kotlinx-io | SEALED-01 `Sink`, `Source`, `files.FileSystem` | 3 | 133-EVIDENCE-kotlinx-io.md (lines 76-79, `KOTLINX-IO-UNSUPPORTED: 3`) | COVERED: new kotlinx-io bullet |
| kotlinx-io | front-end: 4 annotation classes (2 diagnostics each) + 1 `module-info` without Kotlin metadata | 9 diagnostics | same (frontEndDiagnostics (9)) | COVERED: new kotlinx-io bullet |
| Ktor | suspend with default (SUSPEND-02) | 24 | 132-GATE-EVIDENCE.md / 132-VERIFICATION.md line 55 | COVERED: suspend-with-default family bullet; Ktor bullet "entries above" now resolves |
| arrow-fx | suspend with default | "most of 44" (no per-category count in any evidence file; stated as such, not invented) | 132-04-SUMMARY.md line 31 | COVERED: suspend-with-default family bullet |
| clikt | `mapperUnsupported` count | 8 entries across 3 declarations (`CliktTesting.test` several overloads) | 132-VERIFICATION.md F1 | COVERED: clikt bullet corrected from "3" |

Measured counts equal the 134-RESEARCH.md figures; no row differs. The Kotest value-class split is 6 suspend
(SUSPEND-02: `Concurrent.shouldCompleteWithin`, `Concurrent.shouldTimeout`, `Continually.continually`,
`Eventually.eventually`, `Timeout.shouldTimeout`, `Until.until`) and 4 FUTURE-05 (`Retry.retry`,
`ExponentialIntervalFn.exponential`, `FibonacciIntervalFn.fibonacci`, `Concurrent.shouldCompleteWithin`).

## Dangling cross-reference check

`grep -n 'entries above' docs/FEATURE_PARITY.md` at the new HEAD: the Ktor and MockK bullets cite suspend-with-default,
vararg-not-last and primitive vararg; each now exists as its own bold lead sentence placed earlier in the section
("A suspend function with a default-valued parameter is refused (SUSPEND-02)", "A `vararg` that is not last, or
whose element is a JVM primitive, is refused"), and the reified family exists in the Kotest/MockK bullets.

## Counts at the new HEAD

`SUSPEND-02`: 0 at `PRE_PLAN_SHA`, greater than 0 at new HEAD. `SEALED-01`: 0 at `PRE_PLAN_SHA`, greater than 0 at new HEAD.
`both Scala 3 matrix legs` in FEATURE_PARITY.md: 3 before, 3 after (pre-existing text, not introduced here).
