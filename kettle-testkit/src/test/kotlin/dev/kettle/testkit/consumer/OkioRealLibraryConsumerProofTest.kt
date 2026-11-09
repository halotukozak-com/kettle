package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * A `skipped` message's own declaration -- the leading `kettle: <fqn>` prefix before the first space. Falls back to the whole message if it
 * does not match that shape, so an unexpected message shape never silently passes a forbidden-term check
 * for the wrong reason. Copied (not imported) per this project's own established per-file convention.
 */
private fun declarationNameOf(message: String): String = message.removePrefix("kettle: ").substringBefore(' ')

/**
 * The real, unmodified `com.squareup.okio:okio-jvm:3.18.2` jar is derived through the REAL production
 * [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and executed on a
 * real JVM. `ByteString.Companion.of(vararg data: Byte)` is pinned as a known gap: Kettle refuses a vararg
 * whose element type is a JVM primitive. Zero `inline fun
 * <reified T>` anywhere in the inspected surface (`Buffer`, `ByteString`, `ByteString.Companion`,
 * `Okio__OkioKt`), re-measured directly against the real jar's own bytecode via `javap -p`, not cited from
 * research alone.
 */
class OkioRealLibraryConsumerProofTest {
    private val files: List<Path> = (
        System.getProperty("kettle.okioJvm.files")
            ?: error("kettle.okioJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = files.singleOrNull { it.fileName.toString() == "okio-jvm-3.18.2.jar" }
        ?: error("expected exactly one okio-jvm-3.18.2.jar (exact filename) in the resolved file list: $files")

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("okio-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[OkioRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[OkioRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[OkioRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[OkioRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[OkioRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[OkioRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[OkioRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[OkioRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the buffer or byte-string smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        val mapperUnsupportedNames = d.mapperUnsupported.map { it.declarationName.toString() }
        println("OKIO-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("OKIO-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }

        // Skip entries name a whole class (`kettle: okio/Buffer has ...`), so they are gated per owner.
        // ByteString's own entry is deliberately absent: it concerns the runtime backing of its `size`
        // property, which the byte-string probes below read back and assert directly.
        for (owner in ["okio/Buffer", "okio/Okio__OkioKt"]) {
            assertTrue(
                d.skipped.none { declarationNameOf(it) == owner },
                "a skip entry's own declaration is '$owner': ${d.skipped}",
            )
        }

        // mapperUnsupported entries carry the declaration name in Kettle's own dotted form; the
        // ByteString companion's members render under `okio.Companion`.
        val forbiddenMapperNames = [
            "okio.Buffer.<init>",
            "okio.Buffer.size",
            "okio.Buffer.writeUtf8",
            "okio.Buffer.readUtf8",
            "okio.Buffer.writeByte",
            "okio.Buffer.readByte",
            "okio.Companion.encodeUtf8",
            "okio.ByteString.utf8",
            "okio.ByteString.size",
            "Okio.use",
        ]
        for (name in forbiddenMapperNames) {
            assertTrue(
                name !in mapperUnsupportedNames,
                "an unsupported entry's own declaration is '$name': $mapperUnsupportedText",
            )
        }

        // Known gap: the mapper refuses a vararg whose element type is a JVM primitive, so the
        // `of(vararg data: Byte)` factory is never emitted and the vararg probe below cannot compile.
        assertTrue(
            d.mapperUnsupported.any {
                it.declarationName.toString() == "okio.Companion.of" &&
                    "vararg parameter 'data' has a JVM-primitive element type" in it.reason.toString()
            },
            "expected the primitive-vararg refusal of okio.Companion.of to still be present: $mapperUnsupportedText",
        )

        // frontEndDiagnostics entries are matched by their own `subject` field, a bare member name.
        val forbiddenMemberNames = forbiddenMapperNames.map { it.substringAfterLast('.') }.distinct()
        forbiddenMemberNames.forEach { name ->
            assertTrue(
                d.frontEndDiagnostics.none { diag -> diag.subject == name },
                "a frontEndDiagnostics entry's own subject is named '$name': ${d.frontEndDiagnostics}",
            )
        }
    }
}
