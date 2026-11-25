package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Assumptions.assumeTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

private const val FUNCTION0 = "Lkotlin/jvm/functions/Function0;"
private const val FUNCTION1 = "Lkotlin/jvm/functions/Function1;"
private const val FUNCTION2 = "Lkotlin/jvm/functions/Function2;"
private const val CLASS_TAG = "Lscala/reflect/ClassTag;"

private val census: List<Path> = System
    .getProperty("kettle.arrowCensus.arrow-core.files")
    .split(File.pathSeparatorChar)
    .filter { it.isNotBlank() }
    .map { Path.of(it) }

private val coreJar: Path = census.single { it.fileName.toString().startsWith("arrow-core-jvm-") }

private val kettleRuntimeJar: Path = Path.of(
    Class
        .forName("halotukozak.kettle.runtime.FutureContinuation")
        .protectionDomain.codeSource.location
        .toURI(),
)

private val derived: DerivedJarResult by lazy {
    val work = Files.createTempDirectory("kettle-classtag-smoke")
    Runtime.getRuntime().addShutdownHook(Thread { work.toFile().deleteRecursively() })
    val assembled = DerivedJarAssembler.assemble(
        plainJar = coreJar,
        classpath = census - coreJar + listOf(kettleRuntimeJar),
        workRoot = work.resolve("work"),
        outJar = work.resolve("arrow-core-derived.jar"),
    )
    DerivedJarResult(assembled.jar, assembled.skipped, census - coreJar + listOf(kettleRuntimeJar))
}

/**
 * The reified `catch` and `recover` functions of arrow-core take a trailing `using ClassTag` in the derived
 * jar. Their bodies hold a try/catch that the derivation replays, and before the exception table was
 * replayed a variant forwarding to an unrewritten multi-file part threw on a real JVM. Each variant is
 * called here from Scala compiled `-Werror` and run on a real JVM, and its executed value is asserted. A
 * variant the derivation does not emit is a recorded refusal (the test is skipped with that reason), not a
 * failure.
 *
 * Variants at the pinned arrow-core release: the `Either` receiver `catch`, three `Raise` `catch` forms
 * (block with handler, block with transform and handler, and the curried receiver form) and `recover`.
 */
class ReifiedClassTagSmokeTest {
    private fun emitted(prefix: String): Boolean = ClassTagVariantScan.signatures(derived.derivedJar).any {
        it.startsWith(prefix)
    }

    private fun assertVariant(
        prefix: String,
        name: String,
        body: String,
        expected: String,
        tmp: Path,
    ) {
        assumeTrue(emitted(prefix)) { "refused: no ClassTag variant $prefix is emitted" }
        val source = """
            |package kettle.smoke.classtag
            |object $name {
            |  def run(): String = {
            |${body.prependIndent("    ")}
            |  }
            |}
        """.trimMargin()
        val value = ConsumerJarOracle.assertRoundTripsAgainst(
            mapOf("$name.scala" to source),
            tmp.resolve("out"),
            derived,
            "kettle.smoke.classtag.$name",
            "run",
            expected,
        )
        value shouldEqual expected
    }

    @Test
    fun `Raise catch with a handler runs from a Scala caller`(
        @TempDir tmp: Path,
    ) = assertVariant(
        prefix = "RaiseKt\$package\$.catch:($FUNCTION0$FUNCTION1$CLASS_TAG)",
        name = "RaiseCatchHandler",
        body = """
            val handled = arrow.core.raise.`catch`[IllegalStateException, String](
              () => throw new IllegalStateException("x"), e => "handled " + e.getMessage)
            val fine = arrow.core.raise.`catch`[IllegalStateException, String](() => "fine", e => "handled")
            val other = try {
              arrow.core.raise.`catch`[IllegalStateException, String](
                () => throw new IllegalArgumentException("y"), e => "handled")
            } catch { case e: IllegalArgumentException => "rethrown " + e.getMessage }
            handled + "|" + fine + "|" + other
        """.trimIndent(),
        expected = "handled x|fine|rethrown y",
        tmp = tmp,
    )

