# Phase 126: Callback-Hell Reduction - Research

**Researched:** 2026-11-06
**Domain:** Pure internal Kotlin refactor (zero behavior change) — ASM bytecode visitors, ZipFile/stream nesting, and a nested-local-function control-flow flattening inside `kettle-mapper`
**Confidence:** HIGH (every cited file/line was re-read fresh against the current tree; all five requirements map to a measured, still-accurate nesting shape; two directly-applicable in-repo precedents found)

## Summary

This phase is not greenfield research — it is a decomposition of five already-identified nesting
hot spots across four files, with **zero new library or pattern choice**. All five sites were
re-measured against the current tree (not trusted from the roadmap text) and all five descriptions
still hold, with one line-number drift (CALLBACK-05, off by one — see below) caused by Phase 124's
`DEDUP-07` editing an unrelated line inside the same local function.

The project already has **two directly reusable precedents** for exactly these two refactor
shapes, both inside this same milestone's own history:

1. **ASM anonymous-visitor decomposition** (for CALLBACK-01/02/03): `kettle-tasty-emitter`'s
   `InlineBodyTransplantRuntimeBacking.kt` already solves the "anonymous object with 2+ overrides in
   one scope" problem by giving the `MethodVisitor` its own **named private class**
   (`CapturingMethodVisitor`) with each override as a named member function, instead of nesting it
   anonymously inside another anonymous visitor. `ClassFileEditor.kt` confirms the house style: every
   anonymous `object : ClassVisitor(...)` in that file holds at most one or two *shallow* overrides,
   never a nested anonymous visitor.
2. **Local-fun extraction inside `ModuleMapping.kt`** (for CALLBACK-05): Phase 117
   (`117-modulemapping-kt-decomposition`, closed 2026-11-05) already extracted `migrateMethods` ITSELF
   out of `resolveNameCollision` as a local `fun` with no visibility modifier and no `context(...)`
   header, proving that shape compiles cleanly even though it mutates loop-local state and calls
   `mapper.refuse(...)` through the enclosing function's `context(mapper: KotlinToScala3Mapper)`
   receiver. CALLBACK-05 is the same move one level deeper: extract a helper **from inside**
   `migrateMethods`'s own body, as a sibling local `fun` in the exact same scope
   (`resolveNameCollision`), using the exact same shape Phase 117 already validated.

**Primary recommendation:** For CALLBACK-01/02/03/04 (ASM/ZipFile/stream nesting in
`kettle-testkit`, `kettle-consumer-support`, `kettle-consumer`), extract named `private`
top-level/companion-object functions (or, for the ASM double-visitor, a named private class) — these
sites have no local-type capture constraint. For CALLBACK-05 (`ModuleMapping.kt`), extract a named
**local** `fun`, sibling to `migrateMethods` inside `resolveNameCollision`, because the enclosing
scope's local `FacadeRef` data class (declared in `mergeCrossFileToplevelCollisions`) is part of the
signature the helper would need.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| CALLBACK-01 | `ClassFileFacts.kt`'s `referencesFrom` (6-7-level nested ASM double-visitor) decomposed so no single scope holds more than one anonymous-object override | Measured current shape (lines 133-176, unchanged from roadmap citation); `InlineBodyTransplantRuntimeBacking.kt`'s `CapturingMethodVisitor` gives the exact in-repo named-class precedent |
| CALLBACK-02 | `ClassFileFacts.kt`'s `readAll` (3-level `buildMap{}`/`use{}`/`forEach{}`) simplified | Measured current shape (lines 118-127, unchanged); extraction pattern given below (`listClassFiles` helper) |
| CALLBACK-03 | `KotlinJarClassifier.kt`'s `isKotlinRuntimeJar` (3-level `use{}`/`use{}`/`any{}` plus two `\|\|`-joined `any{}`) restructured for independent readability | Measured current shape (lines 61-77, unchanged); two named-helper-function split given below |
| CALLBACK-04 | `DerivedJarAssembler.kt`'s `assembleFromModule` COPY-FIRST explode block flattened/extracted | Measured current shape (lines 90-111 in `kettle-consumer`'s file, unchanged) — note there are TWO files named `DerivedJarAssembler.kt`; the correct one is `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt`, not the 112-line test-support file under `kettle-testkit` |
| CALLBACK-05 | `ModuleMapping.kt`'s `migrateMethods` nesting extracted into a named helper flattening the control flow | Measured current shape (now lines 169-202, was cited as 168-201 — 1-line drift from Phase 124's `DEDUP-07`); Phase 117's own precedent for the exact local-fun shape required |

