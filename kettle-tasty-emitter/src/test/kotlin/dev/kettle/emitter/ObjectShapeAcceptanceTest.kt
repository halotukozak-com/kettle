package dev.kettle.emitter

import dev.kettle.emitter.support.EmittedDependency
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves TYPE-04 and TYPE-05 through a real Scala 3 compiler over hand-built [Scala3SourceUnit] values:
 * [dev.kettle.emitter.pickle.Scala3TreePickler.pickle]'s object/companion/`$package` output is not merely
 * byte-shaped correctly — it round-trips through scalac, is really read (not silently ignored), and a
 * consumer can call its members. This does NOT close TYPE-04/05 for real: that needs the Kotlin IR
 * extractor (03-06's mapper, 03-07's wiring) driving the pickler, not hand-built fixtures — see 03-08.
 *
 * The `-Werror` + plain package-import test for the `$package` facade is the whole point of the top-level
 * def/val work: a test that merely asserted a `SYNTHETIC` byte is present would pass for a file scalac
 * cannot resolve anything from.
 */
class ObjectShapeAcceptanceTest {
    @Test
    fun `a standalone object round-trips through a real Scala 3 compiler`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(SOLO), tmp.resolve("dep"))
        val ok =
            ScalaOracle.compile(
                mapOf(
                    "C.scala" to
                        //language=Scala
                        """
                        package kettle.consumer

                        object C {
                          val s: String = kettle.emitted.Solo.greet()
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the emitted object:\n" + ok.output)

        val inspector = TastyInspector.open(listOf(dep) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.emitted.Solo")
        assertTrue(
            inspector.declaredNames(module).contains("greet"),
            "module declarations were: " + inspector.declaredNames(module),
        )
    }

    @Test
    fun `the emitted tasty is really read, not silently ignored`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(SOLO), tmp.resolve("dep"))
        val bad =
            ScalaOracle.compile(
                mapOf(
                    "D.scala" to
                        //language=Scala
                        """
                        package kettle.consumer.bad

                        object D {
                          val s: String = kettle.emitted.Solo.notDeclared()
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
            )
        assertFalse(bad.success, "a member the TASTY never declared must not resolve:\n" + bad.output)
        assertTrue(bad.errorCount >= 1)
    }

    @Test
    fun `a class and its companion object are linked`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(PAIR), tmp.resolve("dep"))
        val ok =
            ScalaOracle.compile(
                mapOf(
                    "C.scala" to
                        //language=Scala
                        """
                        package kettle.consumer

                        object C {
                          val direct: kettle.emitted.Pair = new kettle.emitted.Pair
                          val viaCompanion: kettle.emitted.Pair = kettle.emitted.Pair.make()
                        }
                        """.trimIndent(),
                ),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac rejected the companion pair:\n" + ok.output)
        // One .tasty holds both halves (03-01 Shape 5) — assert the file layout, not just the compile.
        assertTrue(Files.exists(dep.resolve("kettle/emitted/Pair.tasty")))
        assertFalse(Files.exists(dep.resolve($$"kettle/emitted/Pair$.tasty")))
    }

    @Test
    fun `top-level defs resolve through the package, with no wrapper class named`(
        @TempDir tmp: Path,
    ) {
        val dep = EmittedDependency.write(listOf(TOPS), tmp.resolve("dep"))
        //language=Scala
        val consumer =
            """
            package kettle.consumer

            import kettle.emitted.*

            object C {
              val a: Int = topFun(1)
              val b: Int = topVal
            }
            """.trimIndent()
        val ok =
            ScalaOracle.compile(
                mapOf("C.scala" to consumer),
                tmp.resolve("out"),
                extraClasspath = listOf(dep),
                options = listOf("-Werror"),
            )
        assertTrue(ok.success, "scalac could not resolve top-level defs through the package:\n" + ok.output)
        // TYPE-04's actual ask: no wrapper class is exposed to the consumer.
        assertFalse(consumer.contains("Tops"), "the consumer must not name the facade module at all")
        assertTrue(Files.exists(dep.resolve($$"kettle/emitted/Tops$package.tasty")))
    }

    private companion object {
        const val PKG = "kettle.emitted"
        val STRING = Scala3TypeRef("java.lang", "String")
        val INT = Scala3TypeRef("scala", "Int")

        val SOLO =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Solo",
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = "Solo",
                        methods = listOf(Scala3DefDef("greet", STRING)),
                    ),
            )

        // A class and its companion share ONE .tasty (03-01 Shape 5).
        val PAIR =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = "Pair",
                classDef = Scala3ClassDef(PKG, "Pair", classParent = Scala3TypeRef.OBJECT),
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = "Pair",
                        methods = listOf(Scala3DefDef("make", Scala3TypeRef(PKG, "Pair"))),
                    ),
            )

        val TOPS =
            Scala3SourceUnit(
                packageName = PKG,
                rootName = $$"Tops$package",
                objectDef =
                    Scala3ObjectDef(
                        packageName = PKG,
                        simpleName = $$"Tops$package",
                        isSynthetic = true,
                        methods =
                            listOf(
                                Scala3DefDef("topFun", INT, params = listOf(Scala3Param("x", INT))),
                            ),
                        values = listOf(Scala3ValDef("topVal", INT)),
                    ),
            )
    }
}
