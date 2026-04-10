# Roadmap: Kettle

## Milestones

- **v1.0 Universal Generator** — Phases 1-3 (shipped 2026-04-10)
- **v1.1 Inline Classes** — Phases 4-7 (in progress)

## Phases

<details>
<summary>v1.0 Universal Generator (Phases 1-3) — SHIPPED 2026-04-10</summary>

- [x] Phase 1: Type Safety (2/2 plans) — completed 2026-04-09
- [x] Phase 2: Validation + Architecture (2/2 plans) — completed 2026-04-09
- [x] Phase 3: Universal Coverage (2/2 plans) — completed 2026-04-10

See: `.planning/milestones/v1.0-ROADMAP.md` for full details.

</details>

### v1.1 Inline Classes (In Progress)

**Milestone Goal:** Generate correct Scala extension methods for Kotlin inline class receivers and parameters — mapping inline classes to opaque type wrappers with zero compilation errors maintained across all existing jars.

- [x] **Phase 4: Detection + Registry** - Scan k=1 Class entries, build inline class registry, fix verification layer (completed 2026-04-10)
- [x] **Phase 5: Wrapper Generation** - Generate Scala opaque type wrappers with companion factory methods (completed 2026-04-10)
- [ ] **Phase 05.1: Code Quality (Review Notes)** - scalafmt, optional braces, hardcoded names, explicit nulls, Arrow, arity >5, sequence to runtime
- [ ] **Phase 6: Extension Generation** - Generate -impl static call bodies, skip mangled names, add runtime tests
- [ ] **Phase 7: Coverage + Validation** - Validate Duration, unsigned types, maintain zero regression

## Phase Details

### Phase 4: Detection + Registry
**Goal**: The pipeline knows which Kotlin classes are inline, what their underlying JVM types are, and can pass inline class receivers through verification
**Depends on**: Phase 3 (v1.0 complete)
**Requirements**: DET-01, DET-02, VER-01, VER-02
**Success Criteria** (what must be TRUE):
  1. MetadataReader scans k=1 Class entries and the skip report shows Duration methods as detected (not silently absent)
  2. The inline class registry maps kotlin/time/Duration to underlying JVM type `J` (long)
  3. BytecodeVerifier accepts a `long` receiver when the metadata receiver is `kotlin.time.Duration`
  4. TypeMapper resolves inline class types via the registry rather than returning an unmapped fallback
**Plans**: 2 plans
Plans:
- [x] 04-01-PLAN.md — Detection infrastructure (InlineClassInfo model, MetadataReader k=1 scanning, SkipReason variant)
- [x] 04-02-PLAN.md — Registry wiring (TypeMapper + BytecodeVerifier registration, GeneratorMain pipeline)

### Phase 5: Wrapper Generation
**Goal**: Generated output contains Scala opaque type wrappers for all detected inline classes, with factory and unwrap methods, usable as extension method receiver types
**Depends on**: Phase 4
**Requirements**: REP-01, REP-02
**Success Criteria** (what must be TRUE):
  1. `Duration.scala` (or equivalent) is present in generated output with `opaque type Duration = Long`
  2. The wrapper object exposes an `apply` factory and a `rawValue` unwrap method
  3. The generated wrappers compile cleanly as a standalone unit (no references to undefined types)
  4. CompileTestHarness successfully compiles wrapper files before extension files that reference them
**Plans**: 2 plans
Plans:
- [ ] 05-01-PLAN.md — WrapperGenerator with opaque type generation, SkipReason.WrapperCompileFailed, unit tests
- [ ] 05-02-PLAN.md — CompileTestHarness two-pass compilation, GeneratorMain pipeline wiring

### Phase 05.1: Code Quality (Review Notes) (INSERTED)

