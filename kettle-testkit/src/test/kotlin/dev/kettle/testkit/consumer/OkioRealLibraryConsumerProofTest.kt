package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotContain
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `com.squareup.okio:okio-jvm:3.18.2` jar is derived through the REAL production
 * [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and executed on a
 * real JVM. Construct surface: a plain-constructed `Buffer` (write/read UTF-8, a single-byte round trip),
 * the `ByteString.Companion.encodeUtf8` factory, and the generic, non-reified `use<T, R>` extension against
 * a real `Closeable` `Buffer` receiver. `ByteString.Companion.of(vararg data: Byte)` is pinned as a known
 * gap: Kettle refuses a vararg whose element type is a JVM primitive. Zero `inline fun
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
            d.skipped.filter { declarationNameOf(it) == owner }.shouldBeEmpty()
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
            withClue("an unsupported entry's own declaration is '$name': $mapperUnsupportedText") {
                mapperUnsupportedNames shouldNotContain name
            }
        }

        // Known gap: the mapper refuses a vararg whose element type is a JVM primitive, so the
        // `of(vararg data: Byte)` factory is never emitted and the vararg probe below cannot compile.
        withClue("expected the primitive-vararg refusal of okio.Companion.of to still be present: $mapperUnsupportedText") {
            d.mapperUnsupported.shouldExist {
                it.declarationName.toString() == "okio.Companion.of" &&
                    "vararg parameter 'data' has a JVM-primitive element type" in it.reason.toString()
            }
        }

        // frontEndDiagnostics entries are matched by their own `subject` field, a bare member name.
        val forbiddenMemberNames = forbiddenMapperNames.map { it.substringAfterLast('.') }.distinct()
        forbiddenMemberNames.forEach { name ->
            d.frontEndDiagnostics.filter { diag -> diag.subject == name }.shouldBeEmpty()
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a plain-constructed Buffer writes and reads back UTF-8 text, with size reflecting the real write`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.okio
            import okio.Buffer

            object BufferProbe:
              def run: String =
                val b = new Buffer()
                b.writeUtf8("hello")
                val size = b.size
                val text = b.readUtf8()
                size.toString + "|" + text
        """.trimIndent()
        val outDir = tmp.resolve("out-buffer")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("BufferProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[OkioRealLibraryConsumerProofTest] BufferProbe compiler output:\n${result.output}")
        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.okio.BufferProbe",
            "run",
        )
        println("OKIO-E2E-1: $value")
        val parts = (value as String).split("|")
        withClue("Buffer.size after writeUtf8(\"hello\")") { parts[0] shouldBe "5" }
        withClue("Buffer.readUtf8() after writeUtf8(\"hello\")") { parts[1] shouldBe "hello" }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Buffer writeByte and readByte round-trips a single real byte value`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.okio
            import okio.Buffer

            object ByteProbe:
              def run: String =
                val b2 = new Buffer()
                b2.writeByte(65)
                val v = b2.readByte()
                v.toInt.toString
        """.trimIndent()
        val outDir = tmp.resolve("out-byte")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("ByteProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[OkioRealLibraryConsumerProofTest] ByteProbe compiler output:\n${result.output}")
        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.okio.ByteProbe",
            "run",
        )
        println("OKIO-E2E-2: $value")
        withClue("Buffer.readByte() after writeByte(65)") { value shouldBe "65" }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `ByteString Companion of with primitive vararg bytes does not resolve from Scala, a pinned known gap`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.okio
            import okio.ByteString

            object VarargProbe:
              def run: String =
                val bs = ByteString.of(72, 73)
                bs.utf8() + "|" + bs.size.toString
        """.trimIndent()
        val outDir = tmp.resolve("out-vararg")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("VarargProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[OkioRealLibraryConsumerProofTest] VarargProbe compiler output:\n${result.output}")
        println("OKIO-E2E-3: compile.success=${result.success}")

        // Known gap: the primitive-element vararg `of(vararg data: Byte)` is refused by the mapper and never
        // emitted, so only the non-vararg `of` overloads exist on the derived object and this call cannot
        // resolve. Pinned in place of the planned "HI" / 2 value assertions until the refusal is lifted.
        withClue("the vararg call compiled; replace this tripwire with the value assertions") {
            result.success.shouldBeFalse()
        }
        withClue("expected the missing-vararg-overload error\n\n${result.output}") {
            result.output shouldContain "None of the overloaded alternatives of method of in object ByteString"
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `ByteString Companion encodeUtf8 round-trips through utf8 with the real text`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.okio
            import okio.ByteString

            object EncodeProbe:
              def run: String =
                val bs2 = ByteString.encodeUtf8("test")
                bs2.utf8() + "|" + bs2.size.toString
        """.trimIndent()
        val outDir = tmp.resolve("out-encode")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("EncodeProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[OkioRealLibraryConsumerProofTest] EncodeProbe compiler output:\n${result.output}")
        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.okio.EncodeProbe",
            "run",
        )
        println("OKIO-E2E-4: $value")
        val parts = (value as String).split("|")
        withClue("ByteString.encodeUtf8(\"test\").utf8()") { parts[0] shouldBe "test" }
        withClue("ByteString.encodeUtf8(\"test\").size") { parts[1] shouldBe "4" }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the generic use extension runs its block against a real Closeable Buffer and returns the block's own value`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.okio
            import okio.Buffer
            import okio.use

            object UseProbe:
              def run: String =
                val b3 = new Buffer()
                val result = b3.use(b => { b.writeUtf8("x"); "done" })
                result
        """.trimIndent()
        val outDir = tmp.resolve("out-use")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("UseProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[OkioRealLibraryConsumerProofTest] UseProbe compiler output:\n${result.output}")
        withClue("expected -Werror compile to succeed\n\n${result.output}") {
            result.success.shouldBeTrue()
        }

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.okio.UseProbe",
            "run",
        )
        println("OKIO-E2E-5: $value")
        withClue("use(buffer) { ... } must return the block's own value") { value shouldBe "done" }
    }
}
