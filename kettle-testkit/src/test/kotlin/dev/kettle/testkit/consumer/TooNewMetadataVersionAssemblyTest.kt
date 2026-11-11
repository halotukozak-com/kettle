package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.metadata.METADATA_DESC
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import dev.kettle.util.nn
import dev.kettle.util.nullable
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * **The too-new-metadata-version end-to-end proof, both legs.** The too-new-`mv` "exactly one
 * module-level diagnostic, never per-class, never an abort" policy is wired into
 * `MetadataModuleExtractor`'s extraction loop and proved against the raw front end in isolation. This test
 * proves the SAME policy survives the REAL `kettle-consumer` production pipeline
 * (`DerivedJarAssembler.assemble(...)`) -- the `<module>` diagnostic surfaces once via
 * `DerivedJar.frontEndDiagnostics`, `skipped` stays empty, and the derived jar still rung-3 EXECUTES a
 * concrete value through real `scalac -Werror` + real JVM execution on BOTH Scala matrix legs (3.3.8 then
 * 3.8.4, strictly sequential).
 *
 * Fixture technique: a temp-file COPY of the plain `dataEnumSealedFixture` jar with every `.class` entry's
 * `@Metadata` `mv` array ASM-patched to a synthetic too-new version (`[99, 0, 0]`). The patch is
 * code-PRESERVING (`ClassReader.accept(node, 0)`, not `SKIP_CODE`) -- unlike `kettle-metadata-frontend`'s
 * test-scope `patchMetadataVersion`, this copy has to remain executable on a real JVM. The technique is
 * duplicated here (rather than reused) because `kettle-testkit`'s test scope does not see
 * `kettle-metadata-frontend`'s TEST sources.
 *
 * NOTE (location deviates from the originally planned package): the original plan named
 * `kettle-consumer/src/test/.../dev/kettle/consumer/TooNewMetadataVersionAssemblyTest.kt`, but
 * `ConsumerJarOracle` and the `-PscalaTestVersion` Scala-matrix wiring live ONLY in `kettle-testkit`, and
 * `kettle-consumer` deliberately must NOT depend on `kettle-testkit` (`kettle-consumer/build.gradle.kts`).
 * Every other rung-3 proof test (`DataEnumSealedProofTest`, `ExtensionContextParamProofTest`,
 * `MirrorFormalValidationTest`) lives here for the same reason; this test follows that established pattern.
 * The intent -- "proven end-to-end through the REAL kettle-consumer pipeline" -- is fully preserved:
 * it drives the real `dev.kettle.consumer.DerivedJarAssembler`.
 */