**Goal**: Address all remaining code review notes — scalafmt reformat, optional braces syntax, eliminate hardcoded names, move embedded Kotlin strings to resource files, enable explicit nulls, simplify Arrow conversions, resolve IJ hints, use named tuples, support function arity >5, move generateSequenceForComprehension to runtime module. Defer skip-reason-empty and TASTy generation to future milestones.
**Depends on**: Phase 5
**Requirements**: RN-01, RN-02, RN-03, RN-04, RN-05, RN-06, RN-07, RN-08, RN-09, RN-10, RN-11, RN-12, RN-13
**Success Criteria** (what must be TRUE):
  1. `sbt scalafmtCheckAll` passes with no formatting violations
  2. Optional braces syntax used for map/flatMap/filter/etc throughout codebase
  3. No hardcoded type/class names in CodeGenerator/TypeMapper — all derived from registry or config
  4. Embedded Kotlin code strings moved to resource files loaded at runtime
  5. `missingJvmClassMethods` set is empty (all methods verified or skipped with reason)
  6. Function arity >5 supported in generateTopLevelDelegation
  7. `generateSequenceForComprehension` and similar live in runtime module or read from external template
**Plans**: 5 plans
Plans:
- [ ] 05.1-01-PLAN.md — scalafmt plugin, full reformat, optional braces, RN-12/RN-13 verification
- [ ] 05.1-02-PLAN.md — Sequence for-comprehension to runtime, FunctionN dynamic wrapper (arity >5)
- [ ] 05.1-03-PLAN.md — Arrow fold() simplification, IJ hints, named tuples
- [ ] 05.1-04-PLAN.md — missingJvmClassMethods SkipReason migration, hardcoded names audit
- [ ] 05.1-05-PLAN.md — Enable -Yexplicit-nulls compiler flag, fix Java API boundaries

### Phase 6: Extension Generation
**Goal**: Extension methods on inline class receivers are generated with correct `-impl` static dispatch call bodies; hash-mangled operator names are cleanly skipped; runtime tests confirm actual method dispatch
**Depends on**: Phase 5
**Requirements**: GEN-01, GEN-02, GEN-03
**Success Criteria** (what must be TRUE):
  1. A generated extension method on `Duration` calls `DurationKt.methodName-impl(self.rawValue, args...)` — verified by inspecting generated source
  2. Hash-mangled methods (e.g. `plus-LRDsOJo`) appear in the skip report under `InlineClassMangledMethod` rather than generating broken code
  3. A runtime integration test (not just compile-test) calls at least one Duration extension method and asserts a correct return value
**Plans**: TBD

### Phase 7: Coverage + Validation
**Goal**: Duration extensions work end-to-end in the runtime test, unsigned type extensions generate correctly, and zero compilation errors are maintained across all four existing jars
**Depends on**: Phase 6
**Requirements**: COV-01, COV-02, COV-03
**Success Criteria** (what must be TRUE):
  1. `kotlin.time.Duration` extension methods generate and the runtime integration test passes with correct values
  2. UInt, ULong, UByte, and UShort extension methods generate without compilation errors
  3. Running the generator against kotlin-stdlib, arrow-core, kotlinx-datetime, and kotlinx-io produces zero compilation errors (same gate as v1.0)
  4. The skip report shows categorized counts for `InlineClassMangledMethod` across all four jars
**Plans**: TBD

## Progress

| Phase | Milestone | Plans Complete | Status | Completed |
|-------|-----------|----------------|--------|-----------|
| 1. Type Safety | v1.0 | 2/2 | Complete | 2026-04-09 |
| 2. Validation + Architecture | v1.0 | 2/2 | Complete | 2026-04-09 |
| 3. Universal Coverage | v1.0 | 2/2 | Complete | 2026-04-10 |
| 4. Detection + Registry | v1.1 | 2/2 | Complete | 2026-04-10 |
| 5. Wrapper Generation | 2/2 | Complete   | 2026-04-10 | - |
| 05.1. Code Quality | v1.1 | 0/5 | Planned | - |
| 6. Extension Generation | v1.1 | 0/? | Not started | - |
| 7. Coverage + Validation | v1.1 | 0/? | Not started | - |
