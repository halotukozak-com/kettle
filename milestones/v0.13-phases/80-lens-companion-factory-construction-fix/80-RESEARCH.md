# Phase 80: Lens Companion-Factory Construction Fix — Research

**Researched:** 2026-10-11
**Domain:** JVM bytecode emission (ASM-based module-facade `<init>` synthesis), Kettle's `kettle-tasty-emitter`
— specifically `ModuleFacadeRuntimeBacking.kt`'s `resolveSuperInit`/`getterSourcedSuperInit` tier and
`ClassFileEditor.kt`'s `moduleClass`/`SuperCtorArg` mechanism (the exact same file pair Phase 40.1 touched for
`QUERYFACADE-01`).
**Confidence:** HIGH on root-cause identification and the SAME-vs-DIFFERENT question this phase's own SC2
demands (both answered by direct, real measurement — `javap` against the real, unmodified
`org.http4k:http4k-core:6.58.0.0` jar, plus a full read of the current, already-shipped
`ModuleFacadeRuntimeBacking.kt`/`ClassFileEditor.kt` source). MEDIUM on the concrete fix mechanism (two
candidate directions identified, with real tradeoffs, but neither has been prototyped against a real ASM
build+JVM-execute cycle yet — that validation belongs to the planning/execution phase, not this research).

## Summary

`org.http4k.lens.Path.of(...)`'s `NoSuchMethodError` is **the same companion-backing-family mechanism as
`QUERYFACADE-01`** (Phase 40.1) — `ModuleFacadeRuntimeBacking.resolveSuperInit`'s own documented, already-safe
decline path — but it is a **genuinely NEW case within that mechanism**, not a case the 40.1 fix already
covers. This is confirmed by direct measurement, not assumed:

- `org.http4k.lens.Path` is a plain `object Path : BiDiPathLensSpec<String>()`, structurally the same shape as
  `object Query : BiDiLensSpec<Request, String>()` that QUERYFACADE-01 fixed.
- `BiDiPathLensSpec`'s real (only) constructor is `public BiDiPathLensSpec(ParamMeta, LensGet, LensSet)` — 3
  args, no plain `()V` or `DefaultConstructorMarker` overload, exactly the same "neither of the first two
  tiers matches" shape that routes into 40.1's own getter-sourced third tier.
- For TWO of those three parameter types (`ParamMeta`, `LensGet`), `Path`'s real superclass chain
  (`Path -> BiDiPathLensSpec -> PathLensSpec`) exposes exactly one accessible zero-arg getter each
  (`getParamMeta()` protected, `getGet$org_http4k_http4k_core()` public, both inherited from `PathLensSpec`) —
  unambiguously satisfiable, same as Query's case.
