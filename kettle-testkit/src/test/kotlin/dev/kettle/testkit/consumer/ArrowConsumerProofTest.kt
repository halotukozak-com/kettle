package dev.kettle.testkit.consumer

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.metadata.MetadataDiagnostic
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.DerivedJarResult
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Path
import java.util.zip.ZipFile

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
private val REQUIRED_SURFACE_FILES: Set<String> = setOf("Either.kt", "Option.kt", "Ior.kt")

/**
 * The narrowest literal substring of the measured pre-fix skip entry for Arrow's real bounded-vararg
 * `sort(A, vararg A)` overload: its vararg element erased to `Object` instead of `Comparable`, so no real
 * host member matched. Measured verbatim against the real `arrow-core-jvm:2.2.3` jar before the fix
 * (`ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;)`); absent from both the pre-fix list's
 * other entries and the full post-fix list.
 */
private val COMPARISON_SORT_VARARG_SKIP_MARKER: String =
    "ComparisonKt.sort(Ljava/lang/Comparable;[Ljava/lang/Object;)"

/**
 * The narrowest literal substring of the measured pre-fix skip entry for Arrow's real
 * `RaiseAccumulate.Value`'s property-delegate `getValue`: its `Nothing`-typed second parameter erased to
 * `scala.runtime.Nothing$` on the HOST descriptor too, so no real host member (which declares
 * `java.lang.Void` there) matched. Measured verbatim against the real `arrow-core-jvm:2.2.3` jar before the
 * fix; absent from the post-fix list.
 */
private val RAISE_GET_VALUE_NOTHING_SKIP_MARKER: String =
    "RaiseKt.getValue(Larrow/core/raise/RaiseAccumulate\$Value;Lscala/runtime/Nothing\$;"

/**
 * The narrowest literal substring of the measured pre-fix skip entry for Arrow's real context-parameter
 * `raise`: its `Nothing`-typed return erased to `scala.runtime.Nothing$` on the HOST descriptor too, so no
 * real host member (which declares `java.lang.Void` there) matched. Measured verbatim against the real
 * `arrow-core-jvm:2.2.3` jar before the fix; absent from the post-fix list.
 */
private val RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER: String =
    "RaiseContextualKt.raise(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing\$;"

private val REQUIRED_SURFACE_SKIP_MARKERS: List<String> = listOf(
    "Either\$package\$.right",
    "Either\$package\$.left",
    "Either\$package\$.merge",
    "Either.swap",
    "Either\$.Left",
    "Either\$.Right",
    "Option\$.some",
    "Ior\$.Left",
    "Ior\$.Right",
    "Ior\$.Both",
)

private fun diagnosticsTouchingRequiredSurface(diagnostics: List<MetadataDiagnostic>): List<MetadataDiagnostic> =
    diagnostics.filter {
        it.location.fileName in
            REQUIRED_SURFACE_FILES
    }

private fun skipsTouchingRequiredSurface(skips: List<String>): List<String> = skips.filter { skip ->
    REQUIRED_SURFACE_SKIP_MARKERS.any {
        skip.contains(it)
    }
}

