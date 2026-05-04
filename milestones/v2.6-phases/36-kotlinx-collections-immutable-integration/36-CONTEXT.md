# Phase 36: kotlinx-collections-immutable Integration - Context

**Gathered:** 2026-05-04
**Status:** Ready for planning

<domain>
## Phase Boundary

Add `org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.4.0` (KCI) as the 5th production-scope jar. Mirror the existing 4-jar integration pattern (kotlin-stdlib + arrow-core + kotlinx-datetime + kotlinx-io). Validate ≥80 generated methods; verify the existing `kotlinJars` filter (`n.contains("kotlin")` at example/build.sbt:97-99) auto-picks-up the new jar; extend `internalPackages` (CodeGenerator.scala:25-31) to suppress `kotlinx/collections/immutable/implementations/` and `kotlinx/collections/immutable/adapters/` HAMT/CHAMP impl + adapter classes.

In scope:
- Add KCI dependency in `plugin % Test` and `example` compile scopes
- Extend `internalPackages` set
- Validate ≥80 generated methods; ≥1 method using `mutate { mutator -> Unit }` Function1 surface
- 0 compile errors on the 5-jar surface; existing 4-jar method counts unchanged

Out of scope (per REQUIREMENTS Out of Scope + STATE.md milestone-start lock):
- KCI runtime helper (`builderUse` ergonomics) — defer to v2.7+ on user feedback
- KCI → Scala persistent-collection bridge — collection conversion delegated to `scala.jdk.CollectionConverters`
- Suspend / Flow / serialization (separate v3+ milestones)
- 5-jar `MilestoneGateTest` extension (Phase 37)
- Per-jar avoidable-skip == 0 assertion for KCI (Phase 37)
- Total method-count gate ≥2040 (Phase 37)

</domain>

<decisions>
## Implementation Decisions

### Dependency declaration

**Locked decision:** Match existing 4-jar pattern verbatim. Add to `build.sbt`:
- `plugin % Test`: `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0" % Test` alongside existing kotlinx test deps (build.sbt:23-28).
- `example` compile scope: `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0"` alongside existing kotlinx prod deps (build.sbt:81-89).

KCI's only transitive dependency on JVM target is `kotlin-stdlib:2.1.20` — exact match to kettle's `kotlinVersion`. Zero coroutines / kotlin-reflect / atomicfu pull-in (verified via POM inspection in STACK.md research).

### kotlinJars filter (example/build.sbt:97-99)

**Locked decision:** No filter change. The substring filter `n.contains("kotlin")` already matches `kotlinx-collections-immutable-jvm-0.4.0.jar`. Verify post-merge by running `sbt example/generateKotlinExtensions` and asserting log output mentions 5 Kotlin jar(s) (was 4).

### internalPackages extension

**Locked decision:** Add two prefixes to `internalPackages` set in CodeGenerator.scala (currently lines 25-31, 5 entries):
- `kotlinx/collections/immutable/implementations/` — HAMT/CHAMP backing structures (PersistentVector, PersistentHashMapNode, etc.)
- `kotlinx/collections/immutable/adapters/` — internal adapter shims

These are KCI's "private impl" package convention (similar to `kotlin/jvm/internal/`). Do NOT generate extensions on internal-impl classes — they are unstable, undocumented, and frequently lambda-callable in ways that break compile-test. Filter at metadata-read time.

### File-naming convention

**Locked decision:** Generated extension files follow the existing `<jar-package>_extensions.scala` naming (e.g., `kotlin_collections_extensions.scala`, `arrow_core_extensions.scala`). KCI top-level extensions land in `kotlinx_collections_immutable_extensions.scala` (or split per sub-package per existing convention — `kotlinx_collections_immutable_extensions.scala` for the top-level `extensions.kt` facade is sufficient since KCI ships a single `ExtensionsKt` facade).

### mutate { } Function1 surface validation

**Locked decision:** Existing Function1 bridge (Phase 33 + carrying back) handles `mutate(mutator: (MutableList<E>) -> Unit)` shape. No new bridge code. Munit assertion confirming ≥1 `def mutate(...)` extension method emitted with a `Function1[Any, Any]` wrapper in the generated KCI extension file. If `mutate` does NOT emit, that is a regression in the Function1 path — investigate; do NOT silently skip.

### Method yield validation

