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
 * **Since narrowing the class-level refuse, representable too**: a value class at a GENERIC position
 * (`List<Meters>`), a NULLABLE position (`Meters?`, constructible from Scala via the companion `apply` and
 * round-tripped on a real JVM), an `Any`-typed direct parameter/return position, a NON-PRIMITIVE underlying
 * (`value class Names(val all: List<String>)`, itself now table-stakes erasable), a NESTED value-class
 * chain (with or without an interface-implementing level; constructible from Scala at every depth), and an
 * INTERFACE-implementing value class (single level -- still erases at a direct position; boxed
 * positions/dispatch bridging are this class-derivation capability's own scope). **Still refused**: a
 * generic value class declaring its own type parameter (other than `kotlin.Result`, which derives and
 * round-trips through its own dedicated direct-position box/unbox bridge --
 * `ResultValueClassRuntimeRoundTripTest`), and a bare type-parameter RETURN position on a function with an
 * erased value-class parameter. `kotlin.UInt`/`ULong`/`UByte`/`UShort` ride the same erasure mechanism.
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

        //language=kotlin
        const val NESTED_VC_BOXED_FIXTURE = """
            package kettle.sample

            @JvmInline value class Inner(val v: Int)
            @JvmInline value class Outer(val i: Inner)

            fun outerOrNull(x: Int): Outer? = Outer(Inner(x))
            fun describe(o: Outer?): String = o.toString()
            fun countOuters(xs: List<Outer>): Int = xs.size
            """

        //language=kotlin
        const val NESTED_VC_IFACE_BOXED_FIXTURE = """
            package kettle.sample

            @JvmInline value class Inner(val v: Int) : Comparable<Inner> {
                override fun compareTo(other: Inner): Int = v - other.v
            }
            @JvmInline value class Outer(val i: Inner)

            fun outerOrNull(x: Int): Outer? = Outer(Inner(x))
            fun describe(o: Outer?): String = o.toString()
            fun countOuters(xs: List<Outer>): Int = xs.size
            """

        // --- Real-JVM acceptance fixtures: nullable/Any position, interface dispatch, construction ---

        //language=kotlin
        const val MAYBE_SHOW_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun maybe(x: Double?): Meters? = if (x == null) null else Meters(x)
            fun show(m: Meters?): String = m.toString()
            """

        //language=kotlin
        const val ANY_VC_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            val anyBox: Any = Meters(3.0)
            """

        //language=kotlin
        const val DURATION_FIXTURE = """
            package kettle.sample

            import kotlin.time.Duration
            import kotlin.time.Duration.Companion.seconds

            fun longerDuration(): Duration? = 5.seconds
            fun shorterDuration(): Duration? = 3.seconds
            """

        //language=kotlin
        const val ORDINAL_DISPATCH_FIXTURE = """
            package kettle.sample

            @JvmInline value class Ordinal(val v: Int) : Comparable<Ordinal> {
                override fun compareTo(other: Ordinal): Int = v - other.v
            }

            fun ordinalOrNull(x: Int): Ordinal? = Ordinal(x)
            """

        //language=kotlin
        const val CONSTRUCT_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)
            @JvmInline value class Name(val s: String)
            """

        //language=kotlin
        const val ANY_POSITION_FIXTURE = """
            package kettle.sample

            @JvmInline value class Meters(val v: Double)

            fun asAny(m: Meters): Any = m
            fun fromAny(a: Any): Double = (a as Meters).v
            """
    }

    @Test
    fun `a Scala consumer round-trips a value-class param and return, dual-channel, and it executes to 6_0`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to METERS_FIXTURE.trimIndent())
        // Meters's own class declaration now reaches the mapper (it is no longer dropped at extraction) and
        // -- now that the blanket class-level refuse is narrowed -- derives as a real Scala3ClassDef instead
        // of hitting it. stretch/raw, which only ever use it at a direct, table-stakes position, remain
        // unaffected either way and still erase/round-trip correctly below.
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Meters must derive with zero diagnostics; got:\n${out.kettleWarnings}",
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "the erased Double round-trip must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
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
        // Name's own class declaration now reaches the mapper and derives as a real Scala3ClassDef instead
        // of hitting the old class-level refuse. greet/label, which only ever use it at a direct,
        // table-stakes position, are unaffected either way.
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Name must derive with zero diagnostics; got:\n${out.kettleWarnings}",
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "the erased String round-trip must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
        )
        assertFalse(
            badCompiled.success,
            "kettle.sample.Meters must be unresolvable -- the value-class name never reaches TASTY:\n" +
                badCompiled.output,
        )
    }

    @Test
    fun `a value class at a generic position is now representable and callable with an empty list`(
        @TempDir tmp: Path,
    ) {
        // MEASURED (real kotlinc): `List<Meters>` compiles as an ordinary generic list -- no value-class
        // mangling at all. Now that the blanket refuse is narrowed, `inList` is no longer refused and
        // resolves from Scala; an EMPTY list needs no Meters instance to construct (a later capability's
        // own scope), so this proves representability without depending on construction.
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to REFUSED_FIXTURE.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertFalse(
            out.kettleWarnings.any { it.contains("inList") },
            "inList must not be refused; got:\n$warningsText",
        )
        assertFalse(
            out.kettleWarnings.any { it.contains("unrelated") },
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "inList must now resolve from Scala:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc17refused.Consumer",
            "run",
        )
        assertEquals(0, result)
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "unrelated should compile fine despite its value-class-typed siblings:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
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
        // Inner/Outer/Outer2's own class declarations now each reach the mapper and -- as none of the three
        // declares its own type parameter -- all three derive as real Scala3ClassDefs instead of hitting
        // the old class-level refuse. wrap/unwrap/wrap2/unwrap2, which only ever use them at a direct,
        // table-stakes position, are unaffected either way and still erase/round-trip below.
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Inner/Outer/Outer2 must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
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
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "the erased Int round-trip must compile under -Werror:\n" + compiled.output)

        val twoLevel = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62nested.Consumer",
            "runTwoLevel",
        )
        assertEquals(6, twoLevel)

        val threeLevel = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62nested.Consumer",
            "runThreeLevel",
        )
        assertEquals(6, threeLevel)
    }

    @Test
    fun `a plain nested value-class chain constructs from Scala via its companion apply on a real JVM`(
        @TempDir tmp: Path,
    ) {
        // Construction was never covered by the direct-position erase tests above; kotlinc flattens every
        // level's box-impl to Int.
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to NESTED_VC_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Inner/Outer/Outer2 must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "construction must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcnestedconstruct
                    import kettle.sample.{Inner, Outer, Outer2}

                    object Consumer:
                      def run: String = Inner(3).toString + "|" + Outer(5).toString + "|" + Outer2(7).toString
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "nested construction must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vcnestedconstruct.Consumer",
            "run",
        )
        assertEquals("Inner(v=3)|Outer(i=Inner(v=5))|Outer2(o=Outer(i=Inner(v=7)))", result)
    }

    @Test
    fun `a nullable value class is representable -- boxNullable(null) typechecks from Scala`(
        @TempDir tmp: Path,
    ) {
        // Typecheck-only control for a null literal; the construct-and-invoke proof is the Scala-constructed
        // nullable round-trip test below.
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to NULLABLE_VC_FIXTURE.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertFalse(
            out.kettleWarnings.any { it.contains("boxNullable") },
            "boxNullable must not be refused; got:\n$warningsText",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17nullable
                    import kettle.sample.boxNullable

                    object Consumer:
                      def run: AnyRef = boxNullable(null)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "boxNullable must resolve from Scala:\n" + compiled.output)
    }

    @Test
    fun `a Scala-constructed value class round-trips through a nullable parameter and return on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to NULLABLE_VC_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "boxNullable must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the nullable forwarder must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcnullableconstruct
                    import kettle.sample.{Meters, boxNullable}

                    object Consumer:
                      def run: String = boxNullable(Meters(7.0)).toString + "|" + boxNullable(null)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "boxNullable(Meters(7.0)) must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vcnullableconstruct.Consumer",
            "run",
        )
        assertEquals(
            "Meters(v=7.0)|null",
            result,
            "a Scala-constructed Meters must round-trip through Meters? and null must come back as null",
        )
    }

    @Test
    fun `a non-primitive-underlying value class (List underlying, the NonEmptyList shape) now round-trips`(
        @TempDir tmp: Path,
    ) {
        // MEASURED (real kotlinc): `Names(val all: List<String>)` used at a direct position erases to the
        // raw `List<String>`, exactly like a String-underlying value class -- see
        // Scala3TypeMapping.tableStakesValueClassUnderlying's own KDoc.
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to NONPRIM_VC_FIXTURE.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertFalse(
            out.kettleWarnings.any { it.contains("namesFirst") },
            "namesFirst must not be refused; got:\n$warningsText",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17names
                    import kettle.sample.namesFirst
                    import java.util.Arrays

                    object Consumer:
                      def run: String = namesFirst(Arrays.asList("first", "second"))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "namesFirst must resolve from Scala:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc17names.Consumer",
            "run",
        )
        assertEquals("first", result)
    }

    @Test
    fun `an interface-implementing value class now round-trips -- iface-impl guard narrowed`(
        @TempDir tmp: Path,
    ) {
        // MEASURED (real kotlinc): a direct-position `bumpOrdinal(o: Ordinal): Ordinal`, where Ordinal
        // implements Comparable<Ordinal>, STILL erases to (I)I -- interface implementation does not change
        // single-level direct-position erasure. See tableStakesValueClassUnderlying's own KDoc.
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to IFACE_VC_FIXTURE.trimIndent())
        val warningsText = out.kettleWarnings.joinToString("\n")
        assertFalse(
            out.kettleWarnings.any { it.contains("bumpOrdinal") },
            "bumpOrdinal must not be refused; got:\n$warningsText",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc17ordinal
                    import kettle.sample.bumpOrdinal

                    object Consumer:
                      def run: Int = bumpOrdinal(5)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "bumpOrdinal must resolve from Scala:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc17ordinal.Consumer",
            "run",
        )
        assertEquals(6, result)
    }

    @Test
    fun `a nested value class with an interface-implementing intermediate level constructs, dispatches and erases on a real JVM`(
        @TempDir tmp: Path,
    ) {
        // Outer(val i: Inner) where Inner : Comparable<Inner>; kotlinc flattens Outer's box-impl to the root Int.
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to NESTED_VC_IFACE_INTERMEDIATE_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Inner/Outer must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "construction must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcnestediface
                    import kettle.sample.{Inner, Outer, wrapIface}

                    object Consumer:
                      def run: String = Outer(5).toString + "|" + Inner(9).compareTo(Inner(4)) + "|" + wrapIface(5)
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "nested+interface construction/dispatch/erasure must compile under -Werror:\n" + compiled.output,
        )

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vcnestediface.Consumer",
            "run",
        )
        assertEquals("Outer(i=Inner(v=5))|5|5", result)
    }

    /** Derives [fixture] and asserts a nested-chain round-trip through a nullable return, nullable
     *  parameter, and a `List` element all compile and execute to the fixed expected string on a real
     *  JVM, with zero Kettle warnings and zero runtime-backing skips. */
    private fun assertNestedBoxedRoundTrip(
        tmp: Path,
        fixture: String,
        consumerPackage: String
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to fixture.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Inner/Outer must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the boxed-position forwarder must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package $consumerPackage
                    import kettle.sample.{Outer, countOuters, describe, outerOrNull}

                    object Consumer:
                      def run: String =
                        describe(outerOrNull(5)) + "|" + describe(Outer(6)) + "|" + countOuters(java.util.Arrays.asList(Outer(1), Outer(2)))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "boxed-position nested round-trip must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "$consumerPackage.Consumer",
            "run",
        )
        assertEquals("Outer(i=Inner(v=5))|Outer(i=Inner(v=6))|2", result)
    }

    @Test
    fun `a plain nested value class round-trips through nullable and generic positions on a real JVM`(
        @TempDir tmp: Path,
    ) {
        assertNestedBoxedRoundTrip(tmp, NESTED_VC_BOXED_FIXTURE, "kettle.consumer.vcnestedboxed")
    }

    @Test
    fun `a nested value class with an interface-implementing level round-trips through nullable and generic positions on a real JVM`(
        @TempDir tmp: Path,
    ) {
        assertNestedBoxedRoundTrip(tmp, NESTED_VC_IFACE_BOXED_FIXTURE, "kettle.consumer.vcnestedifaceboxed")
    }

    // kotlin.Result no longer stays refused -- it derives as a real class and its own direct-position
    // box/unbox bridge round-trips on a real JVM; see ResultValueClassRuntimeRoundTripTest, which
    // supersedes the stale refusal assertion this test method used to make.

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

    // ------------------------------------------------------------------------------------------------------
    // Real-JVM acceptance proof: nullable/Any position, interface dispatch (stdlib + derived), construction.
    // ------------------------------------------------------------------------------------------------------

    @Test
    fun `a nullable value class round-trips on a real JVM for both the null and non-null case`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to MAYBE_SHOW_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "maybe/show must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the boxed nullable forwarder must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc62maybe
                    import kettle.sample.{maybe, show}

                    object Consumer:
                      def run: String = show(maybe(5.0)) + "|" + show(maybe(null))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "maybe/show must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62maybe.Consumer",
            "run",
        )
        assertEquals("Meters(v=5.0)|null", result, "the non-null and null cases must both round-trip correctly")
    }

    @Test
    fun `an Any-typed value-class position round-trips the correct boxed value on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to ANY_VC_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "anyBox must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc62any
                    import kettle.sample.anyBox

                    object Consumer:
                      def run: Double = anyBox.asInstanceOf[kettle.sample.Meters].v
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "anyBox must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62any.Consumer",
            "run",
        )
        assertEquals(3.0, result, "reading anyBox back must yield the real Meters instance, not a raw Double")
    }

    @Test
    fun `a value class passes through an Any-typed direct function parameter and return on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to ANY_POSITION_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "asAny/fromAny must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the Any-return forwarder must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vcanyposition
                    import kettle.sample.{Meters, asAny, fromAny}

                    object Consumer:
                      def runReturn: Double = asAny(9.0).asInstanceOf[Meters].v
                      def runParam: Double = fromAny(asAny(9.0)) + fromAny(Meters(1.5))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "asAny/fromAny must compile under -Werror:\n" + compiled.output)

        val returnResult = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vcanyposition.Consumer",
            "runReturn",
        )
        assertEquals(9.0, returnResult, "asAny's returned Any must unbox to the real Meters instance")

        val paramResult = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vcanyposition.Consumer",
            "runParam",
        )
        assertEquals(10.5, paramResult, "fromAny must read the erased value class back out of an Any parameter")
    }

    /**
     * The literal ROADMAP-named VALCLASS-04 scenario: the REAL `kotlin.time.Duration` (from the project's
     * own pinned `kotlin-stdlib`) dispatches `compareTo` correctly on a real JVM. `Duration` is an EXTERNAL
     * stdlib class -- Scala resolves it via ordinary Java interop off the classpath, and the already-real,
     * already-kotlinc-emitted bridge `compareTo(Object)` does the dispatch; Kettle's only job is to pickle
     * the boxed, nominally-typed return position correctly.
     */
    @Test
    fun `real kotlin time Duration dispatches compareTo correctly through its real bridge on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to DURATION_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Duration-typed functions must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc62duration
                    import kettle.sample.{longerDuration, shorterDuration}

                    object Consumer:
                      def run: Int = longerDuration().compareTo(shorterDuration())
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "longerDuration/shorterDuration must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62duration.Consumer",
            "run",
        )
        assertTrue((result as Int) > 0, "5.seconds.compareTo(3.seconds) must be positive; got: $result")
    }

    /**
     * The SAME dispatch mechanism, proven for a Kettle-DERIVED (not stdlib) interface-implementing value
     * class -- `Ordinal`'s own `classParentApply`-declared `Comparable[Ordinal]` parent, not an
     * already-compiled external class's bridge.
     */
    @Test
    fun `a Kettle-derived interface-implementing value class dispatches compareTo correctly on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to ORDINAL_DISPATCH_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Ordinal must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped
                .isEmpty(),
            "the boxed Ordinal forwarder must resolve, not skip; got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc62ordinaldispatch
                    import kettle.sample.ordinalOrNull

                    object Consumer:
                      def run: Int = ordinalOrNull(9).compareTo(ordinalOrNull(4))
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(compiled.success, "ordinalOrNull must compile under -Werror:\n" + compiled.output)

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62ordinaldispatch.Consumer",
            "run",
        )
        assertEquals(5, result, "Ordinal(9).compareTo(Ordinal(4)) expected 5 via the real dispatch bridge")
    }

    /** A Scala consumer constructs a derived value class via its synthesized companion `apply`, for both a
     *  primitive-underlying and a `String`-underlying value class, and the result round-trips correctly. */
    @Test
    fun `a Scala consumer constructs a derived value class via its companion apply and it round-trips`(
        @TempDir tmp: Path,
    ) {
        val out = KettleEmittedClasspath.from(tmp, "VC.kt" to CONSTRUCT_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "Meters/Name must derive with zero diagnostics; got:\n${out.kettleWarnings}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled = ScalaOracle.compile(
            mapOf(
                "Consumer.scala" to
                    """
                    package kettle.consumer.vc62construct
                    import kettle.sample.{Meters, Name}

                    object Consumer:
                      def run: String = Meters(5.0).v.toString + "|" + Name("abc").s
                    """.trimIndent(),
            ),
            consumerOut,
            extraClasspath = [out.classesDir, kotlinStdlibJar],
            options = ["-Werror"],
        )
        assertTrue(
            compiled.success,
            "constructing via the companion apply must compile under -Werror:\n" + compiled.output,
        )

        val result = ScalaOracle.invokeObjectMethod(
            [consumerOut, out.classesDir, kotlinStdlibJar],
            "kettle.consumer.vc62construct.Consumer",
            "run",
        )
        assertEquals(
            "5.0|abc",
            result,
            "Scala-constructed Meters(5.0)/Name(\"abc\") must round-trip through the companion apply -> box-impl path",
        )
    }
}