    @Test
    fun `Raise catch with a transform and a handler runs from a Scala caller`(
        @TempDir tmp: Path,
    ) = assertVariant(
        prefix = "RaiseKt\$package\$.catch:($FUNCTION0$FUNCTION1$FUNCTION1$CLASS_TAG)",
        name = "RaiseCatchTransform",
        body = """
            val fine = arrow.core.raise.`catch`[IllegalStateException, String, String](
              () => "fine", s => s + "!", e => "handled")
            val handled = arrow.core.raise.`catch`[IllegalStateException, String, String](
              () => throw new IllegalStateException("x"), s => s + "!", e => "handled " + e.getMessage)
            fine + "|" + handled
        """.trimIndent(),
        expected = "fine!|handled x",
        tmp = tmp,
    )

    @Test
    fun `Raise catch on a Raise block runs from a Scala caller`(
        @TempDir tmp: Path,
    ) = assertVariant(
        prefix = "RaiseKt\$package\$.catch:($FUNCTION1$FUNCTION2$CLASS_TAG)",
        name = "RaiseCatchBlock",
        body = """
            val guarded = arrow.core.raise.`catch`[IllegalStateException, String, String](
              (r: arrow.core.raise.Raise[String]) => throw new IllegalStateException("x"))(
              (r: arrow.core.raise.Raise[String], t: IllegalStateException) => "handled " + t.getMessage)
            arrow.core.raise.either[String, String](guarded).toString
        """.trimIndent(),
        expected = "Either.Right(handled x)",
        tmp = tmp,
    )

    @Test
    fun `Raise recover with a catch handler runs from a Scala caller`(
        @TempDir tmp: Path,
    ) = assertVariant(
        prefix = "RaiseKt\$package\$.recover:($FUNCTION1$FUNCTION1$FUNCTION1$CLASS_TAG)",
        name = "RaiseRecover",
        body = """
            arrow.core.raise.recover[IllegalStateException, String, String](
              (r: arrow.core.raise.Raise[String]) => throw new IllegalStateException("x"),
              e => "raised " + e,
              e => "caught " + e.getMessage)
        """.trimIndent(),
        expected = "caught x",
        tmp = tmp,
    )

    @Test
    fun `Either catch runs from a Scala caller`(
        @TempDir tmp: Path,
    ) = assertVariant(
        prefix = "EitherKt\$package\$.catch:(Larrow/core/Either;$FUNCTION2$CLASS_TAG)",
        name = "EitherCatch",
        body = """
            val left: arrow.core.Either[Throwable, Int] =
              new arrow.core.Either.Left[Throwable](new IllegalStateException("x"))
            arrow.core.`catch`[String, IllegalStateException, Int](left)((r, t) => 7).toString
        """.trimIndent(),
        expected = "Either.Right(7)",
        tmp = tmp,
    )

    @Test
    fun `the derived jar carries exactly the ClassTag variants this file calls`() {
        val variants = ClassTagVariantScan.signatures(derived.derivedJar).filterNot { it.startsWith("Map\$package\$.") }
        variants.sorted() shouldEqual listOf(
            "EitherKt\$package\$.catch:(Larrow/core/Either;Lkotlin/jvm/functions/Function2;Lscala/reflect/ClassTag;)Larrow/core/Either;",
            "RaiseKt\$package\$.catch:(Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            "RaiseKt\$package\$.catch:(Lkotlin/jvm/functions/Function0;Lkotlin/jvm/functions/Function1;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
            "RaiseKt\$package\$.catch:(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function2;Lscala/reflect/ClassTag;)Lkotlin/jvm/functions/Function1;",
            "RaiseKt\$package\$.catch:(Lkotlin/jvm/functions/Function2;Lkotlin/jvm/functions/Function3;Lscala/reflect/ClassTag;)Lkotlin/jvm/functions/Function2;",
            "RaiseKt\$package\$.recover:(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;Lscala/reflect/ClassTag;)Ljava/lang/Object;",
        )
    }
}
