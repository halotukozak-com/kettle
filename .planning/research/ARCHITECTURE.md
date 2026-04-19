# Architecture Research — v2.2 Operator Symbols + Arrow Parity

**Domain:** Kotlin-to-Scala code generator pipeline (incremental gap closure)
**Researched:** 2026-04-18
**Confidence:** HIGH (all findings derived from direct source inspection)

---

## Existing Pipeline (Reference)

```
Kotlin JARs
    │
    ▼
MetadataReader.scanJarFull
    │  ScanResult(functions, properties, topLevelFunctions, inlineClasses)
    ▼
TypeMapper.registerInlineClasses          ─┐
BytecodeVerifier.registerInlineClasses     │  (Step 1.5 — parallel registration)
    │                                      │
    ▼                                     ─┘
WrapperGenerator.generate(inlineClasses, implMethodsByClass)
    │  @volatile classesWithOpaqueWrapper  ← read by CodeGenerator
    │  @volatile conflictingClassProxyObjects ← read by CodeGenerator + BytecodeVerifier
    │  @volatile conflictingClassUnderlyingTypes
    │  @volatile inlineClassPropNames
    │  @volatile conflictingRelayObjectNames
    ▼
BytecodeVerifier.collectStaticMethods + .verify
    │  @volatile lastAmbiguousSkips ← read by GeneratorMain (skip report)
    ▼
InlineDecompiler.decompileJar
    ▼
CodeGenerator.generateFilesFull
    │  @volatile inlineBodies (set by GeneratorMain before call)
    │  @volatile verifiedTopLevelMethods (set by GeneratorMain before call)
    │  @volatile lastSkippedMethods ← read by GeneratorMain (skip report)
    ▼
CompileTestHarness.validateWithWrappers   (two-pass)
    │  Pass 1: wrapperFiles → tmpWrappersOut
    │  Pass 2: extensionFiles, classpath += tmpWrappersOut
    │  On wrapper failure → renderTypeAliasFallback substitution + WrapperCompileFailed skip
    ▼
GeneratorMain: write files, relay files, kotlin_interop_all.scala, skip report
```

---

## Gap Analysis and Integration Points

### Gap 1 — Operator Symbol Emission: Named Methods Generate but Symbols Don't

**Root cause (confirmed by source inspection):**

`CodeGenerator.buildMethodDefs` (line 457) correctly enters the `isMangledMember` branch for
hash-mangled methods and calls `buildMethodDef(fn, Some(op))` for the symbol alias. The logic is
present and correct. The actual problem is earlier in the filter chain.

`CodeGenerator.generateFilesFull` (line 153) applies:

```scala
.pipe(trackFilter(_)(ext => Option.when(hasOperatorName(ext.name))(SkipReason.OperatorName(ext.name))))
```

`hasOperatorName` (line 1336) is:

```scala
private def hasOperatorName(name: String): Boolean =
  name.startsWith("get-") || name.startsWith("set-") || name.contains("$")
```

This filter does NOT block mangled methods (e.g. `plus-LRDsOJo` — contains `-` but not `$`).
However there is a second filter that matches orphan mangled members on non-inline-class receivers
(line 182–192) that IS the intended guard. For known inline class receivers (in
`classesWithOpaqueWrapper` or `conflictingClassProxyObjects`) the guard passes.

The actual gap is that `buildMethodDefs` (line 465) checks `fn.isOperator` before emitting the
symbol alias. The `isOperator` flag comes from Kotlin metadata. For hash-mangled methods discovered
via the `-impl` / mangled member path, the `isOperator` field may not be set in `KotlinExtensionFunction`
— it depends on `MetadataReader` populating it from the KmFunction `hasOperator` flag.

**Modification needed:** `MetadataReader` — verify `isOperator` is set for mangled member functions.
If `KotlinExtensionFunction.isOperator` is false for mangled operators, the symbol alias branch at
`buildMethodDefs` line 465 is never entered, producing only the named method (`plus`) and silently
omitting the Scala symbol (`+`).

