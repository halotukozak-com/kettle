# Phase 123: Test-Fixture & Production Duplication Cleanup - Research

**Researched:** 2026-11-05
**Domain:** Internal Kotlin refactor (helper/constant consolidation) in an existing, already-shipping compiler codebase. No new library, no new runtime behavior.
**Confidence:** HIGH (every finding below is from a fresh grep/read of the current working tree, not from training data or the audit's cached text)

## Summary

This phase is pure "find the one real seam and route call sites through it" work across three unrelated
duplication families (DEDUP-01 `AnnotationNode` extraction, DEDUP-02 `METADATA_DESC`, DEDUP-04
`URLClassLoader` construction). All three are real, all three are still present at the audit's cited
locations (freshly re-verified, see below), and none require new dependencies or new library research —
the only genuine design question each raises is **where the shared definition should physically live so
every citing module can actually reach it**, which is a Gradle module-graph question, not a Kotlin-idiom
question.

Two facts change the phase's actual scope from what the roadmap text says, and the planner must treat both
as premise corrections, not as this research being wrong:

1. **DEDUP-04's "23 sites / 14 files" is stale.** A fresh grep finds **21 real `URLClassLoader(` construction
   expressions across 15 files** (one of the audit's 23 "hits" was actually a KDoc comment, not code). Of
   those 21: 1 is the pre-existing helper's own definition, **6 sites across 3 files are inside the
   peer-session's live-edit hazard zone and are off-limits this phase**, leaving **14 real duplicate
   construction sites across 11 files** as this phase's actual, safe DEDUP-04 scope.
2. **DEDUP-01 and DEDUP-02's citations are unchanged and accurate** — every file:line in REQUIREMENTS.md
   for both matches today's tree exactly, including after commit `e6344476` (which touched none of the
   cited files). No re-citation needed for those two.

**Primary recommendation:** For DEDUP-01/02, promote `MetadataReader.kt`'s existing `private`
`annotationValue`/`metadataAnnotation`/`METADATA_DESC` to module-visible (drop `private`) and redirect all 7
test-fixture copies to import them — `kettle-metadata-frontend` is already a dependency of every module that
duplicates this logic, so no new Gradle edge is needed. For DEDUP-04, add one small factory function to
`kettle-util` (the only module structurally reachable from all three affected modules) and have the existing
`InMemoryClassLoader.kt` delegate to it too, rather than trying to force every module to depend on
`kettle-tasty-emitter`'s test sourceSet (which is architecturally backwards — `kettle-testkit` and
`kettle-compiler-plugin` sit upstream of `kettle-tasty-emitter`, not downstream of it).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DEDUP-01 | Consolidate `AnnotationNode.value`/`annotationValue` extraction (9 occurrences / 8 files) into one shared helper | Confirmed all 8 citations current and unchanged. Found the module dependency graph (`kettle-consumer` and `kettle-testkit` both already depend on `kettle-metadata-frontend`) that makes promoting `MetadataReader.kt`'s existing private helper the lowest-risk consolidation target — no new Gradle dependency needed. Found a file-private `setAnnotationValue` sibling in `PerUnitEmissionRobustnessTest.kt` that is NOT part of this dedup (it's a write-path helper with no duplicate elsewhere) and must not be folded in. Found each of the 7 test copies carries a now-stale "copied, not shared, because the original is file-private and not importable" comment that becomes actively wrong once a shared import exists — must be deleted as part of this phase, not left behind. |
| DEDUP-02 | Consolidate `METADATA_DESC` constant (11 occurrences) into one shared constant | Confirmed all 11 citations (8 named const + 3 inline literal) current and unchanged. Same module-reachability finding as DEDUP-01 applies (the 11 files are a superset-sharing-structure of DEDUP-01's 8: same 8 files plus `SkewFixtureHygieneTest.kt`, `TooNewMetadataVersionAssemblyTest.kt`, `VersionSkewConsumerProofTest.kt`, all in `kettle-testkit`, all already depending on `kettle-metadata-frontend`). |
| DEDUP-04 | Route 23 `URLClassLoader(` construction sites (14 files) through the existing `InMemoryClassLoader.kt` helper | Fresh grep found the real count is 21 sites / 15 files, not 23/14 — a premise correction the plan must state explicitly. Of those, 6 sites / 3 files are inside the live-edit hazard zone (`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt` x3, `ClassFileEditorTest.kt` x2) and are confirmed, right now, as uncommitted-modified in `git status` — out of scope this phase. Found the module-dependency graph makes the literal `InMemoryClassLoader.kt` file unreachable from `kettle-testkit`'s main source set and `kettle-compiler-plugin`'s test source set (both sit upstream of `kettle-tasty-emitter`); `kettle-util` is the only module reachable from all three, and is a pure dependency-free leaf module today, so adding a `java.net.URLClassLoader` factory there is architecturally the correct and lowest-risk move. Found `kettle-testkit`'s main source set currently lacks even a `kettle-util` dependency (only test does) — the plan must add `implementation(project(":kettle-util"))` to `kettle-testkit/build.gradle.kts`'s main `dependencies {}` block as a prerequisite edit. |
</phase_requirements>

## HAZARD: Live peer-session edits — confirmed, not hypothetical

The additional context's warning is verified true on the current tree, not speculative:

```
$ git status --short | grep tasty-emitter | grep -v classfile/ | grep -v asm/
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CompanionFieldRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/CtorDefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/DefaultForwarderRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/EnumRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt
 M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt
 ... (plus the classfile/ and asm/ subtrees, already excluded by the roadmap)
```

**`ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, and `ClassFileEditorTest.kt` — three of
DEDUP-04's 14 cited files — are themselves in this dirty list right now.** This is exactly the
`shared-worktree-foreign-dirty-files` scenario: these files show as modified in `git status` but this
research task did not edit them — they belong to the concurrent peer session. Do not stage, revert, or plan
any edit inside them this phase. `support/InMemoryClassLoader.kt` itself (the designated shared helper) is
**not** in this dirty list — it is safe to edit.

**Planner action:** DEDUP-04's success criteria must be rewritten to explicitly exclude these 3 files/6
sites, with the grep-to-zero check scoped to exclude them (e.g. `grep -rn "URLClassLoader(" --include="*.kt" . | grep -v "/build/" | grep -v "emitter/classfile\|emitter/asm" | grep -v "ModuleFacadeRuntimeBackingTest.kt\|RuntimeBackingPassTest.kt\|ClassFileEditorTest.kt"` should be the zero-match command, not a bare repo-wide grep). Before any wave starts, re-run `git status --short` once more — per `kettle-gradle-build-hygiene`'s "a gate also goes stale when the tree moves under it" — and if the peer session has committed and these files are now clean, re-confirm with the user before including them; do not assume they're safe just because they're clean at plan time without checking package declarations are stable (the task brief notes they changed mid-dispatch once already).

## DEDUP-01 + DEDUP-02: AnnotationNode extraction + METADATA_DESC

### Current state (fresh-verified, 2026-11-05, matches REQUIREMENTS.md exactly)

**`AnnotationNode.value`/`annotationValue` definitions (8 files, re-grepped):**

| File:line | Shape | Module | Visibility |
|---|---|---|---|
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:63` | `nullable{}`/`.nn()` idiom | kettle-metadata-frontend (main, **production**) | `private` |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt:33` | indexed for-loop | kettle-metadata-frontend (test) | `private` |
| `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt:209` | indexed for-loop + sibling `setAnnotationValue:215` | kettle-consumer (test) | `private` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt:31` | indexed for-loop | kettle-testkit (test) | `private` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt:41` | indexed for-loop | kettle-testkit (test) | `private` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt:28` | indexed for-loop | kettle-testkit (test) | `private` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt:40` | `repeat{}` variant | kettle-testkit (test) | `private` |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt:38` | `repeat{}` variant | kettle-testkit (test) | non-private (only public copy) |

**`METADATA_DESC` (11 occurrences, re-grepped, unchanged from audit):** the same 8 files above (each with its
own `private const val METADATA_DESC`) plus 3 files with the bare inline literal `"Lkotlin/Metadata;"` and no
named constant at all: `kettle-testkit/.../SkewFixtureHygieneTest.kt:85`,
`kettle-testkit/.../consumer/TooNewMetadataVersionAssemblyTest.kt:65`,
`kettle-testkit/.../consumer/VersionSkewConsumerProofTest.kt:121`.

### The module dependency graph makes `kettle-metadata-frontend` the one place reachable by every citing file

```
kettle-metadata-frontend/build.gradle.kts : implementation(":kettle-model"), implementation(":kettle-util")
kettle-consumer/build.gradle.kts          : implementation(":kettle-metadata-frontend")   <- main
kettle-testkit/build.gradle.kts           : testImplementation(":kettle-metadata-frontend") <- test
```

Every one of the 7 non-production duplicate files lives in a module that **already** has a project
dependency edge reaching `kettle-metadata-frontend`'s main source set:
- `MetadataFixtures.kt` is literally in the same module/package as `MetadataReader.kt` (test source set of
  `kettle-metadata-frontend` itself).
- `PerUnitEmissionRobustnessTest.kt` is in `kettle-consumer`, which has `implementation(project(":kettle-metadata-frontend"))`.
- The 5 `kettle-testkit` files are in a module with `testImplementation(project(":kettle-metadata-frontend"))`.

**Consequence:** no new Gradle dependency edge is needed for DEDUP-01/02. The fix is:
1. In `MetadataReader.kt`, drop `private` from `METADATA_DESC`, `annotationValue`, and `metadataAnnotation()`
   (the last is not itself duplicated per the audit, but `annotationValue` doesn't need it — only the 2
   duplicated declarations need visibility widened).
2. In each of the 7 files: delete the local copy, add `import dev.kettle.metadata.METADATA_DESC` /
   `import dev.kettle.metadata.annotationValue`, and rename call sites that use the local name `value` (6 of
   8 copies are named `value`, not `annotationValue` — see table above) to `annotationValue` to match the
   promoted production name. This is a pure rename, zero behavior change, but it IS a text change at every
   call site, not just an import swap — size the plan step accordingly.
3. Add the (currently-absent) `METADATA_DESC` import + usage to the 3 inline-literal files
   (`SkewFixtureHygieneTest.kt`, `TooNewMetadataVersionAssemblyTest.kt`, `VersionSkewConsumerProofTest.kt`).

### Known pitfall: stale "deliberately not shared" comments

Every one of the 7 test-fixture copies (confirmed by grep for the phrase) carries a comment explaining the
duplication, e.g. (`MultiFileFacadeFixtureTest.kt:19-21`):

> "The same @Metadata-off-a-classfile reading recipe MultiFileClassGroundTruthTest.kt uses — copied (not
> imported, file-private in that file too) rather than shared, per this project's own established convention
> for this exact recipe."

