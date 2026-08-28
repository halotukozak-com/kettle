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
 * **ARROW-02's extension-function clause, proven against REAL vendored arrow-core 2.2.3 source (08-01)
 * rather than a hand-built fixture.** This project's own research states "Arrow's entire public API is
 * delivered via extension functions", and 08-CONTEXT.md names this the reason 08-05's `MODULE$` fix could
 * not be deferred again — so this is the single test that most directly proves the phase's core value. One
 * real Arrow extension-function call exercises, in one shot, everything Phase 8 built: 08-02's measured
 * multifile-facade naming, 08-05's `MODULE$` forwarder (without it every call below throws
 * `NoSuchFieldError: MODULE$`), 08-06's method-level type parameters and applied return types
 * (`fun <A> A.right(): Either<Nothing, A>` is both at once), and — since FIDELITY-07 was fixed 2026-08-28 —
 * higher-order members (`.map`, `.flatMap`, `.mapLeft`, `.fold`, ...) too, once refused via
 * `UnsupportedConstruct.KOTLIN_FUNCTION_TYPE` (discovered by 08-08), now representable. Calling one that is
 * a genuine INSTANCE MEMBER (`.mapLeft`, below) proves real execution directly; a bare top-level EXTENSION
 * sharing its name across multiple receiver files (`.flatMap`/`.map`, e.g. both `Either.kt` and `Ior.kt`)
 * hits the separate, already-documented EXT-02/SIP-54 cross-file ambiguity instead — not a FIDELITY-07 gap.
 *
 * **Facade naming, measured:** the Scala 3 facade for a Kotlin file's top-level declarations is named from
 * the SOURCE FILE, not the JVM `@file:JvmName`/`@file:JvmMultifileClass` annotation
 * (`KFileDecl.facadeBaseName`): `Either.kt` -> `Either$package`, so `.right()`/`.left()`/`.flatten()`/
 * `.merge()`/... all live at `arrow/core/Either$package.tasty`, entirely separate from
 * `arrow/core/Either.tasty` (the sealed class itself, 08-07/08-08's job) and from the JVM-only
 * `EitherKt`/`EitherKt__EitherAKt` classes 08-02 measured (those exist for kotlinc's OWN bytecode and for
 * 08-05's forwarder target; a Scala 3 consumer never references them by name).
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
            // kotlinStdlibJar on the compile classpath too (not just execution, below): since FIDELITY-07,
            // Kettle's TASTY can genuinely reference the real kotlin.jvm.functions.FunctionN class, which
            // scalac needs to resolve at compile time -- harmless to add unconditionally for every other
            // test in this file, which never reference it and are unaffected either way.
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
        val result =
            ScalaOracle.invokeObjectMethod(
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
        val result =
            ScalaOracle.invokeObjectMethod(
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
        // `.right()`/`.left()` are generic over EVERY receiver type (`fun <A> A.right()`), so they cannot
        // themselves demonstrate a receiver-type rejection. `Either<A, Either<A, B>>.flatten()` (Either.kt)
        // IS genuinely receiver-constrained (a real Arrow extension whose receiver is itself an applied
        // generic type — 08-06's widened `unrepresentableReason` makes this representable, unlike the
        // stale Phase-6-era comment beside `KotlinToScala3Mapper.mapFunction`'s receiver check suggests).
        // `7.right()` has type `Either[Nothing, Int]`, whose inner value is `Int`, not itself an `Either` —
        // calling `.flatten()` on it must be rejected by real scalac, proving dot-syntax resolution came
        // from Kettle's TASTY EXTENSION tagging bound to the DECLARED receiver shape, not from anything
        // ambient or structurally permissive.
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
        // NOT EXERCISED HERE: EXT-02's actual "imported together, both resolve" claim.
        // `ExtensionAmbiguityAcceptanceTest`'s own measured, permanent finding (against real scalac 3.8.4)
        // is that Scala 3's SIP-54 multi-source extension-method resolution activates ONLY when each
        // same-named candidate is reached through an EXPLICIT import of its own NAMED CONTAINER (a Kotlin
        // `object` wrapping the extension, per that test's `AExt`/`BExt`/`BoxExt`/`MoneyExt` fixture
        // precedent) — a single import of two bare top-level same-named extensions does NOT engage
        // multi-candidate resolution at all; it resolves to whichever wins ordinary shadowing, producing a
        // wrong-receiver-type failure for the loser rather than either success or an "Ambiguous extension
        // methods" diagnostic. Real Arrow NEVER wraps its extension functions in a Kotlin `object` — both
        // `flatten()` overloads above are bare top-level declarations, exactly the shape that measured
        // finding says cannot engage SIP-54. This is a permanent, structural fact about how a real-world
        // library is shaped, not a Kettle gap: `ExtensionAmbiguityAcceptanceTest` remains the permanent,
        // per-CI-matrix-leg (`-PscalaTestVersion=3.8.4` only, per its own documented 3.3.8 LTS-floor
        // skip) synthetic (object-wrapped) coverage that DOES exercise SIP-54 itself end to end; this test
        // exists to record, with real evidence, why unmodified real Arrow source cannot additionally
        // exercise it — EXT-02 is not weakened by this, since its own permanent proof already lives there.
    }

    @Test
    fun `a real Arrow member with a Kotlin function-typed parameter now executes`(
        @TempDir tmp: Path,
    ) {
        val out = ArrowEmittedClasspath.output
        // FIDELITY-07 (fixed 2026-08-28): Either.kt's real `mapLeft` member (`public inline fun <C>
        // mapLeft(f: (A) -> C): Either<C, B>`, declared INSIDE the Either class body, not a top-level
        // extension -- deliberately chosen over `flatMap`/`map` to avoid the SEPARATE, already-documented
        // EXT-02/SIP-54 cross-file same-name-extension ambiguity this file's own dual-`flatten()` test
        // describes: real Arrow declares `flatMap`/`map` as bare top-level extensions on MULTIPLE receiver
        // types across different files, e.g. both Either.kt and Ior.kt, and a plain `import
        // arrow.core.flatMap` resolves to whichever wins ordinary shadowing on the 3.3.8 LTS floor, not
        // necessarily Either's -- confirmed hitting exactly that when this test was first written with
        // `flatMap`.) `mapLeft` used to be refused via UnsupportedConstruct.KOTLIN_FUNCTION_TYPE (08-08's
        // own finding) -- this test used to assert exactly that refusal, for `flatMap`. Scala3TypeMapping
        // now maps the Kotlin function type to the REAL kotlin.jvm.functions.Function1 class instead of the
        // fictional kotlin.Function1 that crashed consumers, and a plain Scala lambda literal SAM-converts
        // directly to it -- no bridging code anywhere in Kettle. Proven here with real EXECUTION.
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
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, out.classesDir, kotlinStdlibJar),
                "kettle.consumer.arrowext.ArrowMapLeftConsumer",
                "run",
            ) as String
        assertEquals("Either.Left(4)", result, "expected Left(\"boom\").mapLeft(_.length) = Left(4); got: $result")
    }
}
