# Phase 102: kotlinx-html — Package-Facade Merge Collision & Hyphen Sanitization - Research

**Researched:** 2026-10-23
**Domain:** Kettle engine internals — cross-file top-level-declaration merging (`kettle-mapper`) and
file-facade naming (`kettle-model`/`kettle-tasty-emitter`). No third-party library research needed; this is
an internal engine bug-fix phase, same as Phases 95-101.
**Confidence:** HIGH — both root causes are located in exact files/lines, and the fix hypothesis for each was
independently verified end-to-end with a real `scalac` 3.9.0 spike (not just read from source).

> **2026-10-23 planning note (superseded by measurement where stated):** the plans, not this file, are what
> executors follow. Measured during planning: (1) `-Dkettle.fixture.filter` does not exist; the consumer
> fixture factory runs all 89 fixtures (~2.5 min) and per-fixture verdicts are read from its JUnit XML. (2) The
> `$default` skips the whole-fixture gate pins for `html`/`body`/`div`/`p`/`htmlObject`/`htmlVar` are a separate
> mechanism (generic receiver type parameter erased to `Object` instead of its `TagConsumer` bound in the
> `$default` descriptor; `html` has no cross-file twin and is skipped identically), so the "re-split the `gapped`
> list" prediction below is unmeasured and likely wrong; omitted-default calls on the generic receiver may still
> fail after this phase. (3) Whether the literal `createHTML().html { body { p { ... } } }` chain compiles after
> the merge depends on `html`'s own block overload (FIDELITY-01, out of scope); 102-03 measures it and 102-04
> applies a ROADMAP premise correction if it is blocked. (4) The merge pass is general: Arrow's `flatMap` and
> kotlinx-datetime's `UtcOffset`/`toLocalDateTime` cross-file collisions are affected too, and
> `ArrowConsumerProofTest` pins the Result `flatMap` bridge on `Result$package$.class`.

<user_constraints>
## User Constraints (from CONTEXT.md)

### Locked Decisions
None — this is an infra/engine-fix phase. `102-CONTEXT.md`'s `<decisions>` section states: "All
implementation choices are at Claude's discretion — pure infrastructure/engine-fix phase. Success criteria
are entirely technical (compiler diagnostics, class-naming sanitization, real-JVM execution), with no
user-facing behavior to design."

### Claude's Discretion
Everything: how to detect/merge the cross-file toplevel collision, how to sanitize the hyphen, how to
structure the fix's tests. The sweep's own disclosure (Phase 91) and the existing pinned-failure tests already
fully specify what "fixed" means.

