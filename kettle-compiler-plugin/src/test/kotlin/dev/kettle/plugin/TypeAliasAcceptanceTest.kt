package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * TYPEALIAS-01 and TYPEALIAS-02 (`.planning/REQUIREMENTS.md`): rung-3 proof — real kotlinc → real Kettle
 * plugin → real scalac → real JVM execution, on both matrix legs, under `-Werror`.
 *
 * TYPEALIAS-01: a Kotlin monomorphic `typealias` is emitted as a Scala 3 top-level `type` alias and
 * resolves transparently in signatures a Scala consumer calls; `Mirror` derivation and pattern matching
 * work through the alias. This test proves all three clauses by execution:
 *  1. `Alias` named as a parameter type in a consumer signature it calls, executing to `11`;
 *  2. `summon[scala.deriving.Mirror.ProductOf[Alias]]` resolving and building a real `Box`, executing to `5`;
 *  3. `(a: Alias) match { case Box(v) => v }`, executing to `8`.
 *
 * TYPEALIAS-02: a Kotlin `typealias` to a function type is emitted and usable from Scala — a `typealias
 * Handler = (Int) -> String` used as an ordinary function value, a Scala lambda literal passed where
 * `Handler` is expected via Scala 3's own SAM conversion of `kotlin.jvm.functions.Function1` (the exact
 * mechanism `FunctionTypeAcceptanceTest` proved for a plain, non-aliased Kotlin function type — the alias
 * requires no different consumer syntax than the underlying type does), executing to `"n=3"`.
 *
 * Emission path (12-02): `IrModuleExtractor` → `KFileDecl.topLevelTypeAliases` →
 * `KotlinToScala3Mapper.mapTypeAlias` → the `<Base>$package` module's `typeAliases` → the pre-existing
 * `Scala3TreePickler.typeAlias()` — NO pickler change. The pickled shape is the one
 * `TypeAliasGroundTruthTest` froze in 12-01 (`PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE = true`,
 * `MONOMORPHIC_ALIAS_HAS_NO_TEMPLATE = true`).
 *
 * The dual-channel assertion pair (`kettleWarnings.isEmpty()` AND `runtimeBacking.skipped.isEmpty()`) at
 * every fixture-emission site is the Phase 11 discipline (`11-01-PLAN.md`): `kettleWarnings` alone hid the
 * `RuntimeBackingSpec.facadeForwarders` bug. Both are mandatory here. Do not weaken an assertion, drop
 * `-Werror`, or replace `invokeObjectMethod` with a typecheck-only assertion — a red test is a production
 * finding to triage.
 */
class TypeAliasAcceptanceTest {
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
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            data class Box(val x: Int)

            typealias Alias = Box
            typealias Handler = (Int) -> String

            fun unbox(b: Box): Int = b.x

            fun apply(h: Handler, n: Int): String = h(n)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Aliases.kt" to FIXTURE_SOURCE.trimIndent())

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.aliases.$name",
            "run",
        )
    }

    @Test
    fun `a monomorphic typealias is nameable in a consumer signature and executes`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "AliasSignature",
                //language=Scala
                """
                package kettle.consumer.aliases
                import kettle.sample.{Alias, Box, unbox}

                object AliasSignature:
                  def take(a: Alias): Int = unbox(a)
                  def run: Int = take(Box(11))
                """.trimIndent(),
            )
        assertEquals(11, result, "expected take(Box(11)) through `type Alias = Box` to execute to 11; got: $result")
    }

    @Test
    fun `Mirror derivation resolves through the alias`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "AliasMirror",
                //language=Scala
                """
                package kettle.consumer.aliases
                import kettle.sample.{Alias, Box}

                object AliasMirror:
                  def run: Int =
                    val m = summon[scala.deriving.Mirror.ProductOf[Alias]]
                    m.fromProduct(Tuple1(5)).asInstanceOf[Box].x
                """.trimIndent(),
            )
        assertEquals(
            5,
            result,
            "expected Mirror.ProductOf[Alias].fromProduct(Tuple1(5)) to build a real Box(5); got: $result",
        )
    }

    @Test
    fun `pattern matching resolves through the alias`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "AliasMatch",
                //language=Scala
                """
                package kettle.consumer.aliases
                import kettle.sample.{Alias, Box}

                object AliasMatch:
                  def run: Int =
                    val a: Alias = Box(8)
                    a match { case Box(v) => v }
                """.trimIndent(),
            )
        assertEquals(8, result, "expected `case Box(v)` through `type Alias = Box` to execute to 8; got: $result")
    }

    @Test
    fun `a function-type alias is usable from Scala as an ordinary function value`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "AliasFunction",
                //language=Scala
                """
                package kettle.consumer.aliases
                import kettle.sample.apply as applyHandler

                object AliasFunction:
                  def run: String = applyHandler((n: Int) => "n=" + n.toString, 3)
                """.trimIndent(),
            )
        assertEquals(
            "n=3",
            result,
            "expected the function-type alias Handler to invoke the Scala lambda to \"n=3\"; got: $result",
        )
    }
}
