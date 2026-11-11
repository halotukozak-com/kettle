package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import dev.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.comparables.shouldBeGreaterThanOrEqualTo
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Closes the loop the ground truth opened: `TypeAliasGroundTruthTest` measured what real scalac WRITES for a
 * package-level `type` alias; this test proves real scalac READS what Kettle writes — a Kettle-pickled
 * `Scala3TypeAlias` member of a `<Base>$package` module resolves from a real Scala 3 consumer under
 * `-Werror`, for both a monomorphic target and an applied `kotlin.jvm.functions.Function1`
 * target.
 *
 * Idiom copied from [ObjectShapeAcceptanceTest]: hand-build `Scala3SourceUnit`s, `EmittedDependency.write`,
 * compile a Scala consumer against them, then re-open the TASTY with [TastyInspector] to prove it is
 * genuinely read (test 3 is the negative control).
 */
class TypeAliasShapeAcceptanceTest {
    @Test
    fun `a Kettle-emitted top-level type alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([TARGET, ALIASES_MONO], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C:
              def take(n: kettle.emitted.Name): String = n.toString
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue("scalac could not resolve the emitted type alias:\n" + ok.output) { ok.success.shouldBeTrue() }

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass($$"kettle.emitted.Aliases$package")
        inspector.declaredNames(module) shouldContain "Name"
    }

    @Test
    fun `a Kettle-emitted function-type alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([TARGET, ALIASES_WITH_HANDLER], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer

            object C2:
              def use(h: kettle.emitted.Handler): String = "ok"
        """.trimIndent()
        val ok = ScalaOracle.compile(
            mapOf("C2.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
            options = ["-Werror"],
        )
        withClue(
            "scalac could not resolve the emitted function-type alias:\n" + ok.output,
        ) {
            ok.success.shouldBeTrue()
        }

        val inspector = TastyInspector.open(listOf(dep, kotlinStdlibJar) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass($$"kettle.emitted.Aliases$package")
        val names = inspector.declaredNames(module)
        names shouldContain "Name"
        names shouldContain "Handler"
    }

    @Test
    fun `the emitted alias is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write([TARGET, ALIASES_MONO], tmp.resolve("dep"))
        //language=Scala
        val consumer = """
            package kettle.consumer.bad

            object D:
              def take(n: kettle.emitted.NotDeclared): String = n.toString
        """.trimIndent()
        val bad = ScalaOracle.compile(
            mapOf("D.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = [dep, kotlinStdlibJar],
        )
        withClue("a type the TASTY never declared must not resolve:\n" + bad.output) { bad.success.shouldBeFalse() }
        bad.errorCount shouldBeGreaterThanOrEqualTo 1
    }

    companion {
        val PKG = NES("kettle.emitted")

        val kotlinStdlibJar: Path = Paths.get(
            Class
                .forName("kotlin.jvm.internal.Intrinsics")
                .protectionDomain.codeSource.location
                .toURI(),
        )

        /** The alias target — an ordinary emitted class. */
        val TARGET = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES("Target"),
            classDef = Scala3ClassDef(PKG, NES("Target"), classParent = Scala3TypeRef.OBJECT),
        )

        private fun aliasesPackage(aliases: List<Scala3TypeAlias>) = Scala3SourceUnit(
            packageName = PKG,
            rootName = NES($$"Aliases$package"),
            objectDef = Scala3ObjectDef(
                packageName = PKG,
                simpleName = NES($$"Aliases$package"),
                isSynthetic = true,
                typeAliases = aliases,
            ),
        )

        val ALIASES_MONO = aliasesPackage([Scala3TypeAlias(NES("Name"), Scala3TypeRef(PKG, NES("Target")))])

        /** An additional alias whose target is an applied `kotlin.jvm.functions.Function1`. */
        val ALIASES_WITH_HANDLER = aliasesPackage(
            [
                Scala3TypeAlias(NES("Name"), Scala3TypeRef(PKG, NES("Target"))),
                Scala3TypeAlias(
                    NES("Handler"),
                    Scala3TypeRef(
                        NES("kotlin.jvm.functions"),
                        NES("Function1"),
                        typeArguments = [Scala3TypeRef.INT, Scala3TypeRef.STRING],
                    ),
                ),
            ],
        )
    }
}
