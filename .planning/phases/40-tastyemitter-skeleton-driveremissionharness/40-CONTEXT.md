# Phase 40: TastyEmitter Skeleton + DriverEmissionHarness - Context

**Gathered:** 2026-05-05
**Status:** Ready for planning (MEDIUM-risk infrastructure phase — 4 reqs TASTY-01..04)

<domain>
## Phase Boundary

Stand up the new emission path's infrastructure. Pure plumbing: dependency promotions + harness fork + new SkipReason case. NO production wiring yet (Phase 41 owns dual-emit toggle + sbt task). NO wrapper two-pass (Phase 42). NO parity gate (Phase 44).

In scope:
- TASTY-01: Promote `tasty-core_3:3.8.3` from `% Test` → main `Compile` scope in `plugin/` build.sbt; explicit declaration (currently transitively present via `scala3-compiler_3`).
- TASTY-02: Add `ch.epfl.scala:tasty-query_3:1.8.0 % Test` to `plugin/` for round-trip TASTy structural validation in tests.
- TASTY-03: Create new `kotlininterop.tasty.DriverEmissionHarness` derived from `legacy.CompileTestHarness` (copy-fork strategy, NOT extract-shared). Adds a `retainOutput: Boolean` (or equivalent) flag controlling whether the temp output dir is deleted (legacy semantics) or returned to caller (capture). Legacy harness keeps its existing delete-on-success semantics — completely unmodified.
- TASTY-04: Add `SkipReason.TastyEmissionFailed(detail: String)` case + `isAvoidable` arm returning `false`. Parallel to `CompileTestFailure` but inherent — a TASTy emit failure means the generated `def` is structurally invalid and there is no avoidable surface.
- One smoke test for `DriverEmissionHarness`: captures one valid extension's `.tasty + .class` pair, asserts both exist, returns successfully. Reuses the spike-test pattern from Phase 38 (`DriverHarvestSpike`).

Out of scope:
- DriverEmissionHarness wired into `GeneratorMain` post-verification (Phase 41 DUAL-01..02)
- `kotlinInteropEmitMode` toggle / new sbt task (Phase 41 DUAL-03..04)
- Wrapper-extension two-phase emit under capture (Phase 42 WRAP-01..03)
- Tasty-query round-trip parity test on inline-decompiled methods (Phase 44 PARITY-04)
- KCI mutate semantics bug closure (Phase 43)
- DropInJarUniversalityTest (Phase 44)
- Replacing `legacy.CompileTestHarness` (kept for ≥2 release cycles per CUTOVER-03)
- `TastyEmitter.scala` placeholder fill — substantive impl moves to Phase 41+; placeholder may receive a constructor signature but not real behavior in Phase 40

</domain>

<decisions>
## Implementation Decisions

### Harness derivation strategy: copy-fork (not extract-shared base)

**Locked.** `kotlininterop.tasty.DriverEmissionHarness` is a NEW file copy-derived from `legacy.CompileTestHarness` with a `retainOutput` flag added to the entry-point method(s). NO shared abstract base / trait extraction in this phase. Reasons:
1. v3.0 sunset timeline (CUTOVER-03): legacy retained ≥2 release cycles after v3.0 ship; eventual deletion path means an extracted shared base would later become orphaned.
2. The two harnesses diverge in Phase 42 (wrapper-extension two-phase capture path uses the harvest harness only) — premature shared-base would force additional refactor to split.
3. Code duplication is bounded (~600 LOC) and mechanical; readability wins over premature abstraction.
4. NoLegacyImportsFromTastyTest from Phase 39 already enforces the package boundary — copy-fork respects it without temptation to share.

### Capture mechanism: retainOutput flag on existing entry point

**Locked.** The harness keeps the same public entry-point signature(s) as `legacy.CompileTestHarness` plus a `retainOutput: Boolean` (default `true` for the new harness — capture-by-default; legacy harness behavior unchanged). When `retainOutput == true`, the function returns the temp output `Path` to the caller (and skips the `deleteDirRecursive(tmpOutDir)` lines at 127, 369, 370). When `retainOutput == false`, behavior matches legacy. Caller becomes responsible for cleanup when `retainOutput == true`. Use `Using.resource` discipline at the call site.

### Output return shape: `Either[SkipReason, Path]` (consistent with legacy result type)

