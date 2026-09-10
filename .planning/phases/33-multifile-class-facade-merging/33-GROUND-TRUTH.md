# Phase 33 Ground Truth — Kotlin JVM Multi-File-Class Shape

**Measured:** 2026-09-10, against the real, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0`
jar, resolved from Maven Central via `kotlinxDatetimeProbe`
(`kettle-testkit/build.gradle.kts`, 33-01 Task 1) at:

```
/Users/bartlomiejkozak/.gradle/caches/modules-2/files-2.1/org.jetbrains.kotlinx/kotlinx-datetime-jvm/0.8.0/316346a7d44778581ff91154f72dfa576bce4ee2/kotlinx-datetime-jvm-0.8.0.jar
```

(437 `.class` entries total, per `evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt` line 3).

**Scala matrix leg:** 3.8.4 (this project's default leg — this measurement invokes no `scalac`, so the LTS
leg is not independently re-run here; nothing in `MultiFileClassGroundTruthTest` is Scala-version-sensitive).

**Git commit the measurement ran at:** `4518e37` (`git rev-parse HEAD`, taken immediately after 33-01 Task 2's
commit).

**This document carries NO requirement ID.** MULTIFILE-01/MULTIFILE-02 are ticked exclusively by 33-06
(this plan's frontmatter constraint, mirroring Phases 30-32's own "multi-plan-requirements bookkeeping
discipline").

---

## SC1 statement

ROADMAP Phase 33 SC1, quoted verbatim:

> 1. A written ground-truth analysis of the real multi-file-class bytecode/metadata shape (how
>    `@JvmMultifileClass`/`@JvmName` actually appear in compiled `.class` files + `@Metadata`, measured via a
>    real ASM/metadata dump against kotlinx-datetime-jvm) precedes any extraction-front-end code change —
>    mirrors this project's "ground-truth plan before implementation" convention.

**This document discharges SC1.** It precedes any `kettle-metadata-frontend/src/main` change. Proof:

```
$ git log --oneline -1 -- kettle-metadata-frontend/src/main
824dc68 feat(24-06): value-class top-level-fun slice + APPLIEDtpt/162 refusal, both legs
```

824dc68 is a Phase 24 commit — no commit touching `kettle-metadata-frontend/src/main` has landed since, and
none lands in this plan:

```
$ git diff --name-only -- '*/src/main/*'
(empty)
```

Zero `src/main` files changed anywhere in the repository by this plan (33-01), confirming the ordering
guarantee this criterion demands: the ground truth exists and is committed BEFORE 33-04 (the plan authorized
to touch `kettle-metadata-frontend/src/main`) makes a single edit.

---

## The mechanism

`@file:JvmMultifileClass` + `@file:JvmName("X")`, applied to two-or-more Kotlin source files, compiles to:

- ONE **facade** classfile (`@Metadata(k=4)`, `KotlinClassMetadata.MultiFileClassFacade`), holding no
  declarations of its own — every one of its methods is a pure `invokestatic` forwarder onto a part.
- ONE **part** classfile per contributing source file (`@Metadata(k=5)`,
  `KotlinClassMetadata.MultiFileClassPart`), each carrying that file's own top-level functions/properties and
  an `xs` field (`KotlinClassMetadata.MultiFileClassPart.facadeClassName`) naming the ONE shared facade.

The four kind values, MEASURED (not assumed) against the real jar's raw `@Metadata` `k` field
(`evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt`, "RAW PER-CLASS @Metadata" section):

| `k` | Meaning | Real example from the dump |
|---|---|---|
| 1 | ordinary class | `kotlinx/datetime/LocalDateTime \| k=1 \| ... \| SourceFile=LocalDateTimeJvm.kt \| decoded=Class` |
| 2 | ordinary file facade | `kotlinx/datetime/LocalDateKt \| k=2 \| ... \| SourceFile=LocalDate.kt \| decoded=FileFacade` |
| 4 | multi-file-class FACADE | `kotlinx/datetime/LocalDateTimeKt \| k=4 \| xi=48 \| xs=- \| SourceFile=- \| decoded=MultiFileClassFacade` |
| 5 | multi-file-class PART | `kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt \| k=5 \| xi=48 \| xs=kotlinx/datetime/LocalDateTimeKt \| SourceFile=LocalDateTime.kt \| decoded=MultiFileClassPart` |

(Every row above quoted verbatim from `evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt`.)

---

## Shape A — a genuine multifile merge (the bug's population)

Measured `LocalDateTime` block, quoted verbatim from
`evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt`:

```
kotlinx/datetime/LocalDateTimeKt | k=4 | xi=48 | xs=- | SourceFile=- | decoded=MultiFileClassFacade
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt | k=5 | xi=48 | xs=kotlinx/datetime/LocalDateTimeKt | SourceFile=LocalDateTimeJvm.kt | decoded=MultiFileClassPart
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt | k=5 | xi=48 | xs=kotlinx/datetime/LocalDateTimeKt | SourceFile=LocalDateTime.kt | decoded=MultiFileClassPart
kotlinx/datetime/LocalDateTime | k=1 | xi=48 | xs=- | SourceFile=LocalDateTimeJvm.kt | decoded=Class
```

The full measured list of `k=4` facades in the jar with their part counts (`## k=4 FACADES` section):

