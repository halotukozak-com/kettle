# Phase 115: FunctionMapping.kt Decomposition - Research

**Researched:** 2026-11-04
**Domain:** Internal Kotlin refactor — decomposing one large function in Kettle's Kotlin→Scala3 mapper (`kettle-mapper`), zero behavior change
**Confidence:** HIGH (every finding below is verified by direct source read, not training-data recall; this is a pure-refactor phase in a closed codebase, no external library research applies)

## Summary

`KFunctionDecl.toScala3` in `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` spans **lines 50-563** (signature at 50-54, body 55-563), exactly matching the seeding audit's line numbers — Phase 114 did not touch this file, so the audit's citations are still accurate today. The audit's 8 named helper groups also match the current file's structure exactly, line-for-line.

The decomposition is mechanically similar to a real precedent already in this repo (commit `37cb0b30`, "split `Scala3TreePickler.defDef` into focused helpers") and a smaller one in the exact same file family (`58ed5f75`, "extract `isJvmPubliclyVisible` helper in `ClassDefMapping`"). Both establish the house idiom: extract computation into named `private fun` (top-level, file-scoped, not members of a class — `FunctionMapping.kt` has no class), called from the orchestrating function in the **exact same sequence** as the original `val` declarations, because this mapper's control flow depends on *evaluation order* (diagnostic-reporting order via `mapper.unsupported`, intern-order elsewhere in the pipeline) not just final values.

**Two genuine hazards make this phase harder than a typical "extract method" refactor, and must shape the plan:**

1. **A real non-local `return` sits inside the audited `synthesizeDefaultOverloads` span (line 402, `return [primary]`).** Because `toScala3`'s body is wrapped in `nullable { context(location) { ... } } .orEmpty()`, and both `nullable` and the stdlib `context(...)` helper are `inline`, that `return` is a **non-local return straight out of `toScala3` itself** — it skips `.orEmpty()`, the operator-alias/JvmName-alias synthesis, and the final `resolveDefaultOverloadCollisions` call entirely. If this line is moved into an ordinary (non-inline) extracted function, the same `return` keyword becomes an *ordinary local return from that helper*, silently changing behavior: the short-circuit would stop happening, and the caller would go on to run alias synthesis + collision resolution it used to skip. The short-circuit check (`if (contextParams.isNotEmpty()) return [primary]`) must stay written directly inside `toScala3`'s own inlined body, not inside any extracted helper function.

2. **A naming collision between two different values both informally called `valueClassMangledHost`.** The *local variable* `valueClassMangledHost` (line 179, broad: true if return, receiver, or any parameter value-class-erases) is a **different value** from the `Scala3DefDef.valueClassMangledHost` *constructor field* (line 385, populated from `realHostNameMangled`, the narrower receiver/parameter-only local). `synthesizeOperatorAlias`'s gating condition (line 501) reads the **broad local**, not `primary.valueClassMangledHost`. An extraction that has `synthesizeOperatorAlias` read `primary.valueClassMangledHost` instead of threading the broad local in explicitly would silently admit an operator alias for a function whose *return type only* value-class-erases — a real behavior change the test suite may or may not catch depending on fixture coverage. `synthesizeJvmNameAlias`'s condition (line 550) uses `realHostNameMangled`, which *does* equal `primary.valueClassMangledHost` — reading the field there is safe, but threading the same named local explicitly is clearer and avoids relying on a reader correctly telling these two cases apart.