**Locked.** The harvest entry-point returns the same `Either`-shaped result as the legacy harness, with the success branch carrying the captured `Path` instead of `Unit`. Failure branch carries `SkipReason.TastyEmissionFailed(detail)` (NOT `CompileTestFailure` — TASTY-04 wires the new case). Mirrors v2.5 STATE-01..07 per-invocation result-type pattern.

### Dependency scope: tasty-core promoted to Compile, tasty-query stays Test

**Locked.**
- `tasty-core_3:3.8.3` — `Compile` scope (promote from `% Test` set in Phase 38). DriverEmissionHarness will reference `TastyHeaderUnpickler` / `TastyFormat` from main code in Phase 41+ and likely in this phase's smoke validation.
- `ch.epfl.scala:tasty-query_3:1.8.0` — `% Test` only. Round-trip structural validation runs in tests; production code never imports it.
- No new sbt plugins, no version-override conflicts (both already aligned with scala3-compiler_3:3.8.3 transitively).

### tasty-query usage scope in this phase

**Locked.** Add the dep + a single smoke test that loads a captured `.tasty` file via tasty-query's classpath API and asserts at least one method symbol resolves. This is a "wire-it-in" smoke, not full structural validation — substantive round-trip parity tests land in Phase 44 PARITY-04.

### SkipReason.TastyEmissionFailed = inherent

