# Phase 136: v0.20 Residual Mechanical Cleanup - Research

**Researched:** 2026-11-07
**Domain:** Kotlin/Gradle multi-module mechanical refactor (dedup + comment hygiene), no new libraries
**Confidence:** HIGH (all findings are direct repo measurements — grep/read against the live tree — not training-data claims)

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| DEDUP-09 | Route the 6 remaining `URLClassLoader(` construction sites (3 test files) through `urlClassLoaderOf`, now that the concurrent `classfile`/`asm` migration has landed | Confirmed: the named migration (ASM-wrapper → real ASM) **has landed** (committed, e.g. `f06e4903`, `9f3fe0e7`). The 3 target files are currently clean. A *different*, smaller, unrelated idiom-cleanup edit is live in the same package right now — see Open Questions/Risk below for the full evidence and recommendation. |
| DEDUP-10 | Consolidate duplicated local `classNodeOf`/`metadataAnnotation()`-shaped helpers into one shared helper, re-measuring the real count fresh | Fresh count: 6 duplicate `classNodeOf` + 5 duplicate `metadataAnnotation()` local re-implementations, byte-identical to the two canonical declarations in `MetadataReader.kt`/`MetadataFixtures.kt`. Exact file list and the DEDUP-01-style fix recipe below. |
| COMMENT-02 | Re-sweep the whole repo for comment-citation residuals outside COMMENT-01's 15 cited sites, per `kettle-code-comment-hygiene` | Fresh repo-wide greps below show the real scope is far larger than "small": ~103 genuine comment/KDoc requirement-ID citations across 67 files, plus 4 new evidence-path-pointer files and ~10 new evidence-basename-argument files beyond Phase 128's 7 known files. `ConsumerJarProofTest.kt`'s 3 "former 3.3.8" strings are confirmed at lines 259/287/316 — but 2 of 3 are assertion-message string literals, which `kettle-code-comment-hygiene` itself says must be preserved as code, not treated as comments. Flagged as an open question. |
</phase_requirements>

## Summary

All three requirements are pure mechanical cleanup with an established in-repo precedent from v0.20 Phase 123 (DEDUP-01/02/04) to mirror. DEDUP-09 and DEDUP-10 are genuinely small (6 and 11 call sites respectively) and the fix shape for each already exists in the codebase (`urlClassLoaderOf` for DEDUP-09; `MetadataReader.classNodeOf`/promoting `metadataAnnotation()` to public for DEDUP-10) — no new library, dependency, or Gradle wiring is needed for either. COMMENT-02 is categorically different in size: a real repo-wide grep for the residual shapes named in Phase 128's `deferred-items.md` turns up roughly **100+ genuine comment-citation sites across ~67 files**, an order of magnitude past the "15 cited sites" framing and past what "three small, independent" items in the phase description implies. The planner should size COMMENT-02 as its own multi-task (likely multi-plan) item, not a quick addendum to DEDUP-09/DEDUP-10.

**Primary recommendation:** Plan DEDUP-09 and DEDUP-10 as one small, fast plan (mirrors Phase 123 Plans 02/03 exactly). Plan COMMENT-02 separately and size it from the real ~100-site/67-file count measured below, not from the 15-site framing in REQUIREMENTS.md. Before touching any DEDUP-09 file, re-run `git status --short` immediately before editing (the shared-worktree discipline below) — the live concurrent edit zone is real, just not the same migration the requirement text names as the blocker.

## DEDUP-09: URLClassLoader Migration

### Exact scope (fresh grep, 2026-11-07)

6 sites in 3 files, confirmed unchanged from Phase 123's `deferred-items.md`:

| File | Lines | Parent arg |
|------|-------|-----------|
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ModuleFacadeRuntimeBackingTest.kt` | 60 | `ClassLoader.getPlatformClassLoader()` |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` | 559 | `null` |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/RuntimeBackingPassTest.kt` | 714, 1047 | `ClassLoader.getPlatformClassLoader()` |
| `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` | 48, 112 | `ClassLoader.getPlatformClassLoader()` |

### The shared factory already exists

```kotlin
// kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt (built by Phase 123 Plan 02)
fun urlClassLoaderOf(paths: List<Path>, parent: ClassLoader?): URLClassLoader =
    URLClassLoader(paths.map { it.toUri().toURL() }.toTypedArray(), parent)