```
kotlinx/datetime/ClockKt | parts=[kotlinx/datetime/ClockKt__ClockKt] | partCount=1
kotlinx/datetime/DayOfWeekKt | parts=[kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt, kotlinx/datetime/DayOfWeekKt__DayOfWeekKt] | partCount=2
kotlinx/datetime/InstantJvmKt | parts=[kotlinx/datetime/InstantJvmKt__InstantKt] | partCount=1
kotlinx/datetime/InstantKt | parts=[kotlinx/datetime/InstantKt__InstantKt] | partCount=1
kotlinx/datetime/LocalDateTimeKt | parts=[kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt, kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt] | partCount=2
kotlinx/datetime/LocalTimeKt | parts=[kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt, kotlinx/datetime/LocalTimeKt__LocalTimeKt] | partCount=2
kotlinx/datetime/MonthKt | parts=[kotlinx/datetime/MonthKt__MonthJvmKt, kotlinx/datetime/MonthKt__MonthKt] | partCount=2
kotlinx/datetime/TimeZoneKt | parts=[kotlinx/datetime/TimeZoneKt__TimeZoneJvmKt, kotlinx/datetime/TimeZoneKt__TimeZoneKt] | partCount=2
```

> CORRECTION: 33-RESEARCH.md's "Architecture Patterns" section listed `DayOfWeek`, `LocalDateTime`, and
> "also `LocalTime`, `Month`, `TimeZone`, `Clock`, `Instant`" as confirmed real multi-part
> `@JvmMultifileClass` merges via "the real `__`-separated classfile naming Kotlin's own compiler uses for
> multifile parts". MEASURED against the real 0.8.0 jar: `ClockKt`, `InstantJvmKt` and `InstantKt` ARE `k=4`
> facades with the real `__`-separated part-naming convention, but each carries only **ONE** part in this
> version (`ClockKt__ClockKt`, `InstantJvmKt__InstantKt`, `InstantKt__InstantKt` respectively) — not the
> two-part common/JVM-specific merge shape `LocalDateTime`/`DayOfWeek`/`LocalTime`/`Month`/`TimeZone`
> exhibit. A one-part `MultiFileClassFacade` is still architecturally Shape A (MULTIFILE-01's fix path
> handles it identically — grouping a single part by its own `facadeClassName` is a no-op merge), but it does
> NOT independently exercise the SAME-FACADE name-collision symptom SC2/SC3 target, since there is only one
> part to collide with. This does not change the fix (which applies uniformly to every `MultiFileClassPart`
> regardless of how many parts share one facade) but narrows the CONFIRMED two-part, real, colliding-name
> population to `DayOfWeekKt`, `LocalDateTimeKt`, `LocalTimeKt`, `MonthKt`, `TimeZoneKt` — five facades, not
> seven.