- For the THIRD parameter type (`LensSet`), **`javap -p` on the real jar confirms zero accessible candidates
  exist anywhere in that chain**: `BiDiPathLensSpec`'s private `set: LensSet` field has no public/protected
  getter AND no `access$getSet$p`-style static bridge — unlike `BiDiLensSpec` (`Query`'s parent), which DOES
  have exactly that bridge (40.1-RESEARCH.md's own Architecture Patterns table cites it directly). This is a
  real, measured difference in what kotlinc happened to compile for these two classes, not a difference Kettle
  introduced.
- Tracing this through the CURRENT (already-shipped, post-40.1) `getterSourcedSuperInit` source confirms it
  returns `null` (decline) the moment it reaches the `LensSet` parameter — `pool.singleOrNull { it
  .returnDescriptor == paramDescriptor }` finds zero candidates — which means `resolveSuperInit` still falls
  back to `java.lang.Object` for `Path$` **today, after 40.1 shipped**. `Path$`'s real `super_class` is very
  likely still `java.lang.Object`, exactly reproducing Query's PRE-fix defect shape — this was not re-measured
  with a live derive+JVM run in this research pass (see Open Questions #1 for why, and what to do first in
  planning), but every static source-code fact needed to predict it was read directly, not guessed.
- The reason this manifests as `NoSuchMethodError` (Path) rather than `VerifyError` (Query) is a difference in
  CALL SHAPE, not a difference in root cause: Query's failure came from PASSING `Query$` as an argument to an
  external function (`LensSpecKt.string(Query)`) whose parameter type statically requires `BiDiLensSpec` —
  a JVM verifier assignability check. Path's failure comes from directly INVOKING an INHERITED member
  (`Path.of(...)`) on `Path$` itself — dotc compiles this as ordinary virtual dispatch resolved from the
  `.tasty`-declared class hierarchy (which correctly says `Path extends BiDiPathLensSpec`), but the REAL
  bytecode hierarchy (still `Object`, per the decline above) genuinely has no `of` method anywhere in its
  ancestry, so the JVM's method-resolution at link time throws `NoSuchMethodError` rather than failing at
  verification. **This also explains why `37-04`/`40.1-GATE-EVIDENCE.md`'s own "Path.of(...) already
  independently reachable" claim was always wrong once measured at real execution** (Phase 41's own Arm C
  spike, 2026-09-16/17) — it was COMPILE-only, because dotc only ever checks the `.tasty` signature, never the
  real bytecode shape, at compile time.
- A narrower-still finding worth carrying into planning: `http4k-core` only has TWO `BiDi*LensSpec` subclasses
  at all — `BiDiLensSpec` (shared by `Query`, and very likely `Header`/`Cookie`/`FormField`/`Status`, which all
  construct via the SAME shared class, not their own) and `BiDiPathLensSpec` (used ONLY by `Path`, which has
  its own, narrower hierarchy because path-segment lenses bind directly into `Request`'s URI template rather
  than a generic header/query/cookie `Map`). This means QUERYFACADE-01's fix most likely ALREADY also silently
  fixed `Header`/`Cookie`/`FormField`/`Status` construction (they share `Query`'s exact mechanism) — `Path` is
  uniquely exposed because it is the ONE lens type on a structurally different superclass whose private `set`
  field kotlinc happened to compile without an accessible bridge. This is a useful scoping fact (Path is not a
  harbinger of a wider still-broken Lens family) but was not independently re-measured for
  Header/Cookie/FormField/Status in this research pass — flagged as Open Question #3.

**Primary recommendation:** Treat this as a genuine extension of the SAME `getterSourcedSuperInit` mechanism,
not a parallel new one — add a FOURTH resolution path, tried only when the existing getter/static-accessor
candidate pool has zero matches for a given constructor parameter, that sources the real value via a
synthetic accessor Kettle itself adds (not one kotlinc happened to compile). Two concrete ways to add that
accessor are viable (see Architecture Patterns); this research recommends the self-contained, reflection-based
`Field`-read emitted directly inside `Path$`'s own `<init>` (no change to any OTHER class's bytecode needed)
as the lower-architectural-risk starting point, with the cross-class "augment `BiDiPathLensSpec.class` with a
new synthetic bridge method" alternative flagged as a plausible but more invasive fallback if the planner's
own implementation-time spike finds the reflection path has a real blocker (see Open Question #2).

## User Constraints

No `CONTEXT.md` exists for this phase (`has_context: false` from `init phase-op`; the phase has not been run
through `/gsd:discuss-phase`). There are no locked decisions, discretion areas, or deferred ideas to carry
forward from a discussion pass. `ROADMAP.md`'s own Phase 80 section (quoted in full below) is the only
user-facing scoping document, and is treated as authoritative scope, not as a starting hypothesis to second-
guess:

> **Goal**: `org.http4k.lens.Path.of(...)`'s companion-factory construction resolves against its real derived
> classfile backing instead of throwing `NoSuchMethodError`, closing the one still-open Lens-API construction
> gap v0.6 Phase 41 found and left honestly Pending.
> **Depends on**: Nothing (first phase of the milestone; independently diagnosed, confirmed no shared root
> cause with Phase 81/82)
> **Requirements**: PATHOF-01
> **Success Criteria**:
> 1. A real Scala 3 consumer constructs `org.http4k.lens.Path.of(...)` against the real derived http4k jar and
>    it succeeds at real JVM execution — no `NoSuchMethodError`.
> 2. The root cause is confirmed by real measurement rather than assumed — specifically whether this is
>    genuinely the same companion-backing-family defect as `QUERYFACADE-01` (Phase 40.1) or a distinct cause —
>    and the finding is documented either way, not silently assumed.
> 3. A permanent regression test reproduces the original `NoSuchMethodError` (RED before the fix) and proves
>    it fixed (GREEN after), on both Scala 3 matrix legs.
> 4. `examples/consumer-showcase`'s own disclosed PARTIAL for the Lens API (v0.6 Phase 41's `EXAMPLE-02`) is
>    revisited: if this fix closes the construction half of that gap, the showcase/README reflect it; if a
>    separate permanent boundary remains, that is stated plainly, not silently dropped.

**This research's own answer to SC2** (stated here so planning does not need to re-derive it): same mechanism,
new case — see Summary above. SC2's "documented either way" instruction is satisfied by this document, but the
planner's own gate evidence should restate it with fresh, live measurement (a real derive + `javap`/ASM read
of `Path$`'s current `super_class`), not merely cite this research, since this research's prediction (`Path$`
is still `java.lang.Object` today) was derived from static source reading, not a live run.

No `Deferred Ideas`/`Claude's Discretion` sections apply (no CONTEXT.md). Everything in ROADMAP's Phase 80
section above is in scope; everything assigned to Phase 81/82 (JSON any-candidate-completion, Arrow
package-facade overload matching) is explicitly out of scope per ROADMAP's own "no shared root cause" framing,
confirmed independently true for this phase (Path's issue is purely a `resolveSuperInit`/`getterSourcedSuperInit`
decline, unrelated to either of those two mechanisms).

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| PATHOF-01 | `org.http4k.lens.Path.of(...)`'s companion-factory construction no longer throws `NoSuchMethodError` at real JVM execution. Same companion-backing-family defect as `QUERYFACADE-01` — confirmed, not assumed. | This document's Summary + Architecture Patterns sections give the exact measured constructor/getter shapes, the exact point in the already-shipped `getterSourcedSuperInit` code where it declines for `Path`, and two concrete candidate fourth-tier mechanisms; Common Pitfalls documents the regression risk against Query/Arrow's already-passing paths and the compile-vs-execution distinction that let this gap hide past two prior phases. |

## Standard Stack

No new libraries. This is pure internal-engine work inside `kettle-tasty-emitter`'s existing ASM-based
(`org.objectweb.asm`) bytecode emission layer — the identical module Phase 40.1 touched.

| Component | Version | Purpose |
|-----------|---------|---------|
| ASM (`org.objectweb.asm`) | already a `kettle-tasty-emitter` dependency | Reading real host `.class` bytes (`ClassReader`) and emitting/augmenting bytecode (`ClassWriter`/`MethodVisitor`) — `ClassFileEditor.moduleClass`/`augment` already provide the exact primitives this fix needs. |
| `org.http4k:http4k-core:6.58.0.0` | pinned, real, unmodified (Maven Central; already resolved via `kettle-testkit`'s `http4kProbe` Gradle configuration) | The acceptance target — `org.http4k.lens.Path`/`BiDiPathLensSpec`/`PathLensSpec`. Confirmed cached locally at `~/.gradle/caches/modules-2/files-2.1/org.http4k/http4k-core/6.58.0.0/d28cb98bd54ead126f8a8ffe7227e5ec2fd3bae9/http4k-core-6.58.0.0.jar`. |

## Architecture Patterns

### The exact decline point, read verbatim from the CURRENT (already-shipped) source

`ModuleFacadeRuntimeBacking.kt`'s `getterSourcedSuperInit` (the exact function 40.1 added) walks
`rootInternalName`'s superclass chain collecting two kinds of candidates per parameter-type:

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt:246-290
val pool = mutableListOf<SuperCtorArgCandidate>()
for (className in chainInternalNames) {
    // ... visits every method, collecting:
    //   - InstanceGetter: a real, accessible ("get"-prefixed, zero-arg, non-static, non-bridge) getter
    //   - StaticAccessor: a real `access$get<X>$p`-named PUBLIC STATIC bridge, Kotlin's own cross-file
    //     private-field access idiom
}
val args = mutableListOf<ClassFileEditor.SuperCtorArg>()
for (paramDescriptor in Type.getMethodType(ctorDescriptor).argumentTypes.map { it.descriptor }) {
    args += when (val match = pool.singleOrNull { it.returnDescriptor == paramDescriptor } ?: return null) {
        // ^ returns null (decline -> caller falls back to java.lang.Object) the moment ANY parameter
        //   has zero (or more than one) matching candidate in the pool.
```

For `Path`'s chain (`Path`, `BiDiPathLensSpec`, `PathLensSpec`), the pool contains exactly:
`InstanceGetter("getParamMeta", "Lorg/http4k/lens/ParamMeta;")` and
`InstanceGetter("getGet$org_http4k_http4k_core", "Lorg/http4k/lens/LensGet;")` — **zero** candidates with
`returnDescriptor == "Lorg/http4k/lens/LensSet;"`. `BiDiPathLensSpec`'s constructor needs a `LensSet` as its
third argument, so the `singleOrNull { ... } ?: return null` on that parameter fires, and the whole function
declines. This was traced by reading the live source, not run against a real derive in this pass — planning's
own first task should re-confirm this with a real derive + `ClassFileFacts.read`/`javap` on the resulting
`Path$.class`, exactly as 40.1-03 did for `Query$` (see Validation Architecture below).

### Real measured facts about `org.http4k.lens.Path`/`BiDiPathLensSpec`/`PathLensSpec` (via `javap -p` on the
real, unmodified jar — commands run during this research, outputs quoted exactly)

```
public final class org.http4k.lens.Path extends org.http4k.lens.BiDiPathLensSpec<java.lang.String> {
  public static final org.http4k.lens.Path INSTANCE;
  private org.http4k.lens.Path();                 // own ctor plain-private, irrelevant (Path is final)
  public final org.http4k.lens.PathLens<java.lang.String> fixed(java.lang.String);
  public final java.lang.String invoke(kotlin.jvm.functions.Function1<...>);
  // no `of` declared directly on Path -- it is purely INHERITED
}

public class org.http4k.lens.BiDiPathLensSpec<OUT> extends org.http4k.lens.PathLensSpec<OUT>
    implements kotlin.properties.ReadOnlyProperty<...> {
  private final org.http4k.lens.LensSet<org.http4k.core.Request, OUT> set;   // PRIVATE, NO getter, NO bridge
  public org.http4k.lens.BiDiPathLensSpec(ParamMeta, LensGet<? super String, ? extends OUT>,
      LensSet<Request, ? super OUT>);              // the ONE accessible args-taking ctor -- matches 40.1's
                                                     // candidateCtorDescriptors.singleOrNull() shape exactly
  public org.http4k.lens.BiDiPathLens<OUT> of(String, String, Map<String, ?>);   // generic-return `of`
  public org.http4k.lens.PathLens of(String, String, Map);                        // its erasure bridge
  // confirmed via `javap -v -p` constant-pool scan: NO `access$get...$p`-named method anywhere in this class
}

public class org.http4k.lens.PathLensSpec<OUT> {
  protected final org.http4k.lens.ParamMeta getParamMeta();                      // PROTECTED, inherited OK
  public final org.http4k.lens.LensGet<String, OUT> getGet$org_http4k_http4k_core();  // PUBLIC, inherited OK
  public org.http4k.lens.PathLens<OUT> of(String, String, Map<String, ?>);
  public static org.http4k.lens.PathLens of$default(PathLensSpec, String, String, Map, int, Object);
}
```

Contrast with `BiDiLensSpec` (Query's parent, confirmed via the SAME `javap -p` scan this research re-ran to
verify 40.1-RESEARCH.md's own table is still accurate against the current jar): it DOES declare
`public static final LensSet access$getSet$p(BiDiLensSpec)`, a cross-file private-field bridge
`BiDiPathLensSpec` simply never got from kotlinc. This is the entire, measured, one-line difference between
"Query's case, already fixed" and "Path's case, still declining."

### Two candidate fourth-tier mechanisms (neither prototyped yet — planning/execution decision)

**(A) Reflection-based private-field extraction, emitted directly inside `Path$`'s own `<init>` — no other
class's bytecode touched.** `Path$`'s `<init>` would, for the one parameter with zero getter/bridge
candidates, emit roughly: `GETSTATIC Path.INSTANCE`; load the `java.lang.Class` for `BiDiPathLensSpec`
(`LDC`); `INVOKEVIRTUAL Class.getDeclaredField("set")`; `INVOKEVIRTUAL Field.setAccessible(true)`;
`INVOKEVIRTUAL Field.get(Path.INSTANCE)`; checked-cast to `LensSet`; wrapped in a `try`/`catch` converting
`NoSuchFieldException`/`IllegalAccessException` into an unchecked rethrow (these can never actually fire at
runtime, since the field's existence and exact name were already confirmed during derivation — this is the
same "never fabricate, but these exceptions are provably unreachable" posture 40.1's own `singleOrNull`-based
decline uses elsewhere). This needs a NEW `ClassFileEditor.SuperCtorArg` variant (alongside the existing
`ConstNull`/`HostGetter`/`HostStaticAccessor`) plus a new `getterSourcedSuperInit` candidate kind
(`SuperCtorArgCandidate` already has room for a third case — `PrivateField`, keyed the same way by
`returnDescriptor`). Self-contained: only `Path$`'s own emitted bytecode changes, no existing `augment`/
cross-unit write capability is needed. **This is the recommended starting point** because it needs zero new
architectural capability beyond what `moduleClass`'s existing `<init>`-emission loop already does (append more
instructions before `INVOKESPECIAL`) — it is strictly an ADDITIVE fourth tier, matching 40.1's own
"never shadow, never regress the earlier tiers" precedent directly.

**(B) Augment `BiDiPathLensSpec.class` itself with a new, Kettle-synthesized, PUBLIC synthetic accessor for
its private `set` field — the SAME pattern kotlinc used for `BiDiLensSpec`'s own `access$getSet$p`, just
authored by Kettle instead of kotlinc.** `ClassFileEditor.augment` (already used by
`DefaultForwarderRuntimeBacking`/`OperatorAliasRuntimeBacking`/`CaseClassRuntimeBacking`/etc. — see Don't
Hand-Roll) already does exactly the right kind of "add a method/field to an existing real `.class`'s bytes,
leaving everything else untouched" operation. **However, every existing `augment` call site augments the
CURRENT unit's own `rootClassBytes`** (the class the current `Scala3SourceUnit` is deriving) — none augments a
DIFFERENT unit's class the way this would need to (`BiDiPathLensSpec` is `Path`'s SUPERCLASS, a separate
top-level class within the same `http4k-core` module, processed as its own, separate unit by
`RuntimeBackingPass`'s "alphabetical sidecar walk"). Making `BiDiPathLensSpec.class` available for a SECOND
unit's processing pass to mutate is new cross-unit-write plumbing this codebase has not needed before — real,
but more architecturally invasive than (A). Flagged as a fallback, not the primary recommendation, specifically
because of this un-exercised cross-unit-write requirement.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Reading a class's accessible members without visiting code | A new ASM visitor | The exact `ClassReader(...).accept(..., SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES)` idiom already used by `resolveSuperInit`/`getterSourcedSuperInit`/`readHostShape` in this same file | Byte-for-byte consistent with every existing accessibility/shape check in this file |
| Emitting extra `super(...)` argument-loading bytecode | A new bespoke `<init>` builder | `ClassFileEditor.moduleClass`'s existing `superInitArgs: List<SuperCtorArg>` loop (`ConstNull`/`HostGetter`/`HostStaticAccessor` cases) | Already proven correct for 3 shapes; a 4th `SuperCtorArg` variant is additive, not a parallel mechanism |
| Adding a method/field to an existing real `.class`'s bytes without disturbing the rest | A new from-scratch bytecode rewriter | `ClassFileEditor.augment` (if candidate (B) is chosen) | Already proven correct by 8+ existing call sites (`DefaultForwarderRuntimeBacking`, `OperatorAliasRuntimeBacking`, `CaseClassRuntimeBacking`, `EnumRuntimeBacking`, `ValueClassMemberBridgeRuntimeBacking`, `CtorDefaultForwarderRuntimeBacking`, `DirectBoxBridgeRuntimeBacking`, `PlainAccessorRuntimeBacking`, `ValueClassRuntimeBacking`) — silently no-ops on a name+descriptor already declared, so it is safe to call twice |
| Splitting a JVM method descriptor into parameter/return types | Manual string parsing | `Type.getMethodType(descriptor)`/`splitDescriptor` (already in this file) | ASM's own descriptor parser, already imported, already proven |

**Key insight:** exactly like 40.1's own finding, every piece of new LOW-level machinery this fix needs
(reading class shape, emitting `<init>` argument-loading bytecode, optionally augmenting an existing class)
already exists verbatim elsewhere in this same module. The new work is the COMPOSITION — a fourth candidate
kind in the getter-sourced tier's own candidate pool — not new bytecode-emission infrastructure from scratch.

## Common Pitfalls

### Pitfall 1: Assuming `QUERYFACADE-01`'s fix already covers `Path` because it is "the same mechanism"

**What goes wrong:** Concluding SC2 ("same companion-backing-family defect") means Path is ALREADY fixed, and
skipping straight to writing the regression test expecting it to pass.
**Why it happens:** "Same mechanism" and "same case, already fixed" sound identical but are not — 40.1's own
getter-sourced tier is intentionally conservative (decline rather than fabricate), and it declines for exactly
this constructor's third parameter. SC2 asks to confirm "same mechanism, not assumed" — it does NOT claim
"already fixed."
**How to avoid:** Re-run a real derive + `javap`/`ClassFileFacts.read` on `Path$.class` FIRST (Wave 0), before
writing any fix code, exactly mirroring 40.1-03's own Task 1 methodology. Expect (per this research's own
static-source-reading prediction) to confirm `super_class` is STILL `java.lang.Object`.
**Warning signs:** If that live measurement instead shows `super_class: org/http4k/lens/BiDiPathLensSpec`
already, the entire premise here is wrong and must be re-investigated from scratch — do not force this
research's prediction to be true if the live measurement disagrees.

### Pitfall 2: Fabricating a value for the `LensSet` parameter instead of sourcing the real one

**What goes wrong:** Passing `null`/a no-op lambda-backed `LensSet` for the one parameter with no natural
getter, reasoning "the facade's inherited `of(...)` machinery probably doesn't really need `set` for THIS
specific call shape."
**Why it happens:** It is tempting because `Path.of(...)`'s own observable behavior (building a path-extracting
`BiDiPathLens`) may not obviously exercise the INJECT/SET half of the lens in every test. But `BiDiPathLensSpec
.of(...)`'s real implementation constructs a `BiDiPathLens` whose own `set`/`inject` closures are built FROM
`this.set` (the private field) — a fabricated or `null` value would either NPE via Kotlin's own
`Intrinsics.checkNotNullParameter`-style null-check (exactly 40.1-RESEARCH.md's own Pitfall 3, same project,
same lesson) or silently produce a lens that compiles and extracts correctly but is BROKEN for `inject`/`set`
call paths nobody happened to test — a worse outcome than a loud `NoSuchMethodError`.
**How to avoid:** Only ever source `LensSet`'s real value via a genuine extraction mechanism (reflection
reading the real private field off the real singleton, or a newly-added real accessor) — never a placeholder.
This project's own "never emit bytecode that lies" discipline (40.1-RESEARCH.md Pitfall 3) applies identically
here.

### Pitfall 3: Regressing Query's (and by extension Header/Cookie/FormField/Status's) already-passing
getter-sourced path, or Arrow's marker-ctor path

**What goes wrong:** Inserting the new fourth tier with the wrong precedence, so it fires BEFORE the existing
`InstanceGetter`/`StaticAccessor` candidates are tried, accidentally preferring a reflection-based read even
when a real accessible getter already exists.
**Why it happens:** Both paths key off the same `pool.singleOrNull { ... }` lookup per parameter.
**How to avoid:** The new candidate kind must be tried PER-PARAMETER only as a last resort — i.e. the search
order must stay: real getter > real `access$...$p` bridge > [NEW: synthetic/reflective extraction] — and
critically, this must be evaluated independently per PARAMETER, not per constructor, since `Path`'s own
constructor needs the new tier for `LensSet` ONLY, while `ParamMeta`/`LensGet` must keep resolving via the
existing, already-proven `InstanceGetter` path.
**Warning signs / regression tests to re-run untouched:** `ArrowConsumerProofTest.kt`'s `"Option
lookupGreeting matches Some and the real Arrow None"` (marker-ctor path) and `Http4kConsumerProofTest.kt`'s
`"the derived http4k Query facade really extends BiDiLensSpec and executes on a real JVM"` (getter-sourced
path) — both MUST stay green, unchanged, exactly as 40.1's own Pitfall 2 named for its own predecessor tier.

### Pitfall 4: Conflating this phase's scope with `Body.auto()`/`json(WsMessage$Companion)`

**What goes wrong:** Trying to also fix `Body.auto()` (permanently out of scope — a Kotlin `reified`
language boundary, `FUTURE-01`) or `Jackson.json(...)`'s any-candidate-completion crash (Phase 81's own
`JSONCOMPLETION-01`, an unrelated mechanism) as part of closing out SC4's showcase-revisit instruction.
**Why it happens:** All three are named together in the same `41-GATE-EVIDENCE.md`/README "SC5 — Lens API,
measured PARTIAL, split three ways" narrative, so they read as one bundle.
**How to avoid:** SC4 only asks to revisit the Lens API's OWN disclosed PARTIAL — update the README/showcase
text once `Path.of(...)`'s construction is fixed, and state plainly that `Body.auto()` remains a separate,
permanent, out-of-scope boundary (unchanged by this phase) if the showcase text still mentions it in the same
breath. Do not attempt to also use `Path` as an object-level `val` in `EventApi` unless the fix is proven
GREEN at rung-3 real-JVM execution first — `examples/consumer-showcase`'s own prior note ("`EventApi`
deliberately does NOT construct a `Path` lens as an object-level `val`... that would crash its own class
initializer on first use") is the exact reason a half-fixed facade is worse than the current honest
route-around.

## Code Examples

### Verified: real, measured `NoSuchMethodError` this phase closes (Phase 41's own Arm C spike,
`41-SPIKE.md`, `evidence/41-01-spike-c-lens-read.txt`)

```scala
object PathReadSpike {
  private val idLens =
    org.http4k.lens.Path.of("id", "", java.util.Collections.emptyMap())
  ...
}
```
```
ARM C execution of PathReadSpike.pathCompilesOnly -> THREW: java.lang.NoSuchMethodError:
  'org.http4k.lens.BiDiPathLens org.http4k.lens.Path$.of(java.lang.String, java.lang.String, java.util.Map)'
```

### Verified: the already-shipped, directly analogous `QUERYFACADE-01` fix shape (`40.1-GATE-EVIDENCE.md`),
the exact pattern this phase's own fourth tier must slot alongside without disturbing

```
derived facade class: org/http4k/lens/Query$
measured superName (post-fix): org/http4k/lens/BiDiLensSpec
...
SUCCEEDED: query    # lens.meta.location, genuinely copied from the real Query.INSTANCE, never fabricated
```

### Verified: the exact current `getterSourcedSuperInit` decline shape (this research's own trace, quoted
earlier in Architecture Patterns), and the exact `SuperCtorArg` sealed interface a fourth variant would extend

```kotlin
// kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt:223-247
sealed interface SuperCtorArg {
    val descriptor: String
    data class ConstNull(override val descriptor: String) : SuperCtorArg
    data class HostGetter(val hostInternalName: String, val getterName: String, override val descriptor: String) : SuperCtorArg
    data class HostStaticAccessor(val hostInternalName: String, val ownerInternalName: String, val accessorName: String, val paramInternalName: String, override val descriptor: String) : SuperCtorArg
    // a 4th variant (e.g. ReflectivePrivateField) would live here, alongside the existing three
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|--------------|--------|
| `resolveSuperInit` recognizes 2 ctor shapes (`()V`, marker) | `getterSourcedSuperInit` recognizes a 3rd shape: real multi-arg ctor fully satisfiable via accessible getters/`access$` bridges on the real host | Phase 40.1 (shipped) | Fixed `Query$`/`Header$`/`Cookie$`/`FormField$`/`Status$` (all share `BiDiLensSpec`); did NOT and could not fix `Path$` (different superclass, one parameter with zero accessible-getter candidates) |
| (proposed) a 4th tier sourcing a value the real host never exposed an accessible getter/bridge for | — | This phase, if planned as recommended | Would close `Path$`'s own remaining decline case without reopening the "never fabricate" discipline |

No externally-facing API/library changed here — purely an internal engine evolution, matching 40.1's own
framing exactly.

## Open Questions

1. **Has anyone re-run a LIVE derive + bytecode read of `Path$.class` since 40.1 shipped (2026-09-16), to
   confirm `super_class` is still `java.lang.Object` today?**
   - What we know: every fact needed to PREDICT this (the real jar's exact bytecode shapes, the exact current
     `getterSourcedSuperInit` source) was read directly in this research pass. The prediction is HIGH
     confidence but is still a prediction, not a measurement of the actual derived artifact.
   - What's unclear: whether some OTHER code path (e.g. a different spec kind, or a later, as-yet-unread
     change to `RuntimeBackingSpec.allFor`) feeds `Path` through a different mechanism than the one traced
     here.
   - Recommendation: planning's own Wave 0 should open with exactly this live re-measurement (derive
     `http4k-core`, read `Path$.class`'s `super_class` via `ClassFileFacts`/`javap`), mirroring 40.1-03's own
     Task 1 — cheap, fast, and converts this research's HIGH-confidence prediction into a certain fact before
     any fix code is written. See Pitfall 1.

2. **Does the reflection-based extraction (candidate A) actually work cleanly inside a static `<init>`
   emitted via ASM — specifically, does `Field.get` on a private field declared in a DIFFERENT class succeed
   via plain `setAccessible(true)` with zero further JPMS/module-system friction, given these are classpath
   (unnamed-module) jars, not JPMS modules?**
   - What we know: `http4k-core` ships as an ordinary classpath jar (confirmed: it is resolved via Gradle's
     ordinary dependency resolution into `kettle-testkit`'s `http4kProbe` configuration, with no `module-info
     .class` present in any of the class listings read during this research) — classpath/unnamed-module
     reflection via `setAccessible(true)` has no JPMS strong-encapsulation barrier to cross in that case.
   - What's unclear: whether the exact ASM emission (loading a `Class` constant for `BiDiPathLensSpec`,
     calling `getDeclaredField`/`setAccessible`/`get`, checked-cast, wrapped in a try/catch that converts the
     two checked exceptions to something unchecked) has been built and executed even once in this codebase —
     it has not; this is new emission code, not a reuse of an existing proven idiom the way `HostGetter`/
     `HostStaticAccessor` were already proven patterns before 40.1 wrote them.
   - Recommendation: treat the FIRST real planning task as a small, isolated ASM+real-JVM spike proving this
     exact bytecode shape works end-to-end against a hand-built fixture class shaped like `BiDiPathLensSpec`
     (private field, no getter) — BEFORE wiring it into `getterSourcedSuperInit`/`moduleClass` — exactly
     matching this project's own "measurement before code" discipline (`kettle-research-assumption-validation`
     skill) and 40.1-01's own "RED-first, real-ASM, real-JVM tests for multi-arg super-init calls" plan shape.
     If this spike finds a real blocker, fall back to candidate (B) (augmenting `BiDiPathLensSpec.class`
     itself), which needs new cross-unit-write plumbing but no reflection.

3. **Do `Header`/`Cookie`/`FormField`/`Status` (the other, `BiDiLensSpec`-based lens object companions) need
   any re-verification, or are they safely already fixed by `QUERYFACADE-01`?**
   - What we know: `javap -p` on the real jar confirms ONLY `BiDiLensSpec` and `BiDiPathLensSpec` exist as
     `BiDi*LensSpec` classes — there is no separate `BiDiHeaderLensSpec`/`BiDiCookieLensSpec`/
     `BiDiFormFieldLensSpec`/`BiDiStatusLensSpec`. This strongly suggests those lens types construct via
     `object Header/Cookie/FormField/Status : BiDiLensSpec(...)` directly, the exact shape already fixed.
   - What's unclear: this research did not independently confirm each of those objects' own class file
     declares `BiDiLensSpec` as its literal Kotlin supertype (only inferred it from the absence of dedicated
     subclasses) — a quick `javap` check of `Header.class`/`Cookie.class`/etc.'s own `extends` clause would
     make this certain rather than inferred.
   - Recommendation: out of this phase's own frozen scope (ROADMAP names only `Path.of(...)`), but worth a
     cheap confirming check during planning's own Wave 0 live-derive pass (it's the same derived jar already
     being inspected for Question 1) — if any of them are ALSO still declining, that is new information for
     the milestone, not silently assumed away.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit Jupiter (`libs.junit.jupiter`), via Gradle `useJUnitPlatform()` — already wired repo-wide |
| Config file | `kettle-tasty-emitter/build.gradle.kts` / `kettle-testkit/build.gradle.kts` (module-local `dependencies`/`tasks.test` blocks); no separate JUnit config file |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ModuleFacadeRuntimeBackingTest" --tests "dev.kettle.emitter.ClassFileEditorTest"` |
| Full suite command | `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` (both modules, both Scala 3 matrix legs for `kettle-testkit` via `-Dkettle.scalaOracle.version=<3.9.0\|3.3.8>`, matching every prior Lens-fix phase's own convention) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| PATHOF-01 | Live re-measurement: the current (post-40.1) derived `Path$.class`'s real `super_class` — expected `java/lang/Object` BEFORE this phase's fix, confirming Open Question 1 | smoke / real-JVM diagnostic | A small throwaway probe inside `Http4kConsumerProofTest.kt` (or a new test), modeled on `40.1-03`'s own `ClassFileFacts.read(facadeBytes)` idiom against `d.jar`'s `org/http4k/lens/Path$.class` entry | ❌ Wave 0 — write this FIRST, before any fix code, per Pitfall 1 |
| PATHOF-01 | A new/extended `getterSourcedSuperInit` fourth tier resolves `BiDiPathLensSpec`'s real 3-arg ctor for `Path`, sourcing `LensSet` via the chosen mechanism (reflection or augmented accessor), producing a non-`Object` `SuperInit` | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ModuleFacadeRuntimeBackingTest"` | ❌ Wave 0 — needs a new test case in this file, following its own existing ASM-fixture-building style (mirroring 40.1-02's own `c63829f1` RED-first unit pins) |
| PATHOF-01 | `ClassFileEditor.moduleClass`/`SuperCtorArg` grows a 4th variant and emits real, correct bytecode for it (reflection-based field read, or delegating to an augmented accessor) | unit | `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ClassFileEditorTest"` | ❌ Wave 0 — needs a new test case, mirroring 40.1-01's own real-ASM, real-JVM multi-arg super-init test style |
| PATHOF-01 | Real, unmodified `org.http4k.lens.Path`'s derived `Path$.class` declares a real, non-`Object` `super_class` and `org.http4k.lens.Path.of("id", "", emptyMap()).meta.location == "id"` executes on a real JVM without `NoSuchMethodError`, both Scala 3 matrix legs — the RED-before/GREEN-after regression test ROADMAP SC3 names | smoke / real-JVM acceptance | `./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.consumer.Http4kConsumerProofTest"` (both matrix legs via `-Dkettle.scalaOracle.version=<3.9.0\|3.3.8>`) | ❌ Wave 0 — new test, modeled directly on `"the derived http4k Query facade really extends BiDiLensSpec and executes on a real JVM"` (line ~580 of `Http4kConsumerProofTest.kt`), asserting the real `"id"` location string (never a fabricated value — same anti-vacuity discipline) |
| PATHOF-01 (regression) | `QUERYFACADE-01`'s own already-passing path (`Query$` getter-sourced tier) and the Arrow `None`/`Option` marker-ctor path are both untouched by the new 4th tier | smoke / real-JVM regression | `./gradlew :kettle-testkit:test --tests "*Http4kConsumerProofTest*" --tests "*ArrowConsumerProofTest*"` | ✅ already exist (`"the derived http4k Query facade really extends BiDiLensSpec..."`, `"Option lookupGreeting matches Some and the real Arrow None"`) |
| PATHOF-01 (showcase) | `examples/consumer-showcase`'s README/`EventApi` reflect the fix (SC4) — either `Path` is safely usable as an object-level `val` now, or the text explains plainly why not | manual / docs | N/A (docs-only check, part of the closing plan) | Existing README section ("Path lens -- still blocked, a NEW engine gap") needs updating once SC1-3 are proven |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-tasty-emitter:test --tests "dev.kettle.emitter.ModuleFacadeRuntimeBackingTest" --tests "dev.kettle.emitter.ClassFileEditorTest"`
- **Per wave merge:** `./gradlew :kettle-tasty-emitter:test :kettle-testkit:test` (both Scala 3 matrix legs for `kettle-testkit`)
- **Phase gate:** Full suite green (both Scala 3 matrix legs, 3.9.0 default + 3.3.8 LTS floor) before `/gsd:verify-work`, matching every prior Lens-fix phase's (37, 38, 40, 40.1) own closing-plan discipline

### Wave 0 Gaps
- [ ] A live derive + `ClassFileFacts`/`javap` read of the CURRENT (post-40.1) `Path$.class`'s `super_class` —
      confirms or refutes this research's own HIGH-confidence prediction (`java.lang.Object`, unchanged by
      40.1) before any fix code is written. Cheapest, highest-value first step (Open Question 1, Pitfall 1).
