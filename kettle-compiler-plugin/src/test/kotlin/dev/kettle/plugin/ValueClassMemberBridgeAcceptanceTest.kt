package dev.kettle.plugin

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.readMethodStaticness
import dev.kettle.testkit.ScalaOracle
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.maps.shouldNotContainKey
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.time.Duration.Companion.seconds

/**
 * Real-JVM acceptance evidence for the widened `RuntimeBackingKind.VALUE_CLASS_MEMBER_BRIDGE` scope: both bridge shapes (static-only, e.g. `Duration.plus`; name-mangled
 * dispatchable, e.g. `Duration.compareTo`), both front-end paths (the IR plugin path here in Task 1; the
 * metadata/derived-jar path in Task 2 over a real `kotlin.time.Duration` slice), and the SC3 regression
 * (every pre-existing boxed-argument `compareTo` test stays green unmodified).
 */
class ValueClassMemberBridgeAcceptanceTest {
    companion {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val DISTANCE_FIXTURE = """
            package kettle.sample

            @JvmInline value class Label(val text: String)

            @JvmInline value class Distance(val metres: Double) : Comparable<Distance> {
                operator fun plus(other: Distance): Distance = Distance(metres + other.metres)
                fun between(low: Distance, high: Distance): Distance = Distance(maxOf(low.metres, minOf(metres, high.metres)))
                fun label(): Label = Label("m:" + metres)
                fun scaled(factor: Int): Double = metres * factor
                override fun compareTo(other: Distance): Int = metres.compareTo(other.metres)
            }
            """

        //language=kotlin
        const val DURATION_HELPER_FIXTURE = """
            package kettle.sample

            import kotlin.time.Duration
            import kotlin.time.Duration.Companion.seconds

            fun fiveSecondsBoxed(): Duration? = 5.seconds
            fun threeSeconds(): Duration = 3.seconds
            fun eightSeconds(): Duration = 8.seconds
            fun wholeSeconds(d: Duration): Long = d.inWholeSeconds
            """

        /** The nine real, javap-measured Duration instance bridges (erased, TASTY-visible descriptors) both
         *  Task 2 tests check for -- eight arithmetic (shape 1, static-only) plus compareTo (shape 2,
         *  name-mangled dispatchable). */
        val DURATION_BRIDGE_SIGNATURES = [
            "plus(J)J",
            "minus(J)J",
            "times(I)J",
            "times(D)J",
            "div(I)J",
            "div(D)J",
            "div(J)D",
            "unaryMinus()J",
            "compareTo(J)I",
        ]
    }

    private fun readMethodStaticness(classFile: Path): Map<String, Boolean> =
        readMethodStaticness(Files.readAllBytes(classFile))

    /** Reads one entry's method staticness straight out of a real jar, without exploding it -- used to read
     *  both the derived Duration slice jar and the ORIGINAL pinned kotlin-stdlib jar's own Duration.class. */
    private fun readJarEntryMethodStaticness(jar: Path, entryName: String): Map<String, Boolean> =
        readMethodStaticness(ZipFile(jar.toFile()).getBytes(entryName) ?: error("$entryName not found in $jar"))

    /** Copies exactly `kotlin/time/Duration.class` + its `$Companion.class` (bytes unchanged) out of the
     *  real pinned kotlin-stdlib jar into a fresh slice jar -- deriving the WHOLE stdlib jar aborts before
     *  emission on an unrelated, pre-existing mapper crash (a top-level `unary_-` extension operator alias,
     *  see this plan's own `<objective>` measurement #1), so the Duration proof derives a SLICE instead. */
    private fun buildDurationSliceJar(tmp: Path): Path {
        val slice = tmp.resolve("duration-slice.jar")
        ZipFile(kotlinStdlibJar.toFile()).use { zip ->
            JarOutputStream(Files.newOutputStream(slice)).use { jos ->
                for (name in ["kotlin/time/Duration.class", $$"kotlin/time/Duration$Companion.class"]) {
                    val entry = zip.getEntry(name) ?: error("$name not found in $kotlinStdlibJar")
                    jos.putNextEntry(JarEntry(name))
                    zip.getInputStream(entry).use { it.copyTo(jos) }
                    jos.closeEntry()
                }
            }
        }
        return slice
    }