The `PARTS SHARING ONE FACADE BUT DIFFERING IN SourceFile` set (quoted verbatim):

```
kotlinx/datetime/DayOfWeekKt: [kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt(DayOfWeekJvm.kt), kotlinx/datetime/DayOfWeekKt__DayOfWeekKt(DayOfWeek.kt)]
kotlinx/datetime/LocalDateTimeKt: [kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt(LocalDateTimeJvm.kt), kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt(LocalDateTime.kt)]
kotlinx/datetime/LocalTimeKt: [kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt(LocalTimeJvm.kt), kotlinx/datetime/LocalTimeKt__LocalTimeKt(LocalTime.kt)]
kotlinx/datetime/MonthKt: [kotlinx/datetime/MonthKt__MonthJvmKt(MonthJvm.kt), kotlinx/datetime/MonthKt__MonthKt(Month.kt)]
kotlinx/datetime/TimeZoneKt: [kotlinx/datetime/TimeZoneKt__TimeZoneJvmKt(TimeZoneJvm.kt), kotlinx/datetime/TimeZoneKt__TimeZoneKt(TimeZone.kt)]
```

This is exactly the population Kettle's current `SourceFile`-keyed grouping (§ "What Kettle does today"
below) splits into two independent `KFileDecl`s per facade.

Facade forwarding (Method 3, `evidence/33-01-facade-forwarding-scala-3.8.4.txt`, first four lines quoted):

```
facade=kotlinx/datetime/LocalDateTimeKt | d1 parts=[kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt, kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt]

parseOrNull(Lkotlinx/datetime/LocalDateTime$Companion;Ljava/lang/CharSequence;Lkotlinx/datetime/format/DateTimeFormat;)Lkotlinx/datetime/LocalDateTime; -> INVOKESTATIC kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt.parseOrNull(Lkotlinx/datetime/LocalDateTime$Companion;Ljava/lang/CharSequence;Lkotlinx/datetime/format/DateTimeFormat;)Lkotlinx/datetime/LocalDateTime;
...
LocalDateTime(IIIIIII)Lkotlinx/datetime/LocalDateTime; -> INVOKESTATIC kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt.LocalDateTime(IIIIIII)Lkotlinx/datetime/LocalDateTime;
```

Every facade method forwards, via a bare `INVOKESTATIC`, to exactly one of its own `d1` parts — this is what
makes `jvmOwnerInternalName = <facade>` (not `<part>`) the correct runtime-backing target for every member
of every part, and is why `kettle-tasty-emitter` needs no change (33-RESEARCH.md § "Don't Hand-Roll" row 2).

---

## Shape B — LocalDate is NOT this bug

Measured `LocalDate` facts, quoted verbatim from `evidence/33-01-localdate-shape-b-scala-3.8.4.txt`:

```
kotlinx/datetime/LocalDateKt | k=2 | xs=- | SourceFile=LocalDate.kt | decoded=FileFacade | visibleAnnotations=[Lkotlin/Metadata;]
kotlinx/datetime/LocalDateJvmKt | k=2 | xs=- | SourceFile=LocalDate.kt | decoded=FileFacade | visibleAnnotations=[Lkotlin/Metadata;]
kotlinx/datetime/LocalDate | k=1 | xs=- | SourceFile=LocalDate.kt | decoded=Class | visibleAnnotations=[Lkotlinx/serialization/Serializable;, Lkotlin/Metadata;]

LocalDateKt.SourceFile == LocalDateJvmKt.SourceFile: true (LocalDate.kt vs LocalDate.kt)
```

