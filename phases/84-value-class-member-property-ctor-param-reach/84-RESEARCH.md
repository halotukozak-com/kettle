# Phase 84: Value-Class Member/Property/Ctor-Param Reach - Research

**Researched:** 2026-10-16
**Domain:** Kettle's Kotlin→Scala 3 TASTY derivation engine — `@JvmInline value class` erasure at
class-member, property, and constructor-parameter positions (`kettle-mapper`, `kettle-tasty-emitter`)
**Confidence:** HIGH (every finding below is a real measurement: real kotlinc 2.4.20 ASM dump, real
`KettleEmittedClasspath`→`scalac`→real-JVM-invoke round trip, for all four shapes in scope)

## Summary

VALCLASS-13 asked whether a value class used as a class-member function parameter, a property type, or a
primary-constructor parameter type is genuinely broken or merely unmeasured. **It is genuinely, measurably
broken in all four shapes tested** (constructor parameter, `val` property read, `var` property write, and a
non-suspend class-member function parameter) — not a hypothesis, a reproduced real-JVM `NoSuchMethodError`
for every one of them, obtained via a temporary probe test added to `kettle-compiler-plugin/src/test` this
session, run, and reverted (`git status --short` confirmed clean afterward, only this project's own
pre-existing unrelated untracked `.planning/phases/{38,39,40,40.1,57}-*` directories remain).

All four shapes share one structural cause at the root: `@JvmInline value class` references **outside a
direct function parameter/return position** are mapped by `KTypeRef.toScala3()` straight through to an
ordinary class reference (e.g. `kettle.sample.Meters`), with no erasure to the underlying primitive —
because only `KFunctionDecl.map` (the function/method parameter and return mapper) calls
`Scala3TypeMapping.tableStakesValueClassUnderlying()` to erase a table-stakes value class to its primitive.
Two completely different code paths never make that call:

1. `KPropertyDecl.map` (`kettle-mapper/.../KotlinToScala3Mapper.kt:1797-1832`) — used for both class-body
   properties and primary-constructor `val`/`var` properties. Declares the property's TASTY type as the
   unerased value-class reference.
2. `mapClassDef`'s primary-constructor-parameter mapping (`KotlinToScala3Mapper.kt:868-871`, plus its enum
   sibling at `:530-533`) — declares each constructor parameter's TASTY type the same unerased way.

Because real kotlinc **always** erases a value class at these exact positions to its underlying primitive
(constructor parameter, backing field, property accessor, AND member-function parameter — confirmed by a
real ASM dump below) while Kettle's TASTY says the declared type is the full value-class reference, scalac
generates caller-side invoke descriptors that do not exist on the real class. The result is a real
`NoSuchMethodError` at the JVM boundary for construction and property access.

