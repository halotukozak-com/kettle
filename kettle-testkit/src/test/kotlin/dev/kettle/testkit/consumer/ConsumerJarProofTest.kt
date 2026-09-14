package dev.kettle.testkit.consumer

import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.BufferedOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * **Blocker A (CSPIKE-01(a)) — the single most load-bearing measurement of the entire v1.2 milestone.**
 *
 * Proves that a hand-built derived jar — the plain-kotlinc toy's own `.class` files patched with a
 * matching `TASTY` attribute, plus generated `.tasty`, plus runtime-backing classes — resolves in real
 * scalac and a `-Werror` Scala 3 consumer EXECUTES a concrete value against it.
 *
 * Must be run on BOTH Scala 3 matrix legs (3.3.8 and, as of Phase 35, 3.9.0) INDEPENDENTLY. A per-leg
 * divergence is a reportable ADJUST-SCOPE finding for 19-04 (or, on the current matrix, 35-05) to write
 * into the verdict — never something to paper over or work around here.
 *
 * Also carries the three negative controls that make Blocker A falsifiable rather than merely
 * demonstrated: a mismatched TASTY UUID produces a loud dotty failure under `-Werror`; a bare `.tasty`
 * with no attributed sibling `.class` never RUNG-3-EXECUTES on either leg, though — a genuine, MEASURED
 * per-leg divergence from the research assumption — it does actually COMPILE on 3.8.4 (and, re-measured
 * and confirmed identical on 3.9.0, Phase 35 / 2026-09-12), just not on 3.3.8; and the original toy jar
 * must NOT be present ahead of the derived jar on the classpath (delivery is substitution, never
 * prepending).
 */
class ConsumerJarProofTest {
    private fun derivedJar(tmp: Path) = DerivedJarAssembler.assemble(
        plainJar = ConsumerJarOracle.toyFixtureJar,
        module = ToyKModule.TOY_MODULE,
        workRoot = tmp,
        outJar = tmp.resolve("toy-derived.jar"),
    )