Per `kettle-finding-triage` ("a repeated pattern is often a documented, deliberate choice — extract only when
an undocumented problem still shows up"), this comment was checked and is a **mechanical** explanation (the
original was `private`, hence not importable), not a principled "never share this" decision — it does not
block DEDUP-01/02. But it means **every one of these comments becomes false the moment the shared import
exists**, and per `kettle-code-comment-hygiene` ("never narrates how the code got here... before this
change... extracted from") must be deleted, not left as now-inaccurate history. Grep for
`"per this project's own established"` across the touched files after the migration — it must return zero
matches in the 7 touched files (it legitimately still matches 3 unrelated files —
`SerializationCoreRealLibraryConsumerProofTest.kt`, `ExposedCoreRealLibraryConsumerProofTest.kt`,
`KtorClientCoreRealLibraryConsumerProofTest.kt` — which duplicate a *different*, out-of-scope
`declarationNameOf` recipe; do not touch those 3).

### Scope boundary: `setAnnotationValue` is not part of DEDUP-01

`PerUnitEmissionRobustnessTest.kt:215` defines a sibling mutator, `AnnotationNode.setAnnotationValue(key, newValue)`,
used by that file's fault-injection fixture (`injectDanglingClassTypeParameterBound`). It has no duplicate
anywhere else in the repo and is not cited by DEDUP-01. Leave it in place; do not fold it into the shared
read-only `annotationValue` helper and do not move it.

## DEDUP-04: URLClassLoader construction

### Fresh count: 21 real sites / 15 files, not 23/14 — and 6 sites/3 files are hazard-excluded

```bash
grep -rn "URLClassLoader(" --include="*.kt" . | grep -v "/build/" | grep -v "import java.net.URLClassLoader"
```
returns 22 lines; one (`DerivedStdlibSelfConsistencyTest.kt:57`) is inside a KDoc comment, not code, leaving
**21 real construction expressions**:

| Group | Files | Sites | Status |
|---|---|---|---|
| Hazard (peer-session dirty, confirmed in `git status`) | `ModuleFacadeRuntimeBackingTest.kt`, `RuntimeBackingPassTest.kt`, `ClassFileEditorTest.kt` | 1 + 3 + 2 = 6 | **Out of scope this phase** |
| Existing shared helper's own definition | `kettle-tasty-emitter/.../support/InMemoryClassLoader.kt:32` | 1 | Not a duplicate to fix — the consolidation *target* |
| Real, safe, actionable duplicates | `ContextReuseOracle.kt`, `DerivedStdlibSelfConsistencyTest.kt`, `DerivedTastyLoadSweep.kt`, `ScalaOracle.kt` (x2), `NothingErasureAcceptanceTest.kt`, `DefaultArgumentGroundTruthTest.kt` (x3), `EnumRuntimeBackingTest.kt`, `SuspendMilestoneAcceptanceTest.kt`, `ConstructorDefaultGroundTruthTest.kt`, `AbstractMemberDefaultGroundTruthTest.kt`, `DataClassRuntimeBackingTest.kt` | 14 across 11 files | **This phase's real DEDUP-04 scope** |

All 14 actionable sites follow one of two near-identical shapes (confirmed by reading each file):
```kotlin
// shape A — platform-classloader parent (9 of 14 sites)
URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
// shape B — test's own classloader as parent, used only in kettle-compiler-plugin (5 of 14 sites)
URLClassLoader(arrayOf(out.toUri().toURL()), javaClass.classLoader)
```
`urls`/`arrayOf(...)` is always a `List<Path>` or `Array<Path>` mapped through `.toUri().toURL()` first —
there is no site where the URL array is constructed any other way.

### The literal `InMemoryClassLoader.kt` file is architecturally unreachable from 2 of the 3 affected modules

```
kettle-tasty-emitter/build.gradle.kts : implementation(":kettle-model"), implementation(":kettle-util")
                                         testImplementation(":kettle-testkit")   <- tasty-emitter depends ON testkit
kettle-testkit/build.gradle.kts       : implementation(":kettle-model")          <- main has NO kettle-util dep today
                                         testImplementation(":kettle-util")      <- test does
kettle-compiler-plugin/build.gradle.kts : add(impl, project(":kettle-util"))     <- for every "main-shaped" source set
                                           add(impl, project(":kettle-tasty-emitter"))
```

`kettle-tasty-emitter`'s test source set depends on `kettle-testkit` (for `ScalaOracle`) — meaning
`kettle-testkit` is **upstream** of `kettle-tasty-emitter`, not downstream. `support/InMemoryClassLoader.kt`
lives in `kettle-tasty-emitter`'s test source set, so neither `kettle-testkit:main` (where `ScalaOracle.kt`'s
2 sites live) nor `kettle-compiler-plugin:test` (where 7 of the 14 sites live) can import anything from it
without creating a dependency cycle. Forcing literal compliance with the success criterion's wording
("routed through the existing `InMemoryClassLoader.kt` helper") is not achievable without restructuring the
module graph, which is out of this phase's "zero behavior change" mandate.

