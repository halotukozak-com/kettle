package dev.kettle.testkit.consumer

import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * Proves that a hand-built derived jar -- the plain-kotlinc toy's own `.class` files patched with a
 * matching `TASTY` attribute, plus generated `.tasty`, plus runtime-backing classes -- resolves in real
 * scalac and a `-Werror` Scala 3 consumer executes a concrete value against it.
 *
 * The matrix is single-leg (3.9.0; see `gradle.properties`'s `kettleScalaLtsVersion`/
 * `kettleScalaLatestVersion`). Notes below about Scala 3.3.8 record a measured finding outside the matrix,
 * not a checked behavior.
 *
 * Also carries three negative controls: a mismatched TASTY UUID produces a loud dotty failure under
 * `-Werror`; a bare `.tasty` with no attributed sibling `.class` never rung-3-executes; and the original
 * toy jar must not be present ahead of the derived jar on the classpath (delivery is substitution, never
 * prepending).
 */
class ConsumerJarProofTest {
    private fun derivedJar(tmp: Path) = DerivedJarAssembler
        .assembleReporting(
            plainJar = ConsumerJarOracle.toyFixtureJar,
            module = ToyKModule.TOY_MODULE,
            workRoot = tmp,
            outJar = tmp.resolve("toy-derived.jar"),
        ).result