</phase_requirements>

## Standard Stack

No new dependency. This phase touches only existing project code with existing libraries already in
use: `org.objectweb.asm` (raw ASM, used directly in `kettle-testkit` — NOT the project's own
`dev.kettle.emitter.asm.*` wrapper package, which `kettle-testkit` does not depend on and should not
start depending on for this phase), `java.util.zip.ZipFile`, and plain Kotlin stdlib
(`buildMap`/`buildSet`/`buildList`, `use{}`).

**Version verification:** N/A — no package versions change in this phase.

## Architecture Patterns

### Pattern 1: Named class instead of nested anonymous visitor (CALLBACK-01)

**What:** When an ASM `ClassVisitor` override must return a `MethodVisitor` that itself overrides
more than one callback, give that `MethodVisitor` its own named `private class` (file-local, not
nested inside the `ClassVisitor`'s anonymous-object body) instead of an inline `object : MethodVisitor(...) { ... }`
literal with multiple overrides. The outer `ClassVisitor`'s anonymous object keeps exactly one
override (`visitMethod`), which simply constructs and returns the named class.

**When to use:** Any ASM visitor chain where a returned visitor needs 2+ overrides.

**Example (existing in-repo precedent, verbatim structure):**
```kotlin
// Source: kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/InlineBodyTransplantRuntimeBacking.kt
private fun findPrivateInstanceMethod(
    classBytes: ByteArray,
    name: NonEmptyString,
    descriptor: NonEmptyString,
    hostClassBytes: (NonEmptyString) -> ByteArray?,
): CapturingMethodVisitor? {
    var captured: CapturingMethodVisitor? = null
    ClassReader(classBytes).accept(
        object : ClassVisitor(APIVersion.ASM9) {
            override fun visitMethod(...): MethodVisitor? = nullable {
                // single override; constructs and returns the NAMED class below
                val capture = CapturingMethodVisitor(hostClassBytes)
                captured = capture
                return capture
            }
        },
    )
    return captured
}

// The MethodVisitor's several overrides live on a NAMED class, not an anonymous object:
private class CapturingMethodVisitor(...) : MethodVisitor(APIVersion.ASM9) {
    override fun visitVarInsn(...) = ...
    override fun visitInsn(...) = ...
    override fun visitFieldInsn(...) = ...
    override fun visitMethodInsn(...) = ...
    // ... each override is its own named function on a named class, not an anonymous-object literal
}
```

Applied to CALLBACK-01's `referencesFrom`, the equivalent shape is: keep the outer anonymous
`ClassVisitor` with its single `visitMethod` override, and move `visitMethodInsn`/`visitFieldInsn`
onto a new named `private class` (e.g. `MemberRefMethodVisitor`) taking `ownerPrefix: String` and the
mutable sink (`MutableSet<MemberRef>`, or a lambda `(MemberRef) -> Unit`) as constructor parameters.
Each override body moves verbatim (same `if (owner.startsWith(ownerPrefix))` / `this@buildSet +=`
logic, just referencing the constructor-injected sink instead of a closure-captured one).

### Pattern 2: Extract-and-reuse for repeated `Files.walk(...).use { stream -> filter/forEach }` (CALLBACK-02)

**What:** `readAll`'s `buildMap{}` wrapping `Files.walk(rootDir).use { stream -> stream.filter{}.forEach{} }`
is a 3-level stack. Extract the walk-and-filter into its own named `private` function returning
`List<Path>`, then build the map from that list with no nesting:

```kotlin
private fun classFilesUnder(rootDir: Path): List<Path> =
    Files.walk(rootDir).use { stream ->
        stream.filter { Files.isRegularFile(it) && it.toString().endsWith(".class") }.toList()
    }

fun readAll(rootDir: Path): Map<String, ClassFacts> =
    classFilesUnder(rootDir).associate { file -> val facts = read(file); facts.internalName to facts }
```

This is a verbatim move of the walk/filter logic (zero behavior change), plus a straightforward
`buildMap`→`associate` simplification (also zero behavior change: `associate` over a finite list
produces the same map `buildMap`+`forEach`+assignment did, keyed last-write-wins same as a `Map`
literal built by repeated `this[...] = ...`).

**Discretionary bonus (not a listed requirement):** `referencesFrom` (CALLBACK-01) does its own,
separate `Files.walk(rootDir).use { stream -> for (file in stream) { if (...) {...} } }` scan with
the identical `.class`-file filter predicate. `classFilesUnder` could be reused by `referencesFrom`
too, eliminating a real duplication — but CALLBACK-01 and CALLBACK-02 are scoped as two independent
requirements about two independent functions' nesting; sharing the helper is a nice-to-have the
planner may take or leave, not a stated success criterion. If taken, name it once and reuse it;
don't introduce it twice under different names.

### Pattern 3: Split an `A || B` boolean expression into two named predicates (CALLBACK-03)

**What:** `isKotlinRuntimeJar`'s inner `ZipFile(jar).use { zip -> ... manifestHasMarker || zip.entries()...any{} }`
nests a manifest check and a `.kotlin_module` entry check inside one `use{}` block, each already a
multi-line calculation. Extract each into its own named `private` function taking the open `ZipFile`:

```kotlin
private fun hasRuntimeComponentManifestMarker(zip: ZipFile): Boolean {
    val manifestEntry = zip.getEntry("META-INF/MANIFEST.MF") ?: return false
    return zip.getInputStream(manifestEntry).use { it.readBytes() }
        .toString(Charsets.UTF_8)
        .lineSequence()
        .any { it.startsWith(KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX) }
}

private fun hasKotlinModuleEntry(zip: ZipFile): Boolean =
    zip.entries().asSequence().any { entry ->
        entry.name.startsWith(KOTLIN_MODULE_ENTRY_PREFIX) && entry.name.endsWith(KOTLIN_MODULE_ENTRY_SUFFIX)
    }

fun isKotlinRuntimeJar(jar: File): Boolean = jar.isFile && (
    KOTLIN_RUNTIME_JAR_NAME_PREFIXES.any { jar.name.startsWith(it) } ||
        ZipFile(jar).use { zip -> hasRuntimeComponentManifestMarker(zip) || hasKotlinModuleEntry(zip) }
)
```

This directly satisfies the requirement's own wording: "its two `\|\|`-joined `any{}` calls are each
extracted so the boolean branch is independently readable," and drops the nesting from 3 levels
(`use{}`/`use{}`/`any{}`) to 1 (`use{}` calling two named functions, one of which has its own
single-level `use{}`).

### Pattern 4: Extract the whole explode block as one named helper (CALLBACK-04)

**What:** `assembleFromModule`'s COPY-FIRST block (`ZipFile(plainJar.toFile()).use { zip -> ... for
(entry in entries) { if (...) { if (signed...) {...getInputStream.use{}...} else
{...getInputStream.use{}...} } } }`) extracts cleanly as one self-contained named function — it
reads only its own parameters (`plainJar`, `work`) and writes only into `work`; no shared mutable
state with the rest of `assembleFromModule` crosses the boundary.

```kotlin
private fun explodeIntoWorkDir(plainJar: Path, work: Path) {
    ZipFile(plainJar.toFile()).use { zip ->
        val entries = zip.entries().asSequence().filterNot { it.isDirectory }.toList()
        val signed = entries.any { SignedJarHygiene.isSignatureFile(it.name) }
        for (entry in entries) {
            if (!signed || !SignedJarHygiene.isSignatureFile(entry.name)) {
                val target = work.resolve(entry.name)
                Files.createDirectories(target.parent)
                if (signed && entry.name == "META-INF/MANIFEST.MF") {
                    val bytes = zip.getInputStream(entry).use { it.readBytes() }
                    Files.write(target, SignedJarHygiene.stripSignature(bytes))
                } else {
                    zip.getInputStream(entry).use { input ->
                        Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING)
                    }
                }
            }
        }
    }
}
```
Called as `explodeIntoWorkDir(plainJar, work)` from `assembleFromModule`, replacing lines 90-111
verbatim. The existing explanatory comment above the block (lines 86-89) should move with it.

### Pattern 5: Sibling local-fun extraction inside `migrateMethods` (CALLBACK-05)

**What:** `migrateMethods`'s own body (lines 169-202 currently) nests `for (ref in nonHostRefs) { if
(moving.isNotEmpty()) { val keptMoving = buildList { for (def in moving) { if (!seen.add(key)) {
context(KSourceLocation(...)) { mapper.refuse(...) } } else { this += def } } } ... } }` — six levels.
Extract the innermost per-origin "compute kept methods and refuse collisions" computation
(everything from `val keptMoving = buildList { ... }` through its closing brace) into a new sibling
local `fun`, declared alongside `migrateMethods`'s four existing siblings
(`refuseValueValueCollisions`, `filterErasureClashes`, `backfillOwnership`, `migrateValue`) inside
`resolveNameCollision`:

```kotlin
fun keptMovingMethods(
    ref: FacadeRef,
    originFacade: Scala3ObjectDef,
    moving: List<Scala3DefDef>,
    seen: MutableSet<NonEmptyString>,
): List<Scala3DefDef> = buildList {
    for (def in moving) {
        val key = def.jvmOverloadKey
        if (!seen.add(key)) {
            context(KSourceLocation(ref.file.fileName, 0)) {
                mapper.refuse(
                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                    "function",
                    NES("${originFacade.fullName}.${def.name}"),
                    "is declared in another file of package $pkg with the same erased " +
                        "JVM signature $key; Scala 3 cannot hold both in one package, so " +
                        "this copy is skipped",
                )
            }
        } else {
            this += def
        }
    }
}
```

`migrateMethods` itself then flattens to:
```kotlin
fun migrateMethods(hostRef: FacadeRef, nonHostRefs: List<FacadeRef>) {
    var hostFacade = objectDefAt(hostRef)
    val seen = hostFacade.methods.filter { it.name == name }.mapTo(mutableSetOf()) { it.jvmOverloadKey }

    for (ref in nonHostRefs) {
        val originFacade = objectDefAt(ref)
        val moving = originFacade.methods.filter { it.name == name }
        if (moving.isNotEmpty()) {
            updateFacade(ref, originFacade.copy(methods = originFacade.methods.filterNot { it.name == name }))
            val keptMoving = keptMovingMethods(ref, originFacade, moving, seen)
            hostFacade = hostFacade.copy(methods = hostFacade.methods + keptMoving)
        }
    }
    updateFacade(hostRef, hostFacade)
}
```

**Why a local fun, not a top-level `private fun`:** `ref: FacadeRef` is part of the new helper's
signature, and `FacadeRef` is a `data class` declared LOCALLY inside the enclosing
`mergeCrossFileToplevelCollisions` (line 49) — a top-level function cannot name a local type. Per
`kotlin-extract-helper-zero-behavior-change`: "when a function declares a local type that every
helper's signature uses, the helpers must be local `fun`s in that same function body." `pkg`
(used in the refusal message string) and `mapper` (the enclosing `context(mapper:
KotlinToScala3Mapper)` receiver) are both already in lexical scope at every nesting level this
helper would sit at, exactly as they already are for `migrateMethods`'s unmodified siblings — no new
`context(...)` header is needed; Phase 117's `117-02-SUMMARY.md`/`117-03-SUMMARY.md` explicitly
record that the implicit capture "compiled cleanly on the first attempt" for every one of the five
existing siblings, including ones (`migrateMethods` itself, `migrateValue`) that mutate loop-local
state and call `mapper.refuse(...)` the same way this new helper would.

**Placement:** Declare `keptMovingMethods` either immediately above `migrateMethods` or immediately
inside it (nested one level deeper, visible only to `migrateMethods`) — Phase 117's `117-02-SUMMARY.md`
recorded a real parameter-name-shadowing risk when declaring siblings at the very top of
`resolveNameCollision`'s body ("to avoid a parameter name shadowing an already-declared orchestration
local of the same name"); check for shadowing against `resolveNameCollision`'s own parameters
(`pkg`, `refs`, `name`, `initialByRef`, `methodNamesByRef`, `valueNamesByRef`) and its orchestration
locals (`methodContributors`, `valueContributors`, `contributors`, `ordered`, `valueRef`, `hostRef`,
`nonHostRefs`) before choosing a name and placement.

### Anti-Patterns to Avoid

- **Wrapping a one-line field/value read in a "helper" just to hit a target helper count:** per
  `kotlin-extract-helper-zero-behavior-change`, this is indirection, not extraction, and is explicitly
  called out as a project anti-pattern. Every extraction in this phase must remove real nesting, not
  manufacture a function around a trivial expression.
- **Adopting the `dev.kettle.emitter.asm.*` wrapper package inside `kettle-testkit`** to "clean up"
  `ClassFileFacts.kt`: `kettle-testkit` has no dependency on `kettle-tasty-emitter` in `main`
  (only in `test`, and only on the reverse direction — `kettle-tasty-emitter` depends on
  `kettle-testkit`, not the other way around). Introducing that dependency to borrow the wrapper's
  lambda-based `ClassReader.visit(onField=, onMethod=)` API would be a real architecture change, is
  not what any CALLBACK-0x requirement asks for, and risks a circular/layering violation. Stay on raw
  `org.objectweb.asm` in this file.
- **Hoisting `migrateMethods`'s new helper to top-level `private`:** compiles only by widening
  `FacadeRef` out of its local scope first — a much bigger, unrequested change, and it would break
  the file-conservation invariant the extraction skill's declaration-conservation diff checks for.

## Don't Hand-Roll

Not applicable to this phase in the usual sense (no missing library functionality) — the task is
pure control-flow flattening of existing hand-rolled logic, not building new hand-rolled logic. The
one relevant caution: do not hand-roll a new generic "ASM visitor framework" to solve CALLBACK-01;
the project already has an established per-case pattern (named class per multi-override visitor),
shown above, and that is what the other ASM call sites in the repo already follow.

## Common Pitfalls

### Pitfall 1: Trusting the roadmap's line numbers verbatim
**What goes wrong:** A plan cites a stale line range and the executor edits the wrong block, or
cannot find the cited lines at all.
**Why it happens:** Earlier phases in this same milestone (124's `DEDUP-07`) already edited
`ModuleMapping.kt`, shifting every line after their edit point by a small, easy-to-miss amount.
**How to avoid:** Re-`grep`/re-`Read` every cited file immediately before writing the plan's task
text; cite the function name as the primary anchor and the line range as a secondary, re-verified
detail. This research already re-measured all five sites; CALLBACK-05's range shifted by exactly one
line (168-201 → 169-202) and all four others are unchanged.
**Warning signs:** Any plan step that says "replace lines N-M" without a preceding fresh grep in the
same session.

### Pitfall 2: Confusing the two files both named `DerivedJarAssembler.kt`
**What goes wrong:** Editing `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/DerivedJarAssembler.kt`
(112 lines, test-support fixture code) instead of
`kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (209 lines, the real
production orchestrator CALLBACK-04 names).
**Why it happens:** Same simple class name, same package tail (`...consumer`), both exist in the
repo simultaneously.
**How to avoid:** Always qualify with the full module-relative path in the plan; grep
`fun assembleFromModule` to confirm — only the `kettle-consumer` file declares that function (the
`kettle-testkit` file does not).
**Warning signs:** A plan or diff touching a file under `src/test/` when the requirement describes
production orchestration code.