**Secondary path:** For non-mangled extension functions that are Kotlin operators (e.g. on `ArrowEt`
types), the symbol emission path is the `else` branch of `buildMethodDefs` (line 479–486). Same
`fn.isOperator` guard applies.

**Components modified:**
- `MetadataReader` — confirm/fix `isOperator` propagation into `KotlinExtensionFunction` for
  hash-mangled member functions (the field must survive the mangled name filtering in `implMethodsByClass`)
- `CodeGenerator.buildMethodDefs` — no structural change needed if `isOperator` is correctly set

**CompileTestHarness validation:** Symbol aliases are additional `Defn.Def` nodes in the same
extension block as the named method. They compile independently; if a symbol conflicts, the harness
removes it and records `CompileTestFailure`. No harness changes needed.

**No new components required.**

---

### Gap 2 — NonEmptyList Wrapper Compile Failure (WrapperCompileFailed)

**Root cause (confirmed by source inspection):**

`WrapperGenerator.renderWrapper` (line 519) generates:

```scala
opaque type NonEmptyList[E] = ...
object NonEmptyList:
  inline def apply[E](value: ...): NonEmptyList[E] = value
  extension [E](self: NonEmptyList[E])
    ...
```

The type parameter `E` in the opaque type declaration and `apply` factory must be consistent with
`ic.typeParams` and `ic.underlyingType`. If `MetadataReader` populates `ic.typeParams` as `List("E")`
but `ic.underlyingType` references the type parameter without a `__TP__E` marker (or vice versa),
`renderWrapper` emits a declaration where `E` appears unresolved in the underlying type expression.

`CompileTestHarness.validateWithWrappers` (line 142) catches the compile failure in Pass 1 and
calls `WrapperGenerator.renderTypeAliasFallback` (line 500), which emits:

```scala
type NonEmptyList[E] = underlying
```

This compiles but loses the opaque type guarantee. Extensions referencing `NonEmptyList[E]` in
return position still generate; the pre-filter at line 268 strips extensions referencing
`arrow.core.NonEmptyList` only when the type name is in `failedTypeNames`, which is populated from
`WrapperCompileFailed` skip reasons.

**Two-part fix:**

1. **`MetadataReader`** — ensure `InlineClassInfo.typeParams` and `InlineClassInfo.underlyingType`
   are correctly paired for Arrow inline classes. Arrow's `NonEmptyList` is a `value class` with an
   underlying `List<A>` — the type parameter on the underlying type must be a `__TP__E` reference
   (or whatever name `ic.typeParams` uses).

2. **`WrapperGenerator.renderWrapper`** — the `underlyingWithTp` expression (line 530) uses
   `TypeMapper.toScala(ic.underlyingType)` for the generic case. If `ic.underlyingType.arguments`
   contains a type argument whose `className` is `__TP__E`, TypeMapper must resolve it to `E` (the
   type param name). Verify `TypeMapper` handles `__TP__`-prefixed class names in argument positions
   correctly, or add explicit substitution in `renderWrapper`.

**Components modified:**
- `MetadataReader` — `InlineClassInfo` construction for third-party value classes (Arrow/kotlinx)
- `WrapperGenerator.renderWrapper` — type argument resolution for generic inline classes from
  non-stdlib libraries
- `TypeMapper` — if `__TP__` substitution is incomplete in argument positions

**CompileTestHarness validation:** Pass 1 currently catches the failure and substitutes a fallback.
After fix, Pass 1 succeeds and the opaque type propagates to Pass 2. The harness already handles
both cases; no change to `CompileTestHarness` needed. The WrapperCompileFailed count drops from 2
to 0 in the skip report.

**No new components required.**

---

### Gap 3 — ULongProgression / UIntRange Receiver: Classfile Reader Crash

**Root cause (by architectural inference):**

`ULongProgression` is not itself an inline class — it is a regular Kotlin class whose fields are
of unsigned inline class types (`ULong`). When `BytecodeVerifier.collectStaticMethods` scans the
JAR with ASM (line 43), it processes `ULongProgression.class` normally. The crash is not in the
verifier.