**`kettle-util` is the only module reachable from all three** (`kettle-tasty-emitter` test, `kettle-testkit`
main+test, `kettle-compiler-plugin` test) and today has **zero** `project(...)` dependencies of its own — a
pure leaf module (`DeepRecursive.kt`, `AsInstanceOf.kt`, `NonEmptyList.kt`, `Reason.kt`, `FreshNames.kt`,
`NonEmptyString.kt`, `Nullable.kt`, `Catching.kt`). Adding one `java.net.URLClassLoader`-construction factory
there needs no new external dependency (`java.net` is JDK stdlib) and keeps `kettle-util`'s existing
"generic, dependency-free utility" character.

### Recommended consolidation shape

Add to `kettle-util` (new file, e.g. `ClassLoading.kt`):
```kotlin
package dev.kettle.util

import java.net.URL
import java.net.URLClassLoader
import java.nio.file.Path

/** A [URLClassLoader] over [paths], each resolved via [Path.toUri]/[java.net.URI.toURL]. */
fun urlClassLoaderOf(paths: List<Path>, parent: ClassLoader): URLClassLoader =
    URLClassLoader(paths.map { it.toUri().toURL() }.toTypedArray(), parent)
```
Then:
1. Have `InMemoryClassLoader.kt`'s existing `scalaRuntimeClasspath()` call `urlClassLoaderOf(...)` too, so the
   designated helper file genuinely participates in the consolidation rather than being bypassed.