**Locked decision:** ≥80 generated methods (target band 84-100 per FEATURES.md FEATURES.F yield estimate). Asserted via `grep -c "^\s*def " example/target/scala-3.8.3/src_managed/main/kotlin-interop/kotlinx_collections_immutable_*.scala`. Add to MilestoneGateTest as GATE-01g (Phase 37 will fold into 5-jar gate). Phase 36 plans include this assertion at plan acceptance gate.

### Test fixture

**Locked decision:** Optional minimal smoke test in `example/src/test/scala/KotlinKciSmokeTest.scala` exercising 1-2 KCI method calls (e.g., `persistentListOf(1, 2, 3).add(4)`, `persistentMapOf("a" to 1).put("b", 2)`). Validates the dependency is reachable from example/test runtime, generated extensions compile, and basic structural sharing semantics work. NOT required for FUNCN-01 / Function3+ regression coverage (KCI has zero Function3+ extension fns per audit).

### Internal-package suppression sanity test

**Locked decision:** SkipReductionTest extension or ad-hoc plugin-test assertion that `kotlinx_collections_immutable_*.scala` contains zero references to `kotlinx.collections.immutable.implementations.` or `kotlinx.collections.immutable.adapters.` package paths — proves the `internalPackages` extension worked.

### Plan structure

**Suggested split:**
- **36-01-PLAN.md** — dependency declaration + internalPackages extension + initial generation. JAR-01 + JAR-03. Pre-commit: scalafmt + plugin/test + example/compile green; first sanity check that ≥1 method generates from KCI.
- **36-02-PLAN.md** — yield + mutate validation. JAR-02 + JAR-04 + JAR-05. Adds smoke test, mutate assertion, ≥80 method count check. Pre-commit: example/test green.

May fold into single plan if work is small enough. Match v2.5 Phase 33 cadence (33-01 plumbing + 33-02 tests/threshold).

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets

- `build.sbt:23-28` (plugin libraryDependencies % Test) — pattern for adding test-scope kotlinx deps; mirror line.
- `build.sbt:81-89` (example libraryDependencies) — pattern for adding compile-scope kotlinx deps; mirror line.
- `example/build.sbt:97-99` `kotlinJars` filter — already substring-based; auto-handles new jar.
- `CodeGenerator.scala:25-31` `internalPackages` — Set[String] of slash-prefixed package paths to suppress; simple addition pattern.
- `MilestoneGateTest.scala` — existing 4-jar GATE-01 a-f assertions; Phase 37 will extend to 5-jar.
- `kotlin_text_extensions.scala` / `kotlin_collections_extensions.scala` (generated examples) — output naming convention.

### Established Patterns

- v2.5 Phase 33 33-01/33-02 cadence: small atomic plumbing edit + test/threshold validation as separate plans
- v2.1 Phase 15-02 Jar-coverage validation pattern (when 4-jar production scope was first formalized)
- internalPackages convention: slash-prefixed (`kotlin/jvm/internal`) not dotted (`kotlin.jvm.internal`)

### Integration Points

- `generateKotlinExtensions` sbt task in example/build.sbt — log output asserts jar count for sanity
- `kotlinJars` filter substring match — auto-pickup proven in STACK.md research
- KCI single facade `ExtensionsKt.class` per `unzip -l` audit — generation produces 1 file `kotlinx_collections_immutable_extensions.scala`

</code_context>

<specifics>
## Specific Ideas

- KCI's `mutate { }` is the only KCI lambda surface. Confirms Function1 bridge end-to-end on a fresh jar.
- KCI's HAMT-backed PersistentMap and CHAMP-backed PersistentList have `add` / `remove` / `put` / `mutate` / `+` / `-` operator-named methods — most are arity 0/1 (no Function3+ surface, confirmed by audit).
- Internal packages confirmed by `unzip -l kotlinx-collections-immutable-jvm-0.4.0.jar | grep -E "implementations|adapters"`: HAMT/CHAMP backing structures + adapters.

</specifics>

<deferred>
## Deferred Ideas

- KCI runtime helper (`builderUse` ergonomics) — KCI-RT-01, v2.7+ on user feedback
- KCI → Scala persistent-collection conversion bridge — out of scope per CONV-01 (delegated to `scala.jdk.CollectionConverters`)

</deferred>
