# Post-v0.12 Repo Audit

Full repo audit requested by the user after v0.12 shipped (2026-10-10), before scoping the next milestone.
Three independent read-only passes: (1) duplication/cleanup/refactor candidates in `src/main` + Gradle build
files, (2) bugs and non-working things, (3) next-parity feature ideas. No code changes made by the audit
itself; two housekeeping items (a stale worktree, a stale memory note) were resolved separately — see
"Housekeeping" at the bottom.

---

## 1. Cleanup / Refactor Candidates

### 1.1 GSD phase/requirement-ID citations leaked into Gradle build files and KDoc (highest ROI, lowest risk) — DONE 2026-10-10

Commits `53069f6f` (the 7 files originally found) + a follow-up sweep that caught 5 more files the original
audit pass missed: root `build.gradle.kts`, `settings.gradle.kts`, `kettle-consumer-support/build.gradle.kts`,
`kettle-tasty-emitter/build.gradle.kts`, `kettle-model/build.gradle.kts`. A full repo-wide grep confirms zero
remaining citations across every `build.gradle.kts`/`settings.gradle.kts`/`KettleClasspathOverride.scala`;
`./gradlew help` still configures cleanly.

The project's own comment-slop cleanup (cut GSD phase numbers / requirement IDs / planning-doc references
from code comments) reached `.kt` files but never reached `build.gradle.kts` or Scala KDoc:

- `kettle-testkit/build.gradle.kts` — **67** occurrences ("Phase 19/20/21/22/24/30/31/32/33/34.1/38/39/40/57",
  `22-RESEARCH.md`, `24-RESEARCH.md`, `30-RESEARCH.md`, etc.)
- `kettle-gradle-plugin/build.gradle.kts` — 16 occurrences
- `kettle-metadata-frontend/build.gradle.kts` — 12 occurrences
- `kettle-consumer/build.gradle.kts` — 9 occurrences
- `kettle-compiler-plugin/build.gradle.kts` — 8 occurrences (e.g. line 77: `"(see 76-RESEARCH.md's 'Fixing
  the classpath/stdlib ceiling'). Mirrors kettle-testkit's own..."`)
- `kettle-sbt-plugin`/`kettle-mill-plugin`'s `KettleClasspathOverride.scala` — full KDoc paragraphs citing
  `SBT-01`, `27-02`, `MILL-01/02`, `28-RESEARCH`, `28-04`, `28-CONTEXT.md`

**Suggestion:** one mechanical cleanup session, same approach as the earlier `.kt` pass — replace
phase/ID/doc citations with plain technical "why", applied to every `build.gradle.kts` plus the two
`KettleClasspathOverride.scala` files.

### 1.2 Duplicated Gradle boilerplate — two repeated patterns, 50+ occurrences — DONE 2026-10-10 (commit `540f8645`)

New `buildSrc` module with `detachedJarProbe(name)` and `registerPurityGate(taskName, moduleName, kind,
forbidden)`. Migrated 25 exact-match probe configurations across 6 modules and 4 exact-match purity gates
(`checkRuntimePurity` left untouched — its project-dependency check is a genuinely different shape, not the
same pattern). Net -180 lines. Verified behavior-preserving: all 4 purity gates re-run and pass; sampled
probes resolve to the exact same coordinates as before the refactor.

- **"Detached configuration probe"** (resolvable, non-transitive jar pointer) repeated near-identically ~10
  times across 5 build files: `okhttpProbe`, `kotlinReflectProbe`, `kctforkFixtureKt19`/`kctforkFixtureKt20`
  (`kettle-compiler-plugin/build.gradle.kts:81-99`), `kotlinxDatetimeProbe`, `atomicfuProbe`,
  `kotlinxSerializationCoreProbe`, `ktorClientCoreProbe` (`kettle-testkit/build.gradle.kts:884-916`). Each
  block is `{ isCanBeConsumed = false; isCanBeResolved = true; isTransitive = false }` plus a dependency
  line. **Suggestion:** a shared `buildSrc` helper, e.g. `fun Project.detachedJarProbe(name: String,
  coordinate: String, transitive: Boolean = false): Configuration`.
