package dev.kettle.testkit.consumer

import dev.kettle.metadata.MetadataExtractionResult
import dev.kettle.metadata.MetadataModuleExtractor
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodInsnNode
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

// The ALREADY-EXISTING @Metadata-off-a-classfile reading recipe, copied (not imported -- the original,
// ContextReceiverTypesMeasurementTest.kt's own file-private helpers, is not importable from another file).
private const val METADATA_DESC = "Lkotlin/Metadata;"

/** Method bodies skipped -- correct for reading `@Metadata` and `visibleAnnotations`, wrong for Method 3's
 * forwarding walk (see [classNodeWithCodeOf]). */
private fun classNodeOf(bytes: ByteArray): ClassNode =
    ClassNode().also { ClassReader(bytes).accept(it, ClassReader.SKIP_CODE) }

/** Full method bodies retained -- Method 3's `INVOKESTATIC` forwarding walk needs real instructions. */
private fun classNodeWithCodeOf(bytes: ByteArray): ClassNode = ClassNode().also { ClassReader(bytes).accept(it, 0) }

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

/** Every `.class` entry's raw bytes in [jar], keyed by its ZIP entry name (e.g. `"kotlinx/datetime/LocalDate.class"`). */
private fun classEntriesOf(jar: Path): List<Pair<String, ByteArray>> = ZipFile(jar.toFile()).use { zip ->
    zip.entries().asSequence()
        .filter { !it.isDirectory && it.name.endsWith(".class") }
        .map { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
        .toList()
}

/** One classfile's raw `@Metadata` facts (`k`/`xi`/`xs`, ASM `SourceFile`) plus its decoded [KotlinClassMetadata]. */
private data class ClassFacts(
    val internalName: String,
    val k: Int?,
    val xi: Int?,
    val xs: String?,
    val sourceFile: String,
    val decoded: KotlinClassMetadata?,
    val node: ClassNode,
)

private fun factsOf(entry: Pair<String, ByteArray>): ClassFacts {
    val node = classNodeOf(entry.second)
    val ann = node.metadataAnnotation()
    val k = ann?.value<Int>("k")
    val xi = ann?.value<Int>("xi")
    val xs = ann?.value<String>("xs")
    val metadataAnn = node.reconstructMetadataAnnotation()
    val decoded = metadataAnn?.let { runCatching { KotlinClassMetadata.readLenient(it) }.getOrNull() }
    return ClassFacts(node.name, k, xi, xs, node.sourceFile ?: "-", decoded, node)
}

/**
 * **PERMANENT, MEASUREMENT ONLY -- carries no requirement ID.** ROADMAP Phase 33 SC1's own re-runnable
 * backing evidence for `33-GROUND-TRUTH.md`: reads only real, unmodified artifacts -- the resolved
 * `kotlinx-datetime-jvm:0.8.0` jar (`kotlinxDatetimeProbe`, 33-01 Task 1) and the plain-kotlinc `coreFixture`
 * jar (Phase 20's own `@JvmMultifileClass` fixture, `UtilsA.kt`/`UtilsB.kt`) -- and never modifies anything.
 *
 * Every method RECORDS its full evidence via [MultiFileEvidence] BEFORE asserting, so a future re-run's raw
 * dump is always committed even if an assertion needs correcting against what the real jar actually says
 * (this project's own "the real jar always wins" discipline, mirroring `ContextReceiverTypesMeasurementTest`
 * and `MetadataVersionGroundTruthTest`'s own style).
 *
 * All four methods are GREEN by design -- this is a measurement test, not a RED-by-design regression guard
 * (that is 33-02's/33-03's job). Method 4's assertions are explicitly named `PRE-FIX PINNED` because they
 * pin TODAY'S (pre-33-04) behaviour so the eventual fix is provable by diff, not because anything here is
 * expected to fail.
 */
class MultiFileClassGroundTruthTest {
    /** The resolved kotlinx-datetime-jvm file list (`kotlinxDatetimeProbe`, 33-01 Task 1): the real
     * `kotlinx-datetime-jvm-0.8.0.jar` plus its real transitive `kotlin-stdlib-*.jar` (and that jar's own
     * transitive `org.jetbrains:annotations`). Read exactly the way `RequestBodyConsumerProofTest` reads
     * `okhttpProbe`. */
    private val datetimeFiles: List<Path> =
        (
            System.getProperty("kettle.kotlinxDatetimeJvm.files")
                ?: error(
                    "kettle.kotlinxDatetimeJvm.files is not set -- see tasks.test in kettle-testkit/build.gradle.kts (33-01 Task 1)",
                )
        ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val datetimeJar: Path =
        datetimeFiles.singleOrNull { it.fileName.toString().startsWith("kotlinx-datetime-jvm") }
            ?: error("expected exactly one kotlinx-datetime-jvm-*.jar: $datetimeFiles")

    private val datetimeSiblingJars: List<Path> = datetimeFiles.filterNot { it == datetimeJar }

    private val coreFixtureJar: Path =
        Path.of(System.getProperty("kettle.coreFixture.jar") ?: error("kettle.coreFixture.jar is not set"))

    // A real, already-on-the-test-classpath stdlib jar -- the same "borrow a real class's own jar" trick
    // CoreSurfaceProofTest/MetadataModuleExtractionTest already use.
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    /**
     * The real jar's full `@Metadata` shape (SC1's core measurement): kinds, `xs`/`d1`, `SourceFile`s,
     * classfile-level annotations, per-part member lists, colliding names.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real kotlinx-datetime-jvm jar's multifile facade-and-part shape, measured`() {
        val entries = classEntriesOf(datetimeJar)
        val facts = entries.map(::factsOf).sortedBy { it.internalName }

        val sb = StringBuilder()
        sb.appendLine("# 33-01 Method 1 -- real kotlinx-datetime-jvm:0.8.0 @Metadata shape, measured")
        sb.appendLine("jar=$datetimeJar")
        sb.appendLine("total .class entries=${entries.size}")
        sb.appendLine()
        sb.appendLine("## RAW PER-CLASS @Metadata")
        for (f in facts) {
            val decodedName = f.decoded?.let { it::class.simpleName } ?: "null"
            sb.appendLine(
                "${f.internalName} | k=${f.k ?: "-"} | xi=${f.xi ?: "-"} | xs=${f.xs ?: "-"} | SourceFile=${f.sourceFile} | decoded=$decodedName",
            )
        }

        val facades = facts.filter { it.decoded is KotlinClassMetadata.MultiFileClassFacade }
        val parts = facts.filter { it.decoded is KotlinClassMetadata.MultiFileClassPart }

        sb.appendLine()
        sb.appendLine("## k=4 FACADES")
        for (f in facades) {
            val d = f.decoded as KotlinClassMetadata.MultiFileClassFacade
            sb.appendLine("${f.internalName} | parts=${d.partClassNames} | partCount=${d.partClassNames.size}")
        }

        sb.appendLine()
        sb.appendLine("## k=5 PARTS")
        for (p in parts) {
            val d = p.decoded as KotlinClassMetadata.MultiFileClassPart
            sb.appendLine("${p.internalName} | xs=${d.facadeClassName} | SourceFile=${p.sourceFile}")
        }

        val partsByFacade = parts.groupBy { (it.decoded as KotlinClassMetadata.MultiFileClassPart).facadeClassName }

        sb.appendLine()
        sb.appendLine("## FACADE -> PARTS (grouped by xs)")
        for ((facadeName, groupParts) in partsByFacade) {
            sb.appendLine("$facadeName:")
            for (p in groupParts) sb.appendLine("  ${p.internalName} | SourceFile=${p.sourceFile}")
        }

        val differing = partsByFacade.filterValues { g -> g.map { it.sourceFile }.toSet().size > 1 }
        sb.appendLine()
        sb.appendLine("## PARTS SHARING ONE FACADE BUT DIFFERING IN SourceFile")
        if (differing.isEmpty()) {
            sb.appendLine("(none)")
        } else {
            for ((facadeName, groupParts) in differing) {
                sb.appendLine("$facadeName: ${groupParts.map { "${it.internalName}(${it.sourceFile})" }}")
            }
        }

        sb.appendLine()
        sb.appendLine("## CLASSFILE-LEVEL ANNOTATIONS")
        for (f in facades + parts) {
            val descs = f.node.visibleAnnotations?.map { it.desc } ?: emptyList()
            val hasMultifile = descs.contains("Lkotlin/jvm/JvmMultifileClass;")
            val hasJvmName = descs.contains("Lkotlin/jvm/JvmName;")
            sb.appendLine("${f.internalName}: visibleAnnotations=$descs")
            sb.appendLine("  kotlin/jvm/JvmMultifileClass present: ${if (hasMultifile) "yes" else "no"}")
            sb.appendLine("  kotlin/jvm/JvmName present: ${if (hasJvmName) "yes" else "no"}")
        }

        sb.appendLine()
        sb.appendLine("## PER-PART TOP-LEVEL MEMBERS")
        for (p in parts) {
            val d = p.decoded as KotlinClassMetadata.MultiFileClassPart
            sb.appendLine("${p.internalName} (xs=${d.facadeClassName}):")
            sb.appendLine("  functions=${d.kmPackage.functions.map { it.name }}")
            sb.appendLine("  properties=${d.kmPackage.properties.map { it.name }}")
        }

        sb.appendLine()
        sb.appendLine("## COLLIDING SIMPLE NAMES")
        var anyCollision = false
        for ((facadeName, groupParts) in partsByFacade) {
            val allNames =
                groupParts.flatMap { p ->
                    val d = p.decoded as KotlinClassMetadata.MultiFileClassPart
                    (d.kmPackage.functions.map { it.name } + d.kmPackage.properties.map { it.name }).map {
                        it to
                            p.internalName
                    }
                }
            val byName = allNames.groupBy({ it.first }, { it.second })
            val colliding = byName.filterValues { owners -> owners.toSet().size > 1 }
            if (colliding.isNotEmpty()) {
                anyCollision = true
                sb.appendLine("$facadeName:")
                for ((name, owners) in colliding) sb.appendLine("  $name declared by: $owners")
            }
        }
        if (!anyCollision) sb.appendLine("(none)")

        val content = sb.toString()
        MultiFileEvidence.record("33-01-kotlinx-datetime-metadata-shape", content)

        assertTrue(facades.isNotEmpty(), "expected at least one k=4 MultiFileClassFacade in the real jar")
        val ldt =
            facades.singleOrNull { it.internalName == "kotlinx/datetime/LocalDateTimeKt" }
                ?: error(
                    "expected kotlinx/datetime/LocalDateTimeKt among the measured facades: ${
                        facades.map {
                            it.internalName
                        }
                    }",
                )
        val ldtDecoded = ldt.decoded as KotlinClassMetadata.MultiFileClassFacade
        val ldtParts = partsByFacade[ldt.internalName]?.map { it.internalName }?.toSet() ?: emptySet()
        assertEquals(
            ldtDecoded.partClassNames.toSet(),
            ldtParts,
            "LocalDateTimeKt's own d1 part list must equal the parts actually observed sharing its xs",
        )
        assertTrue(
            parts.all { (it.decoded as KotlinClassMetadata.MultiFileClassPart).facadeClassName.isNotEmpty() },
            "every k=5 part's xs must be non-empty",
        )
        assertTrue(differing.isNotEmpty(), "expected at least one facade with two parts differing in SourceFile")
    }

    /**
     * `LocalDate`'s two `k=2` `FileFacade`s -- Shape B, NOT the bug, NOT to be "fixed".
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `LocalDate is Shape B -- two ordinary k=2 file facades, NOT a multifile class`() {
        val entries = classEntriesOf(datetimeJar).associateBy { it.first }
        val names =
            listOf(
                "kotlinx/datetime/LocalDateKt.class",
                "kotlinx/datetime/LocalDateJvmKt.class",
                "kotlinx/datetime/LocalDate.class",
            )
        val facts = names.map { n -> factsOf(entries[n] ?: error("no entry $n in $datetimeJar")) }

        val sb = StringBuilder()
        sb.appendLine("# 33-01 Method 2 -- LocalDate Shape B, measured")
        for (f in facts) {
            val decodedName = f.decoded?.let { it::class.simpleName } ?: "null"
            val descs = f.node.visibleAnnotations?.map { it.desc } ?: emptyList()
            sb.appendLine(
                "${f.internalName} | k=${f.k ?: "-"} | xs=${f.xs ?: "-"} | SourceFile=${f.sourceFile} | decoded=$decodedName | visibleAnnotations=$descs",
            )
        }
        val localDateKt = facts.single { it.internalName == "kotlinx/datetime/LocalDateKt" }
        val localDateJvmKt = facts.single { it.internalName == "kotlinx/datetime/LocalDateJvmKt" }
        val sameSourceFile = localDateKt.sourceFile == localDateJvmKt.sourceFile
        sb.appendLine()
        sb.appendLine(
            "LocalDateKt.SourceFile == LocalDateJvmKt.SourceFile: $sameSourceFile (${localDateKt.sourceFile} vs ${localDateJvmKt.sourceFile})",
        )
        sb.appendLine()
        sb.appendLine(
            "Shape B is NOT MULTIFILE-01's bug and must NOT be 'fixed' -- 33-04 changes the MultiFileClassPart " +
                "branch ONLY (33-RESEARCH.md Pitfall 3).",
        )

        val content = sb.toString()
        MultiFileEvidence.record("33-01-localdate-shape-b", content)

        assertTrue(
            localDateKt.decoded is KotlinClassMetadata.FileFacade,
            "expected LocalDateKt to decode as FileFacade (k=2), observed=${localDateKt.decoded}",
        )
        assertTrue(
            localDateJvmKt.decoded is KotlinClassMetadata.FileFacade,
            "expected LocalDateJvmKt to decode as FileFacade (k=2), observed=${localDateJvmKt.decoded}",
        )
        assertTrue(localDateKt.xs == null, "expected LocalDateKt to carry no xs, observed=${localDateKt.xs}")
        assertTrue(localDateJvmKt.xs == null, "expected LocalDateJvmKt to carry no xs, observed=${localDateJvmKt.xs}")
    }

    /**
     * The facade's own methods are pure `invokestatic` forwarders onto its parts -- what makes
     * `jvmOwnerInternalName = <facade>` correct for every member of every part.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the facade's methods are pure invokestatic forwarders onto its parts`() {
        val facadeEntryName = "kotlinx/datetime/LocalDateTimeKt.class"
        val bytes =
            ZipFile(datetimeJar.toFile()).use { zip ->
                val e = zip.getEntry(facadeEntryName) ?: error("no $facadeEntryName in $datetimeJar")
                zip.getInputStream(e).use { it.readBytes() }
            }
        val skipCodeNode = classNodeOf(bytes)
        val metadataAnn = skipCodeNode.reconstructMetadataAnnotation() ?: error("$facadeEntryName carries no @Metadata")
        val decoded = KotlinClassMetadata.readLenient(metadataAnn)
        check(decoded is KotlinClassMetadata.MultiFileClassFacade) {
            "expected $facadeEntryName to decode as MultiFileClassFacade, observed=$decoded"
        }
        val partNames = decoded.partClassNames.toSet()

        val fullNode = classNodeWithCodeOf(bytes)
        val sb = StringBuilder()
        sb.appendLine("# 33-01 Method 3 -- ${skipCodeNode.name} facade method bodies, measured")
        sb.appendLine("facade=${skipCodeNode.name} | d1 parts=$partNames")
        sb.appendLine()
        var forwardsToOwnPart = false
        for (m in fullNode.methods) {
            val invokes = m.instructions.toArray().filterIsInstance<MethodInsnNode>().filter {
                it.opcode ==
                    Opcodes.INVOKESTATIC
            }
            for (insn in invokes) {
                sb.appendLine("${m.name}${m.desc} -> INVOKESTATIC ${insn.owner}.${insn.name}${insn.desc}")
                if (insn.owner in partNames) forwardsToOwnPart = true
            }
        }
        val content = sb.toString()
        MultiFileEvidence.record("33-01-facade-forwarding", content)

        assertTrue(
            forwardsToOwnPart,
            "expected at least one facade method to forward via INVOKESTATIC to one of its own d1 parts: $partNames",
        )
    }

    /**
     * Drives the REAL production `MetadataModuleExtractor` -- the POST-33-04 `KFileDecl` grouping (fixed
     * to group `MultiFileClassPart` entries by `facadeClassName` instead of ASM `SourceFile`), against both
     * the real jar and the Phase-20 `Utils` fixture. `POST-FIX PINNED` names below pin the FIXED behaviour;
     * this test originally pinned the pre-fix (buggy) shape, inverted here once 33-04 landed the fix.
     */
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the CURRENT pre-fix KFileDecl grouping over the real jar and the Phase-20 Utils fixture`() {
        val real = MetadataModuleExtractor.extractFrom(datetimeJar, datetimeSiblingJars)
        val fixture = MetadataModuleExtractor.extractFrom(coreFixtureJar, listOf(kotlinStdlibJar))

        fun renderFiles(label: String, result: MetadataExtractionResult): String {
            val sb = StringBuilder()
            sb.appendLine("## $label -- KFileDecls")
            for (f in result.module.files) {
                sb.appendLine(
                    "${f.packageName} | ${f.fileName} | facadeBaseName=${f.facadeBaseName} | " +
                        "jvmFacadeInternalName=${f.jvmFacadeInternalName} | fns=${
                            f.topLevelFunctions.map {
                                it.name
                            }
                        } | " +
                        "props=${f.topLevelProperties.map { it.name }}",
                )
            }
            sb.appendLine()
            sb.appendLine("## $label -- SPLIT GROUPS (>=2 KFileDecls sharing one non-empty jvmFacadeInternalName)")
            val splitGroups =
                result.module.files
                    .filter { it.jvmFacadeInternalName.isNotEmpty() }
                    .groupBy { it.jvmFacadeInternalName }
                    .filterValues { it.size >= 2 }
            if (splitGroups.isEmpty()) {
                sb.appendLine("(none)")
            } else {
                for ((facade, files) in splitGroups) sb.appendLine("$facade -> ${files.map { it.fileName }}")
            }
            sb.appendLine()
            sb.appendLine("## $label -- MEMBER-NAME COLLISIONS ACROSS SPLIT GROUPS")
            var any = false
            for ((facade, files) in splitGroups) {
                val allNames =
                    files.flatMap { f ->
                        (f.topLevelFunctions.map { it.name } + f.topLevelProperties.map { it.name }).map {
                            it to
                                f.fileName
                        }
                    }
                val byName = allNames.groupBy({ it.first }, { it.second })
                val colliding = byName.filterValues { it.toSet().size > 1 }
                if (colliding.isNotEmpty()) {
                    any = true
                    sb.appendLine("$facade:")
                    for ((name, owners) in colliding) sb.appendLine("  $name declared by: $owners")
                }
            }
            if (!any) sb.appendLine("(none)")
            sb.appendLine()
            sb.appendLine("## $label -- diagnostics (${result.diagnostics.size})")
            for (d in result.diagnostics) sb.appendLine(d.toString())
            return sb.toString()
        }

        val content =
            buildString {
                appendLine(
                    "# 33-01 Method 4 -- POST-33-04-fix KFileDecl grouping, measured against the REAL production MetadataModuleExtractor",
                )
                appendLine(
                    "POST-FIX PINNED (inverted from this test's original PRE-FIX PINNED shape once 33-04 landed the fix)",
                )
                appendLine()
                appendLine(renderFiles("REAL kotlinx-datetime-jvm:0.8.0", real))
                appendLine(renderFiles("Phase-20 Utils fixture (coreFixture)", fixture))
            }
        MultiFileEvidence.record("33-04-postfix-grouping", content)

        // POST-FIX: UtilsA.kt/UtilsB.kt no longer exist as separate KFileDecls -- MetadataModuleExtractor's
        // MultiFileClassPart branch now groups by facadeClassName ("kettle/core/Utils" -> "Utils.kt"), so
        // both parts merge into ONE KFileDecl named "Utils.kt" (see MetadataModuleExtractor.kt's `groupKey`).
        assertTrue(
            fixture.module.files.none { it.fileName == "UtilsA.kt" || it.fileName == "UtilsB.kt" },
            "POST-FIX: expected NO separate UtilsA.kt/UtilsB.kt KFileDecls after the merge, found: " +
                fixture.module.files.map { it.fileName },
        )
        val mergedUtils =
            fixture.module.files.singleOrNull { it.fileName == "Utils.kt" }
                ?: error(
                    "POST-FIX: expected ONE merged Utils.kt KFileDecl, found: ${
                        fixture.module.files.map {
                            it.fileName
                        }
                    }",
                )
        assertEquals(
            "kettle/core/Utils",
            mergedUtils.jvmFacadeInternalName,
            "POST-FIX: merged Utils.kt's jvmFacadeInternalName",
        )

        // POST-FIX: every real multi-file-class facade (LocalDateTimeKt, DayOfWeekKt, MonthKt, LocalTimeKt,
        // TimeZoneKt, etc.) now merges its parts into ONE KFileDecl, so grouping the FINAL KFileDecls by
        // jvmFacadeInternalName should find NO group with >=2 members left (LocalDate's own coincidental
        // SourceFile-sharing merge was already one KFileDecl before this fix touched anything -- see
        // MetadataModuleExtractor.kt's untouched ordinary-FileFacade branch, keyed by (package, fileName)).
        val realSplitGroups =
            real.module.files
                .filter { it.jvmFacadeInternalName.isNotEmpty() }
                .groupBy { it.jvmFacadeInternalName }
                .filterValues { it.size >= 2 }
        assertTrue(
            realSplitGroups.isEmpty(),
            "POST-FIX: expected NO split groups left in the real jar's grouping, found: " +
                realSplitGroups.mapValues { (_, files) -> files.map { it.fileName } },
        )
    }
}