**Primary recommendation:** Extract all 8 groups as top-level `private fun` in `FunctionMapping.kt` (matching the `isJvmPubliclyVisible`/`defDef`-split precedent), bundle `erasePrimarySignature`'s 7 outputs into one small private result data class (it is the only group with enough outputs that positional threading would be unreadable), keep the `contextParams.isNotEmpty()` short-circuit `return` physically inside `toScala3`'s own body, and explicitly thread the broad `valueClassMangledHost` local (not `primary.valueClassMangledHost`) into `synthesizeOperatorAlias`. Call every helper from `toScala3` in the exact original sequence. Gate with `:kettle-mapper:test` (the function's own, direct, hand-built-fixture suite) plus `:kettle-compiler-plugin:test` and `:kettle-tasty-emitter:test` (both real downstream consumers of this mapper), each as a fresh-vs-HEAD before/after diff per this repo's own `kettle-gradle-build-hygiene` protocol.

## User Constraints

No `CONTEXT.md` exists yet for Phase 115 (not yet run through `/gsd:discuss-phase`). No locked decisions or discretion areas to copy. The phase's scope is instead fixed by `REQUIREMENTS.md`'s `REFACTOR-01` entry and `ROADMAP.md`'s phase description (both quoted in `<phase_requirements>` below) — treat those as the binding constraint set.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| REFACTOR-01 | `KFunctionDecl.toScala3` (`kettle-mapper/.../FunctionMapping.kt`, ~510 lines) is split into named helper functions by cohesive group (refusal gates, signature erasure, direct-result-bridge detection, compounding-shape refusals, primary DefDef construction, default-overload synthesis, operator-alias synthesis, JvmName-alias synthesis), with zero behavior change. | This document's "Exact Current Structure" and "The 8 Helper Groups" sections give the verified line ranges, inputs/outputs, and data dependencies for every one of the 8 named groups, plus the two hazards (non-local return, variable-name collision) that a naive extraction would get wrong. |

## Exact Current Structure

**File:** `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt`
**Function:** `context(mapper: KotlinToScala3Mapper) internal fun KFunctionDecl.toScala3(ownerFullName: Name, jvmOwnerIsStatic: Boolean = true, ownerIsValueClass: Boolean = false): List<Scala3DefDef>`
**Span:** lines 50 (context annotation) through 563 (closing `.orEmpty()`) — doc comment at 30-49 is separate and stays put. Body (`= nullable { context(location) { ... } }.orEmpty()`): lines 55-563.

Confirmed by a full read of the file (not re-derived from the audit): every one of the audit's 8 line ranges matches the current file exactly, because no phase has touched `FunctionMapping.kt` since the audit (`git log` shows the file untouched since well before Phase 114's dedup work, which only touched `ClassNames.kt`/`DerivedJarAssembler.kt`-family files).

### Call sites — multiple, all internal to `kettle-mapper`

`KFunctionDecl.toScala3` is called from **5 sites**, all inside `kettle-mapper` itself, always as `it.toScala3(...)` over a `functions.asSequence().filter { it.visibility == KVisibility.PUBLIC }` chain:

| File | Line | Context |
|------|------|---------|
| `ClassDefMapping.kt` | 381 | `KClassDecl.mapEnumClass` — enum root's own methods |
| `ClassDefMapping.kt` | 431 | `mapDataClassCompanion` — companion's own methods |
| `ClassDefMapping.kt` | 731 | `KClassDecl.mapClassDef` — a root class's own methods |
| `ClassDefMapping.kt` | 997 | `mapObjectDef` — an object's own methods |
| `ModuleMapping.kt` | 419 | `KFileDecl.toScala3` — file-facade top-level functions |

**Implication:** the refactor is purely internal to `toScala3`'s own body. None of these 5 call sites, and no code outside `kettle-mapper`, needs to change — the function's own signature and return type are untouched. The "multiple call sites" fact matters only for scoping the before/after test gate (see Validation Architecture below): a regression in the decomposed function can surface through any of the 4 `ClassDefMapping.kt` routings or the `ModuleMapping.kt` file-facade routing, so `kettle-mapper`'s own test suite (which covers all 5 routings — see `DefaultArgumentMappingTest`'s `mapHolder`/`mapHolderWithFunctions`/`mapAbstractHolder` helpers) is the right first-line gate, not just a function-specific test.

## The 8 Helper Groups

All 8 names and line ranges come from `.planning/research/v2.10-cleanup-audit.md §1.1`; this research re-verified every boundary against the current file (confirmed exact) and additionally traced every group's actual inputs/outputs and cross-group data dependencies, which the audit did not do (the audit's own job was finding the groups, not designing their signatures).

