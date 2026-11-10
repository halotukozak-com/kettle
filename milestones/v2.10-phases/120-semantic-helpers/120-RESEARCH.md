# Phase 120: Semantic Helpers - Research

**Researched:** 2026-11-05
**Domain:** Kotlin refactoring inside a Kotlin-to-Scala3 derivation compiler (`kettle-model`, `kettle-mapper`,
`kettle-tasty-emitter`, `kettle-metadata-frontend`) -- replacing raw structural/bit-mask checks with named
semantic predicates, with one disclosed, narrow gap closure bundled in.
**Confidence:** HIGH (every finding below is confirmed by reading the exact current-HEAD source, not by
trusting ROADMAP's line citations or training-data assumptions)

## Summary

Phase 120 is the first phase in the v2.10 milestone that is not a pure, zero-behavior-change refactor: HELPER-01
bundles one real, disclosed gap closure (`JvmErasure.kt:103`) inside an otherwise pure semantic-helper
extraction. Research confirms the ROADMAP's premise is exactly right for that one site, confirms the other
two "isScalaArray" call sites are safe to unify despite looking superficially different, and finds that the
6+1 ASM access-flag bit-tests for HELPER-02/HELPER-03 all live in one module (`kettle-metadata-frontend`)
that has **no access** to the existing `AccessFlag`/`disjoint` predicate pattern the `kettle-kotlin-idiom-helpers`
skill points at, because that pattern lives in `kettle-tasty-emitter`'s `emitter/asm/AsmCode.kt` -- a file
inside this milestone's own excluded directory, and a module `kettle-metadata-frontend` does not even depend
on. New, small predicate declarations following that pattern's *shape* (not its code) are needed instead.

This is also the first phase in the milestone to touch `kettle-model`'s own `src/main` directly
(`Scala3Tree.kt`, `JvmErasure.kt`) -- every prior phase (114-119) only ever touched `kettle-mapper`,
`kettle-tasty-emitter`, `kettle-compiler-plugin`, or `kettle-metadata-frontend`. The established "6-module
before/after gate" (`kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`, `kettle-consumer`,
`kettle-testkit`, `kettle-metadata-frontend`) never included `kettle-model` itself, simply because nothing
before this phase needed it to. The planner must add `kettle-model`'s own test module to the gate.

