package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Measures, and freezes as passing assertions, the exact JVM member inventory a NATIVE Scala 3 case class
 * and enum carry — the shape Kettle-emitted case classes/enums must eventually imitate (04-11..04-13).
 *
 * Two independent legs: (1) what a native case class/enum's own class files declare, and (2) the exact set
 * of member references a real consumer of them compiles down to. Both are frozen from the measurements in
 * 04-09-PLAN.md's `<measured_facts>`.
 */
class NativeScalaRuntimeShapeTest {
    companion object {
        private val SHAPES_SOURCE =
            "package kettle.gt\n\n" +
                "case class Point(x: Int, y: Int)\n\n" +
                "enum Color:\n" +
                "  case Red, Green, Blue\n"

        private val CONSUMER_SOURCE =
            "package kettle.gt.consumer\n" +
                "import kettle.gt.*\n\n" +
                "object Consumer:\n" +
                "  def run: String =\n" +
                "    val p = Point(1, 2)\n" +
                "    val q = p.copy(y = 9)\n" +
                "    val r = p.copy(3, 4)\n" +
                "    val eq = p == Point(1, 2)\n" +
                "    val h = p.hashCode\n" +
                "    val s = p.toString\n" +
                "    val a = p.x + p.y\n" +
                "    val arity = p.productArity\n" +
                "    val pe = p.productElement(0)\n" +
                "    val pen = p.productElementName(1)\n" +
                "    val pp = p.productPrefix\n" +
                "    val ce = p.canEqual(p)\n" +
                "    val d = p match { case Point(x, y) => x + y }\n" +
                "    val c: Color = Color.Red\n" +
                "    val cs = Color.values.toList.map(_.toString)\n" +
                "    val cv = Color.valueOf(\"Green\")\n" +
                "    val co = c.ordinal\n" +
                "    val cf = Color.fromOrdinal(2)\n" +
                "    val m = c match { case Color.Red => \"r\"; case Color.Green => \"g\"; case Color.Blue => \"b\" }\n" +
                "    val mp = summon[scala.deriving.Mirror.ProductOf[Point]]\n" +
                "    val fp = mp.fromProduct(Tuple2(7, 8))\n" +
                "    s\"\$q \$r \$eq \$h \$s \$a \$arity \$pe \$pen \$pp \$ce \$d \$c \$cs \$cv \$co \$cf \$m \$fp\"\n"

        /** Frozen from 04-09-PLAN.md `<measured_facts>` — 24 rows, Red/Green/Blue expanded to 3 refs. */
        private val FROZEN_CONSUMER_REFS: Set<MemberRef> =
            setOf(
                MemberRef(RefKind.FIELD, "kettle/gt/Point$", "MODULE$", "Lkettle/gt/Point$;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point$", "apply", "(II)Lkettle/gt/Point;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point$", "unapply", "(Lkettle/gt/Point;)Lkettle/gt/Point;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "_1", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "_2", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "x", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "y", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "copy", "(II)Lkettle/gt/Point;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "copy\$default\$1", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "hashCode", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "toString", "()Ljava/lang/String;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "canEqual", "(Ljava/lang/Object;)Z"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "productArity", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "productElement", "(I)Ljava/lang/Object;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "productElementName", "(I)Ljava/lang/String;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Point", "productPrefix", "()Ljava/lang/String;"),
                MemberRef(RefKind.FIELD, "kettle/gt/Color$", "MODULE$", "Lkettle/gt/Color$;"),
                MemberRef(RefKind.FIELD, "kettle/gt/Color$", "Red", "Lkettle/gt/Color;"),
                MemberRef(RefKind.FIELD, "kettle/gt/Color$", "Green", "Lkettle/gt/Color;"),
                MemberRef(RefKind.FIELD, "kettle/gt/Color$", "Blue", "Lkettle/gt/Color;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Color$", "values", "()[Lkettle/gt/Color;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Color$", "valueOf", "(Ljava/lang/String;)Lkettle/gt/Color;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Color$", "fromOrdinal", "(I)Lkettle/gt/Color;"),
                MemberRef(RefKind.METHOD, "kettle/gt/Color", "ordinal", "()I"),
                MemberRef(RefKind.METHOD, "kettle/gt/Color", "toString", "()Ljava/lang/String;"),
                // NOT in 04-09-PLAN.md's <measured_facts> table -- a real measurement correction (see
                // SUMMARY): the consumer package "kettle.gt.consumer" itself starts with the "kettle/gt/"
                // scan prefix, so Consumer's own static-forwarder class (Consumer, distinct from the
                // Consumer$ singleton) also shows up: it references Consumer$.MODULE$/run() to delegate the
                // static `Consumer.run` call to the singleton instance.
                MemberRef(
                    RefKind.FIELD,
                    "kettle/gt/consumer/Consumer$",
                    "MODULE$",
                    "Lkettle/gt/consumer/Consumer$;",
                ),
                MemberRef(RefKind.METHOD, "kettle/gt/consumer/Consumer$", "<init>", "()V"),
                MemberRef(RefKind.METHOD, "kettle/gt/consumer/Consumer$", "run", "()Ljava/lang/String;"),
            )
    }

    private fun compileShapes(outDir: Path): Path {
        val result = ScalaOracle.compile(mapOf("Shapes.scala" to SHAPES_SOURCE), outDir)
        check(result.success) { "Shapes.scala fixture compilation failed:\n" + result.output }
        return outDir
    }