### 1. `refuseUnsupportedShapes` — lines 59-114
**Refuses:** reified type parameter (59-76), static-only value-class member with no dispatchable twin (78-88), out-of-scope parameter kinds / context-receiver-or-raise (99-106), non-identifier name (107-114).
**Side computation embedded in this span (NOT a refusal):** `mappedTypeParams` (lines 96-98) — `typeParameters.map { it.toScala3(fullName, ownerIsMethod = true).nn() }`. This is a genuine **output**, needed later by `buildPrimaryDefDef` (line 378, `typeParams = mappedTypeParams`). A helper literally named `refuseUnsupportedShapes` that returns `Unit` would lose this value. **Either** rename/reshape the helper to return `mappedTypeParams: List<Scala3TypeParam>` after performing its refusals (so it is simultaneously a gate and a mapper), **or** split `mappedTypeParams`'s computation out as its own one-line statement left inline in `toScala3`, with the helper covering only the 4 refusal blocks. Both are zero-behavior-change; the first keeps closer to the audit's named grouping, the second is more honestly named. State the choice explicitly in the plan rather than silently picking one.
**Inputs:** `this: KFunctionDecl`, `fullName: Name`, `ownerIsValueClass: Boolean`.
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)` (every refusal here calls `mapper.refuseAndAbort`, which itself requires `context(_: BreakContext, location: KSourceLocation)` — see "Context-Parameter Threading" below).
**Dependency:** none on other groups — can run first, exactly as today.

### 2. `erasePrimarySignature` — lines 116-247
**Computes:** `erasedReturn` (120, + refusal 122-124 if unrepresentable), `contextParams` (126-144, with its own non-identifier-name and unrepresentable-type refusals), `erasedReceiver`/`receiverParam` (146-177, with receiver-unrepresentable and receiver-name-collision refusals), `valueClassMangledHost` (broad local, 179 + mutated at 191/199), `realHostNameMangled` (184 + mutated at 192/200), `params: List<Scala3Param>` (185-247, with vararg-position, value-class-erased-vararg, and vararg-primitive-element refusals).
**7 outputs** — by far the largest output surface of any group. **Recommendation:** bundle into one small private result type, e.g.:
```kotlin
private data class ErasedPrimarySignature(
    val erasedReturn: Scala3TypeRef?,
    val contextParams: List<Scala3Param>,
    val receiverParam: Scala3Param?,
    val valueClassMangledHost: Boolean,
    val realHostNameMangled: Boolean,
    val params: List<Scala3Param>,
)
```
(`erasedReceiver` itself is consumed only inside this group to build `receiverParam`/`valueClassMangledHost`/`realHostNameMangled` — it does not need to leave the group; verify this with a grep of `erasedReceiver` usages after extraction, since a missed use would otherwise compile-fail loudly, not silently.)
**Inputs:** `this: KFunctionDecl`, `fullName: Name`.
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)`.
**Dependency:** none on other groups.

### 3. `computeDirectResultBridges` — lines 249-274
**Computes:** `directBridgeReturn` (256), `directBridgeParamIndices` (257-266), `directBridgeReceiver` (271-274).
**Inputs:** `this: KFunctionDecl` only (`isAbstract`, `returnType`, `valueParameters`, `extensionReceiver` are all receiver properties — no threaded inputs needed at all).
**Context needed:** none (no refusals, no mapper/BreakContext/location use) — can be a plain `private fun KFunctionDecl.computeDirectResultBridges(): DirectResultBridges` with **no context parameters**, the simplest of the 8.
**Dependency:** **independent of `erasePrimarySignature`** — reads the function's *original* `KTypeRef`s (pre-erasure), not the erased `Scala3TypeRef`s that group produces. Confirms the task prompt's open question: this group does **not** need `erasePrimarySignature`'s output.

