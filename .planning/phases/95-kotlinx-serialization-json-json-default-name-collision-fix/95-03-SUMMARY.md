---
phase: 95-kotlinx-serialization-json-json-default-name-collision-fix
plan: 03
subsystem: mapper (kettle-mapper), with end-to-end measurement in kettle-compiler-plugin/kettle-testkit
tags: [kotlinx-serialization-json, companion-apply, name-collision, mapper-post-pass, RED-GREEN, TDD]

# Dependency graph
requires:
  - phase: 95-01
    provides: "the two end-to-end contract test classes (synthetic Cfg fixture, real kotlinx-serialization-json jar) this plan turns GREEN"
  - phase: 95-02
    provides: "DefaultForwarder.hostName, so a relocated reduced-arity apply targets the real <kotlinName>$default, not a non-existent apply$default"
provides:
  - "KotlinToScala3Mapper.relocateCompanionNamedFactories: a module-wide post-pass that re-homes a same-named top-level factory function onto its class's non-enum companion as apply"
  - "kotlinx.serialization.json.Json.Default (bare reference and explicit import) resolves and returns the real singleton against the real derived jar"
  - "A tripwire pin (not a value assertion) on the companion handle's own member-less static type, measured both in the synthetic fixture and the real jar"
affects:
  - "95-04 (phase closure): must re-run the kotlinx-datetime/coroutines/AllLibrariesCollision regression suites this plan's scope explicitly deferred, and should decide whether the JsonPrimitive value-class-mangled-host regression this plan measured (see Deviations) needs its own follow-up fix"

tech-stack:
  added: []
  patterns:
    - "A module-wide post-pass over mapModule's own per-file mapped units, keyed by Scala3SourceUnit.fullName, is the right shape for a module-scoped rewrite that single-file mapping cannot see (the facade function and its target companion live in different files)"

key-files:
  created:
    - kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt
  modified:
    - kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt

key-decisions:
  - "Sanctioned branch fired as predicted: the companion-handle member-access probe (synthetic AND real jar) compiles to a plain member-lookup error, not the collision fragment, once relocation lands -- both converted from a value assertion to a tripwire pin on the exact measured 'is not a member of ...Default' fragment, per the test-authoring rule and the plan's own pre-stated sanctioned-branch instruction."
  - "A genuine, out-of-scope emitter regression was measured and reported rather than fixed: JsonPrimitive's four value-class-mangled factory overloads (Byte/Short/Int/Long) are silently dropped (runtime-backing skip, not a compile error) after relocation, because ModuleFacadeRuntimeBacking's KOTLIN_VALUE_CLASS_MANGLED host-name scan keys off the emitted method's own name ('apply' post-relocation) instead of its real Kotlin name/jvmMethodName. This is a kettle-tasty-emitter defect (plan 02's/a future plan's domain), not a mapper defect; per the plan's own scope guard and step-4 instruction ('any JsonPrimitive hit is a measured deviation to report'), it is disclosed here and left unfixed. No committed test calls JsonPrimitive(Byte/Short/Int/Long), so nothing in this plan's own gate is affected."

requirements-completed: []

duration: ~2h (mostly real-library derivation + javap measurement runs)
completed: 2026-10-21
---

# Phase 95 Plan 03: Mapper post-pass -- re-home a class-named top-level factory onto its companion Summary

**Implemented `KotlinToScala3Mapper.relocateCompanionNamedFactories`, a module-wide post-pass that moves a
same-named top-level factory function onto its class's non-enum companion as `apply`; measured end to end
that `kotlinx.serialization.json.Json.Default` (bare reference and explicit import) now resolves against the
real derived jar, the builder's default forwarding is unaffected, and the companion-handle member-access
probe fails for the predicted, different reason (a member-less handle type), now pinned as a tripwire instead
of a value assertion.**

## What was done

### Task 1 -- RED: `CompanionFactoryRelocationTest.kt` (10 tests)

Pinned the post-pass contract against the unmodified mapper: a companion-named factory with a mixed
non-trailing/no-default signature, an `@JvmName`-renamed factory, an interface's companion, the facade's
other members surviving, two facades contributing the same erasure, a data class's synthesized `apply`
colliding with a facade factory, and an extension function staying put with a diagnostic -- plus three
negative controls (an enum, a companion-less class, a different-package same name) that were measured GREEN
on the unmodified engine.