- **"checkXPurity"** Gradle task repeated with identical structure in 5 modules: `kettle-model`,
  `kettle-consumer`, `kettle-consumer-support`, `kettle-metadata-frontend`, `kettle-runtime`
  (`kettle-model/build.gradle.kts:42-75` and siblings). Each scans 4 classpaths, filters "forbidden"
  artifacts by name, throws `GradleException` citing a requirement ID. **Suggestion:** a shared
  `fun Project.registerPurityGate(taskName: String, forbidden: List<String>, reqId: String)`.

### 1.3 `RuntimeBackingSpec.kt` (2308 lines) — one companion object builds specs for all 11 backing kinds — DONE 2026-10-11 (commit `b41af41f`)

Executed exactly the refined plan below. New file `RuntimeBackingSidecarFormat.kt` (154 lines) holds the
sidecar-format constants + `forwarderLine`/`parseForwarder` as `internal` top-level declarations.
`RuntimeBackingSpec.kt` dropped 2308 → 2169 lines; `render`/`parse`/`allFor`/builders stay in the companion
object exactly as planned (API-preserving). Verified: `:kettle-tasty-emitter:test` identical before/after
(618 tests, 0 failures/errors).

**Correction to the original claim below:** this is NOT a clean per-backing-kind split like the "apply"
side (`CaseClassRuntimeBacking.kt` etc.). Kotlin cannot split one `companion object` body across files
anyway. Real structure of the file (confirmed by reading it in full):
- Lines 1-523: the `RuntimeBackingSpec` data class itself + nested data classes (`CopyOverload`,
  `CtorDefaultForwarder`, `Accessor`, `DefaultForwarder`, `OperatorAlias`, `DirectBoxBridge`,
  `ValueClassMemberBridge`, `Forwarder`, `HostNameResolution`, `FieldForwarder`) — well-documented public
  data model, leave untouched.
- Lines 524-578ish: companion constants, including the PUBLIC `SIDECAR_EXTENSION` (externally referenced as
  `RuntimeBackingSpec.SIDECAR_EXTENSION` from `Scala3TastyEmitter.kt`/`RuntimeBackingPass.kt`/tests — must
  stay in the companion) and ~18 PRIVATE constants (`FORMAT_HEADER`, `KIND_*`, `HOST_*`, `FORWARDER_*`,
  `RECEIVER_*`) used ONLY within the render/parse section below (confirmed: zero usages before line 579).
- Lines 579-1787 (~1200 lines): `allFor(unit)` orchestrator + ~12 private builder helpers
  (`facadeForwarders`, `buildDefaultForwarder`, `buildOperatorAlias`, `buildValueClassMemberBridge` x2,
  `buildDirectBoxBridge`, `buildCtorDefaultForwarder`, `nestedSpecsFor`, etc.) — deeply cross-calling, NOT
  cleanly separable per kind. Leave in the companion object.
- Lines 1788-2308 (~520 lines): `forwarderLine` (private), `render(spec)` (PUBLIC), `parseForwarder`
  (private), `parse(text)` (PUBLIC) — the sidecar text-format read/write layer. Self-contained: confirmed
  zero calls into the builder functions above and vice versa.

**Why `render`/`parse` can't just move out:** grepped every call site —
`RuntimeBackingSpec.render(...)`/`RuntimeBackingSpec.parse(...)` are called qualified from production code
(`Scala3TastyEmitter.kt:116`, `RuntimeBackingPass.kt:44`) and ~40 test call sites. Moving them to top-level
functions in a new file would change every one of those call sites (unqualified `render(...)` vs.
`RuntimeBackingSpec.render(...)`) — too wide-reaching for this cleanup. They MUST stay as companion members.