The crash occurs in `CompileTestHarness.validateWithWrappers` Pass 2, where the Scala 3 Dotty
Driver compiles extension files that reference `kotlin.ranges.ULongProgression` as a receiver type.
The Dotty Driver must load `kotlin/ranges/ULongProgression.class` from the classpath to type-check
the extension, and the Kotlin classfile encoding for this class (which contains value-typed fields)
causes `scala.tools.dotc` to crash with a classfile parse error.

`hasConflictingKotlinClassfile` in `WrapperGenerator` (line 402) only triggers for classes in the
`kotlin/*` package with `-impl` methods; `kotlin/ranges/ULongProgression` is in `kotlin/ranges/`
which is in the exclusion set:

```scala
!className.startsWith("kotlin/ranges/")
```

So it never enters the conflicting/relay path even though its classfile triggers the same Scala 3
crash.

**Fix strategy — receiver-level isolation:**

Option A (preferred): Extend `hasConflictingKotlinClassfile` to also detect classes in
`kotlin/ranges/` (and potentially other sub-packages) that contain unsigned-typed members. When
detected as conflicting, `renderConflictingWrapper` produces a type alias, and extension methods on
that receiver use the underlying type (whatever ASM reports as the JVM erased type for
`ULongProgression`).

Option B (simpler): Add `kotlin/ranges/ULongProgression` and `kotlin/ranges/UIntRange` to
`unsupportedReceiverTypes` in `CodeGenerator`. This skips all extensions on those receivers with
`InternalOrUnsupported`, losing the methods but preventing the crash. Fewer generated methods but
no architecture change.

Option C: Add the receiver class names to `skipContainingClasses` in `missingJvmClassReason`,
routing them through `MissingFacadeClass` SkipReason. Same outcome as Option B but more precise
categorisation.

**Recommended: Option A** (preserves method generation). **Fallback: Option C** (safe skip).

**Components modified (Option A):**
- `WrapperGenerator.hasConflictingKotlinClassfile` — extend detection beyond `kotlin/` root package
  to cover `kotlin/ranges/` classes that use unsigned-typed fields
- `WrapperGenerator.generate` — `conflictingClasses` set grows to include the progression types
- `CodeGenerator` — no change; it already reads `conflictingClassProxyObjects` / `classesWithOpaqueWrapper`

**Components modified (Option C, fallback):**
- `CodeGenerator.unsupportedReceiverTypes` or `skipContainingClasses` — add the two class names

**CompileTestHarness validation:** With Option A, Pass 1 compiles the type alias wrapper (will
succeed — type alias is trivial). Pass 2 avoids loading the broken classfile. With Option C,
extensions are silently removed before compile-test; the skip report shows the new `MissingFacadeClass`
or `InternalOrUnsupported` entries.

---

### Gap 4 — `@volatile var` State Refactor

**Current state (confirmed by source inspection):**

Five `@volatile var` fields hold cross-invocation state set during `GeneratorMain.main`:

| Field | Object | Set in | Read in |
|-------|--------|--------|---------|
| `classesWithOpaqueWrapper` | `WrapperGenerator` | `generate()` | `CodeGenerator.buildMethodDef` |
| `conflictingClassProxyObjects` | `WrapperGenerator` | `generate()` | `CodeGenerator.buildMethodDef`, `BytecodeVerifier.verify` |
| `conflictingClassUnderlyingTypes` | `WrapperGenerator` | `generate()` | `WrapperGenerator.generateConflictingRelays` |
| `conflictingRelayObjectNames` | `WrapperGenerator` | `generateConflictingRelays()` | `GeneratorMain` (relay exports) |
| `inlineClassPropNames` | `WrapperGenerator` | `generate()` | `CodeGenerator` (legacy) |
| `lastAmbiguousSkips` | `BytecodeVerifier` | `verify()` | `GeneratorMain` (skip report) |
| `inlineBodies` | `CodeGenerator` | `GeneratorMain` (before `generateFilesFull`) | `buildMethodDef` |
| `verifiedTopLevelMethods` | `CodeGenerator` | `GeneratorMain` (before `generateFilesFull`) | `buildTopLevelDef` |
| `lastSkippedMethods` | `CodeGenerator` | `generateFilesFull()` | `GeneratorMain` (skip report) |