The fourth shape — a non-suspend class-member function's value-class parameter — has a **different** root
cause even though the parameter type IS correctly erased in TASTY (member functions DO go through
`KFunctionDecl.map`'s erasure). Real kotlinc additionally **name-mangles** the host method
(`lengthPlusOne` → `lengthPlusOne-WBzxQrk`) whenever any parameter erases through a value class. Kettle's
mapper already tracks this (`realHostNameMangled`/`valueClassMangledHost` in `KFunctionDecl.map`,
`HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED` in `RuntimeBackingSpec`), but that resolution mechanism is
only wired into **module/top-level-function facades** and a **value class's own** member-bridge mechanism
(`VALUE_CLASS_MEMBER_BRIDGE`) — there is no `RuntimeBackingKind` that patches a plain-name-to-mangled-name
forwarder directly onto an **ordinary class's own root** the way `OPERATOR_ALIAS` and `DIRECT_BOX_BRIDGE`
already do for their own narrow shapes. This is new engine work, not a one-line type-erasure fix.

**Primary recommendation:** Split the phase into two fix tracks of different size/risk — (A) a small,
contained "declare the erased type, not the value-class reference" fix shared by `KPropertyDecl.map` and
`mapClassDef`'s/`mapEnumClass`'s constructor-parameter mapping (covers property-read, property-write, and
constructor-parameter — three of the four measured shapes with one shared, low-risk change), and (B) a new
`RuntimeBackingKind` (a direct-root-class, plain-name-to-mangled-name forwarder, structurally a sibling of
`OPERATOR_ALIAS`/`DIRECT_BOX_BRIDGE`) for the member-function-parameter shape. Scope (B) as its own plan;
do not assume it is covered by fixing (A).

## User Constraints

No `CONTEXT.md` exists for this phase (`/gsd:discuss-phase` was not run) — `init phase-op 84` reported
`has_context: false`. There are no locked decisions, discretion areas, or deferred ideas to carry forward
from a discussion step. The only binding constraints are the ones already fixed by the roadmap/requirement
text and the orchestrator's own instructions for this research pass:

- Scope is VALCLASS-13 exactly: value class in class-member/property/constructor-parameter position,
  single-level (one value class, no nested chain, no interface-implementing intermediate — those are
  Phase 83's `VALCLASS-09`/`VALCLASS-11`, already shipped).
- The Scala 3 test matrix is a SINGLE leg (`kettleScalaLtsVersion == kettleScalaLatestVersion == 3.9.0`,
  since commit `8c34f2c8`, 2026-10-02). Do not propose or use a second `-PscalaTestVersion=3.3.8` leg
  anywhere in planning — it no longer exists in this project's real build/CI matrix.
- Any production code touched to probe behavior during research must be reverted before the research
  session ends; this was done (probe file created, run, deleted; `git status --short` confirmed clean).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| VALCLASS-13 | A value class in a class-member, property, or constructor-parameter position is measured end-to-end from a real Scala 3 caller and made consumable if genuinely refused | All three positions were measured this session with a real kotlinc→Kettle-derive→scalac→real-JVM round trip. All three (plus the already-partially-measured class-member-function-parameter shape) are confirmed genuinely broken with a reproduced `NoSuchMethodError`, with a located root cause and file:line for each — see `## Common Pitfalls` and `## Code Examples` below. `docs/FEATURE_PARITY.md` line 238 is the stale row to correct. |
</phase_requirements>

## The exact disclaimer that flagged this phase as unmeasured

`kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendClassMemberRuntimeRoundTripTest.kt`,
test `value-class class member -- a suspend member taking a value class is refused, its non-suspend twin
compiles` (line 1053), preceded by its own KDoc (lines 1039-1051):

> "SUSPEND-04 value-class class-member edge (53-03 Task 1), MEASURED, not assumed... The non-suspend twin
> `lengthPlusOne` is recorded as-is (kotlinc compiles it fine, real ASM confirms its mangled
> `lengthPlusOne-<hash>` host method) -- not asserted working end-to-end, since `Meters`'s own synthetic
> constructor is private off a real `Track` receiver and constructing one is outside this edge's own scope.
> No `src/main` change."

Its fixture (same file, lines 141-152):
```kotlin
@JvmInline
value class Meters(val value: Double)

class Track {
    fun lengthPlusOne(m: Meters): Double = m.value + 1.0
    suspend fun lengthPlusOneSuspend(m: Meters): Double = m.value + 1.0
    suspend fun ok(): Int = 1
}
```
The test itself only asserts: (1) the suspend twin is refused with `SUSPEND-02`, and (2) the real ASM-read
host class `Track` carries a method named `lengthPlusOne-<hash>`. It never attempts constructing a `Meters`
from Scala and calling `t.lengthPlusOne(meters)` end-to-end — that is exactly the gap this phase closes, and
this session's own probe (below) found it IS broken, for a reason this old test's narrower scope never
needed to discover (host-name mangling, not construction).

## Measured facts (real kotlinc 2.4.20 ASM dump)

Fixture used (identical shape family to the disclaimer's `Track`/`Meters`, extended with a property and an
ordinary class so all four positions are covered in one compile):

```kotlin
package kettle.sample

@JvmInline
value class Meters(val value: Double)

class Box(val m: Meters) {
    var mutM: Meters = m
    fun lengthPlusOne(x: Meters): Double = x.value + 1.0
}
```

Real, unmodified kotlinc 2.4.20 `Box.class` (ASM dump, `SKIP_CODE`/`SKIP_DEBUG`/`SKIP_FRAMES`):
```
FIELD m D access=18                                  (private final double)
FIELD mutM D access=2                                (private double)
METHOD <init>(D)V access=2                           (real primary ctor -- takes ERASED double)
METHOD getM-OiqZhf4()D access=17                     (real mangled Java-interop getter)
METHOD getMutM-OiqZhf4()D access=17
METHOD setMutM-WBzxQrk(D)V access=17
METHOD lengthPlusOne-WBzxQrk(D)D access=17           (real member fn -- NAME-MANGLED, erased param)
METHOD <init>(DLkotlin/jvm/internal/DefaultConstructorMarker;)V access=4097   (unrelated, unused here)
METHOD m()D access=1                                 (Kettle-INJECTED, PlainAccessorRuntimeBacking)
METHOD mutM()D access=1                              (Kettle-INJECTED)
METHOD mutM_$eq(D)V access=1                         (Kettle-INJECTED)
```

Confirmed identically for a Kotlin `data class Pointy(val m: Meters)` (CaseClassRuntimeBacking's own
injected accessor also already lands on the erased `m()D`, not a crash — the SAME TASTY-vs-real mismatch
applies to case classes too, not just plain classes; see `## Open Questions` for the one point this session
did not fully root-cause about *why* the case-class injection already lands on the correct erased
descriptor while the TASTY declaration does not).

### Round-trip result per shape (real `scalac` 3.9.0 compile + real JVM invoke)

All four used a Kotlin-side `fun makeBox(v: Double): Box = Box(Meters(v))` helper to obtain a `Box`
instance without depending on the (separately, also broken) Scala-side constructor, isolating each shape:

| Shape | Scala call | Compiles? | Real-JVM result |
|-------|-----------|-----------|------------------|
| Constructor parameter | `new Box(Meters(5.0))` | Yes (TASTY says ctor takes `Meters`) | `NoSuchMethodError: 'void kettle.sample.Box.<init>(kettle.sample.Meters)'` — real ctor is `<init>(D)V` |
| Property read (`val`) | `b.m` | Yes (TASTY says `m: Meters`) | `NoSuchMethodError: 'kettle.sample.Meters kettle.sample.Box.m()'` — real injected accessor is `m()D` |
| Property write (`var`) | `b.mutM = Meters(9.0)` | Yes (TASTY says `mutM: Meters`) | `NoSuchMethodError: 'void kettle.sample.Box.mutM_$eq(kettle.sample.Meters)'` — real injected setter is `mutM_$eq(D)V` |
| Class-member fn param | `b.lengthPlusOne(3.0)` | Yes (TASTY says param is `Double`, erased correctly) | `NoSuchMethodError: 'double kettle.sample.Box.lengthPlusOne(double)'` — real method is `lengthPlusOne-WBzxQrk(D)D` (name-mangled); Kettle calls the UNMANGLED plain name |
| Data-class property read | `p.m` (on `Pointy`) | Yes | Same failure mode as plain-class property read: `NoSuchMethodError: 'kettle.sample.Meters kettle.sample.Pointy.m()'` |

A control compile using Java-bean names (`b.getM()`, `b.setMutM(...)`) was also attempted and, as expected,
failed to even **resolve** (`value getM is not a member of kettle.sample.Box - did you mean b.mutM?`) —
confirming scalac only ever sees the Scala-idiomatic property names Kettle declares, never the real
mangled/bean names; this is normal, unrelated to the defect, and not something to "fix".

## Standard Stack

No new library/dependency need — this is an internal mapper/pickler engine fix inside Kettle's own
`kettle-mapper` and `kettle-tasty-emitter` modules. Tools used for this research (all already pinned in this
repo):

| Tool | Version | Purpose |
|------|---------|---------|
| kotlinc (via kctfork/`KettleEmittedClasspath`) | 2.4.20 (`gradle.properties` `kettleKotlinVersion`) | Produces the real, unmodified host `.class` the measurements above read with ASM |
| scalac (via `ScalaOracle`) | 3.9.0 (`gradle.properties` `kettleScalaLatestVersion`/`kettleScalaLtsVersion`, single leg) | Compiles the Scala consumer against Kettle's derived TASTY |
| ASM (`org.objectweb.asm`) | already a test dependency | Reads real compiled class files without a code-execution step |

**Version verification:** `gradle.properties` is the single source of truth (`kettleKotlinVersion=2.4.20`,
`kettleScalaLtsVersion=3.9.0`, `kettleScalaLatestVersion=3.9.0`) — read directly this session, not assumed
from training data. The system `kotlinc` on this machine is a stray 2.0.21 install (`kotlinc -version`); it
was NOT used — all measurement went through the project's own `KettleEmittedClasspath`/kctfork harness,
which resolves the pinned 2.4.20 compiler from Gradle's dependency cache, matching exactly what the real
build uses.

## Architecture Patterns

### Where the four shapes live in the mapper (confidence: HIGH, read + measured this session)

```
kettle-mapper/src/main/kotlin/dev/kettle/mapper/
├── KotlinToScala3Mapper.kt
│   ├── KFunctionDecl.map()          line 1320-~1650   -- ALREADY erases value-class params/return via
│   │                                                       Scala3TypeMapping.tableStakesValueClassUnderlying
│   │                                                       (shared by top-level, extension, AND class-member
│   │                                                       functions -- `ownerIsValueClass` only toggles the
│   │                                                       value-class-OWN-member-bridge checks, not erasure)
│   ├── KPropertyDecl.map()          line 1797-1832    -- NEVER erases; always `type.toScala3()` (BUG #1)
│   ├── mapClassDef() ctor params    line 868-871      -- NEVER erases; always `type.toScala3()` (BUG #2)
│   └── mapEnumClass() ctor params   line 530-533      -- SAME bug, enum sibling of BUG #2 (untested this
│                                                           session, but structurally identical code; flag
│                                                           for the planner, do not assume identical fix
│                                                           applies cleanly without its own regression test)
└── Scala3TypeMapping.kt
    └── tableStakesValueClassUnderlying()  line 388-   -- the SAME erasure function KFunctionDecl.map already
                                                            calls; BUG #1/#2's fix is to call this here too
```

```
kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/
├── RuntimeBackingSpec.kt            -- defines RuntimeBackingKind; builds `HostNameResolution` per-DefDef
│                                        from `def.valueClassMangledHost` at lines 1215, 1256, 1681 -- but
│                                        those three call sites are NOT on the plain-class-member dispatch
│                                        path (none of CASE_CLASS/MODULE_FACADE's own forwarder-building
│                                        covers an ordinary class's OWN member method; an ordinary member
│                                        with no default/operator/Result/suspend shape gets NO
│                                        RuntimeBackingSpec at all today -- confirmed by this session's
│                                        `runtimeBacking.skipped=[]`/`verified=[]` for `lengthPlusOne`)
├── PlainAccessorRuntimeBacking.kt   -- injects `m()D`/`mutM()D`/`mutM_$eq(D)V` onto a REAL root class by
│                                        matching a same-named FIELD and using THAT field's real descriptor
│                                        (ignores the accessor's "intended" descriptor entirely for the
│                                        field-match case -- see `apply()` lines 163-173). This is WHY the
│                                        injected bytecode already happens to be correctly erased even
│                                        though nothing told it to be: it is blind to the TASTY-declared
│                                        type and just mirrors whatever the real field already is.
├── OperatorAliasRuntimeBacking.kt   -- 190 LOC; closest existing precedent for "patch a NEW,
│                                        differently-named method directly onto a real root class that
│                                        INVOKEVIRTUALs the real method under its own real name" -- the shape
│                                        the member-function-parameter fix needs, just keyed off
│                                        valueClassMangledHost instead of an operator-symbol alias.
└── DirectBoxBridgeRuntimeBacking.kt -- 424 LOC; a SECOND, larger precedent for the same "direct-onto-root"
                                           bridge pattern (kotlin.Result), useful for descriptor-safety-rule
                                           conventions (skip, don't crash, when resolution fails).
```

### Pattern: "declare the erased type, not the value-class reference" (fix for BUGS #1/#2)

**What:** Everywhere a table-stakes value class type is used OUTSIDE a function parameter/return (property
type, primary-constructor-parameter type), replace the bare `type.toScala3()` with the same
`Scala3TypeMapping.tableStakesValueClassUnderlying(type) ?: type.toScala3()` pattern `KFunctionDecl.map`
already uses for parameters/returns.

**When to use:** `KPropertyDecl.map` (property type), `mapClassDef`'s primary-constructor-parameter mapping,
`mapEnumClass`'s equivalent.

**Why this is the right fix, not a new mechanism:** the REAL compiled bytecode (field type, real
kotlinc-compiled constructor signature) is ALREADY erased — only Kettle's TASTY *declaration* disagrees.
`PlainAccessorRuntimeBacking`'s own accessor-building code (confirmed by reading it this session) resolves
its injected method's descriptor from the REAL FIELD's descriptor, completely ignoring what the
`RuntimeBackingSpec.Accessor.descriptor` field was computed to be — so once TASTY declares the correct
erased type, the real injected bytecode (`m()D`) and the TASTY-driven call site will finally agree, with
*zero* change needed in `PlainAccessorRuntimeBacking` itself. Mirrors Phase 83's own SC2 finding pattern
("no engine change needed, the real mechanism already does the right thing — only the declared type was
wrong").

**Residual risk to flag for the planner:** `RuntimeBackingSpec.Accessor.descriptor` IS still computed from
`JvmDescriptors.descriptorOf(it.type)` (`plainAccessorsSpec`, line 1016-1017) and used for the FALLBACK
(Java-bean-getter) resolution branch in `PlainAccessorRuntimeBacking.apply()` (the `ResolvedAccessor.Getter`
case, used when no same-named field exists — e.g. a delegated property). That fallback branch was NOT
exercised by this session's fixture (both of `Box`'s properties have same-named real fields) and was not
separately measured. If a value-class-typed property's real accessor can ever be delegated (no same-named
field), the fix must also confirm that fallback path receives the ERASED descriptor, not the unerased one 
— name it as a Wave 0 gap, not an assumption.

### Pattern: direct-root-class mangled-name forwarder (fix for BUG #3 — member-function-parameter)

**What:** A NEW `RuntimeBackingKind` (suggest e.g. `VALUE_CLASS_MANGLED_MEMBER_FORWARD`), structurally a
sibling of `OPERATOR_ALIAS`/`DIRECT_BOX_BRIDGE`: for a class member function whose `Scala3DefDef` carries
`valueClassMangledHost = true` and `ownerIsValueClass == false` (the NOT-already-covered case —
`VALUE_CLASS_MEMBER_BRIDGE` already exists for `ownerIsValueClass == true`), patch a new method directly
onto the real root class under the TASTY-visible PLAIN name, `INVOKEVIRTUAL`ing the real, kotlinc-mangled
host method with the already-correctly-erased parameter/return descriptors. The real mangled host name must
be located the same way `ValueClassMemberBridgeRuntimeBacking`/`ModuleFacadeRuntimeBacking`'s
`KOTLIN_VALUE_CLASS_MANGLED` resolution already locates it elsewhere (a classfile-prefix-plus-descriptor
scan — per `docs/FEATURE_PARITY.md` line 112's own description of the existing mechanism: "a
classfile-prefix plus erased-descriptor scan resolving kotlinc's mangled method name").

**When to use:** Any non-abstract, non-suspend, non-value-class-owned class member function where
`valueClassMangledHost` is true (i.e. a parameter — or, per the existing `erasedReceiver`/mangling logic,
an extension receiver — erases through a table-stakes value class).

**Why this is NOT a small fix:** confirmed by measurement that `out.attribution.runtimeBacking.skipped` and
`.verified` were BOTH empty for `lengthPlusOne` — meaning this function received **no RuntimeBackingSpec at
all** today. It falls through as an "ordinary" method needing no backing (the overwhelmingly common case —
TASTY name == real JVM name), and nothing currently detects that THIS specific member needs one. The
planner should budget this as comparable in size to `OperatorAliasRuntimeBacking.kt` (190 LOC) at minimum,
plus the mapper-side change to actually attach a `RuntimeBackingSpec` for this new kind (today
`valueClassMangledHost` is computed and threaded onto `Scala3DefDef`, but nothing downstream in
`RuntimeBackingSpec.kt`'s `allFor`/class-level dispatch creates a spec for an ordinary class method based on
that flag — confirm this dispatch gap exactly during planning, not assumed from this research alone).

### Anti-Patterns to Avoid

- **Assuming "erasing the declared type fixes everything":** it fixes construction and property
  read/write (three of four shapes) but does nothing for the member-function-parameter shape, whose
  parameter type is ALREADY correctly erased — its bug is host-NAME resolution, a completely separate axis.
  Conflating the two into one plan risks either under-scoping (member-fn-param silently left broken) or
  over-engineering (building the mangled-name forwarder mechanism when only the simple erasure fix was
  needed for properties/ctor-params).
- **Trusting `PlainAccessorRuntimeBacking`'s current behavior as evidence the type was already correct:**
  it is accidentally correct only because it's blind to the TASTY type and mirrors the real field directly.
  Don't use "the injected accessor descriptor looks right" as a reason to skip fixing the TASTY-level
  declaration — the TASTY-level mismatch is what breaks the CALLER side (scalac-generated invoke
  descriptors), independent of whether the callee bytecode happens to be correct.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|--------------|-----|
| Erasing a table-stakes value-class type reference | A new, parallel erasure helper inside `KPropertyDecl.map`/`mapClassDef` | `Scala3TypeMapping.tableStakesValueClassUnderlying()` (already exists, already proven by every direct function parameter/return in production) | One shared function keeps the "table-stakes" definition (no type params, no interface chain, primitive/String underlying) consistent everywhere; a second copy risks drifting out of sync the next time that definition is refined (e.g. Phase 83's own nested+interface narrowing) |
| Locating kotlinc's real mangled host method name for a forwarder | A bespoke per-call-site name-mangling guesser | The existing classfile-prefix-plus-erased-descriptor scan mechanism already used by `ModuleFacadeRuntimeBacking`'s `KOTLIN_VALUE_CLASS_MANGLED` resolution and `ValueClassMemberBridgeRuntimeBacking` | Kotlin's own name-mangling hash algorithm is not something Kettle should ever reimplement; scanning the REAL compiled class for a matching erased-descriptor method with the right name prefix is the established, measured-safe approach already used twice in this codebase |

**Key insight:** every value-class erasure/mangling problem in this codebase has already been solved once,
somewhere, for a narrower shape (top-level function, value-class's own member, `kotlin.Result` bridge,
default-argument forwarder, operator alias). The job here is almost entirely "wire the same, already-proven
mechanism into one more position/kind", not inventing anything new in the hard parts (name-mangling
resolution, descriptor-safety skip rules).

## Common Pitfalls

### Pitfall 1: Fixing the property/ctor-param type erasure without checking `mapEnumClass`'s own ctor-param block
**What goes wrong:** `mapClassDef`'s primary-constructor-parameter mapping (line 868-871) is the one this
session measured directly (via a plain class). `mapEnumClass` has a structurally IDENTICAL,
independently-duplicated ctor-param-mapping block at line 530-533 that this session did NOT separately
measure (no enum-with-value-class-ctor-param fixture was compiled).
**Why it happens:** the two blocks are separate code (not a shared helper), so fixing one does not fix the
other, and it is easy to assume parity without checking.
**How to avoid:** grep `primaryConstructorParams.map` in `KotlinToScala3Mapper.kt` before closing the
phase (two hits today, both must be fixed in the same plan, OR the enum case explicitly deferred with its
own regression test naming it as still-refused) — don't assume one fix covers both.
**Warning signs:** a plan that only touches line 868-871 and never mentions line 530.

### Pitfall 2: Assuming `tableStakesValueClassUnderlying`'s existing refusal scope already excludes every unsafe shape at a NEW call site
**What goes wrong:** `tableStakesValueClassUnderlying` already refuses generic, nullable, non-primitive,
and nested value-class shapes when called from `KFunctionDecl.map`. Calling it from `KPropertyDecl.map`/
`mapClassDef` is new; a property or ctor-param could have its OWN additional shape (e.g. a generic class's
OWN type-parameter-typed property, a property whose read-only/mutable-ness combined with construction has a
real ABI wrinkle `tableStakesValueClassUnderlying` was never asked about before) that this function's
existing guard clauses were never measured against from a property/ctor-param calling context.
**Why it happens:** the function was written and refusal-tuned entirely from function-parameter/return
call sites; a property can have call-site-shape differences (e.g. mutability-driven setter ABI) a parameter
cannot.
**How to avoid:** after wiring the call, re-run this session's probe fixture AND try a `var`-mutable,
abstract-property, and interface-default-property variant before declaring the fix general.
**Warning signs:** a green property-position test for the EXACT fixture in this research, but no broader
sweep.

### Pitfall 3: Building the member-function-parameter forwarder as a copy of `OPERATOR_ALIAS` without re-checking the `valueClassMemberBridge` boundary
**What goes wrong:** `KFunctionDecl.map` already computes `valueClassMemberBridge = ownerIsValueClass &&
(!hasDispatchableTwin || realHostNameMangled)` (line 1619) — i.e. when the OWNER itself is a value class,
the EXISTING `VALUE_CLASS_MEMBER_BRIDGE` mechanism already claims this shape. A new
`RuntimeBackingKind` for "ordinary class member, mangled host" must be scoped to `ownerIsValueClass ==
false` exactly, or it will double-handle (or conflict with) the value-class's-own-member case Phase
62.1/62.2 already shipped and `ValueClassMemberBridgeAcceptanceTest.kt` already covers.
**Why it happens:** both shapes share the same `realHostNameMangled`/mangled-host-name root symptom; it is
easy to conflate "owner is a value class" with "parameter is a value class" — they are orthogonal.
**How to avoid:** add a regression test confirming `ValueClassMemberBridgeAcceptanceTest`'s existing
Duration/Distance shapes stay green and unmodified after the new kind is added (same zero-regression
discipline Phase 83's SC3 success criterion required).
**Warning signs:** any shared code path between the two kinds that isn't the host-name-scanning helper
itself.

### Pitfall 4: Not noticing the fourth measured shape (member-fn-param) needs engine work while property/ctor-param do not
**What goes wrong:** a plan that budgets this phase as "one small mapper erasure fix" will under-deliver —
three shapes need that, the fourth needs a new `RuntimeBackingKind` and its own emission logic.
**Why it happens:** all four shapes present identically at the symptom level (a `NoSuchMethodError`), which
invites treating them as one fix.
**How to avoid:** scope at least two plans/waves: one for the shared erasure-declaration fix
(property+ctor-param, SC1 of this phase), one for the new mangled-member forwarder (member-fn-param, SC1's
third clause).
**Warning signs:** a single-plan phase for VALCLASS-13.

## Code Examples

### The existing, proven erasure call this phase's property/ctor-param fix should mirror
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt, KFunctionDecl.map,
// lines 1450-1457 -- the EXACT pattern to replicate in KPropertyDecl.map and mapClassDef's ctor-param block
val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(vp.type)
if (erased == null) vp.type.refuseAndAbortIfUnrepresentable("function", fullName)
if (erased != null) {
    valueClassMangledHost = true
    realHostNameMangled = true
}
// ...
val mapped = erased ?: /* fall through to ordinary type.toScala3() */
```

### The accidental-correctness mechanism that makes property fixes low-risk
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/PlainAccessorRuntimeBacking.kt,
// apply(), lines 163-166 -- descriptor comes from the REAL FIELD, not from RuntimeBackingSpec.Accessor at all
val realAccessors = spec.accessors.mapNotNull { accessor ->
    fieldDescriptors[accessor.name]?.let { real ->
        return@mapNotNull ResolvedAccessor.Field(accessor.name, real)   // `real`, not `accessor.descriptor`
    }
    // ... getter-method fallback, which DOES use accessor.descriptor -- see Pitfall-adjacent note above
}
```

### Real, measured host ABI for the member-fn-param shape (what the new forwarder must bridge)
```
// javap-equivalent ASM read of real kotlinc 2.4.20 output for:
//   class Box(val m: Meters) { fun lengthPlusOne(x: Meters): Double = x.value + 1.0 }
// TASTY (today, WRONG): def lengthPlusOne(x: Double): Double          -- plain name, erased param (correct param type, wrong name)
// Real host (measured):  lengthPlusOne-WBzxQrk(D)D                     -- name-mangled, same erased descriptor
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|-------------------|---------------|--------|
| "VALCLASS-13 is unmeasured" (`docs/FEATURE_PARITY.md` line 238, pre-this-session) | VALCLASS-13 is measured: genuinely broken in all three/four tested shapes, each with a located root cause | This research session, 2026-10-16 | `docs/FEATURE_PARITY.md` line 238 must be rewritten; it currently undersells the finding ("unmeasured... needs its own targeted measurement") when the measurement is now done and the verdict is "broken, with two distinct fixes needed" |

**Deprecated/outdated:**
- The phrase "not asserted working end-to-end" in `SuspendClassMemberRuntimeRoundTripTest.kt`'s own KDoc
  (line 1047-1050) is now a resolved question, not an open one — it IS confirmed broken, for a reason
  (host-name mangling) that test's own narrower scope never needed to investigate. Do not re-interpret that
  KDoc as "probably fine" during planning.

## Open Questions

1. **Why does `CaseClassRuntimeBacking`'s own injected `Pointy.m()` accessor already land on the correct
   erased `D` descriptor, when its code (read this session, `CaseClassRuntimeBacking.kt` lines 167-180)
   appears to use `accessor.descriptor` directly (unlike `PlainAccessorRuntimeBacking`'s blind
   same-named-field lookup)?**
   - What we know: `accessor.descriptor` is still computed somewhere from the same (currently unerased)
     property type as the plain-class path, yet the real injected bytecode (measured) is already `D`, not
     `Lkettle/sample/Meters;` — and no `VerifyError`/`NoSuchFieldError` occurred at class-load time, which a
     genuine `GETFIELD`-descriptor mismatch against a real `D` field would cause.
   - What's unclear: whether `CaseClassSynthesis.kt` (not read in full this session) independently
     re-derives `values`/accessor descriptors from `mappedCtorParams` through some OTHER erasure-aware path
     this research did not locate, or whether there is a second, hidden erasure site already handling this
     for case classes specifically.
   - Recommendation: the planner's own file-level investigation of `CaseClassSynthesis.kt` should resolve
     this BEFORE assuming the property/ctor-param fix's blast radius for case classes is identical to plain
     classes — it may already be partially fixed there, which would change the regression-test shape needed
     (confirm-unchanged vs. needs-the-same-fix).

2. **Does the `RuntimeBackingSpec.Accessor`'s fallback (Java-bean-getter-method) resolution branch in
   `PlainAccessorRuntimeBacking` receive the correctly erased descriptor once `KPropertyDecl.map` is fixed?**
   - What we know: the field-match branch (this session's exact fixture) will self-correct once TASTY
     declares the erased type, requiring zero change to `PlainAccessorRuntimeBacking` itself.
   - What's unclear: the OTHER branch (`ResolvedAccessor.Getter`, used when no same-named field exists —
     e.g. a delegated value-class-typed property) was not exercised by this session's fixture.
   - Recommendation: add a delegated-property (`val m: Meters by lazy { ... }`) fixture to the phase's own
     Wave 0 test set rather than assuming parity with the field-match case.

3. **Is there a dispatch gap in `RuntimeBackingSpec.kt`'s own class-level spec-building that explains why
   `lengthPlusOne` received NO `RuntimeBackingSpec` at all (neither skipped nor verified)?**
   - What we know: `out.attribution.runtimeBacking.skipped` and `.verified` were both empty for this
     function in the real measurement.
   - What's unclear: the exact code path in `RuntimeBackingSpec.kt`'s class-def-to-spec-list construction
     that decides "this ordinary method needs no spec" — this research read the KDoc/enum/plainAccessorsSpec
     areas but did not trace that specific decision point line-by-line.
   - Recommendation: the planner must locate this exact branch before writing the new `RuntimeBackingKind`'s
     dispatch — adding the new kind's EMISSION logic alone is not enough if nothing ever CONSTRUCTS a spec
     of that kind for a matching `Scala3DefDef`.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, via Gradle (`kettle-compiler-plugin` and `kettle-mapper` modules each have their own `test` task) |
| Config file | Root `build.gradle.kts` + per-module `build.gradle.kts`; Scala leg comes from `gradle.properties`' `kettleScalaLatestVersion`/`kettleScalaLtsVersion`, both `3.9.0` — a SINGLE leg, no `-PscalaTestVersion` override needed or applicable |
| Quick run command | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*"` (add new test classes/methods to the existing `ValueClassAcceptanceTest.kt`/a new file under the same package, plus `:kettle-mapper:test --tests "*ValueClassMappingTest*"` for the mapper-unit level) |
| Full suite command | `./gradlew build --continue` (single leg; do not add a second `-PscalaTestVersion` leg — see User Constraints) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| VALCLASS-13 (property read/write) | `class Box(val m: Meters) { var mutM: Meters = m }` — Scala reads `b.m` and writes `b.mutM = Meters(x)`, real JVM round trip | acceptance (real kotlinc+scalac+JVM) | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*"` (new test method(s), pattern proven live this session) | ❌ Wave 0 — new test |
| VALCLASS-13 (constructor parameter) | `new Box(Meters(x))` from Scala, real JVM round trip | acceptance | same file/command as above | ❌ Wave 0 — new test |
| VALCLASS-13 (member-fn param) | `b.lengthPlusOne(x)` (erased `Double` param) from Scala, real JVM round trip, AND a regression confirming `SuspendClassMemberRuntimeRoundTripTest`'s existing non-suspend-twin assertions stay green | acceptance | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassAcceptanceTest*" --tests "*SuspendClassMemberRuntimeRoundTripTest*"` | ❌ Wave 0 — new test; ✅ existing regression test to re-run, not edit (it never asserted end-to-end success, so it needs no flip, only to stay green) |
| VALCLASS-13 (mapper-unit level, all three) | `KPropertyDecl.map`/`mapClassDef` now call `tableStakesValueClassUnderlying` | unit (mapper) | `./gradlew :kettle-mapper:test --tests "*ValueClassMappingTest*"` | ❌ Wave 0 — new assertions; no existing stale "stays refused" assertions were found in `ValueClassMappingTest.kt`/`ValueClassIrProbeTest.kt`/`ValueClassAcceptanceTest.kt` for these three shapes (grepped this session, zero hits) |
| VALCLASS-13 (zero regression) | `ValueClassMemberBridgeAcceptanceTest.kt`'s existing Duration/Distance shapes (a value class's OWN member functions) stay green and unmodified | regression | `./gradlew :kettle-compiler-plugin:test --tests "*ValueClassMemberBridgeAcceptanceTest*"` | ✅ exists, must stay green unmodified |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-compiler-plugin:test --tests "*ValueClass*"` (and
  `:kettle-mapper:test --tests "*ValueClassMappingTest*"` for mapper-level edits) — measured ~15-30s per
  focused run this session.
- **Per wave merge:** `./gradlew build --continue` (single Scala leg).
- **Phase gate:** Full suite green before `/gsd:verify-work`; if the root `build` gate halts at an unrelated
  pre-existing failure, run `:kettle-compiler-plugin:test` and `:kettle-mapper:test` directly instead
  (established project convention, `kettle-test-authoring` skill).

### Wave 0 Gaps
- [ ] New acceptance test(s) in `ValueClassAcceptanceTest.kt` (or a new file in the same package) for:
      property read, property write, constructor-parameter construction, and member-function-parameter
      dispatch — all four patterns fully proven live in this research, ready to transcribe.
- [ ] New mapper-unit-level assertion(s) in `ValueClassMappingTest.kt` confirming `KPropertyDecl.map` and
      `mapClassDef`'s ctor-param mapping now erase a table-stakes value class.
- [ ] A delegated-property fixture (`val m: Meters by lazy { ... }`) to close Open Question 2 before
      declaring the property fix general.
- [ ] An enum-with-value-class-ctor-param fixture to close Pitfall 1 (`mapEnumClass`'s own, separately-coded
      ctor-param block) before declaring the constructor-parameter fix general.
- No new test framework/config needed — the existing `KettleEmittedClasspath`/`ScalaOracle` harness already
  covers every shape this phase needs (same harness used for all of this session's own measurement).

## Sources

### Primary (HIGH confidence — real measurement performed this session)
- Real `KettleEmittedClasspath` derivation (real kotlinc 2.4.20) + ASM read of the unmodified compiled
  `Box.class`/`Pointy.class`, for the exact fixture shown in `## Measured facts` above.
- Real `scalac` 3.9.0 compile (via `ScalaOracle.compile`) + real-JVM `ScalaOracle.invokeObjectMethod` round
  trips for all five rows in the `## Measured facts` round-trip table, each run via a temporary probe test
  added to `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/Phase84MemberPropertyCtorProbeTest.kt`,
  executed with `./gradlew :kettle-compiler-plugin:test`, then deleted — `git status --short` confirmed
  clean afterward (only this project's own pre-existing unrelated untracked `.planning/phases/` directories
  remain).
- Direct reads of `KotlinToScala3Mapper.kt` (lines 530-533, 868-917, 1320-1650, 1797-1832),
  `Scala3TypeMapping.kt` (`tableStakesValueClassUnderlying`, line 388), `RuntimeBackingSpec.kt` (enum KDoc
  lines 24-93, `plainAccessorsSpec` lines 982-1018, `HostNameResolution` lines 1215/1256/1681),
  `PlainAccessorRuntimeBacking.kt` (full file), `JvmDescriptors.kt` (full file, confirming NO value-class
  awareness exists there), `OperatorAliasRuntimeBacking.kt`/`DirectBoxBridgeRuntimeBacking.kt` (line counts,
  for effort estimation), `CaseClassRuntimeBacking.kt` (partial, accessor-building section).
- `SuspendClassMemberRuntimeRoundTripTest.kt` lines 20-27, 136-153, 1039-1116 — the exact disclaimer text
  and fixture the orchestrator's prompt pointed to, read in full.
- `docs/FEATURE_PARITY.md` line 112 (description of the existing, already-shipped erase-and-forward
  mechanism) and line 238 (the stale row to correct).
- `.planning/ROADMAP.md` lines 360-451 (Phase 83/84 grouping rationale, Phase 84's own goal/success
  criteria, confirming scope boundaries against Phase 83).
- `gradle.properties` (direct read, confirming `kettleKotlinVersion=2.4.20`, `kettleScalaLtsVersion=
  kettleScalaLatestVersion=3.9.0`, single leg).

### Secondary (MEDIUM confidence)
- `.claude/skills/kettle-value-class-derivation/SKILL.md` and its
  `references/value-class-measurements.md` (Phase 83's own measurement record) — read for established
  conventions and prior-fix shape, not re-verified independently this session (Phase 83 is already shipped
  and its own measurements are treated as settled history, not re-derived).
- `.claude/skills/kettle-measurement-first-planning/SKILL.md` and `.claude/skills/kettle-gsd-phase-workflow/
  SKILL.md` — read in full for project convention (measure-before-plan discipline, bookkeeping hazards);
  followed throughout this research.

### Tertiary (LOW confidence)
- None — every claim in this document traces to a direct read or a direct real-toolchain measurement
  performed this session.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new dependency; versions read directly from `gradle.properties`.
- Architecture (root cause location): HIGH — every cited line number was read directly this session.
- Measured breakage (all four shapes): HIGH — each is a real, reproduced `NoSuchMethodError` from a real
  kotlinc→Kettle→scalac→JVM round trip, not inferred.
- Fix-shape/effort estimate for the member-fn-param forwarder: MEDIUM — the PATTERN (direct-root-class
  forwarder) is proven by two existing precedents, but the exact dispatch gap (why no `RuntimeBackingSpec`
  is built for `lengthPlusOne` today) was not traced line-by-line; flagged as Open Question 3 for the
  planner to close before writing the implementation plan.
- Case-class interaction: MEDIUM — the symptom (NoSuchMethodError) was measured directly, but the mechanism
  by which `CaseClassRuntimeBacking`'s own injected accessor already lands on the erased descriptor was not
  fully traced; flagged as Open Question 1.

**Research date:** 2026-10-16
**Valid until:** 30 days (stable internal engine code; re-measure if `KotlinToScala3Mapper.kt` or
`RuntimeBackingSpec.kt` change materially before planning starts, or if `kettleKotlinVersion`/
`kettleScalaLatestVersion` are bumped)
