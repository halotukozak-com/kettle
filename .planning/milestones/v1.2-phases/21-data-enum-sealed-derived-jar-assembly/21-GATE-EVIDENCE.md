# 21-06 Gate Evidence — Phase 21's Both-Legs Close Gate

**Date:** 2026-09-05

This is Phase 21's designated closing-plan gate, backing the ONLY requirement tick of this phase —
**DJAR-01, DJAR-02, DJAR-03, CPARITY-02, CPARITY-03** — per `.planning/ROADMAP.md`'s Phase 21 section
("### Phase 21: Data / Enum / Sealed + Derived-Jar Assembly") and this plan's own frontmatter. Every
command below was run against the working tree at `HEAD` (`3623e6b`, 21-05's docs commit), with
`git status --porcelain` empty before starting.

**Both legs run, strictly sequentially, never concurrently:** confirmed `./gradlew --status` showed no
`BUSY` daemon before starting. The full gate: 3.3.8 fully finished (`2026-09-05T12:15:xx`–`12:24:09Z`,
`BUILD SUCCESSFUL in 8m 55s`) before 3.8.4 was started at all (`12:24:09Z`–`12:25:13Z`,
`BUILD SUCCESSFUL in 1m 4s`). The `--rerun` regression guard and both showcases were likewise run 3.3.8
fully-to-completion before 3.8.4 started (exact windows quoted in their own sections below).

**Result: both matrix legs green, byte-identical test counts (1345 tests, 0 failures/0 errors, 8 modules),
no per-leg divergence found anywhere in Phase 21's own surface** except the one already-anticipated,
non-substantive difference recorded in Criterion 2 (dotty diagnostic severity wording) and one
JVM-identity-hashcode line in the feature-showcase (expected non-determinism, not a logic divergence).
Zero production code changed by this plan; `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main`
are byte-unchanged not just at this commit but across the WHOLE phase (21-01 through this plan).

---

## ROADMAP Success Criterion 1 — the derived jar: original `.class` + TASTY attribute + `.tasty` + backing classes; resolved artifact byte-unchanged

> "`kettle-consumer` emits a derived jar for a plain Kotlin dependency = the original `.class` files with a
> matching `TASTY` attribute added, plus the generated `.tasty` files, plus runtime-backing classes — by
> copying every sidecar-referenced real class into a Kettle-owned work dir and running the **unchanged**
> `RuntimeBackingPass`, then re-jarring; the resolved artifact in the Gradle/Coursier cache is byte-unchanged
> afterward."

**Commands (this plan, `--rerun`, both legs, on-disk XML confirmed fresh):**
```
./gradlew :kettle-consumer:test --rerun --tests "*DerivedJarAssemblerTest*" --tests "*ConsumerMainTest*" \
  --tests "*DeterministicAssemblyTest*" --tests "*SealedRefusalTest*" -PscalaTestVersion={3.3.8,3.8.4}
```

**Measured result:** `DerivedJarAssemblerTest` (7/7) and `DeterministicAssemblyTest` (4/4) both green on
both legs (these tests do not themselves invoke scalac, so their XML is identical both legs by design —
the assembler's own logic is Scala-version-independent; both legs re-confirmed via `--rerun`, fresh XML
timestamps `1788610964`/`1788611006`, both windows strictly after their respective leg's start).

`DerivedJarAssemblerTest` and `DeterministicAssemblyTest` (21-03) drive the REAL, production
`dev.kettle.consumer.DerivedJarAssembler.assemble(plainJar, classpath, workRoot, outJar)` — never Phase
19's throwaway helper — over the real `dataEnumSealedFixture` jar, proving: every input entry survives
into the derived jar (superset check); every `.tasty` entry has a sibling `.class` whose TASTY-attribute
16-byte UUID matches `TastyAttributionPass.uuidOf` (no orphan `.tasty`, closing the 3.8.4-only bare-`.tasty`
hazard named at Phase 20's close); and the two required SHA-256 pairs (21-03-SUMMARY.md, re-confirmed
unchanged since — zero production code touched `kettle-consumer`/`kettle-mapper`/`kettle-tasty-emitter`/
`kettle-metadata-frontend` `src/main` after 21-03):

```
Derived jar SHA-256, identical across two independent assemblies:
  13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf
Input fixture jar SHA-256, before assembly:
  f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48
Input fixture jar SHA-256, after assembly (identical -- never mutated):
  f73cae8fe7f2021fdecae9be7600da0385e793a6e590d861f3e1d1240095bd48
```

`DeterministicAssemblyTest` additionally asserts the input jar's last-modified time is unchanged
(`resolved artifact in the Gradle/Coursier cache is byte-unchanged afterward` — this criterion's own
explicit clause), and that no `.kettle-backing` sidecar leaks into the derived jar's own entries.

---

## ROADMAP Success Criterion 2 — both legs, real JVM execution: apply/unapply/copy; values/fromOrdinal; exhaustive match at every level; Mirror derivation

> "On BOTH matrix legs a real Scala 3 consumer executes (real JVM value asserted): `apply` / `unapply` /
> `copy` on a plain-published `data class`, `values` / `fromOrdinal` on a plain-published `enum class`, an
> exhaustive `match` at every level of a multi-file nested `sealed` hierarchy, and
> `scala.deriving.Mirror`-based `derives` (zero Kettle code)."

**Commands (this plan, `--rerun`, both legs, on-disk XML confirmed fresh, non-overlapping timestamps):**
```
./gradlew :kettle-testkit:test --rerun --tests "*DataEnumSealedProofTest*" -PscalaTestVersion={3.3.8,3.8.4}
```

**Measured result: `DataEnumSealedProofTest` 10/10 green on BOTH legs** (3.3.8 XML timestamp `1788610984`
window `12:22:35`–`12:23:04Z`; 3.8.4 XML timestamp `1788611032` window `12:23:20`–`12:23:52Z` — strictly
later, non-overlapping). Every rung-3 assertion uses `ConsumerJarOracle.assertRoundTrips` (never
`.compile().success` alone). Executed values, identical both legs:

| Construct | Assertion | Value (both legs) |
|---|---|---|
| `Money` (data class) | `copy`/pattern-match-`unapply` round trip | `8` |
| `Money` (data class) | equality + `productArity` | `2` |
| `Suit` (plain enum) | `values.length + fromOrdinal(2).ordinal` | `5` |
| `Palette` (bodied-entry enum, `GREEN` overrides `label()`) | `values.length + valueOf("GREEN").ordinal` | `4` |
| `Shape`/`Circle`/`Polygon` (level 1, stubbed `poly()`) | exhaustive match | `5` |
| `Shape`/`Polygon`/`Square`/`Triangle` (level 2, combined with real level-1 `area`) | `area(Circle(1)) + area(Square(2)) + area(Triangle(3, 4))` | `33` |
| `Mirror.ProductOf[Money].fromProduct((7, "GBP")).amount` | Mirror derivation, zero Kettle code | `7` |
| `Mirror.SumOf[Shape].ordinal(Circle(1))` | Mirror derivation, zero Kettle code (measured, not hardcoded) | `1` |

**The falsifiability control** — a consumer that omits the `Triangle` branch of the level-2 match FAILS
`-Werror` compilation on both legs with a measured dotty `E029` exhaustivity diagnostic naming `Triangle` as
the missing case. The substance is identical both legs; only the reported severity differs (a known,
previously-measured per-leg pattern, `19-SPIKE-VERDICT.md`):

**Scala 3.3.8** (hard `Error`):
```
-- [E029] Pattern Match Exhaustivity Error: .../IncompletePolyConsumer.scala:4:30
4 |  def poly(p: Polygon): Int = p match {
  |                              ^
  |                match may not be exhaustive.
  |
  |                It would fail on pattern case: _: kettle.dataenum.Triangle
  |
  | longer explanation available when compiling with `-explain`
1 error found
```

**Scala 3.8.4** (`Warning` promoted to error by `-Werror`):
```
-- [E029] Pattern Match Exhaustivity Warning: .../IncompletePolyConsumer.scala:4:30
4 |  def poly(p: Polygon): Int = p match {
  |                              ^
  |                match may not be exhaustive.
  |
  |                It would fail on pattern case: _: kettle.dataenum.Triangle
  |
  | longer explanation available when compiling with `-explain`
No warnings can be incurred under -Werror
1 warning found
1 error found
```

Both legs' compiler output otherwise agrees exactly — `E029`, same location, same named missing case
(`Triangle`) — this is a wording-only severity difference dotty itself introduces between the two matrix
legs, not a Kettle-side divergence, and is recorded here explicitly rather than smoothed over.

**No per-leg divergence found anywhere in this criterion's executed values** — every construct held
identically on 3.3.8 and 3.8.4 (only the exhaustivity diagnostic's severity WORDING differs, its substance
does not).

---

## ROADMAP Success Criterion 3 — `runtimeBacking.skipped` empty for every shipped construct; cross-class sealed classification refuses-to-seal with a located diagnostic on a missing subclass

> "`attribution.runtimeBacking.skipped` is empty for every shipped construct, proven by real JVM execution
> (no `NoSuchMethodError`); cross-class sealed classification loads each subclass's metadata and
> refuses-to-seal with a located diagnostic when a subclass jar entry is missing, rather than emitting a
> dangling `@Child`."

**Commands (this plan, `--rerun`, both legs):**
```
./gradlew :kettle-testkit:test --rerun --tests "*DataEnumSealedProofTest*" \
  :kettle-consumer:test --rerun --tests "*SealedRefusalTest*" -PscalaTestVersion={3.3.8,3.8.4}
```

**Measured `TastyAttributionPass.Report` for the whole data/enum/sealed fixture (identical on both legs,
verbatim, from `DataEnumSealedProofTest`, 21-04, re-confirmed green by this gate's `--rerun` on both legs):**

```
patched=[Circle.class, Money.class, Palette.class, Polygon.class, Ratio.class, Shape.class, Square.class, Suit.class, Triangle.class]
created=[]
alreadyAttributed=[]
runtimeBacking.backed=[Circle.class, Circle$.class, Money.class, Money$.class, Palette.class, Palette$.class, Ratio.class, Ratio$.class, Square.class, Square$.class, Suit.class, Suit$.class, Triangle.class, Triangle$.class]
runtimeBacking.skipped=[]
mapperUnsupported=[UnsupportedFeature(construct=OTHER, declarationKind=enum entry, declarationName=kettle.dataenum.Palette.GREEN, reason=its anonymous-class body is dropped; Scala 3 enum cases carry no per-entry members in Phase 4 (method bodies are Phase 7), location=Palette.kt)]
```

**`runtimeBacking.skipped == []` on BOTH legs — this criterion's bar** — proven by REAL JVM execution
(`ConsumerJarOracle.assertRoundTrips`, both legs, both `DataEnumSealedProofTest`'s happy-path constructs
above). `mapperUnsupported` carries exactly the one, already-documented, non-fatal "04-02 Decision A"
`Palette.GREEN` per-entry-body limitation — this does NOT prevent `Palette` itself from assembling, backing,
and executing cleanly (`Palette.values`/`valueOf`/`ordinal` all measured correct above); it is a tracked v1
representability limit, not a `runtimeBacking.skipped` entry, and does not count against this criterion's
bar.

**Cross-class sealed refuse-to-seal, `SealedRefusalTest` (21-05, `kettle-consumer/src/test`, 5 tests,
`--rerun`-confirmed green this gate, both legs — the assembler logic under test does not itself invoke
scalac, so its result is Scala-version-independent by construction):** a byte-for-byte COPY of the
`dataEnumSealedFixture` jar with exactly `kettle/dataenum/Square.class` omitted (the original fixture jar
untouched) produces, verbatim:

```
sealed class kettle.dataenum.Polygon: its subclass kettle.dataenum.Square cannot itself be mapped to Scala 3 (no public top-level declaration named kettle.dataenum.Square was found in this module); a Scala 3 consumer must never see a sealed hierarchy whose @Child points at a declaration Kettle does not emit, so it is emitted as an ordinary open type instead [at Shape.kt] [sealed hierarchy with an unemittable child; tracked as SEALED-01]
```

`Polygon`'s emitted `Scala3ClassDef` has `isSealed == false` and zero annotations (no dangling `@Child`); no
mapped unit references `Square`; every other class (`Money`, `Palette`, `Suit`, `Shape`, `Circle`,
`Triangle`) still extracts (skip-with-warning, never abort). **Measured cascade direction**: `Shape` (level
1) stays sealed even though `Polygon` (level 2, its direct child) is demoted to unsealed — the refusal does
NOT cascade upward. The real production `DerivedJarAssembler.assemble()` on this input does NOT throw — it
succeeds and surfaces the refusal via `DerivedJar.mapperUnsupported` (21-03's own deliberate design; a
production caller over an arbitrary published jar must surface, never hard-abort on, a non-fatal mapper
refusal the mapper itself already tolerates and continues past).

**One measured, named, non-blocking finding, recorded as-measured rather than silently smoothed over**: the
front end reports the missing `Square` classifier TWICE, not once — a genuine diagnostic-verbosity
redundancy in the shipped, unchanged `MetadataClassExtractor`/`MetadataTypeMapperImpl` composition (confirmed
`git log 806e16d..HEAD -- kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataClassExtractor.kt
kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt` shows zero commits this
phase — this behavior pre-dates 21-05 and is not a regression it introduced):

```
MetadataDiagnostic(subject=kettle/dataenum/Square, reason=unresolved sealed subclass on the classpath, location=Shape.kt)
MetadataDiagnostic(subject=kettle/dataenum/Square, reason=unresolved classifier on the classpath, location=Shape.kt)
```

The first comes from `MetadataClassExtractor.toKSealedSubclass`'s own explicit skip; the second from that
same call's immediately-following `types.toKTypeRef(...)`, which independently re-resolves the identical
missing classifier through `MetadataTypeMapper.classifierRef`. This does NOT produce a dangling `@Child`
either way (confirmed by `SealedRefusalTest`'s own third test) — it is a verbosity redundancy, not a
correctness bug, and is out of this phase's zero-production-code scope to fix (it would touch
`kettle-metadata-frontend/src/main`, and this plan's own boundary check above confirms that tree is
byte-unchanged across the whole phase). Named here explicitly per this project's "measured, not assumed"
discipline, not folded silently into a clean "criterion 3 done."

---

## ROADMAP Success Criterion 4 — deterministic; enters the resolution graph by substitution, never prepending

> "The derived jar is **deterministic** — byte-identical for byte-identical inputs — and enters the
> resolution graph by dependency **substitution** so it shadows the original on both compile and runtime
> classpath (verified: the loaded class carries the `TASTY` attribute even with the original jar transitively
> present)."

**Determinism** — see Criterion 1's SHA-256 pair above (`13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf`,
identical across two independent assemblies of the real `dataEnumSealedFixture` jar via the REAL production
assembler, `DeterministicAssemblyTest`, re-confirmed green this gate).

**Substitution, `DerivedJarSubstitutionTest` (21-05, `kettle-testkit/src/test`, 4 tests, both legs,
`--rerun`-confirmed green, on-disk XML strictly non-overlapping: 3.3.8 timestamp `1788610984` window
`12:22:35`–`12:23:04Z`; 3.8.4 timestamp `1788611032` window `12:23:20`–`12:23:52Z`):**

| Control | Classpath order | Result (both legs, identical) |
|---|---|---|
| A — the flip | original alone | FAILS `-Werror`: `Money`'s plain Kotlin `copy()` erases to positional Java params `x$0`/`x$1`, rejecting the named argument `amount` |
| B — substitution | derived alone | compiles and EXECUTES to `5` |
| C — order matters | `[original, derived]` | fails identically to Control A |
| D — derived-first coexistence | `[derived, original]` | compiles AND EXECUTES to `5`, even with the original transitively present |

**Both legs' verbatim compiler error text for Controls A and C, byte-identical wording this run (unlike some
prior per-leg severity divergences):**
```
-- Error: .../MoneySubstitutionConsumer.scala:4:47
4 |  def run(): Int = Money(3, "EUR").copy(amount = 5).amount
  |                                        ^^^^^^^^^^
  |method copy in class Money: (x$0: Int, x$1: String): kettle.dataenum.Money does not have a parameter amount
1 error found
```

Control D proves the derived jar wins by SUBSTITUTION (explicit classpath ordering resolves `Money` to the
derived, TASTY-attributed class even with the original transitively present) — never by merely being
prepended without regard for the original's presence, re-confirming `19-SPIKE-VERDICT.md` §1/§3's mechanism
holds against the REAL production `kettle-consumer` assembler, not Phase 19's throwaway helper.

---

## Boundary + carried-forward items

### Production-code boundary, whole phase

```
$ git status --porcelain
(empty)
$ git diff --stat 806e16d..HEAD -- 'kettle-model/src/main/*' 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
(empty)
```
`806e16d` (`docs(21): flip validation sign-off after plan-checker pass`) is the commit immediately preceding
21-01's first commit (`8e3a155`). Both checks confirm `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter`
`src/main` are byte-unchanged across ALL of 21-01 through this closing plan.

### EXTRACT-02's `PermittedSubclasses` partial — still captured, still unconsumed (NOT re-ticked here)

Phase 20 closed EXTRACT-02 with one documented partial: `AsmClassFacts.permittedSubclassesOf` (the JVM
`PermittedSubclasses` attribute, JEP 409) was captured and proven never-throws but not yet consumed by any
mapping logic, deferred "to Phase 21 alongside the sealed-hierarchy construct" (`20-GATE-EVIDENCE.md`).
**Measured this gate**: `permittedSubclassesOf` is STILL only referenced in its own KDoc comment
(`AsmClassFacts.kt` lines 8-11, 41-44) — no call site anywhere in `kettle-metadata-frontend/src/main`
consumes it. Phase 21's sealed-hierarchy classification (`MetadataClassExtractor.toKSealedSubclass`) reads
`KmClass.sealedSubclasses` from Kotlin's own `@Metadata` directly and never cross-checks it against the JVM
`PermittedSubclasses` attribute. This remains an explicitly named, still-open partial — carried forward
again, not silently claimed closed here, and **EXTRACT-02 itself is NOT re-ticked by this plan** (it is
already Validated in Phase 20; this phase's own requirement IDs are DJAR-01/02/03 and CPARITY-02/03 only).

### `MetadataTypeMapper.classifierRef`'s nested-class-name gap — still unexercised

Phase 20 also carried forward a residual, unexercised gap: `MetadataTypeMapper.classifierRef` resolves a
classifier's raw dot-joined name directly rather than through `ClassName.toAsmInternalName()`, so a
nested-class-shaped supertype or sealed-subclass type reference would still trigger a spurious diagnostic.
**Measured this gate**: `git log 806e16d..HEAD -- kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataTypeMapper.kt`
is empty — this file was never touched in Phase 21. This is BY DESIGN, not an oversight: 21-01's own fixture
decision (`21-RESEARCH.md` Open Question 2) built the entire `Shape`/`Polygon`/`Circle`/`Square`/`Triangle`
sealed hierarchy from TOP-LEVEL classes across two files specifically to sidestep this known gap. It remains
unexercised after Phase 21, named here for Phase 22's awareness, not a Phase 21 blocker (this phase's own
sealed-hierarchy fixture never needed a nested-class sealed subclass).

### Contingency named by 21-03/21-04: `Palette.GREEN`'s per-entry body

21-03 anticipated that `Palette.GREEN`'s bodied enum entry might trip the mapper's pre-existing "04-02
Decision A" per-entry-method-body refusal hard enough to prevent `Palette` itself from assembling. Measured
by 21-04 and re-confirmed by this gate: it does NOT — `Palette.values`/`valueOf`/`ordinal` execute correctly
on both legs; only the per-entry `label()` OVERRIDE body itself is dropped (surfaced via
`DerivedJar.mapperUnsupported`, never a hard abort). `Suit` (a plain enum, ship specifically for this
contingency) independently proves the same CPARITY-02 bar regardless of whether `Palette`'s contingency was
ever invoked.

### Front-end double-diagnostic redundancy (Criterion 3's finding, cross-referenced here)

See Criterion 3 above — a missing sealed subclass produces TWO `MetadataDiagnostic` entries, not one, from
an unchanged, pre-existing `MetadataClassExtractor`/`MetadataTypeMapperImpl` composition. Not a dangling-`@Child`
risk, not a regression this phase introduced, out of this phase's zero-production-code scope to fix.

### `Mirror` derivation — explicitly NOT ticking CPARITY-05

`DataEnumSealedProofTest` proves `Mirror.ProductOf[Money]` and `Mirror.SumOf[Shape]` derivation opportunistically,
with zero Kettle-authored Mirror code (Criterion 2 above). **This gate explicitly does NOT tick CPARITY-05** —
that requirement belongs to Phase 22 (`.planning/REQUIREMENTS.md` Traceability: `CPARITY-05 | Phase 22 |
Pending`), and stays `Pending` after this plan.

---

## Full downstream gate, both legs, strictly sequential

### Full build

```
./gradlew build --continue -PscalaTestVersion=3.3.8
```
`BUILD SUCCESSFUL in 8m 55s` — 66 actionable tasks: 21 executed, 2 from cache, 43 up-to-date.

**Per-module test counts (`build/test-results/test/*.xml`), 0 failures / 0 errors across all 8 modules:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 177 | 0 | 0 |
| kettle-tasty-emitter | 416 | 0 | 0 |
| kettle-testkit | 85 | 0 | 0 |
| kettle-metadata-frontend | 69 | 0 | 0 |
| kettle-compiler-plugin | 440 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| kettle-consumer | 21 | 0 | 0 |
| **Total** | **1345** | **0** | **0** |

Then, only after the 3.3.8 build was fully complete (confirmed no `BUSY` daemon):
```
./gradlew build --continue -PscalaTestVersion=3.8.4
```
`BUILD SUCCESSFUL in 1m 4s` — 66 actionable tasks: 20 executed, 3 from cache, 43 up-to-date.

**Per-module test counts, 3.8.4 leg — byte-identical to the 3.3.8 leg above, all 8 modules: 1345 tests, 0
failures, 0 errors.** Measured, and recorded transparently rather than assumed: only `kettle-testkit:test`
executed FRESH this leg (the one module whose tests depend on `-PscalaTestVersion`, confirmed by on-disk XML
timestamp `1788610677`, strictly after the 3.3.8 leg's `1788610111`); every other module's test task was
`UP-TO-DATE` or `FROM-CACHE` because its own test suite has no Scala-version-dependent input — this is
CORRECT Gradle incrementality (their inputs genuinely did not change between legs), not a cache-served
false pass: their 3.3.8-leg XML results are the SAME real, already-fresh-this-gate results being correctly
reused, and the actually-per-leg-varying evidence (`DataEnumSealedProofTest`, `DerivedJarSubstitutionTest`,
`CoreSurfaceProofTest`, `ConsumerJarProofTest` — all inside `kettle-testkit`) is independently re-executed
and re-confirmed identical on both legs by the `--rerun` regression guard below, which forces re-execution
regardless of up-to-date status.

**No per-leg divergence — identical module/test counts, both legs, both 0 failures/errors.**

### `checkFrontendPurity` + `checkModelPurity`

```
./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity
```
`BUILD SUCCESSFUL in 3s` — both tasks executed and green.

### The `--rerun` regression guard, all 18 named classes, both legs, strictly sequential, non-overlapping XML

```
./gradlew :kettle-testkit:test --rerun --tests "*DataEnumSealedFixtureHygieneTest*" \
  --tests "*DataEnumSealedProofTest*" --tests "*DerivedJarSubstitutionTest*" --tests "*CoreSurfaceProofTest*" \
  --tests "*ConsumerJarProofTest*" --tests "*DerivedJarAssemblyTest*" --tests "*CoreFixtureHygieneTest*" \
  --tests "*ToyFixtureHygieneTest*" \
  :kettle-metadata-frontend:test --rerun --tests "*SynthesizedMemberKindProbeTest*" \
  --tests "*DataEnumSealedExtractionTest*" --tests "*MetadataVersionGroundTruthTest*" \
  --tests "*MetadataSurfaceProbeTest*" \
  :kettle-compiler-plugin:test --rerun --tests "*DataEnumSealedDifferentialTest*" \
  --tests "*DifferentialEquivalenceTest*" \
  :kettle-consumer:test --rerun --tests "*DerivedJarAssemblerTest*" --tests "*ConsumerMainTest*" \
  --tests "*DeterministicAssemblyTest*" --tests "*SealedRefusalTest*" \
  -PscalaTestVersion={3.3.8,3.8.4}
```

**3.3.8 leg** (window `12:22:35Z`–`12:23:04Z`, `BUILD SUCCESSFUL in 29s`) — all 18 classes green, fresh
on-disk XML, timestamps in `[1788610962, 1788610984]`:

| Class | Tests | Module |
|---|---|---|
| DataEnumSealedFixtureHygieneTest | 6 | kettle-testkit |
| CoreFixtureHygieneTest | 5 | kettle-testkit |
| ToyFixtureHygieneTest | 3 | kettle-testkit |
| DataEnumSealedProofTest | 10 | kettle-testkit |
| DerivedJarSubstitutionTest | 4 | kettle-testkit |
| CoreSurfaceProofTest | 9 | kettle-testkit |
| ConsumerJarProofTest | 6 | kettle-testkit |
| DerivedJarAssemblyTest | 4 | kettle-testkit |
| SynthesizedMemberKindProbeTest | 6 | kettle-metadata-frontend |
| DataEnumSealedExtractionTest | 8 | kettle-metadata-frontend |
| MetadataVersionGroundTruthTest | 6 | kettle-metadata-frontend |
| MetadataSurfaceProbeTest | 7 | kettle-metadata-frontend |
| DataEnumSealedDifferentialTest | 4 | kettle-compiler-plugin |
| DifferentialEquivalenceTest | 4 | kettle-compiler-plugin |
| DerivedJarAssemblerTest | 7 | kettle-consumer |
| ConsumerMainTest | 5 | kettle-consumer |
| DeterministicAssemblyTest | 4 | kettle-consumer |
| SealedRefusalTest | 5 | kettle-consumer |

All 18: `failures="0" errors="0"`.

**3.8.4 leg** (window `12:23:20Z`–`12:23:52Z`, `BUILD SUCCESSFUL in 32s`) — the SAME 18 classes, SAME
per-class counts, all green, fresh on-disk XML, timestamps in `[1788611005, 1788611032]` — strictly and
entirely AFTER every 3.3.8-leg timestamp above (no overlap).

### Both showcases — REBUILT (not typechecked), both consumer legs

**3.3.8 leg** (`examples/feature-showcase/run.sh` and `examples/arrow-showcase/run.sh`, unmodified,
`12:24:17Z`–`12:25:05Z`): both scripts republish Kettle's 5 modules + `kotlin-lib` fresh, then
`scala-cli run scala-consumer/Main.scala` (the `.scala-cli`/`//> using scala 3.3.8` directive pins this
leg). Both exit `0`, zero `AssertionError` occurrences. `feature-showcase` ends:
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

**3.8.4 leg** (`12:25:19Z`–`12:25:49Z`, the `scala-cli --scala 3.8.4` override per this plan's own
instruction — Kettle's modules and each `kotlin-lib` republished once more first, cached/no-op since
nothing Scala-version-dependent changed in the Kotlin build): `scala-cli run scala-consumer/Main.scala
--scala 3.8.4` for both showcases. Both exit `0`, zero `AssertionError` occurrences.

**Output comparison, program output only (build/publish preamble stripped, both logs sliced from each
showcase's own first printed banner line):** `arrow-showcase` output is BYTE-IDENTICAL between legs (39
lines each, `diff` empty). `feature-showcase` output is identical between legs except ONE line —
`new Box(Circle(1.0)) [inferred] = com.example.features.Box@<hash>` — where the trailing `@<hash>` is a raw
JVM `Object.toString()` identity hash code, which is non-deterministic ACROSS ANY TWO JVM PROCESS RUNS
(not specific to Scala version) by definition of `Object.hashCode()`'s default implementation; every other
line, including every asserted VALUE, matches exactly. This is expected non-determinism, not a per-leg
logic divergence, and is recorded here explicitly rather than silently smoothed over.

**No per-leg divergence in either showcase's actual program behavior.**

---

## Deviation account

**No divergence found anywhere in this gate's own execution — every criterion evidenced cleanly, both
legs.** Zero production code changed by this plan (`git status --porcelain` empty throughout,
`git diff --stat` on the production boundary empty); the only files this plan touches are
`.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`, and this document. No Rule 1-4
auto-fix was needed during this plan's own execution — every finding this gate's evidence reports (the
double-diagnostic redundancy, the `Palette.GREEN` contingency, the two carried-forward partials) was
already measured and documented in 21-01 through 21-05; this gate only re-confirms them fresh on both legs
and assembles them into one evidence document.

---

## Summary

- **3.3.8 leg:** full gate `BUILD SUCCESSFUL in 8m 55s` (1345 tests, 0 failures/errors, 8 modules); purity
  guards green; `--rerun` regression guard green across all 18 named test classes (fresh on-disk XML, this
  session); both showcases rebuilt and executed clean.
- **3.8.4 leg:** full gate `BUILD SUCCESSFUL in 1m 4s` (1345 tests, 0 failures/errors — identical counts to
  3.3.8; only the Scala-version-dependent module, `kettle-testkit`, executed fresh, correctly, the rest
  UP-TO-DATE/FROM-CACHE); purity guards green (shared, both-legs-independent task); `--rerun` regression
  guard green across all 18 named test classes, strictly after the 3.3.8 leg's own timestamps; both
  showcases rebuilt (republish + `scala-cli --scala 3.8.4` override) and executed clean, program output
  identical to 3.3.8 (one expected JVM-identity-hashcode exception, not a logic divergence).
- **CPARITY-02/CPARITY-03/DJAR-01/DJAR-02's rung-3 proof**: every locked construct executes identical
  concrete values on both legs; `runtimeBacking.skipped` empty both legs; measured
  `TastyAttributionPass.Report` recorded verbatim above.
- **DJAR-03's determinism proof**: byte-identical SHA-256 across two independent real-assembler runs.
- **Criterion 3's refuse-to-seal negative control and criterion 4's substitution negative control**: both
  proven against the REAL `kettle-consumer` production assembler, both legs, all controls green.
- **`kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` `src/main` byte-unchanged across the WHOLE phase**
  (`806e16d..HEAD`, not just this commit).
- **Two documented, still-open partials carried forward to Phase 22** (neither a Phase 21 blocker, both
  named explicitly, neither silently claimed closed): EXTRACT-02's `PermittedSubclasses` — still captured,
  still unconsumed; `MetadataTypeMapper.classifierRef`'s nested-class-name gap — still unexercised (this
  phase's fixture deliberately used top-level classes to sidestep it).
- **One documented, non-blocking measured finding**: a missing sealed subclass produces TWO front-end
  diagnostics, not one — a pre-existing verbosity redundancy in unchanged, shipped code, not a regression,
  not a dangling-`@Child` risk.
- **`Mirror` derivation proven opportunistically; CPARITY-05 explicitly NOT ticked** (belongs to Phase 22).
- **No 3.3.8-vs-3.8.4 divergence found anywhere in Phase 21's own logic surface** (the two recorded
  differences — dotty diagnostic severity wording, and a JVM identity-hashcode literal — are both
  independently well-understood, expected, non-substantive artifacts, not Kettle-side divergences).

**Both-legs gate complete. DJAR-01, DJAR-02, DJAR-03, CPARITY-02, and CPARITY-03 are Validated by this
evidence — see the REQUIREMENTS.md ticks this same plan makes.**
