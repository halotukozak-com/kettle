package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

// The same @Metadata-off-a-classfile reading recipe MultiFileClassGroundTruthTest.kt / MultiFileFacadeFixtureTest.kt
// use -- copied (not imported, file-private in those files too) per this project's own established convention for
// this exact recipe.
private const val METADATA_DESC = "Lkotlin/Metadata;"

private fun classNodeOf(bytes: ByteArray): ClassNode = ClassNode().also {
    ClassReader(bytes).accept(it, ClassReader.SKIP_CODE)
}

private fun ClassNode.metadataAnnotation(): AnnotationNode? = (visibleAnnotations ?: emptyList()).firstOrNull {
    it.desc ==
        METADATA_DESC
}

@Suppress("UNCHECKED_CAST")
private fun <T> AnnotationNode.value(key: String): T? {
    val vs = values ?: return null
    for (i in 0 until vs.size / 2) if (vs[i * 2] == key) return vs[i * 2 + 1] as T?
    return null
}

private fun ClassNode.reconstructMetadataAnnotation(): Metadata? {
    val ann = metadataAnnotation() ?: return null
    return Metadata(
        kind = ann.value<Int>("k"),
        metadataVersion = ann.value<List<Int>>("mv")?.toIntArray(),
        data1 = ann.value<List<String>>("d1")?.toTypedArray(),
        data2 = ann.value<List<String>>("d2")?.toTypedArray(),
        extraString = ann.value<String>("xs"),
        packageName = ann.value<String>("pn"),
        extraInt = ann.value<Int>("xi"),
    )
}

/** One classfile's raw `@Metadata` facts (`k`/`xs`, ASM `SourceFile`) plus its decoded [KotlinClassMetadata]. */
private data class DatetimeClassFacts(
    val internalName: String,
    val sourceFile: String,
    val decoded: KotlinClassMetadata?,
)