class TooNewMetadataVersionAssemblyTest {
    private val dataEnumSealedFixtureJar: Path = Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error("kettle.dataEnumSealedFixture.jar is not set -- the test task must inject the fixture jar"),
    )

    private val kotlinStdlibJar: Path = ConsumerJarOracle.kotlinStdlibJar

    private val tooNewMv = [99, 0, 0]
    private val moduleSubject = "<module>"

    /** Code-preserving `mv` patch: read WITH method bodies, rewrite only the `@Metadata.mv` array, write
     *  back with a non-frame-computing `ClassWriter(0)` (frames copied verbatim). Returns [classBytes]
     *  unchanged when the class carries no `@Metadata`/`mv`. */
    private fun patchMv(classBytes: ByteArray): ByteArray = nullable {
        val node = ClassNode().also { ClassReader(classBytes).accept(it, 0) }
        val ann: AnnotationNode = node.visibleAnnotations?.firstOrNull { it.desc == METADATA_DESC }.nn()
        val values = ann.values.nn()
        val mvIndex = (0 until values.size / 2).firstOrNull { values[it * 2] == "mv" }.nn()
        values[mvIndex * 2 + 1] = tooNewMv
        val writer = ClassWriter(0)
        node.accept(writer)
        return writer.toByteArray()
    } ?: classBytes

    /** A fresh COPY of [dataEnumSealedFixtureJar] with every `.class` entry's `mv` patched too-new; every
     *  other entry copied byte-for-byte. The original fixture jar is only ever opened for reading. */
    private fun tooNewCopy(out: Path): Path {
        val entries = ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
            zip.files().associate { e -> e.name to zip.getInputStream(e).use { it.readBytes() } }
        }
        Files.createDirectories(out.parent)
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in entries.keys.sorted()) {
                val original = entries.getValue(name)
                val bytes = if (name.endsWith(".class")) patchMv(original) else original
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                zos.write(bytes)
                zos.closeEntry()
            }
        }
        return out
    }

    private fun assemble(plainJar: Path, tmp: Path): DerivedJarAssembler.DerivedJar = DerivedJarAssembler.assemble(
        plainJar = plainJar,
        classpath = [kotlinStdlibJar],
        workRoot = tmp,
        outJar = tmp.resolve("too-new-derived.jar"),
    )

    @Test
    fun `exactly one too-new-mv frontEndDiagnostic through the real pipeline, skipped empty`(
        @TempDir tmp: Path,
    ) {
        val derived = assemble(tooNewCopy(tmp.resolve("too-new.jar")), tmp)

        val tooNewDiagnostics = derived.frontEndDiagnostics.filter { it.subject == moduleSubject }
        withClue(
            "expected EXACTLY ONE '<module>' diagnostic through DerivedJarAssembler.assemble(), got: ${derived.frontEndDiagnostics}",
        ) {
            tooNewDiagnostics shouldHaveSize 1
        }
        withClue("reason must name the too-new version: ${tooNewDiagnostics.single().reason}") {
            tooNewDiagnostics.single().reason shouldContain "99.0.0"
        }
        withClue("a metadata-version diagnostic must not affect runtime backing -- skipped must stay empty, got: ${derived.skipped}") {
            derived.skipped.shouldBeEmpty()
        }
        println(
            "[TooNewMetadataVersionAssemblyTest] Scala ${ScalaOracle.scalaVersion} -- frontEndDiagnostics=${derived.frontEndDiagnostics}",
        )
    }

    @Test
    fun `the too-new-mv derived jar still rung-3 executes a real value -- Money copy round-trip`(
        @TempDir tmp: Path,
    ) {
        val d = assemble(tooNewCopy(tmp.resolve("too-new.jar")), tmp)
        // The <module> mv warning is advisory: it is EXPECTED to be present here and must never block
        // assembly or execution. skipped is still empty, so the rung-3 bar applies unchanged.
        withClue("expected the advisory <module> mv warning to be present") {
            d.frontEndDiagnostics shouldExist {
                it.subject == moduleSubject
            }
        }
        val derived = DerivedJarResult(d.jar, d.skipped)

        val src = """
            package kettle.consumer
            import kettle.dataenum.Money
            object TooNewMoneyConsumer {
              def run(): Int = {
                val m = Money(3, "EUR")
                m.copy(amount = 5) match { case Money(a, c) => a + c.length }
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTrips(
                mapOf("TooNewMoneyConsumer.scala" to src),
                tmp.resolve("out-money"),
                derived,
                "kettle.consumer.TooNewMoneyConsumer",
                "run",
                8,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "too-new-mv derived jar Money round-trip FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue("expected 5 + \"EUR\".length == 8 on Scala ${ScalaOracle.scalaVersion}") { value shouldBe 8 }
        println(
            "[TooNewMetadataVersionAssemblyTest] Scala ${ScalaOracle.scalaVersion} -- Test 2 executed value: $value",
        )
    }

    @Test
    fun `the un-patched fixture produces zero too-new-mv frontEndDiagnostics`(
        @TempDir tmp: Path,
    ) {
        val derived = assemble(dataEnumSealedFixtureJar, tmp)

        withClue("the clean fixture must produce NO '<module>' diagnostic, got: ${derived.frontEndDiagnostics}") {
            derived.frontEndDiagnostics.filter { it.subject == moduleSubject }.shouldBeEmpty()
        }
        // Known baseline (DataEnumSealedProofTest): the clean data/enum/sealed fixture yields zero
        // front-end diagnostics of any kind.
        withClue(
            "known baseline: the clean data/enum/sealed fixture has zero front-end diagnostics, got: ${derived.frontEndDiagnostics}",
        ) {
            derived.frontEndDiagnostics.shouldBeEmpty()
        }
    }
}