- [ ] A small, isolated ASM+real-JVM spike proving the chosen fourth-tier mechanism (reflection-based private
      field read recommended; augmented-accessor fallback if that spike finds a blocker) works end-to-end
      against a hand-built fixture class shaped like `BiDiPathLensSpec` — BEFORE wiring it into
      `getterSourcedSuperInit`/`moduleClass` (Open Question 2).
- [ ] A new `ModuleFacadeRuntimeBackingTest.kt` case exercising the extended getter-sourced tier against a
      synthetic fixture mirroring `BiDiPathLensSpec`'s real shape (one parameter with zero getter/bridge
      candidates).
- [ ] A new `ClassFileEditorTest.kt` case exercising `moduleClass`'s 4th `SuperCtorArg` variant directly.
- [ ] A new `Http4kConsumerProofTest.kt` case, modeled on `"the derived http4k Query facade really extends
      BiDiLensSpec and executes on a real JVM"`, asserting `Path$`'s real `super_class` AND real-JVM
      execution of `Path.of("id", "", emptyMap()).meta.location == "id"`.
- No new test framework/config install needed — JUnit Jupiter is already fully wired in both
  `kettle-tasty-emitter` and `kettle-testkit`.

## Sources

### Primary (HIGH confidence)
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ModuleFacadeRuntimeBacking.kt` (read in
  full this research, lines 95-425) — the exact current, already-shipped `resolveSuperInit`/
  `getterSourcedSuperInit` logic Path's case declines in
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` (read in full this
  research, lines 47-340+) — the exact current `moduleClass`/`SuperCtorArg`/`augment`/`stripMethods` mechanisms
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt` (grepped this
  research) — confirms `parentInternalName`/`rootInternalName` plumbing for `MODULE_FACADE` specs is
  unchanged since 40.1
- Direct `javap -p -v` inspection (this research) of the real, unmodified
  `~/.gradle/caches/.../org.http4k/http4k-core/6.58.0.0/.../http4k-core-6.58.0.0.jar` —
  `org/http4k/lens/{Path,BiDiPathLensSpec,PathLensSpec,BiDiLensSpec}.class` — the exact real constructor/
  getter/bridge-accessor shapes and their measured ABSENCE for `BiDiPathLensSpec`'s `set` field
- `.planning/milestones/v0.6-phases/40.1-query-facade-supertype-fix/40.1-RESEARCH.md` and
  `40.1-GATE-EVIDENCE.md` (read in full) — `QUERYFACADE-01`'s own root cause, fix, and the exact pre-fix
  baseline this phase's symptom is contrasted against
- `.planning/milestones/v0.6-phases/41-milestone-acceptance-consumer-showcase-rewrite/41-SPIKE.md` (read in
  full) — Arm C's own real, measured `NoSuchMethodError` for `Path$.of(...)` at real JVM execution, and the
  explicit note that the prior "already independently reachable" claim was compile-only
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/Http4kConsumerProofTest.kt` (read lines 450-630)
  — the exact existing Rung-C/QUERYFACADE-01 tests this phase's own new regression test should mirror