    private fun readEntry(jar: Path, name: String): ByteArray? = ZipFile(jar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: return null
        zip.getInputStream(entry).use { it.readBytes() }
    }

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
        val original =
            ZipFile(source.toFile()).use { zip ->
                zip
                    .entries()
                    .asSequence()
                    .filterNot { it.isDirectory }
                    .associate { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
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
        val start =
            (0..haystack.size - needle.size).firstOrNull { i ->
                (0 until needle.size).all { j -> haystack[i + j] == needle[j] }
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
        val src =
            """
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
        val value =
            try {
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
        assertEquals(44, value, "expected 1 + 3 + 40 == 44 on Scala ${ScalaOracle.scalaVersion}")
    }

    @Test
    fun `runtime backing skipped nothing for the toy`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        assertTrue(derived.skipped.isEmpty(), "expected no runtime-backing skips, got: ${derived.skipped}")
    }

    @Test
    fun `the generated TASTY, not the Java shape, is what scalac resolved`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        // Against the erased Java shape (getValue(): Object), this would not typecheck at all -- a
        // genuine discriminator that the CONSUMER read real Scala 3 TASTY, not Java interop.
        val src =
            """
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
        val value =
            ConsumerJarOracle.assertRoundTrips(
                mapOf("TastyShapeConsumer.scala" to src),
                tmp.resolve("out"),
                derived,
                "kettle.consumer.TastyShapeConsumer",
                "run",
                7,
            )
        assertEquals(7, value)
    }

    private val fieldShapeSrc =
        """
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
        val pointClassBytes = requireNotNull(readEntry(derived.derivedJar, "kettle/sample/Point.class"))
        val pointTastyBytes = requireNotNull(readEntry(derived.derivedJar, "kettle/sample/Point.tasty"))
        val realUuid = TastyAttributionPass.uuidOf(pointTastyBytes)
        val corruptedUuid = ByteArray(16) { i -> (realUuid[i].toInt() xor 0xFF).toByte() }
        val corruptedClassBytes = replaceBytesOnce(pointClassBytes, realUuid, corruptedUuid)

        val corruptedJar = tmp.resolve("toy-derived-corrupted.jar")
        rewriteJar(derived.derivedJar, mapOf("kettle/sample/Point.class" to corruptedClassBytes), corruptedJar)

        val result =
            ConsumerJarOracle.compileAgainst(
                mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
                tmp.resolve("out"),
                classpath = listOf(corruptedJar),
            )
        assertFalse(result.success, "expected a mismatched TASTY UUID to fail compilation under -Werror")

        // MEASURED (not the wording 19-RESEARCH.md assumed): real dotty does not say "UUID ... does not
        // match" -- it reports the class/tasty pair as "out of sync" as a WARNING ("Loaded TASTy file. Try
        // cleaning the project to fix this issue"), promoted to a hard failure only because
        // ConsumerJarOracle's default options include -Werror. Without -Werror this would silently load the
        // stale/mismatched .tasty anyway -- exactly why -Werror is this harness's default, not a cosmetic
        // choice. Per-leg-tolerant regex, not an exact string (dotty's wording is not pinned across every
        // 3.x point release).
        val uuidMismatchRegex = Regex("(?i)out of sync with its tasty file|tasty.*uuid|uuid.*(does not match|mismatch)")
        assertTrue(
            uuidMismatchRegex.containsMatchIn(result.output),
            "expected the observed error to mention the class/tasty pair being out of sync on Scala " +
                "${ScalaOracle.scalaVersion}, got:\n${result.output}",
        )
        // Recorded verbatim (per 19-02-PLAN.md's <output> instructions) for 19-04's verdict.
        println("[CSPIKE-01] UUID-mismatch error on ${ScalaOracle.scalaVersion}:\n${result.output}")
    }

    /**
     * A bare `.tasty` with no TASTY-attributed sibling `.class` — no runtime backing, no forwarders.
     *
     * **MEASURED per-leg divergence from 19-RESEARCH.md's assumed rule (Pitfall 3), recorded verbatim for
     * 19-04's verdict, not papered over:**
     * - **3.3.8**: matches the original 02-01 ground truth exactly — a bare `.tasty` (with or without an
     *   unattributed sibling `.class`) is silently ignored at COMPILE time; `p.x` fails to typecheck at all.
     * - **3.8.4**: does NOT match that assumption — `p.x` actually COMPILES against a bare `.tasty`, with
     *   or even WITHOUT any sibling `.class` present at all. Real dotty 3.8.4 has some form of
     *   standalone-`.tasty` COMPILE-time classpath resolution that 3.3.8 and 19-RESEARCH.md's citation of
     *   `ClassfileParser.scala` did not anticipate.
     *
     * **What holds on BOTH legs regardless — the reason a derived jar is still mandatory:** RUNG-3
     * EXECUTION always fails against a bare `.tasty`. On 3.3.8 it never even compiles. On 3.8.4, where it
     * DOES compile, real JVM execution throws `NoSuchMethodError: kettle.sample.Point.x()` (no
     * `PlainAccessorRuntimeBacking`-added accessor exists on the untouched `.class`) — exactly the class of
     * gap this project's rung-3 discipline exists to catch, since typecheck-only success would have hidden
     * it completely. This is the real, falsifiable answer to "is a derived jar required": yes, for
     * execution, unconditionally — even though the compile-time-only question turns out to be leg-specific.
     */
    @Test
    fun `a bare tasty with no TASTY attribute on its sibling class never rung-3-executes`(
        @TempDir tmp: Path,
    ) {
        val derived = derivedJar(tmp)
        val pointTastyBytes = requireNotNull(readEntry(derived.derivedJar, "kettle/sample/Point.tasty"))
        val unpatchedPointClassBytes =
            requireNotNull(readEntry(ConsumerJarOracle.toyFixtureJar, "kettle/sample/Point.class"))
        assertFalse(
            String(unpatchedPointClassBytes, Charsets.ISO_8859_1).contains("TASTY"),
            "test setup bug: the toy fixture's own Point.class should never carry a TASTY attribute",
        )

        val bareJar = tmp.resolve("bare-tasty.jar")
        writeJar(
            bareJar,
            mapOf(
                "kettle/sample/Point.class" to unpatchedPointClassBytes,
                "kettle/sample/Point.tasty" to pointTastyBytes,
            ),
        )

        val fieldResult =
            ConsumerJarOracle.compileAgainst(
                mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
                tmp.resolve("out-field"),
                classpath = listOf(bareJar),
            )
        println(
            "[CSPIKE-01] bare .tasty (unattributed sibling .class present) COMPILE-time result on " +
                "${ScalaOracle.scalaVersion}: success=${fieldResult.success}\n${fieldResult.output}",
        )
        when (ScalaOracle.scalaVersion) {
            "3.3.8" -> {
                assertFalse(
                    fieldResult.success,
                    "expected p.x to fail to COMPILE against a bare .tasty on 3.3.8 (matches 02-01 ground " +
                        "truth) -- got:\n${fieldResult.output}",
                )
            }

            "3.9.0" -> {
                assertTrue(
                    fieldResult.success,
                    "MEASURED 3.9.0 divergence from 3.3.8/19-RESEARCH.md, RE-CONFIRMED from 3.8.4 (Phase " +
                        "35 / 2026-09-12): expected p.x to actually COMPILE against a bare .tasty (the " +
                        "standalone-.tasty COMPILE-time mode first measured on 3.8.4 survives into 3.9.0) -- " +
                        "got:\n${fieldResult.output}",
                )
            }

            else -> {
                error("unexpected Scala version ${ScalaOracle.scalaVersion} -- possible matrix-leg mix-up")
            }
        }

        // Regardless of the compile-time leg divergence above: if it compiled, RUNG-3 EXECUTION must still
        // fail -- no PlainAccessorRuntimeBacking-added x() accessor exists on the untouched .class.
        if (fieldResult.success) {
            val thrown =
                runCatching {
                    ScalaOracle.invokeObjectMethod(
                        listOf(fieldResult.outDir, bareJar),
                        "kettle.consumer.FieldShapeConsumer",
                        "run",
                    )
                }
            assertTrue(
                thrown.isFailure,
                "expected RUNG-3 EXECUTION to fail against a bare .tasty with an unattributed, unbacked " +
                    "sibling .class on ${ScalaOracle.scalaVersion} -- it must never silently return a value",
            )
            val cause = thrown.exceptionOrNull()?.cause
            println("[CSPIKE-01] bare .tasty EXECUTION on ${ScalaOracle.scalaVersion} threw: $cause")
            assertTrue(
                cause is NoSuchMethodError || cause is NoClassDefFoundError,
                "expected a NoSuchMethodError (missing runtime-backed accessor) on ${ScalaOracle.scalaVersion}, got: $cause",
            )
        }

        // MEASURED (a SECOND, larger divergence found by this same test): the Java-interop shape (getX(),
        // real on the unpatched .class) compiles and executes on 3.3.8 -- exactly as expected, since 3.3.8
        // ignores the bare .tasty entirely and parses the class as plain Java. On 3.8.4, once the .tasty is
        // resolved (measured above), it ECLIPSES the class's real Java-interop shape ENTIRELY at compile
        // time -- `getX` is no longer visible either, because ToyKModule's own TASTY never declared it.
        // Recorded verbatim; not forced to agree with 3.3.8.
        val javaShapeSrc =
            """
            package kettle.consumer
            import kettle.sample.Point
            object JavaShapeConsumer {
              def run(): Int = {
                val p = new Point(1, 2)
                p.getX() + p.sum()
              }
            }
            """.trimIndent()
        val javaShapeResult =
            ConsumerJarOracle.compileAgainst(
                mapOf("JavaShapeConsumer.scala" to javaShapeSrc),
                tmp.resolve("out-getter"),
                classpath = listOf(bareJar),
            )
        println(
            "[CSPIKE-01] bare .tasty Java-interop-shape (getX()) COMPILE-time result on " +
                "${ScalaOracle.scalaVersion}: success=${javaShapeResult.success}\n${javaShapeResult.output}",
        )
        when (ScalaOracle.scalaVersion) {
            "3.3.8" -> {
                assertTrue(
                    javaShapeResult.success,
                    "expected p.getX() to COMPILE against a bare .tasty on 3.3.8 (the .tasty is fully " +
                        "ignored, so the class is plain Java) -- got:\n${javaShapeResult.output}",
                )
                val getterValue =
                    ScalaOracle.invokeObjectMethod(
                        listOf(javaShapeResult.outDir, bareJar),
                        "kettle.consumer.JavaShapeConsumer",
                        "run",
                    )
                assertEquals(4, getterValue)
            }

            "3.9.0" -> {
                assertFalse(
                    javaShapeResult.success,
                    "MEASURED 3.9.0 divergence, RE-CONFIRMED from 3.8.4 (Phase 35 / 2026-09-12): expected " +
                        "p.getX() to FAIL to compile against a bare .tasty on 3.9.0 -- once the .tasty " +
                        "resolves, it eclipses the real .class's own Java-interop shape entirely (ToyKModule's " +
                        "own TASTY never declared getX) -- got:\n${javaShapeResult.output}",
                )
            }

            else -> {
                error("unexpected Scala version ${ScalaOracle.scalaVersion} -- possible matrix-leg mix-up")
            }
        }

        // Newest-leg-only EXPLICIT-flag scan (per 19-02-PLAN.md's <output> instructions): this is a
        // DIFFERENT, narrower question than the implicit default-resolution behaviour measured above -- does
        // 3.9.0 advertise a NAMED CLI flag for classpath-level tasty resolution (distinct from the known
        // single-file `-from-tasty` COMPILE mode)? Implemented WITHOUT new infrastructure, reusing
        // ScalaOracle.compile's own -help pass-through.
        if (ScalaOracle.scalaVersion == "3.9.0") {
            val helpResult =
                ScalaOracle.compile(
                    mapOf("Nothing0.scala" to "object Nothing0"),
                    tmp.resolve("help-out"),
                    options = listOf("-help"),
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
                val matches = flagRegex.findAll(helpResult.output).map { it.value }.distinct().toList()
                val classpathModeFlags = matches.filterNot { it == "-from-tasty" }
                assertTrue(
                    classpathModeFlags.isEmpty(),
                    "found what looks like a NAMED classpath-level tasty-resolution flag on 3.9.0: " +
                        "$classpathModeFlags -- -help output:\n${helpResult.output}",
                )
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
        // The measured justification for Phase 23's dependency SUBSTITUTION (not prepending): first-wins
        // classpath resolution means an un-attributed original .class always beats an attributed derived one.
        val derived = derivedJar(tmp)

        val withOriginalFirst =
            ConsumerJarOracle.compileAgainst(
                mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
                tmp.resolve("out-original-first"),
                classpath = listOf(ConsumerJarOracle.toyFixtureJar, derived.derivedJar),
            )
        assertFalse(
            withOriginalFirst.success,
            "expected the derived jar to LOSE when the original toy jar precedes it on the classpath -- " +
                "got:\n${withOriginalFirst.output}",
        )

        val derivedOnly =
            ConsumerJarOracle.compile(
                mapOf("FieldShapeConsumer.scala" to fieldShapeSrc),
                tmp.resolve("out-derived-only"),
                derived,
            )
        assertTrue(
            derivedOnly.success,
            "expected p.x to compile with ONLY the derived jar on the classpath -- got:\n${derivedOnly.output}",
        )
    }
}