Measured RED (JUnit XML, `kettle-mapper/build/test-results/test/TEST-dev.kettle.mapper.CompanionFactoryRelocationTest.xml`,
first run): `tests="10" failures="7"`. The 7 failures were exactly the 7 predicted tests (1, 2, 3, 4, 7, 8, 9
in the plan's own numbering); the 3 controls (5, 6, 10) passed on the first run with no literal correction
needed.

Commit: `f3193565` -- `test(mapper): pin re-homing of a class-named top-level factory onto its companion (failing)`

### Task 2 -- GREEN: `relocateCompanionNamedFactories`

`mapModule` now keeps each file's own mapped units (`perFile: List<Pair<KFileDecl, List<MappedUnit>>>`) and
threads them through the new post-pass instead of flattening directly. The post-pass:

1. Indexes every mapped unit carrying both a `classDef` and a non-enum `objectDef`, keyed by
   `Scala3SourceUnit.fullName`.
2. For every synthetic `$package` facade unit, walks its `methods` in order. A method whose
   `"$pkg.${m.name}"` matches a companion index entry, and that carries no receiver, no context
   parameters, isn't suspend, isn't an operator alias, isn't a copy overload, and isn't a value-class-
   mangled default, is moved onto that companion as `apply` -- `jvmMethodName = m.jvmMethodName ?: m.name`,
   `jvmOwnerInternalName = m.jvmOwnerInternalName.ifEmpty { facade.jvmFacadeInternalName }`,
   `jvmOwnerIsStatic = true`. Default-forward siblings move together with their full-arity def because they
   share the same Kotlin name and are therefore the same loop iteration's match.
3. Before appending, `JvmErasure.overloadKey` is checked against the companion's CURRENT method list (which
   already reflects any earlier facade's own relocation in the same module pass) -- a collision keeps the
   existing member and refuses the new one with a located `MEMBER_NAME_COLLISION`, never emitting a
   duplicate-erasure member.
4. An ineligible same-named method (extension receiver, context parameters, suspend, operator alias, or a
   value-class-mangled default) stays on the facade and is refused with a located diagnostic naming the
   specific reason.
5. A facade left with no methods, values, or type aliases after this pass is dropped entirely.

Measured GREEN: all 10 `CompanionFactoryRelocationTest` cases pass with zero test edits. Module-wide
`:kettle-mapper:test` (summed JUnit XML across all test classes): **398 tests, 0 failures.**
`git diff HEAD -- kettle-mapper/.../KotlinToScala3Mapper.kt` shows exactly one hunk, at `mapModule` plus the
new function appended after it -- `KFileDecl.map()`, `withCompanionHandle`, `mapObjectDef`, and
`resolveDefaultOverloadCollisions` are untouched (confirmed by inspecting the diff's hunk headers).

Commit: `a0d96922` -- `fix(mapper): re-home a class-named top-level factory onto its companion as apply`

### Task 3 -- measure end to end, javap, finalize the member-access probes

Ran both 95-01 contract classes with `~/.kettle/consumer-cache` cleared, one module per invocation:

**`CompanionFactoryRelocationAcceptanceTest` (synthetic `Cfg` fixture):** 7 of 8 tests passed on the first
run; the 8th (`a member of the companion reached through its handle`) failed with
`value tag is not a member of kettle.sample.Cfg.Default` -- exactly the sanctioned-branch shape the plan's
own premise note predicted. Converted to a tripwire (below), then 8/8 pass.

**`KotlinxSerializationJsonRealLibraryConsumerProofTest` (real jar):** 9 of 10 tests passed on the first run;
the 10th (`Json Default's own members are reachable through its handle`) failed with
`value configuration is not a member of kotlinx.serialization.json.Json.Default` -- again the exact sanctioned
fragment, not the collision fragment. Converted to a tripwire, then 10/10 pass.

#### RED(95-01) vs now, per test

| Test | 95-01 (RED) | Now (measured) |
|---|---|---|
| synthetic: bare qualified reference | RED (E134 fragment) | **GREEN** -- compiles and runs |
| synthetic: explicit import | RED (E051 fragment) | **GREEN** |
| synthetic: reduced-arity factory | GREEN | GREEN (unchanged) |
| synthetic: full-arity factory | GREEN | GREEN (unchanged) |
| synthetic: full-arity from the companion singleton | RED (E134 fragment) | **GREEN** |
| synthetic: member via handle (no `asInstanceOf`) | RED (E134 fragment, collision) | RED for a DIFFERENT reason (member-less handle) -> pinned as a tripwire |
| synthetic: enum control | GREEN | GREEN (unchanged) |
| synthetic: companion-less control | GREEN | GREEN (unchanged) |
| real jar: bare qualified reference | RED (E134) | **GREEN** |
| real jar: explicit import | RED (E051) | **GREEN** |
| real jar: member via handle | RED (E134, collision) | RED for a DIFFERENT reason (member-less handle) -> pinned as a tripwire |
| real jar: both builder arities | GREEN | GREEN (unchanged) |
| real jar: JsonPrimitive's companion `serializer()` | RED (E134, collision) | **GREEN** |
| real jar: JsonPrimitive factory (`JsonPrimitive("abc")`) | GREEN | GREEN (unchanged) |
| real jar: smoke call sites (forbidden-declaration guard) | GREEN | GREEN (unchanged; `Json$package$.Json` absent, `Json$.apply` absent from skips) |
| real jar: Json Default round-trips serializers | GREEN | GREEN (unchanged) |
| real jar: `JsonObject.get` (other phase, untouched) | GREEN | GREEN (unchanged) |
| real jar: sealed polymorphic round trip | GREEN | GREEN (unchanged) |

Both classes: **zero failures** after the two sanctioned tripwire conversions (8/8 and 10/10).

#### Sanctioned-branch tripwire conversions (the only edits to either test file)

Both probes were flipped from `assertTrue(result.success, ...)` + a value assertion to
`assertTrue(!result.success, ...)` + `assertTrue(result.output.contains(<measured fragment>), ...)`, keeping
the real call site and adding a "restore a real value assertion when this starts compiling" note, per the
test-authoring skill's tripwire-pinning rule. Tests renamed to state the pinned behaviour:
- `a member of the companion reached through its handle` -> `the companion handle's own static type does not
  expose the companion's members` (`CompanionFactoryRelocationAcceptanceTest.kt`)
- `Json Default's own members are reachable through its handle` -> `Json Default's handle type does not
  expose Json's members` (`KotlinxSerializationJsonRealLibraryConsumerProofTest.kt`)

`git diff <95-01 last commit 2541c6aa>..HEAD -- kettle-compiler-plugin/src/test kettle-testkit/src/test`
touches exactly these two tests and nothing else (confirmed by reading the diff and by the hunk count: one
hunk per file).

#### javap evidence (real derived jar, scratchpad path, reverted scratch test used to extract it)

`kotlinx.serialization.json.Json$`:
```
public kotlinx.serialization.json.Json apply(kotlinx.serialization.json.Json, kotlin.jvm.functions.Function1);
    invokestatic  Method kotlinx/serialization/json/JsonKt.Json:(Lkotlinx/serialization/json/Json;Lkotlin/jvm/functions/Function1;)Lkotlinx/serialization/json/Json;

public kotlinx.serialization.json.Json apply(kotlin.jvm.functions.Function1);
    invokestatic  Method kotlinx/serialization/json/JsonKt.Json$default:(Lkotlinx/serialization/json/Json;Lkotlin/jvm/functions/Function1;ILjava/lang/Object;)Lkotlinx/serialization/json/Json;

public kotlinx.serialization.json.Json$Default Default();
    getstatic     Field kotlinx/serialization/json/Json.Default:Lkotlinx/serialization/json/Json$Default;
```

`unzip -l <jar> | grep -F 'Json$package'` -> **empty** (no `Json$package` entry remains; the facade was fully
emptied and dropped, matching Task 1 test 2's "empty facade is removed" contract at module scale).

`javap -p 'kotlinx.serialization.json.JsonPrimitive$'`:
```
public kotlinx.serialization.KSerializer serializer();
public kotlinx.serialization.json.JsonPrimitive apply(java.lang.Boolean);
public kotlinx.serialization.json.JsonPrimitive apply(java.lang.Number);
public kotlinx.serialization.json.JsonPrimitive apply(java.lang.String);
public kotlinx.serialization.json.JsonNull apply(scala.runtime.Nothing$);
public kotlinx.serialization.json.JsonPrimitive$Companion Companion();
```
(4 of the 8 real factory overloads relocated and backed correctly; the other 4 -- see Deviations below.)

#### Skip/unsupported-list grep (real jar, GREEN run, `KotlinxSerializationJsonRealLibraryConsumerProofTest`'s own `derive()` system-out, 10-test run, `~/.kettle/consumer-cache` cleared)

- `Json$.apply` (excluding `JsonPrimitive$.apply`): **0 hits**
- `MEMBER_NAME_COLLISION`: **0 hits**
- `Json$package`: **0 hits**
- `JsonPrimitive$.apply`: **44 hits** (4 distinct skip lines, repeated once per `@TempDir`-scoped `derive()` call across the 10 `@Test` methods in this class) -- see Deviations.

#### Member-access measurement (final, from measurement, not prediction)

Both member-access probes now FAIL to compile, for a measured member-lookup reason distinct from the
name-collision fragment this plan fixes:
- Synthetic: `value tag is not a member of kettle.sample.Cfg.Default`
- Real jar: `value configuration is not a member of kotlinx.serialization.json.Json.Default`

Both are pinned as tripwires (not value assertions), per the sanctioned branch. The root cause (the
companion handle's static type, synthesized by `withCompanionHandle`, declares no members at all) is
out of this plan's scope by the plan's own stated premise note and scope guard.

Commit: `ada4e5d9` -- `test: pin the companion handle's member-less type, measured after the factory re-homing`

## Deviations from Plan

### 1. Sanctioned branch fired exactly as predicted (not a deviation from the plan's own instructions)

Both member-access probes hit the member-lookup failure the plan's premise note predicted, not the collision
fragment. Handled per the plan's own Task 3 step 3 instructions -- see above.

### 2. Measured, out-of-scope regression: 4 of `JsonPrimitive`'s 8 factory overloads lose their runtime
   backing after relocation (new finding, reported per Task 3 step 4's explicit instruction, not fixed)

**What was found:** `kotlinx.serialization.json.JsonElement.kt` declares 8 top-level `JsonPrimitive(...)`
factory overloads (`Boolean`, `Byte`, `Short`, `Int`, `Long`, `Float`, `Double`, `String`/`Number`/`Nothing`-ish
shapes against a companion `JsonPrimitive`). Four of them (`Byte`/`Short`/`Int`/`Long`) carry
`valueClassMangledHost = true` with no default parameter, so this plan's eligibility check (which only
excludes `valueClassMangledHost && defaultForward != null`) treats them as eligible and relocates them onto
the companion as `apply`.

Once relocated, `ModuleFacadeRuntimeBacking`'s `HostNameResolution.KOTLIN_VALUE_CLASS_MANGLED` branch
(`kettle-tasty-emitter/.../ModuleFacadeRuntimeBacking.kt:598-614`) scans the real host class for a method name
matching `"$name-*$hostDescriptor"`, where `name` is the **relocated Scala3DefDef's own emitted name**
(`"apply"`) rather than the original Kotlin name (`"JsonPrimitive"`) the real, name-mangled host method
(`JsonPrimitive-<hash>`) actually carries. The scan finds 0 candidates instead of exactly 1, and the forwarder
is silently skipped (confirmed: 4 skip lines, `kettle: kotlinx/serialization/json/JsonPrimitive$.apply -> a
name-mangled value-class method on kotlinx/serialization/json/JsonElementKt: expected exactly one method
matching 'apply-*(B|S|I|J)Lkotlinx/serialization/json/JsonPrimitive;', found 0: []; skipped`).

**Confirmed this is a real, measured regression, not pre-existing behaviour:** checked out
`kettle-mapper/.../KotlinToScala3Mapper.kt` at `199980b7` (this plan's own pre-fix base), cleared the
consumer cache, and re-derived the same jar -- the skip list was **empty** (all 8 `JsonPrimitive` overloads
backed correctly before this plan's fix). Restored the fix afterward and confirmed `git diff --stat` against
HEAD was empty for that file before re-deriving again to recapture the post-fix evidence above.

**Effect:** `kotlinx.serialization.json.JsonPrimitive(aByte: Byte)`,  `(aShort: Short)`, `(anInt: Int)`,
`(aLong: Long)` compile successfully against the derived TASTY (the companion `apply` overloads are declared)
but throw at the JVM link step (`AbstractMethodError`/`NoSuchMethodError`-shaped) if actually called, because
the class file backing those four specific overloads was never patched. The `Boolean`/`Number`/`String`
overloads (not value-class-mangled) are unaffected and correctly backed, confirmed by `javap -p` above and by
the passing `JsonPrimitive's companion serializer is reachable` / `the JsonPrimitive factory still builds a
primitive` tests (the latter calls the `String` overload, `JsonPrimitive("abc")`).

**Why this was not fixed here:** the defect is in `kettle-tasty-emitter`'s `ModuleFacadeRuntimeBacking`
(the `KOTLIN_VALUE_CLASS_MANGLED` host-name-scan key), not in `kettle-mapper`. This plan's own scope guard
states: *"`kettle-tasty-emitter/**` (plan 02 owns it; if Task 3 shows an emitter defect, STOP and report)"*,
and Task 3's own step 4 says: *"any JsonPrimitive hit is a measured deviation to report"* (not a blocker to
fix). No committed test in either suite calls `JsonPrimitive` with a `Byte`/`Short`/`Int`/`Long` argument, so
this plan's own gate (SERFIX-01, scoped to `Json` plus the `JsonPrimitive` generality probe's two already-
committed, already-passing tests) is unaffected. **This should be disclosed to the user as a candidate for a
follow-up fix** (the mechanism: use the Scala3DefDef's real Kotlin name/`jvmMethodName`, not its emitted
`name`, as the mangled-name scan key for any relocated member, not only a default forwarder).

### 3. Pre-existing, unrelated, uncommitted dirty state found in the working tree (not created or touched by
   this plan)

At the start of this plan's work, `git status --short` already showed uncommitted modifications to
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSidecarFormat.kt` and
`.../RuntimeBackingSpec.kt` (a `SidecarSuffixTag`/`parseSidecarSuffixes` refactor of the sidecar-format
tagged-suffix parsing, extending the pattern commit `b41af41f` introduced). This predates this plan's own
first commit, is confined to `kettle-tasty-emitter` (out of this plan's scope per its own scope guard), and
was confirmed to compile cleanly (`:kettle-tasty-emitter:compileKotlin` succeeded). It was left completely
untouched -- not staged, not committed, not reverted -- throughout this plan's work, per the standing
instruction never to discard uncommitted work. `git status --short` after this plan's final commit shows only
this pre-existing modification plus the five untracked phase directories this plan was told never to stage.

## Self-Check

- `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CompanionFactoryRelocationTest.kt` -- FOUND
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (relocateCompanionNamedFactories) -- FOUND, `grep -cF "relocateCompanionNamedFactories("` returns 2
- `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/CompanionFactoryRelocationAcceptanceTest.kt` (tripwire rename) -- FOUND
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxSerializationJsonRealLibraryConsumerProofTest.kt` (tripwire rename) -- FOUND
- Commit `f3193565` -- FOUND (`git log --oneline --all | grep f3193565`)
- Commit `a0d96922` -- FOUND (`git log --oneline --all | grep a0d96922`)
- Commit `ada4e5d9` -- FOUND (`git log --oneline --all | grep ada4e5d9`)
- `git diff --stat 79209c60..HEAD -- '*/src/main/*'` -- lists exactly `KotlinToScala3Mapper.kt`,
  `DefaultForwarderRuntimeBacking.kt`, `RuntimeBackingSpec.kt` (confirmed)
- `git status --short` -- only the pre-existing `kettle-tasty-emitter` dirty state (Deviation 3) and the five
  untracked phase directories remain; no scratch file from this plan's own work

## Self-Check: PASSED