2. Add `implementation(project(":kettle-util"))` to `kettle-testkit/build.gradle.kts`'s **main**
   `dependencies {}` block (prerequisite edit — it is currently test-only there).
3. Redirect the 14 actionable call sites to `urlClassLoaderOf(...)`. The 5 `kettle-compiler-plugin` sites
   using `javaClass.classLoader` as parent (shape B) pass that through as the `parent` argument unchanged —
   the helper's `parent: ClassLoader` parameter is not defaulted to the platform loader specifically so both
   shapes stay expressible through the one function.

### Before/after test parity (success criterion 4)

The 5 named modules (`kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-compiler-plugin`,
`kettle-tasty-emitter`) all use JUnit 5 (`org.junit.jupiter.api`, confirmed in every file read this session).
Follow `kettle-gradle-build-hygiene`'s two-detached-worktree protocol for the phase-wide proof: run each
module's full suite with `--rerun --continue` on both the phase base and HEAD, extract
`classname`/`name`/PASS-FAIL-SKIP from every `build/test-results/test/TEST-*.xml`, sort, and diff — identical
output (apart from nothing, since this phase adds no new tests) is the pass bar. Budget ~45 minutes for the
5-module two-tree gate per that skill's own measured timing.

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Cross-module visibility for a shared helper | A new wrapper/facade module, or `internal` + friend-paths hack | Plain top-level `public` (default) visibility in the module every consumer already depends on | Kotlin `internal` is module-scoped; Gradle `project()` dependencies do not grant friend-module access. Default (public) visibility is the only mechanism that works across the existing dependency edges, and no new edges are needed for DEDUP-01/02. |
| Loading a derived jar/class dir for a test assertion | A new `ClassLoader` subclass per test file | The one shared `urlClassLoaderOf` factory (DEDUP-04) | Every one of the 14 actionable sites is the same `Path/List<Path> -> URL[] -> URLClassLoader` shape; a subclass or per-file wrapper adds indirection `kotlin-no-indirection-wrappers` already warns against. |