### 4. `refuseCompoundingShapes` — lines 276-335
**Refuses:** value-class-mangled-host + default parameter (276-288), suspend + default parameter (290-304), suspend + value-class-mangled-host (306-323), value-class-mangled-host + type-parameter return (325-335).
**Inputs:** `this: KFunctionDecl`, `fullName: Name`, **`valueClassMangledHost: Boolean`** (the broad local from group 2 — a genuine sequential dependency).
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)`.
**Dependency:** depends on `erasePrimarySignature`'s `valueClassMangledHost` output. Must run after group 2.

### 5. `buildPrimaryDefDef` — lines 337-393
**Does three things, not one** (the audit's name undersells it): a name-collision refusal between context params and receiver/own params (340-349), computing `trailingUsingParam`/`valueClassMemberBridge` plus one more refusal for the latter (351-366), and finally constructing the `Scala3DefDef` (368-393).
**Inputs needed:** `mappedTypeParams` (group 1), the full `erasePrimarySignature` result (`receiverParam`, `contextParams`, `params`, `erasedReturn`, `realHostNameMangled`), the full `computeDirectResultBridges` result (`directBridgeReturn`, `directBridgeParamIndices`, `directBridgeReceiver`), plus `jvmOwnerIsStatic` (the function parameter) and `this: KFunctionDecl` for everything else (`isAbstract`, `ownerIsValueClass`, `hasDispatchableTwin`, `jvmOwnerInternalName`, `jvmMethodName`, `isSuspend`, `returnType`, `name`).
**Output:** `primary: Scala3DefDef`, plus the newly-computed `valueClassMemberBridge: Boolean` (needed later by both alias-synthesis groups) — **2 outputs**, not 1.
**Context needed:** `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)`.
**Dependency:** the single most dependency-heavy group — confirms the task prompt's hypothesis exactly. Needs outputs from groups 1, 2, and 3. Recommend passing the two bundled result objects from groups 2/3 rather than their individual fields, to keep the parameter list from growing past ~6-7 positional arguments.

### 6. `synthesizeDefaultOverloads` — lines 395-483 **(the non-local-return hazard — read "Common Pitfalls" below before extracting this one)**
**Logic:** if `contextParams.isNotEmpty()`, short-circuit the *whole `toScala3` function* to `[primary]` (line 401-403 — **do not move this line into the extracted helper**, see Pitfall 1). Otherwise, when `receiverParam == null || jvmOwnerIsStatic`: builds trailing-suffix-drop overloads (409-428), then every non-trailing-defaulted subset (446-468), then trailing-lambda-block variants (474-482).
**Recommended split:** extract only lines 404-483 (the `forwarders` accumulation) into `private fun KFunctionDecl.synthesizeDefaultOverloads(primary: Scala3DefDef, params: List<Scala3Param>, receiverParam: Scala3Param?, jvmOwnerIsStatic: Boolean, directBridgeParamIndices: Set<Int>): List<Scala3DefDef>`, called from `toScala3` as:
```kotlin
val forwarders = if (contextParams.isNotEmpty()) {
    return listOf(primary)
} else {
    synthesizeDefaultOverloads(primary, params, receiverParam, jvmOwnerIsStatic, directBridgeParamIndices).toMutableList()
}
```
This keeps the real non-local `return` physically inside `toScala3`'s own inlined body (preserving its exact short-circuit semantics — skipping alias synthesis and collision resolution) while still extracting the bulk of the logic.
**Inputs:** `this: KFunctionDecl` (`valueParameters`), `primary`, `params`, `receiverParam`, `jvmOwnerIsStatic`, `directBridgeParamIndices`.
**Context needed:** none — no refusals, no mapper/location/BreakContext use inside lines 404-483 (verified by re-reading: every `mapper.refuseAndAbort`/`refuse` call in `toScala3` sits outside this range).
**Dependency:** needs `primary` (group 5), `directBridgeParamIndices` (group 3), `params`/`receiverParam` (group 2), `contextParams` (group 2, for the short-circuit check that stays in the caller).

### 7. `synthesizeOperatorAlias` — lines 485-524 **(the variable-naming hazard — read "Common Pitfalls" below)**
**Inputs:** `this: KFunctionDecl` (`isAbstract`, `isOperator`, `name`), `primary: Scala3DefDef`, **`valueClassMangledHost: Boolean` (the broad local from group 2 — must be threaded explicitly, NOT read off `primary.valueClassMangledHost`)**, `valueClassMemberBridge: Boolean` (group 5's second output).
**Output:** `Scala3DefDef?` (single alias or none) — caller does `synthesizeOperatorAlias(...)?.let { forwarders += it }`.
**Context needed:** none (no refusals in this span).
**Dependency:** group 2 (`valueClassMangledHost`), group 5 (`primary`, `valueClassMemberBridge`).

### 8. `synthesizeJvmNameAlias` — lines 526-554
**Inputs:** `this: KFunctionDecl` (`isAbstract`, `jvmMethodName`), `primary: Scala3DefDef`, `valueClassMemberBridge: Boolean` (group 5), `realHostNameMangled: Boolean` (group 2 — safe to read as `primary.valueClassMangledHost` instead, since line 385 sets that field from exactly this value, but threading the named local explicitly is clearer and matches group 7's shape).
**Output:** `Scala3DefDef?`.
**Context needed:** none.
**Dependency:** group 2 (`realHostNameMangled`), group 5 (`primary`, `valueClassMemberBridge`).

### Orchestration tail (NOT one of the 8 — stays in `toScala3` itself)
Line 556-561: `(listOf(primary) + forwarders).resolveDefaultOverloadCollisions(ownerFullName)` is the function's final expression, already a call to an existing extracted helper (`OverloadCollisionResolution.kt`). No change needed here.

## Context-Parameter Threading

Kettle uses Kotlin's context-parameters feature pervasively (`@file:OptIn(ExperimentalStdlibApi::class)` at the top of `FunctionMapping.kt`). Three context values matter for this extraction:

- `mapper: KotlinToScala3Mapper` — needed by any helper calling `mapper.refuse*`.
- `_: BreakContext` — needed transitively by `mapper.refuseAndAbort` (declared `context(_: BreakContext, location: KSourceLocation)` in `KotlinToScala3Mapper.kt:139`) and by `.nn()` (`context(_: BreakContext) fun <T> T?.nn(): T`, `kettle-util/.../Nullable.kt:24`). `BreakContext` is created once by `nullable { ... }`'s own `context(BreakContext()) { ... }` wrapper (`Nullable.kt:45`) and is available to *any* function called from inside that block, however deeply nested, because Kotlin's context-parameter resolution searches by type, not by name (already proven by this exact file's own pervasive un-threaded `.nn()`/`abort()` calls).
- `location: KSourceLocation` — supplied by `context(location) { ... }` at the top of `toScala3`'s body (line 56), the per-declaration source location every diagnostic is tagged with.

**Precedent already in the codebase for a helper declared with exactly this 3-context shape does not yet exist** (only a 2-context shape — `context(mapper: KotlinToScala3Mapper, location: KSourceLocation)`, no `BreakContext` — exists today, in `OverloadCollisionResolution.kt:63`, used by the non-aborting, diagnostic-only `resolveDefaultOverloadCollisions`/`resolveOperatorAliasCollisions`). Groups 1, 2, 4, and 5 above are the first helpers in this codebase that will need the full `context(mapper: KotlinToScala3Mapper, _: BreakContext, location: KSourceLocation)` shape, because they call `mapper.refuseAndAbort` (full abort, not per-item `mapper.refuse`). This is a well-understood, mechanical application of the existing feature (not a new pattern), but it is a genuinely new *combination* for this codebase, worth a quick isolated compile check as the plan's first task before building out all 8 helpers, per `kettle-gradle-build-hygiene`'s "compile per step" refactor-sweep discipline.

## Decomposition Precedent (house idiom)

Two directly applicable precedents, both already in this repo's history:

**`37cb0b30` — "split `Scala3TreePickler.defDef` into focused helpers"** (same milestone-adjacent work, landed 2026-11-01). `defDef` (238 lines) built every clause of a DEFDEF inline; each was extracted into a `private fun` **member of the same class** (`Scala3TreePickler` is a class, so its helpers are private members, not top-level functions — the structural difference from `FunctionMapping.kt`, which has no enclosing class). The commit's own stated discipline, directly transferable to Phase 115:
- "Extracted each into a private helper, **called from `defDef` in the exact same sequence as the original `val` declarations** so [evaluation-order-sensitive behavior] is unchanged."
- Helpers that are identical in shape across two call sites (`pickleUsingParams`, shared by the leading context clause and the trailing suspend clause) were merged into **one** helper, not two — apply the same lens if any of the 8 groups turn out to share shape (none currently do; each of the 8 is structurally distinct).
- Zero-behavior-change was proven with "a fresh `--rerun` of all three dependent modules... kettle-tasty-emitter 729/729, kettle-mapper 429/429, kettle-compiler-plugin 1838/1838, zero failures" — directly matches the module set this phase's own gate should use (see Validation Architecture). Treat those specific counts as **stale** (6+ phases old) — re-measure fresh rather than citing them as a baseline.

**`58ed5f75` — "extract `isJvmPubliclyVisible` helper in `ClassDefMapping`"** (2026-10-30, smaller scale, same file family as this phase's target). Confirms the **top-level `private fun`, not `internal fun`** convention for a helper used only within its own file: `private fun KClassDecl.isJvmPubliclyVisible(): Boolean = ...`, with the long inline comment explaining the "why" trimmed and moved to sit directly above the new function (not duplicated at the call site). The 8 `FunctionMapping.kt` helpers should follow this exact shape: `private fun` (not `internal fun` — nothing outside this file calls them), each an extension function on `KFunctionDecl` where that reads naturally (groups 1-8 all logically operate on "this function"), with the original inline comments relocated to sit above each new helper rather than re-derived or dropped. This also naturally serves `COMMENT-01`'s sibling concern (not this phase's scope, but worth not fighting against): comments move with their logic, they are not rewritten as part of this phase.

Both precedents reject per-helper individual unit tests — they rely entirely on the existing integration-style fixture suites (`KModule([file]).mapped()`-shaped tests) to prove zero behavior change, never adding a new test that asserts a helper's output in isolation. Mirror this: Phase 115 should add **no new tests**, only prove the existing suites are unchanged.

## Existing Test Coverage

`kettle-mapper` has its own `src/test` source set (35 test files, confirmed via `find`), none individually named after `FunctionMapping.kt`, but the function is exercised **extensively and indirectly** through every test that maps a function-bearing `KModule` end to end. Representative files whose entire purpose is this function's behavior:

- `DefaultArgumentMappingTest.kt` — default-overload synthesis (group 6), via hand-built `KModule([KFileDecl(classes = [KClassDecl(functions = [fn])])])` fixtures run through `KModule.mapped()`.
- `VarargMappingTest.kt`, `SuspendMappingTest.kt`, `ValueClassMappingTest.kt`, `ExtensionMappingTest.kt`, `ExtensionOperatorAliasMapperTest.kt`, `OperatorAliasMappingTest.kt`, `JvmNameAlternateMemberTest.kt`, `ContextParameterMappingTest.kt`, `FBoundedMethodTypeParamNarrowingTest.kt`, `ClassLevelFBoundNarrowingTest.kt`, `EnclosingClassTypeParamBoundRefusalTest.kt`, `JvmAbiFactMappingTest.kt` — each names one of the 8 groups' specific refusal/synthesis behavior.

All of these build `KFunctionDecl` fixtures directly in Kotlin (never through real `kotlinc`/IR extraction) and call `KModule([...]).mapped()`, which routes through `ModuleMapping.kt` → `ClassDefMapping.kt`/`mapObjectDef`/`mapDataClassCompanion` → `FunctionMapping.kt`'s `KFunctionDecl.toScala3` — exercising every one of the 5 call sites found above, not just one.

**Quick run command:** `./gradlew :kettle-mapper:test --rerun`
No `--tests` filter is recommended for the gate itself (all 35 files are fast, hand-built-fixture unit tests with no real `kotlinc`/`scalac` invocation) — run the whole module.

### Downstream modules depending on `kettle-mapper`

Confirmed via `grep` across every `build.gradle.kts`:

| Module | Dependency kind | Why it matters for this gate |
|--------|------------------|-------------------------------|
| `kettle-compiler-plugin` | `implementation` (main source, via `kettlePluginMainDeps`) | Real IR-plugin pipeline: extracts `KFunctionDecl` from real `kotlinc` IR, calls through this exact mapper, emits real TASTY. Largest acceptance-test surface (real third-party-library consumer proofs). |
| `kettle-consumer` | `implementation` (main source) | Consumer-side derivation tool, depends on the mapper's output shape directly. |
| `kettle-tasty-emitter` | `testImplementation` only | Its own tests build `Scala3DefDef`s via this mapper to drive real TASTY-dump ground-truth fixtures. |
| `kettle-testkit` | `testImplementation` only | Shared test-harness module; its own tests (`derive(tmp)` etc.) exercise the full pipeline including this mapper. |
| `kettle-gradle-plugin` | via composite-build publish list only (not a real Gradle project dependency) | Only relevant if a published-artifact round-trip is part of the gate; not needed for a pure-refactor internal gate. |
| `kettle-metadata-frontend` | **no dependency found** | Confirmed via grep — this module does not depend on `kettle-mapper` at all (metadata-frontend only extracts `KClassDecl`/`KFunctionDecl`, it doesn't map them). **Excluded from this phase's gate**, contrary to the task prompt's suggestion to check it — there is nothing to re-run there. |

**Recommended gate scope**, mirroring the `37cb0b30` precedent's own module set plus `kettle-consumer` (a real `implementation`, not test-only, dependency that precedent didn't include but arguably should have): `:kettle-mapper:test`, `:kettle-compiler-plugin:test`, `:kettle-tasty-emitter:test`, and — time budget permitting — `:kettle-consumer:test`. Skip `:kettle-testkit:test` (large, test-only dependency, lower signal for a change confined to one mapper function) unless the plan's own risk tolerance wants the extra coverage. Follow `kettle-gradle-build-hygiene`'s two-detached-worktree diff protocol for the final before/after proof (base commit vs. phase HEAD, `--rerun --continue` each, diff the per-testcase PASS/FAIL/SKIP from the JUnit XML, not just aggregate counts) — budget per that skill's own note ("about 45 minutes for a six-module gate per tree", here fewer modules so less).

## Common Pitfalls

### Pitfall 1: Moving the `return [primary]` short-circuit into an extracted function silently changes control flow
**What goes wrong:** The audit's `synthesizeDefaultOverloads` line range (395-483) includes a bare `return` statement (line 402). `toScala3`'s body is fully inlined (`nullable` and the stdlib `context(...)` helper are both `inline fun`), so this `return` is currently a *non-local return* that exits `toScala3` directly, skipping `.orEmpty()`, operator-alias synthesis, JvmName-alias synthesis, and `resolveDefaultOverloadCollisions`. An ordinary (non-inline) extracted function cannot replicate a non-local return — a `return` inside its own body is simply a local return from that function.
**Why it happens:** The audit's line-range grouping is a reading of the source's visual/comment structure, not a static analysis of control-flow escape points — it correctly identifies *what logic* belongs together but doesn't flag which statements are non-local-return-sensitive.
**How to avoid:** Keep the `if (contextParams.isNotEmpty()) return ...` check physically written inside `toScala3`'s own body (see group 6's recommended split above), calling the extracted helper only from the `else` branch.
**Warning signs:** A function whose mapping now runs operator-alias or JvmName-alias synthesis, or a changed/duplicated diagnostic from `resolveDefaultOverloadCollisions`, specifically for a function/method that has at least one context parameter (`contextParameters.isNotEmpty()`). `ContextParameterMappingTest.kt` is the test file most likely to catch this if it is missed — but confirm manually it actually combines a context parameter with the operator/JvmName-alias paths; if it doesn't, the plan should add a tripwire-pin test assertion for that combination as a defensive check (though the house precedent of "add no new tests, trust existing fixtures" argues against inventing a net-new regression test for a pure refactor — flag this explicitly as an open question for the planner to resolve, not a settled recommendation either way).

### Pitfall 2: `valueClassMangledHost` (local) vs. `Scala3DefDef.valueClassMangledHost` (field) are different values with the same name
**What goes wrong:** The *local variable* `valueClassMangledHost` (line 179, broad — true for return, receiver, OR any parameter erasure) is used by `synthesizeOperatorAlias`'s gating condition (line 501). The *constructed `Scala3DefDef`'s field* of the identical name (line 385) is populated from `realHostNameMangled` (the narrower receiver/parameter-only local), **not** from the broad local. If an extracted `synthesizeOperatorAlias` reads `primary.valueClassMangledHost` instead of having the broad local threaded in as an explicit parameter, a function whose **return type only** value-class-erases (receiver and params untouched) will incorrectly become eligible for an operator alias it is refused today.
**Why it happens:** Two different values share the exact same identifier in two different scopes (a local `val`/`var` and a data-class constructor parameter of the same name) — an easy thing to conflate when "simplifying" a parameter list by reaching for an already-available field on `primary` instead of threading a fresh parameter.
**How to avoid:** Thread the broad `valueClassMangledHost` local into `synthesizeOperatorAlias` explicitly as its own named parameter, never substitute `primary.valueClassMangledHost`. (For `synthesizeJvmNameAlias`, reading `primary.valueClassMangledHost` is provably safe — it equals `realHostNameMangled` exactly — but threading a separately-named parameter there too keeps both alias helpers' signatures symmetric and avoids a future reader needing to re-derive which case is which.)
**Warning signs:** `OperatorAliasMappingTest.kt` or `ExtensionOperatorAliasMapperTest.kt` gaining or losing a case for a function with a value-class return but an unerased receiver/parameters — grep both files for a fixture shaped that way before extraction, to know whether this exact edge is already pinned or would need a new tripwire test to catch a regression here.

### Pitfall 3: `erasedReceiver` must not leak past `erasePrimarySignature`
**What goes wrong:** `erasedReceiver` (line 152) is a `Scala3TypeRef?` consumed only to build `receiverParam` and to set `valueClassMangledHost`/`realHostNameMangled` to `true` — nothing downstream of line 247 reads `erasedReceiver` itself. A bundled result type that accidentally includes it as an 8th field would compile fine but signal a misunderstanding of the group's real output surface.
**How to avoid:** When defining the group-2 result data class, grep every remaining use of `erasedReceiver` after line 177 before finalizing the type's field list — confirm it is genuinely local-only.

## Open Questions

1. **Should group 1 (`refuseUnsupportedShapes`) also own the `mappedTypeParams` computation, or should that stay a separate inline statement in `toScala3`?**
   - What we know: both are zero-behavior-change; the audit's own line range (59-114) includes the `mappedTypeParams` statement physically, but conceptually it's a value computation, not a refusal.
   - What's unclear: which shape the planner/user prefers for the group's name and single-responsibility clarity.
   - Recommendation: leave this as an explicit planning decision rather than silently resolving it here; either choice satisfies REFACTOR-01's "zero behavior change" bar.

2. **Should a defensive regression test be added for Pitfall 1's exact combination (context parameter + operator/`@JvmName` function)?**
   - What we know: the house precedent (`37cb0b30`, `58ed5f75`) adds no new tests for a pure refactor, relying entirely on existing fixture suites.
   - What's unclear: whether `ContextParameterMappingTest.kt`'s existing fixtures already cover this exact combination (context param + operator-flagged or `@JvmName`-divergent function )— this research did not read that test file's full fixture list to confirm or deny.
   - Recommendation: the plan's first task should grep/read `ContextParameterMappingTest.kt` to settle this before deciding whether a new pinning test is warranted.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| Config file | each module's own `build.gradle.kts` (`tasks.test { }` block); no shared root test config beyond `allprojects { }` group/version |
| Quick run command | `./gradlew :kettle-mapper:test --rerun` |
| Full suite command | `./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test --rerun --continue` (add `:kettle-consumer:test` if the plan's risk budget allows) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|---------------------|--------------|
| REFACTOR-01 | `KFunctionDecl.toScala3` produces byte-identical `Scala3DefDef` lists before/after decomposition, across all 5 call sites and every refusal/synthesis path | integration (hand-built-fixture, no new tests) | `./gradlew :kettle-mapper:test --rerun` | ✅ (35 existing files, see "Existing Test Coverage") |
| REFACTOR-01 | Downstream real-`kotlinc`/real-`scalac` pipelines see no observable change | integration/acceptance | `./gradlew :kettle-compiler-plugin:test --rerun` and `./gradlew :kettle-tasty-emitter:test --rerun` | ✅ (both modules' existing suites) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-mapper:compileKotlin :kettle-mapper:compileTestKotlin --rerun` (compile-only gate per extracted helper, per `kettle-gradle-build-hygiene`'s "compile per step" refactor-sweep discipline — this is a multi-step internal extraction, not a single atomic change).
- **Per wave merge / plan close:** full `:kettle-mapper:test --rerun`, plus the two-detached-worktree before/after diff against `:kettle-compiler-plugin:test` and `:kettle-tasty-emitter:test` (see `kettle-gradle-build-hygiene`'s "Attributing gate failures to a phase" and "For a phase-wide before/after proof" sections for the exact worktree/diff protocol).
- **Phase gate:** full suite green, before/after diff empty apart from zero expected new tests, before `/gsd:verify-work`.

### Wave 0 Gaps
None — existing test infrastructure (kettle-mapper's 35-file hand-built-fixture suite, plus kettle-compiler-plugin's and kettle-tasty-emitter's own real-pipeline suites) covers every one of the 8 groups' behavior already. This phase adds no new production behavior, so it needs no new test files; Open Question 2 above is the only place a new *regression-pinning* test might be warranted, and that decision is deferred to the plan itself after reading `ContextParameterMappingTest.kt`.

## Sources

### Primary (HIGH confidence — direct source read)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` (full file read, lines 1-719) — exact function boundaries, all 8 group line ranges, the non-local-return hazard, the variable-naming hazard.
- `kettle-util/src/main/kotlin/dev/kettle/util/Nullable.kt` (full file read) — confirmed `nullable`/`breakable`/`context(...)` are all `inline`, establishing the non-local-return mechanics.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` (lines 100-175 read) — confirmed `refuse`/`refuseAndAbort`/`refuseAndAbortIfUnrepresentable` signatures and their context-parameter requirements.
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt` and `ModuleMapping.kt` (grepped for all `KFunctionDecl.toScala3` call sites, plus existing top-level `internal`/`private fun` helpers for naming-convention precedent) — confirmed 5 call sites, confirmed existing decomposition idiom.
- `git show 37cb0b30` and `git show 58ed5f75` (full commit diffs read) — the two house decomposition precedents.
- `build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-gradle-plugin/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `kettle-consumer/build.gradle.kts`, `kettle-testkit/build.gradle.kts` (grepped for `kettle-mapper` dependency declarations) — confirmed the full downstream module dependency graph.
- `.planning/research/v2.10-cleanup-audit.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md` (read per mandatory initial-read instruction) — scope and the 8 named groups' original seeding.
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md`, `.claude/skills/kettle-measurement-first-planning/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md`, `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md`, `.claude/skills/kettle-derivation-model-rules/SKILL.md` (read in full) — before/after gate protocol, measurement discipline, test-authoring conventions.

### Secondary (MEDIUM confidence)
None — no WebSearch or Context7 lookups were needed or performed; this phase is a pure internal refactor with no external library surface.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Exact function structure / 8 groups' line ranges and dependencies: HIGH — verified by direct full-file read, not by trusting the audit's citations.
- Non-local-return hazard: HIGH — verified by reading `Nullable.kt`'s `inline fun` declarations directly and tracing the inlining chain.
- Variable-naming hazard: HIGH — verified by reading both the local-variable declaration and the `Scala3DefDef` constructor call site side by side.
- Decomposition precedent / house idiom: HIGH — verified via `git show` on both cited commits, full diffs read.
- Module dependency graph: HIGH — verified via grep across every `build.gradle.kts` in the repo, cross-checked against `settings.gradle.kts`.
- Test coverage mapping: MEDIUM — confirmed the 35 test files exist and confirmed one (`DefaultArgumentMappingTest.kt`) reads exactly as described; the other 34 files' exact fixture shapes were not individually read line-by-line (only grepped/listed), so Open Question 2 remains genuinely open rather than resolved.

**Research date:** 2026-11-04
**Valid until:** Effectively indefinite for the structural findings (this is a point-in-time snapshot of an unchanging function, not a moving external dependency) — but re-verify the exact line numbers with a fresh read if any other phase or concurrent session touches `FunctionMapping.kt` before Phase 115's plan is executed.