    /** Derives the Duration slice through the production, metadata-path [DerivedJarAssembler] -- the SAME
     *  assembler a real consumer's build would run, not a test-only shortcut. Prints `skipped`/
     *  `mapperUnsupported` as test-log evidence, per this plan's own `<action>` instruction. */
    private fun deriveDurationSlice(tmp: Path): DerivedJarAssembler.DerivedJar {
        val slice = buildDurationSliceJar(tmp)
        val derived = DerivedJarAssembler.assemble(
            plainJar = slice,
            classpath = [kotlinStdlibJar],
            workRoot = Files.createDirectories(tmp.resolve("derive")),
            outJar = tmp.resolve("duration-derived.jar"),
        )
        println("[ValueClassMemberBridgeAcceptanceTest] Duration slice skipped = ${derived.skipped}")
        println(
            "[ValueClassMemberBridgeAcceptanceTest] Duration slice mapperUnsupported = " +
                derived.mapperUnsupported.map { it.render() },
        )
        return derived
    }

    //language=Scala
    private fun durationConsumerSource(): String = $$"""
        package kettle.consumer.vc621duration
        import kettle.sample.{fiveSecondsBoxed, threeSeconds, eightSeconds, wholeSeconds}

        object Consumer:
          def run: String =
            val d = fiveSecondsBoxed()
            val three: Long = threeSeconds()
            List(
              wholeSeconds(d.plus(three)),
              wholeSeconds(d.minus(three)),
              wholeSeconds(d.times(3)),
              wholeSeconds(d.times(0.5)),
              wholeSeconds(d.div(5)),
              wholeSeconds(d.div(2.0)),
              wholeSeconds(d.unaryMinus()),
            ).mkString(",") + "|" + d.div(three).toString

        object CompareConsumer:
          def run: String =
            val d = fiveSecondsBoxed()
            val three: Long = threeSeconds()
            val eight: Long = eightSeconds()
            s"${d.compareTo(three)},${d.compareTo(eight)}"
        """.trimIndent()

