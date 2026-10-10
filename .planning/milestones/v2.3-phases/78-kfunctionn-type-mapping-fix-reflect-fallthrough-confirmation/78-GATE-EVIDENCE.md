# Phase 78 Gate Evidence

**Gate run date:** 2026-10-09
**Gate commands:**
```
./gradlew :kettle-mapper:test :kettle-compiler-plugin:test :kettle-testkit:test --continue
./gradlew :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue
```

## Roadmap Success Criteria (Phase 78)

1. **PASS** — A real Scala 3 consumer resolves and compiles against a Kettle-derived member typed
   `KFunction1<...>`/`KFunction2<...>` on both the compiler-plugin and consumer-metadata-frontend paths.
   Evidence: `KReflectTypeAcceptanceTest` (78-01) -- `KFunction0, KFunction1 and KFunction2 typed members
   resolve and execute from Scala on the IR plugin path` / `... on the metadata path`, both green on
   default/testKt19/testKt20.
2. **PASS** — A permanent acceptance test confirms `KProperty0/1/2`, `KMutableProperty0/1/2`, `KClass`,
   `KCallable`-typed Kettle members derive cleanly through both generation paths with zero
   `RuntimeBackingPass` misfire. Evidence: `KReflectTypeAcceptanceTest` (78-01) -- `KProperty,
   KMutableProperty, KClass and KCallable typed members resolve and execute from Scala on the IR plugin
   path` / `... on the metadata path`, both green on default/testKt19/testKt20, zero Kettle warnings, zero
   runtime-backing skips.
3. **PASS** — A permanent acceptance test proves a real Scala 3 consumer calling the full rich
   `kotlin-reflect` surface (`KClass.members`, `KCallable.parameters`/`.returnType`, `.call(...)`/
   `.callBy(...)`) against a genuinely Kettle-derived (in-place-patched) class succeeds when
   `kotlin-reflect.jar` is present, and throws `KotlinReflectionNotSupportedError` when absent. Evidence:
   `KReflectRichSurfaceAcceptanceTest` (78-02) -- both tests green on default, testKt19, testKt20.
4. **PASS** — Zero new `kettle-runtime` bridge code and zero Scala-3-side reflection facade added.
   Evidence: `git diff --stat ad62f53a..HEAD -- kettle-runtime kettle-tasty-emitter kettle-consumer
   kettle-metadata-frontend` is empty for `kettle-runtime`/`kettle-tasty-emitter`/`kettle-consumer`; the
   only touched module is `kettle-metadata-frontend` (`MetadataTypeMapper.kt` +
   `ClassifierRefNormalizationTest.kt`), a documented 78-01 deviation (Rule 1 -- bug, a second independent
   occurrence of the same no-`.class`-file bug shape, directly blocking 78-01's own required metadata-path
   acceptance test; see `78-01-SUMMARY.md`).

## Gate Run Results

| Task | Result | Detail |
|------|--------|--------|
| `:kettle-mapper:test` | PASS (UP-TO-DATE) | Previously green with current inputs; no fresh execution needed this run. |
| `:kettle-compiler-plugin:test` | PASS | 501 tests PASSED, 0 FAILED. |
| `:kettle-testkit:test` | PASS (disclosed pre-existing failures) | 271 tests completed, 2 failed, 1 skipped -- `DataObjectFixtureTest` and `RequestBodyFixtureTest`, see reproduction below. |
| `:kettle-compiler-plugin:testKt19` | PASS (UP-TO-DATE) | Previously green in a full, unfiltered run earlier this session (0 FAILED). |
| `:kettle-compiler-plugin:testKt20` | PASS | Fresh full run, 534 tests PASSED, 0 FAILED. |

## Pre-existing Failure Reproduction

`DataObjectFixtureTest > a data object case of a sealed interface participates in an exhaustive match` and
`RequestBodyFixtureTest > a Scala subclass implements only the genuinely abstract members` both fail
identically at the pre-phase commit `ad62f53a` (before any Phase 78 commit), reproduced in a disposable
worktree:

```
git worktree add <scratch>/pre78 ad62f53a
cd <scratch>/pre78
./gradlew :kettle-testkit:test --tests "dev.kettle.testkit.*DataObjectFixtureTest" \
  --tests "dev.kettle.testkit.*RequestBodyFixtureTest" --continue
# -> 10 tests completed, 2 failed (same two classes, same assertions)
git worktree remove <scratch>/pre78 --force
```

This matches `.planning/STATE.md`'s own long-standing history of these same two failing classes across
many prior phases (e.g. Phase 75/76/77 gate notes). Not introduced by Phase 78.

## Verdict

**PHASE78-GATE: PASS** (disclosed: the two kettle-testkit failures are pre-existing, proven on the
pre-phase commit, and unrelated to any Phase 78 commit).