**Key insight:** this phase's only real engineering decision is *where* each shared symbol lives, not *how*
to write it — the extraction/constant/loader logic itself is already correct and battle-tested in its
production/designated copy. The planner's job is module-graph placement, not algorithm design.

## Common Pitfalls

### Pitfall 1: Trusting the roadmap's literal site/file counts
**What goes wrong:** Planning tasks around "23 sites / 14 files" (DEDUP-04) produces a grep-to-zero check
that can never pass, because 6 of those sites are in files this phase cannot touch, and the true total is 21,
not 23.
**Why it happens:** The audit was run once, several hours before this research, and the live-edit hazard
zone had already started drifting by the time of dispatch (confirmed: package declarations changed between
two `git status` checks seconds apart).
**How to avoid:** Re-grep fresh at plan time (not just at research time) immediately before writing the
grep-to-zero success criterion, and scope it to exclude the 3 hazard files explicitly by name.
**Warning signs:** A "zero matches" grep that still matches inside `ModuleFacadeRuntimeBackingTest.kt` etc.
means the exclusion filter was dropped.

### Pitfall 2: Renaming call sites without noticing the name mismatch
**What goes wrong:** 6 of the 8 DEDUP-01 copies are named `value`, not `annotationValue`. An import-only fix
(`import dev.kettle.metadata.annotationValue` with no call-site rename) leaves the old local `private fun
... .value(...)` shadowing the import, silently compiling against the still-duplicated local copy.
**Why it happens:** Kotlin resolves a file-local extension function over an imported one of a different name
with no ambiguity error — the duplicate silently survives.
**How to avoid:** Delete the local declaration in the same edit as adding the import, then rename every call
site from `.value<T>(` to `.annotationValue<T>(`, then compile — a leftover local copy fails to compile only
if its name now collides, so the real check is `grep -c "private fun.*AnnotationNode"` returning 0 per file,
not just a successful compile.
**Warning signs:** The grep-to-zero check only searches for the *old* pattern name; it must also positively
confirm the import line exists in each of the 7 files.