/** Every `.class` entry's raw bytes in [jar], keyed by its ZIP entry name. */
private fun classEntriesOf(jar: Path): List<Pair<String, ByteArray>> = ZipFile(jar.toFile()).use { zip ->
    zip.entries().asSequence()
        .filter { !it.isDirectory && it.name.endsWith(".class") }
        .map { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
        .toList()
}

private fun factsOf(entry: Pair<String, ByteArray>): DatetimeClassFacts {
    val node = classNodeOf(entry.second)
    val metadataAnn = node.reconstructMetadataAnnotation()
    val decoded = metadataAnn?.let { runCatching { KotlinClassMetadata.readLenient(it) }.getOrNull() }
    return DatetimeClassFacts(node.name, node.sourceFile ?: "-", decoded)
}

/**
 * Phase 33 / 33-03 (MULTIFILE-02), ROADMAP Phase 33 SC3+SC4 — the REAL-LIBRARY half of this phase's
 * regression bar (the synthetic half is [MultiFileFacadeFixtureTest], 33-02; per 33-CONTEXT.md both are
 * required and neither substitutes for the other). Drives the REAL production [DerivedJarAssembler] over
 * the REAL published, unmodified `org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0` resolved via
 * `kotlinxDatetimeProbe` (33-01, reused verbatim — no second probe configuration, no
 * `kettle-testkit/build.gradle.kts` edit).
 *
 * It deliberately does NOT touch `OkHttpConsumerProofTest.kt`, `Http4kConsumerProofTest.kt` or
 * `RequestBodyConsumerProofTest.kt` — those files are CLOSED regression guards from Phases 30/31/32; their
 * frozen-since-close status is what lets this phase's gate attribute any regression unambiguously
 * (33-CONTEXT.md decides this explicitly: a SIBLING file, kept separate).
 *
 * **EXPECTED STATE UNTIL 33-04 LANDS: methods 3, 4 and 6 are RED (or, for method 4, RED-or-GREEN as
 * measured — see Open Question 2); methods 1, 2 and 5 are GREEN.**
 *
 * Per-method roster:
 * - Method 1 (`the real jar still has the measured multifile facade/part shape`) — anti-vacuity surface
 *   guard, GREEN before AND after 33-04. Re-measures the REAL jar with ASM + `kotlin-metadata-jvm`: the
 *   full `k=4` facade list with parts and `SourceFile`s; `LocalDateTimeKt` is a `MultiFileClassFacade` with
 *   >=2 parts whose `SourceFile`s differ; `LocalDateKt`/`LocalDateJvmKt` are ordinary `FileFacade`s
 *   (Shape B). If the published jar disagrees with `33-GROUND-TRUTH.md`, the JAR WINS — no disagreement was
 *   found (this plan's own fresh measurement matches 33-01's exactly).
 * - Method 2 (`the real jar derives and emits kotlinx/datetime tasty entries`) — derivation health, GREEN
 *   before AND after. Derives the whole jar, asserts `.tasty` entries under `kotlinx/datetime/` exist, and
 *   records the full report including an explicit count of `extension property (has a receiver type)`
 *   refusals (the `isoDayNumber` refusal, PRE-EXISTING and OUT OF SCOPE — 33-RESEARCH.md Pitfall 4 /
 *   `33-GROUND-TRUTH.md` § "Routed forward").
 * - Method 3 (`LocalDateTime compiles and executes, exercising both merged halves`) — RED until 33-04.
 *   Compiles (via `compileAgainst`, never the round-trip-asserting helper) a consumer calling the top-level
 *   `LocalDateTime(...)` factory — present, under the SAME simple name, in BOTH the common part
 *   (`LocalDateTimeKt__LocalDateTimeKt`, the plain 7-int overload) and the JVM-specific part
 *   (`LocalDateTimeKt__LocalDateTimeJvmKt`, the `(Int, java.time.Month, Int, Int, Int, Int, Int)` overload)
 *   — the EXACT collision 33-RESEARCH.md's Pitfall 1 and this plan's own `<interfaces>` block reproduced
 *   end to end. Members and their owning parts taken directly from `33-GROUND-TRUTH.md` § "Per-part member
 *   inventory".
 * - Method 4 (`DayOfWeek — measured collision status on 0.8.0, then compiles and executes`) — RESOLVES
 *   33-RESEARCH.md Open Question 2 by fresh, real measurement (not reused from 33-01): whether
 *   `DayOfWeekKt`'s two parts still both declare a colliding member on the real jar, then compiles/executes
 *   a `DayOfWeek`-using expression, asserting the invariant that holds EITHER WAY.
 * - Method 5 (`LocalDate is not broken today and is not broken by the fix`) — the Shape-B control, GREEN
 *   before AND after. `LocalDate` is a DIFFERENT, already-working mechanism (two ordinary `k=2` `FileFacade`s
 *   that happen to share one `SourceFile`, `"LocalDate.kt"` — 33-GROUND-TRUTH.md § "Shape B") and must not
 *   be conflated with, or regressed by, the `MultiFileClassPart` change (33-RESEARCH.md Pitfall 3). Exercises
 *   one member from each of `LocalDateKt` (common) and `LocalDateJvmKt` (jvm) — the same `LocalDate(...)`
 *   factory-collision shape as method 3, which already works today because Shape B's grouping key
 *   (`SourceFile`) is untouched by 33-04.
 * - Method 6 (`kotlinx-datetime's broader public surface compiles and executes`) — ROADMAP SC4, RED until
 *   33-04. Exercises TWO additional `k=4` types beyond the three named ones: `Month` (factory collision,
 *   same shape as `DayOfWeek`/`LocalDateTime`) and `LocalTime` (the `atDate` collision — MEASURED, 33-01, the
 *   ONLY colliding member `LocalTimeKt`'s two parts share) — both real MULTIFILE-01-relevant collisions,
 *   both real-scalac-compiled and real-JVM-executed. The overall compile is RED pre-fix because of
 *   `Month`/`LocalTime`'s genuine collisions.
 *
 *   **33-04 finding, NOT fixed by this phase, routed to v1.5 (three separate, unrelated defects):** a THIRD
 *   type, `TimeZone` (`TimeZoneKt`, MEASURED 33-01: its two parts declare NO colliding simple name — a real,
 *   library DISJOINT-name split, the same shape as the Phase-20 `Utils` fixture), was originally ALSO
 *   included here to additionally prove that disjoint-name shape merges cleanly via live execution. That
 *   `TimeZoneKt`-specific sub-check was DROPPED: an exhaustive check of every real, externally-callable
 *   member of `TimeZoneKt` (both parts) found each one independently hits one of:
 *   1. **Cross-facade top-level name collision** (the broader class the original `offsetIn`/`offsetAt`
 *      swap-attempt to `toLocalDateTime` revealed) — `offsetAt`/`offsetIn` return `UtcOffset`, tripping a
 *      real scalac "Toplevel definition UtcOffset is defined in ... and also in ..." between
 *      `UtcOffsetKt`/`UtcOffsetJvmKt` (two ordinary `k=2` `FileFacade`s, DIFFERENT `SourceFile`s, both
 *      declaring a top-level `UtcOffset` factory — confirmed already present, verbatim, in 33-03's own
 *      committed pre-fix RED evidence). `toLocalDateTime` (either overload) independently ALSO collides,
 *      between `LocalDateTimeKt`/`TimeZoneKt` this time (two entirely UNRELATED facades that each declare a
 *      real, legitimately-overloaded top-level `toLocalDateTime`). Both are the SAME general class of defect:
 *      ANY two Kotlin files/facades that each independently declare a real public top-level function/val
 *      sharing one simple name collide once Kettle emits each as its own Scala `$package` object — DISTINCT
 *      from MULTIFILE-01 (ONE logical Kotlin declaration the compiler splits into parts sharing an explicit
 *      `@JvmMultifileClass`/`@JvmName`, which this phase's fix correctly groups by `facadeClassName`); this
 *      finding is TWO separate, unrelated Kotlin declarations that merely happen to share a name — real
 *      Kotlin scopes each to its own file with no conflict, but Kettle's one-package-object-per-file model
 *      doesn't replicate that scoping. Likely needs a real cross-file/cross-facade name-uniqueness check or
 *      merge strategy at a different layer than this phase's fix (`kettle-tasty-emitter`, frozen this phase).
 *   2. **Kotlin default-parameter bridge (`$default`/internal `OverloadMarker`) not exposed** —
 *      `toInstant`/`atStartOfDayIn`/`localDateTimeToInstant` are gated behind kotlinx-datetime's own
 *      `@PublishedApi internal OverloadMarker` default-parameter sentinel (confirmed via `javap`: its
 *      instance accessor is module-name-mangled, `getINSTANCE$kotlinx_datetime()`, Kotlin's own ABI marker
 *      for `internal` visibility). Not callable from Scala today: calling with 2 args fails
 *      ("missing argument for parameter youShallNotPass", no `$default`-bridge translation to a Scala default
 *      parameter); calling with the marker supplied explicitly fails on a type mismatch (`Found:
 *      OverloadMarker.type, Required: OverloadMarker` — Kettle derives the raw internal-marked signature
 *      instead of exposing the `$default` bridge or synthesizing a usable form). NOT already tracked in
 *      `.planning/research/unsupported-construct-triage.md` — a genuinely new finding.
 *
 *      **RESOLVED (Phase 39, DEFAULTBRIDGE-01, plans 39-01/39-02):** `KotlinToScala3Mapper`'s
 *      default-overload-synthesis gate (previously `receiverParam == null` only) now also covers a
 *      top-level extension function's own trailing `OverloadMarker`-typed default parameter (relaxed to
 *      `receiverParam == null || jvmOwnerIsStatic`), and `DefaultForwarderRuntimeBacking` gained a
 *      `LOAD_LEADING_PARAM` receiver source to correctly thread the extension receiver through the
 *      synthesized `$default` forwarder. `atStartOfDayIn`/`toInstant` are now callable from Scala via
 *      their reduced-arity form, real derive -> real `-Werror` scalac compile -> real JVM execution
 *      against the real, unmodified `kotlinx-datetime-jvm:0.8.0` jar, without ever constructing
 *      `OverloadMarker` -- see this class's own Method 7 (below) for the hard-asserted proof.
 *      `localDateTimeToInstant` carries the identical, now-fixed mechanism but is not separately
 *      exercised here (39-RESEARCH.md Open Question 3's own cheap-widening suggestion; named explicitly
 *      rather than silently skipped -- the fix is general and Method 7's own two targets already prove
 *      it end to end).
 *   3. `isFixedOffset` is `private` (confirmed via `javap`), not part of the derived public surface at all.
 *
 *   No clean real-execution proof through `TimeZoneKt` specifically is available in this jar version — NOT a
 *   gap in this plan's own evidence: the disjoint-name-merge claim is ALREADY proven via real execution by
 *   the Phase-20 `Utils` fixture (`UtilsA.kt`/`UtilsB.kt`, itself disjoint-name-shaped, not colliding-by-name)
 *   in `CoreSurfaceProofTest`, real derived jar + real scalac + real JVM, 9/9 passing.
 *
 * Every method also records two standing PRESENT/ABSENT marker lines for pre-existing, OUT-OF-PHASE-33-SCOPE
 * defects that must never be mistaken for, or conflated with, this phase's own bug (mirrors
 * `RequestBodyConsumerProofTest`'s `preExistingDefectMarkers` convention): `scala.MatchError: 162`
 * (`APPLIEDtpt`, the A1 generics family, Phases 30-32, routed to v1.5) and `ENCLOSING_CLASS_TYPE_PARAM_BOUND`
 * (Phase 31, routed to v1.5).
 *
 * The real dotc diagnostic this file reproduces against the REAL, unmodified jar for the first time in this
 * project (33-02 only reproduced it synthetically):
 * ```
 *   |Toplevel definition LocalDateTime is defined in
 *   |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
 *   |and also in
 *   |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
 *   |One of these files should be removed from the classpath.
 * ```
 */
class KotlinxDatetimeConsumerProofTest {
    /**
     * The resolved kotlinx-datetime-jvm file list (`kotlinxDatetimeProbe`, 33-01 Task 1): the real
     * `kotlinx-datetime-jvm-0.8.0.jar` plus its real transitive `kotlin-stdlib-*.jar` (and that jar's own
     * transitive `org.jetbrains:annotations`). Read exactly the way `MultiFileClassGroundTruthTest` reads it
     * — no new configuration, no `kettle-testkit/build.gradle.kts` edit.
     */
    private val datetimeFiles: List<Path> =
        (
            System.getProperty("kettle.kotlinxDatetimeJvm.files")
                ?: error(
                    "kettle.kotlinxDatetimeJvm.files is not set -- the test task must inject the resolved file list",
                )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val datetimeJar: Path =
        datetimeFiles.singleOrNull { it.fileName.toString().startsWith("kotlinx-datetime-jvm") }
            ?: error("expected exactly one kotlinx-datetime-jvm-*.jar: $datetimeFiles")

    private val datetimeSiblingJars: List<Path> = datetimeFiles.filterNot { it == datetimeJar }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = datetimeJar,
        classpath = datetimeSiblingJars,
        workRoot = tmp.resolve("dt-work"),
        outJar = tmp.resolve("kotlinx-datetime-jvm-derived.jar"),
    )

    private fun deriveReport(d: DerivedJarAssembler.DerivedJar): String = buildString {
        appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
        appendLine("resolved kettle.kotlinxDatetimeJvm.files:")
        datetimeFiles.forEach { appendLine("  $it") }
        appendLine("derived plainJar: $datetimeJar")
        appendLine(
            "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
        )
        appendLine("frontEndDiagnostics.size = ${d.frontEndDiagnostics.size}")
        appendLine("skipped.size = ${d.skipped.size}")
        appendLine("mapperUnsupported.size = ${d.mapperUnsupported.size}")
    }

    /**
     * The two standing PRESENT/ABSENT markers every method records, for pre-existing, OUT-OF-PHASE-33-SCOPE
     * defects (`RequestBodyConsumerProofTest.preExistingDefectMarkers` precedent). Safe to call with no
     * compiler output at all (methods 1/2 never invoke scalac) — both report ABSENT in that case.
     */
    private fun standingPreExistingMarkers(vararg outputs: String): String {
        val joined = outputs.joinToString("\n")
        val applied162 = joined.contains("scala.MatchError: 162") || joined.contains("APPLIEDtpt")
        val enclosingBound =
            joined.contains("ENCLOSING_CLASS_TYPE_PARAM_BOUND") ||
                (
                    joined.contains("enclosing class", ignoreCase = true) &&
                        joined.contains("type parameter", ignoreCase = true)
                )
        return buildString {
            appendLine(
                "MARKER: scala.MatchError: 162 (APPLIEDtpt, A1 generics family, Phases 30-32) -> " +
                    "${if (applied162) "PRESENT" else "ABSENT"} -- PRE-EXISTING, OUT OF PHASE-33 SCOPE, routed to v1.5",
            )
            appendLine(
                "MARKER: ENCLOSING_CLASS_TYPE_PARAM_BOUND (fun <R : EnclosingClassTypeParam>, Phase 31) -> " +
                    "${if (enclosingBound) "PRESENT" else "ABSENT"} -- PRE-EXISTING, OUT OF PHASE-33 SCOPE, routed to v1.5",
            )
        }
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 1 -- anti-vacuity surface guard. GREEN before AND after 33-04. Re-measures the REAL jar's own
    // @Metadata shape fresh (not reused from 33-01) via ASM + kotlin-metadata-jvm.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar still has the measured multifile facade-and-part shape`() {
        val facts = classEntriesOf(datetimeJar).map(::factsOf)
        val facades = facts.filter { it.decoded is KotlinClassMetadata.MultiFileClassFacade }
        val parts = facts.filter { it.decoded is KotlinClassMetadata.MultiFileClassPart }
        val partsByFacade = parts.groupBy { (it.decoded as KotlinClassMetadata.MultiFileClassPart).facadeClassName }

        val content =
            buildString {
                appendLine("# 33-03 Method 1 -- real kotlinx-datetime-jvm:0.8.0 facade/part shape, fresh measurement")
                appendLine("jar: $datetimeJar")
                appendLine()
                appendLine("## k=4 FACADES (${facades.size})")
                for (f in facades) {
                    val d = f.decoded as KotlinClassMetadata.MultiFileClassFacade
                    appendLine("${f.internalName} | parts=${d.partClassNames} | partCount=${d.partClassNames.size}")
                }
                appendLine()
                appendLine("## FACADE -> PARTS (with each part's SourceFile)")
                for ((facadeName, groupParts) in partsByFacade) {
                    appendLine("$facadeName:")
                    for (p in groupParts) appendLine("  ${p.internalName} | SourceFile=${p.sourceFile}")
                }
                appendLine()
                appendLine(standingPreExistingMarkers())
            }
        MultiFileEvidence.record("33-03-real-surface", content)

        assertTrue(facades.isNotEmpty(), "expected at least one k=4 MultiFileClassFacade in the real jar\n\n$content")

        val ldtFact =
            facts.singleOrNull { it.internalName == "kotlinx/datetime/LocalDateTimeKt" }
                ?: error("expected kotlinx/datetime/LocalDateTimeKt among the measured classes\n\n$content")
        val ldtDecoded = ldtFact.decoded
        assertTrue(
            ldtDecoded is KotlinClassMetadata.MultiFileClassFacade,
            "expected LocalDateTimeKt to decode as MultiFileClassFacade (k=4), observed=$ldtDecoded\n\n$content",
        )
        val ldtParts = partsByFacade["kotlinx/datetime/LocalDateTimeKt"].orEmpty()
        assertTrue(
            ldtParts.size >= 2,
            "expected LocalDateTimeKt to have >=2 parts; observed=${ldtParts.map { it.internalName }}\n\n$content",
        )
        assertTrue(
            ldtParts.map { it.sourceFile }.toSet().size > 1,
            "expected LocalDateTimeKt's parts' SourceFiles to differ; observed=${
                ldtParts.map {
                    it.sourceFile
                }
            }\n\n$content",
        )

        val localDateKt = facts.single { it.internalName == "kotlinx/datetime/LocalDateKt" }
        val localDateJvmKt = facts.single { it.internalName == "kotlinx/datetime/LocalDateJvmKt" }
        assertTrue(
            localDateKt.decoded is KotlinClassMetadata.FileFacade,
            "expected LocalDateKt to decode as an ordinary FileFacade (k=2, Shape B), observed=${localDateKt.decoded}\n\n$content",
        )
        assertTrue(
            localDateJvmKt.decoded is KotlinClassMetadata.FileFacade,
            "expected LocalDateJvmKt to decode as an ordinary FileFacade (k=2, Shape B), observed=${localDateJvmKt.decoded}\n\n$content",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 2 -- derivation health. GREEN before AND after 33-04.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and emits kotlinx datetime tasty entries`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar)
        val datetimeTastyEntries = tastyEntries.keys.filter { it.startsWith("kotlinx/datetime/") }.sorted()
        val extensionPropertyRefusals =
            d.frontEndDiagnostics.filter {
                it.reason.contains("extension property", ignoreCase = true) &&
                    it.reason.contains("receiver type", ignoreCase = true)
            }

        val content =
            buildString {
                appendLine("# 33-03 Method 2 -- derivation health over the real kotlinx-datetime-jvm:0.8.0 jar")
                appendLine(deriveReport(d))
                appendLine("total .tasty entries in the derived jar = ${tastyEntries.size}")
                appendLine("kotlinx/datetime/ .tasty entries (${datetimeTastyEntries.size}):")
                datetimeTastyEntries.forEach { appendLine("  $it") }
                appendLine()
                appendLine("skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine()
                appendLine("mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine()
                appendLine(
                    "extension property (has a receiver type) is not representable here -- refusals " +
                        "(${extensionPropertyRefusals.size}), PRE-EXISTING, OUT OF PHASE-33 SCOPE " +
                        "(the isoDayNumber refusal, 33-RESEARCH.md Pitfall 4 / 33-GROUND-TRUTH.md \"Routed forward\"):",
                )
                extensionPropertyRefusals.forEach { appendLine("  $it") }
                appendLine()
                appendLine(standingPreExistingMarkers())
            }
        MultiFileEvidence.record("33-03-derivation-health", content)

        assertTrue(
            datetimeTastyEntries.isNotEmpty(),
            "expected at least one .tasty entry under kotlinx/datetime/ in the derived jar\n\n$content",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 3 -- RED until 33-04. LocalDateTime's own factory collision, common half + jvm half.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `LocalDateTime compiles and executes, exercising both merged halves`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        // common part (LocalDateTimeKt__LocalDateTimeKt): LocalDateTime(Int,Int,Int,Int,Int,Int,Int)
        // jvm part (LocalDateTimeKt__LocalDateTimeJvmKt): LocalDateTime(Int,java.time.Month,Int,Int,Int,Int,Int)
        // Both real, measured (33-GROUND-TRUTH.md § "Per-part member inventory"; re-confirmed via javap this plan).
        val src =
            """
            package kettle.consumer.datetime

            object LocalDateTimeConsumer {
              def run(): String = {
                val common = kotlinx.datetime.LocalDateTime(2024, 1, 1, 0, 0, 0, 0)
                val jvm = kotlinx.datetime.LocalDateTime(2024, java.time.Month.JANUARY, 1, 0, 0, 0, 0)
                common.toString + "|" + jvm.toString
              }
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("LocalDateTimeConsumer.scala" to src),
            tmp.resolve("out-ldt"),
            listOf(d.jar) + datetimeSiblingJars,
        )
        val toplevelPresent = result.output.contains("Toplevel definition LocalDateTime")

        val content =
            buildString {
                appendLine("# 33-03 Method 3 -- LocalDateTime, real rung-3 round trip")
                appendLine(deriveReport(d))
                appendLine()
                appendLine(
                    "member used from the COMMON part (LocalDateTimeKt__LocalDateTimeKt): LocalDateTime(Int,Int,Int,Int,Int,Int,Int)",
                )
                appendLine(
                    "member used from the JVM part (LocalDateTimeKt__LocalDateTimeJvmKt): LocalDateTime(Int,java.time.Month,Int,Int,Int,Int,Int)",
                )
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "MARKER: \"Toplevel definition LocalDateTime\" -> ${if (toplevelPresent) "PRESENT" else "ABSENT"}",
                )
                appendLine()
                appendLine(standingPreExistingMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            }
        MultiFileEvidence.record("33-03-localdatetime", content)

        assertTrue(
            result.success,
            "expected the LocalDateTime common+jvm consumer to compile -Werror on Scala ${ScalaOracle.scalaVersion}. " +
                "Pre-33-04 this is the required RED with the real dotc \"Toplevel definition LocalDateTime\" " +
                "diagnostic (present=$toplevelPresent).\n\n${result.output}",
        )
        assertEquals(
            "2024-01-01T00:00|2024-01-01T00:00",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
                tmp.resolve("out-ldt"),
                "kettle.consumer.datetime.LocalDateTimeConsumer",
                "run",
            ),
            "expected real JVM execution to return \"2024-01-01T00:00|2024-01-01T00:00\" on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 4 -- RESOLVES 33-RESEARCH.md Open Question 2 by fresh, real measurement.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `DayOfWeek -- measured collision status on 0-8-0, then compiles and executes`(
        @TempDir tmp: Path,
    ) {
        // 1. RECORD FIRST: fresh ASM/@Metadata measurement of DayOfWeekKt's own facade/part shape and its
        // colliding member set -- NOT reused from 33-01, this plan's own independent re-measurement.
        val facts = classEntriesOf(datetimeJar).map(::factsOf)
        val dowFacadeFact = facts.singleOrNull { it.internalName == "kotlinx/datetime/DayOfWeekKt" }
        val dowFacadeDecoded = dowFacadeFact?.decoded
        val dowFacadeIsK4TwoPart =
            dowFacadeDecoded is KotlinClassMetadata.MultiFileClassFacade && dowFacadeDecoded.partClassNames.size == 2
        val dowParts = facts.filter { it.internalName.startsWith("kotlinx/datetime/DayOfWeekKt__") }
        val dowAllMembers =
            dowParts.flatMap { p ->
                val part = p.decoded as KotlinClassMetadata.MultiFileClassPart
                (part.kmPackage.functions.map { it.name } + part.kmPackage.properties.map { it.name }).map {
                    it to
                        p.internalName
                }
            }
        val dowByName = dowAllMembers.groupBy({ it.first }, { it.second })
        val dowCollidingNames = dowByName.filterValues { it.toSet().size > 1 }.keys

        // 2. The compile probe: a real DayOfWeek-using expression, real scalac + real JVM.
        val d = derive(tmp)
        val src =
            """
            package kettle.consumer.datetime

            object DayOfWeekConsumer {
              def run(): String = kotlinx.datetime.DayOfWeek(1).toString
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DayOfWeekConsumer.scala" to src),
            tmp.resolve("out-dow"),
            listOf(d.jar) + datetimeSiblingJars,
        )
        val toplevelPresent = result.output.contains("Toplevel definition") && result.output.contains("DayOfWeek")

        val verdict =
            if ("DayOfWeek" in dowCollidingNames) {
                "COLLIDES on member DayOfWeek (same root cause as LocalDateTime; the same fix covers it)"
            } else {
                "ALREADY CLEAN on 0.8.0 -- SC3's DayOfWeek bullet is satisfied vacuously and is reported as such"
            }

        val content =
            buildString {
                appendLine(
                    "# 33-03 Method 4 -- DayOfWeek, resolving 33-RESEARCH.md Open Question 2 by fresh measurement",
                )
                appendLine("DayOfWeekKt is k=4 with exactly two parts: $dowFacadeIsK4TwoPart")
                appendLine("DayOfWeekKt parts: ${dowParts.map { it.internalName }}")
                appendLine("colliding member simple names (declared by MORE THAN ONE part): $dowCollidingNames")
                appendLine()
                appendLine(deriveReport(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "MARKER: \"Toplevel definition\" naming DayOfWeek -> ${if (toplevelPresent) "PRESENT" else "ABSENT"}",
                )
                appendLine()
                appendLine("OPEN QUESTION 2 VERDICT: $verdict")
                appendLine()
                appendLine(standingPreExistingMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            }
        MultiFileEvidence.record("33-03-dayofweek", content)

        // The invariant that holds EITHER WAY (per this plan's own <action> block): no Toplevel definition
        // diagnostic naming DayOfWeek, and real-JVM execution of a DayOfWeek-using expression returns the
        // exact expected value. If DayOfWeek collides pre-fix, the FIRST assertion fails here (RED, as
        // measured) -- this is the expected, honestly-reported outcome, not a bug in this test.
        assertFalse(
            toplevelPresent,
            "no \"Toplevel definition ... DayOfWeek ...\" diagnostic may be present for this invariant to hold. " +
                "$verdict\n\n${result.output}",
        )
        assertEquals(
            "MONDAY",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
                tmp.resolve("out-dow"),
                "kettle.consumer.datetime.DayOfWeekConsumer",
                "run",
            ),
            "expected real JVM execution to return \"MONDAY\" on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 5 -- the Shape-B control. GREEN before AND after 33-04 (33-RESEARCH.md Pitfall 3's guard).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `LocalDate is not broken today and is not broken by the fix`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        // LocalDateKt (common, k=2 FileFacade): LocalDate(Int,Int,Int)
        // LocalDateJvmKt (jvm, k=2 FileFacade): LocalDate(Int,java.time.Month,Int)
        // Shape B (33-GROUND-TRUTH.md "Shape B") -- NOT part of the MultiFileClassPart mechanism 33-04
        // touches; already merges today because both facades happen to share one SourceFile, "LocalDate.kt".
        val src =
            """
            package kettle.consumer.datetime

            object LocalDateConsumer {
              def run(): String = {
                val common = kotlinx.datetime.LocalDate(2024, 1, 1)
                val jvm = kotlinx.datetime.LocalDate(2024, java.time.Month.JANUARY, 1)
                common.toString + "|" + jvm.toString
              }
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("LocalDateConsumer.scala" to src),
            tmp.resolve("out-ld"),
            listOf(d.jar) + datetimeSiblingJars,
        )

        val content =
            buildString {
                appendLine("# 33-03 Method 5 -- LocalDate Shape-B control, GREEN before AND after 33-04")
                appendLine(deriveReport(d))
                appendLine()
                appendLine("member used from LocalDateKt (common): LocalDate(Int,Int,Int)")
                appendLine("member used from LocalDateJvmKt (jvm): LocalDate(Int,java.time.Month,Int)")
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "33-RESEARCH.md Pitfall 3's guard: LocalDate is a DIFFERENT, already-working mechanism " +
                        "(two ordinary k=2 FileFacades sharing one SourceFile) and must not be conflated " +
                        "with, or regressed by, the MultiFileClassPart change 33-04 makes.",
                )
                appendLine()
                appendLine(standingPreExistingMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            }
        MultiFileEvidence.record("33-03-localdate-control", content)

        assertTrue(
            result.success,
            "expected the LocalDate Shape-B control to compile -Werror GREEN on Scala ${ScalaOracle.scalaVersion} " +
                "BOTH before and after 33-04 -- if this fails, either today's baseline broke (STOP) or 33-04 " +
                "regressed Shape B (STOP).\n\n${result.output}",
        )
        assertEquals(
            "2024-01-01|2024-01-01",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
                tmp.resolve("out-ld"),
                "kettle.consumer.datetime.LocalDateConsumer",
                "run",
            ),
            "expected real JVM execution to return \"2024-01-01|2024-01-01\" on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 6 -- ROADMAP SC4's broader spot-check. RED until 33-04 (Month/LocalTime's own collisions).
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `kotlinx-datetime's broader public surface compiles and executes`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        // Month: MonthKt, k=4, two parts, BOTH declaring Month(Int) -- same factory-collision shape as
        // DayOfWeek/LocalDateTime (measured, 33-01 + this plan's own javap re-check).
        // LocalTime: LocalTimeKt, k=4, two parts, BOTH declaring atDate -- the ONLY colliding member
        // LocalTimeKt's two parts share (measured, 33-01 "COLLIDING SIMPLE NAMES").
        // Both are real MULTIFILE-01-relevant collisions, both real-scalac-compiled and real-JVM-executed --
        // the genuinely required SC4 proof.
        //
        // 33-04 finding (NOT fixed this phase, routed to v1.5): a THIRD, disjoint-name real k=4 facade
        // (TimeZoneKt) was originally ALSO included here, to additionally prove a real-library DISJOINT-name
        // split merges cleanly via live execution (the same shape as the Phase-20 Utils fixture, not just the
        // synthetic MergeA/MergeB collision). That TimeZoneKt-specific live-execution sub-check was DROPPED:
        // an exhaustive check of every real, externally-callable member of TimeZoneKt (both parts) found each
        // one independently hits one of three unrelated, pre-existing, out-of-Phase-33-scope issues --
        // `offsetAt`/`offsetIn`/`localDateTimeToInstant` return or take `UtcOffset` (Finding 1 below);
        // `toLocalDateTime` (both overloads) collides with `LocalDateTimeKt`'s OWN, unrelated, identically-
        // named top-level function (Finding 2 below); `toInstant`/`atStartOfDayIn`/`localDateTimeToInstant`
        // are gated behind kotlinx-datetime's own `@PublishedApi internal OverloadMarker` default-parameter
        // sentinel, which Kettle does not expose a callable Scala form for (Finding 3 below); and
        // `isFixedOffset` is `private` (confirmed via `javap`, not part of the derived public surface at
        // all). No clean real-execution proof through TimeZoneKt specifically is available in this jar
        // version -- NOT a gap in this plan's work or in SC4's evidence: the disjoint-name-merge claim is
        // ALREADY proven via real execution by the Phase-20 `Utils` fixture (`UtilsA.kt`/`UtilsB.kt`, itself
        // disjoint-name-shaped, not colliding-by-name) in `CoreSurfaceProofTest`, real derived jar + real
        // scalac + real JVM, 9/9 passing -- cited here explicitly so the disjoint-name-real-execution bar is
        // not silently weakened.
        val src =
            """
            package kettle.consumer.datetime

            import kotlinx.datetime.toLocalTime
            import kotlinx.datetime.atDate

            object BroaderSurfaceConsumer {
              def run(): String = {
                val month = kotlinx.datetime.Month(1).toString
                val time = "10:15:30".toLocalTime()
                val date = kotlinx.datetime.LocalDate(2024, 1, 1)
                val dt = time.atDate(date)
                month + "|" + dt.toString
              }
            }
            """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BroaderSurfaceConsumer.scala" to src),
            tmp.resolve("out-broad"),
            listOf(d.jar) + datetimeSiblingJars,
        )
        val monthPresent = result.output.contains("Toplevel definition") && result.output.contains("Month")
        val localTimePresent = result.output.contains("Toplevel definition atDate")

        val content =
            buildString {
                appendLine("# 33-03 Method 6 -- ROADMAP SC4 broader spot-check, TWO additional k=4 types")
                appendLine(deriveReport(d))
                appendLine()
                appendLine("chosen types beyond LocalDate/LocalDateTime/DayOfWeek:")
                appendLine("  Month (MonthKt, k=4, 2 parts, COLLIDES on `Month` -- measured)")
                appendLine("  LocalTime (LocalTimeKt, k=4, 2 parts, COLLIDES on `atDate` -- measured)")
                appendLine()
                appendLine(
                    "33-04 finding: TimeZoneKt (k=4, 2 parts, NO colliding simple name) was DROPPED from this " +
                        "live-execution probe -- every real, externally-callable member independently hits one " +
                        "of three unrelated, pre-existing, out-of-Phase-33-scope issues (see 33-04-SUMMARY.md " +
                        "Findings 1-3). The disjoint-name-merge claim is instead proven via real execution by " +
                        "the Phase-20 Utils fixture (CoreSurfaceProofTest, 9/9 passing).",
                )
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "MARKER: \"Toplevel definition\" naming Month -> ${if (monthPresent) "PRESENT" else "ABSENT"}",
                )
                appendLine(
                    "MARKER: \"Toplevel definition atDate\" (LocalTime) -> ${if (localTimePresent) "PRESENT" else "ABSENT"}",
                )
                appendLine()
                appendLine(standingPreExistingMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            }
        MultiFileEvidence.record("33-03-broad-surface", content)

        assertTrue(
            result.success,
            "expected the Month/LocalTime broader-surface consumer to compile -Werror on Scala " +
                "${ScalaOracle.scalaVersion}. Pre-33-04 this is the required RED (Month present=$monthPresent, " +
                "LocalTime present=$localTimePresent).\n\n${result.output}",
        )
        assertEquals(
            "JANUARY|2024-01-01T10:15:30",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
                tmp.resolve("out-broad"),
                "kettle.consumer.datetime.BroaderSurfaceConsumer",
                "run",
            ),
            "expected real JVM execution to return \"JANUARY|2024-01-01T10:15:30\" on Scala " +
                ScalaOracle.scalaVersion,
        )
    }

    // ---------------------------------------------------------------------------------------------------
    // Method 7 -- DEFAULTBRIDGE-01 (Phase 39, plans 39-01/39-02). Closes Finding 2 of Method 6's own KDoc
    // (above): real atStartOfDayIn/toInstant, reduced-arity, no OverloadMarker construction needed. Uses
    // DefaultBridgeEvidence (39-02's own recorder), never MultiFileEvidence -- this method is Phase 39's
    // evidence, not Phase 33's.
    // ---------------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `DEFAULTBRIDGE-01 -- atStartOfDayIn and toInstant callable without constructing OverloadMarker`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        // Real reduced-arity, receiver-only-plus-supplied form -- 39-RESEARCH.md's own javap measurement
        // found NO plain 2-arg JVM method for either target at all pre-fix; only the mask/marker `$default`
        // bridge plans 39-01/39-02 now expose a Scala-callable overload for. localDateTimeToInstant carries
        // the identical, now-fixed mechanism but is not separately exercised here (39-RESEARCH.md Open
        // Question 3's own cheap-widening suggestion, named explicitly rather than silently skipped -- the
        // fix is general and this method's own two targets already prove it end to end).
        val src =
            """
            package kettle.consumer.datetime

            import kotlinx.datetime.atStartOfDayIn
            import kotlinx.datetime.toInstant

            object DefaultBridgeConsumer {
              def zoned(): String = {
                val date = kotlinx.datetime.LocalDate(2024, 1, 1)
                val zone = kotlinx.datetime.TimeZone.of("UTC")
                date.atStartOfDayIn(zone).toString
              }
              def instant(): String = {
                val dt = kotlinx.datetime.LocalDateTime(2024, 1, 1, 12, 0, 0, 0)
                val zone = kotlinx.datetime.TimeZone.of("UTC")
                dt.toInstant(zone).toString
              }
            }
            """.trimIndent()
        val outDir = tmp.resolve("out-defaultbridge")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DefaultBridgeConsumer.scala" to src),
            outDir,
            listOf(d.jar) + datetimeSiblingJars,
        )
        val overloadMarkerPresent = result.output.contains("OverloadMarker")
        val youShallNotPassPresent = result.output.contains("youShallNotPass")

        val zonedOutcome =
            if (result.success) {
                runCatching {
                    ConsumerJarOracle.run(
                        DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
                        outDir,
                        "kettle.consumer.datetime.DefaultBridgeConsumer",
                        "zoned",
                    )
                }
            } else {
                null
            }
        val instantOutcome =
            if (result.success) {
                runCatching {
                    ConsumerJarOracle.run(
                        DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = datetimeSiblingJars),
                        outDir,
                        "kettle.consumer.datetime.DefaultBridgeConsumer",
                        "instant",
                    )
                }
            } else {
                null
            }

        val overloadMarkerSkips = d.skipped.filter { it.contains("OverloadMarker") || it.contains("youShallNotPass") }

        // Record EVERYTHING before any assertion -- a red run must never destroy its own evidence.
        val content =
            buildString {
                appendLine("# 39-03 Method 7 -- DEFAULTBRIDGE-01, real atStartOfDayIn/toInstant reduced-arity proof")
                appendLine(deriveReport(d))
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "MARKER: \"OverloadMarker\" in compiler output -> " +
                        if (overloadMarkerPresent) "PRESENT" else "ABSENT",
                )
                appendLine(
                    "MARKER: \"youShallNotPass\" in compiler output -> " +
                        if (youShallNotPassPresent) "PRESENT" else "ABSENT",
                )
                appendLine()
                appendLine("execution outcome (zoned) = $zonedOutcome")
                appendLine("execution outcome (instant) = $instantOutcome")
                appendLine()
                appendLine(
                    "skipped (${d.skipped.size}):",
                )
                d.skipped.forEach { appendLine("  $it") }
                appendLine()
                appendLine(standingPreExistingMarkers(result.output))
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            }
        DefaultBridgeEvidence.record("39-03-kotlinxdatetime-rung3", content)

        assertTrue(
            result.success,
            "expected the atStartOfDayIn/toInstant reduced-arity consumer to compile -Werror on Scala " +
                "${ScalaOracle.scalaVersion} without constructing OverloadMarker (DEFAULTBRIDGE-01, Phase 39, " +
                "plans 39-01/39-02).\n\n${result.output}",
        )
        assertFalse(
            overloadMarkerPresent,
            "expected no OverloadMarker-shaped diagnostic in the compiler output\n\n${result.output}",
        )
        assertFalse(
            youShallNotPassPresent,
            "expected no youShallNotPass-shaped diagnostic in the compiler output\n\n${result.output}",
        )
        assertEquals(
            "2024-01-01T00:00:00Z",
            zonedOutcome?.getOrThrow(),
            "expected real JVM execution of LocalDate(2024,1,1).atStartOfDayIn(TimeZone.of(\"UTC\")) to return " +
                "2024-01-01T00:00:00Z on Scala ${ScalaOracle.scalaVersion}",
        )
        assertEquals(
            "2024-01-01T12:00:00Z",
            instantOutcome?.getOrThrow(),
            "expected real JVM execution of LocalDateTime(2024,1,1,12,0,0,0).toInstant(TimeZone.of(\"UTC\")) to " +
                "return 2024-01-01T12:00:00Z on Scala ${ScalaOracle.scalaVersion}",
        )

        // Anti-vacuity: the compiled source really references both targets, and no runtime-backing skip
        // mentions the OverloadMarker/youShallNotPass sentinel this method proves is no longer needed.
        assertTrue(src.contains("atStartOfDayIn"), "expected the compiled source to reference atStartOfDayIn")
        assertTrue(src.contains("toInstant"), "expected the compiled source to reference toInstant")
        assertTrue(
            overloadMarkerSkips.isEmpty(),
            "expected zero runtime-backing skip mentioning OverloadMarker/youShallNotPass; full skipped list: ${d.skipped}",
        )
    }
}