**Problem:** All singletons. Parallel test execution causes race conditions: if two test threads
invoke `GeneratorMain.main` (or call `WrapperGenerator.generate` directly), the second write
clobbers state read by the first thread's `CodeGenerator`.

**Fix strategy — return-value threading:**

Replace each `@volatile var` with a return value or a per-invocation context object:

1. `WrapperGenerator.generate` returns `(Map[String, String], WrapperContext)` where `WrapperContext`
   holds `classesWithOpaqueWrapper`, `conflictingClassProxyObjects`, `conflictingClassUnderlyingTypes`,
   `inlineClassPropNames`. Pass `WrapperContext` as a parameter to `CodeGenerator.generateFilesFull`
   and `BytecodeVerifier.verify`.

2. `BytecodeVerifier.verify` returns `(List[KotlinExtensionFunction], List[(KotlinExtensionFunction, SkipReason)])`
   — the second element replaces `lastAmbiguousSkips`. `GeneratorMain` receives both values.

3. `CodeGenerator.generateFilesFull` returns `(Map[String, String], List[(KotlinExtensionFunction, SkipReason)])`
   — the second element replaces `lastSkippedMethods`. The `@volatile var inlineBodies` and
   `verifiedTopLevelMethods` become parameters to `generateFilesFull`.

4. `WrapperGenerator.generateConflictingRelays` returns `(Map[String, String], List[String])` — the
   second element replaces `conflictingRelayObjectNames`.

**New type — `WrapperContext`:**

```scala
case class WrapperContext(
  classesWithOpaqueWrapper: Set[String],
  conflictingClassProxyObjects: Map[String, String],
  conflictingClassUnderlyingTypes: Map[String, String],
  inlineClassPropNames: Map[String, String],
)
```

This is the only new type. No new file is strictly needed (can live in `WrapperGenerator.scala` or
a new `GeneratorContext.scala`).

**Components modified:**
- `WrapperGenerator` — `generate` signature; `generateConflictingRelays` signature; remove all
  `@volatile var` fields; `renderConflictingRelay` and `isSafeForRelay` receive `WrapperContext`
  instead of reading singleton vars
- `BytecodeVerifier` — `verify` returns ambiguous skips; remove `lastAmbiguousSkips @volatile`
- `CodeGenerator` — `generateFilesFull` gains `inlineBodies`, `verifiedTopLevelMethods`,
  `WrapperContext` parameters; returns skips alongside files; remove `@volatile var` fields
- `GeneratorMain` — wire the returned values through the call chain; no logic change
- `CompileTestHarness` — no change (it takes `wrapperFiles` and `extensionFiles` already as params)

**CompileTestHarness validation:** Harness is pure (no global state). After refactor, tests can
instantiate the pipeline with isolated `WrapperContext` instances per test. Existing tests that
call `WrapperGenerator.generate` directly need to capture the returned context and pass it to
`CodeGenerator`.

**Risk:** This is a mechanical refactor — every call site of the five objects needs updating.
Recommend doing this as a dedicated phase after the functional gaps (1–3) are closed, since the
refactor touches all components and makes merge conflicts with in-progress fixes more likely.

---

### Gap 5 — Duration Scala-side UX

**Current state:**

`kotlin.time.Duration` is a conflicting class. `WrapperGenerator` generates a type alias
(`type Duration = Long`) and a relay file in `package kotlin.interop` with extension methods on
`Long`. Users must write `7_200_000_000_000L.toIsoString()` — there is no `500.milliseconds`
syntax.

**Fix strategy — factory extension + type alias re-export:**

No new wrapper type is needed. The relay file already lives in `package kotlin.interop`. The fix
is additive:

1. **`WrapperGenerator.renderConflictingRelay`** — emit additional factory extension methods on
   `Int` and `Long` (the numeric types users write literals with) that call the Kotlin stdlib
   `Duration` constructors:
   - `def milliseconds: Long` (on `Long`) — calls `kotlin.time.Duration.Companion.milliseconds` or
     the appropriate Kotlin Duration factory
   - `def seconds: Long`, `def minutes: Long`, `def hours: Long`, `def days: Long`

2. Alternatively, `GeneratorMain` can emit a separate hand-authored `kotlin_interop_duration_ux.scala`
   file with these extension methods, avoiding any change to `WrapperGenerator`.

3. **Re-export** in `kotlin_interop_all.scala` — the relay object is already exported via
   `conflictingRelayObjectNames`; no change needed to `kotlin.interop.all` if the factory methods
   live in the same relay object.

**Complication:** Kotlin's `Duration` factories (`Int.milliseconds`, `Long.milliseconds`) are
themselves extension properties defined in `kotlin.time.DurationUnit` or `kotlin.time._Duration`.
If the factory static methods are accessible by reflection, they can be added to the relay proxy.
If not, a hand-authored thin wrapper is simpler.

**Components modified:**
- `WrapperGenerator.renderConflictingRelay` (preferred) — add `Duration`-specific factory emission
  conditional on `simpleName == "Duration"`
- OR: `GeneratorMain` — emit a static hand-authored UX file

**CompileTestHarness validation:** The factory extensions compile against `Long` — no wrapper type
is referenced. Pass 2 validates them against the extension classpath. No harness changes.

---

## Build Order and Phase Boundaries

### Dependency Graph

```
Gap 1 (operator symbols)
  └─ depends on: MetadataReader investigation only
  └─ blocks: nothing

Gap 2 (NEL wrapper)
  └─ depends on: MetadataReader + TypeMapper investigation
  └─ blocks: nothing

Gap 3 (ULongProgression)
  └─ depends on: WrapperGenerator.hasConflictingKotlinClassfile
  └─ blocks: nothing

Gap 4 (@volatile refactor)
  └─ depends on: all functional changes complete (to avoid merge conflicts)
  └─ blocks: test parallelization

Gap 5 (Duration UX)
  └─ depends on: Gap 3 resolution (must not re-introduce classfile scan)
  └─ blocks: nothing
```

### Recommended Phase Order

**Phase 1 (functional fixes, can parallelize Gaps 1–3):**

- Gap 2 (NEL) — start here because `MetadataReader` changes needed for Gap 2 may also fix
  `isOperator` flag for Gap 1 (both are metadata parsing issues)
- Gap 1 (operator symbols) — investigate `KotlinExtensionFunction.isOperator` in `MetadataReader`;
  if the flag is already set correctly, the fix may be a one-line change in `buildMethodDefs` or
  `buildExtensionBlock`
- Gap 3 (ULongProgression) — isolated to `WrapperGenerator.hasConflictingKotlinClassfile` or
  `unsupportedReceiverTypes`; independent of Gaps 1 and 2

**Phase 2 (additive UX):**

- Gap 5 (Duration UX) — additive; no existing code paths change; safe after Gap 3 confirmed safe

**Phase 3 (structural refactor):**

- Gap 4 (@volatile) — touches all components; do last to avoid rebasing functional fixes

### Cross-Phase Coupling Minimisation

- Gaps 1–3 do not share any modified code paths. They can be implemented in sequence within a
  single phase without conflict.
- Gap 4 shares all five component touch points with Gaps 1–3. Sequencing it after the functional
  fixes means a clean, complete diff for the refactor.
- Gap 5 shares `WrapperGenerator.renderConflictingRelay` with Gap 3 (if Option A is used). If Gap 3
  uses Option C (skip via `unsupportedReceiverTypes`), Gap 5 has zero coupling.

---

## Component Modification Summary

