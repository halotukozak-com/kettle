# Phase 62 Gate Evidence — Value-Class Deep-Cut

**Measured:** 2026-09-29 (plans 62-01..62-06 built the ground truth/representability/construction/proof
test-first; this plan, 62-07, is the CLOSING plan and ran the both-legs blanket gate plus the
frozen-boundary proof) · **Requirements:** VALCLASS-03, VALCLASS-04, VALCLASS-05 · **Tools:** Gradle
9.6.1, Java 21, Kotlin 2.4.0, BOTH Scala 3 matrix legs — default/latest 3.9.0 and LTS 3.3.8
(`-PscalaTestVersion=3.3.8`).

This is Phase 62's designated closing-plan gate (62-07), backing all four of `ROADMAP.md`'s "#### Phase
62" success criteria plus the phase's own bookkeeping status. Plan commits: `3dac2a2b`/`5613f00e` (62-01,
Wave-0 ground truth), `c9cdaa8a`/`a9fb7eec`/`a0fe44ba` (62-02, nested-direct-position erasure),
`8e4345ef`/`966ab161` (62-03, extraction), `b8c91389`/`fb1a2b41`/`a7498f12`/`3858994b`/`2c1c9692` (62-04,
mapper derivation, including two disclosed post-commit regression fixes), `8c11ac71`/`84b92450` (62-05,
construction), `8231a30a`/`373fa79b` (62-06, real-JVM acceptance proof, including two disclosed
production bug fixes), `281ca7da` (62-07's own Task 1, blanket gate + frozen boundary). Every quoted
line below comes from a committed evidence file, this plan's own gate run's console/JUnit-XML output, or
`git` output — never a paraphrase presented as measurement.

---

## SC1 — Duration interface dispatch

**ROADMAP criterion (verbatim):**

> `kotlin.time.Duration`'s `Comparable<Duration>` interface implementation dispatches correctly (`d1 <
> d2`) on a real JVM.

**(a) The mechanism.** 62-04's `mapClassDef` derives the value class's own `Scala3ClassDef` through the
SAME `superClass`/`superInterfaces`/`methods`/`properties` machinery an ordinary class uses — interface
dispatch is FREE, reached via the already-shipped `classParentApply` mechanism, zero pickler change
(62-04-SUMMARY's own key-decision: "`mappedInterfaces` reaches `Scala3TreePickler.classParentApply`
through the identical `traitParents` path every interface-implementing class already rides").

**(b) Real-JVM proof, both the real stdlib `Duration` and a Kettle-derived interface-implementing value
class (62-06).** `ValueClassAcceptanceTest`'s `DURATION_FIXTURE`: the REAL `kotlin.time.Duration` (from
the project's own pinned `kotlin-stdlib`, via `5.seconds`/`3.seconds`) is returned at a nullable position;
a real Scala consumer calls `.compareTo(...)` on it, dispatching through Duration's own already-compiled
`compareTo(Object)` bridge — executed and asserted positive on a real JVM. The SAME dispatch is also
proven for a Kettle-DERIVED (not stdlib) interface-implementing value class (`ORDINAL_DISPATCH_FIXTURE`):
a hand-built `Ordinal : Comparable<Ordinal>` dispatches `compareTo` correctly through its own derived
`classParentApply`-declared `Comparable[Ordinal]` parent — `Ordinal(9).compareTo(Ordinal(4))` executes and
returns `5` on a real JVM.

**(c) This gate's own re-run** (per-class JUnit XML, `evidence/62-07-blanket-gate.txt`):

```
ValueClassAcceptanceTest: 17/0/0/0 (tests/skipped/failures/errors), both legs
```

`ValueClassAcceptanceTest` includes both the `DURATION_FIXTURE` and `ORDINAL_DISPATCH_FIXTURE` cases,
both green, both legs.

**(d) Zero golden-byte movement.** `evidence/62-07-frozen-boundary.txt`:
`Scala3TreePicklerTest` 65/65, zero failures, both legs — the interface-dispatch pickler path
(`classParentApply`) is byte-identical, confirming zero pickler change was needed for SC1.

### Verdict: PASS

---

## SC2 — generic/nullable/Any/nested value class

**ROADMAP criterion (verbatim):**

> A value class in generic/nullable/`Any` position, with a non-primitive underlying type, or nested
> inside another value class, derives and executes correctly on a real JVM instead of being refused.

**(a) Nested-at-direct-position (62-02).** `tableStakesValueClassUnderlying` walks an arbitrary-depth
nested `@JvmInline value class` chain to its root primitive/`String` underlying (via
`generateSequence`), erasing everywhere instead of refusing at one level — proven on a real JVM for both
a two-level chain (`Outer(Inner(Int))`) and a three-level chain (`Outer2(Outer(Inner(Int)))`). An
interface-implementing intermediate level anywhere in the chain correctly stays refused
(`nestedValueClassChainHasInterfaceLevel`, reusing the per-level `valueClassHasExtraSupertype` check).

**(b) Generic-position representability, real derived jar (62-04, flipped by 62-06).**
`List<UserId>` — the literal ROADMAP-named generic-position shape — flipped from a located `FUTURE-05`
refusal to genuinely SHIPPED: a new `idsOf(): List<UserId>` Kotlin-side factory drives the real
`DerivedJarAssembler` production pipeline; a real Scala consumer calls `idCount`/`idsOf`, reads the real
element count, and reads a real element's own `.raw` value back — executes correctly (`"2:10"`) on a
real JVM, both Scala legs.

**(c) Nullable and `Any`-typed positions, both directions, real JVM (62-06).** `maybe`/`show` (nullable
`Meters?`, primitive underlying) executes correctly for BOTH the null and non-null case
(`"Meters(v=5.0)|null"`); a top-level `val anyBox: Any = Meters(3.0)` is read back from Scala, cast, and
its real `.v` reads `3.0` — a real boxed instance round-trips, not a raw underlying and not a
`ClassCastException`.

**(d) Non-primitive underlying, real JVM (62-04/62-06).** `tableStakesValueClassUnderlying`'s allowlist
was generalized from a fixed primitive/`String` set to any representable underlying — a
`String`-underlying value class (`Name`) erases identically to a primitive-underlying one; 62-06
additionally discovered and fixed a real gap where a NULLABLE reference-underlying value class was
incorrectly boxed instead of erasing transparently (see `## New findings` below).

**(e) This gate's own re-run** (per-class JUnit XML, `evidence/62-07-blanket-gate.txt`):

```
ValueClassAcceptanceTest:        17/0/0/0, both legs (includes the nested two/three-level fixtures,
                                  MAYBE_SHOW_FIXTURE, ANY_VC_FIXTURE)
ValueClassConsumerProofTest:      8/0/0/0, both legs (includes the flipped List<UserId> idCount/idsOf case)
ValueClassMappingTest:           16/0/0/0, both legs
```

**(f) Zero golden-byte movement.** `evidence/62-07-frozen-boundary.txt`: the existing VALCLASS-01/02
table-stakes fixtures (`stretch`/`raw`, `greet`/`label`) are unchanged, still green; the Arrow
value-class refusal-count baseline stays `106` (62-04-SUMMARY), unchanged by this gate's own re-run of
`ArrowEitherAcceptanceTest` (7/7 both legs).

Per this objective's own verdict rule ("PASS only if 62-02's nested-direct-position fixture AND 62-06's
`List<UserId>`/nullable/`Any` fixtures are all green on both legs"): all conditions are met.

### Verdict: PASS

---

## SC3 — kotlin.Result

**ROADMAP criterion (verbatim):**

> `kotlin.Result<T>` works as a value-class parameter/return position, with a dedicated `suspend fun
> f(): Result<T>` fixture proving it does not collide with v1.7's `Continuation`/`T |
> COROUTINE_SUSPENDED` union-return convention.

**Not attempted in this phase, by explicit, disclosed design (see `## Sizing decision` below).**
`kotlin.Result` keeps its own dedicated `dottedName`-checked refuse branch in
`Scala3TypeMapping.unrepresentableConstruct` (unchanged since before this phase — 62-04-SUMMARY's own
key-decision explicitly preserves it: "`kotlin.Result` keeps its own dottedName-checked branch,
evaluated BEFORE the narrowed `isValueClass` branch"). Zero `kettle-runtime` change occurred anywhere in
this phase (`evidence/62-07-frozen-boundary.txt`: `git diff --stat "$BASE"..HEAD --
kettle-runtime/src/main` is empty) — the dedicated `Continuation` variant `62-RESEARCH.md` root-caused as
the real fix shape for `VALCLASS-05`'s own CPS-collision hazard was never built.

Per this objective's own verdict rule: this is explicitly NOT `PASS` — this phase's own sizing decision
defers it, and a `FAIL` would misleadingly imply an attempted-and-broken fix, which this is not.

### Verdict: DEFERRED — see Sizing decision; owned by newly-inserted Phase 62.2

---

## SC4 — zero golden-byte movement

**ROADMAP criterion (verbatim):**

> Zero golden-byte movement on the existing VALCLASS-01/02 table-stakes fixtures.

**(a) Every plan's own frozen-boundary/golden-movement evidence.** 62-02-SUMMARY: "Zero golden-byte
movement: every existing single-level value-class fixture in `ValueClassAcceptanceTest.kt`... is
unchanged and still green." 62-04-SUMMARY: "the Arrow value-class refusal-count baseline (still `106`,
zero golden-byte movement)." 62-05-SUMMARY: "zero golden-byte movement on any of them" (every
pre-existing CASE_CLASS/ENUM/DEFAULT_FORWARD/OPERATOR_ALIAS/CTOR_DEFAULT_FORWARD fixture). 62-06-SUMMARY:
"Zero golden-byte movement on every pre-existing VALCLASS-01/02 table-stakes fixture and 62-02's
nested-direct-position fixture."

**(b) This gate's own confirmation, at the phase's own final HEAD, not merely cited.**
`evidence/62-07-blanket-gate.txt`: `Scala3TreePicklerTest` 65/65, `InnerClassMappingTest` 7/7,
`ArrowEitherAcceptanceTest` 7/7, `Http4kConsumerProofTest` 13/13 — all four golden/differential guard
classes zero failures, both legs.
`evidence/62-07-frozen-boundary.txt`: `git diff --stat "$BASE"..HEAD -- '*/src/test/resources'
'*golden*' ':!.planning'` is empty — zero test-resource/golden-byte movement across the WHOLE phase, not
just per-plan self-reports.

### Verdict: PASS

---

## Sizing decision

Restated from committed evidence (`62-RESEARCH.md`), not from memory. `62-RESEARCH.md`'s own "Size and
Risk Assessment" section, quoted verbatim (lines 777-798):

> This is LARGER than Phase 60's own class-level F-bounded pickler work, and very likely too large for
> one phase at this project's established rigor. ... Phase 62's real value-class-derivation work
> requires, by count, at least SIX independently-real, individually-measured-this-session new
> sub-capabilities: (1) extraction-time derivation of a genuine ABI-matching `KClassDecl` for a value
> class (currently wholly absent), (2) return/`Any`/nullable-position boxing in the mapper, (3)
> generic-type-argument-position boxing (narrowing `unrepresentableConstruct`), (4) a NEW
> `RuntimeBackingKind`-shaped post-compile bridge-method-patching mechanism for static-only members
> (needed for `Duration`'s OWN arithmetic operators, not just its named `compareTo`), (5) a
> `CaseClassRuntimeBacking`-shaped companion-construction-factory mechanism, and — architecturally
> separate — (6) a new `kettle-runtime` `Continuation` variant for `kotlin.Result`'s own CPS collision.
> ... If wave budget cannot absorb all six at full rigor, this document's own explicit recommendation
> ... is to ship representability-without-member-bridging first (sub-capabilities 1-3 and 5, which alone
> satisfy `List<UserId>`/nullable/`Any`/`Duration.compareTo` dispatch) and name sub-capability 4
> (static-only-member bridging) as an explicit, honestly-disclosed residual for a follow-on phase — never
> silently declare VALCLASS-04 "done" against a `Duration` that can compare but not add, matching this
> milestone's own repeatedly-cited Pitfall 6 lesson.

**What this phase delivered (plans 62-01..62-06): sub-capabilities 1, 2, 3, and 5**, plus the cheap
nested-at-direct-position win (62-02, an extension of the pre-existing erase-and-mangled-scan mechanism,
not counted among the six):
1. Extraction: `IrModuleExtractor`/`MetadataClassExtractor` both extract a genuine, ABI-aware `KClassDecl`
   for a value class on both front-ends (62-03).
2. Return/`Any`/nullable-position boxing via a real derived `Scala3ClassDef` (62-04, extended by 62-06's
   nullable-reference-underlying fix).
3. Generic-type-argument-position boxing — `unrepresentableConstruct`/`unrepresentableReason` narrowed to
   refuse only `kotlin.Result`, a value class's own type parameter(s), or a nested interface-implementing
   chain (62-04).
5. Companion-factory construction — `RuntimeBackingKind.VALUE_CLASS` augments the companion module with a
   real `apply` forwarding to `box-impl`, gated on constructor visibility (62-05).

Interface dispatch (SC1) required ZERO new mechanism beyond sub-capability 1 — it rides the
already-shipped `classParentApply` path for free, exactly as `62-RESEARCH.md` predicted.

**Deliberately NOT delivered, each an honestly-disclosed residual, per Pitfall 4/6/8's own discipline:**

- **Sub-capability 4 (static-only-member bridging)** — Duration's own arithmetic operators (`plus`,
  `times`, etc.) — refused per-member via the new `VALUE_CLASS_MEMBER_BRIDGE`/`VALCLASS-07` diagnostic
  (`UnsupportedFeature.kt`, committed `b8c91389`, 62-04). Tracked as the new requirement `VALCLASS-07`
  (Task 3), owned by newly-inserted **Phase 62.1**. This is exactly Pitfall 4/6's own named hazard ("a
  partial VALCLASS-03/04 fix that only covers the ROADMAP-named `kotlin.time.Duration` example") —
  avoided by disclosing the residual explicitly rather than silently declaring VALCLASS-04 "done" against
  a `Duration` that can compare but not add.
- **Sub-capability 6 (`kotlin.Result`/VALCLASS-05)** — Pitfall 8's own named hazard (`kotlin.Result` is
  compiler magic, not an ordinary value class; its real usage surface collides with v1.7's
  suspend-facade ABI). A separate, architecturally distinct `kettle-runtime` engineering problem,
  depending on THIS phase's own derivation capability (sub-capabilities 1-3) existing first. Tracked as
  the newly-inserted **Phase 62.2**, re-pointing `VALCLASS-05`'s own traceability row (Task 3).

