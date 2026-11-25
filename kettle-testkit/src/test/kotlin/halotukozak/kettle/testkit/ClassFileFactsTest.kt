package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.shouldHaveField
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Proves `ClassFileFacts` reads declared members/interfaces and outgoing member references from real
 * scalac-compiled `.class` files.
 */
class ClassFileFactsTest {
    private fun compileFixture(outDir: Path): Path {
        val result = ScalaOracle.compile(
            sources = mapOf(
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
        result.shouldCompile()
        return outDir
    }

    @Test
    fun `reading Point class returns internal name, superclass and interfaces`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val facts = ClassFileFacts.read(outDir.resolve("kettle/factsfixture/Point.class"))

        facts.internalName shouldEqual JvmInternalName("kettle/factsfixture/Point")
        facts.superName shouldEqual JvmInternalName("java/lang/Object")
        facts.interfaces shouldContain JvmInternalName("scala/Product")
    }

    @Test
    fun `declared methods include x and copy`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val facts = ClassFileFacts.read(outDir.resolve("kettle/factsfixture/Point.class"))

        facts.shouldHaveMethod("x", "()I")
        facts.shouldHaveMethod("copy", "(II)Lkettle/factsfixture/Point;")
    }

    @Test
    fun `declared fields include x`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val facts = ClassFileFacts.read(outDir.resolve("kettle/factsfixture/Point.class"))

        facts.shouldHaveField("x", "I")
    }

    @Test
    fun `referencesFrom finds the companion apply call`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val refs = ClassFileFacts.referencesFrom(outDir, NES("kettle/factsfixture/"))

        refs shouldContain MemberRef(
            RefKind.METHOD,
            JvmInternalName("kettle/factsfixture/Point$"),
            NES("apply"),
            Descriptor("(II)Lkettle/factsfixture/Point;"),
        )
    }

    @Test
    fun `referencesFrom includes field references for getstatic and getfield`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val refs = ClassFileFacts.referencesFrom(outDir, NES("kettle/factsfixture/"))

        refs.shouldExist {
            it.kind == RefKind.FIELD && it.ownerInternalName == JvmInternalName("kettle/factsfixture/Point$")
        }
    }

    @Test
    fun `referencesFrom includes interface method references for invokeinterface`(
        @TempDir tmp: Path,
    ) {
        val outDir = tempDirWithMirrorConsumer(tmp)
        val refs = ClassFileFacts.referencesFrom(outDir, NES("scala/deriving/"))

        refs.shouldExist { it.kind == RefKind.INTERFACE_METHOD && it.name == NES("fromProduct") }
    }

    private fun tempDirWithMirrorConsumer(tmp: Path): Path {
        val outDir = tmp.resolve("mirror-consumer")
        val result = ScalaOracle.compile(
            sources = mapOf(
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
        result.shouldCompile()
        return outDir
    }

    @Test
    fun `readAll walks subdirectories and ignores non-class files`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileFixture(tmp)
        val txt = outDir.resolve("kettle/factsfixture/notes.txt")
        Files.writeString(txt, "not a class file")

        val all = ClassFileFacts.readAll(outDir)

        all.keys shouldContain JvmInternalName("kettle/factsfixture/Point")
        all.keys shouldContain JvmInternalName("kettle/factsfixture/Use$")
    }
}
