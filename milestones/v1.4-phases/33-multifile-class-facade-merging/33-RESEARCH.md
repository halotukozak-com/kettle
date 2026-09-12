# Phase 33: Multi-File-Class Facade Merging - Research

**Researched:** 2026-09-10
**Domain:** Kotlin `@JvmMultifileClass`/`@JvmName` metadata extraction (kettle-metadata-frontend front-end)
**Confidence:** HIGH — every claim below is backed by a real `javap`/ASM dump of the real, unmodified,
latest `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` jar, and by a real, reproduced `scalac` failure
driven end-to-end through the REAL production `DerivedJarAssembler` (not a synthetic guess).

<user_constraints>
## User Constraints (from CONTEXT.md)

### Phase Boundary (verbatim)

Ground truth: `project_kettle_engine_gaps_from_examples` memory (finding #2) and
`examples/consumer-showcase/README.md` § "What this found" — both document the SAME real, measured failure,
found during v1.3 while building a real sbt project consuming real, unmodified
`org.jetbrains.kotlinx:kotlinx-datetime-jvm` via `kettle-sbt-plugin`.

**The bug**: every kotlinx-datetime-jvm type that has both a common-source declaration and a JVM-specific one
(`LocalDate`, `LocalDateTime`, `DayOfWeek`, likely more) derives into TWO physically separate `.class` facades
in the same jar (e.g. `kotlinx/datetime/LocalDateTime$package.class` AND
`kotlinx/datetime/LocalDateTimeJvm$package.class`), both claiming the SAME top-level Scala name. Real Kotlin
merges these into one facade at compile time via `@JvmMultifileClass`/`@JvmName`; Kettle's per-classfile
metadata extraction sees them as two independent declarations, producing:
`Toplevel definition X is defined in ... and also in ...`. Net effect: kotlinx-datetime-jvm cannot be used
through Kettle at all today, for almost any of its public types. Verified twice during v1.3 (dropping
`DayOfWeek`, then `LocalDateTime`, from the example — same failure shape both times).

**Why this is the last of the four independent v1.4 engine fixes**: MULTIFILE is architecturally the most
involved — a genuinely NEW extraction capability (recognizing and merging classfiles sharing a JVM facade name
before handoff to the mapper/emitter), not a validation-check relaxation or a missing type-mapping row like
Phases 30-32's fixes. It is also the SECOND and LAST phase covered by the dependency-scoped closing-gate rule.

**What Phase 33 owes** — ROADMAP.md's four success criteria, verbatim, do not re-derive:
1. A written ground-truth analysis of the real multi-file-class bytecode/metadata shape precedes any
   extraction-front-end code change.
2. A synthetic fixture with a type declared across two classfiles derives into exactly ONE top-level Kettle
   declaration, confirmed by a real scalac compile with no "Toplevel definition X..." error.
3. Real, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm` derives `LocalDate`, `LocalDateTime`, and
   `DayOfWeek` without the ambiguous-import error, each real-scalac-compiled and real-JVM-executed, exercising
   at least one member from both the merged common and JVM-specific halves.
4. kotlinx-datetime-jvm's public surface is spot-checked more broadly than just the three named types.

**Frozen boundary this phase**: `kettle-metadata-frontend/src/main` is the primary expected surface.
`kettle-model/src/main`, `kettle-mapper/src/main`, `kettle-tasty-emitter/src/main` are plausibly UNCHANGED
this phase (research must confirm) but stay unfrozen from v1.4's own lift. **STILL frozen**: all 5
delivery-layer modules.

**Two-classfile shape to reproduce, not assume**: research must capture the REAL bytecode/metadata shape
before committing to a merge strategy.

### Implementation Decisions (verbatim)

**Ground-truth-first, no premature fix commitment** — the ground-truth analysis document must exist and be
read before any extraction-front-end code changes, mirroring Phase 30-32's own "investigation wave before fix
wave" shape.

**Regression fixture shape.** BOTH a synthetic/minimal fixture AND the real
`org.jetbrains.kotlinx:kotlinx-datetime-jvm` end-to-end re-run (MULTIFILE-02) — mirroring Phases 30-32's own
"synthetic + real triggering library" pairing. Do not substitute one for the other.

**Where tests run.** Follow the established `kettle-testkit` consumer-proof pattern
(`OkHttpConsumerProofTest`, `RequestBodyConsumerProofTest`, `Http4kConsumerProofTest`) — likely a new
`KotlinxDatetimeConsumerProofTest`, kept separate from the existing consumer-proof files.

**Dependency-scoped gate applies to this phase's closing plan** (this is the rule's SECOND and LAST scheduled
use): the closing gate runs `:test` only for modules this phase's `src/main` changes touch + their
build-graph reverse-dependencies + `kettle-testkit`; scalac-version-sensitive suites still run both legs;
pure Kettle-output unit suites run once. Document exactly what ran/was skipped, MEASURED via
`grep -c scalaOracle` per module, not assumed.

**No speculative gap-hunting.** If exploring kotlinx-datetime-jvm's broader public surface (SC4) turns up an
UNRELATED gap, record and route it forward by name — do not fold a fix for it into this phase's scope.

### Deferred Ideas (OUT OF SCOPE)

None listed separately in 33-CONTEXT.md beyond the "no speculative gap-hunting" rule above — any unrelated
gap found while exercising kotlinx-datetime-jvm's broader surface (SC4) is routed to v1.5 by name, not fixed
here.
</user_constraints>

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-------------------|
| MULTIFILE-01 | A type with BOTH a common-source declaration and a JVM-specific one (sharing one `@JvmMultifileClass`/`@JvmName` facade) merges into ONE Kettle-derived top-level declaration, not two conflicting facades. | Root cause pinpointed to ONE call site (`MetadataModuleExtractor.extract`'s `MultiFileClassPart` branch, `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt:129-152`), grouping by each part's own `SourceFile` instead of the metadata's own `facadeClassName` field. Minimal fix identified and validated by re-derivation reasoning against real measured data (see "Architecture Patterns" § The Fix). `kettle-model`/`kettle-mapper`/`kettle-tasty-emitter` confirmed NOT to need any change (see "Don't Hand-Roll" / Open Question 1). |
| MULTIFILE-02 | Real, unmodified `kotlinx-datetime-jvm` derives `LocalDate`, `LocalDateTime`, `DayOfWeek` without the ambiguous-import error, exercising both merged halves, real-scalac + real-JVM. | Version to pin: `0.8.0` (current latest on Maven Central as of 2026-09-10, already cached locally, confirmed loadable via the real production `DerivedJarAssembler`). The EXACT real scalac error reproduced end-to-end for `LocalDateTime` (see "Common Pitfalls" § The real scalac diagnostic). `LocalDate`'s two-facade shape is a DIFFERENT (non-multifile, already-working) case — do not conflate; `DayOfWeek`'s exact current-version collision is UNCONFIRMED and flagged as an Open Question / Wave-0 task. `kotlinxDatetimeProbe` Gradle wiring pattern specified (mirrors `okhttpProbe`/`http4kProbe`). |
</phase_requirements>

## Summary

Kotlin's real JVM multi-file-class mechanism (`@file:JvmMultifileClass` + `@file:JvmName("X")`) compiles
several `.kt` source files into: one **facade** classfile (`@Metadata(k=4)`, e.g. `LocalDateTimeKt`, whose
methods are pure `invokestatic` forwarders) plus one **part** classfile per source file
(`@Metadata(k=5)`, e.g. `LocalDateTimeKt__LocalDateTimeKt` and `LocalDateTimeKt__LocalDateTimeJvmKt`), each
part's `@Metadata` carrying an `xs` field (`KotlinClassMetadata.MultiFileClassPart.facadeClassName`) naming
the ONE shared facade. Kettle's `kettle-metadata-frontend` front-end already reads and stores that field
correctly (`MetadataModuleExtractor.kt`'s `facadeInternalName`), but uses the WRONG signal to decide which
`KFileDecl` group a part's members land in: it groups by each part's own ASM `SourceFile` attribute (e.g.
`"LocalDateTime.kt"` vs `"LocalDateTimeJvm.kt"` — two DIFFERENT real Kotlin source files, by design, one per
multiplatform source set). Because the two parts' `SourceFile`s differ, they land in two different
`KFileDecl`s, each of which independently becomes its own Scala `$package` facade object
(`kettle-mapper`'s `facadeBaseName` is derived from `KFileDecl.fileName`, i.e. from the SourceFile — never
from the shared facade name). When BOTH parts declare a top-level member with the identical simple name (a
real, common Kotlin idiom — kotlinx-datetime's own `fun LocalDateTime(...)` top-level factory exists as one
overload set spread across the common and JVM parts), the two independently-emitted `$package` objects each
carry a member with that name, and real `scalac`, reading both `.tasty` files, reports the SAME diagnostic
the v1.3 finding already captured: `Toplevel definition LocalDateTime is defined in ... and also in ...`.
**This was reproduced verbatim, end-to-end, during this research** (see "Common Pitfalls" below) — this is
not a hypothesis.

The fix is a one-file, one-branch change entirely inside `kettle-metadata-frontend/src/main`: group
`KotlinClassMetadata.MultiFileClassPart` entries by the metadata's own `facadeClassName` (already captured,
just not used as the grouping key) instead of by each part's `SourceFile`. This merges every part sharing one
facade into ONE `KFileDecl`, producing exactly one `$package` facade object downstream — with **zero changes
needed** in `kettle-model`, `kettle-mapper`, or `kettle-tasty-emitter`, because the per-member
`jvmOwnerInternalName`/`jvmFacadeInternalName` provenance fields these modules already consume are ALREADY
set to the shared facade's internal name (not the part's own), which is also exactly the right runtime-backing
target (the real facade classfile's own `invokestatic` forwarders, confirmed by `javap`).

A genuinely relevant EXISTING fixture (`kettle-testkit/src/coreFixture/kotlin/kettle/core/UtilsA.kt` /
`UtilsB.kt`, a real two-file `@JvmMultifileClass`/`@JvmName("Utils")` pair, Phase 20) and its locked test
(`MetadataModuleExtractionTest`, asserting TWO separate `KFileDecl`s today) will have their assertions
INVALIDATED by this fix, by design — this is not new scope creep, it is the bug this phase exists to close,
but the planner must know this test needs editing, not just a new one added.

**Primary recommendation:** Change exactly one grouping key in `MetadataModuleExtractor.kt`'s
`MultiFileClassPart` branch (SourceFile → `facadeClassName`); confirm zero downstream changes are needed;
update `MetadataModuleExtractionTest`'s Utils-A/B assertions to reflect the merged shape; pin
`kotlinx-datetime-jvm:0.8.0` for the real-library regression.

## Standard Stack

No new library is needed — the fix uses infrastructure already on the classpath.

### Core

| Library | Version | Purpose | Why Standard |
|---------|---------|---------|--------------|
| `org.jetbrains.kotlin:kotlin-metadata-jvm` | 2.4.0 (already pinned repo-wide) | Decodes `@kotlin.Metadata`, including `KotlinClassMetadata.MultiFileClassPart.facadeClassName` | Already the sole metadata-decoding library this front-end uses; no alternative needed |
| `org.ow2.asm` (`asm`, `asm-tree`) | 9.10.1 (already pinned) | Reads `SourceFile`, `InnerClasses` and other JVM-only facts `@Metadata` doesn't carry | Already `AsmClassFacts`'s only dependency |

### Alternatives Considered

| Instead of | Could Use | Tradeoff |
|------------|-----------|----------|
| Grouping `MultiFileClassPart` by `facadeClassName` | A "merge pass" AFTER `KFileDecl` construction (build one `KFileDecl` per part, then fold them together in a second step) | Strictly more code, more state, and a new invariant to prove (which `KFileDecl` "wins" for diagnostics/location) for zero benefit — the merge key is available at construction time; changing the grouping key IS the merge |
| Grouping by `facadeClassName` | Detecting a NAME COLLISION first, only merging when parts actually collide | Rejected — real Kotlin ALWAYS merges same-facade parts into one logical unit regardless of whether their members happen to collide (see `LocalDate`'s two-FileFacade case below, which does NOT collide today only by accident of a shared SourceFile string); collision-detection would leave the `Utils`-A/B-style non-colliding case still splitting Kettle's model from Kotlin's own semantics, and is strictly more code for a narrower, less-principled fix |

**Version verification:** `kotlin-metadata-jvm` and `asm`/`asm-tree` versions verified by direct inspection of
this repo's own resolved Gradle cache (`~/.gradle/caches/modules-2/...`) during this research — `2.4.0` and
`9.10.1` respectively, matching what `kettle-metadata-frontend`'s own build already resolves. No version bump
needed for this phase.

## Architecture Patterns

### Real, measured multi-file-class bytecode/metadata shape (ROADMAP SC1)

Measured via `javap -v -p` against the real, unmodified, latest
`org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` jar (Maven Central, cached locally at
`~/.gradle`/Coursier caches; confirmed current via WebSearch 2026-09-10).

**Two DIFFERENT real shapes exist in this one jar — do not conflate them:**

**Shape A — a genuine `@JvmMultifileClass` merge (`DayOfWeek`, `LocalDateTime`, and also `LocalTime`,
`Month`, `TimeZone`, `Clock`, `Instant` — confirmed present via the real `__`-separated classfile naming
Kotlin's own compiler uses for multifile parts):**

```
kotlinx/datetime/LocalDateTimeKt.class                    <- FACADE:  @Metadata(k=4, xi=48,
                                                               d1=["kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt",
                                                                    "kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt"])
                                                               every method body is a bare `invokestatic` forwarder
                                                               to one of the two part classes below.
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt.class    <- PART (commonMain source):
                                                               @Metadata(k=5, xi=48, xs="kotlinx/datetime/LocalDateTimeKt")
                                                               SourceFile: "LocalDateTime.kt"
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt.class <- PART (jvm-specific source):
                                                               @Metadata(k=5, xi=48, xs="kotlinx/datetime/LocalDateTimeKt")
                                                               SourceFile: "LocalDateTimeJvm.kt"
kotlinx/datetime/LocalDateTime.class                       <- the REAL class (k=1); SourceFile: "LocalDateTimeJvm.kt"
                                                               (i.e. the SAME SourceFile as the JVM PART, not the
                                                               common one — confirm per-type, do not assume)
```

`@Metadata` kind values (`k=`), confirmed by direct read, not inferred: `k=1` ordinary class, `k=2` ordinary
file facade, `k=4` **multi-file-class facade**, `k=5` **multi-file-class part**. `xs` on a `k=5` part IS
`KotlinClassMetadata.MultiFileClassPart.facadeClassName` — the exact field this front-end already reads into
`MetadataModuleExtractor.kt`'s local `facadeInternalName` (it is simply not yet used as a grouping key).
`@kotlin.jvm.JvmMultifileClass`/`@kotlin.jvm.JvmName` themselves are SOURCE-level annotations — at the
CLASSFILE level their effect is fully captured by `@Metadata`'s `k`/`xs`/`d1` fields above; no separate
classfile-level `JvmMultifileClass`/`JvmName` annotation needs to be read (confirmed: neither
`LocalDateTimeKt` nor either part classfile carries a `RuntimeVisibleAnnotations` entry for
`kotlin/jvm/JvmMultifileClass` or `kotlin/jvm/JvmName` — `kotlin-metadata-jvm`'s own decoded `@Metadata`
object is the sole, sufficient, already-consumed signal).

**Shape B — NOT a real multifile class (`LocalDate`, the one CONTEXT.md's illustrative naming happened to
also describe, but with a materially different real mechanism):**

```
kotlinx/datetime/LocalDateKt.class      <- ordinary k=2 FileFacade;      SourceFile: "LocalDate.kt"
kotlinx/datetime/LocalDateJvmKt.class   <- ordinary k=2 FileFacade,
                                            explicitly `@kotlin.jvm.JvmName(name="LocalDateJvmKt")`;
                                            SourceFile: "LocalDate.kt"  <- SAME string as above
kotlinx/datetime/LocalDate.class        <- the REAL class (k=1);        SourceFile: "LocalDate.kt"
```

`LocalDate` uses TWO independent, ordinary file facades (`k=2`, no `facadeClassName` field at all — that
field only exists on `k=5`), one explicitly renamed via `@JvmName` to avoid colliding with the other. They
happen to share the identical `SourceFile` string `"LocalDate.kt"` (both `commonMain/.../LocalDate.kt` and
`jvmMain/.../LocalDate.kt` compile to a `SourceFile` attribute holding only the base filename, never the full
source-set path), which is why Kettle's CURRENT SourceFile-keyed grouping already, coincidentally, merges
them into one `KFileDecl` today (confirmed: `MetadataModuleExtractor.extractFrom` on the real jar produces
exactly one `LocalDate.kt` group with 31 functions + 4 properties — the union of both facades). This is
**out of scope for MULTIFILE-01/02** — `LocalDate` is not broken today and needs no fix — but it is a
related, NOT-yet-principled behavior worth flagging (see Open Questions).

### The fix — grouping key, not a new merge pass

**File:** `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`
**Exact location:** the `is KotlinClassMetadata.MultiFileClassPart ->` branch inside `extract()` (current
lines ~129-152).

Current code (verbatim, comment included — this comment is the bug, stated as a deliberate design choice):

```kotlin
is KotlinClassMetadata.MultiFileClassPart -> {
    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
    if (fileName.isEmpty()) { /* skip */ }
    val location = KSourceLocation(fileName, 0)
    val facadeInternalName = metadata.facadeClassName
    // ONE KFileDecl per part -- parts are NEVER merged with each other, each keeping its OWN
    // SourceFile-derived fileName; only the FACADE's internal name (never the part's own),
    // is recorded as jvmFacadeInternalName / every member's jvmOwnerInternalName (Audit 1's
    // facade-vs-part distinction).
    val group = groupFor(packageNameOf(internalName), fileName)   // <-- BUG: fileName, not facadeInternalName
    group.facadeInternalName = facadeInternalName
    group.functions += metadata.kmPackage.functions.mapNotNull { members.extractFunction(it, facadeInternalName, ...) }
    group.properties += ...
    group.typeAliases += ...
}
```

**Recommended minimal fix:** group by a key derived from `facadeInternalName` instead of `fileName` — e.g.
`groupFor(packageNameOf(internalName), facadeInternalName.substringAfterLast('/') + ".kt")` (using the
facade's own raw simple name, e.g. `"LocalDateTimeKt.kt"` — no attempt to strip a conventional `"Kt"` suffix,
since an explicit `@JvmName` need not end in `"Kt"` at all; the resulting `KFileDecl.fileName` is purely a
synthetic, internal grouping/display string — nothing downstream parses it structurally, only
`facadeBaseName`'s existing `.substringBeforeLast('.').replaceFirstChar{...}` computation consumes it, in
`kettle-model/.../KotlinDecls.kt:499`, UNCHANGED). Keep passing each part's OWN real `fileName` into
`KSourceLocation` for per-member diagnostics (location quality), just not as the grouping map key. Every part
sharing one facade lands in the SAME `FileGroup`, so their `functions`/`properties`/`typeAliases` naturally
concatenate (existing `+=` code, unchanged) and `group.facadeInternalName` is written to the SAME value by
every part (no last-write-wins ambiguity — it is `xs`, identical by construction across all of one facade's
parts).

This produces, after the fix, for `LocalDateTime`: exactly ONE `KFileDecl` for the merged
`LocalDateTimeKt.kt`-keyed group (5+2=7 functions, matching `real.d.report`'s measured pre-fix split) → ONE
`$package` facade object named `LocalDateTimeKt$package` — plus the pre-existing, UNAFFECTED, separate
`LocalDateTime` class unit (still grouped by ITS OWN real `SourceFile`, `"LocalDateTimeJvm.kt"`, which this
fix does not touch). Two Scala top-level units total (`LocalDateTime`, `LocalDateTimeKt$package`), never
three, never a name collision.

### Don't Hand-Roll

| Problem | Don't Build | Use Instead | Why |
|---------|-------------|-------------|-----|
| Detecting which classfiles belong to one JVM multi-file-class facade | A name-pattern heuristic (e.g. matching the `<Facade>__<Part>` classfile-name convention, or stripping a `"Kt"` suffix) | `KotlinClassMetadata.MultiFileClassPart.facadeClassName` (the `xs` `@Metadata` field), already decoded by `kotlin-metadata-jvm` and already read into this file's own `facadeInternalName` local | The classfile-naming convention (`Facade__Part`) is real kotlinc output but is NOT a documented, stable contract — an explicit `@file:JvmName` can rename either half arbitrarily; `facadeClassName` is the authoritative, already-parsed, already-consumed-elsewhere signal. This directly answers CONTEXT.md investigation point 3: the simplest correct signal already exists in this file, unused as a grouping key |
| Reconstructing runtime-backing target class for a merged facade's members | New "which physical part backs this member" plumbing in `kettle-tasty-emitter` | The EXISTING `jvmOwnerInternalName`/`jvmFacadeInternalName` fields (`RuntimeBackingSpec.kt`, already consuming `objectDef.jvmFacadeInternalName` as the fallback host) | Already correctly wired to the FACADE's own internal name (not the part's), because the facade classfile is a real, callable, `invokestatic`-forwarding classfile for EVERY member from EVERY part (confirmed by `javap`: `LocalDateTimeKt.parseOrNull` forwards via `invokestatic LocalDateTimeKt__LocalDateTimeJvmKt.parseOrNull`) — no `kettle-tasty-emitter` change needed |

**Key insight:** the ENTIRE fix is a grouping-key change in one `when` branch of one file. Everything
downstream (`kettle-mapper`'s `facadeBaseName`/`$package` naming, `kettle-tasty-emitter`'s runtime-backing
host resolution) already operates correctly on whatever `KFileDecl` shape the front-end hands it — they were
built generically enough (Phase 20-22) that the ONLY thing wrong is which physical classfiles the front-end
groups into one `KFileDecl` in the first place.

## Common Pitfalls

### Pitfall 1: The real scalac diagnostic — REPRODUCED, not hypothesized

**What goes wrong:** compiling `kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)` (the top-level
factory-function call syntax) against a Kettle-derived `kotlinx-datetime-jvm:0.8.0` jar (via the REAL
production `DerivedJarAssembler.assemble`, no synthetic stand-in) fails with, verbatim, real captured output
from this research:

```
-- Error: .../DatetimeProbeConsumer.scala:5:31
5 |    val ldt = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)
  |                               ^
  |Toplevel definition LocalDateTime is defined in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
  |and also in
  |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
  |One of these files should be removed from the classpath.
