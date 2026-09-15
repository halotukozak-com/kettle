package dev.kettle.plugin

import dev.kettle.plugin.support.ArrowEmittedClasspath
import dev.kettle.plugin.support.KettleEmittedOutput
import dev.kettle.testkit.ScalaCompileResult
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
 * Exercises real Arrow extension functions end to end, against vendored arrow-core source rather than a
 * hand-built fixture -- Arrow's entire public API is delivered via extension functions, so this is the
 * test that most directly proves that machinery works. A single call exercises multifile-facade naming,
 * the `MODULE$` forwarder (without it every call below throws `NoSuchFieldError: MODULE$`), method-level
 * type parameters combined with an applied return type, and function-typed (higher-order) members/
 * extensions such as `.map`/`.flatMap`/`.mapLeft`/`.fold`. Calling a genuine INSTANCE MEMBER (`.mapLeft`,
 * below) proves real execution directly; a bare top-level EXTENSION sharing its name across multiple
 * receiver files (`.flatMap`/`.map`, e.g. both `Either.kt` and `Ior.kt`) hits a separate, already-documented
 * cross-file ambiguity instead.
 *
 * Facade naming: the Scala 3 facade for a Kotlin file's top-level declarations is named from the SOURCE
 * FILE, not the JVM `@file:JvmName`/`@file:JvmMultifileClass` annotation: `Either.kt` -> `Either$package`,
 * so `.right()`/`.left()`/`.flatten()`/`.merge()`/... all live at `arrow/core/Either$package.tasty`,
 * entirely separate from `arrow/core/Either.tasty` (the sealed class itself) and from the JVM-only
 * `EitherKt`/`EitherKt__EitherAKt` classes (those exist for kotlinc's own bytecode and for the MODULE$
 * forwarder target; a Scala 3 consumer never references them by name).
 */