- `examples/consumer-showcase/README.md` (grepped and read relevant sections) — the exact disclosed PARTIAL
  text SC4 asks to revisit
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`-adjacent phase docs — PATHOF-01's
  definition and the milestone's own "no shared root cause across Phase 80/81/82" framing
- `.claude/skills/kettle-research-assumption-validation/SKILL.md`,
  `.claude/skills/kettle-high-confidence-research-scope/SKILL.md`,
  `.claude/skills/kettle-regression-fixture-green-first/SKILL.md` — project conventions this research and the
  eventual plan should follow (verify assumptions against live measurement; structure requirements/tests by
  research decomposition; regression fixtures are GREEN-first once the fix lands, not RED-first TDD)

### Secondary (MEDIUM confidence)
- None used beyond primary sources — no WebSearch/Context7 lookups were needed; this is entirely
  internal-codebase archaeology plus direct `javap` measurement against a real, locally cached dependency jar,
  both HIGH-confidence source types per this project's own hierarchy.

### Tertiary (LOW confidence)
- None.

## Metadata

**Confidence breakdown:**
- Root cause identification (SAME mechanism, NEW declined case): HIGH — directly read the current, shipped
  source of both implicated functions and directly `javap`-measured the real target library's exact
  constructor/getter/bridge shapes, including the one-line difference (`access$getSet$p` present vs absent)
  that fully explains why Query is fixed and Path is not.
- Fix mechanism (reflection-based extraction vs augmented-accessor): MEDIUM — both are architecturally sound
  and consistent with this codebase's existing primitives, but neither has been built and run against a real
  ASM+JVM cycle yet; this is explicitly flagged as planning's own first spike, not asserted as proven.
- Whether `Path$`'s super_class is STILL `java.lang.Object` today: HIGH-but-unconfirmed-live — every static
  fact needed to predict this was read directly; the live re-measurement itself (cheap, ~minutes) is deferred
  to planning's Wave 0 per this project's own "verify before code" discipline, not skipped out of overconfidence.
- Scope boundary vs Phase 81/82: HIGH — independently confirmed no mechanism overlap (Phase 81 is an
  any-candidate-forces-completion dotc-side crash; Phase 82 is an overload-disambiguation limit for
  `FunctionN`-shaped parameters on package facades; neither touches `resolveSuperInit`/module-facade
  construction at all).

**Research date:** 2026-10-11
**Valid until:** 30 days (stable internal codebase; the only external dependency, `http4k-core:6.58.0.0`, is
version-pinned and unlikely to change mid-milestone).
