package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The real, unmodified `com.github.ajalt.clikt:clikt-jvm:5.1.0` jar is derived through the real production
 * [DerivedJarAssembler], and a real Scala 3 consumer subclasses the derived `CliktCommand`, registers an
 * argument and an option, parses a real argument vector and reads back the parsed values.
 *
 * Gradle publishes the headline jar of this coordinate as `clikt-mordant-jvm.jar` and the `clikt-core-jvm`
 * sibling as `clikt-jvm.jar`, so the headline is selected by exact filename. Kotlin's `val x by argument()`
 * is compile-time sugar over `provideDelegate` followed by `getValue`; the consumer calls both directly, passing
 * a real `KProperty` because Clikt null-checks that parameter.
 */
class CliktRealLibraryConsumerProofTest {
    private val cliktFiles: List<Path> = withClue(
        "kettle.cliktJvm.files is not set -- run via Gradle: ./gradlew :kettle-testkit:test",
    ) {
        System.getProperty("kettle.cliktJvm.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val libJar: Path =
        withClue("expected exactly one clikt-mordant-jvm.jar (exact filename) in: $cliktFiles") {
            cliktFiles.singleOrNull { it.fileName.toString() == "clikt-mordant-jvm.jar" }.shouldNotBeNull()
        }
    private val siblings: List<Path> = cliktFiles.filterNot { it == libJar }

    private fun derive(tmp: Path): DerivedJarAssembler.DerivedJar {
        val d = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve("clikt-work"),
            outJar = tmp.resolve("clikt-derived.jar"),
        )
        val prefix = "[CliktRealLibraryConsumerProofTest]"
        println(
            buildString {
                appendLine("$prefix Scala matrix leg: ${ScalaOracle.scalaVersion}")
                appendLine("$prefix plain jar: $libJar")
                appendLine("$prefix classpath: $siblings")
                appendLine("$prefix derived jar: ${d.jar}")
                appendLine("$prefix frontEndDiagnostics (${d.frontEndDiagnostics.size}):")
                d.frontEndDiagnostics.forEach { appendLine("  $it") }
                appendLine("$prefix skipped (${d.skipped.size}):")
                d.skipped.forEach { appendLine("  $it") }
                appendLine("$prefix mapperUnsupported (${d.mapperUnsupported.size}):")
                d.mapperUnsupported.forEach { appendLine("  ${it.render()}") }
                appendLine("$prefix derived .tasty entries: ${DerivedTastyInspector.tastyEntries(d.jar).keys.sorted()}")
            },
        )
        return d
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the real jar derives and the entry points this test drives are not refused`(
        @TempDir tmp: Path
    ) {
        val d = derive(tmp)
        val refused = d.mapperUnsupported.map { it.declarationName.toString() }
        println("CLIKT-SKIPPED: ${d.skipped.size}")
        println("CLIKT-UNSUPPORTED: ${d.mapperUnsupported.size}")
        println("CLIKT-FRONTEND-DIAGNOSTICS: ${d.frontEndDiagnostics.size}")
        println("CLIKT-REFUSED-NAMES: ${refused.distinct().sorted()}")

        d.skipped.shouldBeEmpty()
        // The headline jar holds CliktCommand and the Mordant-backed pieces; argument(), option() and parse()
        // live in the clikt-core-jvm sibling, which stays un-derived. CliktTesting.test really is refused, so a
        // non-empty match proves the exact-name check can match.
        refused shouldContain "CliktTesting.test"
        refused
            .filter { it.contains("CliktCommand.<init>") || it == "com.github.ajalt.clikt.core.CliktCommand" }
            .shouldBeEmpty()
        DerivedTastyInspector.tastyEntries(d.jar).keys shouldContain
            "com/github/ajalt/clikt/core/CliktCommand.tasty"
        d.frontEndDiagnostics.filter { it.subject == "CliktCommand" }.shouldBeEmpty()
        withClue("a front-end diagnostic outside the Mordant context files: ${d.frontEndDiagnostics}") {
            d.frontEndDiagnostics.shouldNotBeEmpty()
            d.frontEndDiagnostics.forAll { it.location.toString() shouldContain "Mordant" }
        }
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `a Scala subclass of CliktCommand registers an argument and an option and parses real values`(
        @TempDir tmp: Path,
    ) {
        val d = derive(tmp)
        val derived = DerivedJarResult(derivedJar = d.jar, skipped = d.skipped, extraRuntimeJars = siblings)

        val sources = mapOf(
            "CliktConsumer.scala" to """
                package kettle.consumer.clikt

                import com.github.ajalt.clikt.core.{BaseCliktCommand, CliktCommand, CoreCliktCommandKt, ParameterHolder}
                import com.github.ajalt.clikt.parameters.arguments.ArgumentKt
                import com.github.ajalt.clikt.parameters.options.OptionWithValuesKt

                object Props {
                  def of(name: String): kotlin.reflect.KProperty[?] = {
                    kotlin.jvm.internal.Reflection.property1(
                      new kotlin.jvm.internal.PropertyReference1Impl(classOf[CliktSmokeCommand], name, "get" + name, 0))
                  }
                }

                class CliktSmokeCommand extends CliktCommand("smoke") {
                  val nameArg = {
                    ArgumentKt.argument(this, "name", "a name", java.util.Map.of(), null).provideDelegate(this, Props.of("nameArg"))
                  }
                  val greetingOpt = {
                    OptionWithValuesKt.option(this, Array("--greeting"), "a greeting prefix", null, false, null,
                      java.util.Map.of(), null, null, false).provideDelegate(this, Props.of("greetingOpt"))
                  }

                  override def run(): Unit = ()
                }

                object CliktConsumer {
                  def run(): String = {
                    val cmd = new CliktSmokeCommand()
                    CoreCliktCommandKt.parse(cmd, Array("kettle", "--greeting", "hi"))
                    cmd.nameArg.getValue(cmd, Props.of("nameArg")) + "|" + cmd.greetingOpt.getValue(cmd, Props.of("greetingOpt")) + "|" + cmd.getCommandName()
                  }
                }
            """.trimIndent(),
        )

        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            sources = sources,
            outDir = tmp.resolve("clikt-out"),
            derived = derived,
            objectFqn = "kettle.consumer.clikt.CliktConsumer",
            methodName = "run",
            expected = "kettle|hi|smoke",
        )
        println("CLIKT-RESULT: $value")
        value shouldBe "kettle|hi|smoke"
    }
}