### Phase Boundary (from CONTEXT.md `<domain>`)
`kotlinx-html`'s own canonical receiver-lambda tag-builder DSL is reachable from Scala for its two in-scope
disclosed causes — the duplicate-toplevel-definition merge refusal, and the hyphenated-source-file
package-object name mismatch — **without touching** the already-tracked, explicitly out-of-scope `html`
default-argument-overload collision (`FIDELITY-01`, this library's 3rd disclosed cause).

### Deferred Ideas (OUT OF SCOPE)
None listed beyond the `FIDELITY-01` guard above — "discussion stayed within phase scope."
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| HTMLDSL-01 | `kotlinx-html`'s duplicate-toplevel-definition collision (nearly every generated tag name declared both generically in one derived package facade and again in a per-container/per-letter facade) no longer causes dotty's TASTY unpickler to refuse the merge the instant either name is referenced. | Root cause located precisely (`KotlinToScala3Mapper.mapModule`, `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:151-157`: one `Scala3ObjectDef`/`$package` facade emitted per Kotlin **source file**, with no cross-file name-collision detection). Fix mechanism (merge colliding same-package names into ONE physical facade before emission) verified end-to-end against real `scalac` 3.9.0 — see "Spike findings" below. Existing precedent for a cross-file consolidation pass already exists in the same file (`relocateCompanionNamedFactories`, lines 171-287) to model the new pass on. |
| HTMLDSL-02 | `kotlinx-html`'s derived package-object backing class name is sanitized the same way Kotlin's own compiler sanitizes a hyphenated source file name (hyphen → underscore), instead of carrying the literal un-sanitized hyphen through to a `NoClassDefFoundError` at real JVM execution. | Root cause located precisely: `KFileDecl.facadeBaseName` (`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:529-534`) sanitizes `.` → `_` but never `-` → `_`. Traced the full consumption chain (`facadeName` → `Scala3ObjectDef.simpleName` → `moduleClassName` → `Scala3TreePickler`'s TASTY name-mangling vs. `KettleClassFileWriter.internalName`'s raw literal concatenation) to the exact name-mismatch mechanism that produces the measured `NoClassDefFoundError`. |
</phase_requirements>

## Summary

Both root causes are narrow, well-isolated bugs in `kettle-mapper`/`kettle-model`, not architectural gaps.
HTMLDSL-02 is a one-line sanitization fix with an obvious, already-precedented test shape (`KotlinDeclsTest`
already tests the dot-sanitization rule this hyphen rule must mirror). HTMLDSL-01 is a real, non-trivial new
engine mechanism — a cross-file, same-package, same-name consolidation pass in `KotlinToScala3Mapper` — but
its design was de-risked with a direct `scalac` 3.9.0 experiment (see "Spike findings") that proves the exact
shape of fix needed and rules out two tempting wrong designs (emitting the two overloads from two separate
files, even compiled together in one invocation, does NOT work; they must land in the *same* derived
`Scala3ObjectDef`/physical class).

**Primary recommendation:** For HTMLDSL-02, add `.replace('-', '_')` next to the existing `.replace('.', '_')`
in `KFileDecl.facadeBaseName`. For HTMLDSL-01, add a new pass in `KotlinToScala3Mapper.mapModule` (modeled on
the existing `relocateCompanionNamedFactories` pass) that, for every package, groups all per-file
`$package`-facade methods/values by simple name; wherever a name is contributed by more than one file's
facade, merges **all** of that name's definitions into a single shared facade-object per colliding-name-group
(not a whole-file merge), leaving every non-colliding name in its original per-file facade untouched.

## Standard Stack

Not applicable — no new third-party library or dependency is introduced by this phase. The only "stack" fact
relevant to planning is the pinned toolchain this phase's acceptance tests run against:

| Component | Version | Purpose |
|-----------|---------|---------|
| `org.jetbrains.kotlinx:kotlinx-html-jvm` | `0.12.0` | The real published jar this phase derives and proves against (already resolved via `kotlinxHtmlProbe`, system property `kettle.kotlinxHtmlJvm.files`; no new Gradle wiring needed). |
| `scala3-compiler_3` | `3.9.0` | The single Scala matrix leg (per `kettle-test-authoring` skill — the second leg was retired project-wide 2026-10-02). Already cached locally; used directly in this research's own spike. |

No `npm install`/new dependency section applies to this Kotlin/Scala engine-internals phase.

## Architecture Patterns

### Where each root cause lives

```
kettle-model/
└── intermediate/KotlinDecls.kt           # KFileDecl.facadeBaseName (HTMLDSL-02 fix site)

kettle-metadata-frontend/
└── MetadataModuleExtractor.kt            # Builds one FileGroup per (packageName, SourceFile) --
                                           # confirms kotlinx-html's body/div/p ARE genuinely
                                           # different Kotlin source files (not a multi-file-class-part
                                           # merge problem; that mechanism already merges correctly,
                                           # see lines 138-183 and their own extensive KDoc).

kettle-mapper/
└── KotlinToScala3Mapper.kt
    ├── mapModule() (151-157)             # files.map { file -> file to file.map() } -- ONE
    │                                      # Scala3ObjectDef per KFileDecl/file, no cross-file pass.
    ├── relocateCompanionNamedFactories() (171-287)  # EXISTING precedent for a cross-file,
    │                                      # same-package consolidation pass -- model the new
    │                                      # HTMLDSL-01 pass on this one's shape.
    └── KFileDecl.map() (289-...)          # facadeName = "${facadeBaseName}$package" (327) --
                                           # consumes the buggy facadeBaseName for HTMLDSL-02.

kettle-tasty-emitter/
├── pickle/Scala3TreePickler.kt:729       # moduleClassNameRef(obj) -- encodes objectDef.moduleClassName
│                                          # ("$simpleName$") into TASTY using SCALA identifier-mangling
│                                          # rules (hyphen -> $minus). This is the string scalac's
│                                          # compiled caller looks up at class-load time.
├── classfile/KettleClassFileWriter.kt:61 # internalName(packageName, simpleName) -- RAW literal
│                                          # concatenation, NO mangling. This is the string the derived
│                                          # jar's backing .class entry is actually written under.
└── classfile/RuntimeBackingPass.kt:313-320  # RuntimeBackingKind.MODULE_FACADE -- writes
                                           # rootDir.resolve(spec.moduleInternalName + ".class"),
                                           # spec.moduleInternalName traced from the same unsanitized
                                           # objectDef.simpleName (RuntimeBackingSpec.kt:617-619).
```

### Pattern 1: Cross-file, same-package consolidation pass (for HTMLDSL-01)

**What:** A pass that runs after `files.map { file -> file to file.map() }` (replacing or extending what
`relocateCompanionNamedFactories` already does in the same slot) that:
1. Groups every per-file facade's methods/values by `(packageName, simpleName)`.
2. For any simple name contributed by **more than one** file's facade, collects every overload of that name
   from every contributing file into one list.
3. Removes those members from their original per-file facades.
4. Emits them instead on a single shared facade `Scala3ObjectDef` — one per **colliding-name-group** (not one
   giant per-package object unless every name in the package collides), reusing the already-existing
   per-member `jvmOwnerInternalName`/`jvmOwnerIsStatic` facts (already correctly populated per-function from
   the metadata front-end's own `internalName`/`facadeInternalName`, see `MetadataModuleExtractor.kt:127` and
   `:174`) so each merged method's runtime-backing forwarder still targets its **own real** host class
   (`Gen_consumer_tagsKt` vs. `Gen_tags_hKt`), not the shared facade's name.
5. Feeds the already-existing `resolveOperatorAliasCollisions`/`resolveDefaultOverloadCollisions` machinery
   on the now-co-located member list, to catch any TRUE duplicate (identical JVM descriptor, not a genuine
   overload) the same way within-one-file collisions are already handled.

**When to use:** Exactly when a package has two or more Kotlin source files (hence two or more
`KFileDecl`s/would-be `$package` facades) that declare a top-level function or property with the identical
simple name. (Non-colliding names across files are already fine and must NOT be touched — see Spike finding
#1 below: merging unrelated names into one shared object is unnecessary and would be a larger blast radius
than the bug requires.)

**Why this is required (not just "nice to have") — spike evidence:**
```
// Source: real scalac 3.9.0, invoked in-process via the project's own ScalaOracle
// (kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt), spike reverted after measuring.

// (a) Two SEPARATE compiled units (A$package.tasty declaring `extension (c: Consumer) def body(x: Int)`,
//     B$package.tasty declaring `extension (h: HTML) def body(x: String)`, HTML <: Consumer), both on one
//     consumer's classpath:
"Toplevel definition body is defined in ... B$package.tasty and also in ... A$package.tasty
 Keeping only the definition in ... B$package.tasty"   // WARNING ONLY, not a hard error here

// Calling h.body("x") (h: HTML) -- succeeds, because the "kept" definition (B, the specific HTML one)
// happens to be the one this call needs.
//
// Calling c.body(1) (c: Consumer, the GENERIC-only-applicable call) on that SAME classpath -- FAILS:
"value body is not a member of spike3.Consumer.
 An extension method was tried, but could not be fully constructed: ...
     Found:    (c : spike3.Consumer)
     Required: spike3.HTML"
// The GENERIC overload (A) was silently discarded entirely -- not "refused", DROPPED.

// (b) Compiling BOTH `extension` defs physically inside ONE file/compile unit -> ONE $package.tasty:
// compiles cleanly, ZERO warnings, and a consumer calling BOTH h.body("x") AND c.body(1) against that
// ONE merged unit succeeds for BOTH calls.
```
This proves the real, measured mechanism: dotty's TASTY unpickler does not actually refuse every reference
to a colliding name — it silently keeps exactly one of the two colliding definitions (which one appears to be
classpath/entry-order dependent, not deterministic by "most specific") and discards the other from the symbol
table entirely. Any call that specifically needed the discarded overload's receiver type then fails to find
the member at all. This matches the measured kotlinx-html error exactly: `body`'s GENERIC version was
evidently the one discarded, so `h.body { ... }` on the `HTML`-typed receiver (needing the DISCARDED specific
overload that HTML — not generic `TagConsumer` — requires) failed with "value body is not a member of
kotlinx.html.HTML". The only design that removes the ambiguity entirely is physically co-locating both
overloads in the same derived class/TASTY unit, which the spike confirms compiles and resolves correctly.

**Important negative result also measured:** compiling two separate *source files* (not already-compiled
TASTY) declaring the same top-level name together in ONE `scalac` invocation does **not** work either —
`scalac` itself rejects it with `[E161] Naming Error: body is already defined ... Note that overloaded methods
must all be defined in the same group of toplevel definitions`. So "just compile all of kotlinx-html's
`.kt`-derived Scala sources together" would not help even if Kettle worked from intermediate Scala source —
the merge must happen at the **Kettle model level**, producing one `Scala3ObjectDef` (one file's worth of
top-level definitions), before anything is pickled to TASTY.

### Pattern 2: Single source of truth for facade-base-name sanitization (for HTMLDSL-02)

**What:** `KFileDecl.facadeBaseName` is read by every consumer that needs the derived package-object's base
name (`KotlinToScala3Mapper.KFileDecl.map()` line 327 for the main facade; `MetadataModuleExtractor.kt:261`
for type-alias registration; `Scala3TypeMapping.kt:441` for alias module naming). Fixing the getter fixes
every consumer uniformly — there is no second place that independently re-derives this name from the file
name string.

```kotlin
// Source: kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:529-534 (current, buggy)
val facadeBaseName: String
    get() = fileName
        .substringAfterLast('/')
        .substringBeforeLast('.')
        .replace('.', '_')
        .replaceFirstChar { it.uppercaseChar() }
```
The fix is adding `.replace('-', '_')` to the same chain (order relative to the other `.replace` does not
matter here since `.` and `-` never co-occur adjacently in the measured fixture names, but keep it next to
the existing dot-replace for readability and so the next sanitization fact lands beside it).

**Why this one line is the whole fix — traced consumption chain:**
1. `facadeName = "${facadeBaseName}$package"` becomes `Scala3ObjectDef.simpleName` (`KotlinToScala3Mapper.kt:327-330`).
2. `Scala3ObjectDef.moduleClassName get() = "$simpleName$"` (`kettle-model/.../scala3/Scala3Tree.kt:812`).
3. `Scala3TreePickler.kt:729`'s `moduleClassNameRef(obj)` encodes that name into TASTY using Scala's own
   identifier-mangling rules (a literal `-` is not a legal Scala identifier character, so it is encoded the
   same way a Scala source file would spell it backtick-quoted: `$minus`) — this is the string the derived
   jar's TASTY tells `scalac`'s compiled caller to `Class.forName`/link against at runtime.
4. Separately, `KettleClassFileWriter.internalName(packageName, simpleName)` (`KettleClassFileWriter.kt:61-67`)
   is a **raw literal string concatenation with no mangling at all** — `RuntimeBackingSpec.allFor` (lines
   617-619) calls this with the SAME unsanitized `simpleName`/`moduleClassName`, and `RuntimeBackingPass.kt`'s
   `MODULE_FACADE` branch (lines 313-320) writes the backing `.class` file to the derived jar under that raw,
   un-mangled, literal-hyphen path.
5. Steps 3 and 4 therefore write/reference **two different strings** for what should be the same class:
   `Gen$minusconsumer$minustags$package$` (what TASTY told `scalac` to look for) vs. a class actually written
   under the literal-hyphen path (if anything was written there at all under that literal name). At real JVM
   execution, the class the TASTY-compiled caller looks for is missing — `NoClassDefFoundError`.
6. Sanitizing the hyphen in `facadeBaseName` makes BOTH paths use the identical string
   (`Gen_consumer_tags$package$`, with no illegal-for-Scala-identifier character anywhere), eliminating the
   mismatch. This is exactly the same shape as the already-working, non-hyphenated `stream.kt` →
   `Stream$package` case (confirmed working today, per the evidence file: `createHTML`'s own defaults pass).

**Verification step for the plan to include:** confirm with `unzip -l`/`jar tf` on the FRESH (cache-cleared)
derived kotlinx-html jar, both BEFORE and AFTER the fix, exactly which class-file entries exist for
`Gen-consumer-tags`/`Gen_consumer_tags`, to nail down definitively whether step 4 above currently writes
nothing, or writes a now-dead literal-hyphen entry nothing references. Either way the one-line fix resolves
the TASTY/bytecode-name mismatch; this verification is about precision in the plan's own measured-evidence
discipline, not about whether the fix is correct.

### Recommended order of landing

1. **HTMLDSL-02 first** (hyphen sanitization) — strictly simpler, fully isolated, zero interaction with
   HTMLDSL-01's new merge pass. Landing it first means the HTMLDSL-01 work is tested against a jar whose
   facade names are already correct, avoiding a confusing double-variable debug session.
2. **HTMLDSL-01 second** (cross-file merge pass) — depends on nothing from step 1, but is more valuable to
   verify in isolation once facade naming is no longer a confound.

### Anti-Patterns to Avoid

- **Whole-package merge instead of colliding-name-group merge:** Do not consolidate every top-level member of
  every file in a package into one giant facade just because kotlinx-html happens to have ~130 colliding tag
  names. Only names that actually collide across files need to move; this keeps the change's blast radius
  proportional to the bug and avoids perturbing every other library's already-working per-file facade
  derivation (e.g. Arrow's own disclosed, explicitly-not-this-phase's-problem toplevel collision, still
  governed by the `kettle-toplevel-name-collisions` skill's "disclose, don't silently merge" guidance for
  cases this phase does not touch).
- **Assuming a dotty hard refusal on every reference:** The measured behavior is "keep one, silently drop the
  other," not a blanket refusal. A fix that merely silences the warning (e.g. suppressing one facade) without
  physically co-locating both overloads will still break whichever overload got dropped — exactly the
  `kettle-toplevel-name-collisions` skill's warning: "Do not silence one facade to make the error go away
  unless a test proves the surviving facade's call still executes end to end."
- **Fixing `jvmFacadeInternalName` instead of `facadeBaseName`:** `jvmFacadeInternalName` is already correct
  (read directly from the real class's ASM internal name, not derived from the file-name string at all) —
  verified by reading `MetadataModuleExtractor.kt:127` (`group.facadeInternalName = internalName`, the real
  class's own internal name). The bug is purely in the **separate** `facadeBaseName`-derived TASTY/backing
  module name, not in per-method host resolution.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Detecting a true JVM-descriptor duplicate vs. a genuine overload once same-name members are co-located | A new descriptor-equality check | `JvmErasure.overloadKey`/`resolveDefaultOverloadCollisions` (already used by `relocateCompanionNamedFactories` at the same call site shape) | Already handles default-argument collisions and descriptor equality correctly; reinventing it risks missing a case the existing collision machinery already covers (e.g. default-argument bridges). |
| Cross-file, same-package consolidation scaffolding | A bespoke new traversal over `KModule.files` | Model directly on `relocateCompanionNamedFactories`'s existing shape (flatten per-file units, build an index keyed by `(pkg, name)`, mutate `result` in place, track `removedIndices`) | This exact pattern (build an index over all per-file facades, re-home colliding members, prune now-empty facades) already exists in the same file for the companion-factory case; HTMLDSL-01 is structurally the same shape, just keyed by cross-file name collision instead of companion-class-name collision. |

**Key insight:** Kettle's mapper already has one working example of "detect a cross-file naming fact, re-home
the colliding members into a single physical location, leave everything else untouched." HTMLDSL-01 is not a
new category of problem for this codebase — it is the same category of problem the companion-factory
relocation already solved once.

## Common Pitfalls

### Pitfall 1: Testing the merge fix with a call shape that happens to work before the fix lands
**What goes wrong:** Because dotty's behavior is "keep one of the two, drop the other" rather than a blanket
refusal, a RED-first test that only exercises the overload dotty happens to keep will pass even on the
unfixed tree, giving a false green.
**Why it happens:** The measured bug is order/entry-dependent, not a deterministic hard failure on every call.
**How to avoid:** The RED test (before the fix) must call BOTH the generic-receiver shape and the
specific-receiver shape (mirroring the existing `NestedProbe`/`DivProbe` fixtures, which already do call the
nested receiver-lambda chain through the specific container type) and assert the compile failure text
currently pinned (`"Toplevel definition body is defined in"`/`"Toplevel definition div is defined in"` in
`kotlinx-html-nested-body-toplevel-collision`/`kotlinx-html-div-toplevel-collision`). After the fix, both
calls must compile and execute, restoring the real value assertions those fixtures' own `description=` lines
already name as the target state.
**Warning signs:** A green run on the unfixed tree for a *new* test that only exercises the generic-TagConsumer
form (e.g. `createHTML().body { ... }` without ever routing through a concrete `HTML`/`DIV` receiver).

### Pitfall 2: Forgetting the already-tracked `FIDELITY-01` exclusion
**What goes wrong:** Fixing the toplevel-merge collision makes `html`, `body`, `div`, `p` compile further than
before; it is tempting to also "just fix" `html`'s own default-argument-overload collision
(`html(classes,xml: String)` vs. `html(classes,block: Function1)`) while already touching this area, since the
derivation report's `mapperUnsupported` entries for `html` explicitly cite `FIDELITY-01`.
**Why it happens:** `FIDELITY-01` is a different, already-tracked, cross-library default-argument-overload
category (not specific to kotlinx-html), and this phase's own success criterion #4 explicitly requires it to
be "confirmed still present and still out of scope after this phase closes — not accidentally fixed (scope
creep) and not regressed."
**How to avoid:** Keep a dedicated tripwire test (the existing `kotlinx-html-block-overload-gap` fixture
already pins `"Required: String"` for this exact collision) and re-run it unmodified after the fix lands; it
must still fail the same way.
**Warning signs:** `html`'s own `mapperUnsupported` entries disappearing from the derivation report, or the
`kotlinx-html-block-overload-gap`/`kotlinx-html-string-overload-runtime-gap` fixtures flipping green
unexpectedly.

### Pitfall 3: Trusting `jvmOwnerInternalName.ifEmpty { facade.jvmFacadeInternalName }` fallback after the merge
**What goes wrong:** If a future refactor of the merge pass ever clears or recomputes a moved method's
`jvmOwnerInternalName`, the fallback to the SHARED facade's `jvmFacadeInternalName` would silently route the
runtime-backing forwarder to the WRONG real host class (the shared facade's host, not the method's own
original file's host), producing `NoSuchMethodError` at a real JVM call.
**Why it happens:** `RuntimeBackingSpec`'s forwarder-host resolution (`RuntimeBackingSpec.kt:1319` and
siblings) falls back to the owning `objectDef`'s own `jvmFacadeInternalName` whenever a method's own
`jvmOwnerInternalName` is empty — a perfectly correct fallback for a method that always lived on its facade,
but wrong for a method relocated FROM a different file's facade.
**How to avoid:** The merge pass must carry each method's already-correct, per-origin `jvmOwnerInternalName`
unchanged when moving it into the shared facade (it already should be non-empty for every top-level function,
per `MetadataModuleExtractor.kt:127`/`:174` — confirm this with a `javap`/direct model assertion rather than
assuming).
**Warning signs:** A merged call compiling cleanly but throwing `NoSuchMethodError` naming the SHARED facade's
class instead of the real per-tag host class (`Gen_tags_hKt`, `Gen_tag_groupsKt`, etc.) at real JVM execution.

## Code Examples

### Existing cross-file consolidation precedent to model HTMLDSL-01's new pass on
```kotlin
// Source: kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt:171-287
// (relocateCompanionNamedFactories -- read in full before writing the new pass; it already
// demonstrates: flattening (KFileDecl, MappedUnit) pairs across files, building a (pkg, name)-keyed
// index, mutating a mutable `result` list in place, tracking `removedIndices` for now-empty facades,
// and refusing with a precise diagnostic when a member can't safely be relocated.)
private fun relocateCompanionNamedFactories(
    perFile: List<Pair<KFileDecl, List<MappedUnit>>>,
): List<MappedUnit> { /* ... */ }
```

### The exact sanitization rule to mirror (kotlinc's own convention, already tested for `.`)
```kotlin
// Source: kettle-model/src/test/kotlin/dev/kettle/model/intermediate/KotlinDeclsTest.kt:55-60
// (the existing dot-sanitization test this phase's new hyphen test should sit directly beside)
fun `facadeBaseName turns extra dots into underscores the way kotlinc names the facade class`() {
    assertEquals(
        "CompletionHandler_common",
        KFileDecl("kotlinx.coroutines", "CompletionHandler.common.kt").facadeBaseName,
    )
    assertEquals("AtomicFU_common", KFileDecl("kotlinx.atomicfu", "AtomicFU.common.kt").facadeBaseName)
}
// New test to add alongside it, per the evidence file's own measured real-JVM fact:
// assertEquals("Gen_consumer_tags", KFileDecl("kotlinx.html", "gen-consumer-tags.kt").facadeBaseName)
```

## State of the Art

Not applicable in the usual "library version drift" sense — this is a from-scratch engine mechanism, not a
library upgrade. The one relevant "old vs. new" fact is purely about Kettle's own prior behavior:

| Old (current) behavior | New (required) behavior | Why Changed | Impact |
|------------------------|--------------------------|--------------|--------|
| One `$package` facade emitted per Kotlin source file, unconditionally | Same-package, same-name collisions across files consolidated into one shared facade before TASTY emission | Dotty's TASTY unpickler silently drops one of two same-named toplevel definitions split across separate compiled units (measured, Spike finding above) | Every nearly-universally-duplicated kotlinx-html tag name (`body`, `div`, `p`, ~130 total) becomes reachable instead of having one of its two receiver-typed overloads silently vanish |
| `facadeBaseName` sanitizes `.` only | `facadeBaseName` sanitizes both `.` and `-` | Matches kotlinc's own real file-name-to-facade-class sanitization rule exactly | Any hyphenated Kotlin source file's facade becomes loadable at real JVM execution instead of throwing `NoClassDefFoundError` |

**Deprecated/outdated:** Nothing is being deprecated; both fixes are additive/corrective.

## Open Questions

1. **Does the derived jar currently write ANYTHING under the literal-hyphen path for the `MODULE_FACADE`
   backing class, or does it write nothing at all for that name?**
   - What we know: `KettleClassFileWriter.internalName` performs no mangling, so if a backing class IS
     written, it would be written under the literal-hyphen internal name (`kotlinx/html/Gen-consumer-tags$package$.class`,
     which is a legal — if unusual — JVM internal name). The TASTY-side reference is `$minus`-mangled instead.
   - What's unclear: whether `RuntimeBackingPass`'s `MODULE_FACADE` branch is even reached for this spec at
     all (vs. being skipped earlier for an unrelated reason that happens to coincide).
   - Recommendation: have the implementing plan run `unzip -l`/`jar tf` on a fresh, cache-cleared derived
     kotlinx-html jar BEFORE touching any code, to settle this precisely as the plan's own first measurement
     step (per `kettle-measurement-first-planning`). It does not change which line needs fixing, only the
     plan's own stated evidence precision.

2. **What determines WHICH of the two colliding definitions dotty keeps (classpath entry order, jar-internal
   zip entry order, or something else)?**
   - What we know: in the research spike, the LATER-added `extraClasspath` entry's definition was kept both
     times (not "most specific" or "alphabetically first").
   - What's unclear: whether this generalizes to the real kotlinx-html single-jar case, where both
     `Gen_consumer_tagsKt` and `Gen_tags_hKt` live in the SAME jar (not separate classpath entries as in the
     spike) — the ordering rule inside one jar's own zip-entry enumeration may differ from across-classpath
     ordering.
   - Recommendation: not needed for the fix (the fix removes the ambiguity entirely by not relying on dotty's
     pick-one behavior at all), but worth a one-line note in the fix's own test KDoc so a future reader does
     not assume the pre-fix behavior was deterministic in a way it was not measured to be.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Kotlin test sources) + real `scalac` 3.9.0 via `ScalaOracle` (in-process `dotty.tools.dotc.Driver`) |
| Config file | `kettle-testkit/build.gradle.kts` (existing `kotlinxHtmlProbe` configuration, `ScalaOracle` wiring already present — no new Gradle wiring needed) |
| Quick run command | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*"` (HTMLDSL-02 unit level); `./gradlew :kettle-mapper:test --tests "*<NewMergeTest>*"` (HTMLDSL-01 unit level) |
| Full suite command | `./gradlew :kettle-testkit:test --tests "*KotlinxHtml*"` (whole-fixture + consumer-proof gate, single Scala leg per `kettle-test-authoring`) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| HTMLDSL-01 | Nested `createHTML().html { body { p { ... } } } }` compiles under `-Werror` and executes correctly on a real JVM | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-nested-body-toplevel-collision` | ✅ exists as a pinned-failure fixture (`kotlinx-html-nested-body-toplevel-collision`); flip its `expect=compile-error`/`expected.check` to a real value assertion once fixed |
| HTMLDSL-01 | `div`'s own `classes` default, both supplied and omitted, round-trips correctly | integration (consumer fixture) | same factory, filtered to `kotlinx-html-div-toplevel-collision` | ✅ exists as a pinned-failure fixture; flip to value assertion |
| HTMLDSL-01 | Unit-level: two same-package, same-name file facades merge into one `Scala3ObjectDef` with both overloads, no refused/dropped member | unit | new test in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/` mirroring `relocateCompanionNamedFactories`'s own existing test coverage shape | ❌ Wave 0 — new test file/method needed |
| HTMLDSL-02 | `facadeBaseName` sanitizes a hyphenated file name the way kotlinc does | unit | `./gradlew :kettle-model:test --tests "*KotlinDeclsTest*"` | ✅ file exists; add one new assertion beside the existing dot-sanitization test |
| HTMLDSL-02 | The ONE `html` overload Scala can select compiles AND executes (no `NoClassDefFoundError`) at real JVM execution | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-string-overload-runtime-gap` | ✅ exists as a pinned-failure fixture (`expect=runtime-error`); flip to `expect=success` + real value assertion |
| HTMLDSL-01+02 (whole-fixture gate, both clean/gapped split) | The real jar derives and the tag-builder smoke call sites' gate matches the measured report exactly | integration (whole-fixture) | `./gradlew :kettle-testkit:test --tests "*KotlinxHtmlRealLibraryConsumerProofTest*"` | ✅ exists (`KotlinxHtmlRealLibraryConsumerProofTest.kt`); its `gapped` list (currently `html, body, div, p, htmlObject, htmlVar`) must be re-split once `body`/`div`/`p` clear their OWN gap while `html` stays gapped for the explicitly out-of-scope `FIDELITY-01` reason |
| FIDELITY-01 regression guard (success criterion #4) | `html`'s default-argument-overload collision stays present, unregressed | integration (consumer fixture) | `./gradlew :kettle-testkit:test --tests "*ConsumerFixtureFactoryTest*" -Dkettle.fixture.filter=kotlinx-html-block-overload-gap` | ✅ exists (`kotlinx-html-block-overload-gap`, `expect=compile-error`, pinned on `"Required: String"`) — must stay red-as-expected after this phase, unmodified |

### Sampling Rate
- **Per task commit:** the relevant filtered `--tests` command above for whichever requirement the task touches.
- **Per wave merge:** `./gradlew :kettle-testkit:test --tests "*KotlinxHtml*"` (full fixture family + whole-jar gate).
- **Phase gate:** Full suite green (including the unchanged `FIDELITY-01` guard fixture) before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] A new unit test file/method for the cross-file merge pass itself, in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/KotlinToScala3MapperTest.kt` (confirm exact existing file name before creating a new one — grep for `relocateCompanionNamedFactories` tests first, since the new pass's tests belong beside them).
- [ ] No new framework/config install needed — `ScalaOracle`, `ConsumerFixtureFactoryTest`, and the
  `kotlinxHtmlProbe` Gradle configuration already exist and already resolve the real `0.12.0` jar.

## Sources

### Primary (HIGH confidence — real codebase reads + a direct, reverted `scalac` 3.9.0 spike)
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt` — `mapModule`,
  `relocateCompanionNamedFactories`, `KFileDecl.map()` (facade emission + existing collision-handling
  precedent).
- `kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:500-538` — `KFileDecl`,
  `facadeBaseName` (the HTMLDSL-02 bug site).
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt` — confirms
  kotlinx-html's colliding tag names come from genuinely separate `FileFacade` entries (not a
  `MultiFileClassPart` merge problem — that mechanism's own extensive KDoc, lines 138-183, already documents
  why it merges correctly today), and confirms per-method `jvmOwnerInternalName` is already correctly set
  from the real class's own ASM internal name.
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:729`,
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/KettleClassFileWriter.kt:61-67`,
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:612-630`,
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt:313-320` — traced
  consumption chain for the HTMLDSL-02 name mismatch.
- Direct `scalac` 3.9.0 experiment run via the project's own `ScalaOracle`
  (`kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaOracle.kt`), in a throwaway test file created,
  run, and deleted during this research (not committed; `git status` confirmed clean afterward) — proved (a)
  two separate `$package.tasty` units sharing a toplevel name make dotty silently drop one and keep the
  other, order-dependent, not a blanket refusal; (b) the ONLY design that removes the ambiguity is physically
  co-locating both overloads in one compiled unit; (c) `scalac` itself refuses same-named top-level overloads
  split across two separate SOURCE files even compiled together in one invocation (`[E161]`), ruling out "just
  merge at the Scala-source level" as a viable alternative to merging at the Kettle model level.
- `.planning/phases/91-sweep-wave-2-collections-logging-html-reified/91-EVIDENCE-kotlinx-html.md` — the
  original measured disclosure (exact `javap` output, exact dotty error text, exact derivation-report counts).
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxHtmlRealLibraryConsumerProofTest.kt` —
  the existing whole-fixture gate test to adjust once `body`/`div`/`p` clear their skip.
- `kettle-testkit/src/test/resources/consumerFixtures/kotlinx-html-{nested-body-toplevel-collision,
  div-toplevel-collision,string-overload-runtime-gap,block-overload-gap,defaults-probe-boolean-args,
  tagconsumer-interface-members}/` — the exact pinned failure text/fixtures to flip or (for
  `block-overload-gap`) deliberately leave untouched.
- `docs/FEATURE_PARITY.md` lines 421-442 — the existing Known-gaps disclosure text this phase supersedes for
  its two in-scope causes, leaving the third (`FIDELITY-01`-tracked) cause's wording in place.
- `.claude/skills/kettle-toplevel-name-collisions/SKILL.md`,
  `.claude/skills/kettle-emitted-hierarchy-load-errors/SKILL.md`,
  `.claude/skills/kettle-measurement-first-planning/SKILL.md`,
  `.claude/skills/kettle-finding-triage/SKILL.md`,
  `.claude/skills/kettle-test-authoring/SKILL.md` — project conventions this phase's plan must follow
  (RED-first for the merge fix as new feature work; GREEN-first is not applicable since nothing here is a
  regression fixture for already-shipped behavior; gap-pinning/tripwire discipline for keeping `FIDELITY-01`
  visibly unregressed).

### Secondary / Tertiary
None used — every claim above is grounded in a direct source read or a direct, reproducible compiler
experiment; no unverified WebSearch claims were needed for this internal-engine phase.

## Metadata

**Confidence breakdown:**
- HTMLDSL-02 root cause + fix: HIGH — single-line bug, full consumption chain traced through actual source,
  matches the already-working non-hyphenated control case (`stream.kt`/`Stream$package`).
- HTMLDSL-01 root cause + fix design: HIGH — mechanism independently reproduced and the exact fix shape
  (physical co-location, not merely silencing a warning) verified against a real `scalac` 3.9.0 compile, not
  inferred from documentation or training data.
- Test/validation mapping: HIGH — every fixture cited was read directly; none inferred.

**Research date:** 2026-10-23
**Valid until:** Effectively indefinite for the root-cause analysis (it is this specific codebase's own
source, not an external API that drifts) — but re-verify against `HEAD` before executing if significant time
passes, per `kettle-finding-triage`'s "a diagnosed bug may already be fixed" discipline.
