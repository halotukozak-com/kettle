package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldNotCompile
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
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
 * The oracle version is the matrix leg (see `gradle.properties`'s `kettleScalaLtsVersion`/
 * `kettleScalaLatestVersion`); version-dependent compile-time outcomes are asserted on both sides of the
 * Scala 3.8 line.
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
            zip.files().associate { entry -> entry.name to zip.getBytes(entry).shouldNotBeNull() }
        }
        writeJar(out, original + replacements)
    }

    /** Replaces the FIRST occurrence of [needle] in [haystack] with [replacement] (same length). */
    private fun replaceBytesOnce(
        haystack: ByteArray,
        needle: ByteArray,
        replacement: ByteArray,
    ): ByteArray {
        needle shouldHaveSize replacement.size
        val start = withClue({ "needle not found in haystack (${needle.size} bytes)" }) {
            (0..haystack.size - needle.size)
                .firstOrNull { i ->
                    needle.indices.all { j -> haystack[i + j] == needle[j] }
                }.shouldNotBeNull()
        }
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
        val pointClassBytes =
            ZipFile(derived.derivedJar.toFile()).getBytes("kettle/sample/Point.class").shouldNotBeNull()
        val pointTastyBytes =
            ZipFile(derived.derivedJar.toFile()).getBytes("kettle/sample/Point.tasty").shouldNotBeNull()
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
        result.shouldNotCompile()

        // Real dotty does not say "UUID ... does not match" -- it reports the class/tasty pair as "out of
        // sync" as a warning ("Loaded TASTy file. Try cleaning the project to fix this issue"), promoted to
        // a hard failure only because ConsumerJarOracle's default options include -Werror. Without -Werror
        // this would silently load the stale/mismatched .tasty anyway -- exactly why -Werror is this
        // harness's default, not a cosmetic choice. Per-leg-tolerant regex, not an exact string (dotty's
        // wording is not pinned across every 3.x point release).
        val uuidMismatchRegex = Regex("(?i)out of sync with its tasty file|tasty.*uuid|uuid.*(does not match|mismatch)")
        result.output shouldContain uuidMismatchRegex
        println("[CSPIKE-01] UUID-mismatch error on ${ScalaOracle.scalaVersion}:\n${result.output}")
    }

    /**
     * A bare `.tasty` with no TASTY-attributed sibling `.class` -- no runtime backing, no forwarders.
     *
     * Scala 3.3.x silently ignores a bare `.tasty` at compile time, so `p.x` fails to typecheck. From 3.8 on,
     * `p.x` compiles against a bare `.tasty`, with or without a sibling `.class`: dotty resolves a
     * standalone `.tasty` on the compile-time classpath, which 3.3.x does not.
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
        val pointTastyBytes =
            ZipFile(derived.derivedJar.toFile()).getBytes("kettle/sample/Point.tasty").shouldNotBeNull()
        val unpatchedPointClassBytes =
            ZipFile(ConsumerJarOracle.toyFixtureJar.toFile()).getBytes("kettle/sample/Point.class").shouldNotBeNull()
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

        val resolvesBareTasty = ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 8)
        val fieldResult = ConsumerJarOracle.compileAgainst(
            mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
            tmp.resolve("out-field"),
            classpath = [bareJar],
        )
        println(
            "[CSPIKE-01] bare .tasty (unattributed sibling .class present) COMPILE-time result on " +
                "${ScalaOracle.scalaVersion}: success=${fieldResult.success}\n${fieldResult.output}",
        )
        withClue(
            "expected p.x to ${if (resolvesBareTasty) "COMPILE" else "FAIL to compile"} against a bare .tasty " +
                "on ${ScalaOracle.scalaVersion} (standalone-.tasty compile-time resolution exists from Scala 3.8) " +
                "-- got:\n${fieldResult.output}",
        ) {
            fieldResult.success shouldBe resolvesBareTasty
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
        withClue(
            "expected p.getX() to ${if (resolvesBareTasty) "FAIL to compile" else "COMPILE"} against a bare " +
                ".tasty on ${ScalaOracle.scalaVersion}: once the .tasty resolves it eclipses the real .class's " +
                "own Java-interop shape (ToyKModule's own TASTY never declared getX); before Scala 3.8 the " +
                ".tasty is ignored and the .class shape stays visible -- got:\n${javaShapeResult.output}",
        ) {
            javaShapeResult.success shouldBe !resolvesBareTasty
        }

        // A narrower question than the implicit default-resolution behaviour above: does the oracle advertise a
        // named CLI flag for classpath-level tasty resolution (distinct from the known single-file
        // `-from-tasty` compile mode)? Reuses ScalaOracle.compile's own -help pass-through.
        run {
            val helpResult = ScalaOracle.compile(
                mapOf("Nothing0.scala" to "object Nothing0"),
                tmp.resolve("help-out"),
                options = ["-help"],
            )
            if (helpResult.output.isBlank()) {
                println(
                    "[CSPIKE-01] ${ScalaOracle.scalaVersion}: -help produced no captured compiler output through " +
                        "ScalaOracle; " +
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
                    "found what looks like a NAMED classpath-level tasty-resolution flag on " +
                        "${ScalaOracle.scalaVersion}: " +
                        "$classpathModeFlags -- -help output:\n${helpResult.output}",
                ) {
                    classpathModeFlags.shouldBeEmpty()
                }
                println(
                    "[CSPIKE-01] ${ScalaOracle.scalaVersion} -help output scanned for a standalone-.tasty " +
                        "classpath-resolution " +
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
        withOriginalFirst.shouldNotCompile()

        val derivedOnly = ConsumerJarOracle.compile(
            mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
            tmp.resolve("out-derived-only"),
            derived,
        )
        derivedOnly.shouldCompile()
    }
}