### Pitfall 3: Treating a verbatim move as free of behavior risk without proving it
**What goes wrong:** A seemingly mechanical "pull this block into a function" edit silently changes
evaluation order, variable capture, or exception-catching scope (e.g., moving a `try`/`catch`
boundary, or changing which closure a mutable `var` is captured by).
**Why it happens:** Kotlin lambdas/local functions capture by reference; a block that looks
"the same" after an extraction can bind a different `this` (e.g. `this@buildSet` in CALLBACK-01's
`buildSet` scope) or lose access to a `var` it used to mutate directly.
**How to avoid:** Use `scripts/verify_verbatim_move.py <pre-phase-ref> <file> <start-marker>
<end-marker>` (from `kotlin-extract-helper-zero-behavior-change`) for every extracted block, and run
the affected module's existing test suite (`CrossFileToplevelMergeTest`, `ClassFileFactsTest`,
`KotlinJarClassifierTest`, `DerivedJarAssemblerTest`) with `--rerun` after each task, not only at the
phase's end.
**Warning signs:** A `this@buildSet`/`this@buildList`/`this@buildMap` qualified reference inside a
block being moved — confirm the new function's own scope-function receiver matches (CALLBACK-01's
`this@buildSet +=` must become `this@buildSet` of the SAME `buildSet` call, or be rewritten to a
constructor-injected sink if the block moves outside that `buildSet` entirely, as the named-class
pattern above requires).

