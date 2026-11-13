# Phase 128: Build Hygiene, Semantic Helper & Comment Cleanup - Research

**Researched:** 2026-11-06
**Domain:** Gradle build-script deduplication, Gradle task cacheability, Kotlin semantic-helper extraction,
source-comment hygiene — all inside the already-mature Kettle Kotlin→Scala3-TASTY engine (no new derivation
capability).
**Confidence:** HIGH (every finding below is a direct `Read`/`grep` measurement against the current working
tree, not training-data recall; no Context7/WebSearch needed — this is a pure internal-repo refactor phase)

## Summary

Phase 128 bundles five small, independent-by-file cleanup requirements left over from the v0.20 audits:
two Gradle build-script dedups (DEDUP-05/06), one missing cacheability annotation (BUILD-01), one
semantic-helper extraction (HELPER-01), and a 15-site comment-trim sweep (COMMENT-01). All five requirements
are real and current — re-measured against HEAD, not trusted from the roadmap's citations. Two of the
roadmap's cited line numbers have drifted (`HELPER-01`'s `FunctionMapping.kt:615` → actually `:610`;
`COMMENT-01` items 10/11/15 drifted by -9/-9/-12 lines); everything else the roadmap cited (DEDUP-05's three
10-line blocks, DEDUP-06's two one-line launcher calls, BUILD-01's missing annotation, and 12 of the 15
COMMENT-01 sites) measured exactly as cited. One COMMENT-01 site (`Http4kConsumerProofTest.kt:72`) is **not**
a comment — it is a test field *name* (`previouslyEnclosingBoundRefused`) reused at two more call sites —
so it cannot be closed by a comment-only diff; it needs its own identifier-rename task, tracked separately
from the other 14 pure-comment sites.

**Primary recommendation:** Run this as 3-4 small plans plus a closing gate: (1) one combined buildSrc plan
for DEDUP-05 + DEDUP-06 + BUILD-01 (all three touch `buildSrc`, two of them likely the same new helper file —
serialize them in one plan rather than risk two parallel agents editing `KettleGradleHelpers.kt`
simultaneously), (2) one plan for HELPER-01 (single-file, single-site), (3) one plan for COMMENT-01 (15
sites across 7 files in 2 modules — the field-rename exception needs its own task), (4) a closing two-tree
before/after gate over the *corrected*, wider module closure (see "Gate module closure" below — the
roadmap's cited 4-module set under-counts).

## User Constraints

No `CONTEXT.md` exists for this phase (not yet run through `/gsd:discuss-phase`). No locked decisions,
discretion areas, or deferred ideas to copy forward. The roadmap's own Success Criteria (quoted in full
below) are the only binding constraints at research time.

## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| DEDUP-05 | JUnit5-class-level-parallelism Gradle probe block (3 copies) → 1 shared `buildSrc` helper | Confirmed byte-identical 10-line block in `kettle-mapper`/`kettle-metadata-frontend`/`kettle-model`'s `build.gradle.kts`; design below (new `Project.enableJUnit5ClassLevelParallelism()` extension in `buildSrc/.../KettleGradleHelpers.kt`, the file's established extension-function idiom) |
| DEDUP-06 | Toolchain-launcher line (2 copies) → 1 shared `buildSrc` helper | Confirmed byte-identical 1-line call in `kettle-runtime`/`kettle-coroutines-runtime`'s `build.gradle.kts`; design below (`Project.jdk21Launcher(): Provider<JavaLauncher>`) |
| BUILD-01 | `DeriveKettleJar.kt`'s task class missing `@CacheableTask` | Confirmed: every input/output property already correctly annotated (`@PathSensitive`/`@Classpath`/`@Nested`/`@OutputFile`); only the class-level annotation is missing. First-ever `@CacheableTask` use in this repo — no sibling precedent exists. |
| HELPER-01 | `FunctionMapping.kt`'s `isUnaryAlias` raw check → named `is*` extension property | Current line is `:610` (not `:615`); house-style precedent confirmed (`Scala3Tree.kt`'s `NonEmptyString.isConstructor`, `AsmBytecodeHelpers.kt`'s `NonEmptyString.isReferenceDescriptor`); receiver type should be `NonEmptyString` (matches `aliasName`'s real type), one-line KDoc + one-line `get()`, declared privately beside `synthesizeOperatorAlias` |
| COMMENT-01 | 15 worst-offender comment sites, GSD-citation/history-narrative stripped | Full 15-site list recovered from `.planning/research/v0.20-cleanup-audit-A.md` §3a (roadmap cites only 2 of the 15 as examples); every site's current line number re-measured below; 14 of 15 are pure comment/string-literal text, 1 is an identifier name requiring a rename, not a comment edit |

## Re-measured current state (every cited site, verbatim)

### DEDUP-05 — JUnit5-class-level-parallelism block

Byte-identical in all three files (confirmed via `diff`, zero output), 10 lines each — the roadmap's cited
ranges (`kettle-mapper:28-35`, `kettle-metadata-frontend:35-42`, `kettle-model:26-33`, all 8 lines) have
drifted by 1-2 lines and undercount by 2 lines (the block is 10 lines, not 8 — it starts at the line
`tasks.test {` and ends at the matching `}`):

