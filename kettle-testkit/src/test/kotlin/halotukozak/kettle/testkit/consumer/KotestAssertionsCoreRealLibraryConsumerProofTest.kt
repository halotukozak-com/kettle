package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.testkit.testing.shouldNotCompile
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `io.kotest:kotest-assertions-core-jvm:6.2.6` jar is derived through the REAL
 * production [DerivedJarAssembler], compiled against by a real Scala 3 consumer under `-Werror`, and
 * executed on a real JVM. Scope is the non-reified matcher DSL only (`shouldBe`, `shouldContain`,
 * `shouldHaveSize`, `shouldBeEmpty`/`shouldBeBlank`, and the `KClass`-taking `shouldBeInstanceOf`
 * overload) -- no `Spec` class hierarchy, no `kotest-runner-junit5`, no `kotest-framework-engine` (those
 * are JUnit5-`TestEngine`-discovered, not `ConsumerJarOracle`-callable).
 *
 * `shouldBeInstanceOf`/`shouldBeTypeOf` in `io.kotest.matchers.types` each carry a plain, non-inline
 * `KClass<T>`-taking overload (the real entry point called here) next to an `inline fun <reified T>` no-arg
 * overload under the identical report name `Matchers.shouldBeInstanceOf`. The report cannot tell those
 * overloads apart, so the gate below asserts the reified refusal PRESENT rather than the name absent, and
 * leaves the KClass-taking overload to a real `-Werror` compile and JVM execution.
 *
 * Kotlin's `Any?` extension receiver surfaces in the derived TASTY as `Object`, so the Scala probes type
 * their receiver as `AnyRef`; a Scala `Any` (which also admits `AnyVal`) does not conform.
 */