**The actually-safe move:** extract only the PRIVATE, internally-only-used pieces — the ~18 private
constants (`FORMAT_HEADER`/`KIND_*`/`HOST_*`/`FORWARDER_*`/`RECEIVER_*`) plus `forwarderLine` and
`parseForwarder` (NOT `render`/`parse` themselves) — into a new file (e.g.
`RuntimeBackingSidecarFormat.kt`, same package `dev.kettle.emitter.classfile`), as `internal` top-level
declarations (widening from `private` to `internal` — safe within one module, no external API change).
`render`/`parse` stay in the companion object, unqualified-calling the now-top-level `forwarderLine`/
`parseForwarder`/constants exactly as Kotlin resolves same-package top-level functions. Net effect: ~500
lines move out, `RuntimeBackingSpec.kt` drops from 2308 to ~1800 lines. Smaller win than the original audit
estimate, but real and low-risk.

**Verification plan for whoever does this** (per the project's `behavior-preserving-refactor-verification`
skill):
1. Make the extraction (move constants + the two private functions, change `private` → `internal`).
2. Record test count for `:kettle-tasty-emitter:test` before touching anything (run it once on the clean
   commit first if not already known).
3. Compile and re-run `:kettle-tasty-emitter:test` — must have the IDENTICAL test count, all green (this
   file's own round-trip tests — `RuntimeBackingSpecTest.kt`'s ~40 `render`/`parse` call sites — are the
   most direct regression signal if anything about the serialization format shifted).
4. Byte-diff verification: two isolated detached worktrees (not comparing against a cached `build/` — per
   the skill, build-cache artifacts hide regressions), compile `kettle-tasty-emitter` in each, byte-diff the
   compiled `.class` files for every type in this file (`RuntimeBackingSpec`, `RuntimeBackingSpec$Companion`,
   nested data classes) between the pre-refactor and post-refactor worktrees — should NOT be byte-identical
   this time (the new file adds a new top-level `RuntimeBackingSidecarFormatKt.class`, and the companion's
   own compiled shape changes since two private methods moved out) — so for THIS refactor the right check is
   "tests pass + round-trip semantics identical" rather than literal byte-identity, unlike a pure
   same-file mechanical rewrite.
5. Commit only after both pass.

### 1.3-original (superseded by the refined plan above) — one companion object builds specs for all 11 backing kinds

`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt:524` — the
`companion object` spans to the end of the file (~1780 lines), building `CaseClass`/`Enum`/`ModuleFacade`/
`ValueClass`/... specs all in one place. Inconsistent with the "apply" side of the same module, which is
already split per-kind (`CaseClassRuntimeBacking.kt`, `EnumRuntimeBacking.kt`, `ValueClassRuntimeBacking.kt`,
etc.). **Suggestion:** split the companion object the same way (`RuntimeBackingSpec.CaseClass.kt`, `.Enum.kt`,
...), mirroring the existing per-kind convention.

### 1.4 Two other large production files, no split needed yet but worth watching

`KotlinToScala3Mapper.kt` (1956 lines) and `Scala3TreePickler.kt` (1650 lines) are monoliths handling dozens
of independent Kotlin constructs each. Not urgent — both are well-tested and working — but every new
construct adds to the same file. Worth a thematic split (per construct category) at the next time either
file needs a substantial change, rather than a dedicated session just for this.

### 1.5 Inconsistent Gradle configuration naming

`*Probe` vs `*Fixture` vs `*FixtureElements` vs `*Elements` coexist in `kettle-testkit/build.gradle.kts`
(`toyFixtureElements`, `arrowCoreProbe`, `kotlinPinnedCompiler`, `kotlin19Compiler`) with no clear rule for
which word applies when. **Suggestion:** standardize to two categories — `*Elements` (published by this
module) and `*Probe` (resolved from outside) — but treat as low priority: renaming configurations risks
breaking something that references them by name, so only worth doing alongside other build-file work, not
as its own change.

### 1.6 False alarm, resolved — do not re-flag

`BackingResult` sealed-hierarchy duplication (previously tracked in project memory as duplicated across 5
`kettle-tasty-emitter/*RuntimeBacking.kt` files) is **already fixed**. Verified: `BackingResult.kt` holds one
shared `sealed interface BackingResult<out T> { Backed, Skipped }`, and every `*RuntimeBacking.kt` file
correctly reuses it with zero local redefinition. Project memory updated 2026-10-10 to reflect this.

