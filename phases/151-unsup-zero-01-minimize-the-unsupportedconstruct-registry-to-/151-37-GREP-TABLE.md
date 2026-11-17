# 151-37 grep table: REIFIED_TYPE_PARAMETER (constant retained, never retired)

Base: origin/main 1d7416d34. Pattern: `REIFIED_TYPE_PARAMETER`, label FUTURE-01 checked separately.

| Location | Hit | Planned edit |
|---|---|---|
| kettle-model/.../UnsupportedFeature.kt:59 | constant, no KDoc, reason "Reification is kotlinc inlining ... would fail at run time" | Add KDoc: call-site inlining is a proven (c) (spike measurement, CI-confirm UNRESOLVED so marked UNCONFIRMED); marker-bearing functions that cannot be rewritten (typeOf, enum kind, `as?`, member functions, crossinline bodies, shapes outside the ClassTag variant) are user-deferred, no impossibility claim; marker-free functions and the ClassTag-variant shapes derive. Reason text unchanged. |
| kettle-mapper/.../FunctionMapping.kt:225 | refusal site (comment + message) | No edit (production logic). Message wording stays. |
| docs/guide/unsupported-constructs.md:50,65,77,89-97 | summary count, registry row, shape table row, section | Rewrite the shape row and section: separate proven (c) inlining from user-deferred shapes; say the single remaining refusal is marker-bearing reified functions outside the ClassTag-variant set; drop "single most frequent refusal" claim. |
| docs/guide/feature-parity.md:248 | Out-of-scope row "no TASTy shape a Scala caller could ever trigger" | Narrow to call-site inlining (c) plus user-deferred remainder. |
| docs/guide/feature-parity.md:392-396, 462-469, 524, 558-560 | per-library sweeps (jackson, koin, suspend/vararg counts, kotest) call the boundary "permanent" | Replace "permanent" and refresh counts only where a committed measurement exists; otherwise mark CI-PENDING. |
| kettle-model/src/test/.../UnsupportedFeatureMatchersTest.kt:47-58 | sample-value use of the constant | Unchanged (reason text unchanged). |
| kettle-mapper tests ReifiedTypeParameterMappingTest, ReifiedUnusedParameterMappingTest | pin refusal / lift | Unchanged. |
| kettle-testkit consumer proofs (Koin, Kotest, Mockk, Jackson) | per-library counts | Unchanged; counts in docs follow them. |
| kettle-compiler-plugin ARROW-COVERAGE-BASELINE.md:44, KettleTastyPipelineTest, ReifiedTypeParameterAcceptanceTest, fixture reified-a-... setup.properties | pins | Unchanged. |
| examples/consumer-showcase README.md, Main.scala | mention | Out of scope (examples, not docs of the lane). |

Retained shapes: (1) call-site inlining: proven (c), UNCONFIRMED until CI line resolved; (2) marker-bearing shapes not covered by the ClassTag variant: user-deferred to the later KType-macro milestone.

| Row | Status |
|---|---|
| CI-PENDING resolved | UNRESOLVED. Main CI run 44073153668 (merge of #148) is pending at the time of writing; the two prior main runs were cancelled. The lane's reified lifts (marker-free, ClassTag variant, try/catch replay, anonymous-class cloning) have per-library counts that come from CI. |
| CI-confirm resolved | UNRESOLVED. The inlining (c) fact was measured on the local kotlinc; no green main CI run has been mapped to its committed fixture yet. Lane stays PARTIAL, constant marked UNCONFIRMED in KDoc. |

Open item: reified functions with default-valued parameters are NOT lifted on main (`reifiedClassVariantParams` still excludes defaults); so docs must keep them listed as refused.
