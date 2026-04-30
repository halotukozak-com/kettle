# Phase 12: Type System Boxing - Context

**Gathered:** 2026-04-15
**Status:** Ready for planning

<domain>
## Phase Boundary

Phase 12 delivers two narrow root-cause fixes by extending `CodeGenerator.javaGenericContainers`:

1. **BoxingMismatch → 0** — Add `kotlin/ranges/ClosedFloatingPointRange` and `kotlin/ranges/OpenEndRange` to `javaGenericContainers`. Methods returning these types currently skip via `hasReturnTypeBoxingIssue`. Once in the main set, `toScalaTypeBoxed` handles them correctly via the existing boxing machinery. ~4 skips eliminated.

2. **ComparatorParam → 0** — Add `java/util/Comparator` to `javaGenericContainers`. Primitive-array Comparator methods (`maxWith`, `minWith`, `sortedWith`, `sortWith`) currently skip via a hardcoded filter. Once `Comparator<Int>` is treated like `List<Int>` and gets boxed to `Comparator<Integer>`, the methods generate correctly. ~40 skips eliminated.

**In scope:** BOX-01, BOX-02, BOX-03 (3 requirements).

**Out of scope (other phases):** Facade closure + detection wiring (Phase 13), InlineClassMangledMethod (Phase 14), success gate verification (Phase 15).

</domain>

<decisions>
## Implementation Decisions

### Core change

- `javaGenericContainers` additions (definitive list, in this order):
  - `"kotlin/ranges/ClosedFloatingPointRange"`
  - `"kotlin/ranges/OpenEndRange"`
  - `"java/util/Comparator"`

### Filter cleanup

- **`hasReturnTypeBoxingIssue` helper and its `BoxingMismatch` trackFilter step**: Claude's discretion — remove if redundant (the main boxing machinery now covers it) or keep as belt-and-suspenders. If removed, document in the commit.
- **`ComparatorParam` trackFilter step on primitive-array receivers**: Claude's discretion — remove if the additions fully resolve, or narrow further if compile-test reveals residual ambiguity. The SkipReason enum case stays (may still be emitted from BytecodeVerifier ambiguity check later in Phase 13).

### Test strategy

- **Claude's discretion** — minimum: `sbt plugin/test` (143 tests) + `sbt example/compile` (verify zero compilation errors across all 4 jars).
- If baseline-diff of generated output is cheap: do it. If expensive: compile-test is sufficient proof.

### Commit granularity

- **Claude's discretion** — single atomic commit acceptable since both changes touch the same `javaGenericContainers` set and must be tested together (per research: "both must be one phase to avoid double test runs"). Split only if TDD RED/GREEN naturally separates them.

### Success gate for this phase

- Skip report shows `BoxingMismatch: 0` and `ComparatorParam: 0`
- All 143 plugin tests pass
- Zero compilation errors across kotlin-stdlib, arrow-core, kotlinx-datetime, kotlinx-io
- Generated method count increases by ~44 (was ~1400; now ~1444 baseline for Phase 13)

### Claude's Discretion

All technical decisions are Claude's: filter cleanup, test strategy, commit granularity, whether to update tests for the previously-skipped methods (likely yes — new positive tests for rangeTo on Float, maxWith on IntArray).

</decisions>

<canonical_refs>
## Canonical References

**Downstream agents MUST read these before planning or implementing.**

### Project-level
- `.planning/PROJECT.md` — kettle vision and v2.1 active milestone
- `.planning/REQUIREMENTS.md` — BOX-01, BOX-02, BOX-03 requirement text
- `.planning/STATE.md` — current milestone status

### Research (this milestone)
- `.planning/research/SUMMARY.md` — Phase 12 rationale; data dependency on Phase 11 (ScalaBuiltinShadow) none
- `.planning/research/FEATURES.md` — measured counts: BoxingMismatch 4, ComparatorParam 40
- `.planning/research/ARCHITECTURE.md` — Phase 12 component touch points (single surface: CodeGenerator + TypeMapper)
- `.planning/research/PITFALLS.md` — WARNING: broadening `javaGenericContainers` flips `needsBoxing` for unrelated methods; verify with full test suite