### 1.7 Re-verified 2026-10-11 — false alarm, same as 1.6: deliberate, not an oversight

`grep -rn "object : ClassVisitor" kettle-tasty-emitter/src/main/kotlin/` finds 25 occurrences across 15
`*RuntimeBacking.kt`/`ClassFileEditor.kt`/`ClassMemberTable.kt` files. Inspected each: most have genuinely
different `visitMethod`/`visitField` bodies (real per-site logic, e.g. `ModuleFacadeRuntimeBacking`'s
constructor-chain walk) — not duplication. Four are byte-identical: a private `readStaticMembers`/
`readMembers(classBytes): Map<String, Boolean>` helper (name+descriptor -> `ACC_STATIC`), copy-pasted
verbatim across `DefaultForwarderRuntimeBacking.kt`, `DirectBoxBridgeRuntimeBacking.kt`,
`OperatorAliasRuntimeBacking.kt`, `SuspendRuntimeBacking.kt`. This looks like exactly the kind of thing worth
extracting — except each of the four carries its own KDoc explicitly calling it a "deliberate, documented
duplicate ... not a visibility widening," citing the same precedent as `CaseClassRuntimeBacking`/
`EnumRuntimeBacking`'s shared-named `pushInt` helper, whose own KDoc states "keeping these ... runtime
backing files independently readable per-requirement was judged worth the duplication." `ClassMemberTable.kt`
(added later, offers the same `methods: Map<String, Boolean>` shape via `.read(bytes).methods`) even has a
KDoc note pointing at these four copies and explicitly leaving them unmigrated. Conclusion: this is a
standing, intentional project convention (each `*RuntimeBacking.kt` file stays self-contained and
independently reviewable, at the cost of small private-helper duplication) documented in at least three
places in the code itself — not a cleanup candidate. Do not re-flag; do not extract.

---

## 2. Bugs and Non-Working Things

### 2.A Real, diagnosed engine bugs (no dedicated phase yet)

1. **`org.http4k.lens.Path$.of(...)` → `NoSuchMethodError`** at real JVM execution. Companion-factory
   backing bug, same family as other Lens findings. Evidence: `examples/consumer-showcase/README.md:241`,
   tracked as `PATHOF-01` in `.planning/PROJECT.md`'s Active section. No dedicated regression test exists yet.
2. **`json(WsMessage$Companion)` — "any-candidate-forces-completion" crash.** Blocks the non-inline
   `http4k-format-jackson` alternative; a second, independent manifestation of the `okio.ByteString`
   mechanism. Tracked as `JSONCOMPLETION-01`. No dedicated regression test yet.
3. **Arrow package-facade overload-matching limit.** A member whose signature accepts (or default-argument-
   bridges to) a `kotlin.jvm.functions.FunctionN` parameter, reached through a Kotlin package facade, hits a
   real runtime-backing overload-disambiguation limit. Reproduced identically on both the Gradle and sbt
   delivery paths against the real Arrow jar (`Comparison$package$.sort`, `Either$package$.NicheAPI`/
   `RedundantAPI`, the whole `Raise` DSL, `MemoizedDeepRecursiveFunction` — see
   `27-GATE-EVIDENCE.md` §4). Not scoped to any milestone; doesn't block any shipped acceptance bar.
4. **FALSE POSITIVE, re-verified 2026-10-11 — do not re-flag.** Self-referencing class-level F-bounds
   (`class Sorter<T : Comparable<T>>`-shaped) are NOT still blocked, despite
   `examples/consumer-showcase/README.md:285` (now fixed, commit `5457720b`) claiming otherwise. This was
   fixed in v0.9 Phase 60 (`BOUNDS-02` class-level half, via a `TYPEREFsymbol`+prefix writer in
   `Scala3TreePickler`), already recorded as Validated in `.planning/PROJECT.md`. Confirmed by running
   `ClassLevelFBoundShapeAcceptanceTest` fresh: 5/5 green. The citation this audit originally relied on was
   itself stale documentation (the same doc-drift pattern as §2.D), not a live engine defect.

