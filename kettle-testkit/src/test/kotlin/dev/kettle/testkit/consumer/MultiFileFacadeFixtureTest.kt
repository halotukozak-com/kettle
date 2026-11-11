package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.metadata.MetadataReader
import dev.kettle.metadata.metadataAnnotation
import dev.kettle.metadata.toKotlinMetadata
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.NES
import dev.kettle.util.ZipFile
import dev.kettle.util.catchToNull
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldNotContain
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import kotlin.metadata.jvm.KotlinClassMetadata

private fun multifileClassEntries(jar: Path): List<Pair<String, ByteArray>> = ZipFile(jar.toFile()).use { zip ->
    zip
        .classFiles()
        .filter { it.name.startsWith("kettle/multifile/") }
        .map { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
        .toList()
}

/**
 * The SYNTHETIC half of this multifile-class-facade-merging regression bar (the real-library half is
 * [KotlinxDatetimeConsumerProofTest]; both are required and neither substitutes for the other). Drives
 * the REAL production [DerivedJarAssembler] over the plain-kotlinc `multifileFixture` jar
 * (`kettle.multifile.*`, `MergeA.kt`/`MergeB.kt`) — a brand-new, genuinely colliding two-part
 * `@JvmMultifileClass` pair (both parts declare a top-level `render` of the SAME simple name, different
 * arity), the exact shape the `UtilsA.kt`/`UtilsB.kt` pair does NOT have (its `alpha`/`beta` names are
 * disjoint) and the exact shape real kotlinx-datetime's `LocalDateTime` top-level factory has.
 *
 * **EXPECTED STATE UNTIL THE FIX LANDS: methods 2 and 3 are RED; methods 1 and 4 are GREEN.**
 *
 * Per-method roster:
 * - Method 1 (`the fixture jar really is one k=4 facade plus two k=5 parts declaring the same member
 *   name`) — the fixture-shape anti-vacuity guard. GREEN both before AND after the fix; it guards the
 *   FIXTURE's own shape, never Kettle's behaviour, so it cannot go vacuous if a future kotlinc changes
 *   what it emits.
 * - Method 2 (`the two parts extract into exactly ONE merged KFileDecl`) — RED until the fix lands.
 *   Asserts the POST-FIX truth directly against the REAL production `MetadataModuleExtractor`: today
 *   this yields TWO `KFileDecl`s (`MergeA.kt`, `MergeB.kt`), both with
 *   `jvmFacadeInternalName == "kettle/multifile/Merged"` — the split measured against the real jar and
 *   the `Utils` fixture. Once fixed this collapses into ONE `Merged.kt` `KFileDecl`.
 * - Method 3 (`a Scala consumer calls both colliding overloads and both halves' members`) — RED until
 *   the fix lands. The rung-3 bar: real `DerivedJarAssembler.assemble` + real `scalac -Werror`
 *   (`ConsumerJarOracle.compileAgainst`, never the round-trip-asserting helper — the pre-fix run must CAPTURE the real
 *   dotc `Toplevel definition render is defined in ... and also in ...` diagnostic, not throw) + real JVM
 *   execution returning `"int:1|str:x|common|jvm"`.
 * - Method 4 (`derivation itself is healthy -- the fixture derives without throwing and emits both
 *   halves' backing`) — the derivation-health anti-vacuity guard. GREEN both before AND after the fix;
 *   separates "the merge is wrong" (method 2/3's job) from "derivation itself is broken", exactly the
 *   way `RequestBodyFixtureTest`'s own anti-vacuity guards do.
 *
 * The real dotc diagnostic this fixture reproduces synthetically (quoting the real kotlinx-datetime
 * `LocalDateTime` collision; THIS fixture's own wording instead names `render` and its own two
 * `Merged__Merge{A,B}Kt$package` units):
 * ```
 *   |Toplevel definition LocalDateTime is defined in
 *   |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTimeJvm$package.tasty)
 *   |and also in
 *   |  .../kotlinx-datetime-jvm-derived.jar(kotlinx/datetime/LocalDateTime$package.tasty)
 *   |One of these files should be removed from the classpath.
 * ```
 */
class MultiFileFacadeFixtureTest {
    private val fixtureJar: Path = Path.of(
        System.getProperty("kettle.multifileFixture.jar")
            ?: error(
                "kettle.multifileFixture.jar is not set -- see tasks.test in kettle-testkit/build.gradle.kts",
            ),
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    // ---------------------------------------------------------------------------------------------
    // Method 1 -- anti-vacuity guard over the FIXTURE's own compiled shape. GREEN before AND after
    // the fix; guards against a future kotlinc no longer reproducing the collision this fixture exists
    // to carry.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the fixture jar really is one k=4 facade plus two k=5 parts declaring the same member name`() {
        val entries = multifileClassEntries(fixtureJar)
        val facts = entries.map { [name, bytes] ->
            val node = MetadataReader.classNodeOf(bytes)
            val metadataAnn = node.metadataAnnotation()?.toKotlinMetadata()
            val decoded = metadataAnn?.let { catchToNull { KotlinClassMetadata.readLenient(it) } }
            Triple(name, node.sourceFile ?: "-", decoded)
        }

        val facades = facts.filter { it.third is KotlinClassMetadata.MultiFileClassFacade }
        val parts = facts.filter { it.third is KotlinClassMetadata.MultiFileClassPart }
        val partFacadeNames = parts.map { [name, _, decoded] ->
            name to
                (decoded as KotlinClassMetadata.MultiFileClassPart).facadeClassName
        }
        val partSourceFiles = parts.map { it.second }
        val renderOwners = parts.flatMap { [name, _, decoded] ->
            (decoded as KotlinClassMetadata.MultiFileClassPart)
                .kmPackage.functions
                .filter { it.name == "render" }
                .map { name }
        }

        val content = buildString {
            appendLine("# 33-02 Method 1 -- fixture jar shape guard, measured")
            appendLine("fixture jar: $fixtureJar")
            appendLine()
            for ([name, sourceFile, decoded] in facts) {
                appendLine(
                    "$name | SourceFile=$sourceFile | decoded=${
                        decoded?.let { it::class.simpleName } ?: "null"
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

        withClue(
            "expected exactly one kettle/multifile/Merged.class facade; observed=${
                facades.map { it.first }
            }\n\n$content",
        ) {
            facades shouldHaveSize 1
        }
        withClue(content) { facades.single().first shouldBe "kettle/multifile/Merged.class" }
        withClue(
            "expected exactly two kettle/multifile/Merged__*.class parts; observed=${
                parts.map { it.first }
            }\n\n$content",
        ) {
            parts shouldHaveSize 2
        }
        withClue(
            "every part's own classfile name must start with kettle/multifile/Merged__; observed=${
                parts.map { it.first }
            }",
        ) {
            parts.forAll { it.first shouldStartWith "kettle/multifile/Merged__" }
        }
        for ([name, facadeName] in partFacadeNames) {
            withClue("$name's facadeClassName (xs) must name the facade") {
                facadeName shouldBe "kettle/multifile/Merged"
            }
        }
        withClue(
            "the two parts' SourceFile attributes must differ and be exactly {MergeA.kt, MergeB.kt}; observed=$partSourceFiles",
        ) {
            partSourceFiles.toSet() shouldBe setOf("MergeA.kt", "MergeB.kt")
        }
        withClue(
            "expected the union of both parts' functions to contain `render` TWICE (once per part); owners=$renderOwners",
        ) {
            renderOwners shouldHaveSize 2
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Method 2 -- RED until the fix lands. Drives the REAL production MetadataModuleExtractor and
    // asserts the POST-FIX truth directly, so the fix's success is falsifiable by this SAME test going
    // GREEN, not by re-reading a description.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the two parts extract into exactly ONE merged KFileDecl`() {
        val result = MetadataModuleExtractor.extractFrom(fixtureJar, [kotlinStdlibJar])
        val files = result.module.files.filter { it.packageName == NES("kettle.multifile") }

        val content = buildString {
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
                for ((val name, val valueParameters, val location, val jvmOwnerInternalName) in f.topLevelFunctions) {
                    val paramTypes = valueParameters.joinToString(", ") { it.type.simpleName.toString() }
                    appendLine(
                        "    $name($paramTypes) | location=${location.fileName}:${location.line} | " +
                            "jvmOwnerInternalName=$jvmOwnerInternalName",
                    )
                }
                appendLine("  properties:")
                for ([name, _, _, _, _, location, jvmOwnerInternalName] in f.topLevelProperties) {
                    appendLine(
                        "    $name | location=${location.fileName}:${location.line} | " +
                            "jvmOwnerInternalName=$jvmOwnerInternalName",
                    )
                }
            }
            appendLine()
            appendLine("## diagnostics (${result.diagnostics.size})")
            for (it in result.diagnostics) {
                appendLine("  $it")
            }
        }
        MultiFileEvidence.record("33-02-extraction", content)

        val failureContext =
            "RED until the `MultiFileClassPart` grouping-key change lands; pre-fix this yields two KFileDecls " +
                "(MergeA.kt, MergeB.kt)."

        withClue(
            "expected exactly ONE KFileDecl in package kettle.multifile post-fix; observed=${
                files.map {
                    it.fileName
                }
            }. " +
                "$failureContext\n\n$content",
        ) {
            files shouldHaveSize 1
        }
        val merged = files.single()
        withClue("$failureContext\n\n$content") { merged.fileName shouldBe NES("Merged.kt") }
        withClue("$failureContext\n\n$content") { merged.facadeBaseName shouldBe NES("Merged") }
        withClue("$failureContext\n\n$content") {
            merged.topLevelFunctions.map { it.name.toString() }.sorted() shouldBe listOf("render", "render")
        }
        withClue("$failureContext\n\n$content") {
            merged.topLevelProperties.map { it.name.toString() }.sorted() shouldBe listOf("commonTag", "jvmTag")
        }
        withClue("$failureContext\n\n$content") { merged.jvmFacadeInternalName shouldBe NES("kettle/multifile/Merged") }
        merged.topLevelFunctions.forEach {
            withClue("function ${it.name}'s jvmOwnerInternalName must be the shared facade. $failureContext") {
                it.jvmOwnerInternalName shouldBe NES("kettle/multifile/Merged")
            }
        }
        merged.topLevelProperties.forEach {
            withClue("property ${it.name}'s jvmOwnerInternalName must be the shared facade. $failureContext") {
                it.jvmOwnerInternalName shouldBe NES("kettle/multifile/Merged")
            }
        }

        val renderInt = merged.topLevelFunctions.single {
            it.valueParameters
                .singleOrNull()
                ?.type
                ?.simpleName == NES("Int")
        }
        val renderString = merged.topLevelFunctions.single {
            it.valueParameters
                .singleOrNull()
                ?.type
                ?.simpleName == NES("String")
        }
        withClue(
            "render(Int)'s per-member source location must stay MergeA.kt -- the fix changes the GROUPING key " +
                "only, never the diagnostic location. $failureContext",
        ) {
            renderInt.location.fileName shouldBe NES("MergeA.kt")
        }
        withClue(
            "render(String)'s per-member source location must stay MergeB.kt -- the fix changes the GROUPING " +
                "key only, never the diagnostic location. $failureContext",
        ) {
            renderString.location.fileName shouldBe NES("MergeB.kt")
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Method 3 -- RED until the fix lands. The rung-3 bar: real assembler, real scalac (compileAgainst,
    // NEVER the round-trip-asserting helper -- the pre-fix run must CAPTURE the diagnostic, not throw),
    // real JVM execution.
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala consumer calls both colliding overloads and both halves' members`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = fixtureJar,
            classpath = listOf(kotlinStdlibJar),
            workRoot = tmp.resolve("mf-work"),
            outJar = tmp.resolve("multifile-derived.jar"),
        )
        val src = """
            package kettle.consumer.multifile
            import kettle.multifile.*
            object MultiFileConsumer {
              def run(): String = render(1) + "|" + render("x") + "|" + commonTag + "|" + jvmTag
            }
        """.trimIndent()
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("MultiFileConsumer.scala" to src),
            tmp.resolve("out-multifile"),
            listOf(d.jar, kotlinStdlibJar),
        )

        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        val packageEntries = tastyEntries.filter { $$"$package" in it }
        val toplevelPresent = "Toplevel definition render" in result.output

        val content = buildString {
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
            appendLine($$"MARKER: derived $package entries -> $$packageEntries")
            appendLine()
            appendLine("FULL COMPILER OUTPUT:")
            appendLine(result.output)
        }
        MultiFileEvidence.record("33-02-rung3", content)

        withClue("the consumer must not name Kotlin's own multifile facade class") {
            src shouldNotContain "Merged"
        }
        withClue("the consumer must not name Scala's synthesized module") {
            src shouldNotContain $$"$package"
        }

        withClue(
            "expected the Scala consumer to compile -Werror on Scala ${ScalaOracle.scalaVersion}. Before the " +
                "fix this is the required RED, with the real dotc `Toplevel definition render` diagnostic " +
                "(present=$toplevelPresent).\n\n${result.output}",
        ) {
            result.success.shouldBeTrue()
        }
        withClue(
            "expected real JVM execution to return \"int:1|str:x|common|jvm\" on Scala ${ScalaOracle.scalaVersion}",
        ) {
            ConsumerJarOracle.run(
                DerivedJarResult(d.jar, d.skipped),
                tmp.resolve("out-multifile"),
                "kettle.consumer.multifile.MultiFileConsumer",
                "run",
            ) shouldBe "int:1|str:x|common|jvm"
        }
    }

    // ---------------------------------------------------------------------------------------------
    // Method 4 -- anti-vacuity guard over DERIVATION HEALTH. GREEN before AND after the fix; separates
    // "the merge is wrong" (methods 2/3) from "derivation itself is broken".
    // ---------------------------------------------------------------------------------------------
    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `derivation itself is healthy -- the fixture derives without throwing and emits both halves' backing`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = fixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp.resolve("mf-work-health"),
            outJar = tmp.resolve("multifile-derived-health.jar"),
        )
        val tastyEntries = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        val multifileTastyEntries = tastyEntries.filter { it.startsWith("kettle/multifile/") }
        val multifileSkipped = d.skipped.filter { "kettle/multifile/" in it }

        val content = buildString {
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

        withClue("expected at least one .tasty entry under kettle/multifile/; entries=$tastyEntries") {
            multifileTastyEntries.shouldNotBeEmpty()
        }
        withClue("expected no kettle/multifile/ entry in `skipped`; skipped=${d.skipped}") {
            multifileSkipped.shouldBeEmpty()
        }
    }
}
