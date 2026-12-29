package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.metadata.MetadataDiagnostic
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.testkit.testing.shouldAllResolveToPackageFacade
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.classBytesFromJar
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContainAll
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Modifier
import java.lang.reflect.Proxy
import java.nio.file.Path
import java.util.jar.JarFile

/**
 * Deriving the whole real, unmodified `arrow-core-jvm-2.2.3.jar` is not diagnostic-free: Arrow's real
 * surface is far larger than the required `Either`/`Option`/`Ior`/extension-function/generics-with-variance
 * scope these tests cover, and the remaining diagnostics are a heterogeneous mix not worth exhaustively
 * enumerating (an ever-growing allowlist would be brittle busywork, not a meaningful guard):
 * `@JvmInline value class`/annotation-class declarations (`NonEmptyList`, `NonEmptySet`,
 * `DelicateRaiseApi`, ...) are out of scope for the value-class boundary, and Raise-DSL
 * interface-delegation forwarders (`bind`/`bindAll`/`accumulate`/... on `Builders.kt`/`RaiseAccumulate.kt`)
 * are a known future item.
 *
 * It IS runtime-backing-skip-free, measured fresh after the receiver-aware direct box bridge fix: every
 * `kotlin.Result` direct-position member -- the ordinary builders (`result`/`context.result`) and the
 * extension-receiver-shaped members (`flatMap`/`toResult`/`bind`, plus the `ResultRaise` class member
 * `bind`) alike -- now derives with zero runtime-backing skips. A regression here is caught by the
 * dedicated skip-free test below, not by an ever-growing marker allowlist.
 *
 * What matters, and what this file's own `derived()` helper and its dedicated front-end health test both
 * assert precisely (not by exhaustively allowlisting the rest): zero diagnostics touch
 * `Either.kt`/`Option.kt`/`Ior.kt`, and zero runtime-backing skips touch the specific declarations these
 * tests exercise (`Either.Left`/`Right`/`swap()`, the `right()`/`left()`/`merge()` extension functions,
 * `Option`'s `Some`/`None`, `Ior.Left`/`Right`/`Both`). The required surface below compiles `-Werror` and
 * executes real values.
 */
private val REQUIRED_SURFACE_FILES: Set<String> = ["Either.kt", "Option.kt", "Ior.kt"]

/**
 * The narrowest literal substring of the measured pre-fix skip entry for Arrow's real bounded-vararg
 * `sort(A, vararg A)` overload: its vararg element erased to `Object` instead of `Comparable`, so no real
 * host member matched. Measured verbatim against the real `arrow-core-jvm:2.2.3` jar before the fix
 * (`ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;)`); absent from both the pre-fix list's
 * other entries and the full post-fix list.
 */
private const val COMPARISON_SORT_VARARG_SKIP_MARKER: String =
    "ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;)"

/**
 * The narrowest literal substring of the measured pre-fix skip entry for Arrow's real
 * `RaiseAccumulate.Value`'s property-delegate `getValue`: its `Nothing?`-typed second parameter erased to
 * `scala.runtime.Null$` on the HOST descriptor too, so no real host member (which declares
 * `java.lang.Void` there) matched. Measured verbatim against the real `arrow-core-jvm:2.2.3` jar before the
 * fix; absent from the post-fix list.
 */
private const val RAISE_GET_VALUE_NOTHING_SKIP_MARKER: String =
    $$"RaiseKt.getValue(Larrow/core/raise/RaiseAccumulate$Value;Lscala/runtime/Null$;"

/**
 * The narrowest literal substring of the measured pre-fix skip entry for Arrow's real context-parameter
 * `raise`: its `Nothing`-typed return erased to `scala.runtime.Nothing$` on the HOST descriptor too, so no
 * real host member (which declares `java.lang.Void` there) matched. Measured verbatim against the real
 * `arrow-core-jvm:2.2.3` jar before the fix; absent from the post-fix list.
 */
private const val RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER: String =
    "RaiseContextualKt.raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;"

private val REQUIRED_SURFACE_SKIP_MARKERS: List<String> = [
    $$"Either$package$.right",
    $$"Either$package$.left",
    $$"Either$package$.merge",
    "Either.swap",
    "Either$.Left",
    "Either$.Right",
    "Option$.some",
    "Ior$.Left",
    "Ior$.Right",
    "Ior$.Both",
]

private fun diagnosticsTouchingRequiredSurface(diagnostics: List<MetadataDiagnostic>): List<MetadataDiagnostic> =
    diagnostics.filter {
        it.location.fileName.toString() in REQUIRED_SURFACE_FILES
    }

private fun skipsTouchingRequiredSurface(skips: List<String>): List<String> = skips.filter { skip ->
    REQUIRED_SURFACE_SKIP_MARKERS.any { it in skip }
}