**Locked.** `TastyEmissionFailed(detail: String)` mirrors `CompileTestFailure` shape. `isAvoidable` returns `false` for both. Reasoning: a TASTy emit failure under Driver = the synthesized def is structurally invalid (Driver couldn't pickle it). No metadata-driven avoidance path — same logic as `CompileTestFailure`. Counter-argument: the generated source compiles but TASTy pickle fails → could be avoidable via decompiler tweak. Rejected: such cases are vanishingly rare and surface during Phase 44 parity gate where the generator side gets fixed; tagging avoidable would risk re-introducing a non-zero floor on the legacy path, violating the v2.5 invariant locked in PROJECT.md.

### TastyEmitter placeholder: keep as no-op stub

**Locked.** Phase 39 created `kotlininterop.tasty.TastyEmitter.scala` as an empty `object TastyEmitter` with `TODO(Phase 40 / TASTY-03)`. Phase 40 does NOT change this file — substantive `TastyEmitter` impl belongs in Phase 41+ when the generator wiring lands. The "DriverEmissionHarness" is the harness around Driver, NOT the TastyEmitter object. Keeping these conceptually separate avoids conflating "wiring into the generator" (Phase 41) with "infrastructure for the harvest pipeline" (Phase 40).

### Smoke test scope

**Locked.** ONE munit test in `plugin/src/test/scala/kotlininterop/tasty/DriverEmissionHarnessTest.scala`:
1. Generate one extension via existing `kotlininterop.legacy.CodeGenerator` (e.g. `List<T>.first()`).
2. Invoke `DriverEmissionHarness(...)` in capture mode.
3. Assert `Right(path)` returned.
4. Assert `.tasty + .class` files exist under `path`.
5. Assert `Using.resource` cleanup deletes `path` after test exits.

Plus 1-2 negative cases: (a) syntactically invalid generated source → `Left(TastyEmissionFailed(...))`; (b) capture-mode flag works for both true and false (true preserves dir, false deletes).

Per kettle "generous test coverage" rule: include positive + negative + capture-flag-edge cases (3-5 cases total).

### Build.sbt edit minimization

**Locked.** Single library-dependencies block edit in `plugin/` project:
- Promote `"org.scala-lang" %% "tasty-core" % scala3Version % Test` → remove `% Test`
- Add `"ch.epfl.scala" %% "tasty-query" % "1.8.0" % Test`

No version-overrides, no resolver changes. tasty-query 1.8.0 already targets Scala 3.8.x classfile format.

</decisions>

<code_context>
## Existing Code Insights

### Source-of-truth references for the harness fork

- `plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala` — entire file is the template. Key sites:
  - line 49: `tmpOutDir = Files.createTempDirectory("kettle-compile-out")`
  - line 76: `tmpOutDir.toString` passed to Driver via `-d` arg
  - line 81: `new Driver().process(args, reporter, null)` — the harvest happens here
  - lines 127, 367-370: `deleteDirRecursive(...)` — the lines whose conditional bypass enables capture
  - line 593: `deleteDirRecursive` impl — keep or move to a shared utility under `kotlininterop.*` (shared package, both paths consume)

### SkipReason structure

- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — enum at top level of `kotlininterop` package (shared, both paths consume). New case `TastyEmissionFailed(detail: String)` adds to enum body. `isAvoidable` extension method gets a new arm: `case _: TastyEmissionFailed => false`. Mirrors `CompileTestFailure` arm exactly.

### Dependency wiring

- `build.sbt:33` — `"org.scala-lang" %% "tasty-core" % scala3Version % Test` (added in Phase 38). Edit: drop `% Test` to promote to Compile scope.
- New entry to add: `"ch.epfl.scala" %% "tasty-query" % "1.8.0" % Test`

### Spike harness pattern (Phase 38) reusable

- `plugin/src/test/scala/kotlininterop/spike/DriverHarvestSpike.scala` already proves the capture pattern — DriverEmissionHarnessTest reuses its classpath construction + extension synthesis approach.
- `plugin/src/test/scala/kotlininterop/TestUtils.scala` — Coursier-cache jar resolution + classloader, reuse for harness test.

### Phase 39 boundary already enforced

- `kotlininterop.tasty.*` files cannot import from `kotlininterop.legacy.*` (NoLegacyImportsFromTastyTest). DriverEmissionHarness must depend only on shared `kotlininterop.*` symbols (`SkipReason`, `Model`, `MetadataReader`, etc.) — not on `legacy.CompileTestHarness`. Copy-fork strategy honors this.

### Path utility scope question (potential extraction candidate)

- `deleteDirRecursive` (CompileTestHarness.scala:593) is the only mechanical helper that both paths need. Two options: (a) duplicate into DriverEmissionHarness, or (b) move to shared `kotlininterop.PathUtil` accessible to both. Phase 40 takes option (b) for hygiene — the function is pure mechanics with no semantic coupling. NoLegacyImportsFromTastyTest still passes because both paths import `kotlininterop.PathUtil`, not each other.

</code_context>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Phase 38 spike (architectural premise)
- `.planning/phases/38-driver-harvest-spike/38-CONTEXT.md` — Driver-harvest premise + tooling decisions
- `.planning/phases/38-driver-harvest-spike/38-VERDICT.md` — GO verdict + gaps
- `plugin/src/test/scala/kotlininterop/spike/DriverHarvestSpike.scala` — proven capture pattern

### Phase 39 boundary (must respect)
- `.planning/phases/39-module-split-+-package-marker/39-CONTEXT.md` — package boundary lock
- `plugin/src/test/scala/kotlininterop/NoLegacyImportsFromTastyTest.scala` — build-time enforcer

### Source of truth for harness fork
- `plugin/src/main/scala/kotlininterop/legacy/CompileTestHarness.scala` — copy template
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — enum + isAvoidable

### Project invariants (must preserve)
- `.planning/PROJECT.md` v2.5 STATE-01..07 lock — per-invocation result types, no `@volatile var`
- `.planning/PROJECT.md` Active scope — `avoidable_skip == 0` invariant on legacy path

</canonical_refs>

<specifics>
## Specific Ideas

- 2 plans suggested (planner may collapse to 1 if cheaper):
  - Plan 40-01: Dependency wiring + SkipReason + PathUtil extraction (TASTY-01 + TASTY-02 + TASTY-04 + path-utility move)
  - Plan 40-02: DriverEmissionHarness fork + smoke test (TASTY-03)
- Pre-commit gate: `sbt scalafmtCheckAll` + `sbt plugin/test` 358/358 pass + new harness test cases (5+ cases per kettle "generous coverage" rule).

</specifics>

<deferred>
## Deferred Ideas

- Substantive `TastyEmitter` impl — Phase 41 owns generator wiring
- Wrapper two-phase under capture — Phase 42 WRAP-01..03
- Tasty-query round-trip parity on inline-decompiled methods — Phase 44 PARITY-04
- IDE smoke (substantive) — Phase 45 IDE-01..02
- Eventual deletion of `legacy.CompileTestHarness` — v3.2+ per CUTOVER-03

</deferred>
