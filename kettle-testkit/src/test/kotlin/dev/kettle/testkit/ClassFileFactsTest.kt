package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves `ClassFileFacts` reads declared members/interfaces and outgoing member references from real
 * scalac-compiled `.class` files — the ASM-backed instrument 04-11..04-13 reuse to measure the runtime gap.
 */
class ClassFileFactsTest {
    private fun compileFixture(outDir: Path): Path {
        val result =
            ScalaOracle.compile(
                sources =
                    mapOf(
                        "Point.scala" to
                            //language=Scala
                            """
                            package kettle.factsfixture

                            case class Point(x: Int, y: Int)
                            object Use { val p = Point(1, 2); val a = p.x + p._1 }
                            """.trimIndent() + "\n",
                    ),
                outDir = outDir,
            )
        check(result.success) { "fixture compilation failed:\n" + result.output }
        return outDir
    }

    @Test
    fun `reading Point class returns internal name, superclass and interfaces`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val facts = ClassFileFacts.read(outDir.resolve("kettle/factsfixture/Point.class"))

        assertEquals("kettle/factsfixture/Point", facts.internalName)
        assertEquals("java/lang/Object", facts.superName)
        assertTrue("scala/Product" in facts.interfaces, "interfaces were: " + facts.interfaces)
    }

    @Test
    fun `declared methods include x and copy`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val facts = ClassFileFacts.read(outDir.resolve("kettle/factsfixture/Point.class"))

        assertTrue(facts.hasMethod("x", "()I"), "method signatures were: " + facts.methodSignatures)
        assertTrue(
            facts.hasMethod("copy", "(II)Lkettle/factsfixture/Point;"),
            "method signatures were: " + facts.methodSignatures,
        )
    }

    @Test
    fun `declared fields include x`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val facts = ClassFileFacts.read(outDir.resolve("kettle/factsfixture/Point.class"))

        assertTrue(facts.hasField("x", "I"), "fields were: " + facts.fields)
    }

    @Test
    fun `referencesFrom finds the companion apply call`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val refs = ClassFileFacts.referencesFrom(outDir, "kettle/factsfixture/")

        assertTrue(
            MemberRef(
                RefKind.METHOD,
                "kettle/factsfixture/Point$",
                "apply",
                "(II)Lkettle/factsfixture/Point;",
            ) in refs,
            "refs were: $refs",
        )
    }

    @Test
    fun `referencesFrom includes field references for getstatic and getfield`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val refs = ClassFileFacts.referencesFrom(outDir, "kettle/factsfixture/")

        assertTrue(
            refs.any { it.kind == RefKind.FIELD && it.ownerInternalName == "kettle/factsfixture/Point$" },
            "expected a FIELD ref on Point\$, refs were: $refs",
        )
    }

    @Test
    fun `referencesFrom includes interface method references for invokeinterface`(
        @TempDir tmp: Path,
    ) {
        val outDir = tempDirWithMirrorConsumer(tmp)
        val refs = ClassFileFacts.referencesFrom(outDir, "scala/deriving/")

        assertTrue(
            refs.any { it.kind == RefKind.INTERFACE_METHOD && it.name == "fromProduct" },
            "expected an INTERFACE_METHOD ref named fromProduct, refs were: $refs",
        )
    }

    private fun tempDirWithMirrorConsumer(tmp: Path): Path {
        val outDir = tmp.resolve("mirror-consumer")
        val result =
            ScalaOracle.compile(
                sources =
                    mapOf(
                        "MirrorConsumer.scala" to
                            //language=Scala
                            """
                            package kettle.factsfixture

                            case class Point(x: Int, y: Int)
                            object MirrorUse {
                              val mp = summon[scala.deriving.Mirror.ProductOf[Point]]
                              val fp = mp.fromProduct(Tuple2(7, 8))
                            }
                            """.trimIndent() + "\n",
                    ),
                outDir = outDir,
            )
        check(result.success) { "mirror-consumer fixture compilation failed:\n" + result.output }
        return outDir
    }

    @Test
    fun `readAll walks subdirectories and ignores non-class files`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val txt = outDir.resolve("kettle/factsfixture/notes.txt")
        java.nio.file.Files
            .writeString(txt, "not a class file")

        val all = ClassFileFacts.readAll(outDir)

        assertTrue("kettle/factsfixture/Point" in all.keys, "keys were: " + all.keys)
        assertTrue("kettle/factsfixture/Use$" in all.keys, "keys were: " + all.keys)
    }
}
