# 20-07 Gate Evidence — Phase 20's Both-Legs Close Gate

**Date:** 2026-09-05

This is Phase 20's designated closing-plan gate, backing the ONLY requirement tick of this phase —
**EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, CPARITY-01** — per ROADMAP.md's Phase 20
section (`.planning/ROADMAP.md`, "### Phase 20: Core v1.0 Surface Parity from a Plain Jar") and this
plan's own frontmatter. Every command below was run against the working tree at `HEAD` (`d9c55b9`,
20-06's docs commit), with `git status --porcelain` empty before starting.

**Both legs run, strictly sequentially, never concurrently:** confirmed `./gradlew --status` showed only
one IDLE daemon and no `BUSY` daemon before starting; every Gradle/scala-cli invocation below (both the
full gate, the per-module `--rerun` regression guard, and both showcases) ran to completion before the
next one was started — 3.3.8 fully finished (full gate, purity checks, `--rerun` guard, both showcases)
before 3.8.4 was started at all.

**Result: both matrix legs green, byte-identical test/module counts, no per-leg divergence found anywhere
in Phase 20's own surface.** Zero production code changed by this plan; `kettle-model`/`kettle-mapper`/
`kettle-tasty-emitter` `src/main` are byte-unchanged not just at this commit but across the WHOLE phase
(20-01 through this plan).

---

## ROADMAP Success Criterion 1 — front-end reconstructs the declaration surface from `@Metadata` + ASM

> "Given a plain kotlinc-built jar (no `dev.kettle` in its build), the front-end reconstructs the
> declaration surface from `@Metadata` ... AND reads the JVM-level facts `@Metadata` omits from `.class`
> bytecode via ASM ..."

**Commands (this plan, `--rerun`, both legs, real re-execution confirmed via on-disk XML):**
```
./gradlew :kettle-metadata-frontend:test --rerun \
  --tests "*MetadataReaderTest*" --tests "*ClasspathIndexTest*" --tests "*AsmFactTest*" \
  --tests "*MetadataTypeMappingTest*" --tests "*MetadataMemberExtractionTest*" \
  --tests "*MetadataClassExtractionTest*" --tests "*MetadataModuleExtractionTest*" \
  --tests "*MetadataVersionGroundTruthTest*" --tests "*MetadataSurfaceProbeTest*" \
  -PscalaTestVersion={3.3.8,3.8.4}
```