**Primary recommendation:** Treat this phase as two fully independent tracks that can run in separate plan
waves: (A) `isScalaArray` in `kettle-model` + 2 call-site rewires (`kettle-mapper`, `kettle-tasty-emitter`),
with ONE RED-first new test proving the `JvmErasure.kt:103` gap closure (per `kettle-test-authoring`'s
feature-work discipline, not the project's usual GREEN-first regression-pin discipline); and (B) 5 new named
ASM predicates defined once in `kettle-metadata-frontend` + 5 call-site rewires across that module's own
files, zero new test needed (every site stays a pure, provably zero-behavior-change extraction). Track A and
Track B touch disjoint modules and can be planned/executed as parallel waves.

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| HELPER-01 | A `Scala3TypeRef.isScalaArray` predicate replaces 3 independently-derived raw `packageName`/`simpleName` checks for "is this `scala.Array[_]`", closing `JvmErasure.kt:103`'s latent gap as a disclosed side effect. | See "The 3 isScalaArray Call Sites" and "The JvmErasure.kt:103 Gap -- Confirmed Real and Confirmed Latent" below. Exact line numbers, exact current code, and a proof that the other two sites are safe to tighten too. |
| HELPER-02 | Named ASM access-flag predicates (`MethodNode.isStatic`, `ClassNode.isInterfaceFlag`, `ClassNode.isAnnotationClass`) replace 6 raw bit-tests in `kettle-metadata-frontend`. | See "The 6 HELPER-02 Bit-Tests" below. All 6 sites found, quoted, and mapped to exactly 4 distinct predicate declarations (one more receiver type than the ROADMAP names -- `InnerClassNode`). |
| HELPER-03 | A named compound predicate (`MethodNode.isInstanceVisible`) replaces `InheritedPropertyNames.kt:137`'s raw `(access and (ACC_STATIC or ACC_PRIVATE)) == 0` bit-mask. | See "The HELPER-03 Compound Predicate" below. Line number confirmed accurate (unlike several prior-phase ROADMAP citations), semantics confirmed against the file's own KDoc, name confirmed to fit. |
</phase_requirements>

## Standard Stack

No new library or dependency is needed anywhere in this phase. Every file touched already imports
`org.objectweb.asm.Opcodes` / `org.objectweb.asm.tree.{ClassNode,MethodNode,InnerClassNode}` (HELPER-02/03)
or already references `Scala3TypeRef`/`Name` (HELPER-01). This is a same-module, same-dependency-set,
pure-Kotlin refactor.

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| New extension predicates defined fresh in `kettle-metadata-frontend` for HELPER-02/03 | Reuse `kettle-tasty-emitter`'s existing `AccessFlag` value class + `disjoint` infix (the pattern the `kettle-kotlin-idiom-helpers` skill explicitly points at) | **Not available.** That type lives in `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/AsmCode.kt` -- inside this milestone's own `Out of Scope` excluded directory (`.../emitter/{classfile,asm}/`), AND `kettle-metadata-frontend` has no Gradle dependency edge on `kettle-tasty-emitter` in production code (only the reverse: `kettle-tasty-emitter`'s own tests depend on `kettle-metadata-frontend`). Reusing it would require either touching the excluded directory or adding a new cross-module production dependency -- both out of scope. Follow the pattern's *shape* (plain named `val X.isY: Boolean get() = (access and ACC_Y) != 0`), not its value-class machinery. |
| A member property `val Scala3TypeRef.isScalaArray` placed alongside `isNested`/`isApplied` inside the `Scala3TypeRef` class body | A literal top-level Kotlin `fun Scala3TypeRef.isScalaArray()` extension declaration (matching the ROADMAP's exact word "extension") | The class's own existing sibling predicates (`isNested`, `isApplied`) are member computed properties, not top-level extension functions, and the private companion constant `scalaPkg` they could all share is only visible to class members, not to a top-level extension declared outside the class body. The project's own `AccessFlag.isPublic`/`isStatic` precedent (`kettle-kotlin-idiom-helpers` skill) is *also* a member property on a value class, not a literal `fun T.x()` extension -- "extension" in this project's vocabulary means "named semantic predicate replacing a raw check," not literally Kotlin's `fun Receiver.name()` syntax. A member property is the lower-risk, more-consistent-with-local-precedent choice; it needs zero visibility widening. |

## Architecture Patterns

### Pattern: Named boolean predicate as a computed member property, not a free function

Every existing precedent in this repo for "replace a raw structural/bit check with a semantic predicate" is a
computed `val` with a `get()` body, placed as close as possible to the type it describes, never a function
that takes the type as a parameter and never a top-level extension when the type's own file already hosts
sibling predicates as members. Follow this for all 5 new ASM predicates and for `isScalaArray`.

### Don't widen visibility to reuse a constant across files

`Scala3TypeRef`'s companion already defines `private val scalaPkg = Name("scala")`, reused by `NOTHING`,
`ANY`, `UNIT`, etc. `isScalaArray` can reuse it for free if defined as a member *inside* `Scala3TypeRef`'s own
class body (companion-private members are visible to the whole enclosing class). Defining it instead as a
top-level declaration in the same file would require widening `scalaPkg` to `internal`, a needless scope
change this zero-behavior-change phase does not need to make.

### Anti-Patterns to Avoid

- **Importing or depending on `kettle-tasty-emitter/.../emitter/asm/AsmCode.kt` from `kettle-metadata-frontend`:**
  impossible today (no dependency edge) and would touch this milestone's own excluded directory if it were
  attempted some other way. Write fresh, small predicates in `kettle-metadata-frontend` instead.
- **A single `Int.isStatic` extension on bare `Int`:** too broad -- every `Int` in the codebase would gain the
  member, defeating the purpose of a *named, receiver-scoped* semantic predicate. Define each predicate on its
  real ASM node receiver type (`MethodNode`, `ClassNode`, `InnerClassNode`), matching how the call sites
  actually read the flag today.
- **Treating the `JvmErasure.kt:103` fix as a GREEN-first regression pin:** it is not a regression pin: no
  test exists today that exercises the gap, and the fix is a genuine, intentional behavior change (feature
  work), not preservation of existing behavior. `kettle-test-authoring`'s own discipline split applies: this
  is RED-first ("Write the assertions against the unmodified codebase, so they fail for the right reason"),
  not GREEN-first ("Shipped behaviour should pass on the first run").

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| "Is this access value static/interface/annotation" | A fresh ad-hoc `AccessFlag` value-class wrapper (mirroring `kettle-tasty-emitter`'s `AsmCode`/`AccessFlag`) | Plain named `val Receiver.isX: Boolean get() = (access and Opcodes.ACC_X) != 0` properties, same shape as the sites being replaced, no new type | Introducing a parallel value-class wrapper type in a second module is new architecture this phase's scope does not call for (HELPER-02/03 ask for named *predicates*, not a new domain type), and would itself need a from-scratch zero-behavior-change proof heavier than 5 one-line properties need. |

**Key insight:** every "don't hand-roll" risk in this phase is really a "don't introduce a new abstraction
layer" risk, not a "don't reimplement a library" risk -- the raw bit-test shapes being replaced are already
about as simple as code gets; the job is naming, not building.

## Common Pitfalls

### Pitfall 1: Assuming all 3 `isScalaArray` sites share one safety profile

**What goes wrong:** Planning as if unifying the 3 sites under one predicate is uniformly either "totally
safe" or "changes behavior everywhere."
**Why it happens:** The ROADMAP's wording ("3 independently-derived raw checks," "closing JvmErasure.kt:103's
gap... with zero behavior change outside that") is correct, but easy to flatten into "the other two sites are
identical to each other."
**How to avoid:** They are not identical. See the three-way breakdown below: one site (`Scala3TreePickler.kt`)
already has the full, correct check; one site (`FunctionMapping.kt`) is textually loose (no `packageName`
check on the outer ref at all) but *provably unreachable* because of a static Kotlin-language invariant
(`vararg` parameter types can only ever be array types); one site (`JvmErasure.kt`) is loose AND reachable,
because it is called generically for any `Scala3TypeRef`, not just vararg-guarded ones.
**Warning signs:** A plan that writes one single "before/after: zero behavior change" sentence covering all 3
sites without naming which one is the real gap.

### Pitfall 2: Missing the 4th ASM receiver type

**What goes wrong:** Writing exactly 3 predicates (`MethodNode.isStatic`, `ClassNode.isInterfaceFlag`,
`ClassNode.isAnnotationClass`, as the ROADMAP's SC3 literally names) and then finding one of the 6 raw
bit-tests (`AsmClassFacts.kt:34`) is on an `InnerClassNode`, not a `MethodNode` or `ClassNode`.
**Why it happens:** The ROADMAP names exactly 3 example predicates; it is easy to read that as "these 3 cover
all 6 sites."
**How to avoid:** Define a 4th predicate, `InnerClassNode.isStatic` (same name as the `MethodNode` one --
Kotlin allows the same extension/member-property name on different receiver types with no collision).
**Warning signs:** A plan whose file list or predicate count totals only 3, not 4 (HELPER-02) + 1
(HELPER-03) = 5.

### Pitfall 3: Treating `ClassNode.isAnnotationClass` as a compound check

**What goes wrong:** Writing `isAnnotationClass` as `(access and (ACC_INTERFACE or ACC_ANNOTATION)) == (ACC_INTERFACE or ACC_ANNOTATION)`
or similar, reasoning "annotations are interfaces too, so the predicate should check both bits."
**Why it happens:** It is true that a JVM annotation type's classfile always carries BOTH `ACC_INTERFACE` and
`ACC_ANNOTATION`. But the one real call site (`MetadataTypeMapperImpl.kt:346`) only ever tests
`(access and ACC_ANNOTATION) == 0` in isolation, already AND-ed at the call site with a separately-computed
`resolved.isInterface` (itself backed by the to-be-extracted `ClassNode.isInterfaceFlag`). Making
`isAnnotationClass` itself compound would duplicate the interface check the call site already performs
separately, and would not match the raw check being replaced.
**How to avoid:** Keep `isAnnotationClass` a pure, single-bit `ACC_ANNOTATION` test, matching the literal
code it replaces. Let the call site keep composing it with `isInterfaceFlag` itself, unchanged.

## Code Examples

### The 3 `isScalaArray` call sites (HELPER-01)

**1. `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt:555`** -- inside
`pickleOwnParamClause`, already has the FULL, correct check:
```kotlin
require(
    !param.isVararg ||
        (
            param.type.packageName == Name("scala") && param.type.simpleName == Name("Array") &&
                param.type.typeArguments.size == 1
        ),
)
```
Both `packageName` and `simpleName` are checked. Extracting `param.type.isScalaArray` here (keeping the
separate `typeArguments.size == 1` check) is a pure, zero-risk, verbatim-equivalent extraction.

**2. `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:297-298`** -- inside the function
that maps a single value parameter, checking the OUTER mapped type's `simpleName` only (no `packageName`
check on `mapped` itself):
```kotlin
if (vp.isVararg && mapped.simpleName == Name("Array") && mapped.typeArguments.singleOrNull()?.let {
        it.packageName == Name("scala") && it.simpleName in KotlinToScala3Mapper.SCALA_PRIMITIVE_NAMES
    } ?: false
) {
    mapper.refuseAndAbort(...) // refuses a JVM-primitive vararg element type
}
```
`mapped` at this point is proven (by the two guard clauses immediately above it, lines 267-287 in the same
function) to always equal `vp.type.toScala3()` whenever `vp.isVararg` is true and this line is reached. Kotlin
itself only accepts an array type (`kotlin.Array<T>` or one of the 8 primitive-array types) for a `vararg`
parameter -- enforced by kotlinc at the call site's own source, not by Kettle. `Scala3TypeMapping.kt`'s
`toScala3()` only ever produces `simpleName == Name("Array")` through its dedicated `GENERIC_ARRAY`/
`PRIMITIVE_ARRAY_ELEMENTS` branches, both of which route through `Scala3TypeRef.array(element)`
(`kettle-model/.../Scala3Tree.kt:132-133`), which hard-codes `packageName = scalaPkg`. **Conclusion: adding
the `packageName == scala` check here (by switching to `mapped.isScalaArray`) is provably a no-op** -- there
is no reachable Kotlin source that makes `mapped.simpleName == "Array"` true with a non-`scala` package at
this exact call site, because a `vararg` parameter's type can never be a user-defined class literally named
`Array` (Kotlin's own `vararg` type-checking forbids it). Zero behavior change, confirmed by source-level
proof, not just by absence of a failing test.

**3. `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt:103`** -- inside the generic erasure
function `descriptorOf`, called for ANY `Scala3TypeRef` from anywhere in the pipeline (not vararg-guarded):
```kotlin
else -> {
    hostAliases[ref.dottedName] ?: PRIMITIVES[ref.dottedName] ?: REFERENCE_ALIASES[ref.dottedName]
    ?: when {
        ref.isApplied && ref.simpleName == Name("Array") -> {
            require(ref.typeArguments.size == 1) { ... }
            Name("[" + callRecursive(ref.typeArguments[0], typeParamBounds, hostAliases))
        }
        ...
```
No `packageName` check at all. This IS the real, reachable gap: a type the mapper ever produces with
`simpleName == "Array"` in a package other than `scala` (for example a hypothetical Kotlin class
`com.example.Array<T>`, which the mapper's `ownerQualified`/pass-through fallback would map verbatim to
`Scala3TypeRef(Name("com.example"), Name("Array"), ...)`) would incorrectly erase to a JVM array descriptor
(`[Lcom/example/X;`) instead of the correct `Lcom/example/Array;`. Unlike call site 2, `descriptorOf` carries
no vararg-only guard, so nothing in the type system prevents this from being reached by an ordinary
(non-vararg) applied type.

### The JvmErasure.kt:103 gap -- confirmed real and confirmed latent

- `grep -rn "class Array\b\|object Array\b\|interface Array\b" --include="*.kt" .` (whole repo, excluding
  `build/`) returns zero matches outside `kotlin.Array`/`scala.Array` itself -- **no existing fixture or test
  anywhere in the repo defines a user-level type named `Array`.**
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` is the test file most
  directly exercising this exact branch (`JvmDescriptors.descriptorOf` forwards straight to
  `JvmErasure.descriptorOf`, confirmed by reading `JvmDescriptors.kt`'s own body). It has a test named
  `` `an applied type whose simpleName is not Array erases to its raw head descriptor` `` (line 100) -- but it
  uses `simpleName = Name("Box")`, not `"Array"` in a non-scala package, so it does **not** exercise the gap.
  It also has `` `generic kotlin Array erases to a JVM array descriptor` `` (line 129) and
  `` `an array with other-than-one type argument throws` `` (line 169, using `Scala3TypeRef(Name("scala"), Name("Array"), ...)`)
  -- both exercise the CORRECT-package case, never the wrong-package case.
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt` (50 lines) and
  `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureBoundsTest.kt` were also checked; neither
  constructs an `Array`-named type outside the `scala` package.

**Conclusion for SC2:** there is no existing test "whose assertions depend on the old, looser check" to
"identify by name and re-measure" -- the gap is entirely latent and entirely untested today. SC2's phrasing
assumes such a test exists; research found none. The correct action is to **add a new test** that pins the
gap's existence (RED, on unmodified code) and then its closure (GREEN, after the fix), per
`kettle-test-authoring`'s feature-work discipline, not to search for and re-measure a pre-existing one.

### The 6 HELPER-02 bit-tests, exact current locations

All 6 live in `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/`:

1. `MetadataClassExtractor.kt:517` (inside `hasRealDispatchableTwin`):
   ```kotlin
   (method.access and Opcodes.ACC_STATIC) == 0
   ```
   receiver: `method: MethodNode` (from `node.methods.orEmpty().any { method -> ... }`)

2. `MetadataClassExtractor.kt:527` (inside `hasStaticOnlyGetter`):
   ```kotlin
   val hasStatic = noArgCandidates.any { (it.access and Opcodes.ACC_STATIC) != 0 }
   ```
   receiver: `it: MethodNode`

3. `MetadataClassExtractor.kt:528` (same function):
   ```kotlin
   val hasInstance = noArgCandidates.any { (it.access and Opcodes.ACC_STATIC) == 0 }
   ```
   receiver: `it: MethodNode`

4. `AsmClassFacts.kt:34` (inside `nestingOf`):
   ```kotlin
   Nesting(outerName, entry.innerName, (entry.access and Opcodes.ACC_STATIC) != 0)
   ```
   receiver: `entry: InnerClassNode` (from `node.innerClasses?.firstOrNull { ... }`) -- **note this is a
   DIFFERENT receiver type than the other 5 sites.** The ROADMAP's SC3 names only `MethodNode.isStatic`,
   `ClassNode.isInterfaceFlag`, `ClassNode.isAnnotationClass` -- this site needs a 4th predicate,
   `InnerClassNode.isStatic` (same property name, different receiver, no collision).

5. `ClasspathIndex.kt:47` (inside `ResolvedClassifier.JavaOrMetadataless.isInterface`'s own getter):
   ```kotlin
   override val isInterface: Boolean get() = (classFile.node.access and Opcodes.ACC_INTERFACE) != 0
   ```
   receiver: `node: ClassNode`. After extraction this becomes
   `override val isInterface: Boolean get() = classFile.node.isInterfaceFlag` -- the ROADMAP's suggested
   name `isInterfaceFlag` (rather than reusing `isInterface`) deliberately avoids shadowing/confusing this
   already-existing, semantically-different `ResolvedClassifier.isInterface` property.

6. `MetadataTypeMapperImpl.kt:346` (inside `classifierRef`):
   ```kotlin
   resolved.isInterface && (resolved.classFile.node.access and Opcodes.ACC_ANNOTATION) == 0
   ```
   receiver: `node: ClassNode`. Becomes `resolved.isInterface && !resolved.classFile.node.isAnnotationClass`.

### The HELPER-03 compound predicate

`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/InheritedPropertyNames.kt:137` (**line number
confirmed accurate** by direct read -- no staleness this time, unlike several earlier phases' ROADMAP
citations):
```kotlin
.filter {
    it.desc.startsWith("()") &&
        it.access and (Opcodes.ACC_STATIC or Opcodes.ACC_PRIVATE) == 0
}.mapTo(jvmNoArgMethodNames) { it.name }
```
receiver: `it: MethodNode` (from `node.methods.orEmpty().asSequence().filter { ... }`, where `node` is a
Java/metadataless supertype's `ClassNode`). The file's own class KDoc states the purpose precisely: collecting
"no-arg instance method names" a Kotlin property could override -- i.e. visible-for-override, non-static,
non-private. `MethodNode.isInstanceVisible` (the ROADMAP's suggested name) fits this exactly. Recommended
implementation, reusing the new `isStatic`:
```kotlin
val MethodNode.isInstanceVisible: Boolean get() = !isStatic && (access and Opcodes.ACC_PRIVATE) == 0
```

### Recommended predicate home

A new small file, e.g. `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/AsmAccessFlags.kt`,
holding exactly 5 declarations (4 for HELPER-02's receiver/flag pairs, 1 for HELPER-03):
```kotlin
package dev.kettle.metadata

import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.InnerClassNode
import org.objectweb.asm.tree.MethodNode

val MethodNode.isStatic: Boolean get() = (access and Opcodes.ACC_STATIC) != 0
val MethodNode.isInstanceVisible: Boolean get() = !isStatic && (access and Opcodes.ACC_PRIVATE) == 0
val ClassNode.isInterfaceFlag: Boolean get() = (access and Opcodes.ACC_INTERFACE) != 0
val ClassNode.isAnnotationClass: Boolean get() = (access and Opcodes.ACC_ANNOTATION) != 0
val InnerClassNode.isStatic: Boolean get() = (access and Opcodes.ACC_STATIC) != 0
```
Keeping these in one new file (rather than scattering them into the existing `AsmClassFacts.kt`, one of whose
own call sites is itself being rewired) cleanly separates "wave 0: define predicates" from "wave 1: rewire 5
call-site files" with no self-referential overlap. `AsmClassFacts.kt` is a legitimate alternative home (it
already is "the one place this module reads a JVM-level fact"), but it is also itself one of the 5 files whose
call site needs rewiring, so using it as the predicates' home merges two plan concerns into one file/plan.

### Recommended `isScalaArray` placement

Inside `Scala3TypeRef`'s own class body (`kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt`),
immediately after the existing `isApplied` member (line ~78):
```kotlin
/** True when this ref is exactly `scala.Array[_]` -- Kotlin's vararg/array erasure target, not a bare
 *  user type that happens to share the simple name "Array". */
val isScalaArray: Boolean get() = packageName == scalaPkg && simpleName == Name("Array")
```
This reuses the companion's already-`private val scalaPkg`, needs zero visibility widening, and matches the
file's own existing style for `isNested`/`isApplied`. (Note: this file's companion is declared with the bare
`companion { ... }` syntax rather than `companion object { ... }` -- a project-specific/preview Kotlin
language-feature detail that does not affect member visibility rules used here.)

## State of the Art

Not applicable -- this is an internal refactor of hand-written Kotlin against a fixed, already-chosen ASM
API surface (`org.objectweb.asm.tree.{ClassNode,MethodNode,InnerClassNode}`), not an external library/
ecosystem question.

## Open Questions

1. **Should the `JvmErasure.kt:103` fix also touch `FunctionMapping.kt`'s own (textually loose but provably
   unreachable) missing `packageName` check, and does that need its own disclosure line?**
   - What we know: unifying FunctionMapping.kt's check under `isScalaArray` silently *adds* the
     `packageName == scala` test there too, and this research has proven (via the `vp.isVararg` guard plus
     `Scala3TypeMapping.kt`'s `toScala3()` invariants) that this addition is unreachable/no-op in current
     source.
   - What's unclear: whether SC1/SC2's "zero behavior change outside [JvmErasure.kt]" wants this reasoning
     written down explicitly (e.g. as a short code comment or a VALIDATION.md "Scope Decision" entry) or
     whether the proof in this RESEARCH.md is sufficient grounding on its own.
   - Recommendation: have the closing plan's evidence cite this file's "FunctionMapping.kt:297-298" proof
     by restating it (not by file:line, per `kettle-test-authoring`'s comment-style rule -- state the
     invariant, not the pointer) rather than silently treating FunctionMapping.kt as 100% symmetric with
     Scala3TreePickler.kt. It is NOT symmetric (one already had the check, one didn't but is safe); only
     JvmErasure.kt both lacked it AND is unsafe.

2. **Does `kettle-gradle-plugin` need to join the before/after gate module list?**
   - What we know: `kettle-gradle-plugin` has `implementation(project(":kettle-model"))` and 48 test files,
     so it is a genuine (if indirect) downstream dependent of the `Scala3Tree.kt`/`JvmErasure.kt` changes.
     It has never appeared in the Phase 114-119 precedent's "6-module" gate list, likely because no prior
     phase's files were anywhere near its dependency surface and its own tests (Gradle functional tests,
     consumer transform acceptance) are comparatively slow/unrelated to type erasure.
   - What's unclear: whether its tests actually exercise `JvmErasure`/`Scala3TypeRef` in any assertion-level
     way, or only use `kettle-model` as a pass-through build dependency.
   - Recommendation: the planner should do a quick grep (`grep -rl "JvmErasure\|Scala3TypeRef\|isScalaArray" kettle-gradle-plugin/src`)
     before deciding; if it comes back empty, document that as the reason for excluding it from the gate
     rather than silently reusing the old 6-module list without checking.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), via Gradle's `test` task per module |
| Config file | each module's own `build.gradle.kts` (`useJUnitPlatform()`); no separate JUnit config file |
| Quick run command | `./gradlew :kettle-model:test --tests "*JvmErasure*" --rerun --console=plain` (and the matching per-file filter for `:kettle-tasty-emitter:test --tests "*JvmDescriptors*"` / `:kettle-mapper:test --tests "*Vararg*"`) |
| Full suite command | `./gradlew :MODULE:test --rerun --continue --console=plain`, run per module, per the established Phase 114-119 before/after-gate pattern |

### Phase Requirements -> Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| HELPER-01 (extraction, 2 safe sites) | `isScalaArray` replaces the Scala3TreePickler.kt and FunctionMapping.kt checks with zero behavior change | unit | `./gradlew :kettle-tasty-emitter:test --tests "*RepeatedParamShapeAcceptanceTest*" :kettle-mapper:test --tests "*VarargMappingTest*" --rerun` | ✅ (existing) |
| HELPER-01 (gap closure, 1 unsafe site) | `JvmErasure.descriptorOf` no longer treats a non-`scala`-package `Array`-named type as a JVM array | unit | `./gradlew :kettle-model:test --tests "*JvmErasureTest*" --rerun` (new test method) | ❌ Wave 0 -- new test needed, RED-first per `kettle-test-authoring` |
| HELPER-02 | 6 raw ASM bit-tests replaced by 4 named predicates, zero behavior change | unit | `./gradlew :kettle-metadata-frontend:test --rerun` | ✅ (existing suite exercises all 6 call sites already, e.g. `MetadataClassExtractionTest`, `ClasspathIndexTest`/equivalent) |
| HELPER-03 | 1 compound bit-mask replaced by `isInstanceVisible`, zero behavior change | unit | `./gradlew :kettle-metadata-frontend:test --tests "*InheritedPropertyNames*" --rerun` | ✅ (existing, needs a quick grep to confirm the exact test class name before citing it in a plan) |

### Sampling Rate

- **Per task commit:** the targeted per-file test filter shown above.
- **Per wave merge:** full suite of every module in the wave's own track (Track A: `kettle-model`,
  `kettle-mapper`, `kettle-tasty-emitter`; Track B: `kettle-metadata-frontend`).
- **Phase gate:** full suite across the EXPANDED gate module set --
  `kettle-model` (new to this phase's gate), `kettle-mapper`, `kettle-compiler-plugin`, `kettle-tasty-emitter`,
  `kettle-consumer`, `kettle-testkit`, `kettle-metadata-frontend` -- before `/gsd:verify-work`. Confirm (Open
  Question 2) whether `kettle-gradle-plugin` also needs adding.

### Wave 0 Gaps

- [ ] A new test method in `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt` (or a
  new, equally well-named file in the same package) that: (a) on UNMODIFIED code, asserts
  `JvmErasure.descriptorOf(Scala3TypeRef(Name("com.example"), Name("Array"), typeArguments = [Scala3TypeRef.INT]))`
  currently produces the WRONG, array-shaped descriptor (`[I`) -- RED, proving the gap exists; (b) after the
  fix, asserts it produces the correct `Lcom/example/Array;` -- GREEN, proving the gap is closed. This is the
  one test SC5 allows to NOT be byte-identical pre/post, and it must be named explicitly in the closing
  gate's evidence.
- [ ] No other Wave 0 gap: every other site already has existing, passing test coverage exercising its
  current (correct, to-be-preserved) behavior; the extraction itself needs no new pin, only the
  already-established "verbatim move + before/after byte-identical count" proof style from
  `kotlin-extract-helper-zero-behavior-change`.

*(If the planner confirms `JvmErasureTest.kt`'s existing structure is a poor fit for the new test's needed
`Scala3TypeRef` shape, a new file in the same package is an acceptable alternative -- but check for an
existing, better-fitting test file first, per `kettle-gsd-phase-workflow`'s "grep the whole test tree... before
proposing any new test file" rule.)*

## Sources

### Primary (HIGH confidence -- direct source reads at current HEAD)
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/JvmErasure.kt` (lines 85-125) -- the gap site
- `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (lines 1-140) -- `Scala3TypeRef`,
  `isNested`/`isApplied` precedent, companion `scalaPkg`, `Scala3TypeRef.array` factory
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` (lines 255-300) -- the "safe but loose"
  site and its guarding context
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt` (lines 95-140, 360-400) -- the
  `toScala3()` invariant that makes site 2 safe
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` (lines 540-570) --
  the already-correct site
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/JvmDescriptors.kt` (whole file) --
  confirms it forwards directly to `JvmErasure.descriptorOf`
- `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/JvmDescriptorsTest.kt` (lines 85-175) -- confirms
  no existing test exercises the gap
- `kettle-model/src/test/kotlin/dev/kettle/model/scala3/JvmErasureTest.kt`,
  `kettle-mapper/src/test/kotlin/dev/kettle/mapper/JvmErasureBoundsTest.kt` -- confirms no existing coverage
- `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/{MetadataClassExtractor.kt,AsmClassFacts.kt,ClasspathIndex.kt,MetadataTypeMapperImpl.kt,InheritedPropertyNames.kt}`
  -- all 7 raw bit-test sites, exact lines
- `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/asm/AsmCode.kt` -- confirms the referenced
  `AccessFlag`/`disjoint` pattern's real file name (not `OpCode.kt` as the skill names it) and its location
  inside the milestone's excluded directory
- `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md`,
  `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md`, `.claude/skills/kettle-gsd-phase-workflow/SKILL.md`
  -- project idiom/discipline rules applied above
- `build.gradle.kts` files for `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`,
  `kettle-compiler-plugin`, `kettle-consumer`, `kettle-testkit`, `kettle-gradle-plugin` -- module dependency
  graph, confirming track independence and the new `kettle-model` gate requirement
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` (Phase 114-120 sections), `.planning/STATE.md`
  (Current Position + Phase 119 close narrative) -- milestone discipline precedent (two-detached-worktree
  gate, GREEN-first vs RED-first split, disclosed-premise-correction convention)

### Secondary / Tertiary
None used -- this phase needed no web research; every claim is grounded in this repo's own current source.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH -- no new dependency, confirmed by reading every touched file's existing imports.
- Architecture: HIGH -- predicate placement recommendations are grounded in this repo's own existing
  precedent (`isNested`/`isApplied`, `AccessFlag.isPublic` etc.), not external convention.
- Pitfalls: HIGH -- each pitfall is backed by a specific, quoted source read, not a general heuristic.
- The one area of residual uncertainty is Open Question 2 (`kettle-gradle-plugin`'s gate membership), which
  needs one more grep the planner should run, not a web search.

**Research date:** 2026-11-05
**Valid until:** until the next commit touches any of the files named above (this is a fast-moving,
actively-developed repo; line numbers in particular should be re-confirmed if more than a few commits land
between this research and planning).