### Phase 11 context (carries forward)
- `.planning/phases/11-foundation/11-CONTEXT.md` — filter chain ordering conventions; skip report structure (avoidable vs inherent)
- `.planning/phases/11-foundation/11-VERIFICATION.md` — Phase 11 verified state

### Source files Phase 12 will modify
- `plugin/src/main/scala/kotlininterop/CodeGenerator.scala` — extend `javaGenericContainers` Set (~line 1074-1119); possibly remove `hasReturnTypeBoxingIssue` helper (~line 1172-1179); possibly remove `BoxingMismatch` + `ComparatorParam` trackFilter steps (~line 144-169)
- `plugin/src/test/scala/kotlininterop/CodeGeneratorTest.scala` — positive tests for rangeTo on Float/Double receivers and maxWith/sortedWith on IntArray

### Source files Phase 12 will reference (read, not modify)
- `plugin/src/main/scala/kotlininterop/TypeMapper.scala` — `toScalaTypeBoxed` logic
- `plugin/src/main/scala/kotlininterop/SkipReason.scala` — BoxingMismatch and ComparatorParam enum cases (both may remain in enum even if filters removed — SkipReason stays declared)

</canonical_refs>

<code_context>
## Existing Code Insights

### Reusable Assets
- `javaGenericContainers` Set at `CodeGenerator.scala:1074` — already has 33 entries; new additions slot in cleanly
- `hasJavaContainerPrimitiveBoxing` (`CodeGenerator.scala:1125`) — already handles the recursion; just needs new containers in the Set to work
- `toScalaTypeBoxed` in `TypeMapper.scala:52` — already boxes primitive type args; automatic pickup once new containers are in the Set
- `needsBoxing` flag in `buildMethodDef` (`CodeGenerator.scala:489`) — already flips render path; no change needed

### Established Patterns
- **Single Set is the control surface**: The whole Phase 12 surgery is adding 3 strings to `javaGenericContainers`. All other logic is data-driven off this set.
- **Remove-the-skip pattern**: Phase 11 showed the pattern — invert filter into generation. Phase 12 does the same for BoxingMismatch and ComparatorParam skips.
- **hasReturnTypeBoxingIssue is redundant after the fix**: Once `ClosedFloatingPointRange` and `OpenEndRange` are in `javaGenericContainers`, `hasJavaContainerPrimitiveBoxing` catches them, `needsBoxing` fires, `toScalaTypeBoxed` renders correctly — the skip is no longer needed.

### Integration Points
- CodeGenerator filter chain (lines 144-169): BoxingMismatch and ComparatorParam trackFilter steps likely disappear
- CodeGenerator line 1074-1119 (`javaGenericContainers`): additions go here
- CodeGenerator line 1172-1179 (`hasReturnTypeBoxingIssue`): dead code candidate after fix

</code_context>

<specifics>
## Specific Ideas

- If `hasReturnTypeBoxingIssue` is removed, the `problematicReturnTypes` literal Set inside it is also dead. Drop both.
- `BoxingMismatch` and `ComparatorParam` SkipReason cases stay in the enum — they're reserved for future use and removing them breaks exhaustive matches in `SkipReport`.
- Phase 13's `OverloadConflict` wiring may retrofit to emit `PrimitiveArrayAmbiguity` for cases where Comparator boxing alone doesn't disambiguate. Phase 12 doesn't need to predict this; just remove the current `ComparatorParam` skip.

</specifics>

<deferred>
## Deferred Ideas

- If compile-test fails on a specific previously-skipped method after the change (signature regression on unrelated methods): fall back to narrower container-specific boxing rather than restoring the skip.
- Adding more range types (e.g. `kotlin/ranges/IntRange`, `LongRange`) to `javaGenericContainers` — they already work via primitive-specific range encoding; no need.

</deferred>

---

*Phase: 12-type-system-boxing*
*Context gathered: 2026-04-15 (user opted to skip discussion — pure infrastructure phase)*