/**
 * Drives the real `kettle-consumer` production [DerivedJarAssembler] (never a hand-built stand-in) over the
 * real published `io.arrow-kt:arrow-core-jvm:2.2.3` jar resolved from Maven Central -- nothing in this
 * project builds Arrow -- with the three Arrow sibling jars + `kotlin-stdlib` as resolve-only classpath,
 * and separately over the `arrowGlueFixture` jar (a plain-kotlinc glue library over the same real Arrow
 * jar, mirroring `examples/arrow-showcase/scala-consumer/Main.scala`'s own Arrow section). Both derived
 * jars are combined into one [DerivedJarResult] via [ConsumerJarOracle.assertRoundTripsAgainst], and a real
 * Scala 3 consumer compiles `-Werror` (plus `-Ycheck:all` on at least one leg) and a real JVM executes
 * concrete `Either`/`Option`/`Ior`/extension-function/generics-with-variance values -- never
 * typecheck-only success.
 *
 * This surface is not subject to "refuse more, ship less" -- if it genuinely could not compile `-Werror`
 * and execute, that would be a finding to surface honestly, not something to relax `-Werror` or weaken
 * assertions to paper over. It clears the bar: every test below is a positive, executing assertion, run
 * strictly sequentially on the single Scala matrix leg this project builds against.
 *
 * The four round-trip proofs whose only assertion is the executed value (Either `parsePositive`, Option
 * `lookupGreeting`, the three-way Ior match, and `-Ycheck:all`) live as `consumerFixtures/arrow-*` folders,
 * using `ConsumerFixture`'s `secondaryLibraries` chained derive (the real `arrowCore` jar derived first,
 * then `arrowGlueFixture` derived against it) -- see `ConsumerFixtureFactoryTest`. Every other round-trip
 * test below additionally asserts on [ClassFileFacts] (which facade/overload a compiled reference resolves
 * to, or a derived class's own patched descriptor), a genuine invariant the executed value alone does not
 * prove and the folder format's exact-match contract cannot express, so those stay here.
 */
class ArrowConsumerProofTest {
    /**
     * The resolved Arrow file list: `arrow-core-jvm-2.2.3.jar`, its three siblings (`arrow-atomic-jvm`,
     * `arrow-annotations-jvm`, `arrow-exception-utils-jvm`), `kotlin-stdlib-2.4.0.jar`, and
     * `kotlin-stdlib`'s own transitive `org.jetbrains:annotations` jar.
     */
    private val arrowCoreFiles: List<Path> = withClue(
        "kettle.arrowCore.files is not set -- the test task must inject the resolved Arrow file list",
    ) {
        System.getProperty("kettle.arrowCore.files").shouldNotBeNull()
    }.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val arrowCoreJvmJar: Path =
        withClue("expected exactly one arrow-core-jvm-*.jar in the resolved Arrow file list: $arrowCoreFiles") {
            arrowCoreFiles.singleOrNull { it.fileName.toString().startsWith("arrow-core-jvm") }.shouldNotBeNull()
        }

    /** Everything else in [arrowCoreFiles] -- the three Arrow siblings, kotlin-stdlib, and
     *  org.jetbrains:annotations -- resolve-only classpath, never a `plainJar` under test: only
     *  `arrow-core-jvm` is derived. */
    private val arrowSiblingJars: List<Path> = arrowCoreFiles.filterNot { it == arrowCoreJvmJar }

    private val arrowGlueFixtureJar: Path = Path.of(
        withClue("kettle.arrowGlueFixture.jar is not set -- the test task must inject the fixture jar") {
            System.getProperty("kettle.arrowGlueFixture.jar").shouldNotBeNull()
        },
    )

