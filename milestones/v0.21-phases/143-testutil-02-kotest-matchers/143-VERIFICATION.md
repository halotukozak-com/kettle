# Phase 143 Verification: Kotest matchers (TESTUTIL-02)

Measured at HEAD e5b7c8f8 plus the 143-25 edits, detached worktrees, `--no-daemon --no-build-cache --rerun-tasks`.

## 1. Repo-wide re-grep

`git grep -nE 'assert(True|False)\(' -- '*.kt'` at HEAD e5b7c8f8 returned 108 hits outside `.planning`, all in the five
files plans 143-02/143-03 recorded under "Deferred: foreign-dirty" (dirty in the main tree at the time; NOT deliberate
keeps, no ledger entry). They were migrated in 143-25 (range rule):

| File | Sites | Disposition |
|---|---|---|
| kettle-metadata-frontend ClassifierRefNormalizationTest | 9 | migrated |
| kettle-metadata-frontend DataEnumSealedExtractionTest | 5 | migrated |
| kettle-metadata-frontend MetadataMemberExtractionTest | 18 | migrated |
| kettle-model DataObjectRequireTest | 4 | migrated |
| kettle-model InnerClassDeclTest | 3 | migrated |
| kettle-model Scala3TreeTest | 66 | migrated |

Result after 143-25: `git grep -nE 'assert(True|False)\(' -- '*.kt' ':!.planning'` returns 0 hits. The only remaining `.kt`
hits are 3 lines in `.planning/milestones/v0.9-phases/63-unsigned-arithmetic-semantics/evidence/63-00-Spike.kt`
(archived spike evidence, not compiled, out of scope).

Kept-sites ledger (`.kt`, compiled sources): empty. Arbitrary-boolean residue is kept as `shouldBeTrue()`/`shouldBe`
forms inside `withClue` and ledgered in the per-plan SUMMARYs (none were left as `assertTrue`).

`git grep -nE '\b(assertIs|assertContains|assertSameElementsAs)\b' -- '*.kt'`: 0 hits.

## 2. Scala group (kept with reason)

37 `Assertions.assertTrue/assertFalse` calls in 9 `.scala` tests, kept because Kotest's Kotlin extension/infix matchers
are not idiomatic from Scala 3 (and the plan scope is `.kt`):

- kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/CoroutineTypesTest.scala (7)
- kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/DispatchersTest.scala (3)
- kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/ExpectActualShapesTest.scala (2)
- kettle-coroutines-runtime/src/test/scala/dev/kettle/coroutines/FlowReifiedNegativeControlTest.scala (2)
- kettle-runtime/src/test/scala/dev/kettle/runtime/CoroutineSuspendedIdentityTest.scala (5)
- kettle-runtime/src/test/scala/dev/kettle/runtime/DoubleResumeWithTest.scala (2)
- kettle-runtime/src/test/scala/dev/kettle/runtime/FutureContinuationOutcomesTest.scala (9)
- kettle-runtime/src/test/scala/dev/kettle/runtime/MultiParamSuspendBridgeTest.scala (3)
- kettle-runtime/src/test/scala/dev/kettle/runtime/ToSuspendTest.scala (4)

## 3. Parity table

| Module | before (t/f/e/s) | after (t/f/e/s) | Verdict |
|---|---|---|---|
| kettle-util | 30/0/0/0 | 19/0/0/0 | declared exception: 11 cases removed with the three deleted helper test classes (143-01) |
| kettle-model | 178/0/0/0 | 178/0/0/0 | identical per case (HEAD re-measured in this plan, see note) |
| kettle-metadata-frontend | 152/0/0/0 | 152/0/0/0 | identical per case |
| kettle-consumer-support | 29/0/0/0 | 29/0/0/0 | identical (committed baselines, compare exit 0) |
| kettle-consumer | 45/0/0/0 | 45/0/0/0 | identical (committed baselines, compare exit 0) |
| kettle-mapper | 439/0/0/0 | 439/0/0/0 | identical (committed baselines, compare exit 0) |
| kettle-tasty-emitter | 748/0/0/0 | 748/0/0/0 | identical (committed baselines, compare exit 0) |
| kettle-testkit | 408/0/0/1 | 414/0/0/1 | declared exception: +6 ClassFactsMatchersTest cases (143-16) |
| kettle-compiler-plugin | 746/0/0/0 | 746/0/0/0 | identical (committed baselines, compare exit 0) |
| kettle-gradle-plugin | 84/1/0/4 | 84/1/0/4 | identical; the 1 failure is the known `SbtPluginArrowValidationTest` environment failure, both sides |
| kettle-coroutines-runtime | 15/0/0/0 | 15/0/0/0 | identical (no Kotlin test sources; Scala tests re-run here for `.after`) |

Note on kettle-model: the committed 143-02 baseline (180 tests) predates later master commits that changed
`KTypeRefTest`, `KotlinDeclsTest` and `JvmErasureTest` (3 cases swapped, net -2). Comparing it with the HEAD build
would be a false difference, so 143-25 measured an untouched HEAD worktree (`kettle-model-143-25.before.*`) and the
edited tree (`kettle-model-143-25.after.*`): `test-counts.py compare` exit 0. The committed metadata-frontend baseline
still equals HEAD (exit 0 against the new run as well). Compile: zero `e:` lines; the per-file `w:` multiset of
kettle-model and kettle-metadata-frontend is unchanged against untouched HEAD after fixing two warnings the edit
introduced (`fold` lambda value coerced, now ends in `Unit`; a redundant cast removed).

Modules measured only from earlier plans' committed baselines (not re-run here) were last re-measured by their own plans
(143-22/23/24 re-measured HEAD c5a8e723-era trees); the files 143-25 touches are only in kettle-model and
kettle-metadata-frontend.

## 4. Coroutines pin

`:kettle-coroutines-runtime:dependencies --configuration testRuntimeClasspath` resolves
`org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0` (Kotest's transitive 1.10.2 request is upgraded:
`kotlinx-coroutines-core:1.10.2 -> 1.11.0`). Pin holds.

## 5. Open items

None for the Kotlin migration. Phase 142 precondition gate was waived by the orchestrator. TESTUTIL-02 bookkeeping
(REQUIREMENTS.md, ROADMAP.md, STATE.md) is left to the orchestrator after CI evidence.
