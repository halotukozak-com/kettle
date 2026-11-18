package halotukozak.kettle.testkit

import halotukozak.kettle.testkit.shouldHaveField
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.testkit.testing.shouldCompile
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldNotBeBlank
import io.kotest.matchers.string.shouldStartWith
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Measures, and freezes as passing assertions, the exact JVM member inventory a native Scala 3 case class
 * and enum carry — the shape Kettle-emitted case classes/enums must imitate.
 *
 * Two independent legs: (1) what a native case class/enum's own class files declare, and (2) the exact set
 * of member references a real consumer of them compiles down to.
 */
class NativeScalaRuntimeShapeTest {
    companion {
        //language=Scala
        private val SHAPES_SOURCE = """
            package kettle.gt

            case class Point(x: Int, y: Int)

            enum Color {
              case Red, Green, Blue
            }
        """.trimIndent() + "\n"

        //language=Scala
        private val CONSUMER_SOURCE = $$"""
            package kettle.gt.consumer
            import kettle.gt.*

            object Consumer {
              def run: String = {
                val p = Point(1, 2)
                val q = p.copy(y = 9)
                val r = p.copy(3, 4)
                val eq = p == Point(1, 2)
                val h = p.hashCode
                val s = p.toString
                val a = p.x + p.y
                val arity = p.productArity
                val pe = p.productElement(0)
                val pen = p.productElementName(1)
                val pp = p.productPrefix
                val ce = p.canEqual(p)
                val d = p match { case Point(x, y) => x + y }
                val c: Color = Color.Red
                val cs = Color.values.toList.map(_.toString)
                val cv = Color.valueOf("Green")
                val co = c.ordinal
                val cf = Color.fromOrdinal(2)
                val m = c match { case Color.Red => "r"; case Color.Green => "g"; case Color.Blue => "b" }
                val mp = summon[scala.deriving.Mirror.ProductOf[Point]]
                val fp = mp.fromProduct(Tuple2(7, 8))
                s"$q $r $eq $h $s $a $arity $pe $pen $pp $ce $d $c $cs $cv $co $cf $m $fp"
              }
            }

        """.trimIndent() + "\n"

        /** Scala 3.10 compiles the last case of an exhaustive enum match without touching that case's field. */
        private val LAST_ENUM_CASE_REF =
            MemberRef(RefKind.FIELD, JvmInternalName("kettle/gt/Color$"), NES("Blue"), Descriptor("Lkettle/gt/Color;"))

        /** 24 rows, Red/Green/Blue expanded to 3 refs. */
        private val FROZEN_CONSUMER_REFS: Set<MemberRef> = [
            MemberRef(
                RefKind.FIELD,
                JvmInternalName("kettle/gt/Point$"),
                NES("MODULE$"),
                Descriptor("Lkettle/gt/Point$;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point$"),
                NES("apply"),
                Descriptor("(II)Lkettle/gt/Point;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point$"),
                NES("unapply"),
                Descriptor("(Lkettle/gt/Point;)Lkettle/gt/Point;"),
            ),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES("_1"), Descriptor("()I")),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES("_2"), Descriptor("()I")),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES("x"), Descriptor("()I")),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES("y"), Descriptor("()I")),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point"),
                NES("copy"),
                Descriptor("(II)Lkettle/gt/Point;"),
            ),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES($$"copy$default$1"), Descriptor("()I")),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES("hashCode"), Descriptor("()I")),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point"),
                NES("toString"),
                Descriptor("()Ljava/lang/String;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point"),
                NES("canEqual"),
                Descriptor("(Ljava/lang/Object;)Z"),
            ),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Point"), NES("productArity"), Descriptor("()I")),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point"),
                NES("productElement"),
                Descriptor("(I)Ljava/lang/Object;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point"),
                NES("productElementName"),
                Descriptor("(I)Ljava/lang/String;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Point"),
                NES("productPrefix"),
                Descriptor("()Ljava/lang/String;"),
            ),
            MemberRef(
                RefKind.FIELD,
                JvmInternalName("kettle/gt/Color$"),
                NES("MODULE$"),
                Descriptor("Lkettle/gt/Color$;"),
            ),
            MemberRef(RefKind.FIELD, JvmInternalName("kettle/gt/Color$"), NES("Red"), Descriptor("Lkettle/gt/Color;")),
            MemberRef(
                RefKind.FIELD,
                JvmInternalName("kettle/gt/Color$"),
                NES("Green"),
                Descriptor("Lkettle/gt/Color;"),
            ),
            MemberRef(RefKind.FIELD, JvmInternalName("kettle/gt/Color$"), NES("Blue"), Descriptor("Lkettle/gt/Color;")),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Color$"),
                NES("values"),
                Descriptor("()[Lkettle/gt/Color;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Color$"),
                NES("valueOf"),
                Descriptor("(Ljava/lang/String;)Lkettle/gt/Color;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Color$"),
                NES("fromOrdinal"),
                Descriptor("(I)Lkettle/gt/Color;"),
            ),
            MemberRef(RefKind.METHOD, JvmInternalName("kettle/gt/Color"), NES("ordinal"), Descriptor("()I")),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/Color"),
                NES("toString"),
                Descriptor("()Ljava/lang/String;"),
            ),
            // The consumer package "kettle.gt.consumer" itself starts with the "kettle/gt/" scan
            // prefix, so Consumer's own static-forwarder class (Consumer, distinct from the Consumer$
            // singleton) also shows up: it references Consumer$.MODULE$/run() to delegate the static
            // `Consumer.run` call to the singleton instance.
            MemberRef(
                RefKind.FIELD,
                JvmInternalName("kettle/gt/consumer/Consumer$"),
                NES("MODULE$"),
                Descriptor("Lkettle/gt/consumer/Consumer$;"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/consumer/Consumer$"),
                NES("<init>"),
                Descriptor("()V"),
            ),
            MemberRef(
                RefKind.METHOD,
                JvmInternalName("kettle/gt/consumer/Consumer$"),
                NES("run"),
                Descriptor("()Ljava/lang/String;"),
            ),
        ]
    }

    private fun compileShapes(outDir: Path): Path {
        val result = ScalaOracle.compile(mapOf("Shapes.scala" to SHAPES_SOURCE), outDir)
        result.shouldCompile()
        return outDir
    }

    private fun compileConsumer(shapesOut: Path, consumerOut: Path): Path {
        val result = ScalaOracle.compile(
            mapOf("Consumer.scala" to CONSUMER_SOURCE),
            consumerOut,
            extraClasspath = [shapesOut],
        )
        result.shouldCompile()
        return consumerOut
    }

    @Test
    fun `native case class Point declares the full Scala protocol member set`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue(JvmInternalName("kettle/gt/Point"))

        listOf(
            "x" to "()I",
            "y" to "()I",
            "_1" to "()I",
            "_2" to "()I",
            "copy" to "(II)Lkettle/gt/Point;",
            "canEqual" to "(Ljava/lang/Object;)Z",
            "productArity" to "()I",
            "productPrefix" to "()Ljava/lang/String;",
            "productElement" to "(I)Ljava/lang/Object;",
            "productElementName" to "(I)Ljava/lang/String;",
            "productIterator" to "()Lscala/collection/Iterator;",
            "productElementNames" to "()Lscala/collection/Iterator;",
        ).forAll { [name, descriptor] ->
            facts.shouldHaveMethod(name, descriptor)
        }
        facts.interfaces shouldContain JvmInternalName("scala/Product")
        facts.interfaces shouldContain JvmInternalName("java/io/Serializable")
    }

    @Test
    fun `native case class companion Point$ carries MODULE$ and the Mirror Product surface`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue(JvmInternalName("kettle/gt/Point$"))

        facts.shouldHaveField("MODULE$", "Lkettle/gt/Point$;")
        facts.shouldHaveMethod("apply", "(II)Lkettle/gt/Point;")
        facts.shouldHaveMethod("unapply", "(Lkettle/gt/Point;)Lkettle/gt/Point;")
        facts.shouldHaveMethod("fromProduct", "(Lscala/Product;)Lkettle/gt/Point;")
        facts.shouldHaveMethod("fromProduct", "(Lscala/Product;)Ljava/lang/Object;")
        facts.interfaces shouldContain JvmInternalName($$"scala/deriving/Mirror$Product")
    }

    @Test
    fun `native enum companion Color$ carries per-case static fields and the Mirror Sum surface`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue(JvmInternalName("kettle/gt/Color$"))

        listOf("Red", "Green", "Blue").forAll { case ->
            facts.shouldHaveField(case, "Lkettle/gt/Color;")
        }
        facts.shouldHaveMethod("values", "()[Lkettle/gt/Color;")
        facts.shouldHaveMethod("valueOf", "(Ljava/lang/String;)Lkettle/gt/Color;")
        facts.shouldHaveMethod("fromOrdinal", "(I)Lkettle/gt/Color;")
        facts.shouldHaveMethod("ordinal", "(Lkettle/gt/Color;)I")
        facts.shouldHaveMethod("ordinal", "(Ljava/lang/Object;)I")
        facts.interfaces shouldContain JvmInternalName($$"scala/deriving/Mirror$Sum")
    }

    @Test
    fun `native enum root implements scala reflect Enum`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue(JvmInternalName("kettle/gt/Color"))

        facts.interfaces shouldContain JvmInternalName("scala/reflect/Enum")
    }

    @Test
    fun `a consumer of a native case class and enum reaches for exactly the frozen member set`(
        @TempDir tmp: Path,
    ) {
        val shapesOut = compileShapes(tmp.resolve("shapes"))
        val consumerOut = compileConsumer(shapesOut, tmp.resolve("consumer"))

        val actual = ClassFileFacts.referencesFrom(consumerOut, NES("kettle/gt/"))

        val expected = if (ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 10)) {
            FROZEN_CONSUMER_REFS - LAST_ENUM_CASE_REF
        } else {
            FROZEN_CONSUMER_REFS
        }

        withClue(
            "expected:\n" + expected.sortedBy { it.toString() }.joinToString("\n") +
                "\nactual:\n" + actual.sortedBy { it.toString() }.joinToString("\n"),
        ) {
            actual.sortedBy { it.toString() } shouldEqual expected.sortedBy { it.toString() }
        }
    }

    @Test
    fun `the native consumer executes and returns a real value`(
        @TempDir tmp: Path,
    ) {
        val shapesOut = compileShapes(tmp.resolve("shapes"))
        val consumerOut = compileConsumer(shapesOut, tmp.resolve("consumer"))

        val value = ScalaOracle.invokeObjectMethod(
            classpath = [shapesOut, consumerOut],
            objectFqn = "kettle.gt.consumer.Consumer",
            methodName = "run",
        )

        val str = value.shouldBeInstanceOf<String>()
        str.shouldNotBeBlank()
        str shouldStartWith "Point(1,9)"
    }
}
