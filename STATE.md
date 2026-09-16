---
gsd_state_version: 1.0
milestone: v1.5
milestone_name: Engine Gap Closure
status: "Phase 39 (Default-Parameter Bridge Exposure) COMPLETE 2026-09-16 -- DEFAULTBRIDGE-01 Validated, 4
  plans, four PASS verdicts (SC1-SC4) each citing plans 39-01/39-02/39-03's own already-committed
  task-level evidence (real kotlinx-datetime-jvm:0.8.0 atStartOfDayIn/toInstant callable without
  constructing OverloadMarker, both Scala 3 matrix legs -- default resolved 3.9.0, LTS floor 3.3.8 --
  identical execution values 2024-01-01T00:00:00Z/2024-01-01T12:00:00Z on both legs; zero regression to the
  v1.1 DEFARG-01/02/03 mechanism, confirmed via kettle-mapper's own golden-byte-movement audit, UNEXPECTED:
  0). UNLIKE every prior v1.5 closing plan (36-02/37-07/38-06), this closing plan's own originally-specified
  full blanket-gate re-sweep (six commands, --rerun-tasks, both matrix legs) was explicitly NOT re-run -- a
  prior execution attempt was interrupted mid-flight by direct user instruction (\"skipnijmy te testy.
  zrobimy full rerun na koniec milestone\" -- let's skip these tests, we'll do a full rerun at the end of
  the milestone), deferred to a milestone-end v1.5 full rerun covering Phases 39/40/41 together, logged as
  deferred-items.md's own named third entry. DEFAULTBRIDGE-01's own acceptance bar instead stands entirely
  on already-committed, independently-green task-level evidence: plan 39-01's kettle-tasty-emitter
  golden-byte-movement audit (461->465 tests, 0 failures, UNEXPECTED: 0), plan 39-02's kettle-mapper
  golden-byte-movement audit (246 tests, 0 failures, DEFARG-01/02/03 exclusion guard unchanged) plus its
  synthetic defaultBridgeFixture rung-3 proof (both legs), plan 39-03's real kotlinx-datetime-jvm rung-3
  proof (both legs), and a fresh, independently-confirmed full :kettle-compiler-plugin:test --rerun-tasks
  run this session (452 tests, BUILD SUCCESSFUL, 0 failures -- verifying an unrelated
  InnerClassDifferentialTest fix, commit 504c9b4d, cited only to establish that module's current health).
  Frozen boundary: FOUR src/main files carry DEFAULTBRIDGE-01's own semantic logic --
  KotlinToScala3Mapper.kt/RuntimeBackingSpec.kt/DefaultForwarderRuntimeBacking.kt (the plan's own
  three-file expectation) plus OperatorAliasRuntimeBacking.kt (an exhaustiveness-only Rule-3 auto-fix from
  plan 39-01, forced by the compiler once DefaultReceiverSource grew LOAD_LEADING_PARAM as a new enum case)
  -- attributed via commit-level inspection (exactly two commits, bbbc0e7c and bdd27331, carry the real
  semantic diff) rather than a literal git diff --name-only emptiness, since a large, unrelated, concurrent,
  user-authorized repo-wide cleanup wave (ktlint reformatting, a new kettle-util shared module,
  GSD-process-comment stripping, if/else-to-when control-flow refactors, two small unrelated bugfixes)
  landed roughly 70 additional src/main commits across every kettle-* module during this phase's own
  execution window (2026-09-14 through 2026-09-16) -- already disclosed by 39-02-SUMMARY.md and
  39-03-SUMMARY.md at the time, re-confirmed at this closing plan. Two carried-forward findings named and
  routed to Phase 41/future: the class/object-member extension-function-with-default-parameter shape
  (receiverParam != null && !jvmOwnerIsStatic still produces only the uncallable full-arity form, a real
  but narrower gap than DEFAULTBRIDGE-01's own literal scope), and the invoke$default/jvmMethodName bonus
  fix (DefaultForwarderRuntimeBacking still hardcodes \"${forwarder.name}$default\" instead of consulting
  def.jvmMethodName, so Response$Companion/Request$Companion's own residual invoke$default(...) skips from
  38-05-SUMMARY.md stay unfixed -- a deliberate PLANNER DECISION from plan 39-02's own planning stage).
  REQUIREMENTS.md: DEFAULTBRIDGE-01 ticked [x]/Validated, confirmed as the ONLY plan across the whole phase
  to touch that file (git log --oneline 4c7d161b..HEAD~1 -- .planning/REQUIREMENTS.md empty before this
  plan's own commit). ROADMAP.md: Phase 39 [x] complete, Progress row 4/4 Complete 2026-09-16, v1.5
  milestone-summary paragraph updated to '4/6 phases, 19 plans complete'. All three files hand-edited (this
  project's own discipline -- no gsd-tools state-mutating subcommand invoked), re-read to confirm
  frontmatter still parses as valid YAML before committing. Commits: 500cb90d (Task 2, frozen-boundary
  proof + gate evidence + deferred-items.md), plus Task 3's own closing commit. See
  .planning/phases/39-default-parameter-bridge-exposure/39-04-SUMMARY.md. NEXT STEP: /gsd:plan-phase 40
  (Generic-Array Vararg Support -- VARARG-01, independent root-cause investigation).
  // PRIOR: Phase 38 (Companion-Surface Backing) COMPLETE 2026-09-14 -- COMPANION-01 + COMPANION-02 Validated,
  6 plans, full blanket gate green on both Scala 3 matrix legs (default leg, resolved 3.9.0, 8 commands --
  kettle-model/kettle-metadata-frontend/kettle-mapper/kettle-tasty-emitter/kettle-compiler-plugin/
  kettle-consumer/kettle-testkit plus the root `check` whole-build sweep across all nine subprojects:
  260 classes/1724 tests/0 failures; LTS 3.3.8 floor, the same 8 commands: 260 classes/1724 tests/0
  failures/3 pre-existing version-gated skips, the identical `ExtensionAmbiguityAcceptanceTest` trio Phase
  37 already recorded), frozen boundary honored (SEVEN src/main files -- `KotlinToScala3Mapper.kt`/
  `RuntimeBackingSpec.kt`/`ModuleFacadeRuntimeBacking.kt` per ROADMAP's own two-module expectation PLUS
  `CompanionFieldRuntimeBacking.kt` (new sibling, 38-03's own plan-authorized addition) and
  `MetadataMemberExtractor.kt`/`KotlinDecls.kt`/`Scala3Tree.kt` (38-02's own plan-authorized addition,
  beyond ROADMAP's own narrower two-module expectation), named explicitly rather than silently folded in,
  identical to this closing plan's own pre-stated expected shape). `38-GATE-EVIDENCE.md` renders FOUR PASS
  verdicts (SC1 Status constants reachable without NoSuchMethodError, SC2 Response invoke-sugar executes,
  SC3 Response.create(...) callable under its real name, SC4 both fixes confirmed against real http4k
  Status/Response on both matrix legs) -- no PARTIAL this time, unlike Phase 37's own SC2. REQUIREMENTS.md:
  COMPANION-01 and COMPANION-02 both ticked `[x]`/Validated, confirmed as the ONLY plan across the whole
  phase to touch that file (`git log --oneline <base>..HEAD -- .planning/REQUIREMENTS.md` empty before this
  plan's own commit). ROADMAP.md: Phase 38 `[x]` complete, Progress row 6/6 Complete 2026-09-14, v1.5
  milestone-summary paragraph updated to '3/6 phases, 15 plans complete'. All three files hand-edited (this
  project's own discipline -- no gsd-tools state-mutating subcommand invoked), re-read to confirm
  frontmatter still parses as valid YAML before committing. Discharges one of Phase 37's own two named SC2
  Rung-D blockers (COMPANION-02); the other (an unnamed `Query$` module-facade supertype-backing defect)
  remains open, still routed to Phase 41 -- `37-GATE-EVIDENCE.md` itself left untouched (a past gate
  document is evidence, not a living document), the discharge recorded in Phase 38's own gate document and
  in plan 38-05's own LENS-01 test KDoc instead. Along the way, Task 1's own full blanket gate run
  regenerated five earlier plans' own committed evidence files with fresh non-deterministic temp-dir paths
  (the same already-logged `kettle.companionEvidence.dir`/`kettle.dataObjectEvidence.dir` regeneration bug
  class every Phase 38 plan from 38-02 onward hit) -- reverted from HEAD before staging anything, two
  brand-new stray untracked 38-01 evidence files deleted, both logged as `deferred-items.md`'s own fourth
  (and final) entry, neither fixed (out of this closing plan's own scope). Four carried-forward findings
  named and routed: the `Query$` defect (Phase 41), the metadata-invisible 1-arg `create(Status)`
  `@JvmOverloads` overload (Phase 39/DEFAULTBRIDGE-01), the IR-path jvmGetterName/jvmFieldName/jvmMethodName
  asymmetry (deliberate, metadata-path-only), and the stale evidence-dir regeneration hazard (unscoped
  future work). Commits: `d750684` (Task 1, blanket gate), `17899ce` (Task 2, gate evidence + frozen
  boundary), plus Task 3's own closing commit. See
  `.planning/phases/38-companion-surface-backing/38-06-SUMMARY.md`. NEXT STEP: `/gsd:plan-phase 39`
  (Default-Parameter Bridge Exposure -- DEFAULTBRIDGE-01, independent root-cause investigation).
  // PRIOR: Phase 37 (Lens & F-Bound Erasure Fixes) COMPLETE 2026-09-13 -- LENS-01 + FBOUND-01 Validated,
  7 plans, full blanket gate green on both Scala 3 matrix legs (default leg, nominal '3.8.4' label,
  5 module-scoped commands + the root `check` whole-build sweep across all nine subprojects:
  255 classes/1690 tests/0 failures; LTS 3.3.8 floor, the same 5 commands: 204 classes/1396 tests/0
  failures/3 pre-existing version-gated skips), frozen boundary honored (SIX src/main files -- the five
  expected `Scala3TreePickler.kt`/`JvmDescriptors.kt`/`RuntimeBackingSpec.kt`/`KotlinToScala3Mapper.kt`/
  `JvmErasure.kt` PLUS 37-06's own plan-authorized `Scala3TypeMapping.kt` BUILTINS-row prerequisite fix,
  named explicitly rather than silently folded in). `37-GATE-EVIDENCE.md` renders four PASS verdicts (SC1
  enclosing-class-type-param-bound support, SC3 forwarder descriptor no longer erased to Object, SC4
  bounded-method call executes at runtime, SC5 both matrix legs green) and one honest `PARTIAL` (SC2: the
  compile-time rung -- including SC2's own named `Query.string()`/`Path.of()` DSL construction -- is fully
  proven on both matrix legs; real JVM execution is blocked by two named, non-LENS-01/FBOUND-01 gaps: an
  unnamed `Query$` module-facade supertype-backing defect (no existing requirement ID; new finding, handed
  to Phase 38/41) and COMPANION-02 (already Phase 38's own scope) -- carried forward explicitly, never
  silently absorbed into Phase 37's own scope). REQUIREMENTS.md: LENS-01 and FBOUND-01 both ticked
  `[x]`/Validated, confirmed as the ONLY plan across the whole phase to touch that file (`git log --oneline
  <base>..HEAD -- .planning/REQUIREMENTS.md` shows exactly one commit, this plan's own). ROADMAP.md: Phase
  37 `[x]` complete, Progress row 7/7 Complete 2026-09-13; also corrected a pre-existing Progress-table
  staleness for Phase 36 (was showing 1/2 In Progress despite Phase 36 having closed 2026-09-12 via its own
  36-02 plan -- fixed to 2/2 Complete) and the stale v1.5 milestone-summary paragraph (was still '0/6
  phases, 0 plans complete' after Phase 36 had already closed -- updated to '2/6 phases, 9 plans complete').
  All three files hand-edited (this project's own discipline -- no gsd-tools state-mutating subcommand
  invoked), re-read to confirm frontmatter still parses as valid YAML before committing. Along the way,
  Task 1's own full blanket gate run surfaced and reverted a two-file, in-place, uncommitted `src/main`
  mutation of unexplained origin (most plausibly cross-contamination from a concurrent parallel-agent
  worktree, `.claude/worktrees/agent-a11cad7520f52a5f4/`) BEFORE anything was staged, and gitignored seven
  more stale pre-archival `*Evidence.dir`-regenerated directories (the same bug class 37-03 first found,
  now confirmed wider) -- both logged in `deferred-items.md`, neither fixed (out of this closing plan's own
  scope). Commits: `7369760` (Task 1, blanket gate), `49074b5` (Task 2, gate evidence + frozen boundary),
  plus Task 3's own closing commit. See
  `.planning/phases/37-lens-f-bound-erasure-fixes/37-07-SUMMARY.md`. NEXT STEP: `/gsd:plan-phase 38`
  (Companion-Surface Backing -- COMPANION-01/02, the natural convergence point for SC2's own two named
  Rung-D blockers).
  // PRIOR: Phase 37 plan 37-06 (FBOUND-01 mapper half) COMPLETE 2026-09-13 -- narrowed
  KotlinToScala3Mapper.mapTypeParam's FBOUNDED_METHOD_TYPE_PARAMETER refuse by adding
  remainingBounds.size > 1 to its condition: a SINGLE-bound self-referencing method type parameter
  (fun <T : Comparable<T>> maxOf) is now representable; a MULTI-bound one (where T : Comparable<T>,
  T : Serializable) stays refused (Kotlin's first-bound erasure vs Scala's lexicographic
  TypeErasure.erasedGlb tie-break, 15-02-SUMMARY.md 'Problem A', v2). Landed a dedicated
  FBoundedMethodTypeParamNarrowingTest (4 cases) test-first: the single-bound case RED before the fix,
  the multi-bound-still-refused case green throughout (the pin that makes this a narrowing, not a
  deletion). Also resolved 37-05's flagged Scala3TypeMapping.BUILTINS gap as a plan-authorized
  prerequisite fix: added kotlin.Comparable -> java.lang.Comparable (same shape as the existing
  kotlin.CharSequence/kotlin.collections.* rows), its own separate commit. Flipped
  FBoundAcceptanceTest's MaxOf test from 'refused and uncompilable' to a real rung-3 proof: zero MaxOf
  warnings, MaxOf.tasty emitted, no runtime-backing skip, a real Scala 3 consumer compiles
  (maxOf[java.lang.Integer](3, 7) -- see below for why Integer not Int) and executes on a real JVM
  returning 7, on both matrix legs (3.8.4, 3.3.8 via explicit -PscalaTestVersion overrides, since
  kettleScalaLatestVersion was bumped to 3.9.0 in Phase 35). javap-confirmed the real emitted forwarder
  descriptor: (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;, matching kotlinc's
  own descriptor exactly. FOUND (Kettle-unrelated, worked around, not a gap): scala.Int is never itself
  a subtype of java.lang.Comparable[Int] -- only boxed java.lang.Integer is -- confirmed with a
  standalone dotc probe (even Collections.max(List(1,2,3).asJava) fails identically); the plan's
  illustrative maxOf[Int](3, 7) literal was changed to maxOf[java.lang.Integer](3, 7) accordingly, with
  the reasoning documented in the test's own KDoc and both evidence files. Full verification
  (:kettle-mapper:test :kettle-tasty-emitter:test :kettle-compiler-plugin:test --rerun-tasks) BUILD
  SUCCESSFUL: 20/237/0/0/0, 55/446/0/0/0, 77/452/0/0/0 respectively (classes/tests/failures/errors/
  skipped), all green. FBOUND-01 is NOT ticked in REQUIREMENTS.md by this plan -- only plan 37-07 (the
  phase's closing plan) does that. Commits: b786bfc (Task 1 RED test), 8f76052 (Task 2 the narrowing),
  bd60b5f (the BUILTINS prerequisite fix), e775015 (Task 3 rung-3 proof, both matrix legs). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md. NEXT STEP: plan 37-07 (CLOSING: full
  blanket gate on both Scala 3 matrix legs, frozen-boundary proof, 37-GATE-EVIDENCE.md with five SC
  verdicts, and the LENS-01 + FBOUND-01 tick in REQUIREMENTS.md).
  // PRIOR: Phase 37 plan 37-05 (FBOUND-01 engine fix) COMPLETE 2026-09-13 -- re-measured kotlinc 2.0.21 +
  javap ground truth this session for a self-referencing F-bound (T : Comparable<T> -> descriptor
  (Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;), an unbounded control (Object), and
  an ordinary non-self-referencing bound control (T : Named -> (LNamed;)LNamed;), all confirming
  37-RESEARCH.md's prior claim verbatim. Threaded a defaulted typeParamBounds: Map<String, Scala3TypeRef>
  parameter through the documented duplicate pair JvmDescriptors.descriptorOf/methodDescriptor and
  JvmErasure.descriptorOf (mirrored byte-for-byte in both files), with a non-recursion rule
  (descriptorOf(bound, emptyMap()) on the inner recursive call) making self-referential-bound recursion
  structurally impossible. RuntimeBackingSpec's module-facade method-forwarder call site (the ONE call site
  in scope) now supplies this map via def.typeParams.associate { it.name to it.upperBound }; the three
  ctor-descriptor call sites and JvmErasure.overloadKey (the DEFARG-02 collision guard) deliberately keep
  the empty-map default (grep -c typeParamBounds RuntimeBackingSpec.kt == 2, no speculative widening). 5 new
  RED-then-GREEN unit tests in JvmDescriptorsTest pin the target behavior. Golden-byte-movement audit:
  55/446/0/0/0 post-fix vs. 55/441/0/0/0 pre-fix (37-01's own post-fix baseline), only this plan's own 5 new
  tests accounting for the delta, UNEXPECTED: 0. FOUND, NOT FIXED (flagged for plan 37-06): kettle-mapper's
  Scala3TypeMapping.BUILTINS table has no kotlin.Comparable -> java.lang.Comparable entry (unlike
  kotlin.CharSequence/Iterable/List/etc., which ARE present) -- the real KotlinToScala3Mapper-produced bound
  for T : Comparable<T> is Scala3TypeRef(\"kotlin\", \"Comparable\", ...), which this plan's own descriptorOf
  correctly erases (by dropping type arguments, an unchanged pre-existing branch) to Lkotlin/Comparable;,
  NOT the kotlinc-measured Ljava/lang/Comparable; -- a real descriptor mismatch that would still make
  RuntimeBackingSpec skip the forwarder for the actual self-referencing Comparable shape until 37-06
  resolves it. Not fixed here: outside this plan's frozen files_modified boundary (JvmDescriptors.kt/
  JvmErasure.kt/RuntimeBackingSpec.kt/the test file/two evidence files only, not Scala3TypeMapping.kt).
  FBOUND-01 is NOT ticked in REQUIREMENTS.md by this plan -- only plan 37-07 (the phase's closing plan)
  does that. Commits: e56b1b1 (Task 1 RED tests + kotlinc/javap measurement), 3dafc81 (Task 2 the fix),
  41757b8 (Task 3 golden-byte-movement audit). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-05-SUMMARY.md. NEXT STEP: plan 37-06 (FBOUND-01 mapper
  half: narrow, not delete, FBOUNDED_METHOD_TYPE_PARAMETER to the single-bound case, add the Wave-0
  narrowing-boundary regression test, resolve the kotlin.Comparable BUILTINS gap found above, and flip
  FBoundAcceptanceTest's MaxOf test to a real compile+execute proof).
  // PRIOR: Phase 37 plan 37-04 (LENS-01 rung-3 consumer-surface measurement) COMPLETE 2026-09-13 -- measured
  rungs A (bare BiDiLens[Request,String] reference), B (the literal LENS-01 fun <R : OUT> inject(...)
  acceptance surface), C (SC2's literal Query.string()/Path.of() DSL construction, via LensSpecKt.string(Query)
  -- a top-level Kotlin extension function maps to a plain leading parameter, never a Scala 3 extension
  clause), and D (real JVM execution) against real, unmodified org.http4k:http4k-core:6.58.0.0. Rungs A/B/C
  all compile -Werror clean with zero enclosing-class diagnostics -- LENS-01 itself is proven at compile
  time, including SC2's own named construction examples. Rung D is honestly BLOCKED on both attempted paths
  by two gaps that are NOT LENS-01: (1) an as-yet-UNNAMED finding -- the derived org/http4k/lens/Query$.class
  module-facade's real super_class is java/lang/Object, not BiDiLensSpec, so the JVM verifier rejects passing
  Query where BiDiLensSpec is statically required despite clean compile-time typechecking (no existing v1.5
  requirement ID covers this; root-caused via javap on the actual derived jar, not guessed); (2) COMPANION-02
  (Phase 38, still open) -- Request.create(...) (the exact shape REQUIREMENTS.md's own Response.create(...)
  example names) is absent from the derived Request$ module facade, which only forwards invoke/apply.
  Body.auto() (SC2's third named example) was not attempted -- it belongs to a separate http4k-format-*
  artifact never resolved into this plan's classpath, not a Kettle gap. Landed one permanent,
  anti-vacuity-guarded regression test asserting Rung C, green on both Scala 3 matrix legs (3.9.0 default:
  7/7 tests 0 failures/errors; 3.3.8 LTS floor: 7/7 tests 0 failures/errors). Zero production code touched
  (git diff --name-only HEAD~1 -- '*/src/main/*' empty). LENS-01 is NOT ticked in REQUIREMENTS.md by this
  plan -- only plan 37-07 (the phase's closing plan) does that; it should render SC2 SATISFIED for the
  compile-time surface with both Rung-D blockers carried forward by name, not silently dropped. Commits:
  af36072 (Task 1 measurement), 14e3fe2 (Task 2 permanent test, both matrix legs). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-04-SUMMARY.md. NEXT STEP: plan 37-05 (FBOUND-01 engine
  fix: thread typeParamBounds through JvmDescriptors/JvmErasure and RuntimeBackingSpec's method-forwarder
  call site, backed by fresh kotlinc+javap ground truth and a second golden-byte-movement audit).
  // PRIOR: Phase 37 plan 37-03 (LENS-01 mapper half) COMPLETE 2026-09-13 -- flipped the four POSITIVE
  EnclosingClassTypeParamBoundRefusalTest cases RED-first (assert survival with a concrete upperBound
  instead of refusal), then deleted the obsolete ENCLOSING_CLASS_TYPE_PARAM_BOUND refuse block in
  KotlinToScala3Mapper.kt's mapTypeParam (all 10 tests green). Removed the entire now-dead
  enclosingClassTypeParamNames threading mechanism (mapTypeParam/mapFunction/mapObjectDef parameters, the
  referencedEnclosingClassTypeParam helper, every per-owner local and call-site argument) -- zero surviving
  readers confirmed by grep + compile-guided removal; :kettle-mapper:test, :kettle-tasty-emitter:test,
  :kettle-compiler-plugin:test all green, confined to KotlinToScala3Mapper.kt. Flipped
  Http4kConsumerProofTest's real-http4k assertEquals (previously pinning exactly three refused types) to an
  empty-set assertion plus a new anti-vacuity check that LensExtractor/LensInjector/BiDiLens still emit real
  .tasty; all 6 tests green against real, unmodified org.http4k:http4k-core:6.58.0.0. LENS-01 is now closed
  end-to-end (37-01 pickler fix + 37-02 fixture re-point + 37-03 mapper refuse removal) but NOT yet ticked in
  REQUIREMENTS.md -- only plan 37-07 (the phase's closing plan) does that, per this project's own
  multi-plan-requirements bookkeeping discipline. Commits: d90833e (RED flip), d43e628 (refuse removal),
  3bc0d67 (dead-code removal), 532b0a7 (real-http4k assertion flip). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-03-SUMMARY.md. Also logged one unrelated, pre-existing
  discovery (deferred-items.md): kettle-testkit's kettle.dataObjectEvidence.dir Gradle property still points
  at the pre-archival .planning/phases/31-data-object-derivation/evidence path; gitignored the stray
  regenerated directory, did not fix the underlying Gradle wiring (out of scope). NEXT STEP: plan 37-04
  (LENS-01 rung-3: measure the reachable real-http4k Lens consumer surface rung by rung, then land the
  highest achievable rung as a permanent test on both Scala 3 matrix legs).
  // PRIOR: Phase 37 plan 37-02 (LENS-01 robustness-fixture addendum) COMPLETE 2026-09-13 -- measured the
  predicted staleness for real (PerUnitEmissionRobustnessTest's METHOD-level trigger stopped throwing
  after 37-01, skipped went empty), spiked a CLASS-level replacement against the real pipeline (raw stack
  trace confirmed primaryConstructor -> selfAwareConstructorLevelTypeParam(owner = null) ->
  upperBoundTreePicked -> selfAwareTypeRef -> typeRef, Scala3TreePickler.kt:1161), then re-pointed the real
  fixture onto LensInjector's own CLASS type parameter IN (injectDanglingClassTypeParameterBound replacing
  the now-deleted, unreferenced method-scoped helper). All four PerUnitEmissionRobustnessTest cases green
  again (skipped.size == 1 intact, zero assertions weakened), whole :kettle-consumer:test suite green (37
  tests, 0 failures/0 errors across 7 classes), zero production code touched. Commits: fc423a5 (spike
  evidence), cbc5315 (re-point). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md.
  // PRIOR: Phase 37 plan 37-01 (LENS-01 engine fix) COMPLETE 2026-09-13 -- threaded the real enclosing
  owner through Scala3TreePickler.defDef's type-parameter-bound chain
  (selfAwareConstructorLevelTypeParam/upperBoundTreePicked/andTypePicked); a method type parameter bounded
  by an enclosing class's own type parameter (http4k's LensInjector<IN, OUT> shape) now emits real,
  scalac-accepted TASTY. primaryConstructor's own call site deliberately keeps owner = null so a
  class-level dangling bound still throws. Golden-byte audit: 55/441/0/0/0 post-fix vs. 54/438/0/0/0
  pre-fix, delta fully accounted for by this plan's own 3 new tests, UNEXPECTED: 0. Commits: 18a7df6 (RED
  test + baseline), 7ded714 (the fix), df811ea (golden-movement audit). See
  .planning/phases/37-lens-f-bound-erasure-fixes/37-01-SUMMARY.md.
  // PRIOR: Phase 36 (Per-Unit Derivation Robustness) COMPLETE 2026-09-12 -- ROBUST-01 Validated, 2 plans,
  full blanket gate green (:kettle-consumer:check + :kettle-testkit:test), frozen boundary honored (only
  kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt changed).
  // PRIOR: v1.5 Engine Gap Closure ROADMAP CREATED 2026-09-12. 6 phases (36-41), 8 requirements
  (ROBUST-01, LENS-01, FBOUND-01, COMPANION-01, COMPANION-02, DEFAULTBRIDGE-01, VARARG-01, EXAMPLE-02),
  100% coverage, zero orphaned requirements. Phase 36 (Per-Unit Derivation Robustness) is next, lands
  first by explicit user decision to de-risk every phase below (turns a throwing derivation unit into a
  graceful located skip instead of an aborted whole-jar derivation). Sequencing: 36 (robustness) -> 37
  (Lens owner=null + FBOUNDED_METHOD_TYPE_PARAMETER erasure, batched -- same pickler/erasure territory
  per unsupported-construct-triage.md buckets A6/A7) -> 38 (Status/Response companion-surface backing,
  batched -- suspected one root cause per bucket A5) -> 39 (kotlinx-datetime $default/OverloadMarker
  bridge exposure, independent) -> 40 (kotlin.Array<T> vararg support for http4k routes(vararg ...),
  independent) -> 41 (milestone acceptance -- examples/consumer-showcase rewritten to use the real,
  idiomatic API for all five original gaps, zero workarounds remaining, matching v1.4 Phase 34's own
  real-library milestone-acceptance precedent; zero Kettle engine src/main expected to be touched this
  phase). Frozen-boundary expectation for the milestone: kettle-model/kettle-mapper/kettle-tasty-emitter/
  kettle-metadata-frontend src/main (the modules v1.4 touched for similar engine-fix work), plus
  kettle-consumer specifically for Phase 36's DerivedJarAssembler fix. Files written this session:
  ROADMAP.md (Phase Details for 36-41 + Progress table rows + v1.5 milestone summary paragraph),
  REQUIREMENTS.md (Traceability table filled, Coverage 8/8 mapped), STATE.md (this file) -- all
  hand-edited per this project's own multi-plan-requirements bookkeeping discipline (no gsd-tools
  state-mutating subcommand invoked).
  // UPDATE 2026-09-12 (36-01 execution, COMPLETE): Task 1 done/committed (db00993, kctfork wired into
  kettle-consumer + working in-process fixture-jar harness). Task 2 was initially BLOCKED (docs commit
  10feb48): measured FOUR LensInjector trigger shapes against the real DerivedJarAssembler.assemble()
  pipeline, all four refused upstream by kettle-mapper's own Phase-31 ENCLOSING_CLASS_TYPE_PARAM_BOUND
  guard (KotlinToScala3Mapper.kt:1620-1644) before reaching the emitter -- LENS-01 is no longer reachable
  at DerivedJarAssembler's emission-time catch site. Further research confirmed every OTHER currently-open
  v1.5 gap (FBOUND-01, COMPANION-01/02, DEFAULTBRIDGE-01, VARARG-01) is likewise mapper-refused or
  non-crashing -- no natural trigger exists today. RE-SCOPED (commit f0ee759, per 36-CONTEXT.md's own
  sanctioned synthetic-fault-injection fallback) to a forged @kotlin.Metadata dangling type-parameter-id
  bound, reaching the identical real Scala3TreePickler.typeRef throw site/IllegalArgumentException shape
  LENS-01 itself exercises. Task 3 (commit 5c4b0c6) implemented the per-unit try/catch(RuntimeException)
  fix exactly as originally specified in DerivedJarAssembler.kt. Full kettle-consumer + kettle-testkit
  suites green, zero regressions, frozen boundary honored (only kettle-consumer touched).
  See .planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md. NEXT STEP: plan 36-02 (full
  blanket gate, 36-GATE-EVIDENCE.md, ROBUST-01 tick in REQUIREMENTS.md).
  // PRIOR: v1.4 Engine Hardening MILESTONE COMPLETE 2026-09-12 -- all 7 phases (30, 31, 32, 33, 34,
  34.1, 35) done, 15/15 requirements Validated. Milestone audit PASSED
  (.planning/v1.4-MILESTONE-AUDIT.md): 15/15 requirements Validated across 3 independent sources, 7/7
  phases independently goal-backward verified, zero critical gaps, zero orphaned requirements, zero
  broken E2E flows. Full v1.4 phase-by-phase history archived in ROADMAP.md's v1.4 Progress-section
  narrative and .planning/milestones/v1.4-ROADMAP.md / v1.4-REQUIREMENTS.md."
---

# Project State

## Project Reference

See: .planning/PROJECT.md (updated 2026-09-12)

**Core value:** A Scala 3 project can add a Kotlin library as a dependency and `scalac` typechecks it
directly from Kettle-generated TASTY, no Java-interop fallback needed.
**Current focus:** Phase 40 — Generic-Array Vararg Support (v1.5 Engine Gap Closure), not yet planned

## Current Position

Phase: 40 of 41 (Generic-Array Vararg Support)
Plan: 0 of TBD in current phase
Status: Phase 39 (Default-Parameter Bridge Exposure) CLOSED 2026-09-16 — DEFAULTBRIDGE-01 Validated.
  Phase 40 not yet planned.
Last activity: 2026-09-16 — Executed plan 39-04 (Phase 39's closing plan): frozen-boundary proof +
  `39-GATE-EVIDENCE.md` written with four PASS verdicts (SC1-SC4), each citing plans 39-01/39-02/39-03's own
  already-committed task-level evidence (real `kotlinx-datetime-jvm:0.8.0`, both Scala 3 matrix legs). The
  plan's own originally-specified full blanket-gate re-sweep was explicitly deferred to a milestone-end v1.5
  full rerun per direct user instruction mid-session (logged in `deferred-items.md`), NOT run this closing
  plan — a departure from Phase 36/37/38's own closing-plan precedent, explicitly disclosed rather than
  fabricated. DEFAULTBRIDGE-01 ticked `[x]`/Validated in REQUIREMENTS.md. NEXT STEP: `/gsd:plan-phase 40`.

Progress: [███████░░░] 67% (v1.5; v1.0-v1.4 all previously shipped, see MILESTONES.md; 4 of 6 v1.5 phases
  fully done — Phase 36, Phase 37, Phase 38, and Phase 39 all COMPLETE — Phase 40 not yet planned)

## Performance Metrics

**Velocity (cumulative, v1.0-v1.4):**
- Total plans completed: 218 (68 + 29 + 36 + 22 + 41 + 8 across 34.1, folded into the 41, + 2 for 36)
- v1.5: 19 plans completed so far (36-01, 36-02, 37-01 through 37-07, 38-01 through 38-06, 39-01 through
  39-04) — Phase 39 now CLOSED

**By Milestone:**

| Milestone | Phases | Plans | Status |
|-----------|--------|-------|--------|
| v1.0 | 10 | 68 | Shipped 2026-08-28 |
| v1.1 | 8 | 29 | Shipped 2026-09-04 |
| v1.2 | 6 | 36 | Shipped 2026-09-06 |
| v1.3 | 5 | 22 | Shipped 2026-09-09 |
| v1.4 | 7 | 41 | Shipped 2026-09-12 |
| v1.5 | 6 | 19 | In progress (4/6 phases closed) |

**Recent Trend:**
- v1.4 ran 2026-09-09 → 2026-09-12 (4 days, 7 phases). v1.5 Phase 36 (2 plans) completed 2026-09-12, same
  day as v1.5's own kickoff. Phase 37 (7 plans) closed same-day as it started, 2026-09-13. Phase 38 plan 01
  (companion fixture infrastructure) completed 2026-09-13, ~20 min. Phase 38 plan 02 (JVM-ABI facts
  plumbing) completed 2026-09-14, ~90 min (spanning two account rate-limit interruptions). Phase 38 plan 03
  (COMPANION-01 field-backed accessor) completed 2026-09-14, ~50 min. Phase 38 plan 04 (COMPANION-02
  alternate-name member) completed 2026-09-14, ~70 min. Phase 38 plan 05 (real-http4k rung-3 convergence)
  completed 2026-09-14, ~90 min. Phase 38 plan 06 (CLOSING: full blanket gate on both matrix legs + gate
  evidence + COMPANION-01/02 tick) completed 2026-09-14 — Phase 38 closed two days after it started, all 6
  plans across two sessions. Phase 39 plan 01 (emitter generalization) completed 2026-09-14, ~35 min. Phase
  39 plan 02 (mapper gate relaxation + synthetic fixture rung-3) completed 2026-09-14, ~80 min. Phase 39
  plan 03 (real kotlinx-datetime rung-3, both legs) completed 2026-09-15, ~4 min of active execution
  (resuming an already-diagnosed plan). Phase 39 plan 04 (CLOSING: frozen-boundary proof + gate evidence +
  DEFAULTBRIDGE-01 tick, full blanket-gate re-sweep explicitly deferred to milestone-end per user direction)
  completed 2026-09-16 — Phase 39 closed across three sessions spanning 2026-09-14 through 2026-09-16.

*Updated after each plan completion*

## Accumulated Context

### Decisions

Decisions are logged in PROJECT.md Key Decisions table.
Recent decisions affecting current work:

- v1.5 scope confirmed 2026-09-12 (locked during v1.4 close-out, reconfirmed at `/gsd:new-milestone`
  time): fix the five real, still-open engine gaps navigated around in `examples/consumer-showcase`
  during v1.4, plus two closely-related already-diagnosed items (LENS-01, FBOUND-01), then rewrite
  `examples/consumer-showcase` to remove every workaround.
- Phase 36 (ROBUST-01) lands first, ahead of any other fix — de-risks every subsequent phase by turning
  a throwing derivation unit into a graceful skip.
- Phase 37 batches LENS-01 + FBOUND-01 (same pickler/erasure territory); Phase 38 batches COMPANION-01 +
  COMPANION-02 (suspected shared root cause); Phase 39 (DEFAULTBRIDGE-01) and Phase 40 (VARARG-01) are
  each independent root-cause investigations; Phase 41 is the milestone's closing acceptance phase.
- Plan 37-01 (2026-09-13): `primaryConstructor`'s call site deliberately keeps `owner = null` while only
  `defDef` receives the real enclosing owner — a class is not its own enclosing class, and
  `ctorTypeParamLabels` already resolves a class's own-type-parameter self-references before `typeRef`'s
  owner branch is ever reached. This asymmetry was deliberate and load-bearing for plan 37-02's re-point
  (see below — RESOLVED).
- Plan 37-02 (2026-09-13): `PerUnitEmissionRobustnessTest`'s regression trigger re-pointed from
  `LensInjector.inject`'s METHOD type parameter `R` (fixed by 37-01, no longer throws) onto
  `LensInjector`'s own CLASS type parameter `IN` (still throws via `primaryConstructor`'s `owner = null`
  path). `injectDanglingTypeParameterBound` (the method-scoped forging helper) was deleted, not kept
  dead, once its only call site was replaced. `primaryConstructor`'s `owner = null` is now an explicitly
  documented, load-bearing dependency of ROBUST-01's only regression coverage — a future phase that also
  threads a real owner through `primaryConstructor` will correctly make this fixture's `skipped`
  assertions fail loudly again, per the refreshed STALENESS MARKER in
  `PerUnitEmissionRobustnessTest.kt`'s own class KDoc.
- Plan 37-03 (2026-09-13): the mapper's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse (Phase 31's stopgap) is
  fully removed, along with its entire `enclosingClassTypeParamNames` threading mechanism (confirmed zero
  surviving readers by grep + compile-guided removal) — nothing narrower was left in place, matching the
  plan's own RECOMMENDED full-deletion option. The `UnsupportedConstruct.ENCLOSING_CLASS_TYPE_PARAM_BOUND`
  enum entry itself is retained, unused, per `UnsupportedFeature.kt`'s own retained-but-unused convention
  (do not delete it in a future plan). `Http4kConsumerProofTest`'s real-http4k assertion now requires an
  EMPTY refusal set plus a positive anti-vacuity check that `LensExtractor`/`LensInjector`/`BiDiLens` still
  emit real `.tasty` — a future regression in either direction (refusal reappears, OR the types silently
  stop deriving) will fail this test.
- Plan 37-04 (2026-09-13): Rung D (real JVM execution) is measured but deliberately NOT asserted by the
  permanent regression test — it is blocked by two real, distinct, non-LENS-01 gaps found by extracting and
  `javap`-ing the actual derived jar (not just reading the surface diagnostic): a new, unnamed `Query$`
  module-facade supertype-backing defect (no existing v1.5 requirement ID covers it — `Query$`'s real
  `super_class` is `java/lang/Object`, not `BiDiLensSpec`, despite the `.tasty` signature typechecking it as
  one), and COMPANION-02 (`Request.create(...)`, the exact shape REQUIREMENTS.md's own `Response.create(...)`
  example names, absent from the derived `Request$` facade which only forwards `invoke`/`apply`). Both are
  named explicitly in the permanent test's own KDoc and in `evidence/37-04-lens-rung3-scala-3.8.4.txt` for
  Phase 38/41 to pick up — carried forward, not silently dropped.
- Plan 37-05 (2026-09-13): `descriptorOf`/`methodDescriptor`'s new `typeParamBounds` parameter is threaded
  into ONLY `RuntimeBackingSpec`'s module-facade method-forwarder call site — the three ctor-descriptor call
  sites and `JvmErasure.overloadKey` (the DEFARG-02 collision guard) deliberately keep the empty-map
  default, per 37-RESEARCH.md's own "Anti-Patterns to Avoid" (do not widen speculatively). The
  non-recursion rule (`descriptorOf(bound, emptyMap())` on the inner recursive call, never threading the
  original map through) is a STRUCTURAL guarantee, not merely a tested one — plan 37-06 relies on this when
  narrowing the mapper's own `FBOUNDED_METHOD_TYPE_PARAMETER` refuse.
- Plan 37-06 (2026-09-13): `KotlinToScala3Mapper.mapTypeParam`'s `FBOUNDED_METHOD_TYPE_PARAMETER` guard
  gained exactly one condition, `remainingBounds.size > 1` — narrowed, never deleted, per 37-RESEARCH.md's
  own Pitfall 2. Resolved 37-05's flagged `Scala3TypeMapping.BUILTINS` gap
  (`kotlin.Comparable -> java.lang.Comparable`) as a plan-authorized prerequisite fix, kept as its own
  separate commit (`bd60b5f`) from the guard-narrowing commit. The real Scala consumer in
  `FBoundAcceptanceTest` calls `maxOf[java.lang.Integer](3, 7)`, not `maxOf[Int](3, 7)` — `scala.Int` is
  never itself a subtype of `java.lang.Comparable[Int]` (only boxed `java.lang.Integer` is), a real,
  pre-existing Scala 3 fact confirmed by a standalone `dotc` probe, unrelated to Kettle.
- Plan 37-07 (2026-09-13, CLOSING): SC2 ("A Scala 3 consumer constructs and invokes http4k's typed `Lens`
  API ... compiling and executing on a real JVM") is rendered `PARTIAL`, not `PASS` — the compile-time rung
  (including SC2's own named `Query.string()`/`Path.of()` construction) is fully proven on both matrix
  legs, but real JVM execution is blocked by two OTHER, precisely root-caused, non-LENS-01/FBOUND-01 gaps
  (37-04's own findings: an unnamed `Query$` module-facade supertype-backing defect, and COMPANION-02).
  LENS-01 itself is still fully Validated — its own criterion is SC1, which PASSED outright — this PARTIAL
  belongs to SC2, a broader ROADMAP criterion that spans requirement boundaries. The frozen boundary is SIX
  `src/main` files, not five: `Scala3TypeMapping.kt`'s single `BUILTINS` row (37-06's own plan-authorized
  prerequisite fix) sits outside this plan's own `<interfaces>`-block-enumerated five, named explicitly
  rather than silently folded in or omitted. Also corrected two pre-existing ROADMAP.md staleness bugs
  found while updating the Progress table for Phase 37's own close (Phase 36's row still showed "1/2 In
  Progress" despite closing 2026-09-12; the v1.5 milestone-summary paragraph still read "0/6 phases, 0
  plans complete" after Phase 36 had already shipped) — both are Rule-1 bug fixes (the table and its own
  Phase Details section directly disagreed), not scope creep.
- Phase 38 planner-level decisions (locked 2026-09-13, executed 2026-09-13/14): one shared
  `JvmSignatureFacts` plumbing pass (plan 38-02) lands as TWO narrow, independently-testable consuming
  changes rather than one combined COMPANION-01/02 fix — `CompanionFieldRuntimeBacking.kt` (38-03) and the
  `KotlinToScala3Mapper.mapFunction` alternate-name-member emission (38-04) each build on the same fact
  fields but ship as separate plans with their own rung-3 proofs. A getter-less `@JvmField`-hoisted
  companion accessor rides inside the EXISTING `MODULE_FACADE` `RuntimeBackingSpec` rather than a new
  `RuntimeBackingKind` — resolves `38-RESEARCH.md`'s own Open Question 1. The new JVM-ABI fact fields
  (`jvmGetterName`/`jvmFieldName`/`jvmMethodName`) are metadata-path-only by design; `IrModuleExtractor`
  stays at `null` defaults — resolves Open Question 2, deliberate not deferred-by-oversight. The
  metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload and the `Query$` module-facade
  `super_class` defect are BOTH deliberately out of Phase 38's own scope from the planning stage onward —
  the former is structurally DEFAULTBRIDGE-01's (Phase 39) territory (needs bytecode-level `@JvmOverloads`
  detection, not `KmFunction`/`KmProperty` metadata), the latter is a structurally different root cause
  (`resolveSuperInit`'s silent `Object` fallback vs. COMPANION-01/02's "wrong target name from source-level
  info" pattern) sharing only a source file with `ModuleFacadeRuntimeBacking.kt`, routed to Phase 41.
- Plan 38-02 (2026-09-14): `KModuleNormalizer.kt` (a `kettle-compiler-plugin` TEST file, not in this plan's
  own `files_modified` list) was fixed as an in-scope Rule-1 auto-fix — the new JVM-ABI fact fields made the
  IR-vs-metadata differential-test harness's full structural-equality check fail on the KNOWN, DELIBERATE
  metadata-path-only asymmetry; both sides are nulled before comparison, mirroring the harness's existing
  `KSourceLocation.line` tolerance for the same underlying reason.
- Plan 38-03 (2026-09-14): the rung-3 test deliberately avoids `ConsumerJarOracle.assertRoundTrips` (which
  hard-requires an empty `derived.skipped`) since the `companionFixture` jar's `Envelope` companion still
  carried the COMPANION-02 gap at that point in the phase (fixed by 38-04, a later plan) — `compileAgainst`
  + `run` used directly instead, with a targeted assertion scoped to the `getREADY`/`getDONE` skip shape
  only.
- Plan 38-04 (2026-09-14): the alternate-name member (`fn.jvmMethodName?.let { forwarders +=
  primary.copy(name = it) }`) is deliberately NOT gated on `fn.isOperator` — `@JvmName` divergence is
  independent of the operator modifier, pinned by a dedicated non-operator negative control. No new
  `Forwarder`/`OperatorAlias` field was needed — both already had a name-vs-real-target split
  (`hostName`/`realMethodName`) from FIDELITY-10/22-02; the fix is a one-line `?: <fallback>` on each.
- Plan 38-05 (2026-09-14): both new real-http4k probes read `Status`/`Response` members via Kettle's
  idiomatic Scala property spelling (`.code`/`.description`/`.status`), never the raw compiled JVM getter
  names (`getCode()`/`getStatus()`) — confirmed via `javap` on the real jar and via `CompanionFixtureTest`'s
  own precedent. The COMPANION-02 invoke-skip filter matches only the exact pre-fix shape
  (`"Response$Companion.invoke("`/`"Request$Companion.invoke("`, open paren included), not a blanket
  `contains("invoke")` check — avoids false-positively failing on the unrelated, already-routed
  DEFAULTBRIDGE-01 `invoke$default(...)` skips genuinely still present in `d.skipped`.
- Plan 38-06 (2026-09-14, CLOSING): all four ROADMAP Phase 38 success criteria render `PASS` — no `PARTIAL`
  this time, unlike Phase 37's own SC2. The frozen boundary is SEVEN `src/main` files, identical to the
  plan's own pre-stated `<interfaces>`-block expected shape (no divergence to explain, unlike 37-06's/
  37-07's own `Scala3TypeMapping.kt` sixth-file finding) — three of the seven sit beyond ROADMAP's own
  narrower two-module frozen-boundary EXPECTATION (`MetadataMemberExtractor.kt`/`KotlinDecls.kt`/
  `Scala3Tree.kt`, all 38-02's own plan-authorized addition, plus `CompanionFieldRuntimeBacking.kt`, 38-03's
  own new sibling file), named explicitly per this project's own convention. `deferred-items.md` (created by
  38-04) gained a fourth entry (the stale `kettle.companionEvidence.dir`/`kettle.dataObjectEvidence.dir`
  regeneration hazard, recurring on every plan from 38-02 onward) plus a closing line marking the file
  complete as of Phase 38's close.
- Phase 39 planner-level decision (locked 2026-09-14, executed 2026-09-14/15): the mapper's default-overload-
  synthesis gate (`KotlinToScala3Mapper.mapFunction`) is relaxed from `receiverParam == null` to
  `receiverParam == null || jvmOwnerIsStatic` — NOT to `|| true` unconditionally. `jvmOwnerIsStatic` is
  hardcoded `true` at exactly one call site (`mapFile`'s own top-level-function walk) and `false` at the
  other four (class/enum/companion member functions), so the relaxed gate admits exactly the measured target
  shape (a top-level/file-facade extension function with a trailing default parameter, the real
  `kotlinx-datetime` `atStartOfDayIn`/`toInstant` shape) while deliberately continuing to exclude the
  unmeasured class/object/companion-member-extension-function shape. The emitter-side half needed its own
  generalization first (plan 39-01, `DefaultReceiverSource.LOAD_LEADING_PARAM`) — the mapper gate alone would
  have synthesized a reduced-arity overload the emitter then mis-shaped (loading `this`/`GETSTATIC` instead
  of the extension receiver's own leading parameter), per 39-RESEARCH.md's own root-cause analysis.
- Plan 39-01 (2026-09-14): `OperatorAliasRuntimeBacking.emitBody`'s own receiver `when` also switches on the
  shared `DefaultReceiverSource` enum and is compiler-enforced exhaustive; adding `LOAD_LEADING_PARAM` broke
  its compilation even though the plan's own interfaces block only called out `RuntimeBackingSpec.kt`'s
  sidecar `when`-expressions. Fixed inline (Rule 3, blocking issue): a documented `error(...)` branch, since
  an `OperatorAlias` can never actually carry `LOAD_LEADING_PARAM` in practice (22-02's own
  `extensionOperatorAliasForwarders` already routes extension operators through the ordinary `Forwarder`
  shape instead).
- Plan 39-02 (2026-09-14): a real Scala 3 dot-syntax call to a top-level Kotlin extension function needs an
  explicit `import <pkg>.<methodName>` in scope — standard Scala 3 extension-method resolution (an extension
  member outside the receiver's own companion object is never found via bare dot-syntax without an import),
  re-confirmed here for `kettle.defaultbridge.describe`, matching this project's own prior
  `ExtensionContextParamProofTest` finding for an unrelated fixture (`kettle.extctx.doubled`) — not a Kettle
  representability gap. Large, unrelated, concurrent, user-authorized commits (a comment de-slop pass, and a
  bigger if/else-to-when control-flow refactor spanning `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`/
  `kettle-metadata-frontend`) landed on `master` during this plan's own execution window, widening the raw
  `git diff --name-only` frozen-boundary check well beyond this plan's own three-file scope — confirmed
  neither commit touches production logic this plan is responsible for beyond restyling files 39-01/39-02
  themselves already legitimately modified, every one of this plan's own tests (including the rung-3 E2E
  proof) re-run AFTER the refactor landed and stayed green.
- Plan 39-03 (2026-09-15): deliberately did NOT add a dedicated `localDateTimeToInstant` exercise
  (39-RESEARCH.md's own Open Question 3 cheap-widening suggestion) — out of scope per this plan's own literal
  Task 1 action (which names only `atStartOfDayIn`/`toInstant`), named explicitly rather than silently
  skipped, since the fix mechanism is general and the two exercised targets already prove it. The same
  concurrent-commit widening 39-02 found continued into this plan's own execution window; re-confirmed as
  NOT caused by this plan's own two commits (`38f3a344`/`2f45cc69`), which touch zero `src/main` files.
- Plan 39-04 (2026-09-16, CLOSING): a PRIOR execution attempt of this plan was mid-flight through Task 1's
  own full blanket-gate sweep when the user directly interrupted it ("skipnijmy te testy. zrobimy full rerun
  na koniec milestone" — let's skip these tests, we'll do a full rerun at the end of the milestone),
  explicitly redirecting this closing plan to DEFER the full blanket-gate re-sweep to a milestone-end v1.5
  full rerun covering Phases 39/40/41 together, rather than re-running it now — the first v1.5 closing plan
  to depart from Phase 36/37/38's own "always re-run the full gate at closing time" precedent, done openly
  (deferred-items.md's own third entry) rather than silently. The frozen-boundary proof could not reproduce a
  literal narrow `git diff --name-only` emptiness on the three ROADMAP-named conditional modules (already
  widened by 39-02/39-03's own concurrent-commit finding, now further widened by ~70 additional commits from
  an independent repo-wide cleanup initiative spanning this whole phase's execution window) — resolved by
  commit-level attribution instead: exactly two commits (`bbbc0e7c`, `bdd27331`) carry DEFAULTBRIDGE-01's own
  semantic fix logic, confirmed by per-commit `git show --stat` plus a fresh `grep -n` re-confirmation that
  the gate line and `LOAD_LEADING_PARAM`'s wiring are both still present verbatim in `HEAD`.

### Pending Todos

None yet for v1.5 — see `.planning/todos/pending/` if any exist from prior milestones.

### Blockers/Concerns

No active blockers. Phase 39 is CLOSED (4/4 plans complete); Phase 40 (Generic-Array Vararg Support) is
next, not yet planned.

**LOAD-BEARING INVARIANT (confirmed at Phase 37's own close, 37-07, 2026-09-13; reconfirmed untouched at
Phase 38's own close, 38-06, 2026-09-14; reconfirmed untouched at Phase 39's own close, 39-04, 2026-09-16 —
`Scala3TreePickler.kt` DID change this phase, but a hand-inspected, formatting-only diff, `owner = null`
confirmed still present verbatim at every one of its pre-existing call sites):**
`Scala3TreePickler.primaryConstructor`'s call site must keep `owner = null` — do NOT thread a real
enclosing owner into it in a future phase without first re-pointing
`PerUnitEmissionRobustnessTest`'s (ROBUST-01's own) regression trigger, or that fixture's `skipped`
assertions go vacuous (the exact staleness mode 37-02 already measured and fixed once for the METHOD-level
path 37-01 closed). The refreshed STALENESS MARKER in `PerUnitEmissionRobustnessTest.kt`'s own class KDoc
documents this explicitly.

**Carried forward (39-04, 2026-09-16), five items, none fixed this phase, all named and routed — full
detail in `.planning/phases/39-default-parameter-bridge-exposure/deferred-items.md` (now marked complete)
and `.planning/phases/39-default-parameter-bridge-exposure/39-GATE-EVIDENCE.md`'s own "Scope Held"
section:**
1. **The class/object-member extension-function-with-default-parameter shape** (this phase's own PLANNER
   DECISION, plan 39-02's objective): `receiverParam != null && !jvmOwnerIsStatic` still produces only the
   uncallable full-arity form, unmeasured and unfixed, confirmed unchanged by
   `DefaultArgumentMappingTest.kt`'s own pre-existing test. No regression (it already didn't work before
   this phase), but a real, narrower gap than DEFAULTBRIDGE-01's own literal scope. No requirement ID; not
   previously tracked anywhere. Routed to Phase 41/future.
2. **The `invoke$default`/`jvmMethodName` bonus fix** (39-RESEARCH.md Pitfall 5 / Open Question 1) —
   `DefaultForwarderRuntimeBacking.verify`/`emitBody` still hardcode `"${forwarder.name}$default"` as the
   target `$default` method name (never `def.jvmMethodName`), so `Response$Companion`/`Request$Companion`'s
   own residual `invoke$default(...)` skips (38-05-SUMMARY.md finding) are NOT fixed by this phase —
   deliberately deferred, a PLANNER DECISION from plan 39-02's own planning stage. Still has no dedicated
   requirement ID. Routed to Phase 41/future.
3. **The `Query$` module-facade `super_class` defect** (Phase 37's own 37-04 finding, re-confirmed a
   structurally DIFFERENT root cause from COMPANION-01/02 by `38-RESEARCH.md`'s own Open Question 4):
   `ModuleFacadeRuntimeBacking.resolveSuperInit`'s silent `java.lang.Object` fallback fires when the real
   parent class has no accessible no-arg/`DefaultConstructorMarker` constructor. Confirmed untouched this
   phase too (zero `resolveSuperInit` matches in any Phase 39 commit). Routed to Phase 41 / a future
   milestone. Still has no requirement ID.
4. **The metadata-invisible 1-arg `create(Status)` `@JvmOverloads` overload**: `Response$Companion`'s real
   compiled bytecode declares a genuinely separate, non-`$default` 1-arg `create(Status)` overload,
   invisible at the `kotlin-metadata-jvm` level entirely. Phase 38 routed this to Phase 39, but
   `39-RESEARCH.md`'s own Pitfall 4 explicitly excluded it from this phase's own scope (`@JvmOverloads`
   generates multiple, genuinely separate real JVM methods per defaulted-parameter suffix — a
   STRUCTURALLY DIFFERENT mechanism from the `$default`/`OverloadMarker` mask/marker bridge DEFAULTBRIDGE-01
   actually targets, confirmed by direct `KmClass.functions` inspection: `create(Status)` is invisible at
   the metadata level entirely). RE-ROUTED to Phase 41 / a future milestone — still needs bytecode-level
   `@JvmOverloads` detection (ASM-level, not `kotlin-metadata-jvm`-level).
5. **The stale `kettle.dataObjectEvidence.dir`/`kettle.companionEvidence.dir`-class Gradle-property evidence
   regeneration hazard** (pre-existing, first logged by 37-03 below; recurred again this phase — a prior,
   user-interrupted attempt at plan 39-04's own Task 1 regenerated six evidence files elsewhere in this repo
   with non-deterministic temp-dir paths, reverted via `git checkout --` before this plan's own resumed
   execution). Still not fixed — a future plan could point every one of these properties at a build-output
   path copied into the committed `evidence/` directory only by an explicit, deliberate step.
6. **The IR-path asymmetry** (Phase 38's own Open Question 2, unchanged this phase): `IrModuleExtractor`
   still does not compute `jvmGetterName`/`jvmFieldName`/`jvmMethodName` at all — null on that path by
   construction. Deliberate, not a bug — COMPANION-01/02's/DEFAULTBRIDGE-01's own acceptance criteria are
   all explicitly jar-derivation (metadata-path) scenarios; the IR path inherits Phase 39's fix with zero
   IR-extractor change for the same reason, confirmed by the frozen-boundary's own negative proof on
   `kettle-compiler-plugin/src/main`.

**Non-blocking (37-07, 2026-09-13):** Task 1's own full blanket gate run (the first Phase 37 invocation to
exercise `kettle-gradle-plugin`'s FULL test suite via the root `check` sweep, not just 34.1-08's own
10-class subset) surfaced two out-of-scope findings, both logged in `deferred-items.md`, neither fixed:
(1) seven MORE stale pre-archival `*Evidence.dir`-regenerated directories beyond the one 37-03 already
found (26-foundation-spikes-sbt-mill-scope-lock, 27-sbt-delivery, 28-mill-delivery,
29-scala-cli-honest-answer, 30-corrupted-classfile-root-cause-fix,
32-requestbody-fidelity-bytearray-abstract, 33-multifile-class-facade-merging,
34.1-a1-tag-confusion-family-fix) — same root cause, same mitigation (gitignored); (2) a two-file,
in-place, UNCOMMITTED `src/main` mutation of unexplained origin appeared mid-sweep with no corresponding
commit (most plausibly cross-contamination from a concurrent `.claude/worktrees/` agent session, this
project's own `"parallelization": true` config making that plausible) — reverted byte-for-byte from `HEAD`
before anything was staged; the frozen boundary was re-confirmed clean immediately after.

**RESOLVED (37-06, 2026-09-13):** `kettle-mapper`'s `Scala3TypeMapping.BUILTINS` table had no entry
mapping `kotlin.Comparable` to `java.lang.Comparable` (unlike `kotlin.CharSequence`/`Iterable`/`List`/etc.,
which were already present) — the real `KotlinToScala3Mapper.mapTypeParam`-produced upper bound for a
Kotlin `T : Comparable<T>` erased to `Lkotlin/Comparable;`, NOT the real kotlinc-measured
`Ljava/lang/Comparable;`. Fixed by adding the single `BUILTINS` row
(`"kotlin.Comparable" to Scala3TypeRef("java.lang", "Comparable")`), the same shape as the pre-existing
`kotlin.CharSequence`/`kotlin.collections.*` rows. Confirmed resolved: `FBoundAcceptanceTest`'s `MaxOf`
test now compiles and executes end-to-end on both matrix legs, with the `javap`-measured real forwarder
descriptor (`(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;`) matching kotlinc's own.
See `.planning/phases/37-lens-f-bound-erasure-fixes/37-06-SUMMARY.md`.

**Non-blocking, new finding (37-04, 2026-09-13):** the derived `org/http4k/lens/Query$.class` module-facade
(Kettle's synthetic Scala-module wrapper for a plain Kotlin `object X : SomeGenericSuperclass(...)`, as
opposed to a companion object) does not propagate that object's own real supertype onto the facade class —
real, measured JVM `VerifyError` (`Type 'org/http4k/lens/Query$' ... is not assignable to
'org/http4k/lens/BiDiLensSpec'`) when a value typed via that object is passed where its declared supertype is
statically required, even though it type-checks cleanly at compile time from the `.tasty` signature. Not
caught by any existing `frontEndDiagnostics`/`mapperUnsupported`/`skipped` diagnostic. Does not match
COMPANION-01 (constant getters) or COMPANION-02 (invoke-style factories) by their own REQUIREMENTS.md
definitions — no requirement ID names it today. Full technical detail:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-04-lens-rung3-scala-3.8.4.txt`. Not fixed (outside
this plan's frozen boundary); handed to Phase 38/41 for scoping.

**Non-blocking (37-03, 2026-09-13):** `kettle-testkit`'s `kettle.dataObjectEvidence.dir` Gradle property
still points at the pre-archival `.planning/phases/31-data-object-derivation/evidence` path (v1.4's own
milestone archival moved that phase directory to `.planning/milestones/v1.4-phases/31-data-object-
derivation/evidence/` without updating the Gradle wiring). Any `Http4kConsumerProofTest` run regenerates a
stray, now-gitignored directory at the old path. Logged in
`.planning/phases/37-lens-f-bound-erasure-fixes/deferred-items.md`; not fixed (unrelated to LENS-01, outside
this plan's frozen boundary).

**RESOLVED (37-02, 2026-09-13):** `PerUnitEmissionRobustnessTest`'s synthetic dangling-bound trigger (a
forged `@kotlin.Metadata` dangling type-parameter-id bound, landed 36-01) sat at a METHOD-level type
parameter — the exact path plan 37-01 fixed, which would have silently disabled ROBUST-01's only
regression coverage. Measured the staleness for real (staleness proof:
`.planning/phases/37-lens-f-bound-erasure-fixes/evidence/37-02-repoint-spike.txt`), then re-pointed the
trigger onto `LensInjector`'s own CLASS type parameter `IN` (`primaryConstructor`'s call site, which 37-01
deliberately keeps at `owner = null`). All four robustness tests green again, `skipped.isNotEmpty()`
assertions unchanged. See `.planning/phases/37-lens-f-bound-erasure-fixes/37-02-SUMMARY.md`.

**RESOLVED (36-01, 2026-09-12):** Plan 36-01's Task 2 regression fixture could not reproduce LENS-01 (the
`Lens owner=null` emission-time throw) at `DerivedJarAssembler`'s catch site — `kettle-mapper`'s
`KotlinToScala3Mapper.kt:1620-1644` (Phase 31's `ENCLOSING_CLASS_TYPE_PARAM_BOUND` refuse) already
intercepts every measured `LensInjector`-shaped trigger upstream of the emitter. Further research confirmed
no natural, currently-open construct throws at this catch site at all (every other v1.5 gap is likewise
mapper-refused or non-crashing). Re-scoped per CONTEXT.md's own sanctioned synthetic-fault-injection
fallback: a forged `@kotlin.Metadata` dangling type-parameter-id bound reaches the identical real throw
site/exception shape. Plan 36-01 is now COMPLETE (all 3 tasks). Full trace:
`.planning/phases/36-per-unit-derivation-robustness/evidence/36-01-red-before-fix.txt` (current, re-scoped
measurement), `evidence/36-01-red-before-fix-v1-lens01-superseded.txt` (original 4-shape measurement,
preserved), and `.planning/phases/36-per-unit-derivation-robustness/36-01-SUMMARY.md`.

Carried awareness from v1.4 research (non-blocking, informational): `okio.ByteString`'s
A1-family status remains deliberately unmeasured (not in v1.5 scope); A8/A9/A10 (`Wildcard` stale
`toString`, `Sorter` cyclic-reference, `AppliedIntRepo` `NoSuchMethodError`) explicitly deferred past v1.5.

## Session Continuity

Last session: 2026-09-16 — Executed 39-04-PLAN.md (Phase 39's fourth and CLOSING plan), WITH A USER-DIRECTED
  SCOPE CHANGE: a PRIOR execution attempt of this same plan was mid-flight through Task 1's own full
  blanket-gate sweep when the user directly interrupted it ("skipnijmy te testy. zrobimy full rerun na
  koniec milestone" — let's skip these tests, we'll do a full rerun at the end of the milestone), redirecting
  this closing plan to DEFER the full blanket-gate re-sweep to a milestone-end v1.5 full rerun covering
  Phases 39/40/41 together, rather than re-running it now. That prior attempt was killed cleanly (no
  orphaned Gradle processes); its one side effect (six evidence files elsewhere in this repo regenerated
  with non-deterministic temp-dir paths by the known stale-property bug) was reverted via `git checkout --`
  before this session resumed; `git status --porcelain` confirmed clean both before and after. Task 1 was
  therefore SKIPPED per the scope change (not run, not fabricated). Task 2 (`500cb90d`) proved the frozen
  boundary — commit-level attribution (exactly two commits, `bbbc0e7c`/`bdd27331`, carry DEFAULTBRIDGE-01's
  own semantic logic across FOUR `src/main` files) against a much wider raw `git diff` caused by an
  unrelated, concurrent, user-authorized repo-wide cleanup wave (already disclosed by 39-02/39-03-SUMMARY.md)
  — and wrote `39-GATE-EVIDENCE.md`: four PASS verdicts (SC1-SC4), each citing plans 39-01/39-02/39-03's own
  already-committed task-level evidence instead of a fresh sweep, honestly documenting the blanket-gate
  deferral rather than fabricating one. `deferred-items.md` created (Phase 39's first plan to touch it) with
  three named entries: the blanket-gate deferral, the class/object-member extension-function-with-default
  shape, and the `invoke$default`/`jvmMethodName` bonus fix. Task 3 hand-edited `REQUIREMENTS.md`
  (DEFAULTBRIDGE-01 ticked `[x]`/Validated, confirmed the ONLY commit across the whole phase touching that
  file), `ROADMAP.md` (Phase 39 `[x]` complete, Progress row 4/4 Complete 2026-09-16, all four plans listed
  with outcomes, v1.5 milestone-summary paragraph updated to "4/6 phases, 19 plans complete"), and this file
  — all hand-edited per this project's own discipline, no `gsd-tools` state-mutating subcommand invoked,
  frontmatter re-read to confirm it still parses as valid YAML before committing.
Stopped at: Plan 39-04 COMPLETE — Phase 39 (Default-Parameter Bridge Exposure) CLOSED, DEFAULTBRIDGE-01
  Validated. See .planning/phases/39-default-parameter-bridge-exposure/39-04-SUMMARY.md.
  Next: `/gsd:plan-phase 40` (Generic-Array Vararg Support — VARARG-01, independent root-cause
  investigation).
Resume file: .planning/phases/39-default-parameter-bridge-exposure/39-04-SUMMARY.md