/** Reads one entry's raw bytes out of a jar at [jar], e.g. `"arrow/core/raise/RaiseKt$package$.class"`. */
private fun classBytesFromJar(jar: Path, entry: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
    val zipEntry = zip.getEntry(entry) ?: error("no entry '$entry' in $jar")
    zip.getInputStream(zipEntry).use { it.readBytes() }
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
 */
class ArrowConsumerProofTest {
    /**
     * The resolved Arrow file list: `arrow-core-jvm-2.2.3.jar`, its three siblings (`arrow-atomic-jvm`,
     * `arrow-annotations-jvm`, `arrow-exception-utils-jvm`), `kotlin-stdlib-2.4.0.jar`, and
     * `kotlin-stdlib`'s own transitive `org.jetbrains:annotations` jar.
     */
    private val arrowCoreFiles: List<Path> = (
        System.getProperty("kettle.arrowCore.files")
            ?: error("kettle.arrowCore.files is not set -- the test task must inject the resolved Arrow file list")
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    private val arrowCoreJvmJar: Path =
        arrowCoreFiles.singleOrNull { it.fileName.toString().startsWith("arrow-core-jvm") }
            ?: error("expected exactly one arrow-core-jvm-*.jar in the resolved Arrow file list: $arrowCoreFiles")

    /** Everything else in [arrowCoreFiles] -- the three Arrow siblings, kotlin-stdlib, and
     *  org.jetbrains:annotations -- resolve-only classpath, never a `plainJar` under test: only
     *  `arrow-core-jvm` is derived. */
    private val arrowSiblingJars: List<Path> = arrowCoreFiles.filterNot { it == arrowCoreJvmJar }

    private val arrowGlueFixtureJar: Path = Path.of(
        System.getProperty("kettle.arrowGlueFixture.jar")
            ?: error("kettle.arrowGlueFixture.jar is not set -- the test task must inject the fixture jar"),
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
            .forName("dev.kettle.runtime.FutureContinuation")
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
        check(requiredSurfaceDiagnostics.isEmpty()) {
            "front-end diagnostics touching Either.kt/Option.kt/Ior.kt (this file's own required surface): $requiredSurfaceDiagnostics"
        }
        // Tightened post-fix: the whole real derivation is runtime-backing-skip-free (measured, see the
        // dedicated "has no runtime-backing skips" test below), so every caller of derived() gets that
        // same guarantee for free, not only the required-surface subset the diagnostics check above keeps.
        check(arrowDerived.skipped.isEmpty()) {
            "runtime-backing skips deriving the real arrow-core-jvm jar: ${arrowDerived.skipped}"
        }
        val glueDerived = DerivedJarAssembler.assemble(
            plainJar = arrowGlueFixtureJar,
            classpath = listOf(arrowDerived.jar) + arrowSiblingJars,
            workRoot = tmp.resolve("glue-work"),
            outJar = tmp.resolve("arrow-glue-derived.jar"),
        )
        check(glueDerived.frontEndDiagnostics.isEmpty()) {
            "front-end diagnostics deriving the Arrow glue fixture: ${glueDerived.frontEndDiagnostics}"
        }
        check(glueDerived.skipped.isEmpty()) {
            "runtime-backing skipped deriving the Arrow glue fixture: ${glueDerived.skipped}"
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
     * these tests exercise. It also pins that `CONTEXT_RECEIVER_OR_RAISE` never fires against this real
     * derivation: no front end routes any parameter kind into `skippedParameterKinds` today, so this
     * file's own `either`/`ensure`/`recover`/`raise` acceptance tests below reach a real JVM without ever
     * touching that refusal. This guards against a future front-end change silently starting to refuse it.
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
        assertTrue(
            diagnosticsOnRequiredSurface.isEmpty(),
            "expected ZERO diagnostics touching Either.kt/Option.kt/Ior.kt, found: $diagnosticsOnRequiredSurface",
        )
        val skipsOnRequiredSurface = skipsTouchingRequiredSurface(d.skipped)
        assertTrue(
            skipsOnRequiredSurface.isEmpty(),
            "expected ZERO runtime-backing skips touching Either.Left/Right/swap/right()/left()/merge() or " +
                "Option.Some/None or Ior.Left/Right/Both, found: $skipsOnRequiredSurface",
        )
        println("[ArrowConsumerProofTest] TastyAttributionPass.Report for the real arrow-core-jvm derivation:")
        println("  patched=${d.report.patched.map { it.fileName }}")
        println("  created=${d.report.created.map { it.fileName }}")
        println("  alreadyAttributed=${d.report.alreadyAttributed.map { it.fileName }}")
        println("  runtimeBacking.backed=${d.report.runtimeBacking.backed.map { it.fileName }}")
        println("  runtimeBacking.skipped=${d.report.runtimeBacking.skipped}")
        println("  mapperUnsupported=${d.mapperUnsupported}")

        // Pins that the Raise DSL's "unrepresentable context/Raise construct" refusal is dead code against
        // a real derivation: no front end populates skippedParameterKinds for any Raise-DSL-shaped
        // function, so this construct never reaches mapperUnsupported or a front-end diagnostic. A future
        // front-end change that starts refusing it would fail this assertion, not silently regress.
        val contextReceiverOrRaiseUnsupported = d.mapperUnsupported.filter {
            it.construct == UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE
        }
        assertTrue(
            contextReceiverOrRaiseUnsupported.isEmpty(),
            "expected ZERO mapperUnsupported entries for CONTEXT_RECEIVER_OR_RAISE, found: " +
                "$contextReceiverOrRaiseUnsupported",
        )
        val contextReceiverOrRaiseDiagnostics = d.frontEndDiagnostics.filter {
            it.reason.contains(UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE.label) ||
                it.reason.contains("CONTEXT_RECEIVER_OR_RAISE")
        }
        assertTrue(
            contextReceiverOrRaiseDiagnostics.isEmpty(),
            "expected ZERO front-end diagnostics naming CONTEXT_RECEIVER_OR_RAISE, found: " +
                "$contextReceiverOrRaiseDiagnostics",
        )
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
        val memoSkips = d.skipped.filter { it.contains("MemoizedDeepRecursiveFunction\$default") }
        println(
            "[ArrowConsumerProofTest] MemoizedDeepRecursiveFunction skips on Scala " +
                "${ScalaOracle.scalaVersion}: $memoSkips",
        )
        assertTrue(
            memoSkips.isEmpty(),
            "expected MemoizedDeepRecursiveFunction's reduced-arity default overload to be " +
                "runtime-backed; skipped: $memoSkips",
        )
    }

    /**
     * A real Scala 3 consumer calls the real Arrow jar's `MemoizedDeepRecursiveFunction[Int, Int](block)`
     * -- the `cache` parameter omitted, routing through Kettle's synthesized reduced-arity sibling -- and
     * the result executes on a real JVM, not merely typechecks.
     */
    @Test
    fun `MemoizedDeepRecursiveFunction called without its defaulted cache executes on a real JVM`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import arrow.core.MemoizedDeepRecursiveFunction

            object MemoConsumer {
              def run(): String = {
                val doubled = MemoizedDeepRecursiveFunction[Int, Int]((scope, n, cont) => (n * 2).asInstanceOf[Object])
                kotlin.DeepRecursiveKt.invoke(doubled, 21).toString
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("MemoConsumer.scala" to src),
                tmp.resolve("out-memo"),
                derived,
                "kettle.consumer.arrow.MemoConsumer",
                "run",
                "42",
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest MemoizedDeepRecursiveFunction FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            "42",
            value,
            "expected MemoizedDeepRecursiveFunction block to double 21 to 42 on Scala " +
                "${ScalaOracle.scalaVersion}",
        )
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
        val sortSkips = d.skipped.filter { it.contains("sort") }
        println(
            "[ArrowConsumerProofTest] sort-containing skips on Scala ${ScalaOracle.scalaVersion}: $sortSkips",
        )
        assertTrue(
            d.skipped.none { it.contains(COMPARISON_SORT_VARARG_SKIP_MARKER) },
            "expected the bounded-vararg sort overload to be runtime-backed, found: $sortSkips",
        )
        assertTrue(
            d.skipped.none { it.contains("sort") && it.contains("[Ljava/lang/Object;") && it.contains("Comparison") },
            "expected no Comparison sort entry to still erase its vararg element to Object, found: $sortSkips",
        )
    }

    /**
     * Four arguments are deliberate: three would resolve to the non-vararg `Triple` overload. `String`
     * (not `Int`) is deliberate: Scala's `Int` does not conform to `java.lang.Comparable[Int]`.
     */
    @Test
    fun `Arrow sort with a bounded vararg executes from a real Scala T-star call`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            object ArrowSortConsumer {
              def run(): String = arrow.core.sort("d", "c", "a", "b").toString
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowSortConsumer.scala" to src),
                tmp.resolve("out-sort"),
                derived,
                "kettle.consumer.arrow.ArrowSortConsumer",
                "run",
                "[a, b, c, d]",
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest Comparison.sort bounded vararg FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            "[a, b, c, d]",
            value,
            "expected arrow.core.sort(\"d\", \"c\", \"a\", \"b\") to sort ascending on Scala " +
                "${ScalaOracle.scalaVersion}",
        )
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
        assertTrue(
            d.skipped.none { it.contains(RAISE_GET_VALUE_NOTHING_SKIP_MARKER) },
            "expected getValue's Nothing-typed parameter forwarder to be runtime-backed, found: ${d.skipped}",
        )
        assertTrue(
            d.skipped.none { it.contains(RAISE_CONTEXTUAL_RAISE_NOTHING_SKIP_MARKER) },
            "expected raise's Nothing-typed return forwarder to be runtime-backed, found: ${d.skipped}",
        )
        assertTrue(
            d.skipped.none { it.contains("Lscala/runtime/Nothing\$;") },
            "expected NO skip entry anywhere naming a Nothing-typed host mismatch, found: ${d.skipped}",
        )

        val raiseKtFacts = ClassFileFacts.read(classBytesFromJar(d.jar, "arrow/core/raise/RaiseKt\$package\$.class"))
        assertTrue(
            raiseKtFacts.hasMethod(
                "getValue",
                "(Larrow/core/raise/RaiseAccumulate\$Value;Lscala/runtime/Nothing\$;Lkotlin/reflect/KProperty;)Ljava/lang/Object;",
            ),
            "expected the facade's getValue to keep scalac's own Nothing\$ parameter shape, declared: " +
                raiseKtFacts.methodSignatures,
        )
        val raiseContextualKtFacts = ClassFileFacts.read(
            classBytesFromJar(d.jar, "arrow/core/raise/context/RaiseContextualKt\$package\$.class"),
        )
        assertTrue(
            raiseContextualKtFacts.hasMethod(
                "raise",
                "(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing\$;",
            ),
            "expected the facade's raise to keep scalac's own Nothing\$ return shape, declared: " +
                raiseContextualKtFacts.methodSignatures,
        )
    }

    /**
     * Before the receiver-aware direct box bridge fix, the real derivation carried 8 runtime-backing skip
     * entries: 2 shadowed `result`/`context.result` duplicate forwarders (a working bridge already shadows
     * an always-failing ordinary attempt) and 6 genuinely open entries whose `kotlin.Result` extension
     * receiver the bridge builder dropped (`flatMap`, both non-suspend `toResult` overloads, and the
     * context `bind`). Re-measured fresh (cache cleared) after the fix, all 8 are gone and none were
     * replaced by a new entry: the whole real `arrow-core-jvm` derivation is runtime-backing-skip-free. A
     * skip reappearing here is a regression in the direct box bridge, not expected noise.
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
        assertTrue(
            d.skipped.isEmpty(),
            "expected ZERO runtime-backing skips deriving the real arrow-core-jvm jar, found " +
                "(${d.skipped.size}): ${d.skipped}",
        )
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
              def run(): String =
                try { arrow.core.raise.context.raise(using com.example.arrowglue.throwingRaise())("boom"); "not raised" }
                catch { case e: IllegalStateException => e.getMessage }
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
        assertEquals(
            "raised: boom",
            value,
            "expected the real context raise to throw IllegalStateException(\"raised: boom\") on Scala " +
                "${ScalaOracle.scalaVersion}",
        )

        // The compiled call resolves to the package-facade raise, never to the Raise interface's own
        // abstract member (the out-of-scope interface-member gap).
        val raiseRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-raise"), "arrow/core/raise/").filter {
            it.name == "raise"
        }
        println("[ArrowConsumerProofTest] raise() references from the compiled consumer: $raiseRefs")
        assertTrue(
            raiseRefs.any {
                it.ownerInternalName == "arrow/core/raise/context/RaiseContextualKt\$package\$" &&
                    it.descriptor == "(Larrow/core/raise/Raise;Ljava/lang/Object;)Lscala/runtime/Nothing\$;"
            },
            "expected the compiled consumer to reference the package-facade raise with the Nothing\$ " +
                "return descriptor, found: $raiseRefs",
        )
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
              def positive(n: Int): arrow.core.Either[String, Int] =
                arrow.core.raise.either(raise => {
                  raise.ensure(n >= 0, () => "negative: " + n)
                  if (n == 13) arrow.core.raise.context.raise(using raise)("unlucky: " + n)
                  n
                })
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
        assertEquals(
            expected,
            value,
            "expected positive(5)/positive(-5)/positive(13) to produce Right/Left/Left on Scala " +
                "${ScalaOracle.scalaVersion}",
        )

        val eitherRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-either"), "arrow/core/raise/").filter {
            it.name == "either" || it.name == "ensure" || it.name == "raise"
        }
        println("[ArrowConsumerProofTest] either/ensure/raise references from the compiled consumer: $eitherRefs")
        assertTrue(
            listOf("either", "ensure", "raise").all { member -> eitherRefs.any { it.name == member } },
            "expected the compiled consumer to reference either, ensure AND raise, found: $eitherRefs",
        )
        assertTrue(
            eitherRefs.all { it.ownerInternalName.endsWith("\$package\$") },
            "expected every either/ensure/raise reference to resolve to Kettle's derived package-facade " +
                "(an owner ending in \$package\$), never the bare RaiseKt/RaiseContextualKt host class " +
                "(a bypass through plain Java interop), found: $eitherRefs",
        )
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
        assertEquals(
            expected,
            value,
            "expected the raised error's length to recover to 4 and the untouched block to return 7 on " +
                "Scala ${ScalaOracle.scalaVersion}",
        )

        val recoverRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-recover"), "arrow/core/raise/").filter {
            it.name == "recover" || it.name == "ensure"
        }
        println("[ArrowConsumerProofTest] recover/ensure references from the compiled consumer: $recoverRefs")
        assertTrue(
            recoverRefs.isNotEmpty() && recoverRefs.all { it.ownerInternalName.endsWith("\$package\$") },
            "expected every recover/ensure reference to resolve to Kettle's derived package-facade (an " +
                "owner ending in \$package\$), never the bare RaiseKt host class, found: $recoverRefs",
        )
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
        assertEquals(
            expected,
            value,
            "expected result[Int](...) and context.result[Int](...) to both return a genuine boxed " +
                "kotlin.Result, and a thrown exception inside the block to surface as Failure, on Scala " +
                "${ScalaOracle.scalaVersion}",
        )

        val resultRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-result"), "arrow/core/raise/").filter {
            it.name == "result"
        }
        println("[ArrowConsumerProofTest] result references from the compiled consumer: $resultRefs")
        assertTrue(
            resultRefs.isNotEmpty() && resultRefs.all { it.ownerInternalName.endsWith("\$package\$") },
            "expected every result reference to resolve to Kettle's derived package-facade (an owner " +
                "ending in \$package\$), never the bare RaiseKt/RaiseContextualKt host class, found: " +
                "$resultRefs",
        )
    }

    /**
     * `Either<String, Int>` via the derived glue's `parsePositive` -- both branches, exhaustive match, no
     * catch-all. The consumer program calls NO `EitherKt.flatMap`/`getOrElse`/`recover`-family member.
     */
    @Test
    fun `Either parsePositive exhaustively matches Left and Right`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import com.example.arrowglue.parsePositive
            import arrow.core.Either

            object ParsePositiveConsumer {
              def describe(e: Either[String, Int]): String = e match {
                case Either.Left(reason) => "Left(" + reason + ")"
                case Either.Right(value) => "Right(" + value + ")"
              }
              def run(): String = describe(parsePositive("42")) + "|" + describe(parsePositive("-7"))
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ParsePositiveConsumer.scala" to src),
                tmp.resolve("out-parse-positive"),
                derived,
                "kettle.consumer.arrow.ParsePositiveConsumer",
                "run",
                "Right(42)|Left(negative: -7)",
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest parsePositive Either FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            "Right(42)|Left(negative: -7)",
            value,
            "expected parsePositive(\"42\")=Right(42), parsePositive(\"-7\")=Left(negative: -7) on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /** `Either.swap()` -- a real, non-function-typed member. `Either.Right(99).swap()` executes. */
    @Test
    fun `Either swap executes`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherSwapConsumer {
              def run(): Int = {
                val swapped: Either[Int, String] = Either.Right[Int](99).swap()
                swapped match {
                  case Either.Left(v) => v
                  case Either.Right(_) => -1
                }
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("EitherSwapConsumer.scala" to src),
                tmp.resolve("out-swap"),
                derived,
                "kettle.consumer.arrow.EitherSwapConsumer",
                "run",
                99,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest Either.swap() FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(99, value, "expected Either.Right(99).swap() == Left(99) on Scala ${ScalaOracle.scalaVersion}")
    }

    /**
     * `Option<String>` via the derived glue's `lookupGreeting` -- `Some`/real Arrow `object None`, both
     * matched.
     */
    @Test
    fun `Option lookupGreeting matches Some and the real Arrow None`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import com.example.arrowglue.lookupGreeting
            import arrow.core.{Option, Some, None}

            object LookupGreetingConsumer {
              def describe(o: Option[String]): String = o match {
                case Some(v) => "Some(" + v + ")"
                case None => "None"
              }
              def run(): String = describe(lookupGreeting("kettle")) + "|" + describe(lookupGreeting("nope"))
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("LookupGreetingConsumer.scala" to src),
                tmp.resolve("out-lookup-greeting"),
                derived,
                "kettle.consumer.arrow.LookupGreetingConsumer",
                "run",
                "Some(Hello from Kettle!)|None",
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest lookupGreeting Option FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            "Some(Hello from Kettle!)|None",
            value,
            "expected lookupGreeting(\"kettle\")=Some(...), lookupGreeting(\"nope\")=None on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /** `Ior<String, Int>` via the derived glue's `noScores`/`oneScore`/`bothScores` -- all three branches. */
    @Test
    fun `Ior noScores oneScore bothScores exhaustively match all three branches`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import com.example.arrowglue.{noScores, oneScore, bothScores}
            import arrow.core.Ior

            object IorConsumer {
              def describe(i: Ior[String, Int]): String = i match {
                case Ior.Left(note) => "Left(" + note + ")"
                case Ior.Right(total) => "Right(" + total + ")"
                case Ior.Both(note, total) => "Both(" + note + "," + total + ")"
              }
              def run(): String = describe(noScores()) + "|" + describe(oneScore(5)) + "|" + describe(bothScores(3, 4))
            }
        """.trimIndent()
        val expected = "Left(no scores provided)|Right(5)|Both(both scores provided, summing,7)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("IorConsumer.scala" to src),
                tmp.resolve("out-ior"),
                derived,
                "kettle.consumer.arrow.IorConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest Ior three-way match FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            expected,
            value,
            "expected all three Ior branches to dispatch correctly on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * Generics-with-variance: `Either<out A, out B>` -- widening `Either[Nothing, Int]` to `Either[String,
     * Int]` at the use site, then executing (not merely typechecking) the widened value.
     */
    @Test
    fun `Either declaration-site variance survives to the use site and executes`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import arrow.core.Either

            object EitherVarianceConsumer {
              def run(): Int = {
                val n: Either[Nothing, Int] = Either.Right[Int](1)
                val w: Either[String, Int] = n
                w match {
                  case Either.Left(_) => -1
                  case Either.Right(v) => v
                }
              }
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("EitherVarianceConsumer.scala" to src),
                tmp.resolve("out-variance"),
                derived,
                "kettle.consumer.arrow.EitherVarianceConsumer",
                "run",
                1,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest Either variance FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            1,
            value,
            "expected widening Either[Nothing, Int] to Either[String, Int] to execute to 1 on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * A real Arrow extension function, called with Scala 3 dot syntax: `7.right()`/`"boom".left()` (both
     * `fun <A> A.right(): Either<Nothing, A>` / `fun <A> A.left(): Either<A, Nothing>`, real top-level
     * extensions in `Either.kt`, neither taking a Kotlin function-typed parameter). Proves the
     * extension-function surface item directly against the real published jar, mirroring
     * `ArrowExtensionFunctionAcceptanceTest`'s own IR-path precedent for the identical construct.
     */
    @Test
    fun `a real Arrow extension function resolves via dot syntax and executes -- Int right, String left`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import arrow.core.Either
            import arrow.core.right
            import arrow.core.left

            object ArrowExtConsumer {
              def run(): String = 7.right().toString + "|" + "boom".left().toString
            }
        """.trimIndent()
        val expected = "Either.Right(7)|Either.Left(boom)"
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("ArrowExtConsumer.scala" to src),
                tmp.resolve("out-ext-fn"),
                derived,
                "kettle.consumer.arrow.ArrowExtConsumer",
                "run",
                expected,
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest 7.right()/\"boom\".left() extension function FAILED on Scala " +
                    "${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            expected,
            value,
            "expected 7.right()/\"boom\".left() to execute on Scala ${ScalaOracle.scalaVersion}",
        )
    }

    /**
     * `-Ycheck:all` passes on the single Scala matrix leg this project builds against. Reuses the `Either`
     * parsePositive scenario, with `-Ycheck:all` added to `-Werror` -- exercises dotty's full tree-consistency checker after every
     * phase of the consumer compile, against the Arrow-derived TASTY (Either's own sealed hierarchy and
     * the glue's module-forwarder facade at once).
     */
    @Test
    fun `-Ycheck-all passes on the Arrow-derived TASTY`(
        @TempDir tmp: Path,
    ) {
        val derived = derived(tmp)
        val src = """
            package kettle.consumer.arrow
            import com.example.arrowglue.parsePositive
            import arrow.core.Either

            object YcheckParsePositiveConsumer {
              def describe(e: Either[String, Int]): String = e match {
                case Either.Left(reason) => "Left(" + reason + ")"
                case Either.Right(value) => "Right(" + value + ")"
              }
              def run(): String = describe(parsePositive("42")) + "|" + describe(parsePositive("-7"))
            }
        """.trimIndent()
        val value = try {
            ConsumerJarOracle.assertRoundTripsAgainst(
                mapOf("YcheckParsePositiveConsumer.scala" to src),
                tmp.resolve("out-ycheck"),
                derived,
                "kettle.consumer.arrow.YcheckParsePositiveConsumer",
                "run",
                "Right(42)|Left(negative: -7)",
                options = listOf("-Werror", "-Ycheck:all"),
            )
        } catch (e: IllegalStateException) {
            throw AssertionError(
                "ArrowConsumerProofTest -Ycheck:all FAILED on Scala ${ScalaOracle.scalaVersion}: ${e.message}",
                e,
            )
        }
        assertEquals(
            "Right(42)|Left(negative: -7)",
            value,
            "expected -Ycheck:all to pass AND execute correctly on Scala ${ScalaOracle.scalaVersion}",
        )
        println(
            "[ArrowConsumerProofTest] -Ycheck:all PASSED on Scala ${ScalaOracle.scalaVersion} for the Arrow-derived TASTY",
        )
    }

    /**
     * `kotlin.Result`'s own `flatMap` carries the receiver the pre-fix bridge dropped, and is now
     * genuinely runtime-backed (confirmed here by reading the real descriptor off the derived facade, not
     * only by the absence of a skip entry). A real Scala CALL is a separate, measured residual: Arrow's
     * `Either.kt` and `Result.kt` each declare their own top-level `flatMap` in the SAME Kotlin package
     * `arrow.core`, so Kettle derives TWO separately-pickled `$package` facades both contributing a
     * `flatMap` member to that one Scala package. Dotty refuses to merge them -- `import arrow.core.flatMap`
     * and a fully-qualified `arrow.core.flatMap(...)` both hit the identical hard error ("Toplevel
     * definition flatMap is defined in ... and also in ...: One of these files should be removed from the
     * classpath"), regardless of call-site spelling. This is a Scala 3 cross-file package-merge limitation,
     * not a Kettle runtime-backing defect; see the SUMMARY's Residuals section for the verbatim compile
     * error.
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
        assertTrue(
            d.skipped.none { it.contains("flatMap") },
            "expected no flatMap-related runtime-backing skip, found: ${d.skipped}",
        )
        val resultFacts = ClassFileFacts.read(classBytesFromJar(d.jar, "arrow/core/Result\$package\$.class"))
        assertTrue(
            resultFacts.hasMethod("flatMap", "(Lkotlin/Result;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;"),
            "expected Result\$package\$ to declare the real Result-typed flatMap bridge, declared: " +
                resultFacts.methodSignatures,
        )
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
        assertEquals(
            expected,
            value,
            "expected toResult() to wrap 5 as Success(5) and toResult(recover) to apply the recover lambda " +
                "to the raised error's length (3) on Scala ${ScalaOracle.scalaVersion}",
        )

        val toResultRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-toresult"), "arrow/core/raise/").filter {
            it.name == "toResult" || it.name == "eagerEffect"
        }
        println("[ArrowConsumerProofTest] toResult/eagerEffect references from the compiled consumer: $toResultRefs")
        assertTrue(
            toResultRefs.isNotEmpty() && toResultRefs.all { it.ownerInternalName.endsWith("\$package\$") },
            "expected every toResult/eagerEffect reference to resolve to Kettle's derived package-facade " +
                "(an owner ending in \$package\$), never the bare RaiseKt host class, found: $toResultRefs",
        )

        // Structurally excludes the pre-fix predicted silent miswire: the facade must declare BOTH the
        // 1-arg and 2-arg toResult descriptors distinctly, not one collapsed onto the other's shape.
        val raiseKtFacts = ClassFileFacts.read(classBytesFromJar(derived.extraRuntimeJars[0], "arrow/core/raise/RaiseKt\$package\$.class"))
        assertTrue(
            raiseKtFacts.hasMethod("toResult", "(Lkotlin/jvm/functions/Function1;)Lkotlin/Result;"),
            "expected the facade to declare the 1-arg toResult overload, declared: " + raiseKtFacts.methodSignatures,
        )
        assertTrue(
            raiseKtFacts.hasMethod(
                "toResult",
                "(Lkotlin/jvm/functions/Function1;Lkotlin/jvm/functions/Function1;)Lkotlin/Result;",
            ),
            "expected the facade to declare the 2-arg toResult overload distinctly from the 1-arg one, " +
                "declared: " + raiseKtFacts.methodSignatures,
        )
    }

    /**
     * `RaiseContextualKt.bind` combines a context parameter (`ResultRaise`) with a direct `kotlin.Result`
     * extension receiver at once -- the exact shape 88-RESEARCH.md's Open Question 1 asked about. `given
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
        assertEquals(
            expected,
            value,
            "expected the context bind to add 20's unwrapped value (20) plus 1 and rewrap to Success(21) " +
                "on Scala ${ScalaOracle.scalaVersion}",
        )

        val bindRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-bind"), "arrow/core/raise/").filter {
            it.name == "bind"
        }
        println("[ArrowConsumerProofTest] bind references from the compiled consumer: $bindRefs")
        assertTrue(
            bindRefs.any {
                it.ownerInternalName == "arrow/core/raise/context/RaiseContextualKt\$package\$" &&
                    it.descriptor == "(Larrow/core/raise/ResultRaise;Lkotlin/Result;)Ljava/lang/Object;"
            },
            "expected the compiled consumer to reference the package-facade context bind with the " +
                "(ResultRaise, Result) descriptor, found: $bindRefs",
        )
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
        assertEquals(
            expected,
            value,
            "expected the ResultRaise member bind to add 20's unwrapped value (20) plus 2 and rewrap to " +
                "Success(22) on Scala ${ScalaOracle.scalaVersion}",
        )

        val bindRefs = ClassFileFacts.referencesFrom(tmp.resolve("out-member-bind"), "arrow/core/raise/").filter {
            it.name == "bind"
        }
        println("[ArrowConsumerProofTest] member bind references from the compiled consumer: $bindRefs")
        assertTrue(
            bindRefs.any {
                it.ownerInternalName == "arrow/core/raise/ResultRaise" &&
                    it.descriptor == "(Lkotlin/Result;)Ljava/lang/Object;"
            },
            "expected the compiled consumer to reference the real ResultRaise class's own bind member, " +
                "never a package facade, found: $bindRefs",
        )

        val resultRaiseFacts = ClassFileFacts.read(
            classBytesFromJar(derived.extraRuntimeJars[0], "arrow/core/raise/ResultRaise.class"),
        )
        assertTrue(
            resultRaiseFacts.hasMethod("bind", "(Lkotlin/Result;)Ljava/lang/Object;"),
            "expected the derived ResultRaise class to declare the patched bind member, declared: " +
                resultRaiseFacts.methodSignatures,
        )
    }
}
