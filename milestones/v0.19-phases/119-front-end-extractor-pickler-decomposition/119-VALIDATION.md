---
phase: 119
slug: front-end-extractor-pickler-decomposition
status: complete
nyquist_compliant: true
wave_0_complete: true
created: 2026-11-05
---

# Phase 119 — Validation Strategy

> Per-phase validation contract for feedback sampling during execution.

---

## Test Infrastructure

| Property | Value |
|----------|-------|
| **Framework** | JUnit 5 (Jupiter), via Gradle `test` tasks per module |
| **Config file** | each module's own `build.gradle.kts`; no shared root test config |
| **Quick run command** | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` (pickler); `./gradlew :kettle-compiler-plugin:test --tests "*IrModuleExtractorTest*" --rerun` (IR); `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun` (metadata) |
| **Full suite command** | `./gradlew :kettle-tasty-emitter:test :kettle-compiler-plugin:test :kettle-metadata-frontend:test :kettle-consumer:test :kettle-testkit:test :kettle-mapper:test --rerun --continue` |
| **Estimated runtime** | ~15-20 minutes for the full suite command |

---

## Sampling Rate

- **After every task commit:** `./gradlew :MODULE:compileKotlin :MODULE:compileTestKotlin --rerun` per touched module — surfaces the metadata front end's missing `context(_: KSourceLocation)` header immediately if a helper extraction gets it wrong.
- **After every plan wave:** the relevant track's own targeted `--tests` run (see Test Infrastructure above), plus a full `:MODULE:test --rerun` once at the end of each track's extraction plan(s).
- **Phase gate:** two-detached-worktree before/after diff across `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-mapper` (control) — byte-identical pass/fail/skip apart from the 2 new GREEN-first pins this phase adds.
- **Max feedback latency:** ~300 seconds (compile-only gate)

---

## Per-Task Verification Map

| Task ID | Plan | Wave | Requirement | Test Type | Automated Command | File Exists | Status |
|---------|------|------|-------------|-----------|-------------------|-------------|--------|
| 119-01-* | 01 | 1 | REFACTOR-04 | regression (GREEN-first) | `./gradlew :kettle-tasty-emitter:test --tests "*Scala3TreePicklerTest*" --rerun` (2 new pins with golden AST bytes: the standalone nested-object branch, and paired-then-standalone member order, before unification) | ❌ Wave 0 | ✅ green |
| 119-02-* | 02 | 2 | REFACTOR-04 | compile+integration | `./gradlew :kettle-tasty-emitter:test --rerun` (unifies `moduleClass`'s paired/standalone blocks into one private helper, e.g. `nestedObjectMembers`) | ✅ | ✅ green |
| 119-03-* | 03 | 1 | REFACTOR-05 | compile+integration | `./gradlew :kettle-compiler-plugin:test --rerun` (decomposes `IrModuleExtractor.extractClass` into its 3 named helpers; existing suite fully covers every branch, no new test) | ✅ | ✅ green |
| 119-04-* | 04 | 1 | REFACTOR-06 | regression (GREEN-first) | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataClassExtractionTest*" --rerun` (1 new pin for the uncovered secondary-constructor branch, before extraction) | ❌ Wave 0 | ✅ green |
| 119-05-* | 05 | 2 | REFACTOR-06 | compile+integration | `./gradlew :kettle-metadata-frontend:test --rerun` (decomposes `MetadataClassExtractor.extractClass` into 2 helpers named like the IR twins, `extractPrimaryConstructorParams`/`extractSecondaryConstructors`, each with `context(location: KSourceLocation, scope: TypeParameterScope)` since both call `toKotlin()`; the JVM internal name stays a direct `classFile.internalName` read; plus `:kettle-compiler-plugin:test --tests "*Differential*"` and `:kettle-testkit:test --tests "*InnerClassConsumerProofTest*"`) | ✅ | ✅ green |
| 119-06-* | 06 (closing) | 3 | REFACTOR-04, REFACTOR-05, REFACTOR-06 | acceptance | Two-detached-worktree before/after gate: `kettle-tasty-emitter`, `kettle-compiler-plugin`, `kettle-metadata-frontend`, `kettle-consumer`, `kettle-testkit`, `kettle-mapper` (control), all `--rerun --continue`; scope guard confined to the 3 target files + the 2 new pins; all 3 requirements ticked | ✅ | ✅ green |

*Status: ⬜ pending · ✅ green · ❌ red · ⚠️ flaky*

---

## Wave 0 Requirements

Existing infrastructure covers REFACTOR-05 completely (`IrModuleExtractorTest.kt`'s 54 tests plus `InnerClass*Test*`/`ConstructorDefaultGroundTruthTest.kt`) and REFACTOR-06's ctor-param/outer-param-folding branch (`InnerClassConsumerProofTest.kt`). Two real coverage gaps, confirmed by repo-wide grep (not assumed), need a GREEN-first regression pin before their branch is touched, per this project's own precedent (Phases 116/117's own hazard pins):

1. **REFACTOR-04's standalone nested-object branch** (`Scala3TreePickler.kt`'s `moduleClass`) has zero unit-level pickler test coverage anywhere in the repo. Plan 119-01 must add one, confirmed GREEN on the unmodified code, before unifying the two blocks.
2. **REFACTOR-06's secondary-constructor extraction branch** (`MetadataClassExtractor.kt`) has zero coverage anywhere in the repo — no fixture under `kettle-metadata-frontend/` or `kettle-testkit/` even declares a secondary constructor. Plan 119-04 must add one, confirmed GREEN on the unmodified code, before extraction.