```

`parent` is nullable specifically so `RuntimeBackingPassTest.kt:559`'s `null`-parent site is directly expressible — no factory change needed. 15 call sites already route through it outside `ClassLoading.kt`/`ClassLoadingTest.kt` (confirmed by grep); this phase adds the last 6.

**Migration shape for each site:** `URLClassLoader(arrayOf(tmp.toUri().toURL()), <parent>)` → `urlClassLoaderOf(listOf(tmp), <parent>)`. `kettle-tasty-emitter`'s test source set already depends on `kettle-util` (no new Gradle dependency needed — Phase 123 Plan 02 already moved `kettle-testkit`'s dependency to `implementation`; `kettle-tasty-emitter:test` already resolves `kettle-util`'s `urlClassLoaderOf` via its existing `testImplementation(project(":kettle-util"))`-equivalent path, confirmed by the fact that `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/InMemoryClassLoader.kt` already calls `urlClassLoaderOf` today).

### Is DEDUP-09 actually unblocked right now? (the critical risk question)

**Yes, for the 3 target files specifically — but the shared worktree is NOT fully clean, and that must be disclosed and handled per the `shared-worktree-foreign-dirty-files` skill, not ignored.**

Evidence, gathered live via `git status --short` and `git log`:

1. **The migration the requirement text names as the blocker — the ASM-wrapper → real ASM migration — has landed.** It is fully committed: `f06e4903` ("migrate ASM wrapper to dev.kettle.emitter.asm, fix dispatch and descriptor bugs"), `9f3fe0e7` ("finish ASM-wrapper package move to dev.kettle.emitter.asm"), plus several follow-on `refactor(129-0x)` commits that already decomposed `RuntimeBackingPass.run`. None of this is in the current dirty set.
2. **Current `git status --short` shows 6 dirty files**, none of which are the 3 DEDUP-09 target files:
   - `kettle-tasty-emitter/.../classfile/CompanionFieldRuntimeBacking.kt`
   - `kettle-tasty-emitter/.../classfile/JvmDescriptors.kt`
   - `kettle-tasty-emitter/.../classfile/RuntimeBackingSpecBuilders.kt`
   - `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/VarargOverloadDisambiguationTest.kt`
   - `kettle-util/.../Catching.kt`, `kettle-util/.../Nullable.kt`
3. **These dirty changes are a separate, orthogonal idiom-cleanup pass**, not the ASM migration: multi-dollar-string de-escaping (`\$` → `$$"..."`), brace removal around single-expression `when` branches, `mapOf{}.map{}.toMap()` → `listOf{}.associate{}`, and tightening `nn()`/`assumeNotNull()` to `T : Any`. Confirmed by reading every diff in full.
4. **No symbol-level overlap with DEDUP-09's target lines.** `RuntimeBackingSpec` (imported by 2 of the 3 target test files) is declared in a separate, clean file (`RuntimeBackingSpec.kt`), not in the dirty `RuntimeBackingSpecBuilders.kt`. The dirty `JvmDescriptors.kt` changes are private-val-only rewrites with no API shape change. None of the 3 target files import `CompanionFieldRuntimeBacking`, `JvmDescriptors`, or `RuntimeBackingSpecBuilders` by name.
5. **mtime check (the skill's own "live writer" heuristic):** the dirty production files' mtimes are Nov 6, 12:52–22:37 — roughly 11-21 hours before this research ran (Nov 7 09:49). Per `shared-worktree-foreign-dirty-files`' own rule ("a dirty file whose mtime is seconds old has a live writer"), this is **not** evidence of an active-right-now writer, though the edits are still uncommitted and could resume at any time.

**Recommendation:** Proceed with DEDUP-09 as its own small task, but the plan must: (a) re-run `git status --short` immediately before touching any of the 3 target files, per the deferred-items.md's own precondition #2; (b) stage/commit only by explicit pathspec, never `-A`/`.`; (c) explicitly disclose the 6 foreign dirty files in the plan's hazard section without touching them; (d) if `git status --short` shows any of the 3 target files dirty at execution time (not true as of this research), stop and re-defer per the standing precondition. Do not treat the migration as still-blocked — that specific blocker is resolved — but do not treat the worktree as fully clean either.

## DEDUP-10: classNodeOf / metadataAnnotation() Consolidation

### Fresh count (do not trust REQUIREMENTS.md's "observed" framing)

**`classNodeOf`: 8 definitions total — 2 canonical, 6 duplicates to delete:**

| File | Visibility | Role |
|------|-----------|------|
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:33` | `fun` (public, inside `object MetadataReader`) | **Canonical production declaration** |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt:22` | `fun` (public, test-scope) | Canonical test-fixture declaration (kept; module-local) |
| `kettle-consumer/src/test/kotlin/dev/kettle/consumer/PerUnitEmissionRobustnessTest.kt:204` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt:19` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt:28` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt:18` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt:26` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt:28` | `private fun` | Duplicate — delete |

