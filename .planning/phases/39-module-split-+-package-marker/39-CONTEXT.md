# Phase 39: Module Split + Package Marker - Context

**Gathered:** 2026-05-05
**Status:** Ready for planning (LOW-risk infrastructure phase)

<domain>
## Phase Boundary

Mechanical refactor: move emission-only classes to `kotlininterop.legacy.*` package marker; create empty `kotlininterop.tasty.*` skeleton; add lint test forbidding cross-package imports from tasty → legacy.

Files to move to `kotlininterop.legacy.*`:
- CodeGenerator.scala (Scala source emission entry point)
- WrapperGenerator.scala (opaque-type wrappers + relay)
- CompileTestHarness.scala (Driver-driven validation)
- DataClassGenerator.scala (data-class extractor emission)
- SealedClassGenerator.scala (sealed-class mirror emission)

Files staying in shared `kotlininterop.*`:
- Model.scala, MetadataReader.scala, TypeMapper.scala, BytecodeVerifier.scala, InlineDecompiler.scala, SkipReason.scala, ScalaBuiltins.scala, GeneratorMain.scala (orchestrator)

In scope:
- Move 5 files; update package declaration to `kotlininterop.legacy`
- Update consumers: GeneratorMain + ~17 test files import from `kotlininterop.legacy.*`
- Create `plugin/src/main/scala/kotlininterop/tasty/` directory with placeholder `TastyEmitter.scala` (no-op stub for Phase 40 to fill)
- Add `plugin/src/test/scala/kotlininterop/NoLegacyImportsFromTastyTest.scala` lint — fails if any file under `kotlininterop.tasty.*` imports from `kotlininterop.legacy.*`

Out of scope:
- TastyEmitter implementation (Phase 40)
- DriverEmissionHarness refactor (Phase 40)
- Renaming any class internals (only package change)

</domain>

<decisions>
## Implementation Decisions

### Same module + package marker (NOT separate sbt sub-module)

**Locked:** Per ARCHITECTURE.md research recommendation. Shared layer (Model, MetadataReader, TypeMapper, BytecodeVerifier, InlineDecompiler, SkipReason — 1689 LOC) consumed by both paths verbatim. Sub-module split would force a third "shared" module for marginal isolation gain.

### Package declaration only — file directories follow

**Locked:** Move physical files to `plugin/src/main/scala/kotlininterop/legacy/` subdir AND change `package kotlininterop` → `package kotlininterop.legacy`. Directory layout matches package for hygiene; Scala compiler tolerates mismatch but kettle convention follows directory hierarchy.

### Consumer update strategy

**Locked:** Direct imports — every consumer adds `import kotlininterop.legacy.*` (or specific symbols). NO re-export object at `kotlininterop.*` (would defeat the package marker's purpose).

### NoLegacyImportsFromTastyTest scope

**Locked:** Scans every `.scala` under `plugin/src/main/scala/kotlininterop/tasty/`; fails if any file contains `import kotlininterop.legacy` substring. Both paths SHOULD consume shared layer (Model / MetadataReader / TypeMapper / BytecodeVerifier / InlineDecompiler / SkipReason / ScalaBuiltins) directly. Phase 40 fills in TastyEmitter implementation; this lint catches accidental coupling early.

### TastyEmitter placeholder shape

**Locked:** Empty trait or object with single TODO comment + signature placeholder. Must compile cleanly; must not break any v2.6 test. Phase 40 replaces with real implementation.

</decisions>

<code_context>
## Existing Code Insights

### 22 files reference legacy emission classes

5 main files (move) + 17 consumer files (update imports). Mechanical sweep.

### GeneratorMain.scala is the main consumer

Orchestrator imports CodeGenerator + WrapperGenerator + CompileTestHarness directly. Update its imports.

### Test files form bulk of consumer surface

17 test files import emission classes for unit/integration tests. Bulk import update via grep + sed.

### Spike files in 38-driver-harvest-spike already import via shared layer

DriverHarvestSpike + FullJarHarvestSpike already use `kotlininterop.{CodeGenerator, MetadataReader, ...}`. Update to `kotlininterop.legacy.{CodeGenerator, ...}` for the 5 moved classes.

</code_context>

<specifics>
## Specific Ideas

- Single-plan execution (LEGACY-01 + LEGACY-02 + LEGACY-03 in one plan) — work is mechanical + small.
- Pre-commit gate: `sbt scalafmtCheckAll` + `sbt plugin/test` 354/354 pass.

</specifics>

<deferred>
## Deferred Ideas

- TastyEmitter substance — Phase 40
- DriverEmissionHarness refactor — Phase 40
- Eventual deletion of legacy module — v3.2+ per CUTOVER-03 sunset timeline

</deferred>