class KotestAssertionsCoreRealLibraryConsumerProofTest {
    private val files: List<Path> = withClue(
        "kettle.kotestAssertionsCoreJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.kotestAssertionsCoreJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path = withClue({
        "expected exactly one kotest-assertions-core-jvm-6.2.6.jar (exact filename) in the resolved file list: $files"
    }) {
        files.singleOrNull { it.fileName.toString() == "kotest-assertions-core-jvm-6.2.6.jar" }.shouldNotBeNull()
    }

    private val siblings: List<Path> = files.filterNot { it == libJar }

    /** Drives the real jar through the REAL production assembler, printing a full report BEFORE any
     *  assertion runs -- a red run must never destroy its own evidence. */
    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("work"),
            outJar = tmp.resolve("kotest-assertions-core-derived.jar"),
        )
        val tastyKeys = DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()
        println(
            buildString {
                appendLine(
                    "[KotestAssertionsCoreRealLibraryConsumerProofTest] Scala matrix leg: ${ScalaOracle.scalaVersion}",
                )
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] lib jar: $libJar")
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] siblings: $siblings")
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] derived jar: ${d.jar}")
                appendLine(
                    "[KotestAssertionsCoreRealLibraryConsumerProofTest] frontEndDiagnostics (${d.frontEndDiagnostics.size}):",
                )
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine(
                    "[KotestAssertionsCoreRealLibraryConsumerProofTest] mapperUnsupported (${d.mapperUnsupported.size}):",
                )
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("[KotestAssertionsCoreRealLibraryConsumerProofTest] derived .tasty entries: $tastyKeys")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and none of the non-reified matcher smoke call sites is skipped or refused`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val mapperUnsupportedText = d.mapperUnsupported.map { it.render() }
        println("KOTEST-ASSERTIONS-CORE-SKIPPED: ${d.skipped.size}")
        d.skipped.forEach { println("  $it") }
        println("KOTEST-ASSERTIONS-CORE-UNSUPPORTED: ${d.mapperUnsupported.size}")
        mapperUnsupportedText.forEach { println("  $it") }

        // The report names a top-level function `<file facade>.<member>` (e.g. `Should.shouldBe`), and a
        // runtime-backing skip `<jvm package path>/<facade>$package$.<member>`. `Matchers.` is shared by the
        // string and types packages, so the mapperUnsupported check is deliberately over-strict for the
        // string matchers.
        val calledMembers = [
            Triple("io/kotest/matchers", "Should", "shouldBe"),
            Triple("io/kotest/matchers/collections", "Size", "shouldHaveSize"),
            Triple("io/kotest/matchers/string", "Matchers", "shouldContain"),
            Triple("io/kotest/matchers/string", "Matchers", "shouldBeEmpty"),
            Triple("io/kotest/matchers/string", "Matchers", "shouldBeBlank"),
        ]
        calledMembers.forAll { (packagePath, facade, member) ->
            d.mapperUnsupported.filter { it.declarationName.toString() == "$facade.$member" }.shouldBeEmpty()
            d.skipped
                .filter { declarationNameOf(it) == $$"$$packagePath/$$facade$package$.$$member" }
                .shouldBeEmpty()
            d.frontEndDiagnostics.filter { it.subject.toString() == member }.shouldBeEmpty()
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `shouldBe, shouldContain, shouldBeEmpty and shouldBeBlank return the real matched value against a real String fixture`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.*
            import io.kotest.matchers.string.*

            object StringProbe {
              def run: String = {
                val base = "alpha"
                val r1 = base.shouldBe("alpha")
                val r2 = base.shouldContain("lph")
                val r3 = "".shouldBeEmpty()
                val r4 = "   ".shouldBeBlank()
                r1 + "|" + r2 + "|" + r3 + "|" + r4
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-string")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("StringProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] StringProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.StringProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-1: $value")
        val parts = (value as String).split("|")
        parts[0] shouldEqual "alpha"
        parts[1] shouldEqual "alpha"
        parts[2] shouldEqual ""
        parts[3] shouldEqual "   "
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `shouldHaveSize returns the real receiver collection against a real List fixture`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.collections.*

            object SizeProbe {
              def run: String = {
                val xs: java.util.List[Integer] = java.util.Arrays.asList(1, 2, 3)
                val sized = xs.shouldHaveSize(3)
                val buf = new StringBuilder()
                val it = sized.iterator()
                while (it.hasNext) {
                  buf.append(it.next())
                  if it.hasNext then buf.append(",")
                }
                buf.toString
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-size")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SizeProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] SizeProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.SizeProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-2: $value")
        value shouldEqual "1,2,3"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the KClass-taking shouldBeInstanceOf is the real, callable, non-reified entry point`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.types.*

            object InstanceOfProbe {
              def run: String = {
                val any: AnyRef = "alpha"
                val kClass = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[String])
                val typed = any.shouldBeInstanceOf(kClass)
                typed
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-instanceof")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("InstanceOfProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotestAssertionsCoreRealLibraryConsumerProofTest] InstanceOfProbe compiler output:\n${result.output}",
        )
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.InstanceOfProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-3: $value")
        value shouldEqual "alpha"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `bounded reified matchers get a ClassTag variant`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val variants = ClassTagVariantScan.variants(d.jar)
        println("KOTEST-ASSERTIONS-CORE-CLASSTAG-VARIANTS: ${variants.size} $variants")
        withClue("skips: ${d.skipped}") {
            [
                "shouldBeWithin",
                "shouldNotBeWithin",
                "shouldHaveAnnotation",
                "customComparison",
                "shouldThrow",
                "shouldThrowUnit",
                "shouldThrowWithMessage",
                "shouldThrowUnitWithMessage",
                "shouldThrowSoftly",
                "shouldNotThrow",
                "shouldNotThrowUnit",
                "shouldThrowExactly",
                "shouldThrowExactlyUnit",
                "shouldNotThrowExactly",
                "shouldNotThrowExactlyUnit",
            ].forAll { name ->
                variants.filter { it.endsWith(".$name") }.shouldHaveSize(1)
            }
            // The full overload and the one dropping the defaulted block.
            variants.filter { it.endsWith(".shouldBeFailure") }.shouldHaveSize(2)
            variants shouldHaveSize 53
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived subtype matchers built from anonymous classes pass and fail on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        val variants = ClassTagVariantScan.variants(d.jar)
        println("KOTEST-ASSERTIONS-CORE-ANONYMOUS-CLASS-VARIANTS: ${variants.size} $variants")
        withClue("skips: ${d.skipped}") {
            ["shouldBeSubtypeOf", "shouldNotBeSubtypeOf", "beSubtypeOf"].forAll { name ->
                variants.filter { it.endsWith(".$name") }.shouldHaveSize(1)
            }
        }

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.reflection.*

            object SubtypeProbe {
              private def messageOf(block: => Unit): String =
                try { block; "no failure" } catch { case e: AssertionError => e.getMessage }

              def run: String = {
                val string = kotlin.jvm.JvmClassMappingKt.getKotlinClass(classOf[String])
                shouldBeSubtypeOf[CharSequence](string)()
                shouldNotBeSubtypeOf[Number](string)()
                val passing = beSubtypeOf[CharSequence]().test(string).passed()
                val failing = beSubtypeOf[Number]().test(string).passed()
                val failure = messageOf { shouldBeSubtypeOf[Number](string)() }
                passing.toString + "|" + failing + "|" + failure
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-subtype")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("SubtypeProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] SubtypeProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.SubtypeProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-SUBTYPE: $value")
        val [passing, failing, failure] = value.toString().split("|")
        passing shouldEqual "true"
        failing shouldEqual "false"
        failure shouldContain "Number"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived shouldHaveAnnotation passes on an annotated class and fails on a bare one`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.types.*

            @java.lang.Deprecated
            class Annotated
            class Bare

            object AnnotationProbe {
              def run: String = {
                shouldHaveAnnotation[Annotated, java.lang.Deprecated](classOf[Annotated])()
                val failure =
                  try {
                    shouldHaveAnnotation[Bare, java.lang.Deprecated](classOf[Bare])()
                    "no failure"
                  } catch {
                    case e: AssertionError => e.getMessage
                  }
                failure
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-annotation")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("AnnotationProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] AnnotationProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.AnnotationProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-ANNOTATION: $value")
        value.toString() shouldContain "Bare"
        value.toString() shouldContain "Deprecated"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived shouldThrow returns a matching exception and fails on none or another type`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.assertions.throwables.shouldThrow

            object ThrowProbe {
              private def messageOf(block: => Unit): String =
                try { block; "no failure" } catch { case e: AssertionError => e.getMessage }

              def run: String = {
                val caught = shouldThrow[IllegalStateException](() => throw new IllegalStateException("boom"))
                val none = messageOf { shouldThrow[IllegalStateException](() => "fine"); () }
                val other = messageOf {
                  shouldThrow[IllegalStateException](() => throw new IllegalArgumentException("nope")); ()
                }
                caught.getMessage + "|" + none + "|" + other
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-throw")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("ThrowProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] ThrowProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.ThrowProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-THROW: $value")
        val [caught, none, other] = value.toString().split("|")
        caught shouldEqual "boom"
        none shouldContain "IllegalStateException"
        other shouldContain "IllegalArgumentException"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the reified shouldBeInstanceOf takes a ClassTag and runs with and without a block`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.types.*

            object InstanceProbe {
              def run: String = {
                val any: AnyRef = "alpha"
                val plain = shouldBeInstanceOf[String](any)()
                var seen = "none"
                shouldBeInstanceOf[String](any)(new kotlin.jvm.functions.Function1[String, Unit] {
                  def invoke(s: String): Unit = seen = s
                })
                val failure =
                  try {
                    shouldBeInstanceOf[Integer](any)()
                    "no failure"
                  } catch {
                    case e: AssertionError => e.getMessage
                  }
                plain + "|" + seen + "|" + failure
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-instance")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("InstanceProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println("[KotestAssertionsCoreRealLibraryConsumerProofTest] InstanceProbe compiler output:\n${result.output}")
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.InstanceProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-INSTANCE: $value")
        val [plain, seen, failure] = value.toString().split("|")
        plain shouldEqual "alpha"
        seen shouldEqual "alpha"
        failure shouldContain "is of type kotlin.String"
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the derived shouldBeAnnotatedWith runs with the default block taken and with a block supplied`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)

        //language=Scala
        val src = """
            package kettle.consumer.kotest
            import io.kotest.matchers.reflection.*

            @java.lang.Deprecated
            class Annotated
            class Bare

            object DefaultBlockProbe {
              private def kClass(cls: Class[?]) = kotlin.jvm.JvmClassMappingKt.getKotlinClass(cls)

              def run: String = {
                shouldBeAnnotatedWith[java.lang.Deprecated](kClass(classOf[Annotated]))()
                var seen = "none"
                shouldBeAnnotatedWith[java.lang.Deprecated](kClass(classOf[Annotated]))(
                  (a: java.lang.Deprecated) => { seen = a.annotationType.getSimpleName }
                )
                val failure =
                  try {
                    shouldBeAnnotatedWith[java.lang.Deprecated](kClass(classOf[Bare]))()
                    "no failure"
                  } catch {
                    case e: AssertionError => e.getMessage
                  }
                seen + "|" + failure
              }
            }
        """.trimIndent()
        val outDir = tmp.resolve("out-default-block")
        val result = ConsumerJarOracle.compileAgainst(
            mapOf("DefaultBlockProbe.scala" to src),
            outDir,
            listOf(d.jar) + siblings,
        )
        println(
            "[KotestAssertionsCoreRealLibraryConsumerProofTest] DefaultBlockProbe compiler output:\n${result.output}",
        )
        result.shouldCompile()

        val value = ConsumerJarOracle.run(
            DerivedJarResult(d.jar, d.skipped, extraRuntimeJars = siblings),
            outDir,
            "kettle.consumer.kotest.DefaultBlockProbe",
            "run",
        )
        println("KOTEST-ASSERTIONS-CORE-E2E-DEFAULT-BLOCK: $value")
        val [seen, failure] = value.toString().split("|")
        seen shouldEqual "Deprecated"
        failure shouldContain "Bare"
    }
}