### Pitfall 3: Stale "why this is duplicated" comments outliving the duplication
**What goes wrong:** The 7 DEDUP-01 copies' "copied, not shared, per convention" comments remain after the
helper is shared, now actively misinforming the next reader.
**Why it happens:** A comment-hygiene pass is easy to treat as a separate, lower-priority step and skip under
time pressure, since the code change alone satisfies the grep-to-zero functional check.
**How to avoid:** Fold the comment deletion into the same file edit as the call-site migration; verify with
`grep -rn "per this project's own established" <the 7 touched files>` returning zero (NOT a repo-wide grep —
the 3 unrelated `declarationNameOf` files legitimately keep a similar-sounding comment).
**Warning signs:** `git diff` on a migrated file shows only the import+call-site change with the old
rationale comment still present above a now-deleted declaration (or orphaned above nothing).

## Code Examples

### MetadataReader.kt's current (to-be-promoted) shape
```kotlin
// Source: kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:12,63
private const val METADATA_DESC = "Lkotlin/Metadata;"

@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.annotationValue(key: String): T? = nullable {
    val vs = values.nn()
    val index = (0..<vs.size / 2).firstOrNull { vs[it * 2] == key }.nn()
    vs[index * 2 + 1] as T?
}
```
Drop both `private` modifiers; no other change needed to this file for DEDUP-01/02.

