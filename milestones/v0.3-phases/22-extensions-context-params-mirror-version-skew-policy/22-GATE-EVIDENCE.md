# 22-07 Gate Evidence — Phase 22's Both-Legs Close Gate

**Date:** 2026-09-05

This is Phase 22's designated closing-plan gate, backing the ONLY requirement tick of this phase —
**EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05** — per `.planning/ROADMAP.md`'s Phase 22 section
("### Phase 22: Extensions / Context Params / Mirror / Version-Skew Policy") and this plan's own
frontmatter. Every command below was run against the working tree at `HEAD` (`29662d2`, 22-06's docs
commit), with `git status --porcelain` empty before starting.

**Both legs run, strictly sequentially, never concurrently:** confirmed `./gradlew --status` showed only
one IDLE daemon and no `BUSY` daemon before starting. The full gate ran 3.3.8 fully to completion
(`BUILD SUCCESSFUL in 7m 59s`) before 3.8.4 was started at all (`BUILD SUCCESSFUL in 8m 29s`); the
`--rerun` regression guard, the purity checks, and both showcases were likewise run 3.3.8-fully-then-3.8.4,
never overlapping (exact on-disk XML windows quoted per section).

**Result: both matrix legs green, byte-identical test/module counts (1407 tests, 0 failures / 0 errors,
8 modules), no per-leg divergence found anywhere in Phase 22's own surface** except the one
already-anticipated, non-substantive difference (a single JVM `Object.toString()` identity-hashcode literal
in `feature-showcase`, expected non-determinism across any two JVM process runs — see the showcase section).

