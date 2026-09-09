# 25-GATE-EVIDENCE — Phase 25's Closing Gate (SHARE-01 / SHARE-02 / SHARE-03)

**Date:** 2026-09-07

This is Phase 25's designated closing-plan gate (25-03), backing the ONLY requirement ticks of this phase
— **SHARE-01, SHARE-02, SHARE-03** — per `.planning/ROADMAP.md`'s "### Phase 25: Shared Consumer-Support
Extraction" section (its 4 Success Criteria) and this plan's frontmatter `requirements: [SHARE-01,
SHARE-02, SHARE-03]`.

Every command below was run against the working tree at `b301ddd` (25-03 Task 1's refactor commit),
strictly sequentially — never two `./gradlew` invocations concurrently (documented 08-05/08-10
nested-`GradleRunner` + in-process-scalac hazard). `./gradlew --status` showed only IDLE/STOPPED daemons
before each invocation.

**Phase-base commit:** `8645f997d9fc69a596c867c2ee1d0bdce04938e1` (`8645f99`, "docs: create milestone v1.3
roadmap") — the parent of `8b13bab` ("docs(25): phase context — Shared Consumer-Support Extraction"), which
is the first Phase-25 commit. Every commit from `8b13bab` to `8645f99..HEAD` before the first code commit
(`383018c`, 25-01) is planning-docs-only.

**Result:** `:kettle-consumer-support:build` green (19 tests, 0/0); the FULL existing
`:kettle-gradle-plugin` suite green after the refactor (`BUILD SUCCESSFUL in 8m 11s`, 10 classes / 30
tests / 0 failures / 0 errors — zero regression); all four purity gates green; the frozen five-module
`src/main` boundary proven byte-unchanged across the whole phase.

---

## ROADMAP Success Criterion 1 — a new `kettle-consumer-support` module: the jar classifier + a derived-jar cache-key/path helper, each with real-jar-fixture unit tests (not mocks)

> "A new `kettle-consumer-support` module exists, containing the jar classifier
> (`carriesKotlinMetadata`/`isKotlinRuntimeJar`, hoisted out of `kettle-gradle-plugin`) and a derived-jar
> cache-key/path helper keyed on `(jarContentHash, kettleVersion, scalaVersion)`, each with its own unit
> test suite exercised against real jar fixtures, not mocks."

**Module:** `kettle-consumer-support` (25-01) — `settings.gradle.kts` `include(...)`, root
`build.gradle.kts` `publishableModules`, own `build.gradle.kts` applying only `org.jetbrains.kotlin.jvm` +
`jvmToolchain(21)`, ZERO `project(...)` dependencies, `checkConsumerSupportPurity` wired into `check`.

**Classifier:** `dev.kettle.consumer.support.KotlinJarClassifier` (25-01) — `carriesKotlinMetadata(File)`
(the `kotlin/Metadata` constant-pool byte-scan) + `isKotlinRuntimeJar(File)` (the three-signal denylist:
filename prefix OR `Kotlin-Runtime-Component:` manifest line OR `META-INF/kotlin-stdlib*.kotlin_module`
entry). A verbatim hoist of `KettleDerivedJarTransform`'s companion — 7 filename prefixes + the marker +
the 3 manifest/module constants byte-identical to what shipped against real Arrow / real kotlin-stdlib in
v1.2 (24-03).

**Cache-key/path helper:** `dev.kettle.consumer.support.DerivedJarCache` (25-02) — `lookup(hash,
kettleVersion, scalaVersion): File?` / `store(...): File`, private `entryFile(...)` computing
`$jarContentHash-$kettleVersion-$scalaVersion.jar`, companion `contentHash(File)` (streaming SHA-256 hex)
+ `defaultCacheRoot()` (`<user.home>/.kettle/consumer-cache`). Imports are `java.io.File` /
`java.nio.file.*` / `java.security.MessageDigest` only — zero build-tool types.

**`./gradlew :kettle-consumer-support:test :kettle-consumer-support:checkConsumerSupportPurity
--rerun-tasks` — `BUILD SUCCESSFUL` (5 actionable tasks: 5 executed, forced fresh — not cache-served).**
On-disk XML at `kettle-consumer-support/build/test-results/test/`:

| Suite | tests | skipped | failures | errors |
|---|---|---|---|---|
| `KotlinJarClassifierTest` | 11 | 0 | 0 | 0 |
| `DerivedJarCacheTest` | 8 | 0 | 0 | 0 |
| **Total** | **19** | **0** | **0** | **0** |

`KotlinJarClassifierTest`'s 11 cases each build their own jar in a `@TempDir` via `ZipOutputStream` — no
mocks: `isKotlinRuntimeJar true on filename prefix alone`, `... on Kotlin-Runtime-Component manifest line
alone`, `... on kotlin_module entry alone`, `... false for real-shaped Arrow jar name even when it carries
kotlin Metadata`, `... false for scala3-library jar name`, `... false for a non-existent file`;
`carriesKotlinMetadata true when a class references kotlin Metadata`, `... false for a pure-Java jar`, `...
false for a jar with no class entries`, `... ignores directory entries`, `... false for a non-existent
file`.

---

## ROADMAP Success Criterion 2 — the Gradle transform calls into `kettle-consumer-support` for classification instead of a private duplicate (cache-key half satisfied by REUSABILITY, not Gradle adoption)

> "`kettle-gradle-plugin`'s consumer-side artifact transform calls into `kettle-consumer-support` for both
> classification and cache-key logic instead of its own private, previously-duplicated implementation."

**Classification — delegated (25-03 Task 1).**
`grep -n "KotlinJarClassifier" kettle-gradle-plugin/src/main/kotlin/dev/kettle/gradle/consumer/KettleDerivedJarTransform.kt`:

```
3:import dev.kettle.consumer.support.KotlinJarClassifier
81:        // MRJAR, so it would otherwise pass KotlinJarClassifier.carriesKotlinMetadata below and be sent to
86:        if (KotlinJarClassifier.isKotlinRuntimeJar(input)) {
101:        if (!KotlinJarClassifier.carriesKotlinMetadata(input)) {
```

`transform()`'s two guards (Pitfall-D runtime-jar pass-through at line 86, no-`@Metadata` no-op at line
101) now call the shared object. `grep -cE 'private fun carriesKotlinMetadata|private fun
indexOfBytes|fun isKotlinRuntimeJar|KOTLIN_RUNTIME_JAR_NAME_PREFIXES|KOTLIN_METADATA_MARKER|ZipFile'
KettleDerivedJarTransform.kt` → **`0`**. The `companion object` now holds ONLY:

```
118:    companion object {
119:        const val CONSUMER_MAIN_CLASS: String = "dev.kettle.consumer.ConsumerMain"
120:    }
```

The whole file shrank 91 → 0 net classifier lines (`git diff --stat`: `KettleDerivedJarTransform.kt | 91
+--------`). No dead duplicate anywhere.

`grep -c 'project(":kettle-consumer-support")' kettle-gradle-plugin/build.gradle.kts` → `1`
(`implementation(project(":kettle-consumer-support"))`); `grep -c ':kettle-consumer-support'` → `2`
(dependency + `:kettle-consumer-support` added to `kettleTestRepoPublishTasks` so the functional tests'
by-coordinate `dev.kettle` resolution still works).

**Cache-key half — satisfied by REUSABILITY, NOT by Gradle adoption.** Per `25-CONTEXT.md`'s locked
decision, `kettle-gradle-plugin` deliberately keeps using Gradle's own `@CacheableTransform` +
`PathSensitivity.NONE` + `@Input kettleVersion`/`scalaVersion` cache. There is NO extractable
"previously-duplicated" cache-key code in the transform to replace — the `@CacheableTransform` machinery is
Gradle-internal, not Kettle code. Wiring `DerivedJarCache` into the Gradle path would be a *regression risk*
against SHARE-03's zero-regression bar for zero benefit (Gradle's transform-level cache is strictly
better). The shared `DerivedJarCache` exists FOR the tools that lack a native equivalent (sbt 1.x,
scala-cli — SHARE-02's own scope wording), and its correctness as a genuinely reusable, build-tool-free
format is proven by SC4's real on-disk round-trip test below, not by Gradle wiring it in.

---

## ROADMAP Success Criterion 3 — the full existing `kettle-gradle-plugin` suite passes unmodified after the refactor: zero regression (SHARE-03)

> "`kettle-gradle-plugin`'s full existing test suite — including the v1.2 rung-3 Gradle consumer tests and
> the real-Arrow CVALID-01/02 tests — passes unmodified after the refactor: zero regression."

**`./gradlew :kettle-gradle-plugin:test --rerun` (forced full re-execution, run STRICTLY alone) —
`BUILD SUCCESSFUL in 8m 11s`** (57 actionable tasks: 30 executed, 27 up-to-date). On-disk XML at
`kettle-gradle-plugin/build/test-results/test/`, **10 classes / 30 tests / 0 failures / 0 errors**:

| Class | tests | failures | errors |
|---|---|---|---|
| `ArrowTransformAcceptanceTest` | 1 | 0 | 0 |
| `ConsumerTransformAcceptanceTest` | 1 | 0 | 0 |
| `ConsumerTransformCachingTest` | 4 | 0 | 0 |
| `ConsumerTransformSanityProbeTest` | 1 | 0 | 0 |
| `ConsumerTransformSubstitutionControlTest` | 1 | 0 | 0 |
| `ConsumerTransformVerificationTest` | 1 | 0 | 0 |
| `KettleGradlePluginFunctionalTest` | 5 | 0 | 0 |
| `KettleGradlePluginTest` | 5 | 0 | 0 |
| `ScalaConsumerDependencyTest` | 5 | 0 | 0 |
| `StdlibPassThroughTest` | 6 | 0 | 0 |
| **Total** | **30** | **0** | **0** |

The only test-source change this phase (`StdlibPassThroughTest.kt | 11 +-`) is mechanical: `import
dev.kettle.consumer.support.KotlinJarClassifier` added, 5 in-process
`KettleDerivedJarTransform.isKotlinRuntimeJar(...)` call sites → `KotlinJarClassifier.isKotlinRuntimeJar(...)`.
The load-bearing nested-`GradleRunner` test (`transform on a real kotlin-stdlib jar in a real nested build
passes it through byte-identical and compileScala still succeeds`) is otherwise untouched and PASSED — the
real stdlib SHA-256 pass-through still holds through the delegated classifier. `ArrowTransformAcceptanceTest`
(real published `io.arrow-kt:arrow-core` end-to-end), `ScalaConsumerDependencyTest` (real scalac +
executed program), and every `ConsumerTransform*` test PASSED unmodified.

---

## ROADMAP Success Criterion 4 — the shared cache format exercised by a real on-disk write-then-read round-trip, build-tool-independent

> "The shared cache format `(jarContentHash, kettleVersion, scalaVersion) → derivedJarPath` is exercised
> by a real on-disk write-then-read round-trip test, independent of any specific build tool, proving it is
> genuinely reusable by sbt/scala-cli (which lack their own native content-hash cache equivalent)."

**Test class:** `DerivedJarCacheTest` (25-02) — 8 `@Test` methods, each against a genuine JUnit `@TempDir`
directory as the cache root (a real directory on disk, never an in-memory FS or double). From the fresh
`--rerun-tasks` XML above (`tests="8" failures="0" errors="0"`):

| Test | What it proves |
|---|---|
| `store then lookup returns the same path with identical bytes` | the SHARE-02 round-trip bar: `store()` → `lookup()` hits, same absolute path, byte-for-byte identical payload |
| `lookup is a miss before any store` | clean miss, no false positive |
| `a different scalaVersion is a miss` | the `scalaVersion` key axis genuinely participates |
| `a different kettleVersion is a miss` | the `kettleVersion` key axis genuinely participates |
| `a different jarContentHash is a miss` | the `jarContentHash` key axis genuinely participates |
| `store is idempotent for the same key` | second write wins; exactly one `*.jar` in the root; zero `*.tmp` left behind (temp-then-`ATOMIC_MOVE`) |
| `contentHash is a stable 64-char lowercase hex of the file bytes` | `contentHash` stable + `Regex("[0-9a-f]{64}")`; identical bytes → identical hash; one flipped byte → different hash |
| `defaultCacheRoot is under user home and not a Gradle location` | default root is `<user.home>/.kettle/consumer-cache`, not a build-tool location |

No build-tool involvement anywhere in `DerivedJarCache` or its test (`grep -Ec 'import.*(gradle|sbt|mill)'`
→ `0`). All three key axes independently proven to flip hit→miss — a broken key omitting any axis would
have shown a false hit on test 3, 4, or 5. This is the falsifiable proof that the format is genuinely
reusable by Phases 27 (sbt) and 28 (Mill) directly.

---

## Boundary + carried-forward

### Frozen five-module `src/main` boundary — proven byte-unchanged the WHOLE phase, NO exception

`8645f99` (`8b13bab^`) opens Phase 25's history; `8b13bab` is the first Phase-25 commit (`docs(25): phase
context`).

```
$ git diff --stat 8645f99..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' \
      'kettle-tasty-emitter/src/main/*' 'kettle-metadata-frontend/src/main/*' 'kettle-consumer/src/main/*'
(completely empty)
```

`kettle-model` / `kettle-mapper` / `kettle-tasty-emitter` / `kettle-metadata-frontend` / `kettle-consumer`
`src/main` are ALL byte-unchanged across the entire phase. There is NO pre-blessed pickler-boundary
exception this milestone (matching v1.2 Phases 23-24's precedent, stricter than Phase 20-22). Every new
delivery layer only ever invokes `kettle-consumer` as an out-of-process CLI.

### Full non-planning change surface this phase

```
$ git diff --stat 8645f99..HEAD -- . ':!.planning'
 build.gradle.kts                                            |   4 +
 kettle-consumer-support/build.gradle.kts                    |  66 ++++++
 .../dev/kettle/consumer/support/DerivedJarCache.kt          |  75 ++++++
 .../dev/kettle/consumer/support/KotlinJarClassifier.kt      |  91 +++++++
 .../dev/kettle/consumer/support/DerivedJarCacheTest.kt      | 137 +++++++++++
 .../dev/kettle/consumer/support/KotlinJarClassifierTest.kt  | 204 +++++++++++++++
 kettle-gradle-plugin/build.gradle.kts                       |   5 +
 .../gradle/consumer/KettleDerivedJarTransform.kt            |  91 +--------
 .../dev/kettle/gradle/StdlibPassThroughTest.kt              |  11 +-
 settings.gradle.kts                                         |   1 +
 10 files changed, 597 insertions(+), 88 deletions(-)
```

All new production code lives in the new `kettle-consumer-support` module; the only pre-existing-code edits
are the `KettleDerivedJarTransform.kt` net deletion (delegation + duplicate removal), the mechanical
`StdlibPassThroughTest.kt` import/call-site update, and 3 build-script lines (root `publishableModules`,
`settings.gradle.kts` `include`, `kettle-gradle-plugin` dependency + publish task).

### Purity gates — all green

```
$ ./gradlew :kettle-consumer:checkConsumerPurity :kettle-metadata-frontend:checkFrontendPurity \
      :kettle-model:checkModelPurity :kettle-consumer-support:checkConsumerSupportPurity --rerun-tasks
BUILD SUCCESSFUL in 13s
12 actionable tasks: 12 executed
```

All four executed (not up-to-date) and green. `checkConsumerSupportPurity` — the new module's own
four-classpath Gradle-API-artifact tripwire — joins `checkConsumerPurity` / `checkFrontendPurity` /
`checkModelPurity`. (`kettle-gradle-plugin` has no purity gate — it legitimately depends on the Gradle API.)

### Carried-forward partials — untouched this phase

Phase 25 built no new Kotlin fixture and touched no mapping logic, so v1.2's carried-forward partials
(EXTRACT-02's `PermittedSubclasses` capture-but-unconsumed; `MetadataTypeMapper.classifierRef`
nested-class-name dot-vs-`$` gap; the nested-plain-class `val`-accessor-name gap) all stay exactly as
v1.2 left them. None is a Phase 25 concern.

---

## Summary

- **SHARE-01** — `kettle-consumer-support` exists with `KotlinJarClassifier` (verbatim hoist, 11 real
  hand-built-jar tests) and `KettleDerivedJarTransform` now delegates both guards to it; the transform's
  private `carriesKotlinMetadata` / `indexOfBytes` / companion `isKotlinRuntimeJar` + 5 denylist constants
  are DELETED (`grep` → `0` residual). Zero dead duplicate.
- **SHARE-02** — `DerivedJarCache`, a Gradle-free `(jarContentHash, kettleVersion, scalaVersion)`-keyed
  on-disk cache (SHA-256 content-hash, temp-then-`ATOMIC_MOVE`), proven by 8 real `@TempDir` round-trip
  tests with each of the three key axes independently flipping hit→miss. Deliberately NOT wired into
  `kettle-gradle-plugin` (Gradle keeps its better transform-level cache); exists for Phases 27/28.
- **SHARE-03** — `./gradlew :kettle-gradle-plugin:test --rerun` `BUILD SUCCESSFUL in 8m 11s`, 10 classes /
  30 tests / 0 failures / 0 errors, forced fresh. Only mechanical test-import changes; every v1.2 rung-3
  consumer-transform test, the real-Arrow `ArrowTransformAcceptanceTest`, `ScalaConsumerDependencyTest`,
  and `StdlibPassThroughTest`'s load-bearing nested build all PASS unmodified. Zero regression.
- **Frozen five-module `src/main` boundary** — `git diff --stat 8645f99..HEAD` on all five paths
  COMPLETELY EMPTY. No pickler-boundary exception.
- All four purity gates green.

**SHARE-01, SHARE-02, and SHARE-03 are Validated by this evidence — see the `REQUIREMENTS.md` ticks 25-03
Task 3 makes.**