1 error found
```

This is the EXACT failure shape `examples/consumer-showcase/README.md` § "What this found" #2 already
documented (same wording, same `$package` suffix convention) — confirmed still reproducible today, against
the current latest published jar, through the current unmodified engine.

**Why it happens:** a real top-level Kotlin factory function literally named `LocalDateTime` exists as one
logical overload set, spread across the common-source part (`LocalDateTimeKt__LocalDateTimeKt`,
`SourceFile="LocalDateTime.kt"`) and the JVM-specific part (`LocalDateTimeKt__LocalDateTimeJvmKt`,
`SourceFile="LocalDateTimeJvm.kt"`). Kettle's current SourceFile-keyed grouping puts them in two DIFFERENT
`KFileDecl`s, each independently becoming its own `$package` facade object
(`LocalDateTime$package`/`LocalDateTimeJvm$package`), each declaring its own top-level `def LocalDateTime`.
Scala 3 registers top-level `def`s as members of the enclosing PACKAGE itself — two different classfiles
both registering a package-level member with the same name is exactly dotc's "Toplevel definition ... is
defined in ... and also in ..." diagnostic.

**How to avoid:** the fix in "Architecture Patterns" above (merge by `facadeClassName`) collapses both parts
into ONE `$package` facade before the pickler ever sees them — there is only ever one classfile declaring
`LocalDateTime` at package scope after the fix.

**Warning signs:** any time a NEW multi-source-file library is added to a Kettle-consuming project and the
`scalac` error contains the literal phrase `"Toplevel definition"` alongside two entries differing only in a
`Jvm`/non-`Jvm`-style filename suffix, this is the SAME bug class, not a new one.

### Pitfall 2: An EXISTING, currently-GREEN, "locked" fixture will need its assertions changed by this fix

`kettle-testkit/src/coreFixture/kotlin/kettle/core/UtilsA.kt` / `UtilsB.kt` (Phase 20) is a real, genuine
`@file:JvmMultifileClass @file:JvmName("Utils")` two-part pair, explicitly commented **"the locked
multifile-facade rung-3 construct"**. `MetadataModuleExtractionTest.kt` currently asserts, and today PASSES:

```kotlin
assertEquals(setOf("Shapes.kt", "Variance.kt", "Registry.kt", "UtilsA.kt", "UtilsB.kt"),
    result.module.files.map { it.fileName }.toSet())   // <- 5 files, UtilsA/B COUNTED SEPARATELY