---

## Manual-Only Verifications

All phase behaviors have automated verification.

---

## Scope Decision Outcome

Recorded at phase close (119-06), from the 5 execution plans' own key decisions:

- **Open Question 1 (pickler unification shape):** resolved as a single full-list helper,
  `nestedObjectMembers(obj): List<Picked>`, returning `paired + standaloneNested` and called once from
  `moduleClass`. The `[plain(moduleValue(...)), moduleClass(...)]` pair is built in exactly one place, a
  local `companionMembers(nestedObj, owner)` function nested inside the helper, called from both the
  paired slice (`owner = cls.owner`) and the standalone slice (`owner = standaloneOwner`).
- **Owner-source deviation from research:** the paired slice deliberately keeps passing `cls.owner`
  rather than a freshly computed `Scala3TypeRef(obj.packageName, obj.simpleName)`, because
  `Scala3ClassDef.owner` is nullable and the pickler accepts hand-built model trees the mapper never
  produced. Re-sourcing the paired owner would be a behavior change for such inputs, so only the
  pair-construction and partition logic were unified, not the owner computation itself.
- **Pickling/name-interning-order hazard:** `val nested = nestedObjectMembers(obj)` sits at the exact
  original call-order position inside `moduleClass` (before `varargTargetNames`), and member order is
  preserved as `paired + standaloneNested` (never a single merged loop over `nestedObjects`), confirmed
  by 119-01's deliberately-reordered mixed-nested-object pin passing unchanged.
- **Open Question 2 (IR vs. metadata track structure):** resolved as two separate plans/files (119-03 for
  the IR side, 119-04/119-05 for the metadata side) — different modules, different test gates, and one
  asymmetric pin (the metadata secondary-constructor pin) that only the metadata side needed.
- **`isOuterGeneric` placement:** kept inline at its original position in both `extractClass` bodies (IR
  and metadata), not folded into either track's ctor-param helper and not promoted to a fourth/third
  helper on either side — avoids a `Pair` return and preserves evaluation order trivially.
- **Metadata context-header research correction:** both metadata helpers
  (`extractPrimaryConstructorParams`, `extractSecondaryConstructors`) carry
  `context(location: KSourceLocation, scope: TypeParameterScope)`, confirmed against
  `MetadataTypeMapperImpl.kt`'s own declaration of `KmValueParameter.toKotlin()` — both helper bodies call
  `toKotlin()`, so both need the full header, unlike the IR twins which take no context at all.
- **No `jvmInternalNameOf` wrapper on the metadata side:** `val classInternalName = classFile.internalName`
  stays a direct one-line field read. A wrapper would be pure indirection under this milestone's
  idiomatic-Kotlin lens — there is no computation to extract, unlike the IR side's real
  `jvmInternalNameOf` derivation. This is the premise correction to ROADMAP SC3's "mirroring the same
  shape": the metadata side gets 2 named helpers where the IR side (119-03) has 3, by design, not
  omission. Measured enclosing-function sizes confirm the real decomposition: `moduleClass` 82 → 48 lines,
  IR `extractClass` 189 → 136 lines, metadata `extractClass` 329 → 315 lines (all measured `fun` line to
  matching closing brace, on `PHASE_BASE` and `PHASE_HEAD`).
- **Hand-built `KmClass` fixture route (119-04's pin):** the secondary-constructor regression pin uses a
  hand-built `KmClass`/`KmConstructor`/`KmValueParameter` tree plus a minimal ASM `ClassNode`, matching
  `OverrideBoxingMetadataExtractionTest`'s own precedent for pure metadata-shape logic — no compiled
  fixture jar, no Gradle source-set change.
- **Open Question 3 (`DataObjectFixtureTest`'s real status):** measured fresh in 119-06's own
  detached-worktree gate. Both of `DataObjectFixtureTest`'s 2 testcases (`a data object nested in a sealed
  class body participates in an exhaustive match`, `the dataObjectFixture jar really carries data object
  bytecode`) PASS identically on `PHASE_BASE` and `PHASE_HEAD`. The `kettle-gradle-build-hygiene` skill's
  2026-10-17 standing-baseline entry names a differently-worded test (`a data object case of a sealed
  interface participates in an exhaustive match`) that does not exist under `DataObjectFixtureTest` at
  all — the nearest-named test is actually `ConsumerFixtureFactoryTest#data-object-sealed-sibling-exhaustive-match`,
  which also PASSES on both sides. The standing-baseline entry for this cluster is stale and is handed off
  to the orchestrator to raise with the user (not edited here, per this plan's own protocol).

---

## Validation Sign-Off

- [x] All tasks have automated verify or Wave 0 dependencies
- [x] Sampling continuity: no 3 consecutive tasks without automated verify
- [x] Wave 0 covers all MISSING references (the 2 coverage gaps above are explicitly left for plans 119-01/119-04 to pin, not silently skipped)
- [x] No watch-mode flags
- [x] Feedback latency < 300s
- [x] `nyquist_compliant: true` set in frontmatter

**Approval:** approved 2026-11-05