Both deferrals are inserted as new follow-on phases (62.1, 62.2), mirroring the Phase 34.1 precedent, not
silently left as an unrouted gap — per Pitfall 6's own repeated lesson against exactly this failure mode.

---

## Structurally open

Every still-refused/still-disclosed shape, named explicitly rather than silently dropped:

1. **A value class declaring its own type parameter(s) — still refused.** `unrepresentableReason`'s
   class-level refuse (`VALUE_CLASS`/`FUTURE-05`) fires whenever the reference itself, or any level of a
   nested chain, carries its own type arguments — the declared underlying is expressed in the class's OWN
   unsubstituted type parameter, not the caller's applied argument (62-04, found via a real crash
   compiling the full vendored Arrow library's `NonEmptyList<E>`/`NonEmptySet<E>`). Not addressed by this
   phase; no follow-on phase currently owns it (a smaller, contained residual, not folded into 62.1/62.2).
2. **A nested value-class chain with an interface-implementing intermediate level — still refused.**
   `nestedValueClassChainHasInterfaceLevel` correctly keeps this refused with `FUTURE-05` (62-02, narrowed
   further by 62-04) — a deliberate, permanent design boundary (a single-level interface-implementing
   value class at a DIRECT position still erases fine; only a NESTED chain with an interface level inside
   it stays refused), not a residual awaiting future work.
