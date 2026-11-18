package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2` jar is derived through the REAL
 * production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and
 * executed on a real JVM. Exercises `kotlinx.io.Buffer`'s plain-constructor read/write byte idiom, its real
 * `operator fun get(long)` indexed-access operator overload (never exercised through Kettle against a
 * published library before this proof), and the top-level `kotlinx.io.Utf8Kt` string read/write facade.
 *
 * This is the most construct-thin candidate of its sweep: the headline `Buffer`/`Utf8Kt`/`CoreKt` surface
 * is largely monomorphic, with no `sealed`/`data`/`enum`/`vararg`/`suspend`/`companion`/`valueClass`
 * construct found on the inspected members, so the honest planned assertion count sits at the floor's base
 * 4 plus 1, not near the hard cap.
 */
class KotlinxIoCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.kotlinxIoCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.kotlinxIoCoreJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one kotlinx-io-core-jvm-0.9.2.jar (exact filename) in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString() == "kotlinx-io-core-jvm-0.9.2.jar" }.shouldNotBeNull()
    }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotlinx-io-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine("[KotlinxIoCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("[KotlinxIoCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotlinxIoCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotlinxIoCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotlinxIoCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KotlinxIoCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotlinxIoCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KotlinxIoCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the I-O-primitive smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        // Every member the Scala probes below call. If any of these shows up in d.skipped,
        // d.frontEndDiagnostics, or a rendered d.mapperUnsupported entry, that call site is a gap pinned
        // as a tripwire assertion in its own test, not fixed here.
        val forbiddenDeclarations = [
            "kotlinx/io/Buffer.<init>",
            "kotlinx/io/Buffer.writeByte",
            "kotlinx/io/Buffer.readByte",
            "kotlinx/io/Buffer.get",
            "kotlinx/io/Buffer.exhausted",
            "kotlinx/io/Buffer.getSize",
            "kotlinx/io/Utf8Kt.writeString",
            "kotlinx/io/Utf8Kt.readString",
        ]
        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        val mapperUnsupportedNames = d.mapperUnsupported.map { it.declarationName.toString() }
        println("KOTLINX-IO-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTLINX-IO-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }
        forbiddenDeclarations.forAll { fqn ->
            d.skipped.filter { declarationNameOf(it) == fqn }.shouldBeEmpty()
        }

        // Skip entries of a whole class are class-qualified, so they are gated per owner as well.
        val forbiddenSkipOwners = ["kotlinx/io/Buffer", "kotlinx/io/Utf8Kt"]
        forbiddenSkipOwners.forAll { owner ->
            d.skipped.filter { declarationNameOf(it) == owner }.shouldBeEmpty()
        }

        // Unsupported entries carry Kettle's dotted declaration name; the class-level sealed-hierarchy
        // entries are named for the sealed type itself.
        val forbiddenOwners = ["kotlinx.io.Buffer", "kotlinx.io.Utf8Kt"]
        forbiddenOwners.forAll { owner ->
            mapperUnsupportedNames.filter { it == owner || it.startsWith("$owner.") }.shouldBeEmpty()
        }
        // 2026-11-12: Sink, Source and FileSystem (sealed with non-public children) were refused here before
        // the hidden-child lift; they now derive, so the whole module reports no refusal.
        withClue("kotlinx-io-core derives without any mapper refusal") {
            mapperUnsupportedNames.shouldBeEmpty()
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a plain-constructed Buffer writes and reads back a single real byte, then reports itself exhausted`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinxio
            import kotlinx.io.Buffer

            object ByteProbe {
              def run: String = {
                val buf = Buffer()
                buf.writeByte(65)
                val b = buf.readByte()
                val empty = buf.exhausted()
                b.toInt.toString + "|" + empty.toString
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-byte")
        val result = ConsumerJarOracle.compileAgainst(mapOf("ByteProbe.scala" to src), outDir, listOf(d.jar) + siblings)
        println("[KotlinxIoCoreRealLibraryConsumerProofTest] ByteProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinxio.ByteProbe",
            "run",
        )
        println("KOTLINX-IO-E2E-1: $value")
        value shouldEqual "65|true"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Buffer's real operator fun get(long) peeks a byte by index without consuming it, leaving size unchanged`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinxio
            import kotlinx.io.Buffer

            // Kotlin's `operator fun get(index: Long): Byte` compiles to a plain `get` method; Kettle's
            // operator alias forwarder exposes it under Scala 3's own fixed indexed-access name, so the
            // real call site is apply-sugar over that forwarder, not a literal `.get(...)` call.
            object IndexProbe {
              def run: String = {
                val buf2 = Buffer()
                buf2.writeByte(10)
                buf2.writeByte(20)
                val first = buf2(0)
                val sizeAfter = buf2.size
                first.toString + "|" + sizeAfter.toString
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-index")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("IndexProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotlinxIoCoreRealLibraryConsumerProofTest] IndexProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinxio.IndexProbe",
            "run",
        )
        println("KOTLINX-IO-E2E-2: $value")
        value shouldEqual "10|2"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `Utf8Kt's writeString readString round-trips real text through a Buffer`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotlinxio
            import kotlinx.io.Buffer
            import kotlinx.io.writeString
            import kotlinx.io.readString

            // Both are real Kotlin extension functions (receiver Sink/Buffer), so the real call site is
            // Scala 3 dot-syntax over the imported extension method, not a static facade call.
            object Utf8Probe {
              def run: String = {
                val buf3 = Buffer()
                buf3.writeString("hi", 0, 2)
                buf3.readString()
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-utf8")
        val result = ConsumerJarOracle.compileAgainst(mapOf("Utf8Probe.scala" to src), outDir, listOf(d.jar) + siblings)
        println("[KotlinxIoCoreRealLibraryConsumerProofTest] Utf8Probe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotlinxio.Utf8Probe",
            "run",
        )
        println("KOTLINX-IO-E2E-3: $value")
        value shouldEqual "hi"
    }
}