    /**
     * Arrow's own `arrow.core.raise.context` package facade carries `raise` alongside an unrelated suspend
     * sibling (`bind`), whose pickled signature references kettle-runtime's `CoroutineSuspended` marker
     * type -- scalac needs it on the classpath to resolve the facade at all, even calling only the
     * non-suspend `raise` member. Needed only for the one test driving a real Scala call through that
     * facade.
     */
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    /**
     * Derives both the real `arrow-core-jvm` jar and the `arrowGlueFixture` jar (over the derived
     * `arrow-core-jvm` jar) through the real production [DerivedJarAssembler]. The returned
     * [DerivedJarResult]'s own `derivedJar` is the derived glue jar -- the consumer's own entry point
     * (`import com.example.arrowglue.*`, mirroring `Main.scala`'s `import com.example.showcase.*`) -- and
     * `extraRuntimeJars` carries the derived `arrow-core-jvm` jar plus the (never-derived) siblings:
     * everything a Scala consumer of `Either`/`Option`/`Ior` needs at both compile and execution time.
     */
    private fun derived(tmp: Path): DerivedJarResult {
        val arrowDerived = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp.resolve("arrow-work"),
            outJar = tmp.resolve("arrow-core-jvm-derived.jar"),
        )
        // See this file's own top-level KDoc: the whole arrow-core-jvm jar is not diagnostic-free, but
        // nothing may touch the required surface.
        val requiredSurfaceDiagnostics = diagnosticsTouchingRequiredSurface(arrowDerived.frontEndDiagnostics)
        withClue({
            "front-end diagnostics touching Either.kt/Option.kt/Ior.kt (this file's own required surface): " +
                "$requiredSurfaceDiagnostics"
        }) {
            requiredSurfaceDiagnostics.shouldBeEmpty()
        }
        // Tightened post-fix: the whole real derivation is runtime-backing-skip-free (measured, see the
        // dedicated "has no runtime-backing skips" test below), so every caller of derived() gets that
        // same guarantee for free, not only the required-surface subset the diagnostics check above keeps.
        withClue({ "runtime-backing skips deriving the real arrow-core-jvm jar: ${arrowDerived.skipped}" }) {
            arrowDerived.skipped.shouldBeEmpty()
        }
        val glueDerived = DerivedJarAssembler.assemble(
            plainJar = arrowGlueFixtureJar,
            classpath = listOf(arrowDerived.jar) + arrowSiblingJars,
            workRoot = tmp.resolve("glue-work"),
            outJar = tmp.resolve("arrow-glue-derived.jar"),
        )
        withClue({ "front-end diagnostics deriving the Arrow glue fixture: ${glueDerived.frontEndDiagnostics}" }) {
            glueDerived.frontEndDiagnostics.shouldBeEmpty()
        }
        withClue({ "runtime-backing skipped deriving the Arrow glue fixture: ${glueDerived.skipped}" }) {
            glueDerived.skipped.shouldBeEmpty()
        }
        return DerivedJarResult(
            glueDerived.jar,
            glueDerived.skipped,
            extraRuntimeJars = listOf(arrowDerived.jar) + arrowSiblingJars,
        )
    }

    /**
     * Front-end health, for the real `arrow-core-jvm-2.2.3.jar` derivation alone (never the glue).
     *
     * See this file's own top-level KDoc: deriving the whole real `arrow-core-jvm` jar is not literally
     * diagnostic/skip-free -- a large, heterogeneous mix of value-class/annotation-class refusals,
     * Raise-DSL delegation forwarders, and the distinct runtime-backing skips named in this file's
     * top-level KDoc. What this test asserts precisely: zero diagnostics touch
     * `Either.kt`/`Option.kt`/`Ior.kt`, and zero runtime-backing skips touch the specific declarations
     * these tests exercise.
     */
    @Test
    fun `the real arrow-core-jvm jar derives with zero front-end diagnostics or runtime-backing skips touching its required surface`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        println("[ArrowConsumerProofTest] resolved arrow-core-jvm files: $arrowCoreFiles")
        println(
            "[ArrowConsumerProofTest] ALL front-end diagnostics deriving real arrow-core-jvm (${d.frontEndDiagnostics.size}): ${d.frontEndDiagnostics}",
        )
        println(
            "[ArrowConsumerProofTest] ALL runtime-backing skips deriving real arrow-core-jvm (${d.skipped.size}): ${d.skipped}",
        )

        val diagnosticsOnRequiredSurface = diagnosticsTouchingRequiredSurface(d.frontEndDiagnostics)
        diagnosticsOnRequiredSurface.shouldBeEmpty()
        val skipsOnRequiredSurface = skipsTouchingRequiredSurface(d.skipped)
        skipsOnRequiredSurface.shouldBeEmpty()
        println("[ArrowConsumerProofTest] TastyAttributionPass.Report for the real arrow-core-jvm derivation:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  created=${d.report.created.map { it.fileName }}")
        println("  alreadyAttributed=${d.report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")
    }

    /**
     * `arrow.core.MemoizedDeepRecursiveFunction`'s reduced-arity (cache omitted) synthesized sibling is a
     * package-facade member whose signature default-argument-bridges to a `kotlin.jvm.functions.FunctionN`
     * parameter -- `buildDefaultForwarder` computes the `$default` descriptor with the kept (`Function3`)
     * and dropped (`MemoizationCache`) params in the right order, so a real host method matches and this
     * skip does not fire.
     */
    @Test
    fun `the real MemoizedDeepRecursiveFunction default-argument overload is runtime-backed, not skipped`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val memoSkips = d.skipped.filter { $$"MemoizedDeepRecursiveFunction$default" in it }
        println(
            "[ArrowConsumerProofTest] MemoizedDeepRecursiveFunction skips on Scala " +
                "${ScalaOracle.scalaVersion}: $memoSkips",
        )
        memoSkips.shouldBeEmpty()
    }

    /**
     * A bounded type parameter used as a vararg element (`sort(A, vararg A)`) now erases to its bound
     * instead of `Object`, so Arrow's real overload finds a matching host member and is runtime-backed,
     * not skipped.
     */
    @Test
    fun `the real Comparison sort bounded-vararg overload is runtime-backed, not skipped`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val sortSkips = d.skipped.filter { "sort" in it }
        println(
            "[ArrowConsumerProofTest] sort-containing skips on Scala ${ScalaOracle.scalaVersion}: $sortSkips",
        )
        d.skipped.filter { COMPARISON_SORT_VARARG_SKIP_MARKER in it }.shouldBeEmpty()
        d.skipped
            .filter { "sort" in it && "[Ljava/lang/Object;" in it && "Comparison" in it }
            .shouldBeEmpty()
    }

    /**
     * Arrow's real `RaiseAccumulate.Value`'s property-delegate `getValue` and the context-parameter
     * `raise` both carry a `Nothing`-typed position (a second parameter and a return, respectively). Both
     * are now runtime-backed, not skipped: the facade declares each with the scalac-erased
     * `Lscala/runtime/Nothing$;` shape a Scala call site links against, bridged to kotlinc's real
     * `Ljava/lang/Void;` host inside the forwarder body.
     */
    @Test
    fun `the real Raise getValue and raise forwarders are runtime-backed, not skipped, for a Nothing-typed position`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        println(
            "[ArrowConsumerProofTest] ALL runtime-backing skips re-measuring Nothing-typed Raise forwarders: ${d.skipped}",
        )
        d.skipped.filter { RAISE_GET_VALUE_NOTHING_SKIP_MARKER in it }.shouldBeEmpty()
        d.skipped.filter { RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER in it }.shouldBeEmpty()
        d.skipped.filter { "Lscala/runtime/Nothing$;" in it || "Lscala/runtime/Null$;" in it }.shouldBeEmpty()

        val raiseKtFacts = ClassFileFacts.read(classBytesFromJar(d.jar, $$"arrow/core/raise/RaiseKt$package$.class"))
        raiseKtFacts.shouldHaveMethod(
            "getValue",
            $$"(Larrow/core/raise/RaiseAccumulate$Value;Lscala/runtime/Null$;Lkotlin/reflect/KProperty;)Ljava/lang/Object;",
        )
        val raiseContextualKtFacts = ClassFileFacts.read(
            classBytesFromJar(d.jar, $$"arrow/core/raise/context/RaiseContextualKt$package$.class"),
        )
        raiseContextualKtFacts.shouldHaveMethod(
            "raise",
            "(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;",
        )
    }

    /**
     * Before the receiver-aware direct box bridge fix, the real derivation carried 8 runtime-backing skip
     * entries: 2 shadowed `result`/`context.result` duplicate forwarders (a working bridge already shadows
     * an always-failing ordinary attempt) and 6 genuinely open entries whose `kotlin.Result` extension
     * receiver the bridge builder dropped (`flatMap`, both non-suspend `toResult` overloads, and the
     * context `bind`). Re-measured fresh (cache cleared) after the fix, all 8 are gone and none were
     * replaced by a new entry. The four reified `catch`/`recover` functions, whose bodies hold a try/catch,
     * are backed through the replayed exception table, so the derivation has no runtime-backing skips at all.
     */
    @Test
    fun `the real arrow-core-jvm derivation has no runtime-backing skips`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        d.skipped.shouldBeEmpty()
    }

    /**
     * The derived reified `catch` takes a `ClassTag` for the handled throwable: it returns the handler's
     * result for a matching exception and lets any other exception escape, on a real JVM.
     */
    @Test
    fun `the derived reified catch handles a matching throwable and rethrows another`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val loader = urlClassLoaderOf(
            [d.jar] + arrowSiblingJars + ScalaOracle.classpathEntries + kettleRuntimeJar,
            ClassLoader.getPlatformClassLoader(),
        )
        val owner = loader.loadClass($$"arrow.core.raise.RaiseKt$package$")
        val receiver = owner.getField($$"MODULE$").get(null)
        val function0 = loader.loadClass("kotlin.jvm.functions.Function0")
        val function1 = loader.loadClass("kotlin.jvm.functions.Function1")
        val classTag = loader.loadClass("scala.reflect.ClassTag")
        val catchMethod = owner.declaredMethods.single {
            it.name == "catch" && it.parameterTypes.contentEquals([function0, function1, classTag])
        }

        fun tagOf(cls: Class<*>): Any = loader.loadClass($$"scala.reflect.ClassTag$").let {
            it.getMethod("apply", Class::class.java).invoke(it.getField($$"MODULE$").get(null), cls)
        }

        fun action(thrown: Throwable?): Any = Proxy.newProxyInstance(loader, arrayOf(function0)) { _, _, _ ->
            thrown?.let { throw it } ?: "fine"
        }

        val handler = Proxy.newProxyInstance(loader, arrayOf(function1)) { _, _, args ->
            "handled: ${(args[0] as Throwable).message}"
        }

        val tag = tagOf(IllegalStateException::class.java)
        catchMethod.invoke(receiver, action(null), handler, tag) shouldEqual "fine"
        catchMethod.invoke(receiver, action(IllegalStateException("boom")), handler, tag) shouldEqual "handled: boom"
        shouldThrow<InvocationTargetException> {
            catchMethod.invoke(receiver, action(IllegalArgumentException("nope")), handler, tag)
        }.targetException.shouldBeInstanceOf<IllegalArgumentException>()
    }

    /**
     * Arrow's real context-parameter `raise` -- a package-facade member, not the `Raise` interface's own
     * abstract member -- executes on a real JVM through a real Scala call, driven by the glue's
     * `throwingRaise()`. Context parameters pickle as a LEADING clause, so the call shape is
     * `raise(using r)("boom")`, measured against a real `-Werror` scalac compile.
     */
    @Test
    fun `Arrow's real context-parameter raise executes from a real Scala call through the derived facade`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            object ArrowRaiseConsumer {
              def run(): String = {
                try { arrow.core.raise.context.raise(using com.example.arrowglue.throwingRaise())("boom"); "not raised" }
                catch { case e: IllegalStateException => e.getMessage }
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowRaiseConsumer.scala" to src),
                tmp.resolve("out-raise"),
                derived,
                "kettle.consumer.arrow.ArrowRaiseConsumer",
                "run",
                "raised: boom",
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest context-parameter raise FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected the real context raise to throw IllegalStateException(\"raised: boom\") on Scala " +
                ScalaOracle.scalaVersion,
        ) {
            value shouldEqual "raised: boom"
        }

        // The compiled call resolves to the package-facade raise, never to the Raise interface's own
        // abstract member (the out-of-scope interface-member gap).
        val raiseRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-raise"), NES("arrow/core/raise/")).filter {
            it.name == NES("raise")
        }
        println("[ArrowConsumerProofTest] raise() references from the compiled consumer: $raiseRefs")
        raiseRefs.shouldExist {
            it.ownerInternalName == JvmInternalName($$"arrow/core/raise/context/RaiseContextualKt$package$") &&
                it.descriptor == Descriptor("(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing$;")
        }
    }

    /**
     * `either`/`ensure`/`raise` are a plain `Function1`-typed callback and a real Kotlin extension on
     * `Raise<Error>`, never a context parameter, despite that wording elsewhere. An un-annotated lambda
     * literal is required: kotlinc's doubly-wildcarded `Function1<? super Raise<? super Error>, ? extends
     * A>` SAM-converts a bare `raise => ...` literal but rejects an explicitly-typed one. `ensure` is called
     * with dot syntax because it is an extension, not a `using` clause. The statement-position `raise` call
     * goes through the same package-facade member the existing context-parameter test above already proves.
     */
    @Test
    fun `Arrow's Raise DSL either with ensure and raise short-circuits from a real Scala call`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            import arrow.core.raise.ensure

            object ArrowEitherConsumer {
              def positive(n: Int): arrow.core.Either[String, Int] = {
                arrow.core.raise.either(raise => {
                  raise.ensure(n >= 0, () => "negative: " + n)
                  if (n == 13) arrow.core.raise.context.raise(using raise)("unlucky: " + n)
                  n
                })
              }
              def run(): String = positive(5).toString + "|" + positive(-5).toString + "|" + positive(13).toString
            }
        """.trimIndent()
        val expected = "Either.Right(5)|Either.Left(negative: -5)|Either.Left(unlucky: 13)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowEitherConsumer.scala" to src),
                tmp.resolve("out-either"),
                derived,
                "kettle.consumer.arrow.ArrowEitherConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest either/ensure/raise FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected positive(5)/positive(-5)/positive(13) to produce Right/Left/Left on Scala " +
                ScalaOracle.scalaVersion,
        ) {
            value shouldEqual expected
        }

        val eitherRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-either"), NES("arrow/core/raise/")).filter {
            it.name == NES("either") || it.name == NES("ensure") || it.name == NES("raise")
        }
        println("[ArrowConsumerProofTest] either/ensure/raise references from the compiled consumer: $eitherRefs")
        withClue("the compiled consumer must reference either, ensure AND raise") {
            eitherRefs.map { it.name } shouldContainAll listOf(NES("either"), NES("ensure"), NES("raise"))
        }
        eitherRefs.shouldAllResolveToPackageFacade()
    }

    /**
     * `recover`'s real overload family spans sync/suspend/curried variants; explicit type arguments are
     * required to pick the plain two-callback shape this test calls. The raised error value reaches the
     * recovery handler, proving the recovered branch is not merely falling back to a constant.
     */
    @Test
    fun `Arrow's Raise DSL recover returns the recovered value from a real Scala call`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            import arrow.core.raise.ensure

            object ArrowRecoverConsumer {
              def run(): String = {
                val recovered: Int = arrow.core.raise.recover[String, Int](
                  raise => { raise.ensure(false, () => "boom"); 1 },
                  e => e.length,
                )
                val untouched: Int = arrow.core.raise.recover[String, Int](
                  raise => { raise.ensure(true, () => "boom"); 7 },
                  e => -1,
                )
                recovered.toString + "|" + untouched.toString
              }
            }
        """.trimIndent()
        val expected = "4|7"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowRecoverConsumer.scala" to src),
                tmp.resolve("out-recover"),
                derived,
                "kettle.consumer.arrow.ArrowRecoverConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest recover FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected the raised error's length to recover to 4 and the untouched block to return 7 on " +
                "Scala ${ScalaOracle.scalaVersion}",
        ) {
            value shouldEqual expected
        }

        val recoverRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-recover"), NES("arrow/core/raise/")).filter {
            it.name == NES("recover") || it.name == NES("ensure")
        }
        println("[ArrowConsumerProofTest] recover/ensure references from the compiled consumer: $recoverRefs")
        recoverRefs.shouldNotBeEmpty()
        recoverRefs.shouldAllResolveToPackageFacade()
    }

    /**
     * `arrow.core.raise.result`/`context.result` take a plain `Function1<ResultRaise, A>` callback with no
     * declaration-site variance -- `ResultRaise` is a final class, so there is no doubly-wildcarded
     * generic signature to defeat SAM conversion, and an explicitly-typed lambda parameter compiles here
     * (unlike `either`/`recover`'s own `Raise<Error>` callback above). Both builders return a genuine
     * boxed `kotlin.Result`, distinguishing the real bridge from the raw, unboxed value a bypass through
     * the real `RaiseKt`/`RaiseContextualKt` host class would produce.
     */
    @Test
    fun `Arrow's result builders return a genuine boxed kotlin Result through the derived facade`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            import arrow.core.raise.ResultRaise

            object ArrowResultConsumer {
              def run(): String = {
                val r: Object  = arrow.core.raise.result[Int]((raise: ResultRaise) => 42)
                val r2: Object = arrow.core.raise.context.result[Int]((raise: ResultRaise) => 99)
                val r3: Object = arrow.core.raise.result[Int]((raise: ResultRaise) => throw new IllegalStateException("x"))
                r.getClass.getName + ":" + r.toString + "|" + r2.getClass.getName + ":" + r2.toString + "|" + r3.toString
              }
            }
        """.trimIndent()
        val expected = "kotlin.Result:Success(42)|kotlin.Result:Success(99)|Failure(java.lang.IllegalStateException: x)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowResultConsumer.scala" to src),
                tmp.resolve("out-result"),
                derived,
                "kettle.consumer.arrow.ArrowResultConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest result/context.result FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected result[Int](...) and context.result[Int](...) to both return a genuine boxed " +
                "kotlin.Result, and a thrown exception inside the block to surface as Failure, on Scala " +
                ScalaOracle.scalaVersion,
        ) {
            value shouldEqual expected
        }

        val resultRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-result"), NES("arrow/core/raise/")).filter {
            it.name == NES("result")
        }
        println("[ArrowConsumerProofTest] result references from the compiled consumer: $resultRefs")
        resultRefs.shouldNotBeEmpty()
        resultRefs.shouldAllResolveToPackageFacade()
    }

    /**
     * `kotlin.Result`'s own `flatMap` carries the receiver the pre-fix bridge dropped, and is now
     * genuinely runtime-backed (confirmed here by reading the real descriptor off the derived facade, not
     * only by the absence of a skip entry). Arrow's `Either.kt`, `Ior.kt`, and `Result.kt` each declare
     * their own top-level `flatMap` in the SAME Kotlin package `arrow.core`; every overload is now emitted
     * from the one derived package object whose name sorts first (`EitherKt$package$`, not a separate
     * `Result$package$`), so this `Result`-typed overload is read from that merged host. A real Scala CALL
     * of this specific overload is a separate, unexercised residual: with three colliding simple names now
     * co-located in one package object, overload resolution among them on the Scala side is untested here.
     */
    @Test
    fun `Arrow's Result flatMap bridge is runtime-backed with the correct descriptor`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        d.skipped.filter { "flatMap" in it }.shouldBeEmpty()
        val resultFacts = ClassFileFacts.read(classBytesFromJar(d.jar, $$"arrow/core/EitherKt$package$.class"))
        resultFacts.shouldHaveMethod("flatMap", "(Lkotlin/Result;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;")
    }

    /**
     * Both non-suspend `EagerEffect` `toResult` overloads -- the 0-arg (`Throwable`-raising) and 2-arg
     * (explicit recover) forms -- execute from a real Scala call. The 2-arg overload's recover path is the
     * pre-fix predicted silent-miswire shape: before the fix, the bridge's own descriptor dropped the
     * receiver, so this 2-arg call could have collapsed onto the 1-arg host's real shape. `eagerEffect`'s
     * un-annotated lambda is required for the same SAM-conversion-over-doubly-wildcarded-generics reason
     * `either`'s lambda is.
     */
    @Test
    fun `Arrow's EagerEffect toResult overloads execute from a real Scala call`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            import arrow.core.raise.ensure
            import arrow.core.raise.toResult
            import arrow.core.raise.ResultRaise

            object ArrowToResultConsumer {
              def run(): String = {
                val ok = arrow.core.raise.eagerEffect[Throwable, Int](raise => 5)
                val one = ok.toResult().toString
                val failing = arrow.core.raise.eagerEffect[String, Int](raise => { raise.ensure(false, () => "bad"); 1 })
                val two = failing.toResult(e => arrow.core.raise.result[Int]((raise: ResultRaise) => e.length)).toString
                one + "|" + two
              }
            }
        """.trimIndent()
        val expected = "Success(5)|Success(3)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowToResultConsumer.scala" to src),
                tmp.resolve("out-toresult"),
                derived,
                "kettle.consumer.arrow.ArrowToResultConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest EagerEffect.toResult FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected toResult() to wrap 5 as Success(5) and toResult(recover) to apply the recover lambda " +
                "to the raised error's length (3) on Scala ${ScalaOracle.scalaVersion}",
        ) {
            value shouldEqual expected
        }

        val toResultRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-toresult"), NES("arrow/core/raise/")).filter {
            it.name == NES("toResult") || it.name == NES("eagerEffect")
        }
        println("[ArrowConsumerProofTest] toResult/eagerEffect references from the compiled consumer: $toResultRefs")
        toResultRefs.shouldNotBeEmpty()
        toResultRefs.shouldAllResolveToPackageFacade()

        // Structurally excludes the pre-fix predicted silent miswire: the facade must declare BOTH the
        // 1-arg and 2-arg toResult descriptors distinctly, not one collapsed onto the other's shape.
        val raiseKtFacts = ClassFileFacts.read(
            classBytesFromJar(
                derived.extraRuntimeJars[0],
                $$"arrow/core/raise/RaiseKt$package$.class",
            ),
        )
        raiseKtFacts.shouldHaveMethod("toResult", "(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;")
        raiseKtFacts.shouldHaveMethod(
            "toResult",
            "(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;",
        )
    }

    /**
     * `RaiseContextualKt.bind` combines a context parameter (`ResultRaise`) with a direct `kotlin.Result`
     * extension receiver at once. `given
     * ResultRaise = raise` puts the raise scope's own context parameter into scope so the unqualified
     * `start.bind()` resolves it implicitly; the named `import` picks this specific `bind` out of the
     * `context` package's overload family (never the unrelated suspend sibling).
     */
    @Test
    fun `Arrow's context bind on a Result executes from a real Scala call`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            import arrow.core.raise.ResultRaise

            object ArrowBindConsumer {
              def run(): String = {
                val start: kotlin.Result[Int] = arrow.core.raise.result[Int]((raise: ResultRaise) => 20)
                arrow.core.raise.result[Int]((raise: ResultRaise) => {
                  given ResultRaise = raise
                  import arrow.core.raise.context.bind
                  start.bind() + 1
                }).toString
              }
            }
        """.trimIndent()
        val expected = "Success(21)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowBindConsumer.scala" to src),
                tmp.resolve("out-bind"),
                derived,
                "kettle.consumer.arrow.ArrowBindConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest context bind FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected the context bind to add 20's unwrapped value (20) plus 1 and rewrap to Success(21) " +
                "on Scala ${ScalaOracle.scalaVersion}",
        ) {
            value shouldEqual expected
        }

        val bindRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-bind"), NES("arrow/core/raise/")).filter {
            it.name == NES("bind\$\$usingLast")
        }
        println("[ArrowConsumerProofTest] bind references from the compiled consumer: $bindRefs")
        bindRefs.shouldExist {
            it.ownerInternalName == JvmInternalName($$"arrow/core/raise/context/RaiseContextualKt$package$") &&
                it.descriptor == Descriptor("(Lkotlin/Result;Larrow/core/raise/ResultRaise;)Ljava/lang/Object;")
        }
    }

    /**
     * Generality probe for the receiver-aware direct box bridge at a CLASS MEMBER, not a package-facade
     * function: `ResultRaise.bind` is a real instance method on Arrow's own `ResultRaise` class (`final class
     * ResultRaise : Raise<Throwable>`), reached here via `import raise.*` bringing its members into scope
     * so `start.bind()` resolves as a genuine member call, not a package-facade extension.
     */
    @Test
    fun `ResultRaise member bind executes on the patched real class`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp).let { it.copy(extraRuntimeJars = it.extraRuntimeJars + listOf(kettleRuntimeJar)) }
        val src = """
            package kettle.consumer.arrow
            import arrow.core.raise.ResultRaise

            object ArrowMemberBindConsumer {
              def run(): String = {
                val start: kotlin.Result[Int] = arrow.core.raise.result[Int]((raise: ResultRaise) => 20)
                arrow.core.raise.result[Int]((raise: ResultRaise) => {
                  import raise.*
                  start.bind() + 2
                }).toString
              }
            }
        """.trimIndent()
        val expected = "Success(22)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowMemberBindConsumer.scala" to src),
                tmp.resolve("out-member-bind"),
                derived,
                "kettle.consumer.arrow.ArrowMemberBindConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest ResultRaise member bind FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        withClue(
            "expected the ResultRaise member bind to add 20's unwrapped value (20) plus 2 and rewrap to " +
                "Success(22) on Scala ${ScalaOracle.scalaVersion}",
        ) {
            value shouldEqual expected
        }

        val bindRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-member-bind"), NES("arrow/core/raise/")).filter {
            it.name == NES("bind")
        }
        println("[ArrowConsumerProofTest] member bind references from the compiled consumer: $bindRefs")
        bindRefs.shouldExist {
            it.ownerInternalName == JvmInternalName("arrow/core/raise/ResultRaise") &&
                it.descriptor == Descriptor("(Lkotlin/Result;)Ljava/lang/Object;")
        }

        val resultRaiseFacts = ClassFileFacts.read(
            classBytesFromJar(derived.extraRuntimeJars[0], "arrow/core/raise/ResultRaise.class"),
        )
        resultRaiseFacts.shouldHaveMethod("bind", "(Lkotlin/Result;)Ljava/lang/Object;")
    }

    /**
     * Arrow's `catch` and `recover` live in `@JvmMultifileClass` files: the facade method is a stub and the
     * body with its reified marker sits in the part class. A ClassTag variant derived from the stub would
     * forward to the unrewritten part method and throw `UnsupportedOperationException` on a real JVM, so
     * every ClassTag variant in the derived jar is called here and none may throw it. The two
     * `filterIsInstance` variants have no such stub and must stay emitted.
     */
    @Test
    fun `no derived arrow ClassTag variant reaches an unrewritten reified body on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = arrowCoreJvmJar,
            classpath = arrowSiblingJars,
            workRoot = tmp,
            outJar = tmp.resolve("derived.jar"),
        )
        val loader = urlClassLoaderOf(
            [d.jar] + arrowSiblingJars + ScalaOracle.classpathEntries + kettleRuntimeJar,
            ClassLoader.getPlatformClassLoader(),
        )
        val classTagClass = loader.loadClass("scala.reflect.ClassTag")
        val tag = loader.loadClass($$"scala.reflect.ClassTag$").let {
            it.getMethod("apply", Class::class.java).invoke(it.getField($$"MODULE$").get(null), Throwable::class.java)
        }

        fun argumentFor(type: Class<*>): Any? = when {
            type == classTagClass -> {
                tag
            }

            type.isInterface -> {
                Proxy.newProxyInstance(loader, arrayOf(type)) { _, _, _ -> error("probe") }
            }

            type.name == "arrow.core.Either" -> {
                loader
                    .loadClass(
                        $$"arrow.core.Either$Left",
                    ).getConstructor(Any::class.java)
                    .newInstance(RuntimeException("probe"))
            }

            else -> {
                null
            }
        }

        val packageFacades = JarFile(d.jar.toFile()).use { jar ->
            jar
                .entries()
                .asSequence()
                .map { it.name }
                .filter { it.endsWith($$"$package$.class") }
                .toList()
        }
        val variants = packageFacades
            .map { loader.loadClass(it.removeSuffix(".class").replace('/', '.')) }
            .flatMap { owner ->
                owner.declaredMethods
                    .filter { !Modifier.isStatic(it.modifiers) && it.parameterTypes.lastOrNull() == classTagClass }
                    .map { owner to it }
            }
        println(
            "[ArrowConsumerProofTest] derived ClassTag variants: ${variants.map { (o, m) ->
                "${o.name}.${m.name}"
            }}",
        )

        val throwing = variants
            .filter { (owner, method) ->
                val receiver = owner.getField($$"MODULE$").get(null)
                try {
                    method.invoke(receiver, *method.parameterTypes.map(::argumentFor).toTypedArray())
                    false
                } catch (e: InvocationTargetException) {
                    e.cause is UnsupportedOperationException
                }
            }.map { (owner, method) -> "${owner.name}.${method.name}" }

        withClue("ClassTag variants that call an unrewritten reified body: $throwing") {
            throwing.shouldBeEmpty()
        }
        variants.count { (_, method) -> method.name == "filterIsInstance" } shouldEqual 2
    }
}
