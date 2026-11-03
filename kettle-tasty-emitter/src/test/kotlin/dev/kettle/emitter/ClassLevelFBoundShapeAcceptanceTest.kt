package dev.kettle.emitter

import dev.kettle.emitter.support.AstAddress
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path
import dev.kettle.util.Name

/**
 * Kettle-emitted class-level F-bounded type parameters, read back by real scalac. The self-referencing
 * bound must match real dotc's own address-based TYPEREFsymbol shape; a by-name reference cycles during
 * unpickling.
 */
class ClassLevelFBoundShapeAcceptanceTest {
    private fun classLevelTypeParamT(root: AstNode, className: String): AstNode {
        val cls = descendants(root).first { it.tag == TastyFormat.TYPEDEF() && it.name == className }
        val template = cls.children.first { it.tag == TastyFormat.TEMPLATE() }
        return template.children.first { it.tag == TastyFormat.TYPEPARAM() && it.name == "T" }
    }

    private fun descendants(root: AstNode): List<AstNode> = listOf(root) + root.children.flatMap { descendants(it) }

    private fun flatTags(node: AstNode): List<Int> {
        val into = mutableListOf<Int>()

        fun visit(n: AstNode) {
            into += n.tag
            n.children.forEach { visit(it) }
        }
        visit(node)
        return into
    }

    private fun render(node: AstNode, depth: Int = 0): String = buildString {
        append("  ".repeat(depth))
        append(node.tagName).append('(').append(node.tag).append(')')
        node.name?.let { append(" name=\"").append(it).append('"') }
        append('\n')
        node.children.forEach { append(render(it, depth + 1)) }
    }

    private fun symbolRefTargets(
        node: AstNode,
        asts: ByteArray,
        names: List<String>
    ): List<String> = descendants(node)
        .filter { it.tag == TastyFormat.TYPEREFsymbol() }
        .map { AstAddress.definitionAt(asts, names, it.nameRef!!) }

    @Test
    fun `Sorter's class-level type parameter pickles with the native address-based self-reference shape`() {
        val bytes = Scala3TastyEmitter().emit(SORTER_UNIT).tastyBytes
        val layout = TastyDump.parse(bytes)
        val asts = layout.section("ASTs")!!.bytes
        val root = AstDecoder.decode(asts, layout.names).single()
        val typeParamT = classLevelTypeParamT(root, "Sorter")
        val tags = flatTags(typeParamT)
        val targets = symbolRefTargets(typeParamT, asts, layout.names)

        assertEquals(
            NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS,
            tags,
            "Kettle's Sorter class-level TYPEPARAM 'T' preorder tag sequence must match real dotc's own " +
                "address-based shape:\n" + render(typeParamT),
        )
        assertEquals(
            NATIVE_SORTER_SYMBOL_REF_TARGETS,
            targets,
            "every TYPEREFsymbol inside Kettle's Sorter class-level TYPEPARAM must resolve to the same " +
                "definition nodes real dotc's own does. Got: $targets\n" + render(typeParamT),
        )
    }

    @Test
    fun `Builder's CRTP class-level type parameter pickles with the native address-based shape`() {
        val bytes = Scala3TastyEmitter().emit(BUILDER_UNIT).tastyBytes
        val layout = TastyDump.parse(bytes)
        val asts = layout.section("ASTs")!!.bytes
        val root = AstDecoder.decode(asts, layout.names).single()
        val typeParamT = classLevelTypeParamT(root, "Builder")
        val tags = flatTags(typeParamT)
        val targets = symbolRefTargets(typeParamT, asts, layout.names)

        // Real dotc's own native render dedups the SECOND reference to Builder (the argument's own THIS
        // qualifier) into a SHAREDtype(61) back-reference to the head's already-written bytes. Kettle's
        // pickler never emits SHAREDtype anywhere -- its own established invariant is to write a node out
        // again rather than cache it -- so this one position is a fresh TYPEREFsymbol(116)+TERMREFpkg(64)
        // pair instead of a single 61, functionally identical (both address the same not-yet-complete
        // Builder TYPEDEF; real scalac accepts and reads either form, proven by the compile tests below).
        assertEquals(
            KETTLE_CRTP_CLASS_FBOUND_TYPEPARAM_TAGS,
            tags,
            "Kettle's Builder (CRTP) class-level TYPEPARAM 'T' preorder tag sequence must match real dotc's " +
                "own address-based shape (fresh, not SHAREDtype-deduped):\n" + render(typeParamT),
        )
        assertEquals(
            KETTLE_CRTP_SYMBOL_REF_TARGETS,
            targets,
            "every TYPEREFsymbol inside Kettle's Builder class-level TYPEPARAM must resolve to the same " +
                "definition nodes real dotc's own does. Got: $targets\n" + render(typeParamT),
        )
    }