class ArrowExtensionFunctionAcceptanceTest {
    companion object {
        private fun compile(
            out: KettleEmittedOutput,
            tmp: Path,
            fileName: String,
            source: String,
            werror: Boolean = true,
        ): ScalaCompileResult =
            // kotlinStdlibJar on the compile classpath too (not just execution, below): Kettle's TASTY can
            // reference the real kotlin.jvm.functions.FunctionN class, which scalac needs to resolve at
            // compile time -- harmless to add unconditionally for tests in this file that never reference
            // it.
            ScalaOracle.compile(
                mapOf(fileName to source),
                Files.createTempDirectory(tmp, "scala-out"),
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = if (werror) listOf("-Werror") else emptyList(),
            )

        /** Test-harness-only classpath addition: a real consumer of a Kettle-built library needs kotlin-stdlib transitively. */
        private val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }
    }

    @Test
    fun `which arrow extension functions kettle emitted`() {
        val out = ArrowEmittedClasspath.output
        val packageFacades = out.files.filter { it.startsWith("arrow/core/") && it.endsWith("\$package.tasty") }
        assertTrue(
            packageFacades.isNotEmpty(),
            "expected at least one arrow/core/*\$package.tasty facade (Kotlin top-level/extension functions) " +
                "to survive; facades found: $packageFacades; all files: ${out.files}; " +
                "kettleWarnings: ${out.kettleWarnings}",
        )
        assertTrue(
            packageFacades.contains("arrow/core/Either\$package.tasty"),
            "expected Either.kt's top-level extensions (right/left/flatten/merge/...) at " +
                "arrow/core/Either\$package.tasty; facades found: $packageFacades; all files: ${out.files}",
        )
        assertTrue(
            packageFacades.contains("arrow/core/Option\$package.tasty"),
            "expected Option.kt's top-level extensions (some/none/flatten/...) at " +
                "arrow/core/Option\$package.tasty; facades found: $packageFacades; all files: ${out.files}",
        )
    }

    @Test
    fun `a scala 3 consumer calls a real arrow extension function with dot syntax and executes`(
        @TempDir tmp: Path,
    ) {
        val out = ArrowEmittedClasspath.output
        //language=Scala
        val consumer =
            """
            package kettle.consumer.arrowext
            import arrow.core.right

            object ArrowExtConsumer:
              def run: String = 7.right().toString
            """.trimIndent()
        val compiled = compile(out, tmp, "ArrowExtConsumer.scala", consumer)
        assertTrue(
            compiled.success,
            "consumer compilation against Kettle TASTY failed for arrow.core.right (a NoSuchFieldError: " +
                "MODULE$ at runtime would mean 08-05's forwarder did not reach Either\$package; a " +
                "NoSuchMethodError-shaped failure would mean the generic descriptor derivation is wrong, see " +
                "08-06 Task 2):\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.arrowext.ArrowExtConsumer",
            "run",
        ) as String
        assertEquals("Either.Right(7)", result)
    }

    @Test
    fun `the same extension function on a value producing the opposite branch executes with a different value`(
        @TempDir tmp: Path,
    ) {
        val out = ArrowEmittedClasspath.output
        //language=Scala
        val consumer =
            """
            package kettle.consumer.arrowext
            import arrow.core.left

            object ArrowExtLeftConsumer:
              def run: String = "boom".left().toString
            """.trimIndent()
        val compiled = compile(out, tmp, "ArrowExtLeftConsumer.scala", consumer)
        assertTrue(
            compiled.success,
            "consumer compilation against Kettle TASTY failed for arrow.core.left:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.arrowext.ArrowExtLeftConsumer",
            "run",
        ) as String
        assertEquals("Either.Left(boom)", result)
    }

    @Test
    fun `a wrong receiver type is genuinely rejected`(
        @TempDir tmp: Path,
    ) {
        val out = ArrowEmittedClasspath.output
        // `.right()`/`.left()` are generic over every receiver type (`fun <A> A.right()`), so they can't
        // demonstrate a receiver-type rejection themselves. `Either<A, Either<A, B>>.flatten()` (Either.kt)
        // is genuinely receiver-constrained: its receiver is itself an applied generic type. `7.right()`
        // has type `Either[Nothing, Int]`, whose inner value is `Int`, not itself an `Either` -- calling
        // `.flatten()` on it must be rejected by real scalac, proving dot-syntax resolution came from
        // Kettle's TASTY EXTENSION tagging bound to the declared receiver shape, not anything permissive.
        //language=Scala
        val consumer =
            """
            package kettle.consumer.arrowext
            import arrow.core.right
            import arrow.core.flatten

            object WrongReceiverConsumer:
              def run: String = 7.right().flatten().toString
            """.trimIndent()
        // No -Werror: a genuine type-mismatch error is expected, not a warning promoted to an error.
        val compiled = compile(out, tmp, "WrongReceiverConsumer.scala", consumer, werror = false)
        assertFalse(
            compiled.success,
            "expected Either[Nothing, Int]#flatten() (Int is not itself an Either) to be genuinely rejected:\n" +
                compiled.output,
        )
    }

    @Test
    fun `two same-named arrow extension functions exist on different receivers but real arrow cannot exercise EXT-02's dual-import resolution`() {
        val out = ArrowEmittedClasspath.output
        // A REAL same-named pair on different receivers, both zero-parameter (neither has a function-typed
        // parameter of its own, so neither is refused via KOTLIN_FUNCTION_TYPE):
        //   Either.kt:  fun <A, B> Either<A, Either<A, B>>.flatten(): Either<A, B>
        //   Option.kt:  fun <A> Option<Option<A>>.flatten(): Option<A>
        val packageFacades = out.files.filter { it.startsWith("arrow/core/") && it.endsWith("\$package.tasty") }
        assertTrue(
            packageFacades.contains("arrow/core/Either\$package.tasty") &&
                packageFacades.contains("arrow/core/Option\$package.tasty"),
            "expected both Either\$package and Option\$package to survive so their respective flatten() " +
                "extensions could even be considered; facades found: $packageFacades",
        )
        // A plain substring match on "flatten" is too broad here: real Arrow ALSO declares
        // `Ior<A, Ior<A, B>>.flatten()` (Ior.kt) and `Iterable<Iterable<...>>.flattenOrAccumulate` (both
        // genuinely refused -- Kotlin function type), which would otherwise false-positive this check.
        // The two overloads THIS test is about are Either's and Option's, named "Either.flatten"/
        // "Option.flatten" in a rendered warning (KotlinToScala3Mapper.mapFunction's own `"$ownerFullName.
        // ${fn.name}"` fullName format).
        assertTrue(
            out.kettleWarnings.none { it.contains("Either.flatten") || it.contains("Option.flatten") },
            "expected neither Either.flatten() nor Option.flatten() to be refused (neither has a " +
                "function-typed parameter of its own); warnings were: ${out.kettleWarnings}",
        )
        // Not exercised here: the "imported together, both resolve" claim. Against real scalac 3.8.4,
        // Scala 3's SIP-54 multi-source extension-method resolution activates only when each same-named
        // candidate is reached through an explicit import of its own named container (a Kotlin `object`
        // wrapping the extension) -- see `ExtensionAmbiguityAcceptanceTest`'s object-wrapped fixture. A
        // single import of two bare top-level same-named extensions does not engage multi-candidate
        // resolution at all; it resolves to whichever wins ordinary shadowing, producing a wrong-receiver-
        // type failure for the loser rather than success or an "Ambiguous extension methods" diagnostic.
        // Real Arrow never wraps its extension functions in a Kotlin `object` -- both `flatten()` overloads
        // above are bare top-level declarations, so they structurally cannot engage SIP-54. This is a fact
        // about how the real-world library is shaped, not a gap here: `ExtensionAmbiguityAcceptanceTest`
        // separately exercises SIP-54 itself end to end with synthetic object-wrapped fixtures; this test
        // just records why unmodified real Arrow source can't additionally exercise it.
    }

    @Test
    fun `a real Arrow member with a Kotlin function-typed parameter now executes`(
        @TempDir tmp: Path,
    ) {
        val out = ArrowEmittedClasspath.output
        // Either.kt's real `mapLeft` member (`public inline fun <C> mapLeft(f: (A) -> C): Either<C, B>`) is
        // declared INSIDE the Either class body, not a top-level extension -- chosen over `flatMap`/`map`
        // to avoid the cross-file same-name-extension ambiguity described in this file's own dual-
        // `flatten()` test: real Arrow declares `flatMap`/`map` as bare top-level extensions on multiple
        // receiver types across different files (Either.kt and Ior.kt), so a plain `import
        // arrow.core.flatMap` resolves to whichever wins ordinary shadowing, not necessarily Either's.
        // `mapLeft` used to be refused for having a Kotlin function-typed parameter. Scala3TypeMapping now
        // maps that function type to the real kotlin.jvm.functions.Function1 class instead of the fictional
        // kotlin.Function1 that crashed consumers, and a plain Scala lambda literal SAM-converts directly
        // to it -- no bridging code anywhere in Kettle. Proven here with real execution.
        //language=Scala
        val consumer =
            """
            package kettle.consumer.arrowext
            import arrow.core.Either

            object ArrowMapLeftConsumer:
              def run: String =
                val left: Either[String, Int] = Either.Left("boom")
                left.mapLeft(s => s.length).toString
            """.trimIndent()
        val compiled = compile(out, tmp, "ArrowMapLeftConsumer.scala", consumer)
        assertTrue(
            compiled.success,
            "consumer compilation against Kettle TASTY failed for Either.mapLeft (a real Kotlin " +
                "function-typed member) -- FIDELITY-07's fix should make this representable:\n" + compiled.output,
        )
        val result = ScalaOracle.invokeObjectMethod(
            listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.arrowext.ArrowMapLeftConsumer",
            "run",
        ) as String
        assertEquals("Either.Left(4)", result, "expected Left(\"boom\").mapLeft(_.length) = Left(4); got: $result")
    }
}