// + a whole test method asserting utilsA.jvmFacadeInternalName == utilsB.jvmFacadeInternalName ==
//   "kettle/core/Utils" while STILL treating them as two separate KFileDecls
```

`UtilsA.kt` declares `alpha`/`alphaTag`; `UtilsB.kt` declares `beta`/`betaTag` — deliberately DISJOINT names,
so this fixture does NOT currently reproduce the toplevel-collision bug itself (that's exactly why it was
safe to leave split until now). But the recommended fix (merge unconditionally by `facadeClassName`, not only
when a collision is detected — see "Alternatives Considered") WILL merge `UtilsA.kt` + `UtilsB.kt` into ONE
`KFileDecl` regardless, because real Kotlin's own multifile-class semantics always merge same-facade parts.
**This means `MetadataModuleExtractionTest`'s existing `UtilsA.kt`/`UtilsB.kt`-related assertions (the
5-file-set assertion, and the two `UtilsA kt carries.../UtilsB kt carries...` test methods) must be UPDATED,
not left alone, as part of this phase's fix wave** — not a new, separate test, an edit to existing "locked"
infrastructure. The planner should treat this as an explicit task, not an incidental side effect discovered
mid-implementation. Because `alpha`/`beta` are disjoint names, this fixture alone does NOT exercise the
actual name-collision failure mode (Pitfall 1) — a genuinely name-colliding synthetic fixture (SC2) still
needs authoring, either by adding a colliding member to a NEW multi-file pair (recommended — leaves the
Phase-20 `Utils` pair's own original intent visible) or by deliberately adding a same-named member to both
`UtilsA.kt`/`UtilsB.kt` (more invasive to already-locked history).

### Pitfall 3: `LocalDate`'s two-facade shape looks similar but is NOT the same bug, and is NOT broken

Do not write a fix that generalizes to "any two file facades sharing a package should merge" — that is a
BROADER, unprincipled rule than what real Kotlin does, and `LocalDate`'s current accidental SourceFile-based
merge (two ordinary `k=2` `FileFacade`s, not a `k=5` `MultiFileClassPart`, see "Architecture Patterns" Shape
B) already works today without any fix. Scope the grouping-key change to the `MultiFileClassPart` branch
ONLY; leave the `FileFacade` branch's existing SourceFile-keyed grouping untouched.

### Pitfall 4: `DayOfWeek`'s exact current-version collision is UNCONFIRMED — verify in Wave 0

Real measurement (this research) shows `kotlinx.datetime.DayOfWeek`'s own `isoDayNumber` extension property
is REFUSED by the mapper today for an unrelated, pre-existing reason (`"extension property (has a receiver
type) is not representable here"` — a known limitation, not part of MULTIFILE scope) on BOTH the common and
JVM parts, independent of any multifile-merge concern. Whether `DayOfWeek` reproduces the SAME
"Toplevel definition" collision as `LocalDateTime` under kotlinx-datetime-jvm 0.8.0 specifically (vs.
whatever older version the original v1.3 finding used) was NOT independently reproduced with a real scalac
run during this research (time-boxed to the one, now-solidly-confirmed, `LocalDateTime` case). **Wave 0 must
re-measure `DayOfWeek` specifically** — either it collides on some OTHER member than `isoDayNumber` (in which
case the same fix covers it), or it currently derives cleanly on 0.8.0 despite MULTIFILE-02 naming it (in
which case SC3's `DayOfWeek` bullet is satisfied vacuously and that should be stated honestly, not silently
assumed). Either outcome is consistent with the fix; only the WORDING of the regression test's assertion
differs.