3. **`kotlin.Result` — entirely out of this phase's scope**, see `## Sizing decision` above. Owned by
   Phase 62.2.
4. **A value-class member with no real instance-dispatchable twin (`VALUE_CLASS_MEMBER_BRIDGE`) — still
   refused per-member.** Duration's own arithmetic operators (`plus`, `times`, ...) are the literal
   ROADMAP-named example. Owned by Phase 62.1 (new requirement `VALCLASS-07`).
5. **A `valueClassMangledHost` return-only-erasure bug — FIXED, disclosed for continuity.** 62-06 found
   and fixed a real, reproduced `NoSuchMethodError` for a return-only-erased function (`mint`/`slugify`)
   — `realHostNameMangled` now correctly tracks parameter-position-only mangling, separate from the
   broader flag the suspend/default-argument compounding refusals still conservatively use. Not open —
   included here for completeness per this gate's own instruction to surface every 62-0N SUMMARY's own
   New findings.
6. **A nullable value class over a reference-typed underlying wrongly boxed — FIXED, disclosed for
   continuity.** 62-06 found and fixed a real gap where a nullable `String`-underlying value class was
   refused/boxed instead of erasing transparently, matching real kotlinc's own measured behavior. Not
   open — included here for completeness.
7. **A spurious skip-list entry for `mint`/`render`/`twice` in the reachFixture-driven
   `DerivedJarAssembler` pipeline — deliberately NOT fixed, confirmed harmless.** 62-06 found (but did
   NOT fix) a redundant, spuriously-skipping `@JvmName`-alias entry caused by `KotlinToScala3Mapper`'s
   pre-existing `@JvmName`-alias synthesis ALSO firing for a value class's own incidental name-mangle
   (producing a second, bogus alias entry alongside the correct, primary forwarder). A direct,
   forced-invocation probe confirmed this is PURELY cosmetic skip-list noise — the PRIMARY, correctly-named
   forwarder entry resolves and executes correctly regardless (`render(mint(42L))` returns `"user-42"` on
   a real JVM), matching this codebase's own already-documented precedent for this exact class of noise
   (`CompanionFactoryAcceptanceTest`'s own comment on a structurally identical spurious-alias-walk issue).
   Left unfixed: a separate, pre-existing (present before this session), narrower issue touching a shared
   `@JvmName`-alias mechanism this phase's own scope does not own — fixing it would require distinguishing
   "a genuine `@JvmName` rename" from "an incidental value-class mangle" at the mapper level, real new
   engineering outside this phase's own declared must-haves. Named here explicitly, per the calling
   instructions, rather than silently omitted.

---

## Gate

```
KETTLE_GATE_KEEP_WORKTREES=1 ./scripts/blanket-gate.sh
```

Full detail in `evidence/62-07-blanket-gate.txt`. Summary: **one attempt, both legs, zero failures** —
`BUILD SUCCESSFUL` on both `lts` (Scala 3.3.8, 01:03:31) and `latest` (Scala 3.9.0, 01:06:29), 134/134
actionable tasks each, zero `FAILED` occurrences in either console log. No classification was needed —
this gate had no NEW failure, no pre-existing/environmental failure, and no foreign-commit failure to
disclose, unlike every one of Phases 57/58/59/60/61's own closing gates.

**All 11 SC-critical classes this plan's own action step names are green with ZERO failures/skips, on
BOTH legs** (`ValueClassIrProbeTest`, `ValueClassMappingTest`, `ValueClassAcceptanceTest`,
`ValueClassConsumerProofTest`, `ValueClassGroundTruthTest`, `ValueClassMetadataExtractionTest` (62-03's
new class), `ValueClassRuntimeBackingSpecTest` (62-05's new class), `Scala3TreePicklerTest`,
`InnerClassMappingTest`, `ArrowEitherAcceptanceTest`, `Http4kConsumerProofTest`) — 22/22 leg-class
combinations green, read from each leg's own real JUnit XML, not console-log line-counting.

**`git worktree list` before this task's first invocation:** only the main worktree — no stale
`.gate-worktrees/*` entries, no concurrent gate. **After** this task's own cleanup (`git worktree remove
--force` against both `.gate-worktrees/*` paths, once their JUnit XML was harvested): only the main
worktree remains, identical to the pre-run state.

### GATE-VERDICT: real, one attempt, both legs, zero failures, zero classification needed. Every one of
### the 11 SC-critical classes this plan names is green with zero failures/skips on both legs (22/22);
### worktree list restored to its pre-run state.

---

## Frozen boundary

Computed from `git log`/`git diff --stat` (`evidence/62-07-frozen-boundary.txt`), not asserted. `BASE`
(immediately before 62-01's first commit) = `3dac2a2b^` (`e1e538c4182ead0205ea6b411a3bdbca9c99403d`,
a Phase 61 commit — confirmed NOT a 62-0N commit). `GATE_HEAD` (the commit this gate's own two ephemeral
worktrees actually checked out and tested) = `373fa79b` (tip of 62-06, the last commit before this
closing plan's own Task 1).

**37 commits in the raw `BASE..GATE_HEAD` range, 16 are Phase 62's own** (62-01 through 62-06). **21 are
foreign**: 7 Phase 61 tail-end source commits (61-05/61-06, landing concurrently in this same shared
working tree throughout Phase 62's own execution window — the reverse of what 61-07's own gate evidence
already disclosed), 4 Phase 61 closing-plan commits (61-07), 8 Phase 64 commits (context through close,
executed out of numeric order per explicit prior authorization), and 2 unrelated CI-workflow fixes (a
bug-introducing commit `a460f0a6` — the SAME commit 61-GATE-EVIDENCE.md already disclosed as the source
of Phase 61's own one classified gate failure — and its own follow-up fix `9a83b084`, confirmed by this
gate's own zero-failure `ConsumerTransformCachingTest` result to have genuinely closed that bug).

**Production changes confined to exactly the files every 62-0N SUMMARY's own `key-files` section
names**: `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (62-02/62-04/62-06, plus
one foreign 61-05 line sharing this file, disaggregated in `evidence/62-07-frozen-boundary.txt`),
`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (62-04/62-05/62-06),
`kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt` (62-03, plus one
foreign 61-05 commit sharing this file), `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/
MetadataClassExtractor.kt` (62-03, plus one foreign 61-05 commit sharing this file),
`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt` (62-03, plus one foreign
61-05 commit sharing this file), `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/
UnsupportedFeature.kt` (62-04, the new `VALUE_CLASS_MEMBER_BRIDGE`/`VALCLASS-07` diagnostic),
`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (62-05, two new marker fields),
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/{RuntimeBackingSpec,RuntimeBackingPass,
ValueClassRuntimeBacking}.kt` (62-05), `kettle-testkit/src/reachFixture/kotlin/kettle/reach/
InnerAndValue.kt` (62-06's disclosed reachFixture addition), plus every new/extended test file each
SUMMARY names. Zero golden/test-resource byte movement anywhere. Zero `kettle-runtime/src/main` touch —
confirming this phase's own sizing decision (VALCLASS-05 deferred) held in practice, not just on paper.
Zero `kettle-consumer/src/main` touch. Full detail, including per-file/per-commit disaggregation for
every file shared with a foreign 61-05 commit: `evidence/62-07-frozen-boundary.txt`.

**Zero `REQUIREMENTS.md`/`ROADMAP.md`/`STATE.md` edits by 62-01 through 62-06, or by this plan's own Task
1** — consistent with every plan's own stated instruction that only this closing plan's Task 3 performs
the bookkeeping.

---

## New findings

Aggregated from every 62-0N-SUMMARY's own "New findings"/"Deviations"/"Issues Encountered" sections:

1. **(62-04) Two real, previously-undiscovered production bugs, found via broader-than-plan-required
   verification, fixed within-phase (commit `3858994b`):** (a) `tableStakesValueClassUnderlying` erased a
   GENERIC value-class reference to its own unsubstituted underlying, crashing the entire real vendored
   Arrow library compile (`NonEmptyList<E>`/`NonEmptySet<E>`) — fixed with an `assume(ref.typeArguments.
   isEmpty())` guard, falling through to the existing class-level "declares its own type parameter(s)"
   refuse instead. (b) An extension-function receiver never attempted table-stakes erasure, boxing a
   now-representable value-class receiver instead of erasing it — a real "typechecks-from-Scala,
   throws-at-runtime" hazard — fixed by making the receiver attempt `tableStakesValueClassUnderlying`
   first, exactly mirroring value parameters/return types. Both are genuine, already-fixed bugs found and
   closed within this phase, not open issues.
2. **(62-06) Two more real production bugs, found via this plan's own required real-JVM verification,
   fixed within-phase (commit `8231a30a`):** (a) `valueClassMangledHost` incorrectly included RETURN-only
   value-class erasure, causing a genuine, reproduced `NoSuchMethodError` for `mint`/`slugify`-shaped
   functions — fixed via a new, separately-tracked `realHostNameMangled` local, parameter-position-only.
   (b) `tableStakesValueClassUnderlying` refused a nullable value class over a REFERENCE-typed underlying
   when real kotlinc erases it transparently — fixed by accepting a nullable `ref` and only falling
   through to boxed class-derivation for a PRIMITIVE-typed root underlying. Both are genuine,
   already-fixed bugs, not open issues; see `## Structurally open` #5/#6 above.
3. **(62-06) One deliberately-NOT-fixed cosmetic issue, confirmed harmless via a forced-invocation
   probe:** a spurious skip-list entry for `mint`/`render`/`twice` in the reachFixture, caused by an
   unrelated pre-existing `@JvmName`-alias mechanism also firing for a value-class mangle. See
   `## Structurally open` #7 above for the full disclosure.
4. **(62-01) A genuinely surprising ground-truth finding**: a value class's real `box-impl` static
   factory is uniformly JVM-public even for a `private`-constructor value class — the JVM itself does not
   enforce the construction-refuse boundary; only Kettle's own IR/metadata-level visibility check can.
   This became 62-05's own load-bearing design fact.
5. **(This gate) One harmless script-internal warning**, identical on both legs, unrelated to any test
   outcome: `./scripts/blanket-gate.sh: child setpgid (79377 to 79377): Operation not permitted` — does
   not affect either leg's `BUILD SUCCESSFUL` result.

No other divergence from `62-CONTEXT.md`/`62-RESEARCH.md` was found by this gate.

---

## What this phase did NOT do

- No static-only-member bridging (Duration's own arithmetic operators) — refused per-member via
  `VALUE_CLASS_MEMBER_BRIDGE`/`VALCLASS-07`, owned by newly-inserted Phase 62.1.
- No `kotlin.Result` derivation or dedicated `kettle-runtime` `Continuation` variant — `kotlin.Result`
  keeps its own unchanged, pre-existing refuse branch; owned by newly-inserted Phase 62.2.
- No `kettle-runtime` change of any kind (`git diff --stat "$BASE"..HEAD -- kettle-runtime/src/main` is
  empty) — this phase's own sizing decision explicitly excludes it.
- No `kettle-consumer/src/main` change — entirely mapper/model/front-end/tasty-emitter scoped.
- No fix for a value class declaring its own type parameter(s) — stays refused, a smaller residual not
  folded into 62.1/62.2 (see `## Structurally open` #1).
- No fix for the pre-existing `@JvmName`-alias/value-class-mangle cosmetic skip-list noise (`##
  Structurally open` #7) — confirmed harmless, out of this phase's own declared scope.

---

## Bookkeeping call

`.planning/REQUIREMENTS.md`'s VALCLASS-03, VALCLASS-04, and VALCLASS-05 entries, quoted verbatim:

> **VALCLASS-03**: A value class in generic/nullable/`Any` position, with a non-primitive underlying
> type, or nested inside another value class, is supported rather than refused with a located diagnostic.

> **VALCLASS-04**: A value class implementing an interface (e.g. `Comparable<T>`, matching real
> `kotlin.time.Duration`) works correctly end-to-end on a real JVM.

> **VALCLASS-05**: `kotlin.Result` is supported as a value-class parameter/return position, including
> its interaction with v1.7's suspend-facade ABI (`Continuation[T]`/`Future.fromSuspend`).

**VALCLASS-03: `TICK`.** SC2 is PASS (measured above, real evidence, both legs, this gate's own re-run).
Generic/nullable/`Any` position and non-primitive underlying all derive and execute correctly; nested
position is covered both for the cheap direct-erasure case (62-02) and, where the outer class itself
becomes a real derived class (62-04), through the same class-derivation path. Two residuals disclosed,
not silently dropped: a value class declaring its own type parameter(s), and a nested chain with an
interface-implementing intermediate level, both stay refused (`## Structurally open` #1/#2).

**VALCLASS-04: `TICK`.** SC1 is PASS (measured above). The requirement's own literal wording ("implementing
an interface... works correctly") is satisfied by interface dispatch alone, proven both for the real
stdlib `Duration` and a Kettle-derived interface-implementing value class, real JVM, both legs. Duration's
own arithmetic operators (static-only members with no dispatchable twin) are explicitly a SEPARATE
capability — `VALCLASS-07`, newly added — not implied by VALCLASS-04's own text; construction via the
companion `apply` factory (62-05) is also proven, both underlying kinds, real JVM.

**VALCLASS-05: `LEAVE PENDING`.** SC3 is explicitly `DEFERRED`, not `PASS` — this phase's own sizing
decision defers it in full, with zero `kettle-runtime` change anywhere in the phase. Re-pointed to the
newly-inserted **Phase 62.2** (Task 3's own traceability-row edit).

Phase 62 itself is `CLOSED` once all seven plans' evidence (62-01..62-07) is committed and gated,
regardless of individual ticks — mirroring Phase 60/61's own "phase closed regardless of tick"
convention. SC3's own `DEFERRED` verdict does not block this phase's closure; it is precisely why Phase
62.2 exists.

```
SC1-VERDICT: PASS
SC2-VERDICT: PASS
SC3-VERDICT: DEFERRED (owned by newly-inserted Phase 62.2, per this phase's own sizing decision)
SC4-VERDICT: PASS
PHASE-62-CALL: CLOSED (SC1/SC2/SC4 PASS, SC3 DEFERRED by explicit sizing decision, not silently dropped)
VALCLASS-03-CALL: TICK
VALCLASS-04-CALL: TICK (VALCLASS-07 named as the separate, non-implied static-only-member-bridging
  capability)
VALCLASS-05-CALL: LEAVE PENDING, re-point to newly-inserted Phase 62.2
NEW-REQUIREMENT: VALCLASS-07 (static-only-member bridging), owned by newly-inserted Phase 62.1 — the ID
  is already reserved at the code level (`UnsupportedFeature.kt`'s `VALUE_CLASS_MEMBER_BRIDGE`, committed
  `b8c91389`, 62-04) for this EXACT concern; formalizing it as a `REQUIREMENTS.md` entry now is not a
  fresh mint colliding with anything, it is the first time this already-shipped diagnostic's own concern
  gets a traceability row. (Contrast with Phase 61's own `VALCLASS-08`: that mint was for a DIFFERENT,
  unrelated concern that could not reuse `VALCLASS-07` without colliding with this exact reservation.)
```

---
*Phase: 62-value-class-deep-cut*
*Gate measured: 2026-09-29*