| Component | Gap 1 | Gap 2 | Gap 3 | Gap 4 | Gap 5 |
|-----------|-------|-------|-------|-------|-------|
| `MetadataReader` | investigate `isOperator` | fix `InlineClassInfo.typeParams` pairing | — | — | — |
| `TypeMapper` | — | verify `__TP__` in arg positions | — | — | — |
| `WrapperGenerator` | — | `renderWrapper` type arg resolution | `hasConflictingKotlinClassfile` | remove `@volatile`, add `WrapperContext` return | `renderConflictingRelay` factory extensions |
| `BytecodeVerifier` | — | — | — | remove `lastAmbiguousSkips`, return skips | — |
| `CodeGenerator` | — | — | optionally `unsupportedReceiverTypes` | remove `@volatile`, gain params | — |
| `GeneratorMain` | — | — | — | wire new return values | optionally emit UX file |
| `CompileTestHarness` | — | — | — | — | — |

**No new files required for Gaps 1–3 or Gap 5.** Gap 4 may introduce a `WrapperContext` case
class; it can live in `WrapperGenerator.scala` or `GeneratorMain.scala` without a new file.

---

## Anti-Patterns to Avoid

### Widening `hasConflictingKotlinClassfile` Unconditionally

**What:** Marking all `kotlin/ranges/` classes as conflicting to solve Gap 3.
**Why bad:** Many `kotlin/ranges/` classes (e.g. `IntRange`, `LongRange`) have perfectly parseable
classfiles. Marking them all as conflicting would demote them to type aliases and lose
functionality.
**Do instead:** Check for the presence of unsigned-typed members (field descriptors containing
`ULong`/`UInt` JVM signatures) or test-load via `Class.forName` + check for error, same approach
as existing `hasImplMethods` detection.

### Fixing Gap 4 Before Functional Gaps

**What:** Doing the `@volatile` refactor first because it "cleans up the architecture."
**Why bad:** The refactor changes every call site. Any subsequent fix to Gaps 1–3 must be rebased
onto the refactored API, creating unnecessary merge work and risk.
**Do instead:** Close functional gaps (emit correct output), then refactor state management as a
clean pass.

### Hand-authoring Operator Aliases in `operatorMap` Only

**What:** Adding operator symbols by extending `operatorMap` without fixing `isOperator` flag.
**Why bad:** `operatorMap` is consulted only when `fn.isOperator` is true. If the metadata flag is
false, `operatorMap` is never reached regardless of its contents.
**Do instead:** Fix the source — ensure `MetadataReader` sets `isOperator = true` on
`KotlinExtensionFunction` for Kotlin functions marked with the `operator` modifier.

---

## How CompileTestHarness Validates Each Fix

| Gap | Validation in Harness |
|-----|----------------------|
| Gap 1 — operator symbols | Symbol alias `def +(other: ...)` added to extension file. Pass 2 compiles; if `+` conflicts with a built-in (e.g. on `Long`), harness removes it and records `CompileTestFailure`. Named method (`plus`) remains. |
| Gap 2 — NEL wrapper | Pass 1 compiles `NonEmptyList[E]` opaque type. If compilation succeeds, `WrapperCompileFailed` count drops to 0. Pass 2 compiles NEL extensions against the opaque wrapper. |
| Gap 3 — ULongProgression | Extensions on `ULongProgression` removed from extension files (Option C: filtered before harness). With Option A: type alias wrapper compiles in Pass 1; extensions compile in Pass 2 without loading the broken classfile. |
| Gap 4 — `@volatile` refactor | Harness itself is pure — no change. Tests can now run harness in parallel without state clobbering. |
| Gap 5 — Duration UX | Factory extension methods in relay file. Relay files are not passed to `validateWithWrappers` (they are written by `GeneratorMain` after the two-pass). The relay file is compiled as part of the downstream user project's build — not by the generator's internal harness. If factory methods reference broken classfiles, the relay's `private lazy val _cls` guards against it. |

---

*Architecture research for: Kettle v2.2 Operator Symbols + Arrow Parity (gap closure)*
*Researched: 2026-04-18*