### A representative DEDUP-04 call site, shape A (platform parent)
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/EnumRuntimeBackingTest.kt:83
val loader = URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
// becomes:
val loader = urlClassLoaderOf(paths, ClassLoader.getPlatformClassLoader())
```

### A representative DEDUP-04 call site, shape B (test-classloader parent)
```kotlin
// Source: kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DefaultArgumentGroundTruthTest.kt:201,229,255
URLClassLoader(arrayOf(out.toUri().toURL()), javaClass.classLoader).use { loader -> ... }
// becomes:
urlClassLoaderOf(listOf(out), javaClass.classLoader).use { loader -> ... }
```

## State of the Art

Not applicable — no external library/framework version is in play. This is an internal structural refactor
against code this project owns outright.

## Open Questions

1. **Will the peer session's ASM migration land (commit) before this phase's plan executes?**
   - What we know: as of this research, zero new commits past `f06e4903`/`08a6427e` touch the
     `classfile`/`asm` directories or the 3 hazard test files beyond what's already uncommitted-dirty.
   - What's unclear: whether that session commits mid-phase, which would make the 3 hazard files clean and
     arguably back in scope.
   - Recommendation: re-check `git status --short` for those exact 3 files immediately before the DEDUP-04
     wave starts (not only at plan time), and treat "still dirty" as the default assumption — do not
     opportunistically fold them in without the user's explicit go-ahead, per
     `shared-worktree-foreign-dirty-files`.
2. **Should the 3 hazard-excluded DEDUP-04 files be tracked as a deferred follow-up?**
   - What we know: once the peer session's migration lands, those 3 files' 6 sites are structurally identical
     to the other 14 and can be migrated the same way.
   - What's unclear: whether that belongs in a later phase of this milestone or a future one.
   - Recommendation: the planner should note this explicitly in the phase's closing SUMMARY/deferred-items
     list so it isn't silently lost, rather than letting the (corrected) success criterion's "21/15" count
     imply total resolution.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), confirmed in every touched file (`org.junit.jupiter.api.*`) |
| Config file | Each module's own `build.gradle.kts` (`tasks.test { useJUnitPlatform() }`); no root-level shared config file |
| Quick run command | `./gradlew :MODULE:test --tests '*ClassName*' --rerun` |
| Full suite command | `./gradlew :MODULE:test --rerun` (per module; this phase touches 5 modules, run each separately — never a combined multi-module `--rerun --tests` call, per `kettle-gradle-build-hygiene`) |

### Phase Requirements → Test Map
This phase is a pure zero-behavior-change refactor: there is no new behavior to pin with a new test. The
"test" for every requirement is the existing module suite staying byte-identical in pass/fail/skip counts.

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DEDUP-01 | `MetadataReader`/fixture `@Metadata` extraction still returns identical values after consolidation | unit (existing) | `./gradlew :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test --rerun` | ✅ existing suites |
| DEDUP-02 | `METADATA_DESC` lookups still match the same annotation descriptor | unit (existing) | same as above, same suites exercise it | ✅ existing suites |
| DEDUP-04 | Derived-jar/class-dir loading via the shared factory behaves identically to raw `URLClassLoader(...)` | unit/integration (existing) | `./gradlew :kettle-testkit:test :kettle-compiler-plugin:test :kettle-tasty-emitter:test --rerun` | ✅ existing suites |

### Sampling Rate
- **Per task commit:** targeted `--tests` run of the one file just migrated, `--rerun`.
- **Per wave merge:** full suite (`--rerun`, no `--tests` filter) for every module touched in that wave.
- **Phase gate:** two-detached-worktree (phase-base vs HEAD) full run of all 5 named modules, diffed per
  `kettle-gradle-build-hygiene`'s phase-wide-proof protocol, before `/gsd:verify-work`.

### Wave 0 Gaps
None — existing test infrastructure (JUnit 5 suites already covering every touched file) covers all phase
requirements. No new test file, fixture, or framework install is needed; this phase adds zero new test
assertions by design (zero behavior change).

## Sources

### Primary (HIGH confidence — fresh reads/greps of the current working tree, 2026-11-05)
- `.planning/REQUIREMENTS.md` — DEDUP-01/02/04 citation text
- `.planning/research/v2.11-cleanup-audit-A.md` — Sections 1 and 2 (original audit)
- Fresh `grep -rn` re-runs for `AnnotationNode.*value`, `annotationValue`, `METADATA_DESC`, `"Lkotlin/Metadata;"`, `URLClassLoader(` across the whole repo, excluding `build/` and the excluded `classfile`/`asm` directories
- `git status --short` (run twice during this research session) confirming the live peer-session hazard
- Direct reads of `MetadataReader.kt`, `MetadataFixtures.kt`, `InMemoryClassLoader.kt`, `PerUnitEmissionRobustnessTest.kt`, `MultiFileFacadeFixtureTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`, `ScalaOracle.kt`, `DataClassRuntimeBackingTest.kt`, `MultiFileClassGroundTruthTest.kt`
- `kettle-metadata-frontend/build.gradle.kts`, `kettle-consumer/build.gradle.kts`, `kettle-testkit/build.gradle.kts`, `kettle-tasty-emitter/build.gradle.kts`, `kettle-compiler-plugin/build.gradle.kts`, `kettle-util/build.gradle.kts` — full dependency graph
- Project skills: `kettle-code-comment-hygiene`, `kettle-gradle-build-hygiene`, `kettle-test-authoring`, `kettle-finding-triage`, `kettle-kotlin-idiom-helpers` (project-local); `repo-wide-pattern-sweep`, `git-commit-scope-control`, `kotlin-no-indirection-wrappers`, `kotlin-extract-helper-zero-behavior-change`, `shared-worktree-foreign-dirty-files` (global)

### Secondary / Tertiary
None used — no WebSearch or Context7 lookups were needed; this phase is entirely internal-repo investigation.

## Metadata

**Confidence breakdown:**
- Standard stack / architecture: HIGH — every claim is a fresh grep or file read of the actual tree, not an inference
- Module-reachability findings (DEDUP-01/02/04 placement): HIGH — verified from each module's own `build.gradle.kts` `dependencies {}` block, not assumed
- Hazard-zone confirmation: HIGH — directly observed in live `git status --short` output during this session
- Pitfalls: HIGH — each one (stale comment, name mismatch, stale count) was directly observed in the current tree, not hypothesized

**Research date:** 2026-11-05
**Valid until:** This research is time-sensitive in one specific way — the hazard-zone file list and the
DEDUP-04 exact counts should be re-confirmed with a fresh `git status`/grep immediately before planning
executes and again immediately before each wave starts, not treated as durable beyond this session. The
module-dependency-graph findings (where things can/cannot live) are stable until the next Gradle restructure
and don't need re-verification on the same timescale.