### 2.B Clean results (worth noting as a baseline, not a finding)

Zero `TODO`/`FIXME`/`XXX`/`HACK` found in any module's `src/main`. Zero `@Disabled`/`@Ignore` in tests. The
test exclusion ledgers (`kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt`/`kt20.txt`) are clean —
every entry has a category and reason, and none look like a hidden engine bug (all are real Kotlin-version
API/behavior differences: K1-vs-K2 divergence, Kotlin-2.2+-only syntax, etc.).

### 2.C Infrastructure / CI hazards

1. `kettle-gradle-plugin:test`'s nested-subprocess Maven Central 429 hazard — bypasses `--offline`/cache
   entirely, documented since v0.9, still unfixed (`docs/version-configuration.md:118-121`).
2. `testKt19`/`testKt20`'s ordinary-resolution-path 429 risk — mitigated (stagger, concurrency group) but a
   different mechanism from (1); don't conflate the two.
3. A real GitHub Actions run of the finalized `testKt19`/`testKt20` CI wiring has not yet been observed (v0.11
   closed on local CI-equivalent evidence only, by explicit user choice).
4. `kettle-sbt-plugin`'s `build.sbt` `kettleVersion` must be hand-synced with the Gradle root version — no
   single source of truth. Not a live bug today (both read `0.1.0-SNAPSHOT`), but a real risk at the first
   actual version bump/release.
5. `kettle-coroutines-runtime` is absent from `publishableModules` (mirrors `kettle-runtime`'s own identical
   gap) — unclear if intentional ("bundled, not independently published") or an oversight.

### 2.D Documentation drift

1. **DONE 2026-10-11 (commit `0e717339`).** `examples/coroutines-showcase/README.md:9-11` claimed Ktor
   doesn't work because of KMP `expect`/`actual` being "a separate, still-permanent out-of-scope boundary".
   Fixed to state the real, current cause: the JVM `actual` target has been supported since v0.10, and the
   real Ktor blocker is a cross-facade top-level name collision on `HttpClient`.
2. **Not touched — out of scope for this cleanup pass.** `docs/FEATURE_PARITY.md` still calls
   suspend/coroutines "deferred" despite shipping in v0.8/v0.9, and cites a non-existent test file
   (`A1ClassLevelFBoundShapeAcceptanceTest.kt`) — already tracked in `.planning/PROJECT.md`'s Active section
   since v0.10, still unaddressed. `docs/FEATURE_PARITY.md` carries a long-standing, unrelated uncommitted
   edit by the project owner throughout this whole audit pass; it must not be touched by an agent.
3. **DONE 2026-10-11 (commit `0e717339`).** `examples/feature-showcase/README.md` line 43 read "separate,
   heavier mechanism" for the `KFunction`/`KProperty` row. Fixed to ✅ Complete, matching
   `docs/FEATURE_PARITY.md`'s own current wording: the core surface (names, `.java`, `isInstance`, property
   `.get()`/`.name`, function-reference `.invoke(...)`) works with no extra jar; only the richer
   `.call`/`.callBy`/`.parameters` surface needs the consumer's own `kotlin-reflect` jar.

---

## 3. Next-Parity Feature Ideas

### 3.1 Certain candidates (clearly-defined gap, ready to scope)

1. **BOUNDS-02 method-level F-bounds.** kotlin-stdlib's own top-level generic extension functions
   (`sorted()`, `maxOf()`, `minOf()`) are structurally unreachable from Scala due to an erasure divergence
   (Kotlin erases a multi-interface bound to the first bound; Scala does it commutatively with a
   lexicographic tie-break). Needs an explicit user scope decision first — fix the erasure divergence (a
   larger, riskier pickler/forwarder change) vs. formally accept it as a permanent residual — not a spike.
2. **The two http4k bugs (2.A.1/2.A.2) + the doc-sync items (2.D.1-3).** A low-risk milestone that just
   closes already-diagnosed debt — good "pay down what we know about" option.