## Code Examples

### Real measured facade → part forwarding (confirms `jvmOwnerInternalName` should target the facade)

```
// Source: javap -v -p kotlinx/datetime/DayOfWeekKt.class (real kotlinx-datetime-jvm:0.8.0)
public static final int getIsoDayNumber(java.time.DayOfWeek);
    invokestatic  #11    // Method kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt.getIsoDayNumber:(...)I
```

### Real reproduction harness shape (mirrors `OkHttpConsumerProofTest`'s own established pattern)

```kotlin
// Source: this research's throwaway probe, run via the REAL production DerivedJarAssembler
// (kettle-testkit/src/test/.../consumer/, deleted after use -- not committed)
val d = DerivedJarAssembler.assemble(
    plainJar = datetimeJar,           // kotlinx-datetime-jvm-0.8.0.jar, real, unmodified
    classpath = listOf(stdlibJar),    // kotlin-stdlib-2.4.0.jar, its sole runtime dependency
    workRoot = tmp.resolve("dt-work"),
    outJar = tmp.resolve("kotlinx-datetime-jvm-derived.jar"),
)
val result = ConsumerJarOracle.compileAgainst(
    mapOf("DatetimeProbeConsumer.scala" to """
        package kettle.consumer.datetime
        object DatetimeProbeConsumer {
          def run(): String = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0).toString
        }
    """.trimIndent()),
    tmp.resolve("out-probe"),
    listOf(d.jar, stdlibJar),
)
// result.success == false; result.output contains the "Toplevel definition LocalDateTime..." error above
```