```kotlin
tasks.test {
    useJUnitPlatform()
    // Class-level JUnit5 parallelism: different test classes run concurrently, methods within one class
    // stay on that class's own thread. kettle-gradle-plugin, kettle-testkit and kettle-compiler-plugin are
    // deliberately excluded and stay sequential.
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
}
```

Current locations: `kettle-mapper/build.gradle.kts:27-36`, `kettle-metadata-frontend/build.gradle.kts:34-43`,
`kettle-model/build.gradle.kts:25-34`.

`kettle-metadata-frontend/build.gradle.kts` has **four more** separate `tasks.test { ... }` blocks later in
the same file (lines 144, 205, 234, 266) — these configure fixture-jar `CommandLineArgumentProvider`s for
specific probe jars, an unrelated concern, not duplicates of the parallelism block, and **out of DEDUP-05's
scope**. Multiple `tasks.test { }` configuration blocks in one script accumulate (Gradle applies each as a
separate configuration action on the same task), so replacing only the first block with a helper call and
leaving the other four untouched is safe and preserves ordering.

### DEDUP-06 — toolchain-launcher line

Exactly one line, byte-identical, **zero drift** from the roadmap's citation:

```kotlin
launcher.set(javaToolchains.launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) })
```

`kettle-runtime/build.gradle.kts:68`, `kettle-coroutines-runtime/build.gradle.kts:85` — confirmed exact.
Everything else in the two enclosing `tasks.register("derive...Jar", DeriveKettleJar::class) { ... }` blocks
differs (different `sourceJar`/`classpathRoots` resolution logic, different derived-jar output names) — this
is a true one-line duplication, not a larger block that also needs consolidating.

### BUILD-01 — `@CacheableTask`

`buildSrc/src/main/kotlin/DeriveKettleJar.kt` (24 lines total, unchanged from the roadmap's citation):
every property already carries the correct Gradle input/output annotation —
`@InputFiles @PathSensitive(PathSensitivity.NAME_ONLY)` on `sourceJar`, `@Classpath` on `toolClasspath` and
`classpathRoots`, `@Nested` on `launcher`, `@OutputFile` on `derivedJar` and `report`. The class itself has
**no** `@CacheableTask` annotation — confirmed by reading the full file; nothing else is missing. This
confirms the prior test-speed-followup research's own finding (`.planning/research/v0.20-test-speed-followup.md`
lines 114-132): a genuinely safe, one-line fix, because the caching *contract* (every property correctly
path-sensitivity/classpath/nested-annotated) is already satisfied — adding `@CacheableTask` only turns on
cache store/restore for a task whose inputs/outputs were already declared correctly.

No sibling precedent exists: `buildSrc` has exactly one custom task type (`DeriveKettleJar`).
`kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDoctorTask.kt` is the only other
`DefaultTask` subclass in the whole repo, but it's a diagnostic/doctor command with no cacheable
inputs/outputs — not a caching candidate, confirmed by reading it. `grep -rn "@CacheableTask"` across every
`*.gradle.kts`/`buildSrc/**/*.kt` returns zero hits repo-wide — this phase is the **first** use of the
annotation in Kettle.

No dedicated test exercises `DeriveKettleJar` as a unit (no `buildSrc/src/test/` directory exists at all).
The only way to verify behavior-preservation is a real Gradle run of `deriveStdlibJar`
(`kettle-runtime`) / `deriveCoroutinesJar` (`kettle-coroutines-runtime`) producing a byte-identical derived
jar before/after, plus confirming `./gradlew :kettle-runtime:deriveStdlibJar --build-cache` reports a cache
MISS then a cache HIT on an unchanged re-run (`grep -i "from cache\|FROM-CACHE"` in the console/`--info`
output, or the task outcome printed by `--console=plain`).

### HELPER-01 — `isUnaryAlias`

