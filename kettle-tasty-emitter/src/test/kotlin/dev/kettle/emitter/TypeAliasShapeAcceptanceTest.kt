package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Closes the loop 12-01 opened: `TypeAliasGroundTruthTest` measured what real scalac WRITES for a
 * package-level `type` alias; this test proves real scalac READS what Kettle writes — a Kettle-pickled
 * `Scala3TypeAlias` member of a `<Base>$package` module resolves from a real Scala 3 consumer under
 * `-Werror`, for both a monomorphic target (TYPEALIAS-01) and an applied `kotlin.jvm.functions.Function1`
 * target (TYPEALIAS-02). The `Scala3TreePickler.typeAlias()` node is unchanged from before Phase 12.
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
        val dep = EmittedDependency.write(listOf(TARGET, ALIASES_MONO), tmp.resolve("dep"))
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C:
              def take(n: kettle.emitted.Name): String = n.toString
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = listOf(dep, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac could not resolve the emitted type alias:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass($$"kettle.emitted.Aliases$package")
        assertTrue(
            inspector.declaredNames(module).contains("Name"),
            "module declarations were: " + inspector.declaredNames(module),
        )
    }

    @Test
    fun `a Kettle-emitted function-type alias resolves from a real Scala 3 consumer`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(TARGET, ALIASES_WITH_HANDLER), tmp.resolve("dep"))
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            object C2:
              def use(h: kettle.emitted.Handler): String = "ok"
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C2.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = listOf(dep, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac could not resolve the emitted function-type alias:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(dep, kotlinStdlibJar) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass($$"kettle.emitted.Aliases$package")
        val names = inspector.declaredNames(module)
        assertTrue(names.contains("Name") && names.contains("Handler"), "module declarations were: $names")
    }

    @Test
    fun `the emitted alias is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(TARGET, ALIASES_MONO), tmp.resolve("dep"))
        //language=Scala
        val consumer =
            """
            package kettle.consumer.bad

            object D:
              def take(n: kettle.emitted.NotDeclared): String = n.toString
            """.trimIndent()
        val bad =
            ScalaOracle.compile(
                mapOf("D.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = listOf(dep, kotlinStdlibJar),
            )
        assertFalse(bad.success, "a type the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    private companion object {
        const val PKG = "kettle.emitted"

        val kotlinStdlibJar: Path =
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )

        /** The alias target — an ordinary emitted class. */
        val TARGET =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Target",
                classDef = Scala3ClassDef(PKG, "Target", classParent = Scala3TypeRef.OBJECT),
            )

        private fun aliasesPackage(aliases: List<Scala3TypeAlias>) =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = $$"Aliases$package",
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = $$"Aliases$package",
                        isSynthetic = true,
                        typeAliases = aliases,
                    ),
            )

        val ALIASES_MONO = aliasesPackage(listOf(Scala3TypeAlias("Name", Scala3TypeRef(PKG, "Target"))))

        /** TYPEALIAS-02: an additional alias whose target is an applied `kotlin.jvm.functions.Function1`. */
        val ALIASES_WITH_HANDLER =
            aliasesPackage(
                listOf(
                    Scala3TypeAlias("Name", Scala3TypeRef(PKG, "Target")),
                    Scala3TypeAlias(
                        "Handler",
                        Scala3TypeRef(
                            "kotlin.jvm.functions",
                            "Function1",
                            typeArguments = listOf(Scala3TypeRef.INT, Scala3TypeRef.STRING),
                        ),
                    ),
                ),
            )
    }
}