### Pitfall 4: Re-deriving instead of reusing `facade.fullName` inside the new CALLBACK-05 helper
**What goes wrong:** Phase 124's `DEDUP-07` already consolidated `ModuleMapping.kt`'s 6 sites that
re-derived `"$pkg.${facade.simpleName}.$x"` into reusing `facade.fullName`. A plan that copies the
*old* roadmap-era shape of this block (from before Phase 124) instead of the CURRENT file content
would reintroduce one of those sites.
**Why it happens:** Working from a stale copy/memory of the file rather than the live tree.
**How to avoid:** Confirmed above — this research read the CURRENT file, which already uses
`originFacade.fullName` at the exact line (187) the extraction will move verbatim. Just move it
as-is; do not "fix" or rewrite the string construction while extracting.
**Warning signs:** Any diff hunk inside this extraction that touches the string literal's content.

## Code Examples

Verified patterns from the real, current repo (not Context7/external docs — this is an internal
refactor phase with no external library surface):

### Current `migrateMethods` (pre-extraction baseline, for the executor to diff against)
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt:169-202 (current HEAD)
fun migrateMethods(hostRef: FacadeRef, nonHostRefs: List<FacadeRef>) {
    var hostFacade = objectDefAt(hostRef)
    val seen = hostFacade.methods.filter { it.name == name }.mapTo(mutableSetOf()) { it.jvmOverloadKey }

    for (ref in nonHostRefs) {
        val originFacade = objectDefAt(ref)
        val moving = originFacade.methods.filter { it.name == name }
        if (moving.isNotEmpty()) {
            updateFacade(ref, originFacade.copy(methods = originFacade.methods.filterNot { it.name == name }))

            val keptMoving = buildList {
                for (def in moving) {
                    val key = def.jvmOverloadKey
                    if (!seen.add(key)) {
                        context(KSourceLocation(ref.file.fileName, 0)) {
                            mapper.refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "function",
                                NES("${originFacade.fullName}.${def.name}"),
                                "is declared in another file of package $pkg with the same erased " +
                                    "JVM signature $key; Scala 3 cannot hold both in one package, so " +
                                    "this copy is skipped",
                            )
                        }
                    } else {
                        this += def
                    }
                }
            }
            hostFacade = hostFacade.copy(methods = hostFacade.methods + keptMoving)
        }
    }
    updateFacade(hostRef, hostFacade)
}
```

### Current `isKotlinRuntimeJar` (pre-extraction baseline)
```kotlin
// Source: kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt:61-77
fun isKotlinRuntimeJar(jar: File): Boolean = jar.isFile && (
    KOTLIN_RUNTIME_JAR_NAME_PREFIXES.any { jar.name.startsWith(it) } || ZipFile(jar).use { zip ->
        val manifestEntry = zip.getEntry("META-INF/MANIFEST.MF")
        val manifestHasMarker = manifestEntry != null &&
            zip.getInputStream(manifestEntry).use { it.readBytes() }
                .toString(Charsets.UTF_8)
                .lineSequence()
                .any { it.startsWith(KOTLIN_RUNTIME_COMPONENT_MANIFEST_PREFIX) }
        manifestHasMarker ||
            zip.entries().asSequence().any { entry ->
                entry.name.startsWith(KOTLIN_MODULE_ENTRY_PREFIX) && entry.name.endsWith(KOTLIN_MODULE_ENTRY_SUFFIX)
            }
    }
)
```

## State of the Art

Not applicable — no external library/framework version is changing. The "state of the art" here is
entirely internal: this project's OWN established refactor conventions from Phases 114-125 of this
same milestone (local-fun extraction with no visibility modifier, no `context(...)` header unless
compilation demands it, named classes over multi-override anonymous objects). Follow those, not any
external idiom.

## Open Questions

1. **Should CALLBACK-01's extracted `MemberRefMethodVisitor` take a `MutableSet<MemberRef>` sink
   directly, or a `(MemberRef) -> Unit` callback?**
   - What we know: the current code does `this@buildSet += MemberRef(...)` from inside the anonymous
     `MethodVisitor`, i.e. it closes over the `buildSet` scope's implicit receiver.
   - What's unclear: once the `MethodVisitor`'s overrides move to a named class constructed inside
     the `visitMethod` override, that named class can no longer write `this@buildSet` directly (it's
     a different `this`). It needs either a constructor parameter typed as the mutable sink
     (`MutableSet<MemberRef>`, passed as `this@buildSet` is itself a `MutableSet<MemberRef>` at the
     call site since `buildSet<MemberRef> { ... }`'s lambda receiver IS a `MutableSet<MemberRef>`) or
     a plain callback lambda.
   - Recommendation: pass the `MutableSet<MemberRef>` sink straight through as a constructor
     parameter (simplest, same type, zero behavior change — `this@buildSet` IS a
     `MutableSet<MemberRef>`); a callback lambda is unnecessary indirection for this case.

2. **Does CALLBACK-02's `readAll` simplification (`buildMap` → `associate`) stay within "zero
   behavior change" if two different `.class` files under `rootDir` happen to produce the same
   `internalName`?**
   - What we know: `buildMap` + repeated `this[facts.internalName] = facts` keeps the LAST write for
     a duplicate key (Map assignment semantics); `associate` over a `List` also keeps the last
     occurrence for a duplicate key (documented Kotlin stdlib behavior, same semantics).
   - What's unclear: whether `Files.walk`'s traversal order is identical between the old nested
     `forEach` and the new `classFilesUnder(...).associate { ... }` — it is, because both consume the
     exact same `Stream<Path>` from the exact same `Files.walk(rootDir)` call with the exact same
     filter, materialized to a `List` in the same order before either `associate` or `forEach`
     processes it.
   - Recommendation: no special handling needed; this is provably equivalent. Flag as a one-line note
     in the plan's behavior-change risk assessment rather than a blocker.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle `useJUnitPlatform()` |
| Config file | Per-module `build.gradle.kts` (e.g. `kettle-mapper/build.gradle.kts:28`); no root-level JUnit config file |
| Quick run command | `./gradlew :MODULE:test --tests '<FQCN or glob>' --rerun` |
| Full suite command | `./gradlew :MODULE:test --rerun` (per touched module; see Sampling Rate) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| CALLBACK-01 | `referencesFrom` finds method/field/interface-method references unchanged after visitor decomposition | unit | `./gradlew :kettle-testkit:test --tests '*ClassFileFactsTest*' --rerun` | ✅ `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ClassFileFactsTest.kt` (7 tests, 3 cover `referencesFrom`) |
| CALLBACK-02 | `readAll` walks subdirectories, ignores non-`.class` files, produces the same map, unchanged | unit | `./gradlew :kettle-testkit:test --tests '*ClassFileFactsTest*' --rerun` | ✅ same file (1 test: `readAll walks subdirectories and ignores non-class files`) |
| CALLBACK-03 | `isKotlinRuntimeJar` denylist signals (filename prefix / manifest marker / module entry) and negative cases unchanged | unit | `./gradlew :kettle-consumer-support:test --tests '*KotlinJarClassifierTest*' --rerun` | ✅ `kettle-consumer-support/src/test/kotlin/dev/kettle/consumer/support/KotlinJarClassifierTest.kt` (13 tests, 6 cover `isKotlinRuntimeJar`) |
| CALLBACK-04 | `assembleFromModule`'s COPY-FIRST explode (signed-jar stripping, plain copy) still produces a byte-identical derived jar | unit/integration | `./gradlew :kettle-consumer:test --tests '*DerivedJarAssemblerTest*' --rerun` | ✅ `kettle-consumer/src/test/kotlin/dev/kettle/consumer/DerivedJarAssemblerTest.kt` (10 tests) |
| CALLBACK-05 | `migrateMethods`'s collision-refusal and method-relocation behavior unchanged | unit | `./gradlew :kettle-mapper:test --tests '*CrossFileToplevelMergeTest*' --rerun` | ✅ `kettle-mapper/src/test/kotlin/dev/kettle/mapper/CrossFileToplevelMergeTest.kt` (16 tests, most exercise `migrateMethods`) |

### Sampling Rate
- **Per task commit:** the targeted `--tests` run for the one test class covering the file just
  touched (table above), plus `verify_verbatim_move.py` for every moved block.
- **Per wave merge:** full `:MODULE:test --rerun` for each of the four directly-touched modules
  (`kettle-testkit`, `kettle-consumer-support`, `kettle-consumer`, `kettle-mapper`).
- **Phase gate:** the full two-worktree before/after gate named in Success Criterion 6, covering the
  four touched modules PLUS every downstream-dependent module. Downstream closure (traced from each
  module's `build.gradle.kts` `project(":...")` dependency declarations, confirmed 2026-11-06):
  - `kettle-mapper` → consumed by `kettle-consumer` (`implementation`), `kettle-tasty-emitter` (`test`), `kettle-testkit` (`test`)
  - `kettle-testkit` → consumed by `kettle-tasty-emitter`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`, `kettle-compiler-plugin` (all `test`)
  - `kettle-consumer-support` → consumed by `kettle-gradle-plugin` (`implementation`)
  - `kettle-consumer` → consumed by `kettle-tasty-emitter` (`test`), `kettle-testkit` (`test`), `kettle-compiler-plugin` (`implementation`)
  - **Full gate module set (8 modules):** `kettle-mapper`, `kettle-testkit`, `kettle-consumer-support`,
    `kettle-consumer`, `kettle-tasty-emitter`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`,
    `kettle-compiler-plugin`.
  - Use the two-detached-worktree, per-module JUnit-XML-diff protocol from
    `kettle-gradle-build-hygiene` ("For a phase-wide before/after proof...") — run each module's
    `--rerun --continue` on `PHASE_BASE` and `PHASE_HEAD` worktrees, diff `classname`/`name`/status
    per `<testcase>`. Budget roughly 45 minutes per tree for this 8-module set (larger than the
    6-module ~45-minute example the skill cites, so budget somewhat more — run the two trees
    sequentially unless the `DerivedJarCache`/`~/.kettle/consumer-cache` shared-cache caveat is
    checked and cleared first, per the same skill file).

### Wave 0 Gaps
None — existing test infrastructure (`ClassFileFactsTest`, `KotlinJarClassifierTest`,
`DerivedJarAssemblerTest`, `CrossFileToplevelMergeTest`) already exercises every behavior each
CALLBACK-0x requirement touches, with GREEN baselines to diff against. No new test framework or
fixture scaffolding is needed; this phase is extraction-only and relies on existing tests catching
any accidental behavior change, exactly as Phase 117 relied on `CrossFileToplevelMergeTest` for the
same file's prior decomposition round.

## Sources

### Primary (HIGH confidence — direct repo inspection, 2026-11-06)
- `kettle-testkit/src/main/kotlin/dev/kettle/testkit/ClassFileFacts.kt` (full read) — CALLBACK-01/02 current shape
- `kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt` (full read) — CALLBACK-03 current shape
- `kettle-consumer/src/main/kotlin/dev/kettle/consumer/DerivedJarAssembler.kt` (full read) — CALLBACK-04 current shape
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/ModuleMapping.kt` (lines 1-230 read) — CALLBACK-05 current shape, full enclosing-scope context
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/InlineBodyTransplantRuntimeBacking.kt` (partial read) — named-class-over-anonymous-visitor precedent
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/ClassFileEditor.kt` (grep) — confirms house style of shallow anonymous `ClassVisitor` overrides
- `.planning/phases/117-modulemapping-kt-decomposition/117-01-SUMMARY.md`, `117-02-SUMMARY.md`,
  `117-03-SUMMARY.md`, `117-04-SUMMARY.md` — direct precedent for the exact local-fun extraction shape
  CALLBACK-05 needs, including the proven no-`context(...)`-header-needed finding and the
  parameter-shadowing pitfall