**Production-code boundary, whole phase:** `kettle-model/src/main` is byte-unchanged across the entire
phase (`f2b477e..HEAD` empty). `kettle-mapper/src/main` + `kettle-tasty-emitter/src/main` carry ONLY the
pre-blessed 22-02 extension-operator-alias change, traced file-by-file to 22-02's own commits below.
`kettle-metadata-frontend/src/main` (this phase's own front-end module) and `kettle-consumer/src/main`
(this phase's own assembler module) carry the expected, in-scope new production code from 22-04 / 22-05 /
22-06.

---

## ROADMAP Success Criterion 1 — extension function via dot-syntax + context-parameter function via `given`/explicit `using`, both legs; operator aliases route through Kettle-authored `extension` members, dependency jar's classes never mutated

> "On BOTH matrix legs a real Scala 3 consumer calls a Kotlin extension function via dot-syntax and a
> Kotlin context-parameter function via `given` / explicit `using`, both from a plain published jar, and
> `ConsumerJarOracle` asserts the executed value; operator aliases route through Kettle-authored Scala-3
> `extension` members so the dependency jar's own classes are never mutated for them."

**Test classes:** `ExtensionContextParamProofTest` (22-01, `kettle-testkit`, 6 tests) — base
extension-function + context-parameter proof; `ExtensionOperatorAliasProofTest` (22-02, `kettle-testkit`,
2 tests) — the operator-alias proof + its SHA-256 never-mutated evidence. Both drive the REAL
`dev.kettle.consumer.DerivedJarAssembler.assemble()` over 22-01's plain-kotlinc `extContextFixtureJar`
(`kettle.extctx.*`, grep-asserted free of `dev.kettle`). Re-executed green on both legs by this gate's
`--rerun` guard (fresh non-overlapping XML: 3.3.8 window `17:55:47Z`–`17:56:21Z`, 3.8.4 window
`17:56:48Z`–`17:57:21Z`).

**Executed values via `ConsumerJarOracle.assertRoundTrips`, identical on Scala 3.3.8 and Scala 3.8.4:**

| Construct | Consumer expression | Value (both legs) |
|---|---|---|
| Plain extension function, Scala 3 dot-syntax (`import kettle.extctx.doubled`) | `Point(3, 4).doubled().x` | `6` |
| Context parameter, implicit `given Logger` (`tag()==10`) | `weight(5)` | `15` |
| Context parameter, explicit leading `using` clause, no `given` in scope | `weight(using myLogger)(5)` | `15` |
| Extension operator, plain dot-syntax name | `Point(1, 1).plus(Point(2, 2)).x` | `3` |
| Extension operator, **symbolic** Scala 3 syntax (the 22-02 fix) | `(Point(1, 1) + Point(2, 2)).x` | `3` |

Kotlin context parameters emit as a **leading** Scala 3 `using` clause
(`def weight(using logger: Logger)(x: Int): Int`), so the explicit call site is `weight(using x)(5)`, not
`weight(5)(using x)` — real Scala 3 call-site syntax, not a Kettle representability gap (22-01 Decision 1).

**Operator alias routes through a Kettle-authored facade, dependency jar never mutated (22-02):** the `+`
alias is emitted as an ordinary `RuntimeBackingSpec.Forwarder` (`INVOKESTATIC` to the real
`kettle/extctx/PointKt.plus(Point,Point)Point`) landing entirely on `Point$package$.class` — a class
**genuinely absent from the original jar**. `ExtensionOperatorAliasProofTest` measures the SHA-256 of the
dependency jar's own real compiled classes before and after assembly, identical on both legs and to their
own "before" state:

| Class | SHA-256 (before == after, both legs) |
|---|---|
| `kettle/extctx/PointKt.class` | `b2249948653856b98833323ee719a1cc17f31d54898973d4d832f474e91dffc2` |
| `kettle/extctx/WeighingKt.class` | `f4481d0dfa9ce3bf8d2a455f0ffbee23b577cc74869900bde1576012cea9c7cc` |

**Measured `TastyAttributionPass.Report` for the whole ext-context fixture (identical both legs):**

```
patched=[Logger.class, Point.class]
created=[]
alreadyAttributed=[Point$package.class, Weighing$package.class]
runtimeBacking.backed=[Point$package$.class, Point.class, Point$.class, Weighing$package$.class]
runtimeBacking.skipped=[]
mapperUnsupported=[]
```

`attribution.runtimeBacking.skipped` is the empty list `[]` for every construct in this criterion, on both
legs — DJAR-02's bar, re-confirmed here for the extension/context-parameter/operator-alias surface.

---

## ROADMAP Success Criterion 2 — `Mirror.ProductOf` / `Mirror.SumOf` derivation from a plain published jar, both legs, zero Kettle-side Mirror code

> "`scala.deriving.Mirror` derivation works for data classes and sealed hierarchies consumed from a plain
> published jar on both legs, with no dedicated Kettle-side Mirror code."

**Test class:** `MirrorFormalValidationTest` (22-03, `kettle-testkit`, 6 tests) — CPARITY-05's OWN
dedicated evidence, a new class independent of Phase 21's opportunistic `DataEnumSealedProofTest` proof
(which stays valid but is deliberately **not** cited for this tick). Drives the REAL `kettle-consumer`
assembler over the unchanged Phase 21 `dataEnumSealedFixture` jar. Re-executed green on both legs by this
gate's `--rerun` guard (6/6 on Scala 3.3.8, 6/6 on Scala 3.8.4).

**Measured, executed values (identical both legs):**

| Expression | Value |
|---|---|
| `summon[Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].amount` | `11` |
| `summon[Mirror.ProductOf[Money]].fromProduct((11, "USD")).asInstanceOf[Money].currency` | `"USD"` |
| `summon[Mirror.SumOf[Shape]].ordinal(Circle(1))` | `1` (measured, not a hardcoded literal) |
| `summon[Mirror.SumOf[Shape]].ordinal(Square(2))` | `0` — a **different** concrete `Int` than `Circle`'s, proving `ordinal` genuinely discriminates cases |

Both fields of the 2-arity data class round-trip through `fromProduct`, not just the first.

**Zero Kettle-authored Mirror code — the accurate, falsifiable invariant (22-03 Deviation 1):** the plan's
literal "`grep Mirror` in `src/main` returns nothing" premise is inaccurate and always was — Kettle
**deliberately** synthesizes the standard companion `Mirror` *surface* (`MirroredMonoType` alias +
`scala.deriving.Mirror.Product`/`Mirror.Sum` marker parent + the erased internal names for the
runtime-backing bridge) since Phase 4, and that surface is *what makes* `summon[Mirror.Of[...]]` resolve.
`MirrorFormalValidationTest`'s Test 6 pins the accurate invariant in two falsifiable parts:
(a) **zero** `scala.deriving.Mirror` *instance* declarations (`given`/`object`/`class`/`new`) anywhere in
any module's `src/main`; (b) the set of `kettle-mapper`/`kettle-tasty-emitter`/`kettle-model` `src/main`
files referencing the `Mirror` API equals a measured **10-file baseline**. scalac still synthesizes the
actual `given Mirror` at the consumer site from the pickled companion surface, exactly as for a native
case class. `git diff --stat f2b477e..HEAD -- 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'`
touches only the 22-02 operator-alias files (below) — no Mirror-surface synthesis site was modified this
phase, consistent with all 5 rung-3 Mirror tests passing on the first run on both legs.

---

## ROADMAP Success Criterion 3 — lenient read across version skew: recognized constructs emit, unrecognized skipped with a located diagnostic + one module-level metadata-version warning, never an abort; `@Metadata`-less classes detected and refused

> "A dependency jar compiled by a kotlinc newer or older than Kettle's pinned `kotlin-metadata-jvm` is
> read **leniently** — recognized constructs emit, unrecognized constructs are skipped with a located
> diagnostic plus one module-level metadata-version warning, never an abort; a jar with
> stripped/obfuscated (`@Metadata`-less) classes is detected and refused with a clear message."

**Test classes:** `TooNewMetadataVersionDiagnosticTest` (22-04, `kettle-metadata-frontend`, 5 tests) —
front-end unit proof; `TooNewMetadataVersionAssemblyTest` (22-04, `kettle-testkit`, 3 tests) — end-to-end
through the real `dev.kettle.consumer.DerivedJarAssembler.assemble()`, both Scala legs. Both re-executed
green by this gate's `--rerun` guard (5/5 and 3/3 on each leg). `MetadataVersionGroundTruthTest` (Phase 19,
permanent, 6 tests) — the raw skew-matrix ground truth this policy is wired on top of — also re-confirmed
green on both legs.

**Exact module-level diagnostic text produced (both the unit test and the real pipeline, identical):**

```
MetadataDiagnostic(
  subject  = <module>,
  reason   = compiled with a Kotlin metadata version (99.0.0) newer than Kettle's pinned reader (2.4.0); some declarations may be incomplete,
  location = <unknown>
)
```

**"Exactly one, not per-class, never an abort" — confirmed:**
- **Unit:** a `coreFixture` copy with EVERY `.class` entry's `mv` patched to `[99,0,0]` yields
  `result.diagnostics.filter { it.subject == "<module>" }.size == 1`; `result.module` is
  `assertEquals`-identical to the un-patched extraction (every file, class, member preserved); a
  one-class-patched copy still yields exactly one; the un-patched fixture yields zero.
- **End-to-end:** a `dataEnumSealed` copy with every `.class` `mv` patched → `DerivedJar.frontEndDiagnostics`
  has exactly one `<module>` entry, `DerivedJar.skipped` is empty, the assembly does not abort, and the
  derived jar still rung-3 EXECUTES `Money(3,"EUR").copy(amount=5)` → `match { case Money(a,c) => a + c.length }`
  == **8** via real `scalac -Werror` + real JVM, **identically on Scala 3.3.8 and Scala 3.8.4** (22-04's
  own non-overlapping XML `17:04:01.953Z` → `17:04:11.417Z`).

Wired into `MetadataModuleExtractor.extract()`'s existing per-class loop as a `var tooNewMvWarned = false`
local + a `classFile.metadata?.version > JvmMetadataVersion.LATEST_STABLE_SUPPORTED` `Comparable` check
right after `MetadataReader.read(bytes)`, falling through to the unchanged `when` dispatch — **not** a
second `readMetadataLenient` call site; `MetadataReader.kt` is byte-unchanged (`git diff` empty,
`grep -c "readMetadataLenient\|readLenient"` still 4).

**`@Metadata`-less class refusal — the shipped Phase 20 half, still covered and separate:**
`TooNewMetadataVersionDiagnosticTest` Test 4 — a jar with `kettle/core/Point.class`'s `@Metadata` stripped
AND the rest `mv`-patched too-new — produces BOTH (a) exactly one `<module>` diagnostic and (b) exactly one
`subject == "kettle/core/Point"` diagnostic whose reason still contains `"no @kotlin.Metadata"`
(`MetadataModuleExtractor.kt`'s shipped text, unchanged). The two subjects differ; the kinds never merge.

**Scope limitation, named per 22-CONTEXT.md rather than folded silently into "done":** for this phase's
testable scope, "unrecognized construct" realistically means a metadata field/kind the front-end does not
yet model — and **there is no genuinely newer Kotlin metadata format available to test against**
(`kettleKotlinVersion = 2.4.0` is both Kettle's build compiler and the reader ceiling). The synthetic
`mv = [99,0,0]` patch exercises the *version-ceiling comparison and the module-level diagnostic emission*,
which is the wiring EXTRACT-04's second half specifies; it cannot exercise a real
newer-format-with-a-genuinely-unrecognized-construct because no such artifact exists. This is a documented
bound, consistent with the BOUNDS-01 / EXTRACT-02 partial-close precedent, not a silent gap.

---

## ROADMAP Success Criterion 4 — signed jar handled or refused; multi-release jar handled or refused; front-end reads both `contextParameters` and legacy `contextReceiverTypes`

> "A signed dependency jar (signature stripped / re-derived, `Sealed:` neutralised) and a multi-release jar
> (every `META-INF/versions/N/` copy patched, versioned entries preserved) are each handled correctly or
> refused with a diagnostic naming why; the front-end reads both `contextParameters` (named) and legacy
> `contextReceiverTypes`."

### Signed jar — HANDLED (full support, not a refusal)

**Test classes:** `SignedFixtureHygieneTest` (22-05, `kettle-testkit`, 3 tests, permanent),
`SignedJarHygieneTest` (22-05, `kettle-consumer`, 6 unit tests), `SignedJarAssemblerProofTest` (22-05,
`kettle-testkit`, 3 rung-3 tests, both legs). Re-executed green by this gate's `--rerun` guard.

The fixture is a **real** `jarsigner`-produced self-signed jar: `${java.home}/bin/keytool` +
`${java.home}/bin/jarsigner` Gradle `Exec` tasks against a COPY of the unsigned `signedFixtureJar`
(`kettle.signed.Ticket`). Measured, not assumed: `jarsigner` (alias `kettle-test`) produced
`META-INF/KETTLE-T.SF` + `META-INF/KETTLE-T.RSA`, and JDK 21 `jarsigner` writes **`SHA-384-Digest`**
manifest attributes (not SHA-256 as the plan text assumed — `SignedJarHygiene`'s `endsWith("-Digest")`
drop rule was already generic, **zero production change**).

`DerivedJarAssembler` step 2 detects signedness once (`entries.any { SignedJarHygiene.isSignatureFile(it.name) }`)
and only then strips `*.SF`/`*.RSA`/`*.DSA`/`*.EC` entries + regenerates `META-INF/MANIFEST.MF` via a
`java.util.jar.Manifest` round-trip (drops `*-Digest` + `Sealed:`, **preserves `Multi-Release`** per
Pitfall 5). Derived-jar entries after assembling the signed fixture (3.8.4 leg): `[META-INF/MANIFEST.MF,
META-INF/…signedFixture.kotlin_module, kettle/signed/Ticket$.class, kettle/signed/Ticket.class,
kettle/signed/Ticket.tasty]` — **no `.SF`/`.RSA` survivor**. A real Scala 3 consumer EXECUTES
`Ticket(1, "gold").label.length` == **4** on both Scala 3.3.8 and Scala 3.8.4;
`TastyAttributionPass.Report`: `patched=[Ticket.class]`, `runtimeBacking.skipped=[]`, `mapperUnsupported=[]`,
`frontEndDiagnostics=[]`.

**Unsigned-input byte-for-byte no-op proof:** for an unsigned jar `signed` is `false`, so
`META-INF/MANIFEST.MF` is copied verbatim via `Files.copy` and no entry is skipped — the new logic is
provably inert. `DeterministicAssemblyTest` (21-03, unmodified assertions, re-run green by this gate)
assembles the unsigned `dataEnumSealedFixture` jar to derived-jar SHA-256
`13fa6cb6c621f82c9831127cebde4fc0771fe62a79ed6e6c9a4cbcfbb3acabcf` — **byte-identical** to the value
recorded in `21-03-SUMMARY.md`, before this plan's code existed.

### Multi-release jar — HANDLED (full patching, not a refusal)

**Test classes:** `MrjarFixtureHygieneTest` (22-06, `kettle-testkit`, 4 tests, permanent),
`MultiReleaseJarSupportTest` (22-06, `kettle-consumer`, 6 tests: 4 unit + 2 e2e),
`MultiReleaseJarAssemblerProofTest` (22-06, `kettle-testkit`, 3 rung-3 tests, both legs). Re-executed green
by this gate's `--rerun` guard.

`TastyAttributionPass.run` / `RuntimeBackingPass.run` match a `.tasty` to its sibling `.class` by
directory-relative path only, so a `META-INF/versions/9/kettle/mrjar/Coupon.class` is structurally
invisible to them (22-RESEARCH.md Finding 6). New `kettle-consumer`-level step 6.5
(`MultiReleaseJarSupport.patchVersionedCopies`, right after `TastyAttributionPass.run`) closes that gap: it
walks `META-INF/versions`, maps each `<N>/<relpath>.class` back to the base `<relpath>.tasty`, and
replicates that `.tasty`'s 16-byte UUID onto the versioned copy via the exact primitives the attribution
pass itself uses (`TastyAttributionPass.uuidOf` + `CompanionClassWriter.addTastyAttributes` — no hand-rolled
parsing/emitting, **no emitter-module visibility widening**). Idempotent; pure byte-for-byte no-op when no
`META-INF/versions/` entries exist (`DerivedJarAssemblerTest`/`DeterministicAssemblyTest` unmodified, still
green).

**Measured TASTY UUID bytes (base == versioned, identical on both legs — the UUID is a deterministic
function of pickled content):**

| Source | 16-byte UUID (`ByteArray.toList()`, signed decimal) |
|---|---|
| `kettle/mrjar/Coupon.tasty` header (`uuidOf`) | `[0, 69, 81, 125, 22, 117, -12, -4, 0, 0, 0, 0, 0, 0, 0, 0]` |
| base `kettle/mrjar/Coupon.class` (final derived jar) | same 16 bytes verbatim |
| versioned `META-INF/versions/9/kettle/mrjar/Coupon.class` (final derived jar) | same 16 bytes verbatim |

`multiReleaseVersionedCopies` Report (identical both legs):
`Report(patched=[.../META-INF/versions/9/kettle/mrjar/Coupon.class], alreadyAttributed=[], skippedNoBaseTasty=[])`.
`Multi-Release: true` survives assembly. On JDK 21 (this project's toolchain) the JVM resolves the
`META-INF/versions/9/` copy (JEP 238), so the real Scala 3 consumer EXECUTES `Coupon("SAVE10").codeLength()`
== **6** against the versioned copy on both Scala 3.3.8 and Scala 3.8.4 — proving the versioned copy is
correctly attributed. `runtimeBacking.skipped=[]`.

*Fixture note (22-06 Deviation 1):* the MRJAR fixture is a deliberately **plain** class
`class Coupon(val code: String) { fun codeLength(): Int }` — NOT the `data class` the plan's literal Task 1
text showed (the plan's own Task 2 read_first and 22-RESEARCH.md Open Question 2 scope this to "a plain
class with no synthesized methods" so step 6.5 stays TASTY-attribute-only). rung-3 asserts
`codeLength() == 6`, not the plan's arithmetically-wrong `code.length == 7` for `"SAVE10"` (6 chars).

*Composition note:* `SignedJarHygiene.stripSignature` already preserves `Multi-Release`, and
`MultiReleaseJarSupport` is a no-op for a jar with no `META-INF/versions/` entries — a jar that is both
signed AND multi-release composes without conflict (not exercised by a dedicated fixture; noted for future).

### Front-end reads both `contextParameters` and legacy `contextReceiverTypes` — VACUOUSLY satisfied on the pinned toolchain

**Test class:** `ContextReceiverTypesMeasurementTest` (22-01, `kettle-testkit`, 2 tests, permanent,
measurement-only). Re-executed green by this gate's `--rerun` guard (2/2 both legs).

The front-end (`MetadataMemberExtractor`) reads `KmFunction.contextParameters` (named, Kotlin 2.2+) and
documents a decision NOT to implement a `contextReceiverTypes` fallback. That decision is **vacuously
correct** on the pinned toolchain, and this is stated explicitly and verbatim rather than asserted:

**(a) The relevant compiler flag is hard-rejected by the pinned compiler** (22-RESEARCH.md Finding 1, this
research's own live run against `kotlin-compiler-embeddable-2.4.0`):

```
$ java -cp kotlin-compiler-embeddable-2.4.0.jar:... org.jetbrains.kotlin.cli.jvm.K2JVMCompiler \
    -Xcontext-receivers -d out src/Probe.kt
error: experimental context receivers are superseded by context parameters.
Remove the '-Xcontext-receivers' compiler argument and migrate to the new syntax.
```

**(b) Compiling the NEW syntax and reading the real produced `@Metadata`** (Test 2 of
`ContextReceiverTypesMeasurementTest` — a LIVE read of `kettle/extctx/WeighingKt.class` inside
`extContextFixtureJar` via `kotlin.metadata.jvm.KotlinClassMetadata.readLenient`):

```
weight.contextParameters=[logger]
weight.contextReceiverTypes=[]
```

`KmFunction.contextParameters` is populated (`["logger"]`); `KmFunction.contextReceiverTypes` is the empty
list `[]` even though a context parameter genuinely exists. There is no artifact `kettleKotlinVersion =
2.4.0` can produce that populates the legacy `contextReceiverTypes` field — "reads both" is vacuously
satisfied (22-RESEARCH.md Finding 1, 22-CONTEXT.md's flagged open question resolved as (a)). A future
kotlinc / `kotlin-metadata-jvm` bump that starts populating the legacy field again fails this test loudly.

---

## Boundary + carried-forward items

### Production-code boundary, whole phase (`f2b477e..HEAD`)

`f2b477e` (`docs(22): capture phase context`) is the commit immediately preceding the first Phase-22
plan commit (`20729c4`); everything between them is planning-docs-only (verified:
`git diff --stat f2b477e..2d014b1` touches only `.planning/`).

```
$ git status --porcelain
(empty)

$ git diff --stat f2b477e..HEAD -- 'kettle-model/src/main/*'
(empty)

$ git diff --stat f2b477e..HEAD -- 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
 kettle-mapper/.../dev/kettle/mapper/KotlinToScala3Mapper.kt          | 88 +++++++++++----------
 kettle-tasty-emitter/.../dev/kettle/emitter/classfile/RuntimeBackingSpec.kt | 58 ++++++++++++--
 2 files changed, 101 insertions(+), 45 deletions(-)

$ git log --oneline f2b477e..HEAD -- 'kettle-mapper/src/main/*' 'kettle-tasty-emitter/src/main/*'
37e3c3c feat(22-02): route an extension operator's alias through an ordinary Forwarder
4cf9ed4 test(22-02): relax mapFunction's early-return so an extension operator gets an alias
```

- **`kettle-model/src/main` — EMPTY the whole phase.** No exception exists for it.
- **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`** and
  **`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingSpec.kt`** — the two
  changed files, traced entirely to **22-02** (commits `4cf9ed4` / `37e3c3c`), and to nothing else. This is
  the phase's one pre-blessed pickler-boundary exception (22-CONTEXT.md / 22-RESEARCH.md): the
  extension-operator-alias routing — `mapFunction`'s early-return relaxed so an extension-shaped operator
  reaches the FIDELITY-02 alias block, and `RuntimeBackingSpec.facadeForwarders` routing that alias to an
  ordinary `Forwarder` instead of an `OperatorAlias`. `OperatorAliasRuntimeBacking.kt` and
  `ModuleFacadeRuntimeBacking.kt` (also inside the blessed module) ended up byte-unchanged.
- **`kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`** (+23 lines,
  commit `db1e45f`, 22-04) — the too-new-`mv` module-level diagnostic, in this phase's OWN front-end module.
  In-scope new production code, not an exception to name.
- **`kettle-consumer/src/main`** — `SignedJarHygiene.kt` (new, `33e512e`/`c29f692`, 22-05),
  `MultiReleaseJarSupport.kt` (new, `fdbc0a5`, 22-06), and `DerivedJarAssembler.kt` (+35 lines, 22-05
  step 2 + 22-06 step 6.5). In-scope new production code for this phase's OWN assembler module.

### DJAR-04 close: full support on BOTH jar shapes (no documented refusal invoked)

Both halves of DJAR-04 closed via **full support**, not the "refuse more, ship less" fallback the
requirement permits: the signed jar is assembled (signature stripped, manifest regenerated, `Sealed:`
dropped), and the multi-release jar is assembled with every `META-INF/versions/N/` copy TASTY-patched.
Neither shape was refused-with-diagnostic. The refusal path remains available but was not needed.

### Phase 21's two carried-forward partials — status this phase

- **EXTRACT-02's `PermittedSubclasses` partial** — still captured-but-unconsumed. Phase 22 built no
  sealed-hierarchy fixture of its own (`MirrorFormalValidationTest` reuses Phase 21's top-level-class
  `Shape` hierarchy unchanged), so `AsmClassFacts.permittedSubclassesOf` was not exercised or consumed
  this phase. **Remains open, carried forward to Phase 23/24. EXTRACT-02 is NOT re-ticked here** (already
  Validated in Phase 20; this phase's IDs are EXTRACT-04, DJAR-04, CPARITY-04, CPARITY-05 only).
- **`MetadataTypeMapper.classifierRef`'s nested-class-name (dot-vs-`$`) gap** — 22-CONTEXT.md warned that a
  nested-classifier context-parameter/extension-receiver type WOULD trigger it. Measured this phase:
  `git log f2b477e..HEAD -- '…/MetadataTypeMapper.kt'` is **empty** — the file was never touched. 22-01's
  `extContextFixture` deliberately used **top-level** types (`kettle.extctx.Point`, `kettle.extctx.Logger`)
  for both the extension receiver and the context parameter, so the gap stayed latent. **Still unexercised,
  carried forward to Phase 23/24.**

### Front-end double-diagnostic redundancy (Phase 21's 21-05 finding) — NOT touched

The `MetadataClassExtractor`/`MetadataTypeMapperImpl` double-diagnostic redundancy for a missing sealed
subclass remains a known, non-blocking, pre-existing verbosity issue. 22-CONTEXT.md's "Deferred Ideas"
scoped its cleanup out of this phase; this phase's diagnostic-policy work (22-04) touched
`MetadataModuleExtractor` only, a different code path, so no opportunistic cleanup applied.
`SealedRefusalTest` (Phase 21) re-run green by this gate confirms the redundancy is unchanged and still not
a dangling-`@Child` risk.

### Per-leg divergence

**None found in Phase 22's own surface.** Every executed value (all of Criterion 1–4's tables), every
`TastyAttributionPass.Report`, every SHA-256, and every diagnostic string held identically on Scala 3.3.8
and Scala 3.8.4. The only inter-leg difference anywhere in this gate is the single
`new Box(Circle(1.0)) [inferred] = com.example.features.Box@<hash>` line in `feature-showcase` — a raw JVM
`Object.toString()` identity hash code, non-deterministic across ANY two JVM process runs by definition,
not a Scala-version or Kettle-side divergence (identical to the Phase 21 precedent).

---

## Full downstream gate, both legs, strictly sequential

### Full build

```
./gradlew build --continue -PscalaTestVersion=3.3.8
```
`BUILD SUCCESSFUL in 7m 59s` — 75 actionable tasks: 22 executed, 1 from cache, 52 up-to-date.

Then, only after the 3.3.8 build was fully complete (single Bash invocation, `./gradlew --status` IDLE
before starting):
```
./gradlew build --continue -PscalaTestVersion=3.8.4
```
`BUILD SUCCESSFUL in 8m 29s` — 75 actionable tasks: 21 executed, 2 from cache, 52 up-to-date.

**Per-module test counts (`build/test-results/test/*.xml`), 0 failures / 0 errors across all 8 modules,
byte-identical between legs:**

| Module | Tests | Failures | Errors |
|---|---|---|---|
| kettle-model | 122 | 0 | 0 |
| kettle-mapper | 181 | 0 | 0 |
| kettle-tasty-emitter | 421 | 0 | 0 |
| kettle-testkit | 121 | 0 | 0 |
| kettle-metadata-frontend | 74 | 0 | 0 |
| kettle-compiler-plugin | 440 | 0 | 0 |
| kettle-gradle-plugin | 15 | 0 | 0 |
| kettle-consumer | 33 | 0 | 0 |
| **Total** | **1407** | **0** | **0** |

Recorded transparently rather than assumed: on the 3.8.4 leg `kettle-testkit:test` was served `FROM-CACHE`
(a genuine prior 3.8.4 result, cache-keyed on `scalaTestVersion`, from the 22-06 session) and
`kettle-consumer`/`kettle-metadata-frontend`/`kettle-mapper`/`kettle-model` were `UP-TO-DATE` (their test
inputs have no Scala-version-dependent component) — correct Gradle incrementality, not a false pass. The
actually-per-leg-varying evidence is independently forced to re-execute by the `--rerun` regression guard
below.

### `checkFrontendPurity` + `checkModelPurity`

```
./gradlew :kettle-metadata-frontend:checkFrontendPurity :kettle-model:checkModelPurity
```
`BUILD SUCCESSFUL in 3s` — both tasks executed (not up-to-date) and green.

### The `--rerun` regression guard — 24 named classes, both legs, strictly sequential, non-overlapping XML

Every Phase-22 test class (15) plus Phase 19/20/21's permanent ground-truth classes (9), forced to
re-execute with `--rerun`:

```
./gradlew \
  :kettle-testkit:test --rerun \
    --tests "*ExtContextFixtureHygieneTest*" --tests "*ExtensionContextParamProofTest*" \
    --tests "*ContextReceiverTypesMeasurementTest*" --tests "*ExtensionOperatorAliasProofTest*" \
    --tests "*MirrorFormalValidationTest*" --tests "*TooNewMetadataVersionAssemblyTest*" \
    --tests "*SignedFixtureHygieneTest*" --tests "*SignedJarAssemblerProofTest*" \
    --tests "*MrjarFixtureHygieneTest*" --tests "*MultiReleaseJarAssemblerProofTest*" \
    --tests "*DataEnumSealedProofTest*" --tests "*DerivedJarSubstitutionTest*" \
    --tests "*CoreSurfaceProofTest*" --tests "*ConsumerJarProofTest*" \
  :kettle-mapper:test --rerun --tests "*ExtensionOperatorAliasMapperTest*" \
  :kettle-tasty-emitter:test --rerun --tests "*OperatorAliasRuntimeBackingSpecTest*" \
  :kettle-metadata-frontend:test --rerun --tests "*TooNewMetadataVersionDiagnosticTest*" --tests "*MetadataVersionGroundTruthTest*" \
  :kettle-consumer:test --rerun --tests "*SignedJarHygieneTest*" --tests "*MultiReleaseJarSupportTest*" \
    --tests "*DerivedJarAssemblerTest*" --tests "*DeterministicAssemblyTest*" \
    --tests "*ConsumerMainTest*" --tests "*SealedRefusalTest*" \
  -PscalaTestVersion={3.3.8,3.8.4}
```

**3.3.8 leg** (`BUILD SUCCESSFUL in 38s`, fresh on-disk XML window `17:55:47Z`–`17:56:21Z`) — all 24
classes green, 118 tests, `failures="0" errors="0"`:

| Class | Tests | Module |
|---|---|---|
| ExtContextFixtureHygieneTest | 4 | kettle-testkit |
| ExtensionContextParamProofTest | 6 | kettle-testkit |
| ContextReceiverTypesMeasurementTest | 2 | kettle-testkit |
| ExtensionOperatorAliasProofTest | 2 | kettle-testkit |
| MirrorFormalValidationTest | 6 | kettle-testkit |
| TooNewMetadataVersionAssemblyTest | 3 | kettle-testkit |
| SignedFixtureHygieneTest | 3 | kettle-testkit |
| SignedJarAssemblerProofTest | 3 | kettle-testkit |
| MrjarFixtureHygieneTest | 4 | kettle-testkit |
| MultiReleaseJarAssemblerProofTest | 3 | kettle-testkit |
| DataEnumSealedProofTest | 10 | kettle-testkit |
| DerivedJarSubstitutionTest | 4 | kettle-testkit |
| CoreSurfaceProofTest | 9 | kettle-testkit |
| ConsumerJarProofTest | 6 | kettle-testkit |
| ExtensionOperatorAliasMapperTest | 4 | kettle-mapper |
| OperatorAliasRuntimeBackingSpecTest | 5 | kettle-tasty-emitter |
| TooNewMetadataVersionDiagnosticTest | 5 | kettle-metadata-frontend |
| MetadataVersionGroundTruthTest | 6 | kettle-metadata-frontend |
| SignedJarHygieneTest | 6 | kettle-consumer |
| MultiReleaseJarSupportTest | 6 | kettle-consumer |
| DerivedJarAssemblerTest | 7 | kettle-consumer |
| DeterministicAssemblyTest | 4 | kettle-consumer |
| ConsumerMainTest | 5 | kettle-consumer |
| SealedRefusalTest | 5 | kettle-consumer |

**3.8.4 leg** (`BUILD SUCCESSFUL in 37s`, fresh on-disk XML window `17:56:48Z`–`17:57:21Z` — strictly and
entirely AFTER every 3.3.8-leg timestamp above, no overlap) — the SAME 24 classes, SAME per-class counts,
all green, 118 tests, `failures="0" errors="0"`.

### Both showcases — REBUILT (not typechecked), both consumer legs

**3.3.8 leg** — `examples/feature-showcase/run.sh` and `examples/arrow-showcase/run.sh` unmodified (each
republishes Kettle's 5 modules + `kotlin-lib` fresh, then `scala-cli run scala-consumer/Main.scala`, the
`//> using scala 3.3.8` directive pinning this leg). Both exit `0`, zero `AssertionError`.
`feature-showcase` ends:
```
raw(stretch(3.0)) = 6.0, nameOf(greetName("bob")) = hi bob
addU(2,3) = 5, wideU(2L,3L) = 5, byteU(7) = 7, shortU(9) = 9

Done.
```
`arrow-showcase` ends:
```
  Right(5)
  Both(both scores provided, summing, 7)

Done.
```

**3.8.4 leg** — Kettle's modules + each `kotlin-lib` republished once more (cached / no-op — nothing
Scala-version-dependent changed in the Kotlin build), then `scala-cli run scala-consumer/Main.scala
--scala 3.8.4` for both showcases (the 21-06 precedent for the fast leg). Both exit `0`, zero
`AssertionError`.

**Program-output comparison (build/publish preamble stripped):** `arrow-showcase` output is
BYTE-IDENTICAL between legs (50 lines each, `diff` empty). `feature-showcase` output is identical between
legs (72 lines each) except ONE line — `new Box(Circle(1.0)) [inferred] = com.example.features.Box@<hash>`
— where the trailing `@<hash>` is a raw JVM `Object.toString()` identity hash code, non-deterministic
across any two JVM process runs by definition; every other line, including every asserted VALUE, matches
exactly. Expected non-determinism, not a per-leg logic divergence.

---

## Summary

- **3.3.8 leg:** full gate `BUILD SUCCESSFUL in 7m 59s` (1407 tests, 0 failures/errors, 8 modules); purity
  guards green; `--rerun` regression guard green across all 24 named test classes (118 tests, fresh
  on-disk XML this session); both showcases rebuilt and executed clean.
- **3.8.4 leg:** full gate `BUILD SUCCESSFUL in 8m 29s` (identical 1407/0/0 counts); purity guards green;
  `--rerun` regression guard green across the same 24 classes (118 tests), XML window strictly after the
  3.3.8 leg's; both showcases rebuilt (republish + `scala-cli --scala 3.8.4` override) and executed clean,
  program output identical to 3.3.8 (one expected JVM-identity-hashcode line aside).
- **CPARITY-04's rung-3 proof** (`ExtensionContextParamProofTest` + `ExtensionOperatorAliasProofTest`):
  extension function via dot-syntax (`6`), context parameter via `given` and explicit `using` (`15`/`15`),
  extension operator via `.plus()` (`3`) and via symbolic `+` (`3`) — identical both legs; the operator
  alias routes through a Kettle-authored `Point$package$` facade `Forwarder`, and the dependency jar's
  `PointKt.class`/`WeighingKt.class` are SHA-256-identical before and after assembly.
- **CPARITY-05's dedicated proof** (`MirrorFormalValidationTest`): `Mirror.ProductOf[Money]` both fields
  (`11`/`"USD"`), `Mirror.SumOf[Shape].ordinal` discriminating (`Circle(1)=1`, `Square(2)=0`) — both legs,
  zero hand-rolled Mirror instance in any `src/main`.
- **EXTRACT-04's proof** (`TooNewMetadataVersionDiagnosticTest` + `TooNewMetadataVersionAssemblyTest`):
  exactly one `<module>` diagnostic for a too-new `mv`, module still fully extracts, derived jar still
  executes (`8`), stripped-class refusal separate and unaffected — with the "no genuinely newer format to
  test against" scope bound named explicitly.
- **DJAR-04's proof** (`SignedJar*` + `MultiReleaseJar*`): signed jar assembled and executed (`4`); MRJAR
  every versioned copy TASTY-patched with the base UUID and executed against the JEP 238 copy (`6`) — both
  legs, both via FULL support, no refusal invoked; unsigned/no-versions inputs proven byte-for-byte inert.
- **`contextReceiverTypes`:** VACUOUSLY satisfied — the `-Xcontext-receivers` flag is hard-rejected by the
  pinned kotlinc 2.4.0, and the new-syntax `@Metadata` reports `contextParameters=[logger]`,
  `contextReceiverTypes=[]`.
- **`kettle-model/src/main` byte-unchanged the WHOLE phase; `kettle-mapper`/`kettle-tasty-emitter`
  `src/main` carry ONLY the 22-02 operator-alias change** (`4cf9ed4`/`37e3c3c`), named file-by-file.
- **Two Phase-21 partials carried forward, unchanged, to Phase 23/24** (neither a Phase 22 blocker):
  EXTRACT-02's `PermittedSubclasses` (still captured, still unconsumed); `MetadataTypeMapper.classifierRef`
  nested-class-name gap (still unexercised — 22-01's fixture used top-level types).

**Both-legs gate complete. EXTRACT-04, DJAR-04, CPARITY-04, and CPARITY-05 are Validated by this
evidence — see the `REQUIREMENTS.md` ticks this same plan makes.**