All 6 duplicate bodies are byte-identical (modulo whitespace) to the canonical one: `ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }`.

**`metadataAnnotation()`: 7 definitions total — 2 canonical, 5 duplicates to delete:**

| File | Visibility | Role |
|------|-----------|------|
| `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt:58` | `private fun ClassNode.metadataAnnotation()` | Canonical, but **private** — must be widened to reuse elsewhere |
| `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataFixtures.kt:25` | `fun ClassNode.metadataAnnotation()` (public, test-scope) | Canonical test-fixture declaration |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/ActualTypeAliasFixtureHygieneTest.kt:23` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileClassGroundTruthTest.kt:34` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ContextReceiverTypesMeasurementTest.kt:22` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/KotlinxDatetimeConsumerProofTest.kt:32` | `private fun` | Duplicate — delete |
| `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/MultiFileFacadeFixtureTest.kt:30` | `private fun` | Duplicate — delete |

All 5 duplicate bodies are byte-identical: `visibleAnnotations.orEmpty().firstOrNull { it.desc == METADATA_DESC }`.

### Exact fix recipe — mirrors DEDUP-01/02 exactly

Phase 123 Plan 01's own description: *"Widened MetadataReader.kt's private `METADATA_DESC` constant and `AnnotationNode` key/value-lookup extension to public, deleted all 7 duplicate test-fixture copies... routed every caller through the one shared production declaration."* DEDUP-10 is the next layer of the same helper family that Plan 01 explicitly left untouched (its own deferred-items.md: *"metadataAnnotation() and toKotlinMetadata() were deliberately left private and unchanged by Plan 01, per its own scope boundary"*). The fix is the same move:

1. `classNodeOf` needs **no visibility change** — `MetadataReader.classNodeOf` is already public. Delete the 6 duplicate local `private fun classNodeOf(...)` and route every caller through `dev.kettle.metadata.MetadataReader.classNodeOf(bytes)`.
2. Widen `MetadataReader.kt`'s `private fun ClassNode.metadataAnnotation()` to a public top-level function (same move already made for `METADATA_DESC`/`value()` in DEDUP-01). Delete the 5 duplicate local `private fun ClassNode.metadataAnnotation()` and route every caller through it.
3. **No new Gradle dependency needed.** `kettle-consumer`'s main source set already has `implementation(project(":kettle-metadata-frontend"))`, and `kettle-consumer:test` inherits that classpath — `PerUnitEmissionRobustnessTest.kt` can already call `MetadataReader.classNodeOf`/`metadataAnnotation()` today. `kettle-testkit/build.gradle.kts` already has `testImplementation(project(":kettle-metadata-frontend"))` — every affected `kettle-testkit` test file can too.

### Before/after test scope for DEDUP-10

- `kettle-metadata-frontend` (unaffected — it is the canonical source; run its full test suite for parity anyway since the private→public widening touches `MetadataReader.kt`)
- `kettle-consumer:test` — `PerUnitEmissionRobustnessTest`
- `kettle-testkit:test` — `ActualTypeAliasFixtureHygieneTest`, `MultiFileClassGroundTruthTest`, `ContextReceiverTypesMeasurementTest`, `MultiFileFacadeFixtureTest`, `KotlinxDatetimeConsumerProofTest`

### Adjacent duplication noticed, NOT named by DEDUP-10's literal scope

A **third** duplicated private helper shape, `reconstructMetadataAnnotation(): Metadata?`, recurs identically across `MultiFileClassGroundTruthTest.kt`, `ContextReceiverTypesMeasurementTest.kt`, `KotlinxDatetimeConsumerProofTest.kt`, `MultiFileFacadeFixtureTest.kt`, and `ActualTypeAliasFixtureHygieneTest.kt` — the same recipe as `MetadataReader`'s private `AnnotationNode.toKotlinMetadata()`. One of the duplicate sites' own comment names this explicitly: *"the same recipe kettle-metadata-frontend's own test-scope MetadataFixtures.kt uses (not directly reusable here: that file is test-scope in a different module)."* DEDUP-10's requirement text names only `classNodeOf`/`metadataAnnotation()`-shaped helpers, so this is arguably out of literal scope — flagged as an open question below for the planner to decide (fold in now while touching the same 5 files, or leave for a future DEDUP item).

## COMMENT-02: Comment-Citation Residual Sweep

### The scope is far larger than "small" — measured, not estimated

