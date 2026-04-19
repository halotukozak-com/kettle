# Phase 18: Arrow NEL/NSet Wrapper Fix - Context

**Gathered:** 2026-04-19 (autonomous / Claude's Discretion)
**Status:** Ready for planning

<domain>
## Phase Boundary

Make `arrow.core.NonEmptyList<E>` and `arrow.core.NonEmptySet<E>` produce compilable opaque-type wrappers via `WrapperGenerator.renderWrapper` (not the type-alias fallback that currently fires because compile-test fails). Root cause per REQUIREMENTS.md: missing `kotlin/collections/ListIterator` + `MutableListIterator` entries in `TypeMapper.classNameMap` cause `Not found: type ListIterator`, and `usesTypeParam` scoping at `WrapperGenerator.scala:560` may be too conservative for generic inline classes whose proxy methods reference `E` only through nested type arguments (e.g. `kotlin.collections.List<E>` return types).

</domain>

<decisions>
## Implementation Decisions

### TypeMapper.classNameMap additions (NEL-01)
- Add two entries directly after line 134 (existing `MutableSet` entry):
  - `"kotlin/collections/ListIterator" -> "java.util.ListIterator"`
  - `"kotlin/collections/MutableListIterator" -> "java.util.ListIterator"`
- Rationale: Kotlin's `ListIterator` / `MutableListIterator` are compile-time fictions over `java.util.ListIterator` on the JVM (same pattern as `kotlin/collections/List` → `java.util.List` at line 131).

### renderWrapper usesTypeParam investigation (NEL-02)
- `usesTypeParam` at line 560 currently only scans the direct `KotlinType.className` and shallow arguments. For a generic wrapper like `NonEmptyList[E]`, a proxy method returning `kotlin.collections.List<E>` DOES reference `E`, but only through nested type arguments. Verify the current `referencesTypeParam` recursion (lines 558-559) handles this — if it does NOT, fix it to recurse through `t.arguments`.
- If the recursion is already correct (just checking `arguments.flatMap(_.argType)`), the fix may instead need to check proxy methods WITHOUT generic type parameters in the method signature but whose *receiver* is parameterized — i.e., methods that use `E` implicitly through the wrapper's type. Add `[E]` to those methods too.
- Planner should start by writing a failing test that exercises NEL wrapper compilation, then investigate which of the two root causes (nested args vs. implicit-receiver) actually manifests, then fix precisely that.

### CompileTestHarness wrapper validation (NEL-03, NEL-04)
- The existing compile-test that falls back to type alias when renderWrapper fails. Verify after the fixes above, NEL and NSet wrappers compile on Pass 1 — no `WrapperCompileFailed` entry for either.
- Add an explicit test that asserts `WrapperCompileFailed` contains neither `NonEmptyList` nor `NonEmptySet` in its list after a full generation run on an Arrow-bearing test fixture.

### Method recovery count (NEL-05)
- After the fix, the generated output should contain ≥10 additional NEL-specific extension methods that were previously pruned by the type-alias fallback path. Planner picks the specific grep assertion (e.g., count of `extension` blocks referencing `NonEmptyList`) based on a post-fix regeneration.

### Result[T] regression guard (NEL-06)
- Existing `KotlinResultTest` must still pass — `kotlin.Result[T]` wrapper must continue to compile with zero `WrapperCompileFailed` entries. If the `usesTypeParam` fix changes method-level `[T]` threading for `Result`, verify no regression (this is the highest-risk part: Result<T> has similar generic shape but has passed all prior phases; the fix must be surgical).

### Claude's Discretion
- Whether the fix is one plan or two (one for classNameMap additions + one for usesTypeParam investigation+fix).
  - Recommendation: 2 plans — Plan 1 does the TypeMapper addition + assertion (small, mechanical, low-risk). Plan 2 does the renderWrapper investigation + fix with tests.
- Exact shape of the regression test for Result[T] (re-run KotlinResultTest, or add a dedicated grep assertion on `kotlin_Result_wrapper.scala`).

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `TypeMapper.scala:106-134` — existing `classNameMap` entries show the exact pattern for kotlin/collections mappings.
- `WrapperGenerator.scala:525-600` — `renderWrapper` structure is known. `usesTypeParam` check at line 560 is the suspected culprit for NEL-02.
- `plugin/src/test/scala/kotlininterop/WrapperGeneratorTest.scala` (or similar) — existing wrapper tests to model NEL/NSet assertions after.

### Established Patterns
- Every generator fix is accompanied by a unit test at `plugin/src/test/scala/kotlininterop/` and (ideally) an end-to-end assertion run against example fixtures.
- Compile-test harness already produces `WrapperCompileFailed` skip reasons — use those as observable truth for the fix.

### Integration Points
- Arrow module (`arrow/src/main/scala/kotlin/interop/arrowConversions.scala`) may need additional extension methods exposed post-fix, but that's out of scope unless the new wrapper requires explicit conversion givens.

</code_context>

<specifics>
## Specific Ideas

From REQUIREMENTS.md:
- Must add exactly two entries to `classNameMap` — no more, no less.
- Investigate `usesTypeParam` at line 554 (REQUIREMENTS.md text; confirmed at line 560 in source).
- NEL and NSet must BOTH compile via Pass 1 (not type alias fallback).
- Generated method count must increase by ≥10 NEL-specific methods.
- `KotlinResultTest` MUST NOT regress.

</specifics>

<deferred>
## Deferred Ideas

- Arrow `Either.Left` / `Either.Right` NothingType skips (5 cases) — structural per SkipReason enum, not in Phase 18 scope.
- NEL-specific Arrow conversions (beyond what the generated wrapper provides) — out of scope unless required to make the tests pass.

</deferred>