Both `LocalDateKt` and `LocalDateJvmKt` decode as `KotlinClassMetadata.FileFacade` (`k=2`), NEITHER carries
an `xs` (that field exists only on `k=5` `MultiFileClassPart`), and they happen to share the identical
`SourceFile` string `"LocalDate.kt"` — which is why Kettle's CURRENT `SourceFile`-keyed grouping already,
coincidentally, merges them into one `KFileDecl` today, with no error. `LocalDate.class` itself additionally
carries a real `@kotlinx/serialization/Serializable` annotation, irrelevant to this phase.

**33-04 must scope its fix to the `MultiFileClassPart` branch ONLY, leaving the `FileFacade` branch's
`SourceFile`-keyed grouping completely untouched** (33-RESEARCH.md Pitfall 3). `LocalDate` is not broken
today and must not be "fixed" — doing so would be a broader, unprincipled rule ("any two file facades
sharing a package should merge") than what real Kotlin's compiler actually does.

---

## Where the classfile-level annotations are (and are not)

Full measured `## CLASSFILE-LEVEL ANNOTATIONS` section from
`evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt` (all sixteen `k=4`/`k=5` classfiles in the
jar — every one of the eight facades plus their twelve parts):

```
kotlinx/datetime/ClockKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/DayOfWeekKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/InstantJvmKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/InstantKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/LocalDateTimeKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/LocalTimeKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/MonthKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/TimeZoneKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/ClockKt__ClockKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/DayOfWeekKt__DayOfWeekKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/InstantJvmKt__InstantKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/InstantKt__InstantKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/LocalTimeKt__LocalTimeKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/MonthKt__MonthJvmKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/MonthKt__MonthKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/TimeZoneKt__TimeZoneJvmKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
kotlinx/datetime/TimeZoneKt__TimeZoneKt: visibleAnnotations=[Lkotlin/Metadata;]
  kotlin/jvm/JvmMultifileClass present: no
  kotlin/jvm/JvmName present: no
```

**Conclusion the measurement supports:** `@Metadata`'s `k`/`xs`/`d1` fields are the SOLE necessary signal —
every one of the sixteen `k=4`/`k=5` classfiles measured carries `visibleAnnotations=[Lkotlin/Metadata;]` and
NOTHING else; no classfile-level `kotlin/jvm/JvmMultifileClass` (nor `kotlin/jvm/JvmName`) annotation exists
anywhere in this set. No classfile-level-annotation read is needed for MULTIFILE-01's fix.

> CORRECTION: 33-RESEARCH.md predicted a real `kotlin.jvm.JvmName` annotation specifically on
> `LocalDateJvmKt` (Shape B, a `k=2` FileFacade, not part of the `k=4`/`k=5` set this section measures).
> MEASURED (Shape B section above, `evidence/33-01-localdate-shape-b-scala-3.8.4.txt`): `LocalDateJvmKt`'s
> own `visibleAnnotations` is `[Lkotlin/Metadata;]` only — no `kotlin/jvm/JvmName` classfile-level annotation
> is present on it either. Kotlin's `@file:JvmName` renames the FACADE class itself at compile time (the
> classfile is literally named `LocalDateJvmKt.class`); it does not ALSO leave a runtime-visible
> `@kotlin.jvm.JvmName` marker on that renamed class. This correction does not change the fix (Shape B is
> out of scope regardless) but corrects the research document's specific annotation-presence claim.

---

## What Kettle does today (pre-fix), measured

`SPLIT GROUPS` (real jar), quoted verbatim from `evidence/33-01-prefix-grouping-scala-3.8.4.txt`:

```
kotlinx/datetime/DayOfWeekKt -> [DayOfWeek.kt, DayOfWeekJvm.kt]
kotlinx/datetime/LocalDateTimeKt -> [LocalDateTime.kt, LocalDateTimeJvm.kt]
kotlinx/datetime/LocalTimeKt -> [LocalTime.kt, LocalTimeJvm.kt]
kotlinx/datetime/MonthKt -> [Month.kt, MonthJvm.kt]
kotlinx/datetime/TimeZoneKt -> [TimeZone.kt, TimeZoneJvm.kt]
```

`MEMBER-NAME COLLISIONS ACROSS SPLIT GROUPS` (real jar), quoted verbatim:

```
kotlinx/datetime/DayOfWeekKt:
  DayOfWeek declared by: [DayOfWeek.kt, DayOfWeekJvm.kt]
kotlinx/datetime/LocalDateTimeKt:
  LocalDateTime declared by: [LocalDateTime.kt, LocalDateTime.kt, LocalDateTimeJvm.kt]
kotlinx/datetime/LocalTimeKt:
  atDate declared by: [LocalTime.kt, LocalTime.kt, LocalTime.kt, LocalTime.kt, LocalTime.kt, LocalTimeJvm.kt, LocalTimeJvm.kt]
kotlinx/datetime/MonthKt:
  Month declared by: [Month.kt, MonthJvm.kt]
```

And the Phase-20 `Utils` fixture's own `SPLIT GROUPS`:

```
kettle/core/Utils -> [UtilsA.kt, UtilsB.kt]
```

(`UtilsA.kt`/`UtilsB.kt` declare disjoint names, `alpha`/`alphaTag` vs `beta`/`betaTag`, so this fixture's
own `MEMBER-NAME COLLISIONS` section is `(none)` — it exercises the SPLIT, not the name-collision symptom;
SC2's synthetic fixture (33-02) still needs a genuinely colliding pair.)

The offending source, `kettle-metadata-frontend/src/main/kotlin/dev/kettle/metadata/MetadataModuleExtractor.kt`
(current `master`, unchanged by this plan), the `MultiFileClassPart` branch:

```kotlin
                is KotlinClassMetadata.MultiFileClassPart -> {
                    val fileName = AsmClassFacts.sourceFileOf(classFile.node)
                    if (fileName.isEmpty()) {
                        diagnostics.skip(internalName, "no SourceFile attribute -- cannot group into a KFileDecl", KSourceLocation.UNKNOWN)
                        continue
                    }
                    val location = KSourceLocation(fileName, 0)
                    val facadeInternalName = metadata.facadeClassName
                    // ONE KFileDecl per part -- parts are NEVER merged with each other, each keeping its OWN
                    // SourceFile-derived fileName; only the FACADE's internal name (never the part's own),
                    // is recorded as jvmFacadeInternalName / every member's jvmOwnerInternalName (Audit 1's
                    // facade-vs-part distinction).
                    val group = groupFor(packageNameOf(internalName), fileName)
                    group.facadeInternalName = facadeInternalName
```

The single root cause: `metadata.facadeClassName` is decoded into `facadeInternalName` — a value this
front-end ALREADY reads correctly, and even records onto `group.facadeInternalName` for the resulting
`KFileDecl`'s `jvmFacadeInternalName` — but the grouping map KEY passed to `groupFor(...)` is
`fileName` (the part's OWN `SourceFile`-derived name), never `facadeInternalName`. Two parts sharing one
facade therefore always land in two different `FileGroup`s, each becoming its own `KFileDecl`, each
independently becoming its own Scala `$package` facade object downstream — exactly the split measured above.

---

## Per-part member inventory (input to 33-03)

Full measured `## PER-PART TOP-LEVEL MEMBERS` section,
`evidence/33-01-kotlinx-datetime-metadata-shape-scala-3.8.4.txt` (all twelve real `k=5` parts in the jar):

```
kotlinx/datetime/ClockKt__ClockKt (xs=kotlinx/datetime/ClockKt):
  functions=[todayIn, asTimeSource, asClock, todayAt]
  properties=[]
kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt (xs=kotlinx/datetime/DayOfWeekKt):
  functions=[DayOfWeek]
  properties=[isoDayNumber]
kotlinx/datetime/DayOfWeekKt__DayOfWeekKt (xs=kotlinx/datetime/DayOfWeekKt):
  functions=[DayOfWeek]
  properties=[isoDayNumber]
kotlinx/datetime/InstantJvmKt__InstantKt (xs=kotlinx/datetime/InstantJvmKt):
  functions=[minusJvm, periodUntilJvm, plusJvm, plusJvm, plusJvm, plusJvm, plusJvm, untilJvm]
  properties=[]
kotlinx/datetime/InstantKt__InstantKt (xs=kotlinx/datetime/InstantKt):
  functions=[parse, plus, minus, periodUntil, until, until, daysUntil, monthsUntil, yearsUntil, minus, plus, minus, plus, minus, plus, minus, plus, minus, plus, minus, minus, minus, format, parseOrNull, toLocalDateTimeFailing, toLocalDateTimeFailing, check, plus, plus]
  properties=[DISTANT_PAST_SECONDS, DISTANT_FUTURE_SECONDS]
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeJvmKt (xs=kotlinx/datetime/LocalDateTimeKt):
  functions=[parseOrNull, LocalDateTime]
  properties=[]
kotlinx/datetime/LocalDateTimeKt__LocalDateTimeKt (xs=kotlinx/datetime/LocalDateTimeKt):
  functions=[LocalDateTime, LocalDateTime, format, toLocalDateTime, getIsoDateTimeFormat]
  properties=[]
kotlinx/datetime/LocalTimeKt__LocalTimeJvmKt (xs=kotlinx/datetime/LocalTimeKt):
  functions=[parseOrNull, atDate, atDate]
  properties=[]
kotlinx/datetime/LocalTimeKt__LocalTimeKt (xs=kotlinx/datetime/LocalTimeKt):
  functions=[format, toLocalTime, atDate, atDate, atDate, atDate, atDate, getIsoTimeFormat]
  properties=[]
kotlinx/datetime/MonthKt__MonthJvmKt (xs=kotlinx/datetime/MonthKt):
  functions=[Month]
  properties=[number]
kotlinx/datetime/MonthKt__MonthKt (xs=kotlinx/datetime/MonthKt):
  functions=[Month]
  properties=[number]
kotlinx/datetime/TimeZoneKt__TimeZoneJvmKt (xs=kotlinx/datetime/TimeZoneKt):
  functions=[offsetAt, toLocalDateTime, toLocalDateTime, toInstant, toInstant, atStartOfDayIn, localDateTimeToInstant]
  properties=[isFixedOffset]
kotlinx/datetime/TimeZoneKt__TimeZoneKt (xs=kotlinx/datetime/TimeZoneKt):
  functions=[offsetIn]
  properties=[]
```

**For `LocalDateTime` (input to 33-03's ROADMAP SC3 member choice):** the common part
(`LocalDateTimeKt__LocalDateTimeKt`) declares `format`/`toLocalDateTime`/`getIsoDateTimeFormat`/two
`LocalDateTime` overloads; the JVM part (`LocalDateTimeKt__LocalDateTimeJvmKt`) declares `parseOrNull` and
one more `LocalDateTime` overload. 33-03 should exercise one member from each half whose signature is
distinct enough not to require the collision itself — e.g. `toLocalDateTime` (common) alongside `parseOrNull`
(JVM), or the top-level `LocalDateTime(...)` factory itself (present on BOTH halves — the exact collision
33-RESEARCH.md's Pitfall 1 reproduced end-to-end).

**For `DayOfWeek`:** BOTH parts declare a function literally named `DayOfWeek` (the top-level factory) AND a
property literally named `isoDayNumber` — see "Open questions carried forward" below for what this measured
duplication means for Open Question 2.

---

## Chosen merge key, and the alternatives rejected

**Decision:** group `MultiFileClassPart` entries by `metadata.facadeClassName` (the SAME value this
front-end already decodes into `facadeInternalName`), with the group's synthetic `KFileDecl.fileName`
derived as `facadeInternalName.substringAfterLast('/') + ".kt"` (e.g. `"LocalDateTimeKt.kt"` for the
`LocalDateTimeKt` facade) — the facade's own raw simple name, no `"Kt"`-suffix-stripping attempted. Each
part's OWN real `fileName` (its ASM `SourceFile`) is still threaded into `KSourceLocation` for per-member
diagnostics location quality; only the `groupFor(...)` MAP KEY changes.

**Rejected alternative (a): a post-hoc merge pass after `KFileDecl` construction.** Build one `KFileDecl`
per part as today, then fold parts sharing a `jvmFacadeInternalName` together in a second step. Rejected:
strictly more code and state, and introduces a new "which `KFileDecl` wins for location/order" invariant to
prove, for zero benefit — the merge key (`facadeClassName`) is already available at construction time, so
changing the grouping key at that point IS the merge; no second pass is needed.

**Rejected alternative (b): a `<Facade>__<Part>` classfile-name heuristic, or `"Kt"`-suffix stripping.**
Rejected: the `Facade__Part` naming convention (measured throughout this document, e.g.
`LocalDateTimeKt__LocalDateTimeJvmKt`) is real kotlinc output but is NOT a documented, stable contract — an
explicit `@file:JvmName` can rename either half of the pair arbitrarily, breaking any heuristic keyed off the
literal classfile name. `facadeClassName` (the `xs` `@Metadata` field) is the authoritative, already-decoded,
already-partially-consumed signal — this directly answers 33-CONTEXT.md's own investigation point 3.

---

## Known, expected downstream test edits

Three pre-existing test files' assertions will be legitimately invalidated by 33-04's fix — pre-identified
here, by file and line, as EXPECTED edits scheduled in 33-04, not scope creep discovered mid-implementation:

**1. `kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/MetadataModuleExtractionTest.kt:26`**
(the 5-file-set assertion):
```kotlin
assertEquals(setOf("Shapes.kt", "Variance.kt", "Registry.kt", "UtilsA.kt", "UtilsB.kt"), result.module.files.map { it.fileName }.toSet())
```
Post-fix, `UtilsA.kt` and `UtilsB.kt` merge into ONE `KFileDecl` (synthetic `fileName` derived from the
shared facade, e.g. `"Utils.kt"`), so this set shrinks to 4 entries.

**2. The same file, `MetadataModuleExtractionTest.kt:53`** (the
`` `UtilsA kt carries alpha, alphaTag, and the FACADE jvmOwnerInternalName on both members` `` method), which
currently asserts, in part:
```kotlin
val utilsA = result.module.files.single { it.fileName == "UtilsA.kt" }
...
val utilsB = result.module.files.single { it.fileName == "UtilsB.kt" }
```
Post-fix, neither `"UtilsA.kt"` nor `"UtilsB.kt"` exists as a `KFileDecl.fileName` any more — both
`.single { it.fileName == ... }` lookups must be rewritten against the merged file's new synthetic name,
still asserting `alpha`/`alphaTag`/`beta`/`betaTag` and `jvmFacadeInternalName == "kettle/core/Utils"` all
live on the ONE merged `KFileDecl`.

**3. `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/DifferentialEquivalenceTest.kt:102-103`**
(inside the "5. multifile facade" comment block):
```kotlin
assertFilesEqual("UtilsA.kt")
assertFilesEqual("UtilsB.kt")
```
The IR oracle side (`kettle-compiler-plugin`'s own `IrModuleExtractor`) still groups per real source file —
only the METADATA path's grouping changes in this phase. Post-fix, the metadata path's `KModule` will have
no `"UtilsA.kt"`/`"UtilsB.kt"` file to compare — this differential-equivalence test's own comparison strategy
for the multifile-facade case needs rethinking in 33-04 (likely a facade-level comparison of the merged
member set, not a per-source-file one), not merely a renamed lookup.

**4. `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt:405`**
(the `backedNames` runtime-backing assertion):
```kotlin
backedNames.contains($$"UtilsA$package$.class") && backedNames.contains($$"UtilsB$package$.class"),
```
Post-fix, there is only ONE merged `$package` facade object backed against the shared `kettle/core/Utils`
host (not two) — this assertion must be rewritten to expect a single merged `$package` classfile name
instead of two.

(Four concrete edit sites across three files — the plan's own `<action>` numbered these as "three known
downstream test edits"; `MetadataModuleExtractionTest.kt` contributes two of the four sites within one file.)

State explicitly: these are PRE-IDENTIFIED, EXPECTED edits scheduled in 33-04 — not scope creep discovered
mid-implementation, and not a licence to weaken any OTHER assertion in these files.

---

## Open questions carried forward

**Open Question 2 (33-RESEARCH.md): does `DayOfWeek` reproduce a real `scalac` "Toplevel definition"
collision on kotlinx-datetime-jvm 0.8.0, and on what member?** NOT resolved by this document — a real
`scalac` re-measurement is explicitly **33-03's** job (per the plan's own `<action>` block).

What THIS document's metadata-level measurement shows, honestly, without running `scalac`: `DayOfWeekKt`'s
two parts (`DayOfWeekKt__DayOfWeekJvmKt`, `DayOfWeekKt__DayOfWeekKt`) BOTH declare a function named
`DayOfWeek` (the per-part member inventory above) AND both declare a property named `isoDayNumber` — visible
at the raw `@Metadata` level (Method 1's "COLLIDING SIMPLE NAMES" section: `DayOfWeek declared by:
[kotlinx/datetime/DayOfWeekKt__DayOfWeekJvmKt, kotlinx/datetime/DayOfWeekKt__DayOfWeekKt]`). However, at the
`KFileDecl`-grouping level (Method 4's real pre-fix run), ONLY `DayOfWeek` shows up as a collision —
`isoDayNumber` does not reach the `KFileDecl` at all, because Kettle's own front-end REFUSES it for an
unrelated, pre-existing reason on BOTH parts (confirmed in `evidence/33-01-prefix-grouping-scala-3.8.4.txt`):

```
MetadataDiagnostic(subject=isoDayNumber, reason=extension property (has a receiver type) is not representable here, location=DayOfWeekJvm.kt)
MetadataDiagnostic(subject=isoDayNumber, reason=extension property (has a receiver type) is not representable here, location=DayOfWeek.kt)
```

So: the `DayOfWeek` function-name collision IS present in the real metadata, on the SAME shape as
`LocalDateTime`'s (both parts of one facade declaring an identically-named top-level factory function) — this
makes it PLAUSIBLE that `DayOfWeek` reproduces the identical "Toplevel definition DayOfWeek is defined in ...
and also in ..." `scalac` diagnostic, on the `DayOfWeek` function specifically, independent of the
`isoDayNumber` refusal (a DIFFERENT, pre-existing, v1.5-routed defect — Pitfall 4). Both outcomes remain
possible and must be reported honestly by 33-03, not assumed here: (a) `DayOfWeek` collides on the
`DayOfWeek` function exactly like `LocalDateTime` does, or (b) some other factor (default-parameter bridge
naming, visibility filtering, etc. — not yet measured by a real `scalac` run) prevents the collision from
manifesting even though the metadata-level name duplication exists. 33-03 owns the real `scalac`
re-measurement; either outcome is consistent with 33-04's fix.

---

## Routed forward (not fixed here)

**The `isoDayNumber` extension-property refusal** (`"extension property (has a receiver type) is not
representable here"`, measured on BOTH `DayOfWeekJvm.kt` and `DayOfWeek.kt`) is a genuine, pre-existing,
UNRELATED front-end limitation — not a multi-file-class merge symptom, not part of MULTIFILE-01/02's scope,
and not fixed by this plan or by 33-04's grouping-key change. 33-RESEARCH.md's own Pitfall 4 already named
this exact diagnostic and routed it out of scope; this document reconfirms it by direct measurement and
re-routes it the same way this project's other unrelated-gap findings have been routed (Phase 30's
`Handshake`/`APPLIEDtpt`, Phase 32's `okhttp3.MediaType`/`APPLIEDtpt`, etc.) — to v1.5, by name, not fixed
here.

No other unrelated defect was surfaced by this plan's measurement.