**Drift found:** the roadmap cites `FunctionMapping.kt:615`; the actual current line is **`:610`** (a 5-line
drift, consistent with other phases' edits to this heavily-touched file since the roadmap was written).

```kotlin
// kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:590-616
private fun KFunctionDecl.synthesizeOperatorAlias(
    primary: Scala3DefDef,
    valueClassInSignature: Boolean,
): Scala3DefDef? = nullable {
    assume(!isAbstract && isOperator && !valueClassInSignature && !primary.valueClassMemberBridge)
    val aliasName = KotlinToScala3Mapper.OPERATOR_ALIAS_MAP[name].nn()
    // Scala 3's prefix-unary convention (`-v`, `!v`) requires the method be declared with NO
    // parameter clause AT ALL -- `def unary_-: Vec`, never `def unary_-(): Vec` -- ground-truth
    // measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary alias
    // rejects bare prefix syntax ("method unary_- ... must be called with () argument"),
    // forcing callers to write `v.unary_-()` explicitly instead. This mirrors the SAME
    // hasParamClause = false idiom CaseClassSynthesis/EnumSynthesis already use for their own
    // genuinely-nullary synthesized members (toString/hashCode/productArity/...) -- every OTHER
    // Kotlin-derived member, including this SAME function's own primary plain-named copy, keeps
    // hasParamClause = true unconditionally (Kotlin call syntax always uses explicit parens,
    // even for a zero-arg method).
    // EXCEPT when `primary` itself is a Kotlin EXTENSION function (receiverParam != null):
    // Scala3DefDef's own invariant requires hasParamClause = true whenever a receiver is
    // present -- a real kotlin-stdlib crash (operator fun T.unaryMinus() declared as an
    // extension) hit this exact combination (BISECT probe, minimal fix only).
    val isUnaryAlias = aliasName.startsWith("unary_")
    return primary.copy(
        name = aliasName,
        synthesis = Scala3OperatorAlias(name),
        hasParamClause = !isUnaryAlias || primary.receiverParam != null,
    )
}
```

`aliasName`'s real type is `NonEmptyString` (from `KotlinToScala3Mapper.OPERATOR_ALIAS_MAP: Map<NonEmptyString, NonEmptyString>`).
`NonEmptyString` implements `CharSequence by value` (`kettle-util/.../NonEmptyString.kt`), so
`.startsWith("unary_")` already resolves through Kotlin stdlib's `CharSequence.startsWith` extension by
delegation — no new import needed for the replacement property either.

**House-style precedent** (both confirmed `is*`-extension-property examples the roadmap names):
```kotlin
// kettle-model/.../Scala3Tree.kt:361
/** True when this is [CONSTRUCTOR_NAME] -- the real JVM `<init>` name, never a user-chosen identifier. */
val NonEmptyString.isConstructor: Boolean get() = this == CONSTRUCTOR_NAME

// kettle-tasty-emitter/.../AsmBytecodeHelpers.kt:13-15
/** `L...;` or `[...` -- a reference descriptor, read through `Field.get`/`Method.invoke` without boxing. */
internal val NonEmptyString.isReferenceDescriptor: Boolean
    get() = startsWith("L") || startsWith("[")
```

The house style is consistently: a **one-line** KDoc stating the invariant, directly above a one-line
`val Receiver.isX: Boolean get() = ...`. Match it exactly:

```kotlin
/** True when Scala 3's `unary_` prefix convention applies -- no parameter clause allowed at all. */
private val NonEmptyString.isUnaryOperatorAliasName: Boolean get() = startsWith("unary_")
```

Placement: declare it privately, immediately above `synthesizeOperatorAlias` in the same file — this is a
single-use predicate specific to the operator-alias domain, not a general `Scala3Tree`/`KotlinDecls` concept,
so it does not belong beside `isConstructor` in `kettle-model`. `private` matches the file's existing
visibility for single-use helpers (`synthesizeOperatorAlias` itself is `private`).

**Comment-removal nuance for the planner:** the roadmap's Success Criterion 4 says "with its preceding
explanatory comment removed as redundant." The comment immediately preceding line 610 is a 14-line block
(lines 596-609) carrying real, hard-won ground truth: the Scala 3 prefix-unary grammar rule *and* the
extension-function exception (a real kotlinc crash this code works around). Simply deleting all 14 lines
would lose load-bearing "why" content the `kettle-code-comment-hygiene` skill explicitly says to keep ("the
non-obvious why... Cut multi-paragraph why-blocks to one or two lines," not delete entirely). The safer
reading: the *redundant* part is the declaration-site comment that merely restates "this flags the prefix-
unary case" (now self-evident from the new property's own name + its one-line KDoc) — the substantive
ground-truth content (the `def unary_-: Vec` syntax rule, the measured kotlinc error text, the extension-
receiver exception) should be compressed into the new property's own KDoc or trimmed to 1-2 lines per the
comment-hygiene skill's own rule, not discarded. Treat "redundant" as "now encoded in the name" rather than
"worthless," and size the final comment accordingly (plan should state its target line count explicitly
rather than leaving it to the executor's judgment).

### COMMENT-01 — full 15-site list, re-measured

The roadmap's `REQUIREMENTS.md`/`ROADMAP.md` text cites only 2 of the 15 sites as examples. The full
enumeration lives in `.planning/research/v0.20-cleanup-audit-A.md` §3a ("Worst offenders found"). Every site
re-measured against current HEAD:

| # | File | Roadmap/audit cite | **Current line** | Drift | Shape |
|---|------|---------------------|-------------------|-------|-------|
| 1 | `kettle-gradle-plugin/.../spike/MillClasspathOverrideProbeTest.kt` | `:64` | `:64` | none | GSD phase citation in a string literal ("...Phase 28 inherits the cost.") |
| 2 | same file | `:147` | `:147` | none | "DEFERRED TO PHASE 28: ..." in a string literal |
| 3 | same file | `:153` | `:153` | none | "...(26-RESEARCH § \"Pattern 4\" delta table -- Phase 28 inherits this cost):" — cites a planning doc section AND a phase number |
| 4 | same file | `:170` | `:170` | none | `appendLine("MILL LINE FOR PHASE 28 = $chosenLine")` |
| 5 | `kettle-gradle-plugin/.../spike/ShadowMavenRepoProbeTest.kt` | `:233` | `:233` | none | `// --- Phase 1 (cold, original only...) ---` — a **local experiment-stage** label, not a roadmap-phase citation, but reads confusingly next to sites 1-4's real phase citations in the sibling file |
| 6 | same file | `:246,251,258,261,274,279,292,295,298` (9 locations) | same 9 lines, confirmed exact | none | 9 more "phase 1"/"phase 2" uses, same local-stage meaning as #5 |
| 7 | `kettle-testkit/.../consumer/Http4kConsumerProofTest.kt` | `:72` (reused `:204-205,221,236`) | `:72`, reused `:221,:236` | none | **NOT a comment** — a test field literally named `previouslyEnclosingBoundRefused`; see note below |
| 8 | same file | `:204-205` | `:204-205` | none | "the `fun <R : OUT> refusal that used to bound EXACTLY these three named types is now GONE entirely..." |
| 9 | same file | `:309` | `:309` | none | "the `create(...)`-doesn't-compile gap this sentence used to name for `Request`" — a comment about its own prior wording |
| 10 | `kettle-testkit/.../consumer/MultiFileClassGroundTruthTest.kt` | `:432` | **`:423`** | **-9** | `// POST-FIX: UtilsA.kt/UtilsB.kt no longer exist as separate KFileDecls...` |
| 11 | same file | `:460` | **`:451`** | **-9** | `// SourceFile-sharing merge was already one KFileDecl before this fix touched anything...` |
| 12 | `kettle-testkit/.../consumer/CoreSurfaceProofTest.kt` | `:48` | `:48` | none | "Previously two independently emitted units (...) targeted the same..." in class KDoc |
| 13 | `kettle-testkit/.../consumer/ConsumerJarProofTest.kt` | `:26` | `:26` | none | "project's former 3.3.8 leg as historical ground truth -- that leg is no longer exercised..." |
| 14 | same file | `:214` | `:214` | none | "On the project's former 3.3.8 leg (no longer exercised by the matrix)..." |
| 15 | `kettle-testkit/.../consumer/KotlinxDatetimeConsumerProofTest.kt` | `:159,176` | **`:147,164`** | **-12 both** | "**Resolved (re-measured 2026-10-26):**" / "**Resolved:**" dated changelog-style labels in KDoc |

**Important exception — site 7 is not a comment-only edit.** `previouslyEnclosingBoundRefused` is a `private
val` field *name* (declaration at `:72`, reused at `:221` and `:236`). The `kettle-code-comment-hygiene`
skill's grep/diff verification ("comment-only edits leave assertions and code lines byte-identical") does
not apply to this one site — it needs its own rename task (e.g. to `enclosingBoundRefusalTargets` or
similar, dropping "previously"), and the plan's before/after diff check for this one file must allow exactly
the 3 identifier-occurrence lines to change, not just comment/KDoc lines. All 14 other sites are pure
comment or string-literal text edits.

**`MultiFileClassGroundTruthTest.kt` also has 4 more "POST-FIX" uses** at the current `:415, :431, :436,
:445, :448` not cited by the audit (`POST-FIX PINNED`, etc.) — these share the same "POST-FIX" label shape as
sites 10/11 but were not included in the audit's 15-site count. Flag for the planner: either sweep the whole
file's "POST-FIX" vocabulary in the same pass (more consistent, slightly larger diff) or touch only the
exact 2 cited lines (matches the audit's count exactly, smaller/safer diff). Recommend sweeping the whole
file in one pass once it's open for editing anyway, and recording the extra sites as a deliberate scope
widening in the plan (not a silent scope creep) — the file's "zero GSD-citation/history-phrase" grep gate
should cover the whole file regardless.

**`ShadowMavenRepoProbeTest.kt`'s "phase 1"/"phase 2" (sites 5-6, 10 locations) need a planner decision.**
Success Criterion 5's grep ("GSD phase/plan/requirement-ID citation strings... returns zero matches") is
almost certainly written against a real-roadmap-phase pattern (`Phase \d+` with a number that corresponds to
an actual roadmap phase, or an `ABC-NN` requirement ID) — `"phase 1"`/`"phase 2"` here are local two-stage
experiment labels (cold run vs. warm run) and most likely already pass a strict version of that grep
(assuming the grep does not also match bare lowercase "phase N" with no roadmap-phase meaning). The audit
still names them a "worst offender" purely because of the confusing visual juxtaposition with sites 1-4's
*real* phase-28 citations in the neighboring file. Recommend renaming to something unambiguous (e.g. "cold
run"/"warm run" or "stage 1 (cold)"/"stage 2 (warm)") even though it may not be strictly required by the
literal grep gate — cheap, removes the stated confusion, and is a comment/string-literal-only change
(message strings in `assertTrue`/`appendLine` calls, not identifiers). State this as an explicit choice in
the plan rather than leaving the grep's literal pass/fail as the only signal of "done."

### Scope overlap check

None of COMMENT-01's 7 files overlap with DEDUP-05/06's 5 build-script files, BUILD-01's
`buildSrc/DeriveKettleJar.kt`, or HELPER-01's `FunctionMapping.kt`. All 5 requirements can run as fully
parallel plans **except** that DEDUP-05 and DEDUP-06 most likely both add a new extension function to the
*same* file (`buildSrc/src/main/kotlin/KettleGradleHelpers.kt` — see design below), and BUILD-01 touches
`buildSrc/src/main/kotlin/DeriveKettleJar.kt` in the same module. Running DEDUP-05/DEDUP-06/BUILD-01 as three
separately-parallel agents risks two of them editing `KettleGradleHelpers.kt` at the same time in a shared
worktree. Given how small all three are (a few lines each), combine them into **one** plan rather than
parallelize within `buildSrc`.

## Design: the two new `buildSrc` helpers

`buildSrc/src/main/kotlin/KettleGradleHelpers.kt` is the established home for this kind of shared Gradle
logic — every existing helper in it (`detachedJarProbe`, `kettleConsumerTool`, `resolvableProbe`,
`registerPurityGate`, `findTypedProperty`) is a plain `fun Project.foo(...): T` extension function, called
directly from each module's `build.gradle.kts`. There is **no** precompiled convention-plugin (`id("kettle.foo")`)
pattern anywhere in this repo — `buildSrc/build.gradle.kts` applies only `kotlin-dsl` with no
`gradlePlugin { plugins { ... } }` block. Match the established idiom exactly; do not introduce a
convention-plugin mechanism for this phase.

**DEDUP-05** (configures the existing `test` task, not a new task — use `tasks.named<Test>("test")`, not
`tasks.register`):
```kotlin
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.named

/**
 * Class-level JUnit5 parallelism: different test classes run concurrently, methods within one class stay
 * on that class's own thread. Not applied to kettle-gradle-plugin, kettle-testkit, or
 * kettle-compiler-plugin, which stay sequential.
 */
fun Project.enableJUnit5ClassLevelParallelism(): TaskProvider<Test> = tasks.named<Test>("test") {
    useJUnitPlatform()
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
}
```
Call site in each of the 3 build scripts: replace the 10-line block with `enableJUnit5ClassLevelParallelism()`.
`kettle-metadata-frontend`'s 4 later, unrelated `tasks.test { ... }` blocks are untouched and still apply
(Gradle accumulates configuration actions on the same task).

**DEDUP-06** (a plain value-returning helper, matching the `kettleConsumerTool()` idiom exactly):
```kotlin
import org.gradle.api.provider.Provider
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.jvm.toolchain.JavaToolchainService

/** The JDK 21 launcher [DeriveKettleJar] runs ConsumerMain under, shared by both derive-jar tasks. */
fun Project.jdk21Launcher(): Provider<JavaLauncher> =
    extensions.getByType(JavaToolchainService::class.java).launcherFor {
        languageVersion.set(JavaLanguageVersion.of(21))
    }
```
(`javaToolchains` inside a `build.gradle.kts` is a Kotlin-DSL-generated accessor for
`project.extensions.getByType(JavaToolchainService::class.java)`; from a `buildSrc` extension function there
is no such generated accessor, so look it up explicitly — verify the exact accessor name compiles against
the Gradle version pinned in this repo before finalizing, since Gradle has at times exposed this as a
project extension property instead.) Call site in both build scripts: `launcher.set(jdk21Launcher())`.

**BUILD-01:** add `@CacheableTask` directly above `abstract class DeriveKettleJar` in
`buildSrc/src/main/kotlin/DeriveKettleJar.kt` (import `org.gradle.api.tasks.CacheableTask`). No other change
needed — every property is already annotated correctly.

## Gate module closure (correct the roadmap's cited set)

Success Criterion 6 names 4 modules: `buildSrc`, `kettle-mapper`, `kettle-gradle-plugin`, `kettle-testkit`.
Re-derived fresh from every `build.gradle.kts`'s `project(":...")` declarations (matching the Phase 126/127
precedent of never trusting a roadmap-cited module list without re-measuring), this **undercounts**:

- **DEDUP-05** touches `kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`'s own `build.gradle.kts`
  only (a `tasks.test { }` config change affects nothing outside that module — no downstream module reads
  another module's test-task configuration). `kettle-metadata-frontend` and `kettle-model` are **missing**
  from the cited set.
- **DEDUP-06** + **BUILD-01** touch `kettle-runtime`, `kettle-coroutines-runtime`'s own `build.gradle.kts`
  plus `buildSrc/DeriveKettleJar.kt`. `kettle-runtime` and `kettle-coroutines-runtime` are **missing** from
  the cited set.
- **HELPER-01** is the one requirement that changes real production code
  (`kettle-mapper/src/main/kotlin/.../FunctionMapping.kt`), so — matching Phase 126/127's own standing
  practice of re-deriving the full downstream closure, not assuming a fixed list — everything that depends
  on `kettle-mapper`'s compiled classes needs the same before/after proof: direct dependents
  `kettle-tasty-emitter`, `kettle-consumer`, `kettle-testkit` (confirmed via `project(":kettle-mapper")`
  grep), and their own further dependents `kettle-compiler-plugin` and `kettle-gradle-plugin` (confirmed via
  `project(":kettle-testkit")`/`project(":kettle-consumer")` grep). `kettle-tasty-emitter`,
  `kettle-consumer`, and `kettle-compiler-plugin` are **missing** from the cited set.
- **COMMENT-01** touches only test sources in `kettle-gradle-plugin` and `kettle-testkit` (already in the
  cited set) — no production code, so no further downstream propagation from this requirement.

**Corrected full closure:** `buildSrc`, `kettle-mapper`, `kettle-metadata-frontend`, `kettle-model`,
`kettle-runtime`, `kettle-coroutines-runtime`, `kettle-gradle-plugin`, `kettle-testkit`,
`kettle-tasty-emitter`, `kettle-consumer`, `kettle-compiler-plugin` — 10 real Gradle test modules plus
`buildSrc` (no test source set of its own; verify via a successful `./gradlew :kettle-runtime:deriveStdlibJar`/
`:kettle-coroutines-runtime:deriveCoroutinesJar` run instead, per BUILD-01's own gate above). This is more
than double the roadmap's cited 4. Not every module needs the *same depth* of proof, though:
`kettle-metadata-frontend`/`kettle-model`/`kettle-runtime`/`kettle-coroutines-runtime` only need their own
test suite re-run (their build-script edit is self-contained, no downstream reach), while `kettle-mapper`'s
HELPER-01 change is the one that needs the wide downstream sweep. State this module list explicitly in the
plan's closing-gate task rather than re-deriving it ad hoc at gate time (the research already did the
`project(":...")` grep); flag the roadmap's own Success Criterion 6 for a "Corrected" annotation at closure,
matching Phase 126/127's own precedent for fixing an under-measured citation.

Scala leg: confirmed single-leg, `kettleScalaLtsVersion=3.9.0` / `kettleScalaLatestVersion=3.9.0` in
`gradle.properties` — unchanged since the 2026-10-02 collapse. Run only the default leg, no
`-PscalaTestVersion=` override.

## Suggested `--tests` globs per requirement

- **HELPER-01**: `./gradlew :kettle-mapper:test --tests "*OperatorAliasMappingTest*" --rerun` — the exact
  test is `` fun `an operator unaryMinus function's alias is declared with NO parameter clause -- Scala's prefix-unary convention`() `` in `kettle-mapper/src/test/kotlin/dev/kettle/mapper/OperatorAliasMappingTest.kt`.
  Also re-run `ExtensionOperatorAliasMapperTest`, `JvmNameAlternateMemberTest`, `JvmAbiFactMappingTest`
  (all reference `OPERATOR_ALIAS_MAP`/alias logic in `kettle-mapper`), plus the full `kettle-mapper` suite
  before closing (matching the established "targeted commit, full suite at wave end" discipline).
- **BUILD-01**: no dedicated test exists; verify with a real `./gradlew :kettle-runtime:deriveStdlibJar
  --build-cache` (expect `(no cache entry)` / normal execution on a clean checkout, then a second
  `--rerun-tasks` run still MISSES since inputs are unchanged — the behavior change to prove is cache
  *storage*, confirmed by clearing `~/.gradle/caches/build-cache-1` or using a fresh `--build-cache
  --project-cache-dir` location, running once, then running again and grepping the task outcome for
  `FROM-CACHE`) plus the same for `kettle-coroutines-runtime:deriveCoroutinesJar`.
- **DEDUP-05/06**: `./gradlew :kettle-mapper:test :kettle-metadata-frontend:test :kettle-model:test
  :kettle-runtime:test :kettle-coroutines-runtime:test --rerun` (five separate `--rerun` invocations per the
  `kettle-gradle-build-hygiene` skill's "one module per `--rerun`" rule) — compare JUnit XML per-testcase
  counts before/after; the whole point is that these counts are *unaffected* by a build-script-only change.
- **COMMENT-01**: `./gradlew :kettle-gradle-plugin:test --tests "*MillClasspathOverrideProbeTest*"
  --tests "*ShadowMavenRepoProbeTest*" --rerun` and `./gradlew :kettle-testkit:test --tests
  "*Http4kConsumerProofTest*" --tests "*MultiFileClassGroundTruthTest*" --tests "*CoreSurfaceProofTest*"
  --tests "*ConsumerJarProofTest*" --tests "*KotlinxDatetimeConsumerProofTest*" --rerun`.

## Architecture Patterns

### `buildSrc` convention idiom (already established, do not deviate)
Plain `fun Project.helperName(...): T` extension functions in `KettleGradleHelpers.kt`, called positionally
from each `build.gradle.kts`. No precompiled script plugins (`id("kettle.foo")`), no `gradlePlugin { }`
block in `buildSrc/build.gradle.kts`.

### `is*` extension-property idiom (already established, do not deviate)
One-line KDoc (`/** True when ... */`) directly above a one-line `val Receiver.isX: Boolean get() = ...`.
Visibility matches the narrowest scope that compiles (`internal` when shared module-wide, `private` when
single-use in one file — this phase's new property is single-use, so `private`).

## Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Shared Gradle test-task config across modules | A new precompiled convention plugin (`id("kettle.junit5-parallel")`) | A plain `Project` extension function in the existing `KettleGradleHelpers.kt` | Matches the repo's one and only established pattern (`registerPurityGate`, `kettleConsumerTool`, etc.); a new plugin mechanism for one 8-line block is unjustified complexity |
| JDK 21 launcher resolution | A hand-rolled `JavaLauncher` lookup via `javaToolchains.launcherFor` repeated per call site | One shared `jdk21Launcher()` extension, called from both sites | The exact bug DEDUP-06 exists to fix — don't reintroduce the duplication one level removed |
| Verifying `@CacheableTask` is safe to add | A new unit test harness for `buildSrc` (none exists) | A real Gradle `--build-cache` run before/after, per the existing `kettle-gradle-build-hygiene` skill's "Configuration cache"/fresh-verification discipline | `buildSrc` has no test source set; inventing one for a single annotation is out of scope |

## Common Pitfalls

### Pitfall 1: Trusting the roadmap's cited line numbers
**What goes wrong:** `HELPER-01`'s `:615` and 3 of `COMMENT-01`'s 15 sites (`:432→:423`, `:460→:451`,
`:159,176→:147,164`) have drifted since the roadmap was written (Phases 123-127 all landed commits touching
nearby files/same-directory siblings since).
**Why it happens:** The roadmap and its underlying audits were written before several later phases' edits.
**How to avoid:** Re-`grep` every cited site against current HEAD before writing a plan's exact line number;
this research already did so for all 15+4 sites above — reuse those numbers, don't re-trust the roadmap's.
**Warning signs:** A line that doesn't contain the cited text when read.

### Pitfall 2: Treating all 15 COMMENT-01 sites as comment-only
**What goes wrong:** Site 7 (`Http4kConsumerProofTest.kt`'s `previouslyEnclosingBoundRefused` field name)
is an identifier, not a comment — a comment-only `git diff -U0` verification (per
`kettle-code-comment-hygiene`'s own verification step) will correctly flag this site's diff as containing a
non-comment line, and an executor might wrongly "fix" that by reverting the rename rather than recognizing
it needs a separate allowance.
**Why it happens:** The requirement text says "comment hygiene" throughout; one of the 15 "comment" sites is
actually a naming-hygiene site that leaked into the same audit list because the name itself narrates history.
**How to avoid:** Give this one site its own task/commit, explicitly scoped as "identifier rename, not
comment-only," with its own before/after test proof (same test file, same assertions, only the 3
occurrences of the old name replaced).
**Warning signs:** A comment-only diff check failing on a line with no `//` or `/* */`.

### Pitfall 3: Two parallel agents editing `KettleGradleHelpers.kt` at once
**What goes wrong:** DEDUP-05 and DEDUP-06 each add a new top-level function to the same file; running them
as two fully-parallel plan executions in a shared worktree risks a lost edit or a merge conflict.
**Why it happens:** Both requirements' natural home is the same existing helper file.
**How to avoid:** Combine DEDUP-05 + DEDUP-06 + BUILD-01 into one plan (all three are small and all three
touch `buildSrc`), or if split, serialize them (never run concurrently in the same worktree).
**Warning signs:** A `git status` showing the same file modified by two different in-flight plan branches.

## Validation Architecture

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5 (`junit.jupiter`), via Gradle's `useJUnitPlatform()` |
| Config file | Each module's own `build.gradle.kts` `tasks.test { }` block (no central JUnit config file) |
| Quick run command | `./gradlew :MODULE:test --tests "*ClassName*" --rerun` |
| Full suite command | `./gradlew :MODULE:test --rerun` (per module; no single whole-repo task is used for phase gates — see "Gate module closure" above for the exact module list) |

### Phase Requirements → Test Map
| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|--------------------|-------------|
| DEDUP-05 | `tasks.test` parallelism config unchanged after consolidation | integration (whole-module suite, config-only) | `./gradlew :kettle-mapper:test :kettle-metadata-frontend:test :kettle-model:test --rerun` | ✅ (existing suites) |
| DEDUP-06 | `deriveStdlibJar`/`deriveCoroutinesJar` still resolve a JDK 21 launcher | integration (task execution) | `./gradlew :kettle-runtime:deriveStdlibJar :kettle-coroutines-runtime:deriveCoroutinesJar --rerun` | ✅ (existing tasks) |
| BUILD-01 | `DeriveKettleJar` task now cacheable | manual-only (no automated cache-hit test exists) | `./gradlew :kettle-runtime:deriveStdlibJar --build-cache` (run twice, grep outcome) | ❌ Wave 0 — no `buildSrc` test harness exists; manual Gradle-console verification is the only practical check given the module's size |
| HELPER-01 | Unary-alias detection behavior unchanged | unit | `./gradlew :kettle-mapper:test --tests "*OperatorAliasMappingTest*" --rerun` | ✅ |
| COMMENT-01 | Touched test files' assertions/behavior byte-identical | unit/integration (comment-only diff + suite re-run) | `./gradlew :kettle-gradle-plugin:test --tests "*MillClasspathOverrideProbeTest*" --tests "*ShadowMavenRepoProbeTest*" --rerun` + the 5 `kettle-testkit` classes listed above | ✅ |

### Sampling Rate
- **Per task commit:** the targeted `--tests` glob for that requirement (above).
- **Per wave merge:** the full suite for every module in the corrected closure (see "Gate module closure").
- **Phase gate:** full suite green (byte-identical per-testcase, two-detached-worktree before/after, per the
  `kettle-gradle-build-hygiene` skill's standing phase-gate discipline) before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] No automated cache-hit/cache-miss test exists for any `buildSrc` custom task — BUILD-01's proof stays
  manual-only (a real `--build-cache` run, twice, console-grepped). Not worth building a `buildSrc` test
  harness for one annotation; state this as an accepted manual-verification gap in the plan, not a silent
  omission.
- [ ] No existing test specifically pins "comment count/length" — COMMENT-01's own gate is the grep-for-
  citation-strings check (Success Criterion 5) plus the existing suites' unchanged pass/fail/skip counts,
  not a new test. No gap here; this is COMMENT-01's intended verification shape, matching every prior
  v0.19/v0.20 comment-cleanup phase's own precedent (Phase 121, Phase 126/127's own citation-cleanup work).

*(Everything else: existing test infrastructure covers all phase requirements.)*

## Open Questions

1. **Does `javaToolchains` resolve the same way inside a `buildSrc` extension function as inside a
   `build.gradle.kts` script?**
   - What we know: `javaToolchains` in a `.gradle.kts` script is a Kotlin-DSL-generated accessor backed by
     `project.extensions.getByType(JavaToolchainService::class.java)`.
   - What's unclear: whether that exact accessor name/shape is also auto-generated for `buildSrc`'s own
     `.kt` sources (unlikely — accessor generation is a `.gradle.kts`-script-specific DSL feature) or needs
     the explicit `extensions.getByType(...)` call shown in the design above.
   - Recommendation: the plan's first task should compile the helper against this repo's actual pinned
     Gradle version before writing the two call sites, and adjust the exact API call if the DSL accessor
     doesn't resolve as written.

2. **Should `ShadowMavenRepoProbeTest.kt`'s "phase 1"/"phase 2" (10 locations) be renamed even though they
   may already pass the literal SC5 grep?**
   - What we know: these are local two-stage experiment labels, not real roadmap-phase citations; the audit
     still flags them as confusing due to proximity to real "Phase 28" citations in the sibling file.
   - What's unclear: whether Success Criterion 5's exact grep pattern would flag bare "phase 1"/"phase 2"
     as a false-positive "citation."
   - Recommendation: rename them anyway (cheap, removes the stated confusion, string-literal-only change);
     state this as a deliberate choice in the plan, independent of whatever the literal grep does.

3. **Should `MultiFileClassGroundTruthTest.kt`'s other 4 uncited "POST-FIX" sites (`:415,431,436,445,448`)
   be swept in the same pass as the 2 cited sites (`:423,451`)?**
   - What we know: same "POST-FIX" label shape, same file, not counted in the audit's 15-site total.
   - What's unclear: whether widening scope here contradicts the phase's own "15 cited sites" framing.
   - Recommendation: sweep the whole file's "POST-FIX" vocabulary once it's open for editing anyway, and
     record the extra 4 sites as a deliberate, disclosed scope widening (not silent creep) in the plan/
     closing summary — matching how prior phases (126/127) handled similarly-shaped same-file extras.

## Sources

### Primary (HIGH confidence — direct repo measurement)
- `kettle-mapper/build.gradle.kts`, `kettle-metadata-frontend/build.gradle.kts`, `kettle-model/build.gradle.kts` — read in full, diffed byte-for-byte
- `kettle-runtime/build.gradle.kts`, `kettle-coroutines-runtime/build.gradle.kts` — read in full
- `buildSrc/src/main/kotlin/DeriveKettleJar.kt`, `buildSrc/src/main/kotlin/KettleGradleHelpers.kt`, `buildSrc/build.gradle.kts` — read in full
- `kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt` lines 575-624 — read in full
- `kettle-util/src/main/kotlin/dev/kettle/util/NonEmptyString.kt`, `kettle-model/.../Scala3Tree.kt:358-361`, `kettle-tasty-emitter/.../AsmBytecodeHelpers.kt:13-18`, `kettle-metadata-frontend/.../AsmAccessFlags.kt:8-16` — read for house-style precedent
- All 15 COMMENT-01 sites plus 4 uncited extras — read/grepped directly against current HEAD
- `.planning/research/v0.20-cleanup-audit-A.md` §2-3 (full 15-site list, DEDUP-05/06 citations)
- `.planning/research/v0.20-test-speed-followup.md` lines 108-132 (BUILD-01's own prior finding)
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md` Phase 126/127/128 sections, `.planning/STATE.md` frontmatter `status` field (Phase 127 closure entry)
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` (incl. `references/citation-cleanup-examples.md`), `.claude/skills/kettle-code-comment-hygiene/SKILL.md`, `.claude/skills/kotlin-extract-helper-zero-behavior-change/SKILL.md`, `.claude/skills/kettle-kotlin-idiom-helpers/SKILL.md`, `.claude/skills/kettle-test-authoring/SKILL.md` — read in full
- `gradle.properties` lines 15-19 (Scala leg confirmation)
- `project(":...")` dependency grep across every `build.gradle.kts` (gate-closure derivation)

### Secondary / Tertiary
- None — no WebSearch or Context7 lookup was needed; this phase is a pure internal-repo refactor with zero
  external-library surface.

### Note on missing skill reference
The task prompt named a skill `kotlin-no-indirection-wrappers` as relevant reading. That skill does **not**
exist in this repo's `.claude/skills/` (confirmed by directory listing and a recursive filename search for
"indirection"/"wrapper"). The closest, actually-existing skill is `kettle-kotlin-idiom-helpers`, which itself
references `kotlin-no-indirection-wrappers` once (for an unrelated ASM-visitor-wrapper topic) — that
reference appears to point at a skill that was removed or renamed without updating the cross-reference.
Flag this for whoever maintains the skills directory; it did not block this research (no indirection-wrapper
decision is needed for this phase's 5 requirements).

## Metadata

**Confidence breakdown:**
- Standard stack: N/A — no external library/framework surface in this phase
- Architecture (buildSrc idiom, `is*` extension-property idiom): HIGH — both directly measured from multiple
  existing in-repo examples, not inferred
- Pitfalls: HIGH — all three are directly observed drift/shape findings from this research's own measurement,
  not speculative

**Research date:** 2026-11-06
**Valid until:** This is a fast-moving file (FunctionMapping.kt and the testkit consumer-proof tests have
been touched by nearly every recent phase) — re-verify every cited line number immediately before planning
if more than a few days pass, and definitely re-verify if any other phase lands a commit touching
`FunctionMapping.kt`, `KettleGradleHelpers.kt`, or the 7 COMMENT-01 files in the interim.
