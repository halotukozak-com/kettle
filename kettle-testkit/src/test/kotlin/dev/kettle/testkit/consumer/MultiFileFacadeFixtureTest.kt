package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile
import kotlin.metadata.jvm.KotlinClassMetadata
import kotlin.metadata.jvm.Metadata

// The same @Metadata-off-a-classfile reading recipe MultiFileClassGroundTruthTest.kt uses -- copied
// (not imported, file-private in that file too) rather than shared, per this project's own established
// convention for this exact recipe (see that file's own header comment).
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

/** Every classfile entry under `kettle/multifile/` in [jar], keyed by its ZIP entry name, raw bytes. */
private fun multifileClassEntries(jar: Path): List<Pair<String, ByteArray>> = ZipFile(jar.toFile()).use { zip ->
    zip.entries().asSequence()
        .filter { !it.isDirectory && it.name.startsWith("kettle/multifile/") && it.name.endsWith(".class") }
        .map { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
        .toList()
}

/**
 * Phase 33 / 33-02 (MULTIFILE-01), ROADMAP Phase 33 SC2 — the SYNTHETIC half of this phase's regression
 * bar (the real-library half is [KotlinxDatetimeConsumerProofTest], 33-03; per 33-CONTEXT.md both are
 * required and neither substitutes for the other). Drives the REAL production [DerivedJarAssembler] over
 * the plain-kotlinc `multifileFixture` jar (`kettle.multifile.*`, `MergeA.kt`/`MergeB.kt`, 33-02 Task 1) —
 * a brand-new, genuinely colliding two-part `@JvmMultifileClass` pair (both parts declare a top-level
 * `render` of the SAME simple name, different arity), the exact shape the Phase-20 `UtilsA.kt`/`UtilsB.kt`
 * pair does NOT have (its `alpha`/`beta` names are disjoint) and the exact shape real kotlinx-datetime's
 * `LocalDateTime` top-level factory has.
 *
 * **EXPECTED STATE UNTIL 33-04 LANDS: methods 2 and 3 are RED; methods 1 and 4 are GREEN.**
 *
 * Per-method roster:
 * - Method 1 (`the fixture jar really is one k=4 facade plus two k=5 parts declaring the same member
 *   name`) — the fixture-shape anti-vacuity guard. GREEN both before AND after 33-04; it guards the
 *   FIXTURE's own shape, never Kettle's behaviour, so it cannot go vacuous if a future kotlinc changes
 *   what it emits.
 * - Method 2 (`the two parts extract into exactly ONE merged KFileDecl`) — RED until 33-04. Asserts the
 *   POST-FIX truth directly against the REAL production `MetadataModuleExtractor`: today this yields TWO
 *   `KFileDecl`s (`MergeA.kt`, `MergeB.kt`), both with `jvmFacadeInternalName == "kettle/multifile/Merged"`
 *   — the exact split 33-GROUND-TRUTH.md § "What Kettle does today" measured against the real jar and the
 *   Phase-20 `Utils` fixture. Post-33-04 this collapses into ONE `Merged.kt` `KFileDecl`.
 * - Method 3 (`a Scala consumer calls both colliding overloads and both halves' members`) — RED until
 *   33-04. The rung-3 bar: real `DerivedJarAssembler.assemble` + real `scalac -Werror`
 *   (`ConsumerJarOracle.compileAgainst`, never the round-trip-asserting helper — the pre-fix run must CAPTURE the real
 *   dotc `Toplevel definition render is defined in ... and also in ...` diagnostic, not throw) + real JVM
 *   execution returning `"int:1|str:x|common|jvm"`.
 * - Method 4 (`derivation itself is healthy -- the fixture derives without throwing and emits both
 *   halves' backing`) — the derivation-health anti-vacuity guard. GREEN both before AND after 33-04;
 *   separates "the merge is wrong" (method 2/3's job) from "derivation itself is broken" for 33-04's own
 *   diagnosis, exactly the way `RequestBodyFixtureTest`'s own anti-vacuity guards do.
 *
 * The real dotc diagnostic this fixture reproduces synthetically (33-GROUND-TRUTH.md, quoting the real
 * kotlinx-datetime `LocalDateTime` collision; THIS fixture's own wording instead names `render` and its
 * own two `Merged__Merge{A,B}Kt$package` units):
 * ```
 *   |Toplevel definition LocalDateTime is defined in
 *   |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
 *   |and also in
 *   |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
 *   |One of these files should be removed from the classpath.
 * ```
 */
class MultiFileFacadeFixtureTest {
    private val fixtureJar: Path =
        Path.of(
            System.getProperty("kettle.multifileFixture.jar")
                ?: error(
                    "kettle.multifileFixture.jar is not set -- see tasks.test in kettle-testkit/build.gradle.kts " +
                        "(33-02 Task 1)",
                ),
        )

    // "Borrow a real class's own jar" -- the same trick every other rung-3 consumer proof test in this
    // module uses (CoreSurfaceProofTest, RequestBodyFixtureTest, MultiFileClassGroundTruthTest, ...).
    private val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

    // ---------------------------------------------------------------------------------------------
    // Method 1 -- anti-vacuity guard over the FIXTURE's own compiled shape. GREEN before AND after
    // 33-04; guards against a future kotlinc no longer reproducing the collision this fixture exists
    // to carry.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the fixture jar really is one k=4 facade plus two k=5 parts declaring the same member name`() {
        val entries = multifileClassEntries(fixtureJar)
        val facts =
            entries.map { (name, bytes) ->
                val node = classNodeOf(bytes)
                val metadataAnn = node.reconstructMetadataAnnotation()
                val decoded = metadataAnn?.let { runCatching { KotlinClassMetadata.readLenient(it) }.getOrNull() }
                Triple(name, node.sourceFile ?: "-", decoded)
            }

        val facades = facts.filter { it.third is KotlinClassMetadata.MultiFileClassFacade }
        val parts = facts.filter { it.third is KotlinClassMetadata.MultiFileClassPart }
        val partFacadeNames =
            parts.map { (name, _, decoded) ->
                name to
                    (decoded as KotlinClassMetadata.MultiFileClassPart).facadeClassName
            }
        val partSourceFiles = parts.map { it.second }
        val renderOwners =
            parts.flatMap { (name, _, decoded) ->
                (decoded as KotlinClassMetadata.MultiFileClassPart).kmPackage.functions
                    .filter { it.name == "render" }
                    .map { name }
            }

        val content =
            buildString {
                appendLine("# 33-02 Method 1 -- fixture jar shape guard, measured")
                appendLine("fixture jar: $fixtureJar")
                appendLine()
                for ((name, sourceFile, decoded) in facts) {
                    appendLine(
                        "$name | SourceFile=$sourceFile | decoded=${
                            decoded?.let {
                                it::class.simpleName
                            } ?: "null"
                        }",
                    )
                }
                appendLine()
                appendLine("facades=${facades.map { it.first }}")
                appendLine("parts=${parts.map { it.first }}")
                appendLine("part facadeClassName (xs): $partFacadeNames")
                appendLine("part SourceFiles: $partSourceFiles")
                appendLine("owners declaring a function named `render`: $renderOwners")
            }
        MultiFileEvidence.record("33-02-fixture-shape", content)

        assertEquals(
            1,
            facades.size,
            "expected exactly one kettle/multifile/Merged.class facade; observed=${
                facades.map {
                    it.first
                }
            }\n\n$content",
        )
        assertEquals("kettle/multifile/Merged.class", facades.single().first, content)
        assertEquals(
            2,
            parts.size,
            "expected exactly two kettle/multifile/Merged__*.class parts; observed=${
                parts.map {
                    it.first
                }
            }\n\n$content",
        )
        assertTrue(
            parts.all { it.first.startsWith("kettle/multifile/Merged__") },
            "every part's own classfile name must start with kettle/multifile/Merged__; observed=${
                parts.map {
                    it.first
                }
            }",
        )
        partFacadeNames.forEach { (name, facadeName) ->
            assertEquals("kettle/multifile/Merged", facadeName, "$name's facadeClassName (xs) must name the facade")
        }
        assertEquals(
            setOf("MergeA.kt", "MergeB.kt"),
            partSourceFiles.toSet(),
            "the two parts' SourceFile attributes must differ and be exactly {MergeA.kt, MergeB.kt}; observed=$partSourceFiles",
        )
        assertEquals(
            2,
            renderOwners.size,
            "expected the union of both parts' functions to contain `render` TWICE (once per part); owners=$renderOwners",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Method 2 -- RED until 33-04. Drives the REAL production MetadataModuleExtractor and asserts the
    // POST-FIX truth directly, so 33-04's success is falsifiable by this SAME test going GREEN, not by
    // re-reading a description.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the two parts extract into exactly ONE merged KFileDecl`() {
        val result = MetadataModuleExtractor.extractFrom(fixtureJar, listOf(kotlinStdlibJar))
        val files = result.module.files.filter { it.packageName == "kettle.multifile" }

        val content =
            buildString {
                appendLine("# 33-02 Method 2 -- KFileDecl extraction over the multifileFixture jar")
                appendLine("fixture jar: $fixtureJar")
                appendLine()
                appendLine("## KFileDecls in package kettle.multifile (${files.size})")
                for (f in files) {
                    appendLine(
                        "fileName=${f.fileName} | facadeBaseName=${f.facadeBaseName} | " +
                            "jvmFacadeInternalName=${f.jvmFacadeInternalName}",
                    )
                    appendLine("  functions:")
                    for (fn in f.topLevelFunctions) {
                        val paramTypes = fn.valueParameters.joinToString(", ") { it.type.simpleName }
                        appendLine(
                            "    ${fn.name}($paramTypes) | location=${fn.location.fileName}:${fn.location.line} | " +
                                "jvmOwnerInternalName=${fn.jvmOwnerInternalName}",
                        )
                    }
                    appendLine("  properties:")
                    for (p in f.topLevelProperties) {
                        appendLine(
                            "    ${p.name} | location=${p.location.fileName}:${p.location.line} | " +
                                "jvmOwnerInternalName=${p.jvmOwnerInternalName}",
                        )
                    }
                }
                appendLine()
                appendLine("## diagnostics (${result.diagnostics.size})")
                result.diagnostics.forEach { appendLine("  $it") }
            }
        MultiFileEvidence.record("33-02-extraction", content)

        val failureContext =
            "RED until 33-04's `MultiFileClassPart` grouping-key change; pre-fix this yields two KFileDecls " +
                "(MergeA.kt, MergeB.kt) -- see 33-GROUND-TRUTH.md § 'What Kettle does today'."

        assertEquals(
            1,
            files.size,
            "expected exactly ONE KFileDecl in package kettle.multifile post-fix; observed=${
                files.map {
                    it.fileName
                }
            }. " +
                "$failureContext\n\n$content",
        )
        val merged = files.single()
        assertEquals("Merged.kt", merged.fileName, "$failureContext\n\n$content")
        assertEquals("Merged", merged.facadeBaseName, "$failureContext\n\n$content")
        assertEquals(
            listOf("render", "render"),
            merged.topLevelFunctions.map { it.name }.sorted(),
            "$failureContext\n\n$content",
        )
        assertEquals(
            listOf("commonTag", "jvmTag"),
            merged.topLevelProperties.map { it.name }.sorted(),
            "$failureContext\n\n$content",
        )
        assertEquals("kettle/multifile/Merged", merged.jvmFacadeInternalName, "$failureContext\n\n$content")
        merged.topLevelFunctions.forEach {
            assertEquals(
                "kettle/multifile/Merged",
                it.jvmOwnerInternalName,
                "function ${it.name}'s jvmOwnerInternalName must be the shared facade. $failureContext",
            )
        }
        merged.topLevelProperties.forEach {
            assertEquals(
                "kettle/multifile/Merged",
                it.jvmOwnerInternalName,
                "property ${it.name}'s jvmOwnerInternalName must be the shared facade. $failureContext",
            )
        }

        val renderInt = merged.topLevelFunctions.single { it.valueParameters.singleOrNull()?.type?.simpleName == "Int" }
        val renderString = merged.topLevelFunctions.single {
            it.valueParameters.singleOrNull()?.type?.simpleName ==
                "String"
        }
        assertEquals(
            "MergeA.kt",
            renderInt.location.fileName,
            "render(Int)'s per-member source location must stay MergeA.kt -- the fix changes the GROUPING key " +
                "only, never the diagnostic location. $failureContext",
        )
        assertEquals(
            "MergeB.kt",
            renderString.location.fileName,
            "render(String)'s per-member source location must stay MergeB.kt -- the fix changes the GROUPING " +
                "key only, never the diagnostic location. $failureContext",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Method 3 -- RED until 33-04. The rung-3 bar: real assembler, real scalac (compileAgainst, NEVER the
    // round-trip-asserting helper -- the pre-fix run must CAPTURE the diagnostic, not throw), real JVM execution.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer calls both colliding overloads and both halves' members`(
        @TempDir tmp: Path,
    ) {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = fixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp.resolve("mf-work"),
                outJar = tmp.resolve("multifile-derived.jar"),
            )
        val src =
            """
            package kettle.consumer.multifile
            import kettle.multifile.*
            object MultiFileConsumer {
              def run(): String = render(1) + "|" + render("x") + "|" + commonTag + "|" + jvmTag
            }
            """.trimIndent()
        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("MultiFileConsumer.scala" to src),
                tmp.resolve("out-multifile"),
                listOf(d.jar, kotlinStdlibJar),
            )

        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        val packageEntries = tastyEntries.filter { it.contains($$"$package") }
        val toplevelPresent = result.output.contains("Toplevel definition render")

        val content =
            buildString {
                appendLine("# 33-02 Method 3 -- rung-3 real-scalac/real-JVM round trip")
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $fixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine(
                    "report: patched=${d.report.patched.size} created=${d.report.created.size} " +
                        "alreadyAttributed=${d.report.alreadyAttributed.size} " +
                        "runtimeBacking.backed=${d.report.runtimeBacking.backed.size} " +
                        "runtimeBacking.skipped=${d.report.runtimeBacking.skipped.size}",
                )
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("derived .tasty entries: $tastyEntries")
                appendLine()
                appendLine("compiled source:")
                appendLine(src)
                appendLine()
                appendLine("result.success = ${result.success}")
                appendLine("result.errorCount = ${result.errorCount}")
                appendLine()
                appendLine(
                    "MARKER: \"Toplevel definition render\" present -> ${if (toplevelPresent) "PRESENT" else "ABSENT"}",
                )
                appendLine("MARKER: derived \$package entries -> $packageEntries")
                appendLine()
                appendLine("FULL COMPILER OUTPUT:")
                appendLine(result.output)
            }
        MultiFileEvidence.record("33-02-rung3", content)

        assertTrue(!src.contains("Merged"), "the consumer must not name Kotlin's own multifile facade class")
        assertTrue(!src.contains($$"$package"), "the consumer must not name Scala's synthesized module")

        assertTrue(
            result.success,
            "expected the Scala consumer to compile -Werror on Scala ${ScalaOracle.scalaVersion}. Pre-33-04 " +
                "this is the required RED, with the real dotc `Toplevel definition render` diagnostic " +
                "(present=$toplevelPresent).\n\n${result.output}",
        )
        assertEquals(
            "int:1|str:x|common|jvm",
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-multifile"),
                "kettle.consumer.multifile.MultiFileConsumer",
                "run",
            ),
            "expected real JVM execution to return \"int:1|str:x|common|jvm\" on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    // ---------------------------------------------------------------------------------------------
    // Method 4 -- anti-vacuity guard over DERIVATION HEALTH. GREEN before AND after 33-04; separates
    // "the merge is wrong" (methods 2/3) from "derivation itself is broken" for 33-04's own diagnosis.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `derivation itself is healthy -- the fixture derives without throwing and emits both halves' backing`(
        @TempDir tmp: Path,
    ) {
        val d =
            DerivedJarAssembler.assemble(
                plainJar = fixtureJar,
                classpath = listOf(kotlinStdlibJar),
                workRoot = tmp.resolve("mf-work-health"),
                outJar = tmp.resolve("multifile-derived-health.jar"),
            )
        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        val multifileTastyEntries = tastyEntries.filter { it.startsWith("kettle/multifile/") }
        val multifileSkipped = d.skipped.filter { it.contains("kettle/multifile/") }

        val content =
            buildString {
                appendLine("# 33-02 Method 4 -- derivation-health anti-vacuity guard")
                appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("fixture jar: $fixtureJar")
                appendLine("derived jar: ${d.jar}")
                appendLine("skipped (${d.skipped.size}): ${d.skipped}")
                appendLine("derived .tasty entries: $tastyEntries")
                appendLine("kettle/multifile/ .tasty entries: $multifileTastyEntries")
                appendLine("kettle/multifile/ skipped entries: $multifileSkipped")
            }
        MultiFileEvidence.record("33-02-derivation-health", content)

        assertTrue(
            multifileTastyEntries.isNotEmpty(),
            "expected at least one .tasty entry under kettle/multifile/; entries=$tastyEntries",
        )
        assertTrue(
            multifileSkipped.isEmpty(),
            "expected no kettle/multifile/ entry in `skipped`; skipped=${d.skipped}",
        )
    }
}