**Measured result:** `BUILD SUCCESSFUL` on both legs; on-disk XML for every named test class shows
`failures="0" errors="0"` with a fresh (this-session) timestamp on both legs
(`kettle-metadata-frontend/build/test-results/test/TEST-dev.kettle.metadata.*.xml`). `MetadataClassExtractor`
(20-04) reconstructs kind, both variance directions, primary/secondary constructors, visibility, modality,
companion/nested classes; `MetadataMemberExtractor`/`MetadataTypeMapperImpl` (20-03) reconstruct functions,
properties, type parameters (with the synthesized implicit `kotlin.Any?` bound — 20-05's bug fix #3);
`AsmClassFacts`/`JvmSignatureFacts` (20-02) supply the JVM-level facts `@Metadata` omits — `sourceFileOf`,
`nestingOf`, erased descriptor / `@JvmName` / accessor names straight off the metadata signature objects.

**One documented partial, not a silent gap** (flagged in 20-02's plan-checker review and carried forward
explicitly here rather than folded silently into "EXTRACT-02 done"): `AsmClassFacts.permittedSubclassesOf`
(the `PermittedSubclasses` attribute EXTRACT-02's own requirement text names explicitly) was added in
20-02 as a proven-never-throws field CAPTURE — proven against the real core fixture jar — but is **not yet
consumed by any mapping logic**. Phase 20's fixture set has no sealed-hierarchy construct to consume it
against; consumption is deferred to Phase 21 alongside the sealed-hierarchy construct itself
(`.planning/ROADMAP.md`'s Phase 21 goal), per 20-02-SUMMARY.md's own "Next Phase Readiness" note. EXTRACT-02
is Validated on the strength of every OTHER named fact in its requirement text (erased descriptor,
`@JvmName`, value-class-mangled name, `SourceFile`, `InnerClasses` nesting + static-ness,
`ACC_SYNTHETIC`/`ACC_BRIDGE` screening) — `PermittedSubclasses` is the one captured-but-unconsumed field,
named here explicitly rather than silently claimed closed, consistent with how BOUNDS-01/BOUNDS-02 were
documented as partial closes in v1.1.

---

## ROADMAP Success Criterion 2 — the classpath-wide classifier resolver

> "The classpath-wide classifier resolver indexes every entry in the dependency jar up front ... so every
> type-parameter and supertype reference is fully qualified and class-vs-interface is known; an unresolved
> classifier is a located skip-with-warning, never a crash ..."

**Commands:** same `:kettle-metadata-frontend:test --rerun` invocation above (Task 1's `ClasspathIndexTest`
is the direct proof; `MetadataClassExtractionTest`'s isolated unresolved-`Greeter` negative control and
`MetadataModuleExtractionTest`'s `@Metadata`-stripped negative control are the crash-never-happens proof).

**Measured result:** `ClasspathIndex.of(roots)` (20-02) — one up-front TOC pass per root (real `ZipFile`
enumeration / `Files.walk`), lazy+memoized `resolve()`, class-vs-interface answered from `KmClass.kind`
(`KotlinAuthored`) or ASM `ACC_INTERFACE` (`JavaOrMetadataless` fallback) — proven against a real N-root
classpath (`coreFixtureJar` + real `kotlin-stdlib-2.4.0.jar`), a real exploded directory, and a real
stripped-`@Metadata` class. `MetadataClassExtractor`'s isolated unresolved-`Greeter` test (20-04) confirms
no crash, conservative `superInterfaces`, exactly one located diagnostic naming `kettle/core/Greeter`.
`MetadataModuleExtractionTest`'s stripped-`Point.class` test confirms a located diagnostic naming
`kettle/core/Point` while every OTHER file in the same jar still extracts normally — the "skip with
warning, never abort" contract holds at both the per-classifier and per-class-file granularity.

**One documented, unexercised residual gap** (named in 20-03/20-04's own summaries, not new information):
`MetadataTypeMapper.classifierRef` (20-03, frozen) still resolves a classifier's raw dot-joined name
directly rather than through `ClassName.toAsmInternalName()` (20-04's own fix, confined to
`MetadataClassExtractor.kt`) — so a nested-class-shaped SUPERTYPE or sealed-subclass TYPE REFERENCE would
still trigger a spurious diagnostic even after `MetadataClassExtractor`'s own resolution succeeds. No
Phase 20 fixture exercises this path (Phase 21's sealed-hierarchy construct is the first that could);
named here for Phase 21's awareness, not a Phase 20 blocker — EXTRACT-03's own requirement text ("every
type-parameter and supertype reference is fully qualified") is fully met by the fixture set this phase
actually ships.

---

## ROADMAP Success Criterion 3 — rung-3 both-legs proof (CPARITY-01)

> "On BOTH matrix legs a real Scala 3 consumer compiles `-Werror` and executes ... against consumer-generated
> TASTY for: a plain class ..., a generic class with `in`/`out` variance, an `object` / companion object,
> and a top-level function + property (including a `@JvmMultifileClass` facade member ...)."

**Commands (this plan, `--rerun`, both legs):**
```
./gradlew :kettle-testkit:test --rerun \
  --tests "*CoreFixtureHygieneTest*" --tests "*CoreSurfaceProofTest*" --tests "*ConsumerJarProofTest*" \
  -PscalaTestVersion={3.3.8,3.8.4}
```

**Measured result — carried verbatim from 20-06, re-confirmed fresh by this plan on both legs:**
`CoreSurfaceProofTest` 9/9 green on BOTH legs; `ConsumerJarProofTest` (Phase 19's own regression guard) 6/6
green on BOTH legs. Per-leg concrete executed values (identical on both legs, no divergence):

| Construct | 3.3.8 | 3.8.4 |
|---|---|---|
| Point (`p.x + p.sum()`) | `4` | `4` |
| Crate (`c.item` after `Crate[Any]` widening) | `7` | `7` |
| Sink (`narrowed.accept(7)` after `Sink[Int]` narrowing) | `1` | `1` |
| Greeter/EnglishGreeter (`g.greet()`) | `"hi bob"` | `"hi bob"` |
| Registry (`greet()` / `size`) | `"registry"` / `3` | `"registry"` / `3` |
| Widget (`Widget.create(5).id`) | `5` | `5` |
| Utils facade (`alpha(1)+beta(3)+alphaTag.length`) | `13` | `13` |

**Measured `TastyAttributionPass.Report` for the whole core fixture (verbatim, either leg, from 20-06's
Test 9, re-confirmed by this plan's `--rerun`):**
```
patched=[Crate.class, EnglishGreeter.class, Greeter.class, Point.class, Registry.class, Sink.class, Widget.class]
created=[]
alreadyAttributed=[UtilsA$package.class, UtilsB$package.class]
runtimeBacking.backed=[Crate.class, EnglishGreeter.class, Point.class, Registry$.class, UtilsA$package$.class, UtilsB$package$.class, Widget$.class, Widget.class]
runtimeBacking.skipped=[]
```
`runtimeBacking.skipped` is empty — every shipped construct is backed, proven by real JVM execution
(`ConsumerJarOracle.assertRoundTrips`, never stopping at `.success`). The two multifile-facade parts'
own synthetic `$package` module classes are backed against the SAME shared `kettle/core/Utils` host without
conflict; the real host class itself is never patched or backed.

**No per-leg divergence found anywhere in this criterion** — every construct held identically on 3.3.8 and
3.8.4, matching 20-06's own original finding.

---

## ROADMAP Success Criterion 4 — the differential-equivalence test (EXTRACT-05)

> "The differential equivalence test compiles a fixture BOTH ways ... and diffs the emitted `kettle-model` /
> `.tasty`; any divergence is attributed to a named construct."

**Commands (this plan, `--rerun`, both legs):**
```
./gradlew :kettle-compiler-plugin:test --rerun --tests "*DifferentialEquivalenceTest*" -PscalaTestVersion={3.3.8,3.8.4}
```

**Measured result:** 4/4 green on both legs — `KModuleNormalizer` normalizes both independently-extracted
`KModule` trees (zeroes `KSourceLocation.line`, the one Audit-1 expected-divergent field; sorts every
non-semantically-ordered list) and `describe(...)` diffs positionally. Zero metadata-path diagnostics on
the clean fixture; independent per-construct attribution across all five locked rung-3 constructs; the
falsifiability control (a single renamed function) surfaces as exactly one named divergence line, proving
the harness is not a vacuous always-pass check.

**The normalized-divergence list this harness found and fixed (20-05, all inside
`kettle-metadata-frontend/src/main`, zero changes to `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`,
re-confirmed present and fixed by this plan's `--rerun`):**
1. Nested-class `KClassDecl.simpleName` was dot-qualified (`"Widget.Companion"`) instead of bare
   (`"Companion"`) — fixed via `tail.substringAfterLast('.')` in `MetadataClassExtractor.splitClassName`.
2. Kotlin's own built-in/magic classifiers (`Any`, `Int`, `String`, `CharSequence`, ... — measured via
   `unzip -l` against the real `kotlin-stdlib-2.4.0.jar`, zero physical `.class` files for any of the 34
   names checked) were flooding the diagnostics list — fixed with `KOTLIN_BUILTIN_CLASSIFIERS`.
3. `Crate<out T>`/`Sink<in T>`'s unbounded type parameter had an empty `upperBounds` at the metadata level
   vs IR's explicit `kotlin.Any?` (a real Fir2Ir fact) — fixed by synthesizing the same implicit nullable
   bound in `MetadataTypeMapper.toKTypeParam`.

After normalization, both front-ends (the shipped IR-plugin oracle and the metadata path) produce
`data class`-equal `KModule` trees for the whole core fixture — the differential harness is green, not
merely non-crashing.

---

## ROADMAP Success Criterion 5 — purity, byte-unchanged modules, both showcases, full downstream gate

> "`checkFrontendPurity` passes; `kettle-model` and `kettle-mapper` `src/main` are byte-unchanged (or
> `kettle-mapper` carries only the pre-blessed `KSourceLocation.UNKNOWN` tolerance); both showcases and the
> full downstream gate are green on both legs."

### 5a. Full gate, both legs, strictly sequential

```
./gradlew build --continue -PscalaTestVersion=3.3.8
```
`BUILD SUCCESSFUL in 8m 41s` — 60 actionable tasks: 25 executed, 35 up-to-date.

**Per-module test counts (`build/test-results/test/*.xml`), 0 failures / 0 errors across all 7 modules:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 177 | 0 | 0 |
| kettle-tasty-emitter | 416 | 0 | 0 |
| kettle-testkit | 65 | 0 | 0 |
| kettle-metadata-frontend | 55 | 0 | 0 |
| kettle-compiler-plugin | 436 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| **Total** | **1286** | **0** | **0** |

Then, only after Task 1 (3.3.8) was fully complete (confirmed no `BUSY` Gradle daemon):
```
./gradlew build --continue -PscalaTestVersion=3.8.4
```
`BUILD SUCCESSFUL in 9m 15s` — 60 actionable tasks: 22 executed, 1 from cache, 37 up-to-date (a genuine,
mostly-fresh re-execution, not a cache-served no-op).

**Per-module test counts, 3.8.4 leg — byte-identical to the 3.3.8 leg above, all 7 modules:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 177 | 0 | 0 |
| kettle-tasty-emitter | 416 | 0 | 0 |
| kettle-testkit | 65 | 0 | 0 |
| kettle-metadata-frontend | 55 | 0 | 0 |
| kettle-compiler-plugin | 436 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| **Total** | **1286** | **0** | **0** |

**No per-leg divergence — identical module/test counts, both legs, both 0 failures/errors.**

### 5b. `checkFrontendPurity` + `checkModelPurity`

```
./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity
```
`BUILD SUCCESSFUL in 2s` — both tasks executed and green; zero `kotlin-compiler`/dotc/Scala artifacts on
any of the frontend's four scanned classpaths; `kettle-model`'s denylist (including the `kotlin-metadata`/
`asm` tripwires added in Phase 19) still passes.

### 5c. `src/main` byte-unchanged — the WHOLE phase, not just this commit

```
$ git status --porcelain -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
(empty)
$ git log --oneline 9f03f9a..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
(empty)
```
`9f03f9a` is the commit immediately preceding Phase 20's first commit (`9063fd1`, 20-01 Task 1). Both
checks empty confirms `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` are byte-unchanged
across ALL of 20-01 through this closing plan — not merely at the current commit. `kettle-mapper` needed
neither the pre-blessed `KSourceLocation.UNKNOWN` tolerance nor any other change.

### 5d. Both showcases — REBUILT (not typechecked), both consumer legs

**3.3.8 leg** (`examples/feature-showcase/run.sh` and `examples/arrow-showcase/run.sh`, unmodified):
both scripts republish Kettle's 5 modules + `kotlin-lib` (real kotlinc + the real Kettle plugin) fresh,
then `scala-cli run scala-consumer/Main.scala` (the `.scala-cli` `//> using scala 3.3.8` directive pins
this leg). Both exit `0`, zero `AssertionError` occurrences. `feature-showcase` ends:
```
...
addU(2,3) = 5, wideU(2L,3L) = 5, byteU(7) = 7, shortU(9) = 9

Done.
```
`arrow-showcase` ends:
```
...
  Both(both scores provided, summing, 7)

Done.
```

**3.8.4 leg** (the `scala-cli --scala 3.8.4` override, per this plan's own instruction — Kettle's modules
and each `kotlin-lib` republished once more first, cached/no-op since nothing Scala-version-dependent
changed in the Kotlin build): `scala-cli run scala-consumer/Main.scala --scala 3.8.4` for both showcases.
Both exit `0`, zero `AssertionError` occurrences, output byte-identical to the 3.3.8 run above (confirmed
line-by-line) for both showcases — every v1.1-construct assertion and every Phase-20-relevant core-shape
line matches exactly.

**No per-leg divergence in either showcase.**

---

## Deviation account

**No divergence found anywhere in this gate — every criterion evidenced cleanly on the first attempt, both
legs.** Zero production code changed by this plan (`git status --porcelain -- '*/src/*'` empty throughout);
the only files this plan touches are `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`,
and this document. No Rule 1-4 auto-fix was needed during this plan's own execution — every fix this gate's
evidence reports (the `ConsumerJarOracle` kotlin-stdlib classpath fix, the three metadata-front-end bugs)
was already made and committed in 20-05/20-06; this gate only re-confirms them fresh on both legs.

---

## Summary

- **3.3.8 leg:** full gate `BUILD SUCCESSFUL in 8m 41s` (1286 tests, 0 failures/errors, 7 modules);
  purity guards green; `--rerun` regression guard green across all 13 named test classes (fresh on-disk
  XML, this session); both showcases rebuilt and executed clean.
- **3.8.4 leg:** full gate `BUILD SUCCESSFUL in 9m 15s` (1286 tests, 0 failures/errors — identical counts
  to 3.3.8); purity guards green (shared, both-legs-independent task); `--rerun` regression guard green
  across all 13 named test classes; both showcases rebuilt (republish + `scala-cli --scala 3.8.4`
  override) and executed clean, output byte-identical to 3.3.8.
- **CPARITY-01's rung-3 proof**: all four locked constructs + interface inheritance execute identical
  concrete values on both legs; `runtimeBacking.skipped` empty; measured `TastyAttributionPass.Report`
  recorded verbatim above.
- **EXTRACT-05's differential-equivalence test**: 4/4 green both legs, zero diagnostics on the clean
  fixture, one falsifiable divergence control passing.
- **`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged across the WHOLE
  phase** (`9f03f9a..HEAD`, not just this commit).
- **One documented partial** (EXTRACT-02's `PermittedSubclasses` — captured, not yet consumed; deferred to
  Phase 21) and **one documented, unexercised residual gap** (`MetadataTypeMapper.classifierRef`'s
  nested-class-name resolution; deferred to Phase 21) — both named explicitly above, neither blocking this
  gate's own five ROADMAP criteria.
- **No 3.3.8-vs-3.8.4 divergence found anywhere in Phase 20's surface.**

**Both-legs gate complete. EXTRACT-01, EXTRACT-02, EXTRACT-03, EXTRACT-05, EXTRACT-06, and CPARITY-01 are
Validated by this evidence — see the REQUIREMENTS.md ticks this same plan makes.**
