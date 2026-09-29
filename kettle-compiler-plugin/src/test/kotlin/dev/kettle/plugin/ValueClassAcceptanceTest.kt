package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * `@JvmInline value class` support: the TABLE-STAKES slice now ships. A Kotlin TOP-LEVEL function taking
 * or returning a single-field value class over a primitive or `String`, at a DIRECT non-nullable
 * parameter/return position, is callable from a Scala 3 consumer and executes correctly — the value class
 * is ERASED to its underlying type in the emitted TASTY (`erase-everywhere`; the value-class name never
 * reaches emitted TASTY, `Scala3TreePickler.kt` is byte-identical) and a runtime-backing forwarder resolves
 * kotlinc's real `-<hash>` name-mangled host method by scanning the compiled host `.class`.
 *
 * **Still refused** (covered by a green assertion here or in `ValueClassIrProbeTest`): a value class at a
 * GENERIC position (`List<Meters>`), a NULLABLE position (`Meters?`), an `Any`/type-parameter position, a
 * NON-PRIMITIVE underlying (`value class Names(val all: List<String>)`), a NESTED value class, an
 * INTERFACE-implementing value class, `kotlin.Result`, and class-member/property/constructor-parameter
 * value-class positions (`valclass scope: functions`). `kotlin.UInt`/`ULong`/`UByte`/`UShort` ride the same
 * mechanism.
 *
 * **History** (why this test used to assert refusal): a value-class-typed function was mapped as if the
 * value class were an ordinary reference type — TYPECHECKED fine from a real Scala 3 consumer, then
 * genuinely THREW `InvocationTargetException` at runtime the moment it was called, because a value class's
 * real `<init>` is PRIVATE+SYNTHETIC and any function taking one as a parameter gets kotlinc's own
 * undocumented name-mangling hash suffix. The fix handles both: the erase means the pickled signature
 * carries only the underlying primitive/`String`, and the forwarder resolves the real mangled host method
 * name.
 */
class ValueClassAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val METERS_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun stretch(m: Meters): Meters = Meters(m.v * 2.0)
            fun raw(m: Meters): Double = m.v
            fun unrelated(x: Int): Int = x + 1
            """

        //language=kotlin
        const val NAME_FIXTURE = """
            package kettle.sample

            @JvmInline value class Name(val s: String)

            fun greet(n: Name): Name = Name("hi " + n.s)
            fun label(n: Name): String = n.s
            """

        //language=kotlin
        const val REFUSED_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun inList(xs: List<Meters>): Int = xs.size
            fun unrelated(x: Int): Int = x + 1
            """

        // Deep-cut refusal fixtures. Each carries a trivial `sanity` sibling so
        // KettleEmittedClasspath.from's `attribution.total > 0` guard does not abort when every value-class
        // declaration in the file is (correctly) refused.

        //language=kotlin
        const val NULLABLE_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun boxNullable(m: Meters?): Meters? = m
            fun sanityN(x: Int): Int = x
            """

        //language=kotlin
        const val NONPRIM_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Names(val all: List<String>)

            fun namesFirst(n: Names): String = n.all.first()
            fun sanityNp(x: Int): Int = x
            """

        //language=kotlin
        const val IFACE_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal> {
                override fun compareTo(other: Ordinal): Int = v - other.v
            }

            fun bumpOrdinal(o: Ordinal): Ordinal = Ordinal(o.v + 1)
            fun sanityI(x: Int): Int = x
            """

        //language=kotlin
        const val RESULT_VC_FIXTURE = """
            package kettle.sample

            fun resultOf(): Result<Int> = Result.success(1)
            fun sanityR(x: Int): Int = x
            """

        //language=kotlin
        const val NESTED_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Inner(val v: Int)
            @JvmInline value class Outer(val i: Inner)
            @JvmInline value class Outer2(val o: Outer)

            fun wrap(x: Outer): Outer = Outer(Inner(x.i.v + 1))
            fun unwrap(o: Outer): Int = o.i.v
            fun wrap2(x: Outer2): Outer2 = Outer2(Outer(Inner(x.o.i.v + 1)))
            fun unwrap2(o: Outer2): Int = o.o.i.v
            """

        //language=kotlin
        const val NESTED_VC_IFACE_INTERMEDIATE_FIXTURE = """
            package kettle.sample

            @JvmInline value class Inner(val v: Int) : Comparable<Inner> {
                override fun compareTo(other: Inner): Int = v - other.v
            }
            @JvmInline value class Outer(val i: Inner)

            fun wrapIface(x: Outer): Int = x.i.v
            fun sanityIface(x: Int): Int = x
            """
    }

    @Test
    fun `a Scala consumer round-trips a value-class param and return, dual-channel, and it executes to 6_0`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to METERS_FIXTURE.trimIndent())
        // Meters's own class declaration now reaches the mapper (it is no longer dropped at extraction) and
        // hits its own still-unrepresentable-class refuse -- stretch/raw, which only ever use it at a
        // direct, table-stakes position, stay unaffected and still erase/round-trip correctly below.
        assertTrue(
            out.kettleWarnings.size == 1 &&
                out.kettleWarnings.single().contains("class kettle.sample.Meters") &&
                out.kettleWarnings.single().contains("FUTURE-05"),
            "expected exactly one class-level refuse naming Meters; got:\n${out.kettleWarnings}",
        )
        assertFalse(
            out.kettleWarnings.any { it.contains("stretch") || it.contains("raw") },
            "stretch/raw must stay unrefused; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the value-class forwarder must resolve kotlinc's real mangled method, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17

                    object Consumer:
                      def run: Double = kettle.sample.raw(kettle.sample.stretch(3.0))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "the erased Double round-trip must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.vc17.Consumer",
            "run",
        )
        assertEquals(6.0, result)
    }

    @Test
    fun `a String-underlying value class round-trips greet-label to hi bob`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "Name.kt" to NAME_FIXTURE.trimIndent())
        // Name's own class declaration now reaches the mapper and hits its own still-unrepresentable-class
        // refuse -- greet/label, which only ever use it at a direct, table-stakes position, are unaffected.
        assertTrue(
            out.kettleWarnings.size == 1 &&
                out.kettleWarnings.single().contains("class kettle.sample.Name") &&
                out.kettleWarnings.single().contains("FUTURE-05"),
            "expected exactly one class-level refuse naming Name; got:\n${out.kettleWarnings}",
        )
        assertFalse(
            out.kettleWarnings.any { it.contains("greet") || it.contains("label") },
            "greet/label must stay unrefused; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "got skips:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17name

                    object Consumer:
                      def run: String = kettle.sample.label(kettle.sample.greet("bob"))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "the erased String round-trip must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.vc17name.Consumer",
            "run",
        )
        assertEquals("hi bob", result)
    }

    @Test
    fun `the value-class name is absent from emitted TASTY -- the consumer sees Double, never Meters`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to METERS_FIXTURE.trimIndent())

        // A consumer that writes the ERASED type literally compiles fine -- stretch's type is Double => Double.
        val okOut = Files.createDirectories(tmp.resolve("ok"))
        val okCompiled = ScalaOracle.compile(
            mapOf(
                "Ok.scala" to
                    """
                    package kettle.consumer.vc17erased

                    object Ok:
                      val f: Double => Double = kettle.sample.stretch
                      def run: Double = f(2.0)
                    """.trimIndent(),
            ),
            okOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(okCompiled.success, "stretch must have Scala type Double => Double:\n" + okCompiled.output)

        // A consumer that NAMES kettle.sample.Meters cannot compile -- the symbol never reached TASTY.
        val badOut = Files.createDirectories(tmp.resolve("bad"))
        val badCompiled = ScalaOracle.compile(
            mapOf(
                "Bad.scala" to
                    """
                    package kettle.consumer.vc17named

                    object Bad:
                      def run: Double = kettle.sample.raw(kettle.sample.stretch(kettle.sample.Meters(3.0)))
                    """.trimIndent(),
            ),
            badOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertFalse(
            badCompiled.success,
            "kettle.sample.Meters must be unresolvable -- the value-class name never reaches TASTY:\n" +
                badCompiled.output,
        )
    }

    @Test
    fun `a value class at a generic position stays refused with a located FUTURE-05 diagnostic and is absent from TASTY`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to REFUSED_FIXTURE.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertTrue(
            out.kettleWarnings.any { it.contains("inList") && it.contains("FUTURE-05") },
            "expected a located FUTURE-05 diagnostic naming inList (List<Meters> generic position); got:\n$warningsText",
        )
        // The ordinary sibling is unaffected.
        assertFalse(
            out.kettleWarnings.any {
                it.contains("unrelated")
            },
            "unrelated must not be refused; got:\n$warningsText",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17refused
                    import kettle.sample.inList

                    object Consumer:
                      def run: Int = inList(new java.util.ArrayList())
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertFalse(compiled.success, "inList must be genuinely unresolvable from Scala:\n" + compiled.output)
    }

    @Test
    fun `an ordinary function in the SAME module as a refused value-class-typed one still works end to end`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to REFUSED_FIXTURE.trimIndent())
        val consumerOut = Files.createDirectories(tmp.resolve("consumer2"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer2.scala" to
                    """
                    package kettle.consumer.vc17refused
                    import kettle.sample.unrelated

                    object Consumer2:
                      def run: Int = unrelated(5)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(
            compiled.success,
            "unrelated should compile fine despite its value-class-typed siblings:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.vc17refused.Consumer2",
            "run",
        )
        assertEquals(6, result)
    }

    @Test
    fun `a value class nested inside another value class erases to its root Int at a direct position`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to NESTED_VC_FIXTURE.trimIndent())
        // Inner/Outer/Outer2's own class declarations now each reach the mapper and hit their own
        // still-unrepresentable-class refuse -- wrap/unwrap/wrap2/unwrap2, which only ever use them at a
        // direct, table-stakes position, stay unaffected and still erase/round-trip correctly below.
        assertTrue(
            out.kettleWarnings.size == 3 &&
                listOf("Inner", "Outer", "Outer2").all { name ->
                    out.kettleWarnings.any { it.contains("class kettle.sample.$name") && it.contains("FUTURE-05") }
                },
            "expected exactly one class-level refuse each for Inner/Outer/Outer2; got:\n${out.kettleWarnings}",
        )
        assertFalse(
            out.kettleWarnings.any {
                it.contains("wrap") || it.contains("unwrap")
            },
            "wrap/unwrap/wrap2/unwrap2 must stay unrefused; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "the nested value-class forwarder must resolve kotlinc's real mangled method, not skip; got:\n" +
                out.attribution.runtimeBacking.skipped,
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc62nested

                    object Consumer:
                      def runTwoLevel: Int = kettle.sample.unwrap(kettle.sample.wrap(5))
                      def runThreeLevel: Int = kettle.sample.unwrap2(kettle.sample.wrap2(5))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
        assertTrue(compiled.success, "the erased Int round-trip must compile under -Werror:\n" + compiled.output)

        val twoLevel = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.vc62nested.Consumer",
            "runTwoLevel",
        )
        assertEquals(6, twoLevel)

        val threeLevel = ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.vc62nested.Consumer",
            "runThreeLevel",
        )
        assertEquals(6, threeLevel)
    }

    // ------------------------------------------------------------------------------------------------------
    // The still-refused deep-cut sub-cases, each proven with a REAL fixture reaching a REAL function --
    // located FUTURE-05 diagnostic AND genuine absence from emitted TASTY.
    // ------------------------------------------------------------------------------------------------------

    private fun assertRefusedAndAbsentFromTasty(
        tmp: Path,
        fixture: String,
        refusedFn: String,
        consumerPackage: String,
        extraWarningNeedle: String? = null,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to fixture.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertTrue(
            out.kettleWarnings.any { it.contains("$refusedFn:") && it.contains("FUTURE-05") },
            "expected a located FUTURE-05 diagnostic naming $refusedFn; got:\n$warningsText",
        )
        if (extraWarningNeedle != null) {
            assertTrue(
                out.kettleWarnings.any { it.contains("$refusedFn:") && it.contains(extraWarningNeedle) },
                "expected $refusedFn's diagnostic to contain '$extraWarningNeedle'; got:\n$warningsText",
            )
        }

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package $consumerPackage
                    import kettle.sample.$refusedFn

                    object Consumer:
                      def probe = $refusedFn
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
        )
        assertFalse(
            compiled.success,
            "$refusedFn must be genuinely unresolvable from Scala -- it never reached TASTY:\n" + compiled.output,
        )
    }

    @Test
    fun `a nullable value class stays refused with a located diagnostic and is absent from TASTY`(
        @TempDir tmp: Path,
    ) {
        assertRefusedAndAbsentFromTasty(tmp, NULLABLE_VC_FIXTURE, "boxNullable", "kettle.consumer.vc17nullable")
    }

    @Test
    fun `a non-primitive-underlying value class (List underlying, the NonEmptyList shape) stays refused`(
        @TempDir tmp: Path,
    ) {
        assertRefusedAndAbsentFromTasty(tmp, NONPRIM_VC_FIXTURE, "namesFirst", "kettle.consumer.vc17names")
    }

    @Test
    fun `an interface-implementing value class stays refused - iface-impl guard targeted`(
        @TempDir tmp: Path,
    ) {
        // `iface-impl guard: targeted` -- threads KTypeRef.valueClassHasExtraSupertype from
        // classSymbol.owner.superTypes and refuses the erase. (Measured that a direct-position
        // `bumpOrdinal(o: Ordinal)` would STILL functionally erase to `(I)I`; it is refused as a deliberate
        // scope decision.)
        assertRefusedAndAbsentFromTasty(tmp, IFACE_VC_FIXTURE, "bumpOrdinal", "kettle.consumer.vc17ordinal")
    }

    @Test
    fun `a nested value class with an interface-implementing intermediate level stays refused`(
        @TempDir tmp: Path,
    ) {
        // `Outer(val i: Inner)` where `Inner : Comparable<Inner>` -- the intermediate level's own iface-impl
        // guard must still fire even though it is reached through an OUTER value class, not directly.
        assertRefusedAndAbsentFromTasty(
            tmp,
            NESTED_VC_IFACE_INTERMEDIATE_FIXTURE,
            "wrapIface",
            "kettle.consumer.vc62nestediface",
        )
    }

    @Test
    fun `kotlin Result stays refused with an explicit named kotlin_Result diagnostic and is absent from TASTY`(
        @TempDir tmp: Path,
    ) {
        assertRefusedAndAbsentFromTasty(
            tmp,
            RESULT_VC_FIXTURE,
            "resultOf",
            "kettle.consumer.vc17result",
            extraWarningNeedle = "kotlin.Result",
        )
    }

    /**
     * The Arrow `@JvmInline value class` refusal count in `ARROW-COVERAGE-BASELINE.md` must not move: none
     * of the value-class guards (nullable / non-primitive-underlying / interface-impl / `kotlin.Result`)
     * touch Arrow's value-class cohort, which is entirely `NonEmptyList`/`NonEmptySet` (collection
     * underlying, refused by the allowlist, unchanged here).
     *
     * This count was **111** before 5 `NonEmptyList` `compareTo`/`minBy`/... refusals were re-categorized
     * from `@JvmInline value class` to `f-bounded method type parameter`, leaving the row at **106**. It
     * must stay at 106.
     */
    @Test
    fun `the Arrow JvmInline value-class refusal count in the baseline stays unmoved`() {
        val text = requireNotNull(javaClass.getResourceAsStream("/arrow/ARROW-COVERAGE-BASELINE.md")) {
            "ARROW-COVERAGE-BASELINE.md was not found on the test classpath"
        }.bufferedReader().readText()
        val row = Regex("""^\|\s*@JvmInline value class\s*\|\s*(\d+)\s*\|${'$'}""", RegexOption.MULTILINE).find(text)
        assertEquals(
            "106",
            row?.groupValues?.get(1),
            "the Arrow @JvmInline value class refusal count moved -- was 111 pre-Phase-16, 106 since; " +
                "17-03's guards must not un-refuse any Arrow value class",
        )
    }
}