    @Test
    fun `the patched root class carries instance bridges and the module class carries apply`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to DISTANCE_FIXTURE.trimIndent())

        val rootMethods = readMethodStaticness(out.classesDir.resolve("kettle/sample/Distance.class"))
        [
            "plus(D)D",
            "between(DD)D",
            "label()Ljava/lang/String;",
            "scaled(I)D",
            "compareTo(D)I",
        ].forEach { nameDescriptor ->
            withClue("expected Distance.class to declare $nameDescriptor") {
                rootMethods.shouldContainKey(nameDescriptor)
            }
            withClue("$nameDescriptor must be a non-static instance bridge; got static") {
                rootMethods.getValue(nameDescriptor).shouldBeFalse()
            }
        }

        val moduleMethods = readMethodStaticness(out.classesDir.resolve("kettle/sample/Distance$.class"))
        withClue($$"Distance$.class must declare a companion apply") {
            moduleMethods.keys.shouldExist { it.startsWith("apply(") }
        }
    }

    // ------------------------------------------------------------------------------------------------------
    // SC1 + SC4: real kotlin.time.Duration, derived from the REAL pinned stdlib's own class files through the
    // production metadata-path DerivedJarAssembler -- the only path real Duration is reachable through.
    // ------------------------------------------------------------------------------------------------------

    @Test
    fun `the derived Duration slice bridges every arithmetic member and compareTo and none of them is refused or skipped`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveDurationSlice(tmp)

        val badRefusals = derived.mapperUnsupported.filter { u ->
            [".plus", ".minus", ".times", ".div", ".unaryMinus", ".compareTo"].any {
                u.declarationName.toString().endsWith(
                    it,
                )
            }
        }
        withClue(
            "expected zero refusals for Duration's arithmetic/compareTo members; got:\n${
                badRefusals.map {
                    it.render()
                }
            }",
        ) {
            badRefusals.shouldBeEmpty()
        }
        // Scoped to this test's own documented target (arithmetic + compareTo), matching badRefusals
        // above -- NOT every member-bridge skip the real Duration class happens to sweep in. A property
        // whose OWN type recursively erases to the SAME value class (`absoluteValue: Duration`, real
        // compiled `getAbsoluteValue-UwyO8pc(J): J`) needs a return-side box-impl round-trip the bridge
        // mechanism doesn't implement -- genuinely outside this test's shipped scope, not a regression
        // (this property was never successfully bridged before -- `hasDispatchableTwin` for a PROPERTY
        // didn't exist, so this skip category was unreachable). Likewise a default-valued `toString`'s
        // own `$default` bounce is a different, unrelated mechanism entirely.
        val memberBridgeSkips = derived.skipped.filter { "value-class member bridge" in it }
        val badMemberBridgeSkips = memberBridgeSkips.filter { skip ->
            [".plus", ".minus", ".times", ".div", ".unaryMinus", ".compareTo"].any { it in skip }
        }
        withClue("expected zero value-class member bridge skips for arithmetic/compareTo") {
            badMemberBridgeSkips.shouldBeEmpty()
        }

        val derivedMethods = readJarEntryMethodStaticness(derived.jar, "kotlin/time/Duration.class")
        DURATION_BRIDGE_SIGNATURES.forEach { sig ->
            withClue("expected the derived Duration.class to declare $sig") {
                derivedMethods.shouldContainKey(sig)
            }
            withClue("$sig must be a non-static instance bridge; got static") {
                derivedMethods.getValue(sig).shouldBeFalse()
            }
        }

        // Negative control: the ORIGINAL stdlib Duration.class declares none of the nine bridge signatures --
        // the bridge, not something pre-existing, is what makes each call work.
        val originalMethods = readJarEntryMethodStaticness(kotlinStdlibJar, "kotlin/time/Duration.class")
        DURATION_BRIDGE_SIGNATURES.forEach { sig ->
            withClue("the ORIGINAL stdlib Duration.class must NOT declare $sig") {
                originalMethods.shouldNotContainKey(sig)
            }
        }
        // Sanity: the shape-2 target really exists -- a real, non-static, name-mangled compareTo(J)I.
        withClue("expected the original stdlib Duration.class to declare a real non-static compareTo-<hash>(J)I") {
            originalMethods.entries.shouldExist { (key, isStatic) ->
                key.startsWith("compareTo-") && key.endsWith("(J)I") &&
                    !isStatic
            }
        }
    }

    @Test
    fun `real Duration arithmetic executes correctly from Scala through the patched bridges`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveDurationSlice(tmp)
        val helperOut = KettleEmittedClasspath.from(
            tmp.resolve("helper"),
            "DurationHelper.kt" to DURATION_HELPER_FIXTURE.trimIndent(),
        )
        withClue("fiveSecondsBoxed/threeSeconds/wholeSeconds must derive with zero diagnostics") {
            helperOut.kettleWarnings.shouldBeEmpty()
        }

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("Consumer.scala" to durationConsumerSource()),
            consumerOut,
            extraClasspath = [helperOut.classesDir, derived.jar, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue(
            "Duration arithmetic/compareTo consumer must compile under -Werror (derived jar before stdlib, " +
                "so scalac reads Duration's TASTY):\n" + compiled.output,
        ) {
            compiled.success.shouldBeTrue()
        }

        val expected = "8,2,15,2,1,2,-5|" + (5.seconds / 3.seconds).toString()
        val greenClasspath = [consumerOut, helperOut.classesDir, derived.jar, kotlinStdlibJar]
        val result = ScalaOracle.invokeObjectMethod(greenClasspath, "kettle.consumer.vc621duration.Consumer", "run")
        assertEquals(expected, result)
    }

    @Test
    fun `real Duration compareTo with a raw Long argument fails against the original class and succeeds through the patched bridge`(
        @TempDir tmp: Path,
    ) {
        val derived = deriveDurationSlice(tmp)
        val helperOut = KettleEmittedClasspath.from(
            tmp.resolve("helper"),
            "DurationHelper.kt" to DURATION_HELPER_FIXTURE.trimIndent(),
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf("Consumer.scala" to durationConsumerSource()),
            consumerOut,
            extraClasspath = [helperOut.classesDir, derived.jar, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue("Duration compareTo consumer must compile under -Werror:\n" + compiled.output) {
            compiled.success.shouldBeTrue()
        }

        // RED: the ORIGINAL stdlib Duration.class wins the run classpath -- the mangled instance
        // compareTo-<hash>(J)I is real, but nothing named plain `compareTo(J)I` exists on it.
        val redClasspath = [consumerOut, helperOut.classesDir, kotlinStdlibJar, derived.jar]
        val failure = assertThrows<Throwable> {
            ScalaOracle.invokeObjectMethod(redClasspath, "kettle.consumer.vc621duration.CompareConsumer", "run")
        }
        val notFoundCompareTo = generateSequence<Throwable>(failure) { it.cause }
            .filterIsInstance<NoSuchMethodError>()
            .single { "compareTo" in it.message.orEmpty() }
        println("[ValueClassMemberBridgeAcceptanceTest] RED NoSuchMethodError: ${notFoundCompareTo.message}")

        // GREEN: the patched Duration.class wins -- the shape-2 bridge resolves and dispatches correctly.
        val greenClasspath = [consumerOut, helperOut.classesDir, derived.jar, kotlinStdlibJar]
        val expected = "${5.seconds.compareTo(3.seconds)},${5.seconds.compareTo(8.seconds)}"
        val result = ScalaOracle.invokeObjectMethod(
            greenClasspath,
            "kettle.consumer.vc621duration.CompareConsumer",
            "run",
        )
        assertEquals(expected, result)
    }
}