- `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md` — governs every extraction in this phase
- `.claude/skills/kettle-code-comment-hygiene/SKILL.md`, `kettle-gradle-build-hygiene/SKILL.md`,
  `kettle-measurement-first-planning/SKILL.md`, `shared-worktree-foreign-dirty-files/SKILL.md` — read
  in full, informing pitfalls and validation sections above
- `settings.gradle.kts`, and every module's `build.gradle.kts` (`project(":...")` grep) — downstream
  module closure for the Validation Architecture gate list
- `.planning/REQUIREMENTS.md` — requirement text, traceability, project history/context
- `.planning/phases/125-scala3typeref-sealed-hierarchy-remodel/125-GATE-EVIDENCE.md` (existence/size
  check only) — confirms the two-worktree before/after gate-evidence file convention this phase's
  closing plan should follow

### Secondary (MEDIUM confidence)
None used — this is a pure internal-repo refactor phase; no external web source was needed or
consulted.

### Tertiary (LOW confidence)
None.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new library; existing raw ASM / `java.util.zip` / Kotlin stdlib usage confirmed unchanged.
- Architecture: HIGH — every extraction pattern above is either copied from an existing in-repo
  precedent (CALLBACK-01, CALLBACK-05) or a direct, mechanical application of the
  `kotlin-extract-helper-zero-behavior-change` skill to a freshly re-read current file (CALLBACK-02/03/04).
- Pitfalls: HIGH — all four pitfalls are either directly measured in this session (the two
  file-name/line-number drift issues) or sourced from the same milestone's own prior-phase SUMMARY
  files (the shadowing and verbatim-move risks).

**Research date:** 2026-11-06
**Valid until:** Short — this file is specific to the exact current line/shape of four files inside
an active, fast-moving refactor milestone. Re-measure before planning if any other phase of this
milestone (123-129) lands a commit touching any of `ClassFileFacts.kt`, `KotlinJarClassifier.kt`,
`DerivedJarAssembler.kt` (kettle-consumer), or `ModuleMapping.kt` between this research and plan
execution.