    private fun compileConsumer(
        shapesOut: Path,
        consumerOut: Path,
    ): Path {
        val result =
            ScalaOracle.compile(
                mapOf("Consumer.scala" to CONSUMER_SOURCE),
                consumerOut,
                extraClasspath = listOf(shapesOut),
            )
        check(result.success) { "Consumer.scala fixture compilation failed:\n" + result.output }
        return consumerOut
    }

    @Test
    fun `native case class Point declares the full Scala protocol member set`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue("kettle/gt/Point")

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
        ).forEach { (name, descriptor) ->
            assertTrue(
                facts.hasMethod(name, descriptor),
                "missing $name$descriptor, declared were: " + facts.methodSignatures,
            )
        }
        assertTrue("scala/Product" in facts.interfaces, "interfaces were: " + facts.interfaces)
        assertTrue("java/io/Serializable" in facts.interfaces, "interfaces were: " + facts.interfaces)
    }

    @Test
    fun `native case class companion Point$ carries MODULE$ and the Mirror Product surface`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue($$"kettle/gt/Point$")

        assertTrue(facts.hasField("MODULE$", $$"Lkettle/gt/Point$;"), "fields were: " + facts.fields)
        assertTrue(facts.hasMethod("apply", "(II)Lkettle/gt/Point;"), "methods were: " + facts.methodSignatures)
        assertTrue(
            facts.hasMethod("unapply", "(Lkettle/gt/Point;)Lkettle/gt/Point;"),
            "methods were: " + facts.methodSignatures,
        )
        assertTrue(
            facts.hasMethod("fromProduct", "(Lscala/Product;)Lkettle/gt/Point;"),
            "methods were: " + facts.methodSignatures,
        )
        assertTrue(
            facts.hasMethod("fromProduct", "(Lscala/Product;)Ljava/lang/Object;"),
            "expected the bridge method too, methods were: " + facts.methodSignatures,
        )
        assertTrue(
            "scala/deriving/Mirror\$Product" in facts.interfaces,
            "interfaces were: " + facts.interfaces,
        )
    }

    @Test
    fun `native enum companion Color$ carries per-case static fields and the Mirror Sum surface`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue($$"kettle/gt/Color$")

        listOf("Red", "Green", "Blue").forEach { case ->
            assertTrue(facts.hasField(case, "Lkettle/gt/Color;"), "fields were: " + facts.fields)
        }
        assertTrue(facts.hasMethod("values", "()[Lkettle/gt/Color;"), "methods were: " + facts.methodSignatures)
        assertTrue(
            facts.hasMethod("valueOf", "(Ljava/lang/String;)Lkettle/gt/Color;"),
            "methods were: " + facts.methodSignatures,
        )
        assertTrue(
            facts.hasMethod("fromOrdinal", "(I)Lkettle/gt/Color;"),
            "methods were: " + facts.methodSignatures,
        )
        assertTrue(facts.hasMethod("ordinal", "(Lkettle/gt/Color;)I"), "methods were: " + facts.methodSignatures)
        assertTrue(
            facts.hasMethod("ordinal", "(Ljava/lang/Object;)I"),
            "expected the bridge method too, methods were: " + facts.methodSignatures,
        )
        assertTrue("scala/deriving/Mirror\$Sum" in facts.interfaces, "interfaces were: " + facts.interfaces)
    }

    @Test
    fun `native enum root implements scala reflect Enum`(
        @TempDir tmp: Path,
    ) {
        val outDir = compileShapes(tmp)
        val facts = ClassFileFacts.readAll(outDir).getValue("kettle/gt/Color")

        assertTrue("scala/reflect/Enum" in facts.interfaces, "interfaces were: " + facts.interfaces)
    }

    @Test
    fun `a consumer of a native case class and enum reaches for exactly the frozen member set`(
        @TempDir tmp: Path,
    ) {
        val shapesOut = compileShapes(tmp.resolve("shapes"))
        val consumerOut = compileConsumer(shapesOut, tmp.resolve("consumer"))

        val actual = ClassFileFacts.referencesFrom(consumerOut, "kettle/gt/")

        assertEquals(
            FROZEN_CONSUMER_REFS.sortedBy { it.toString() },
            actual.sortedBy { it.toString() },
            "expected:\n" + FROZEN_CONSUMER_REFS.sortedBy { it.toString() }.joinToString("\n") +
                "\nactual:\n" + actual.sortedBy { it.toString() }.joinToString("\n"),
        )
    }

    @Test
    fun `the native consumer executes and returns a real value`(
        @TempDir tmp: Path,
    ) {
        val shapesOut = compileShapes(tmp.resolve("shapes"))
        val consumerOut = compileConsumer(shapesOut, tmp.resolve("consumer"))

        val value =
            ScalaOracle.invokeObjectMethod(
                classpath = listOf(shapesOut, consumerOut),
                objectFqn = "kettle.gt.consumer.Consumer",
                methodName = "run",
            )

        assertTrue(value is String, "expected a String, got: $value")
        val str = value as String
        assertTrue(str.isNotBlank(), "expected a non-blank result")
        assertTrue(str.startsWith("Point(1,9)"), "expected the result to start with 'Point(1,9)', got: $str")
    }
}