A fresh regex sweep for GSD-requirement-ID-shaped tokens (`\b[A-Z][A-Z0-9]{2,}-[0-9]{2}\b`) across every `*.kt`/`*.scala` file outside `build/` returns **313 raw hits across 111 files**. Classifying each hit by its actual line content (not just the token) gives:

| Category | Count | In scope for COMMENT-02? |
|----------|-------|---------------------------|
| Real `//`/`/** */`/KDoc comment citing a requirement ID | ~103 (67 files) | **Yes** — this is the actual target shape |
| String literal inside an `assert*`/`s"..."` message | ~104 | **No** — `kettle-code-comment-hygiene` rule 4: "a `require()` or error-message string literal is code, not a comment: keep its text" |
| Backtick test-method name (`` fun `...ID...`() ``) | ~42 | **No** — Phase 128's own precedent: "History-flavored test method names (identifiers, not comments)... renaming them is a larger, unscoped sweep" |
| `println`/`appendLine` diagnostic-prefix string | ~33 | **No** — Phase 128's own precedent for `[CSPIKE-01]`/`[CPARITY-01]`: "diagnostic prefixes on real `println` output, not comments" |
| False-positive domain term (`JVM-17` = JVM version 17, `SIP-54` = a real Scala Improvement Proposal) | ~31 | **No** — not a GSD citation at all |

(Counts are from an automated per-line classifier and are approximate at the margins — e.g. a block-comment continuation line inside a backtick test name can be misclassified — but the order of magnitude is solid: this is a ~100-site, ~67-file sweep, not a handful of leftover spots.)

**Concrete real in-scope examples found** (comments, not strings/identifiers):
- `kettle-mapper/.../KotlinToScala3MapperTest.kt:702`: `// forwarder (DEFARG-04): kotlinc's own shared...`
- `kettle-tasty-emitter/.../OperatorAliasRuntimeBackingTest.kt:147`: `...(FIDELITY-09's own companion shape), never its own INSTANCE. */`
- `kettle-sbt-plugin/.../KettlePlugin.scala:14`: `* ISOLATION (SBT-03, 26-SPIKE-VERDICT.md section 1, measured PASS): ...`
- `kettle-gradle-plugin/.../ScalaConsumerDependencyTest.kt:52`: `*    flag (EXT-01); Java interop has no notion of a Kotlin extension function at all.`

This spans 8 modules' test sources (`kettle-compiler-plugin` is the largest single cluster at ~34 files), plus 2 **main**-source files outside any test directory: `kettle-sbt-plugin/src/main/scala/dev/kettle/sbt/KettlePlugin.scala` and `kettle-mill-plugin/src/dev/kettle/mill/KettleModule.scala`.

### Residual shapes beyond "requirement IDs in comments" — also measured

- **`[TAG-NN]` diagnostic tags:** exactly the 7 occurrences Phase 128 already named (`[CSPIKE-01]` x6 in `ConsumerJarProofTest.kt`, `[CPARITY-01]` x1 in `CoreSurfaceProofTest.kt`) — no new sites found. These are confirmed non-comments (println prefixes) and were already correctly left untouched by Phase 128; COMMENT-02 should leave them untouched too, for the same reason.
- **Evidence-path pointers (`evidence/NN-NN-...txt`):** 4 **new** files beyond the known `Http4kConsumerProofTest.kt`:
  - `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/SuspendRuntimeBackingTest.kt:762` — `evidence/62.2-01's own measured invokeSuspend shape`
  - `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/TastyDump.kt:47` — `evidence/35-01-tasty-core-decision.txt`
  - `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/KmpLibraryMetadataSkewTest.kt:223` — `evidence/70-02-metadata-skew-preflight.txt`
  - `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ResultValueClassRuntimeRoundTripTest.kt:165` — `evidence/62.2-00's`
- **Evidence-basename-argument call sites** (`recordEvidence`/`MultiFileEvidence.record`/`deriveRecording`/`DefaultBridgeEvidence.record`): beyond Phase 128's 7 known files, **10 more files** call these same recorder functions and so likely carry the same basename-argument shape: `DataObjectFixtureTest.kt`, `A1FixtureProofTest.kt`, `CorruptEvidence.kt`, `CompanionFixtureTest.kt`, `VarargFixtureTest.kt`, `MultiFileFacadeFixtureTest.kt`, `DefaultBridgeFixtureTest.kt`, `ExternalLauncher.kt`, `SbtHostileNeighborProbeTest.kt`, `SbtToolClasspathIsolationProbeTest.kt`, `SpikeHarnessSmokeTest.kt`, `SbtMajorVersionSplitProbeTest.kt` (12 files, some overlap with the comment-citation list above). Per Phase 128's own ruling, these basenames must **not** be renamed (doing so orphans committed evidence files under `.planning/milestones/`) — this shape is a confirmed non-issue, reported for completeness, not an action item.