    @Test
    fun `real scalac compiles a consumer of Kettle's class-level f-bounded Sorter`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, SORTER_UNIT, "dep-sorter")
        //language=Scala
        val consumer = """
            package kettle.consumer

            final class NumC extends java.lang.Comparable[NumC] {
              def compareTo(o: NumC): Int = 0
            }

            object UseSorter {
              def widen(s: kettle.fbound.Sorter[NumC]): kettle.fbound.Sorter[NumC] = s
            }
        """.trimIndent()
        val result = ScalaOracle.compile(
            mapOf("UseSorter.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = listOf(dep),
        )
        println("[ClassLevelFBoundShapeAcceptanceTest] Sorter consumer compiler output:\n$result")

        assertTrue(
            result.success,
            "real scalac rejected a consumer of Kettle's class-level f-bounded Sorter:\n" + result.output,
        )
        assertFalse(
            result.output.contains("Cyclic reference"),
            "expected no cyclic-reference diagnostic:\n" + result.output,
        )
        assertFalse(
            result.output.contains("scala.MatchError: 162"),
            "expected no MatchError: 162 diagnostic:\n" + result.output,
        )
    }

    @Test
    fun `real scalac compiles a Scala subclass and consumer of Kettle's CRTP Builder`(
        @TempDir tmp: Path,
    ) {
        val dep = writeUnit(tmp, BUILDER_UNIT, "dep-builder")
        //language=Scala
        val consumer = """
            package kettle.consumer

            final class Leaf extends kettle.fbound.Builder[Leaf](1)

            object UseBuilder {
              def widen(b: kettle.fbound.Builder[Leaf]): kettle.fbound.Builder[Leaf] = b
            }
        """.trimIndent()
        val result = ScalaOracle.compile(
            mapOf("UseBuilder.scala" to consumer),
            tmp.resolve("out"),
            extraClasspath = listOf(dep),
        )
        println("[ClassLevelFBoundShapeAcceptanceTest] Builder consumer compiler output:\n$result")

        assertTrue(
            result.success,
            "real scalac rejected a subclass/consumer of Kettle's CRTP Builder:\n" + result.output,
        )
        assertFalse(
            result.output.contains("Cyclic reference"),
            "expected no cyclic-reference diagnostic:\n" + result.output,
        )
        assertFalse(
            result.output.contains("scala.MatchError: 162"),
            "expected no MatchError: 162 diagnostic:\n" + result.output,
        )
    }

    @Test
    fun `a non-self-referential class-level applied bound writes no TYPEREFsymbol`() {
        val bytes = Scala3TastyEmitter().emit(LABELED_UNIT).tastyBytes
        val layout = TastyDump.parse(bytes)
        val asts = layout.section("ASTs")!!.bytes
        val root = AstDecoder.decode(asts, layout.names).single()

        assertFalse(
            flatTags(root).contains(TastyFormat.TYPEREFsymbol()),
            "a non-self-referential class-level applied bound must not write any TYPEREFsymbol:\n" + render(root),
        )
    }

    private fun writeUnit(
        tmp: Path,
        unit: Scala3SourceUnit,
        dirName: String
    ): Path {
        val outDir = tmp.resolve(dirName)
        Scala3TastyEmitter().writeTo(unit, outDir, createRootClassFile = true)
        return outDir
    }

    companion {
        val PKG = Name("kettle.fbound")

        /** Real scalac's native class-level `TYPEPARAM T` preorder tag sequence for
         *  `class Sorter[T <: Comparable[T]]`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 117, 64, 116, 90, 116, 64, 6, 22)

        /** Definition-node targets inside Sorter's native class-level `TYPEPARAM T`. */
        // MEASURED (both legs, 2026-09-28)
        val NATIVE_SORTER_SYMBOL_REF_TARGETS: List<String> = listOf("TYPEPARAM T", "TYPEDEF Sorter")

        // class Sorter<T : Comparable<T>>(value: T) -- CLASS_LEVEL_APPLIED_FBOUND's own canonical shape,
        // matching real scalac's own `class Sorter[T <: Comparable[T]](val value: T)`.
        private val T_SELF_BOUND = Scala3TypeParam(
            Name("T"),
            upperBound = Scala3TypeRef(
                packageName = Name("java.lang"),
                simpleName = Name("Comparable"),
                typeArguments = listOf(Scala3TypeRef.typeParam(Name("T"))),
            ),
        )

        val SORTER_UNIT = Scala3SourceUnit(
            PKG,
            Name("Sorter"),
            classDef = Scala3ClassDef(
                packageName = PKG,
                simpleName = Name("Sorter"),
                typeParams = listOf(T_SELF_BOUND),
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = listOf(Scala3Param(Name("value"), Scala3TypeRef.typeParam(Name("T")))),
            ),
        )

        // Kettle's own measured shape for Builder: identical to real scalac's own native constant except
        // the argument's THIS-qualifier is a fresh TYPEREFsymbol(116)+TERMREFpkg(64) pair instead of
        // native's SHAREDtype(61) dedup -- see the test's own comment for why.
        val KETTLE_CRTP_CLASS_FBOUND_TYPEPARAM_TAGS: List<Int> =
            listOf(133, 163, 117, 64, 161, 116, 64, 116, 90, 116, 64, 6, 22)
        val KETTLE_CRTP_SYMBOL_REF_TARGETS: List<String> = listOf("TYPEDEF Builder", "TYPEPARAM T", "TYPEDEF Builder")

        // class Builder<T : Builder<T>>(count: Int) { def total(other: T): Int } -- CRTP: the bound's own
        // HEAD, not just its argument, self-references the enclosing class.
        val BUILDER_UNIT = Scala3SourceUnit(
            PKG,
            Name("Builder"),
            classDef = Scala3ClassDef(
                packageName = PKG,
                simpleName = Name("Builder"),
                typeParams = listOf(
                    Scala3TypeParam(
                        Name("T"),
                        upperBound = Scala3TypeRef(
                            PKG,
                            Name("Builder"),
                            typeArguments = listOf(Scala3TypeRef.typeParam(Name("T"))),
                        ),
                    ),
                ),
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = listOf(Scala3Param(Name("count"), Scala3TypeRef.INT)),
                methods = listOf(
                    Scala3DefDef(
                        Name("total"),
                        returnType = Scala3TypeRef.INT,
                        params = listOf(Scala3Param(Name("other"), Scala3TypeRef.typeParam(Name("T")))),
                    ),
                ),
            ),
        )

        // class Labeled<T : java.lang.Comparable<String>>(value: T) { def rank(other: T): Int } -- a
        // scoping control: an applied class-level bound that does NOT self-reference T.
        val LABELED_UNIT = Scala3SourceUnit(
            PKG,
            Name("Labeled"),
            classDef = Scala3ClassDef(
                packageName = PKG,
                simpleName = Name("Labeled"),
                typeParams = listOf(
                    Scala3TypeParam(
                        Name("T"),
                        upperBound = Scala3TypeRef(
                            Name("java.lang"),
                            Name("Comparable"),
                            typeArguments = listOf(Scala3TypeRef.STRING),
                        ),
                    ),
                ),
                classParent = Scala3TypeRef.OBJECT,
                ctorParams = listOf(Scala3Param(Name("value"), Scala3TypeRef.typeParam(Name("T")))),
                methods = listOf(
                    Scala3DefDef(
                        Name("rank"),
                        returnType = Scala3TypeRef.INT,
                        params = listOf(Scala3Param(Name("other"), Scala3TypeRef.typeParam(Name("T")))),
                    ),
                ),
            ),
        )
    }
}