3. **`kettle doctor`/`--dry-run` diagnostic + KTOOL-03.** Good timing: v0.12 just produced a concrete, fresh
   example (missing `kotlin-reflect.jar`) to implement as the first real diagnostic, uniform across the
   Gradle/sbt/Mill delivery layers.

### 3.2 Speculative (needs a spike first, but real potential to surface new gaps)

4. **A new real consumed library** — current real libraries are Arrow, http4k, OkHttp, kotlinx-datetime,
   kotlinx-coroutines, kotlinx-atomicfu, kotlinx-serialization-**core**, ktor-client-**core**. Every new real
   library has historically found new gaps (http4k/OkHttp → v0.5/v0.6 engine fixes). Candidates:
   - `kotlinx-serialization`'s full runtime (not just `-core`) — annotation-driven synthetic member
     generation (`@Serializable`, generated `serializer()` companions) is a plausible new gap category.
   - Exposed (SQL DSL) or Koin (DI) — both lean heavily on `inline fun <reified T>` and `@DslMarker`
     builder patterns, exactly the kind of thing currently permanently out of scope. A GO/NO-GO answer here
     is cheap and informative even without further work.
5. **Android `.aar` target (KMP-09)** — closer to the existing JVM path than `.klib` (same packaging family,
   just desugaring differences below API 26). Worth doing before `.klib` (KMP-08), which is a genuinely
   separate binary format and a much bigger lift.
6. **Metals/BSP-visible derived symbols for sbt/Mill (METALS-01).** Real developer-experience gap (no
   navigate-to-definition on synthetic members in the IDE) — needs a dedicated spike first (risk: classpath
   overrides may not propagate to each tool's independently-computed BSP export path).
7. **Revisit whether `@JvmStatic`/`@JvmName` companion-organization idioms are already handled** — marked
   "permanently out of scope" as a Java-interop-only concern, but worth a quick check against the existing
   companion-factory mechanism rather than assuming it's unrelated, since real libraries use `@JvmStatic` on
   companions a lot.

### 3.3 Deliberately not re-opened

Scala 2 → TASTY (sequencing choice), scala-cli native wrapper (measured NO-GO, needs new feasibility
evidence to revisit), sbt 2.x (measured binary incompatibility) — all still correctly out of scope, no new
information found in this audit that changes those calls.

---

## Housekeeping (resolved during this audit, not left open)

- **Stale git worktree removed.** `.claude/worktrees/agent-ad1b61cfc2f85af33/` was a real registered worktree
  (`git worktree list`), its own branch (`worktree-agent-ad1b61cfc2f85af33`) stuck at commit `2fd81177`
  (right after v0.9's close, 3 milestones stale), carrying uncommitted changes across 39 files in
  `kettle-coroutines-runtime`/`kettle-runtime`/`kettle-mapper`/`kettle-metadata-frontend`/`kettle-model`/
  `kettle-tasty-emitter`/`kettle-consumer`. Spot-checked a sample against current master: some files were
  byte-identical to what later shipped independently (e.g. `InlineBodyTransplantRuntimeBacking.kt` — no loss
  there), some differed (`conversions.scala`/`extractors.scala` in `kettle-runtime`), and one small file
  (`kettle-coroutines-runtime/src/main/scala/dev/kettle/coroutines/suspend.scala`, 29 lines, a
  `Flow.onEach`-wildcard-bridging helper) existed nowhere on master — most likely an exploratory draft for a
  problem v0.9 Phase 67 later solved differently (that phase proved `onEach` callable). User confirmed
  removal (`git worktree remove --force` + `git branch -D`) after reviewing this summary; not pursued further.
- **Stale memory note corrected.** `feedback_kettle_code_duplication` memory previously tracked the
  `BackingResult` duplication (see 1.6 above) as an open, unactioned finding — it's already fixed. Memory
  file updated 2026-10-10 to mark it resolved and record the fresh candidates found in this audit (1.1-1.3).

---

*Audit performed: 2026-10-10, after v0.12 shipped, before the next milestone was scoped. Read-only except for
the two housekeeping items above (explicitly confirmed by the user before acting).*