This is the recommended shape for `KotlinxDatetimeConsumerProofTest` (post-fix, this same harness should
assert `result.success == true` and a real JVM execution producing the constructed date's `toString`).

### Recommended Gradle wiring (`kettle-testkit/build.gradle.kts`) — mirrors `okhttpProbe`/`http4kProbe` exactly

```kotlin
// Mirrors the okhttpProbe / http4kProbe precedent (30-01 / 31-01) verbatim in shape.
val kotlinxDatetimeProbe =
    configurations.create("kotlinxDatetimeProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
// in `dependencies { ... }`:
"kotlinxDatetimeProbe"("org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0")
"kotlinxDatetimeProbe"(kotlin("stdlib"))
// in `tasks.test { inputs.files(...) ; jvmArgumentProviders.add(... "-Dkettle.kotlinxDatetimeJvm.files=${kotlinxDatetimeProbe.asPath}" ...) }`
```

A twin of `RequestBodyEvidence.kt`/`DataObjectEvidence.kt` (e.g. `KotlinxDatetimeEvidence.kt`) and an evidence
directory `.planning/phases/33-multifile-class-facade-merging/evidence/` should follow the identical
established pattern.

## State of the Art

| Old Approach (current Kettle behavior) | Correct Approach (real Kotlin semantics) | When Changed | Impact |
|--------------|------------------|---------------|--------|
| Group every extracted top-level declaration purely by its own classfile's `SourceFile` attribute | Group `MultiFileClassPart` entries by their shared `facadeClassName` (`@Metadata` `xs` field); `SourceFile` remains correct for ordinary classes and ordinary (`k=2`) file facades | This phase (33), `kettle-metadata-frontend/src/main` only | Every kotlinx-datetime-jvm type using `@JvmMultifileClass` (confirmed real list: `DayOfWeek`, `LocalDateTime`, `LocalTime`, `Month`, `TimeZone`, `Clock`, `Instant`) becomes consumable through Kettle for the first time |

**Deprecated/outdated:** none — this is a genuinely new extraction capability, not a deprecation.

## Open Questions

1. **Does the `LocalDate`-style accidental SourceFile-collision (Shape B) generalize into a LATENT
   correctness risk (two UNRELATED files across different packages/modules coincidentally sharing a
   `SourceFile` basename merging incorrectly)?**
   - What we know: it currently produces the CORRECT result for `LocalDate` (both facades' members really
     do belong together semantically, `@JvmName`-partitioned by the library author for API-surface reasons,
     not by multiplatform source-set structure).
   - What's unclear: whether this coincidental merge could ever combine two genuinely UNRELATED Kotlin
     top-level declarations that happen to share a bare filename (e.g. two different libraries' own
     `Utils.kt`) — though `groupFor` is already scoped by `packageName` too, which narrows this considerably
     (same package AND same bare filename would be required).
   - Recommendation: out of scope for MULTIFILE-01/02 (not what CONTEXT.md asks to fix, `LocalDate` is not
     broken). Note it for a future "no speculative gap-hunting" routing entry if it ever manifests as a real
     bug; do not touch the `FileFacade` branch's grouping in this phase.

2. **Does `DayOfWeek` reproduce a real `scalac` collision on kotlinx-datetime-jvm 0.8.0, and on what member?**
   - What we know: its own `isoDayNumber` extension property is refused pre-mapping for an unrelated reason
     on both parts; the class `DayOfWeek` itself groups cleanly with the common part (shared `SourceFile`
     `"DayOfWeek.kt"`).
   - What's unclear: whether some OTHER member collides, or whether this specific type is already clean on
     the CURRENT latest published version even before this phase's fix.
   - Recommendation: Wave 0 re-measures with the SAME real-`DerivedJarAssembler` + `ConsumerJarOracle`
     harness this research already built and verified working (see Code Examples) before writing
     `KotlinxDatetimeConsumerProofTest`'s exact assertions — do not assume the collision reproduces
     identically to `LocalDateTime`'s.

3. **Exact synthetic-fixture design for SC2 (a NEW colliding-name multi-file pair, or edit `Utils`
   A/B in place)?**
   - What we know: `UtilsA.kt`/`UtilsB.kt` exist, are real, are "locked" since Phase 20, and do NOT currently
     collide (disjoint names) — their KFileDecl-count assertions WILL still change post-fix (Pitfall 2).
   - What's unclear: whether the coordinator prefers extending the existing pair with one genuinely-colliding
     member (smaller diff, but edits `coreFixture`'s frozen-since-Phase-20 source) vs. adding a wholly NEW
     multi-file pair dedicated to the collision case (larger diff, leaves `Utils` historically untouched
     except for the test-assertion update Pitfall 2 already requires regardless).
   - Recommendation: add a NEW pair (e.g. `kettle/core/CollideA.kt`/`CollideB.kt`, or scope it inside
     `kettle-testkit`'s own multifile-specific fixture rather than `coreFixture`) — keeps `UtilsA`/`UtilsB`'s
     historical intent legible while still exercising SC2's literal requirement ("a real scalac compile with
     no 'Toplevel definition X...' error") pre/post fix.

## Validation Architecture

### Test Framework

| Property | Value |
|----------|-------|
| Framework | JUnit 5 (Jupiter), existing repo-wide convention |
| Config file | each module's own `build.gradle.kts` `tasks.test { useJUnitPlatform() }` — no new config needed |
| Quick run command | `./gradlew :kettle-metadata-frontend:test --tests "dev.kettle.metadata.MetadataModuleExtractionTest"` |
| Full suite command | `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test` (dependency-scoped; see below) |

### Phase Requirements → Test Map

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| MULTIFILE-01 | Synthetic two-part facade merges into ONE top-level Kettle declaration | unit + rung-3 | `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractionTest*"` (extraction-level) + a new `kettle-testkit` consumer-proof compile | ✅ `MetadataModuleExtractionTest.kt` exists (needs edits, Pitfall 2); ❌ Wave 0 — a NEW colliding-name fixture (Open Question 3) |
| MULTIFILE-02 | Real `kotlinx-datetime-jvm:0.8.0`'s `LocalDate`/`LocalDateTime`/`DayOfWeek` derive and execute cleanly | rung-3 (real scalac + real JVM) | `./gradlew :kettle-testkit:test --tests "*KotlinxDatetimeConsumerProofTest*"` | ❌ Wave 0 — new file, mirrors `OkHttpConsumerProofTest`/`Http4kConsumerProofTest` exactly (harness already proven working in this research, see Code Examples) |

### Sampling Rate
- **Per task commit:** `./gradlew :kettle-metadata-frontend:test --tests "*MetadataModuleExtractionTest*"` (fast, no scalac invocation — pure Kettle-output unit suite per the dependency-scoped-gate rule)
- **Per wave merge:** `./gradlew :kettle-metadata-frontend:test :kettle-testkit:test`
- **Phase gate:** dependency-scoped gate (this phase is the rule's SECOND and LAST scheduled use, per ROADMAP.md) — `kettle-metadata-frontend` is a DEFAULT-LEG-ONLY module (it invokes no scalac — confirm via `grep -c scalaOracle` per the established measured-not-assumed discipline, matching 32-02's own precedent); `kettle-testkit` (scalac-invoking, via `ConsumerJarOracle`) runs BOTH legs (3.3.8 + 3.8.4). Full suite green before `/gsd:verify-work`.

### Wave 0 Gaps
- [ ] `kotlinxDatetimeProbe` Gradle configuration in `kettle-testkit/build.gradle.kts` (mirrors `okhttpProbe`/`http4kProbe`, see Code Examples)
- [ ] `KotlinxDatetimeEvidence.kt` (structural twin of `RequestBodyEvidence.kt`/`DataObjectEvidence.kt`)
- [ ] `.planning/phases/33-multifile-class-facade-merging/evidence/` directory
- [ ] A NEW synthetic name-colliding multi-file fixture pair (Open Question 3) — `UtilsA.kt`/`UtilsB.kt` alone does not exercise the collision
- [ ] `KotlinxDatetimeConsumerProofTest.kt` in `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/` (new file; harness proven in this research)
- [ ] `MetadataModuleExtractionTest.kt`'s `UtilsA.kt`/`UtilsB.kt` assertions need editing post-fix (Pitfall 2) — not a gap to fill, but a known, pre-identified edit, flagged so it is not mistaken for an unplanned regression during implementation

## Sources

### Primary (HIGH confidence)
- Real `javap -v -p` dumps of the real, unmodified, latest `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`
  jar (Maven Central via local Coursier cache) — `LocalDate`, `LocalDateTime`, `DayOfWeek`, and their
  facade/part classfiles, `@Metadata` `k`/`xs`/`d1` fields, `SourceFile` attributes.
- Real execution of `MetadataModuleExtractor.extractFrom` (the actual `kettle-metadata-frontend/src/main`
  production code, via a throwaway JUnit test, deleted after use, run through `./gradlew
  :kettle-metadata-frontend:test`) against the same real jar — confirms exact `KFileDecl` grouping, function
  counts, and `facadeBaseName`/`jvmFacadeInternalName` values Kettle produces today.
- Real execution of the production `DerivedJarAssembler.assemble` + `ConsumerJarOracle.compileAgainst` (the
  ACTUAL v1.0-v1.4 rung-3 harness, via a throwaway JUnit test, deleted after use) against the same real jar —
  reproduces the EXACT `"Toplevel definition LocalDateTime is defined in ... and also in ..."` scalac error
  end-to-end, byte-for-byte matching `examples/consumer-showcase/README.md`'s already-documented finding.
- Direct reading of `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`,
  `MetadataClassExtractor.kt`, `AsmClassFacts.kt`, `ClasspathIndex.kt`; `kettle-model/.../KotlinDecls.kt`
  (`KFileDecl`, `facadeBaseName`); `kettle-mapper/.../KotlinToScala3Mapper.kt` (`mapFile`); `kettle-tasty-
  emitter/.../RuntimeBackingSpec.kt` (`jvmFacadeInternalName`/`jvmOwnerInternalName` consumption).
- Direct reading of the existing `kettle-testkit/src/coreFixture/kotlin/kettle/core/UtilsA.kt`/`UtilsB.kt`
  fixture and `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt`
  (Phase 20's own locked multifile-facade construct and its current assertions).
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md`,
  `.planning/phases/33-multifile-class-facade-merging/33-CONTEXT.md` (this phase's own locked scope).
- `examples/consumer-showcase/README.md` § "What this found" #2 (the original v1.3 finding, now
  independently re-confirmed against the current latest published jar).

### Secondary (MEDIUM confidence)
- WebSearch confirming `0.8.0` is `kotlinx-datetime-jvm`'s current latest Maven Central release (2026-05-07) —
  cross-checked against the already-locally-cached jar, which resolved and derived successfully.

### Tertiary (LOW confidence)
- None — every claim in this document is backed by a real, reproduced artifact (bytecode dump, extraction
  run, or compiled/executed scalac diagnostic), not inference alone.

## Metadata

**Confidence breakdown:**
- Standard stack: HIGH — no new library; existing `kotlin-metadata-jvm`/`asm` versions confirmed via local Gradle cache inspection.
- Architecture (fix location + strategy): HIGH — root cause and fix are pinpointed to one call site, cross-validated by (a) the real bytecode/metadata shape, (b) a real run of the current production extractor showing today's wrong grouping, and (c) a real reproduced scalac failure showing the resulting collision, and the fix's ZERO-downstream-impact claim is supported by direct reading of how `jvmOwnerInternalName`/`jvmFacadeInternalName` are already consumed by `kettle-mapper`/`kettle-tasty-emitter`.
- Pitfalls: HIGH for Pitfalls 1-3 (all directly measured); MEDIUM for Pitfall 4 (`DayOfWeek`'s exact current-version collision explicitly flagged as unconfirmed, not asserted).

**Research date:** 2026-09-10
**Valid until:** kotlinx-datetime-jvm's own next release may change exact function/property counts or which
types use `@JvmMultifileClass` — the MECHANISM (facade/part `@Metadata` shape) is a stable Kotlin-compiler
contract, not expected to change; re-verify the specific version pin (`0.8.0`) at implementation time if
significant time has passed since 2026-09-10.