### Open conflict: `ConsumerJarProofTest.kt`'s 3 "former 3.3.8" strings

Confirmed present at lines **259, 287, 316** (matches Phase 128's "~259/287/316"):
- **Line 259** and **316**: string literals inside `assertTrue`/`assertFalse` messages — `"MEASURED divergence from the former 3.3.8 leg, RE-CONFIRMED from 3.8.4: expected..."`.
- **Line 287-290**: a real `//` comment block — `// The Java-interop shape (getX(), real on the unpatched .class): on the former 3.3.8 leg it / // compiled and executed, since 3.3.8 ignored the bare .tasty entirely...`.

COMMENT-02's requirement text says all 3 should be "stripped per `kettle-code-comment-hygiene`," but that skill's own rule 4 says an error-message string literal "is code, not a comment: keep its text even when the same wording is in a KDoc you are rewriting." Two of the three named sites (259, 316) are exactly that case. **Recommendation:** edit only the real comment (287-290) to drop the "former"/historical-narration framing while keeping the present-tense technical content; treat the two assertion-message strings (259, 316) as out of scope under the hygiene skill's own carve-out unless the user explicitly overrides it for this phase. Surface this as a plan-time decision point, not a silent interpretation either way.

### Before/after test scope for COMMENT-02

Comment-only edits should produce byte-identical bytecode/behavior, but the touched-module list is wide: `kettle-compiler-plugin`, `kettle-tasty-emitter` (incl. `classfile/` subpackage), `kettle-testkit`, `kettle-mapper`, `kettle-gradle-plugin`, `kettle-sbt-plugin`, `kettle-mill-plugin`, `kettle-consumer`, and `examples/feature-showcase/scala-consumer/Main.scala` (if that file's `assert(..., s"DEFARG-02...")`-style strings end up in scope — per the hygiene skill's string-literal rule, they should not).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Constructing a `URLClassLoader` from paths+parent | A new factory or inline `URLClassLoader(...)` | `dev.kettle.util.urlClassLoaderOf(paths, parent)` | Already exists, already unit-tested, already used at 15 other call sites |
| Parsing bytes into an ASM `ClassNode` | A new local `classNodeOf` | `dev.kettle.metadata.MetadataReader.classNodeOf(bytes)` | Already public, already the canonical production declaration, already reachable from every module that needs it without a new Gradle dependency |
| Reading a class's `@kotlin.Metadata` annotation node | A new local `metadataAnnotation()` extension | Widen `MetadataReader`'s existing private one to public, reuse it | Same recipe DEDUP-01 already used for `METADATA_DESC`/`value()` — don't reinvent a second pattern for the same problem family |

**Key insight:** every "duplicate helper" in this phase already has a canonical, reachable home in the dependency graph (`kettle-util` for classloading, `kettle-metadata-frontend`'s `MetadataReader` for ASM metadata reading). The fix is always "delete the local copy and route through what's already there," never "build something new."

## Common Pitfalls

### Pitfall 1: Trusting the requirement's own framing of scope or blockage
**What goes wrong:** DEDUP-10's "observed... outside Phase 123's declared scope" undercounts (it was written as a passing observation, not a measurement); COMMENT-02's "15 cited sites" framing and the phase description's "small" framing both undersell actual scope by roughly 10-100x.
**Why it happens:** Prior phases record what they happened to notice while doing something else, not what a dedicated grep finds.
**How to avoid:** Re-run the grep fresh (done above) before sizing any plan; never carry forward an "observed" count as a committed scope number.
**Warning signs:** Any requirement text containing "observed," "a future pass," or a specific small number without a grep command next to it.

### Pitfall 2: `java.nio.file.Path` implements `Iterable<Path>`
**What goes wrong:** `listOf(a) + somePath` (a bare `Path`, not wrapped in `listOf(...)`) silently resolves to `Iterable<T>.plus(elements: Iterable<T>)` instead of the single-element overload, because `Path` implements `Iterable<Path>` — it flattens the path into its own name-segment `Path`s. Phase 123 Plan 03 hit this for real in `EnumRuntimeBackingTest.kt`'s own `urlClassLoaderOf` migration (`ClassNotFoundException: kotlin.enums.EnumEntriesKt`), caught only by a before/after worktree test-parity comparison.
**Why it happens:** Kotlin picks the more specific-looking overload silently; no compile warning.
**How to avoid:** Always wrap an appended bare `Path` in `listOf(...)` before using `+`. Verify with the same before/after parity run DEDUP-09's plan should already be doing.
**Warning signs:** A classloader lookup failing on a class whose jar is definitely on the "classpath list" you built.

### Pitfall 3: Foreign dirty files in a shared worktree
**What goes wrong:** Assuming any dirty file in the same package area blocks the whole area, or conversely assuming a long-uncommitted dirty file is safe because it "looks old."
**Why it happens:** Git status doesn't distinguish "this session's own half-done work" from "another session's."
**How to avoid:** Per `shared-worktree-foreign-dirty-files`: stage/commit only your own explicit pathspecs; re-check `git status --short` immediately before touching a file that was previously flagged as a hazard; use `stat -f %Sm` to judge whether a dirty file has a live writer (seconds-old mtime) vs. a stale uncommitted edit (hours old, as found here).
**Warning signs:** `git status --short` showing files you didn't edit, in the same directory you're about to touch.

### Pitfall 4: `skeleton_diff.py`'s backtick bug (if reused from a PLAN.md template)
**What goes wrong:** The reference comment-only-diff verification script misclassifies an apostrophe inside a backtick-quoted Kotlin test name as a string-literal delimiter, scanning forward and misclassifying a large span of real code as a bogus "string," producing a false `SKELETON-DIFFERS` on a genuinely comment-only diff.
**Why it happens:** The script's string-literal scanner doesn't special-case backtick identifiers.
**How to avoid:** Patch a backtick-pass-through branch into a scratchpad copy before trusting it (never the repo file), and cross-check with plain `git diff` first — exactly as Phase 128 did. COMMENT-02's edits will touch many backtick-named test methods' surrounding comments, so this is likely to recur.
**Warning signs:** `SKELETON-DIFFERS` on a diff you can visually confirm is comment-only.

## Code Examples

### The shared classloader factory (DEDUP-09's target)
```kotlin
// kettle-util/src/main/kotlin/dev/kettle/util/ClassLoading.kt
fun urlClassLoaderOf(paths: List<Path>, parent: ClassLoader?): URLClassLoader =
    URLClassLoader(paths.map { it.toUri().toURL() }.toTypedArray(), parent)
```
Migration shape, e.g. `ClassFileEditorTest.kt:48`:
```kotlin
// before
val loader = URLClassLoader(arrayOf(tmp.toUri().toURL()), ClassLoader.getPlatformClassLoader())
// after
val loader = urlClassLoaderOf(listOf(tmp), ClassLoader.getPlatformClassLoader())
```
`RuntimeBackingPassTest.kt:559`'s null-parent site:
```kotlin
// before
java.net.URLClassLoader(arrayOf(tmp.toUri().toURL()), null).use { loader -> ... }
// after
dev.kettle.util.urlClassLoaderOf(listOf(tmp), null).use { loader -> ... }
```

### The canonical ASM metadata helpers (DEDUP-10's target)
```kotlin
// kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataReader.kt
object MetadataReader {
    fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also {
        ClassReader(bytes).accept(it, ClassReader.SKIP_CODE)
    }
    // ...
}

// currently private — DEDUP-10 widens this to a public top-level fun
private fun ClassNode.metadataAnnotation(): AnnotationNode? = visibleAnnotations.orEmpty().firstOrNull {
    it.desc == METADATA_DESC
}
```

## State of the Art

| Old Approach | Current Approach | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Inline `URLClassLoader(arrayOf(...), parent)` at each test call site | `dev.kettle.util.urlClassLoaderOf(paths, parent)` | v0.20 Phase 123 (2026-11-05) | One factory, one unit-tested implementation; DEDUP-09 finishes routing the last 6 sites |
| A private-local `classNodeOf`/`metadataAnnotation()` re-implemented per test file | Route through `MetadataReader`'s public (post-DEDUP-10) declarations | v0.20 Phase 123 (DEDUP-01/02, partial) → this phase (DEDUP-10, the rest) | Removes 11 duplicate declarations; matches the established DEDUP-01/02 pattern |
| GSD-phase/requirement-ID narration embedded in source comments | Present-tense invariant statements, no phase/requirement citation (`kettle-code-comment-hygiene`) | v0.20 Phase 128 (COMMENT-01, 15 sites) | COMMENT-02 continues the same policy at ~7x the previously-cited scale |

**Deprecated/outdated:** None — no library or API deprecation is involved in this phase; it is purely internal dedup/hygiene.

## Open Questions

1. **Is the `reconstructMetadataAnnotation()` duplication in DEDUP-10's scope?**
   - What we know: 5 byte-identical private copies exist in the exact same 5 files that duplicate `metadataAnnotation()`, mirroring `MetadataReader`'s own private `AnnotationNode.toKotlinMetadata()`.
   - What's unclear: DEDUP-10's requirement text names only `classNodeOf`/`metadataAnnotation()`-shaped helpers.
   - Recommendation: fold it in while already touching those 5 files (near-zero marginal cost, same recipe), but call it out explicitly as an addition beyond the requirement's literal text, not a silent scope change.

2. **Do the two assertion-message "former 3.3.8" strings in `ConsumerJarProofTest.kt` get edited at all?**
   - What we know: the requirement text says strip all 3; the cited hygiene skill's own rule says error-message string literals are code, not comments, and must keep their text.
   - What's unclear: whether the user/roadmap author intended an explicit override of the hygiene skill for just these 2 string sites, or whether "stripped per kettle-code-comment-hygiene" was written without checking which of the 3 sites are strings vs. comments.
   - Recommendation: edit only the real comment (line ~287-290); leave the two assertion strings as-is unless the planner gets an explicit instruction to override the skill's own carve-out.

3. **How large should COMMENT-02's plan actually be?**
   - What we know: ~103 real comment-citation sites across 67 files, plus the smaller evidence-path/evidence-basename residuals already confirmed as mostly non-issues.
   - What's unclear: whether the user wants every one of the ~67 files edited in this phase, or wants COMMENT-02 scoped down to a representative/high-value subset with the rest explicitly deferred (mirroring how Phase 128 itself only closed 15 of a larger population).
   - Recommendation: don't silently under-scope; either plan for the full ~67-file sweep (likely 2-4 plans, batched by module) or get an explicit deferral decision recorded in a new deferred-items.md, the same way Phase 123/128 did.

4. **Is the currently-dirty idiom-cleanup pass (multi-dollar strings, `T : Any` tightening) itself DEDUP-09-relevant or purely coincidental?**
   - What we know: it touches 3 files in the exact `classfile/` package DEDUP-09's deferral reason named, plus a sibling top-level emitter test file, but not DEDUP-09's own 3 target files, and does not rename anything DEDUP-09's targets depend on.
   - What's unclear: whether this is the same concurrent session as the (already-landed) ASM migration continuing under a new banner, or a different session/the repo owner's own IDE-driven cleanup, and whether it will touch the 3 DEDUP-09 files before this phase executes.
   - Recommendation: re-check `git status --short` immediately before starting DEDUP-09's plan (not just at research time); if any of the 3 target files have become dirty, stop and re-defer per the standing precondition.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`org.junit.jupiter.api.Test`), Gradle multi-module |
| Config file | per-module `build.gradle.kts`; no central JUnit config file |
| Quick run command | `./gradlew :kettle-tasty-emitter:test --tests '*ModuleFacadeRuntimeBackingTest*' --tests '*RuntimeBackingPassTest*' --tests '*ClassFileEditorTest*' --rerun --no-build-cache` (DEDUP-09); `./gradlew :kettle-testkit:test --tests '*ActualTypeAliasFixtureHygieneTest*' --tests '*MultiFileClassGroundTruthTest*' --tests '*ContextReceiverTypesMeasurementTest*' --tests '*MultiFileFacadeFixtureTest*' --tests '*KotlinxDatetimeConsumerProofTest*' :kettle-consumer:test --tests '*PerUnitEmissionRobustnessTest*' --rerun --no-build-cache` (DEDUP-10) |
| Full suite command | `./gradlew test --rerun --no-build-cache` (whole repo; COMMENT-02's comment-only edits should be verified per-module via `git diff -U0` skeleton checks, not full test reruns, since behavior must not change) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| DEDUP-09 | 6 `URLClassLoader(` sites still load classes correctly after routing through `urlClassLoaderOf` | unit (existing tests, before/after parity) | `./gradlew :kettle-tasty-emitter:test --tests '*ModuleFacadeRuntimeBackingTest*' --tests '*RuntimeBackingPassTest*' --tests '*ClassFileEditorTest*' --rerun --no-build-cache` | ✅ (all 3 files already exist with passing tests) |
| DEDUP-10 | `classNodeOf`/`metadataAnnotation()` consolidation preserves identical reads | unit (existing tests, before/after parity) | `./gradlew :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test --rerun --no-build-cache` | ✅ (all affected files already have passing tests) |
| COMMENT-02 | Comment-only edits produce zero behavior change | static (skeleton diff), not a runtime test | `git diff -U0 <base> HEAD -- <files>` filtered to only comment/KDoc/blank `+`/`-` lines, per `kettle-code-comment-hygiene` | ✅ (no new test needed — this is a diff-shape check, not a test) |

### Sampling Rate
- **Per task commit:** targeted `--tests` runs for the directly-touched classes (DEDUP-09/10); `git diff -U0` skeleton check (COMMENT-02)
- **Per wave merge:** full module test suite for every touched module (`kettle-tasty-emitter`, `kettle-util`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, and for COMMENT-02 every module in its file list)
- **Phase gate:** a real before/after detached-worktree parity run (per `kettle-gradle-build-hygiene`, `--rerun --no-build-cache`) for every touched module, matching the roadmap's own Success Criterion 4 ("A real before/after test re-run for every touched module produces identical pass/fail/skip counts")

### Wave 0 Gaps
None — existing test infrastructure (JUnit 5 + Gradle, already covering every file DEDUP-09/DEDUP-10 touch) covers all phase requirements. COMMENT-02 needs no new test infrastructure since it is a comment-only, zero-behavior-change sweep verified by diff shape, not by a new test.

## Sources

### Primary (HIGH confidence — direct repo measurement, this session)
- `git status --short`, `git log --oneline`, `git diff` against the live working tree (2026-11-07) — foreign dirty files, landed-migration confirmation, exact diff content
- `grep -rn` sweeps across `*.kt`/`*.scala` (excluding `/build/`) for `URLClassLoader(`, `urlClassLoaderOf`, `classNodeOf`, `metadataAnnotation`, `evidence/`, `[A-Z]{2,}-[0-9]+\]`, `\b[A-Z][A-Z0-9]{2,}-[0-9]{2}\b`, `recordEvidence`/`MultiFileEvidence.record`/`deriveRecording`/`DefaultBridgeEvidence.record`
- `.planning/REQUIREMENTS.md` (DEDUP-09, DEDUP-10, COMMENT-02 definitions)
- `.planning/ROADMAP.md` Phase 136 entry (goal, dependency note, success criteria)
- `.planning/phases/123-test-fixture-production-duplication-cleanup/deferred-items.md`, `123-02-SUMMARY.md`, `123-03-SUMMARY.md`, `123-01-SUMMARY.md` — the exact precedent pattern and preconditions DEDUP-09/DEDUP-10 must mirror
- `.planning/phases/128-build-hygiene-semantic-helper-comment-cleanup/deferred-items.md` — the exact residual shapes COMMENT-02 must re-sweep for
- `.claude/skills/shared-worktree-foreign-dirty-files/SKILL.md`, `.claude/skills/kettle-code-comment-hygiene/SKILL.md`, `~/.claude/skills/repo-wide-pattern-sweep/SKILL.md` (global, not a project skill — see note below)

### Secondary (MEDIUM confidence)
- None used — no WebSearch/Context7 lookups were needed; this phase is 100% internal-repo mechanical cleanup with no external library surface.

### Tertiary (LOW confidence)
- The per-line classifier script used to split the 313 raw requirement-ID-shaped hits into categories (comment/string/backtick-identifier/println/false-positive) is a heuristic, not exhaustive manual review. Treat the ~103/67 comment-citation count as a solid order-of-magnitude figure, not an exact final list — the planner's own Wave 0 should re-grep and manually confirm each file before editing.

## Metadata

**Confidence breakdown:**
- DEDUP-09 scope and fix: HIGH — exact file/line list confirmed by direct grep, migration recipe already proven at 15 other sites in this repo
- DEDUP-09 unblocked-or-not risk assessment: HIGH — based on direct `git status`/`git log`/`git diff`/`stat` evidence gathered live, not assumption
- DEDUP-10 scope and fix: HIGH — exact file/line list and byte-identical-body confirmation via direct read of every duplicate
- COMMENT-02 scope: HIGH on the measured counts (grep + per-line read), MEDIUM on the exact comment/string/identifier split at the margins (heuristic classifier, not manual review of all 313 hits)
- Note: `repo-wide-pattern-sweep`, named in the phase brief as a project skill, is actually a **global** user skill (`~/.claude/skills/repo-wide-pattern-sweep`), not present under this repo's `.claude/skills/` — same situation Phase 128 already found and closed as a non-issue for a different skill cross-reference. No action needed, just noted so the planner doesn't go looking for a project-local copy.

**Research date:** 2026-11-07
**Valid until:** This research is tied to the exact current `git status` state. The DEDUP-09 risk assessment in particular is time-sensitive — re-verify `git status --short` immediately before planning/executing, not just before this research. Otherwise valid ~30 days (pure internal mechanical cleanup, no external dependency drift risk).
