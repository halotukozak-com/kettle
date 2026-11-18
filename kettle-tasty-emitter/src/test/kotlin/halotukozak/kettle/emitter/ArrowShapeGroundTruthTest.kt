package halotukozak.kettle.emitter

import dotty.tools.tasty.TastyFormat
import halotukozak.kettle.testkit.ScalaOracle
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * The file layout scalac writes for a sealed class with nested case classes. The TASTY shapes themselves are
 * golden dumps in `kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`:
 * `scala-arrow-method-typeparam`, `scala-arrow-extension-typeparam`, `scala-arrow-nested-class-type-projection`,
 * `scala-nested-child-annotation-argument` and `scala-applied-generic-signature-param`.
 *
 * Real scalac writes exactly ONE `.tasty` per top-level declaration: `Outer` carries both nested classes and
 * both of their companions, and no `Outer$Inner.tasty` / `Outer$Other.tasty` exists, although separate `.class`
 * files do. `TastyDumpFixture` has no key for an emitted-file layout, so this one assertion stays here.
 */
class ArrowShapeGroundTruthTest {
    companion {
        //language=Scala
        private val OUTER_SOURCE = """
            package kettle.ref

            sealed abstract class Outer[+A, +B] {
              case class Inner[+A](value: A) extends Outer[A, Nothing]
              case class Other[+B](value: B) extends Outer[Nothing, B]
            }

            class User {
              def take(o: Outer[String, Int]): Int = 0
              def takeInner(i: Outer[_, _]#Inner[String]): String = i.value
            }
        """.trimIndent()

        /**
         * `identity[A](a: A)`'s TYPEPARAM subtree: `TYPEPARAM name TYPEBOUNDStpt(lo, hi)` with no `PRIVATE`/
         * `LOCAL`/variance flags, the shape `Scala3TreePickler.constructorLevelTypeParam` writes. Compared
         * against the pickler in `Scala3TreePicklerTest`.
         */
        val METHOD_TYPEPARAM_TAGS: List<Int> = [
            TastyFormat.TYPEPARAM(),
            TastyFormat.TYPEBOUNDStpt(),
            TastyFormat.TYPEREF(), // Nothing
            TastyFormat.SHAREDtype(), // Nothing's own qualifier
            TastyFormat.TYPEREF(), // Any
            TastyFormat.SHAREDtype(), // Any's own qualifier
        ]

        /** Tag order of `Outer`'s TEMPLATE children: nested `Inner`/`Other` TYPEDEFs with their companion pairs. */
        val NESTED_CLASS_TYPEDEF_TAGS: List<Int> = [
            TastyFormat.TYPEPARAM(), // A
            TastyFormat.TYPEPARAM(), // B
            TastyFormat.APPLY(), // super() call
            TastyFormat.DEFDEF(), // <init>
            TastyFormat.TYPEDEF(), // Inner (the nested class itself)
            TastyFormat.VALDEF(), // Inner's own companion value
            TastyFormat.TYPEDEF(), // Inner$ (Inner's own companion module class)
            TastyFormat.TYPEDEF(), // Other (the second nested class)
            TastyFormat.VALDEF(), // Other's own companion value
            TastyFormat.TYPEDEF(), // Other$
        ]

        val NESTED_CLASS_TASTY_FILE_LAYOUT: List<String> = [
            "kettle/ref/Outer.tasty",
            "kettle/ref/Outer.class",
            $$"kettle/ref/Outer$Inner.class",
            $$"kettle/ref/Outer$Inner$.class",
            $$"kettle/ref/Outer$Other.class",
            $$"kettle/ref/Outer$Other$.class",
            // User, declared in the same physical file, gets its own separate .tasty like any top-level class.
            "kettle/ref/User.tasty",
            "kettle/ref/User.class",
        ]
    }

    @Test
    fun `a nested class declared inside a class body`() {
        val out = Files.createTempDirectory("kettle-arrow-layout")
        val result = ScalaOracle.compile(mapOf("Outer.scala" to OUTER_SOURCE), out)
        withClue("reference compile failed:\n" + result.output) {
            result.success.shouldBeTrue()
        }
        val actualLayout = Files
            .walk(out)
            .use { paths ->
                paths.filter { Files.isRegularFile(it) }.map { out.relativize(it).toString() }.toList()
            }.sorted()

        actualLayout shouldEqual NESTED_CLASS_TASTY_FILE_LAYOUT.sorted()
        withClue(
            "expected exactly one .tasty per TOP-LEVEL declaration (Outer, User) -- nested classes share " +
                "Outer's, got: $actualLayout",
        ) {
            actualLayout.count { it.endsWith(".tasty") } shouldEqual 2
        }
        actualLayout.filter { it.endsWith(".tasty") && (it.contains("Inner") || it.contains("Other")) }.shouldBeEmpty()
    }
}