    /** Writes a fresh jar at [out] containing exactly [entries] (name -> bytes), deterministically. */
    private fun writeJar(out: Path, entries: Map<String, ByteArray>) {
        Files.createDirectories(out.parent)
        ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
            for (name in entries.keys.sorted()) {
                val entry = ZipEntry(name)
                entry.time = 0L
                zos.putNextEntry(entry)
                zos.write(entries.getValue(name))
                zos.closeEntry()
            }
        }
    }

    /** [source]'s own entries, with every name in [replacements] overwritten by its new bytes. */
    private fun rewriteJar(
        source: Path,
        replacements: Map<String, ByteArray>,
        out: Path,
    ) {
        val original = ZipFile(source.toFile()).use { zip ->
            zip.files().associate { entry -> entry.name to zip.getBytes(entry)!! }
        }
        writeJar(out, original + replacements)
    }

    /** Replaces the FIRST occurrence of [needle] in [haystack] with [replacement] (same length). */
    private fun replaceBytesOnce(
        haystack: ByteArray,
        needle: ByteArray,
        replacement: ByteArray,
    ): ByteArray {
        require(needle.size == replacement.size)
        val start = (0..haystack.size - needle.size).firstOrNull { i ->
            needle.indices.all { j -> haystack[i + j] == needle[j] }
        } ?: error("needle not found in haystack (${needle.size} bytes)")
        return haystack.copyOf().also { out ->
            replacement.copyInto(out, destinationOffset = start)
        }
    }

    @Test
    fun `a Scala 3 consumer compiles -Werror and executes against the derived jar`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        val src = """
            package kettle.consumer
            import kettle.sample.Point
            import kettle.sample.Box
            object Consumer {
              def run(): Int = {
                val p = new Point(1, 2)
                val b = new Box[Int](40)
                p.x + p.sum() + b.value
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTrips(
                mapOf("Consumer.scala" to src),
                tmp.resolve("out"),
                derived,
                "kettle.consumer.Consumer",
                "run",
                44,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "Blocker A rung-3 proof FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue("expected 1 + 3 + 40 == 44 on Scala ${ScalaOracle.scalaVersion}") {
            value shouldBe 44
        }
    }

    @Test
    fun `runtime backing skipped nothing for the toy`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        derived.skipped.shouldBeEmpty()
    }

    @Test
    fun `the generated TASTY, not the Java shape, is what scalac resolved`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        // Against the erased Java shape (getValue(): Object), this would not typecheck at all -- a
        // genuine discriminator that the consumer read real Scala 3 TASTY, not Java interop.
        val src = """
            package kettle.consumer
            import kettle.sample.Box
            object TastyShapeConsumer {
              def run(): Int = {
                val b: Box[Int] = new Box[Int](7)
                val v: Int = b.value
                v
              }
            }
        """.trimIndent()
        val value = ConsumerJarOracle.assertRoundTrips(
            mapOf("TastyShapeConsumer.scala" to src),
            tmp.resolve("out"),
            derived,
            "kettle.consumer.TastyShapeConsumer",
            "run",
            7,
        )
        value shouldBe 7
    }

    private val fieldShapeSrc = """
        package kettle.consumer
        import kettle.sample.Point
        object FieldShapeConsumer {
          def run(): Int = {
            val p = new Point(1, 2)
            p.x
          }
        }
    """.trimIndent()

    @Test
    fun `a mismatched TASTY UUID produces the loud dotty error`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        val pointClassBytes = requireNotNull(ZipFile(derived.derivedJar.toFile()).getBytes("kettle/sample/Point.class"))
        val pointTastyBytes = requireNotNull(ZipFile(derived.derivedJar.toFile()).getBytes("kettle/sample/Point.tasty"))
        val realUuid = TastyAttributionPass.uuidOf(pointTastyBytes)
        val corruptedUuid = ByteArray(16) { i -> (realUuid[i].toInt() xor 0xFF).toByte() }
        val corruptedClassBytes = replaceBytesOnce(pointClassBytes, realUuid, corruptedUuid)

        val corruptedJar = tmp.resolve("toy-derived-corrupted.jar")
        rewriteJar(derived.derivedJar, mapOf("kettle/sample/Point.class" to corruptedClassBytes), corruptedJar)

        val result = ConsumerJarOracle.compileAgainst(
            mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
            tmp.resolve("out"),
            classpath = [corruptedJar],
        )
        withClue("expected a mismatched TASTY UUID to fail compilation under -Werror") {
            result.success.shouldBeFalse()
        }

        // Real dotty does not say "UUID ... does not match" -- it reports the class/tasty pair as "out of
        // sync" as a warning ("Loaded TASTy file. Try cleaning the project to fix this issue"), promoted to
        // a hard failure only because ConsumerJarOracle's default options include -Werror. Without -Werror
        // this would silently load the stale/mismatched .tasty anyway -- exactly why -Werror is this
        // harness's default, not a cosmetic choice. Per-leg-tolerant regex, not an exact string (dotty's
        // wording is not pinned across every 3.x point release).
        val uuidMismatchRegex = Regex("(?i)out of sync with its tasty file|tasty.*uuid|uuid.*(does not match|mismatch)")
        withClue(
            "expected the observed error to mention the class/tasty pair being out of sync on Scala " +
                "${ScalaOracle.scalaVersion}, got:\n${result.output}",
        ) {
            result.output shouldContain uuidMismatchRegex
        }
        println("[CSPIKE-01] UUID-mismatch error on ${ScalaOracle.scalaVersion}:\n${result.output}")
    }

    /**
     * A bare `.tasty` with no TASTY-attributed sibling `.class` -- no runtime backing, no forwarders.
     *
     * Scala 3.3.8 (outside the matrix) silently ignores a bare `.tasty` at compile time, so `p.x` fails to
     * typecheck. On 3.8.4/3.9.0, `p.x` compiles against a bare `.tasty`, with or without a sibling `.class`:
     * dotty resolves a standalone `.tasty` on the compile-time classpath, which 3.3.8 does not.
     *
     * The reason a derived jar is still mandatory regardless: rung-3 execution always fails against a bare
     * `.tasty`. Real JVM execution throws `NoSuchMethodError: kettle.sample.Point.x()` (no
     * `PlainAccessorRuntimeBacking`-added accessor exists on the untouched `.class`) -- exactly the class
     * of gap rung-3 discipline exists to catch, since typecheck-only success would have hidden it
     * completely.
     */
    @Test
    fun `a bare tasty with no TASTY attribute on its sibling class never rung-3-executes`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        val pointTastyBytes = requireNotNull(ZipFile(derived.derivedJar.toFile()).getBytes("kettle/sample/Point.tasty"))
        val unpatchedPointClassBytes =
            requireNotNull(ZipFile(ConsumerJarOracle.toyFixtureJar.toFile()).getBytes("kettle/sample/Point.class"))
        withClue("test setup bug: the toy fixture's own Point.class should never carry a TASTY attribute") {
            unpatchedPointClassBytes.toString(Charsets.ISO_8859_1) shouldNotContain "TASTY"
        }

        val bareJar = tmp.resolve("bare-tasty.jar")
        writeJar(
            bareJar,
            mapOf(
                "kettle/sample/Point.class" to unpatchedPointClassBytes,
                "kettle/sample/Point.tasty" to pointTastyBytes,
            ),
        )

        val fieldResult = ConsumerJarOracle.compileAgainst(
            mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
            tmp.resolve("out-field"),
            classpath = [bareJar],
        )
        println(
            "[CSPIKE-01] bare .tasty (unattributed sibling .class present) COMPILE-time result on " +
                "${ScalaOracle.scalaVersion}: success=${fieldResult.success}\n${fieldResult.output}",
        )
        check(ScalaOracle.scalaVersion == "3.9.0") {
            "unexpected Scala version ${ScalaOracle.scalaVersion} -- possible matrix-leg mix-up"
        }
        withClue(
            "MEASURED divergence from the former 3.3.8 leg, RE-CONFIRMED from 3.8.4: expected p.x to " +
                "actually COMPILE against a bare .tasty (the standalone-.tasty COMPILE-time mode first " +
                "measured on 3.8.4 survives into 3.9.0) -- got:\n${fieldResult.output}",
        ) {
            fieldResult.success.shouldBeTrue()
        }

        // Regardless of the compile-time leg divergence above: if it compiled, RUNG-3 EXECUTION must still
        // fail -- no PlainAccessorRuntimeBacking-added x() accessor exists on the untouched .class.
        if (fieldResult.success) {
            val thrown = runCatching {
                ScalaOracle.invokeObjectMethod(
                    [fieldResult.outDir, bareJar],
                    "kettle.consumer.FieldShapeConsumer",
                    "run",
                )
            }
            withClue(
                "expected RUNG-3 EXECUTION to fail against a bare .tasty with an unattributed, unbacked " +
                    "sibling .class on ${ScalaOracle.scalaVersion} -- it must never silently return a value",
            ) {
                thrown.isFailure.shouldBeTrue()
            }
            val cause = thrown.exceptionOrNull()?.cause
            println("[CSPIKE-01] bare .tasty EXECUTION on ${ScalaOracle.scalaVersion} threw: $cause")
            withClue(
                "expected a NoSuchMethodError (missing runtime-backed accessor) on ${ScalaOracle.scalaVersion}, got: $cause",
            ) {
                (cause is NoSuchMethodError || cause is NoClassDefFoundError).shouldBeTrue()
            }
        }

        // The Java-interop shape (getX(), real on the unpatched .class): once the .tasty resolves on
        // 3.8.4/3.9.0, it eclipses the class's real Java-interop shape entirely at compile time --
        // `getX` is no longer visible either, because ToyKModule's own TASTY never declared it.
        val javaShapeSrc = """
            package kettle.consumer
            import kettle.sample.Point
            object JavaShapeConsumer {
              def run(): Int = {
                val p = new Point(1, 2)
                p.getX() + p.sum()
              }
            }
        """.trimIndent()
        val javaShapeResult = ConsumerJarOracle.compileAgainst(
            mapOf("JavaShapeConsumer.scala" to javaShapeSrc),
            tmp.resolve("out-getter"),
            classpath = [bareJar],
        )
        println(
            "[CSPIKE-01] bare .tasty Java-interop-shape (getX()) COMPILE-time result on " +
                "${ScalaOracle.scalaVersion}: success=${javaShapeResult.success}\n${javaShapeResult.output}",
        )
        check(ScalaOracle.scalaVersion == "3.9.0") {
            "unexpected Scala version ${ScalaOracle.scalaVersion} -- possible matrix-leg mix-up"
        }
        withClue(
            "MEASURED divergence from the former 3.3.8 leg, RE-CONFIRMED from 3.8.4: expected " +
                "p.getX() to FAIL to compile against a bare .tasty on 3.9.0 -- once the .tasty " +
                "resolves, it eclipses the real .class's own Java-interop shape entirely (ToyKModule's " +
                "own TASTY never declared getX) -- got:\n${javaShapeResult.output}",
        ) {
            javaShapeResult.success.shouldBeFalse()
        }

        // A narrower question than the implicit default-resolution behaviour above: does 3.9.0 advertise a
        // named CLI flag for classpath-level tasty resolution (distinct from the known single-file
        // `-from-tasty` compile mode)? Reuses ScalaOracle.compile's own -help pass-through.
        if (ScalaOracle.scalaVersion == "3.9.0") {
            val helpResult = ScalaOracle.compile(
                mapOf("Nothing0.scala" to "object Nothing0"),
                tmp.resolve("help-out"),
                options = ["-help"],
            )
            if (helpResult.output.isBlank()) {
                println(
                    "[CSPIKE-01] 3.9.0: -help produced no captured compiler output through ScalaOracle; " +
                        "falling back to this test's own behavioural result (measured above: compile-time " +
                        "resolution exists implicitly, execution always fails) as the standalone-.tasty-mode " +
                        "evidence -- textual flag scan unavailable.",
                )
            } else {
                val flagRegex = Regex("-Y?from-tasty|-Ytasty-(classpath|reader)")
                val matches = flagRegex
                    .findAll(helpResult.output)
                    .map { it.value }
                    .distinct()
                    .toList()
                val classpathModeFlags = matches.filterNot { it == "-from-tasty" }
                withClue(
                    "found what looks like a NAMED classpath-level tasty-resolution flag on 3.9.0: " +
                        "$classpathModeFlags -- -help output:\n${helpResult.output}",
                ) {
                    classpathModeFlags.shouldBeEmpty()
                }
                println(
                    "[CSPIKE-01] 3.9.0 -help output scanned for a standalone-.tasty classpath-resolution " +
                        "flag; all matches (informational, includes the known -from-tasty COMPILE mode): $matches",
                )
            }
        }
    }

    @Test
    fun `with the original jar first the derived jar loses — delivery must be substitution`(
        @TempDir tmp: Path,
    ) {
        // Justification for delivering by dependency substitution, not prepending: first-wins classpath
        // resolution means an un-attributed original .class always beats an attributed derived one.
        val derived = derivedJar(tmp)

        val withOriginalFirst = ConsumerJarOracle.compileAgainst(
            mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
            tmp.resolve("out-original-first"),
            classpath = [ConsumerJarOracle.toyFixtureJar, derived.derivedJar],
        )
        withClue(
            "expected the derived jar to LOSE when the original toy jar precedes it on the classpath -- " +
                "got:\n${withOriginalFirst.output}",
        ) {
            withOriginalFirst.success.shouldBeFalse()
        }

        val derivedOnly = ConsumerJarOracle.compile(
            mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
            tmp.resolve("out-derived-only"),
            derived,
        )
        withClue(
            "expected p.x to compile with ONLY the derived jar on the classpath -- got:\n${derivedOnly.output}",
        ) {
            derivedOnly.success.shouldBeTrue()
        }
    }
}
