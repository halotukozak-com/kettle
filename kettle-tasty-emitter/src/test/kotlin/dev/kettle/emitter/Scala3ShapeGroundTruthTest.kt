package dev.kettle.emitter

import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.AstNode
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path

/**
 * The Scala 3 TASTY shapes Kettle's general pickler (03-03, 03-05) must reproduce.
 *
 * Measured during Phase 3 planning on BOTH matrix legs and found byte-identical. These are the spec:
 * if one of these fails after a Scala 3 bump, the pickler — not the test — is what has to change.
 */
class Scala3ShapeGroundTruthTest {
    private data class Compiled(
        val names: List<String>,
        val asts: ByteArray,
        val outDir: Path,
    ) {
        val tree: List<AstNode> get() = AstDecoder.decode(asts, names)
        val root: AstNode get() = tree.single()

        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is Compiled) return false

            if (names != other.names) return false
            if (!asts.contentEquals(other.asts)) return false
            if (outDir != other.outDir) return false
            if (tree != other.tree) return false
            if (root != other.root) return false

            return true
        }

        override fun hashCode(): Int {
            var result = names.hashCode()
            result = 31 * result + asts.contentHashCode()
            result = 31 * result + outDir.hashCode()
            result = 31 * result + tree.hashCode()
            result = 31 * result + root.hashCode()
            return result
        }
    }

    /** Compiles [source] and decodes the ASTs of the `.tasty` at [tastyRelPath]. */
    private fun compile(
        fileName: String,
        source: String,
        tastyRelPath: String,
    ): Compiled {
        val out = Files.createTempDirectory("kettle-shape")
        val result = ScalaOracle.compile(mapOf(fileName to source), out)
        check(result.success) { "reference compile failed:\n" + result.output }
        val layout = TastyDump.parse(Files.readAllBytes(out.resolve(tastyRelPath)))
        return Compiled(layout.names, layout.section("ASTs")!!.bytes, out)
    }

    private fun AstNode.child(tag: Int): AstNode? = children.firstOrNull { it.tag == tag }

    private fun AstNode.childrenWith(tag: Int): List<AstNode> = children.filter { it.tag == tag }

    private fun AstNode.hasFlag(tag: Int): Boolean = children.any { it.tag == tag }

    @Test
    fun `a trait writes its parent as a bare type and carries the TRAIT flag on the TYPEDEF`() {
        val c = compile("Shape.scala", "package kettle.ref\n\ntrait Shape\n", "kettle/ref/Shape.tasty")
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Shape", typeDef.name)
        assertTrue(typeDef.hasFlag(TastyFormat.TRAIT()), "TRAIT flag missing:\n" + AstDecoder.render(c.asts, c.names))
        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        assertEquals(
            TastyFormat.TYPEREF(),
            template.children.first().tag,
            "a trait's parent must be a bare TYPEREF, not an APPLY:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertFalse(template.children.any { it.tag == TastyFormat.APPLY() })
    }

    @Test
    fun `a class parent is an APPLY and every mixin parent is an IDENTtpt, in declaration order`() {
        val c =
            compile(
                "Sub.scala",
                "package kettle.ref\n\nclass Base\ntrait M1\nclass Sub extends Base with M1\n",
                "kettle/ref/Sub.tasty",
            )
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        assertEquals(TastyFormat.APPLY(), template.children[0].tag, "first parent must be a constructor APPLY")
        assertEquals(TastyFormat.IDENTtpt(), template.children[1].tag, "mixin parent must be an IDENTtpt")
        assertEquals("M1", template.children[1].name)
        assertEquals(TastyFormat.DEFDEF(), template.children[2].tag)
    }

    @Test
    fun `declaration-site variance is one flag on the TEMPLATE's first TYPEPARAM child`() {
        val cov = compile("Box.scala", "package kettle.ref\n\nclass Box[+A]\n", "kettle/ref/Box.tasty")
        val contra = compile("Cell.scala", "package kettle.ref\n\nclass Cell[-A]\n", "kettle/ref/Cell.tasty")
        val inv = compile("Inv.scala", "package kettle.ref\n\nclass Inv[A]\n", "kettle/ref/Inv.tasty")

        fun classTypeParam(c: Compiled): AstNode {
            val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
            assertEquals(
                TastyFormat.TYPEPARAM(),
                template.children.first().tag,
                "TYPEPARAM must be the TEMPLATE's FIRST child, before parents:\n" + AstDecoder.render(c.asts, c.names),
            )
            return template.children.first()
        }

        val covParam = classTypeParam(cov)
        assertEquals("A", covParam.name)
        assertNotNull(covParam.child(TastyFormat.TYPEBOUNDS()), "class-level bounds use TYPEBOUNDS (163)")
        assertTrue(covParam.hasFlag(TastyFormat.PRIVATE()) && covParam.hasFlag(TastyFormat.LOCAL()))
        assertTrue(covParam.hasFlag(TastyFormat.COVARIANT()))
        assertTrue(classTypeParam(contra).hasFlag(TastyFormat.CONTRAVARIANT()))

        val invParam = classTypeParam(inv)
        assertFalse(
            invParam.hasFlag(TastyFormat.COVARIANT()) || invParam.hasFlag(TastyFormat.CONTRAVARIANT()),
            "invariance is the ABSENCE of a flag, not a flag",
        )

        // The three differ by exactly one tag.
        assertEquals(AstDecoder.tags(inv.asts).size + 1, AstDecoder.tags(cov.asts).size)
        assertEquals(AstDecoder.tags(inv.asts).size + 1, AstDecoder.tags(contra.asts).size)
    }

    @Test
    fun `the primary constructor re-declares type params with TYPEBOUNDStpt and no variance`() {
        val c = compile("Box.scala", "package kettle.ref\n\nclass Box[+A]\n", "kettle/ref/Box.tasty")
        val template = c.root.child(TastyFormat.TYPEDEF())!!.child(TastyFormat.TEMPLATE())!!
        val ctor = template.childrenWith(TastyFormat.DEFDEF()).single { it.name == "<init>" }
        val ctorParam = ctor.child(TastyFormat.TYPEPARAM())!!
        assertEquals("A", ctorParam.name)
        assertNotNull(ctorParam.child(TastyFormat.TYPEBOUNDStpt()), "constructor bounds use TYPEBOUNDStpt (164)")
        assertFalse(ctorParam.hasFlag(TastyFormat.COVARIANT()), "no variance flag on the constructor copy")
        assertFalse(ctorParam.hasFlag(TastyFormat.PRIVATE()))
    }

    @Test
    fun `an object is a VALDEF plus an OBJECTCLASS TYPEDEF, both flagged OBJECT, with a SELFDEF`() {
        val c = compile("Solo.scala", "package kettle.ref\n\nobject Solo\n", "kettle/ref/Solo.tasty")
        val valDef = c.root.child(TastyFormat.VALDEF())!!
        assertEquals("Solo", valDef.name)
        assertTrue(valDef.hasFlag(TastyFormat.OBJECT()))
        val typeDef = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals("Solo$", typeDef.name, "module class name must be an OBJECTCLASS entry")
        assertTrue(typeDef.hasFlag(TastyFormat.OBJECT()))
        val template = typeDef.child(TastyFormat.TEMPLATE())!!
        assertNotNull(
            template.child(TastyFormat.SELFDEF()),
            "SELFDEF links the module class to its module value; without it dotc fails at Erasure",
        )
        assertTrue(Files.exists(c.outDir.resolve($$"kettle/ref/Solo$.class")))
    }

    @Test
    fun `a companion pair shares one tasty file and carries no explicit link node`() {
        val c = compile("Pair.scala", "package kettle.ref\n\nclass Pair\nobject Pair\n", "kettle/ref/Pair.tasty")
        val order =
            c.root.children
                .filter {
                    it.tag == TastyFormat.TYPEDEF() || it.tag == TastyFormat.VALDEF()
                }.map { it.tag to it.name }
        assertEquals(
            listOf(
                TastyFormat.TYPEDEF() to "Pair",
                TastyFormat.VALDEF() to "Pair",
                TastyFormat.TYPEDEF() to "Pair$",
            ),
            order,
            "companion layout drifted:\n" + AstDecoder.render(c.asts, c.names),
        )
        assertTrue(Files.exists(c.outDir.resolve("kettle/ref/Pair.class")))
        assertTrue(Files.exists(c.outDir.resolve($$"kettle/ref/Pair$.class")))
    }

    @Test
    fun `top-level defs live in a dollar-package MODULE, refuting the no-facade research claim`() {
        // 03-RESEARCH.md Pattern 3 / Pitfall A claim Scala 3 puts top-level def/val directly under
        // PACKAGE and synthesises the `$package` class only during bytecode generation. Measured false:
        // the module is materialised in TASTY and the top-level members are ITS members.
        val c =
            compile(
                "Tops.scala",
                "package kettle.ref\n\ndef topFun(x: Int): Int = x\nval topVal: Int = 2\n",
                $$"kettle/ref/Tops$package.tasty",
            )
        assertFalse(
            c.root.children.any { it.tag == TastyFormat.DEFDEF() },
            "no top-level DEFDEF may sit directly under PACKAGE:\n" + AstDecoder.render(c.asts, c.names),
        )
        val moduleClass = c.root.child(TastyFormat.TYPEDEF())!!
        assertEquals($$"Tops$package$", moduleClass.name)
        assertTrue(moduleClass.hasFlag(TastyFormat.OBJECT()) && moduleClass.hasFlag(TastyFormat.SYNTHETIC()))
        val members = moduleClass.child(TastyFormat.TEMPLATE())!!.children
        assertTrue(members.any { it.tag == TastyFormat.DEFDEF() && it.name == "topFun" })
        assertTrue(members.any { it.tag == TastyFormat.VALDEF() && it.name == "topVal" })
        assertTrue(Files.exists(c.outDir.resolve($$"kettle/ref/Tops$package.class")))
        assertTrue(Files.exists(c.outDir.resolve($$"kettle/ref/Tops$package$.class")))
    }

    @Test
    fun `real scalac attributes TASTY onto the root class file, and the measurement is recorded`() {
        fun carriesTasty(path: Path): Boolean =
            Files.exists(path) && String(Files.readAllBytes(path), Charsets.ISO_8859_1).contains("TASTY")

        val solo = compile("Solo.scala", "package kettle.ref\n\nobject Solo\n", "kettle/ref/Solo.tasty")
        val pair = compile("Pair.scala", "package kettle.ref\n\nclass Pair\nobject Pair\n", "kettle/ref/Pair.tasty")
        val tops =
            compile(
                "Tops.scala",
                "package kettle.ref\n\ndef topFun(x: Int): Int = x\nval topVal: Int = 2\n",
                $$"kettle/ref/Tops$package.tasty",
            )

        // The root class file — the one whose base name matches the .tasty — always carries the attribute.
        assertTrue(carriesTasty(solo.outDir.resolve("kettle/ref/Solo.class")))
        assertTrue(carriesTasty(pair.outDir.resolve("kettle/ref/Pair.class")))
        assertTrue(carriesTasty(tops.outDir.resolve($$"kettle/ref/Tops$package.class")))

        // Record, do not assume, whether the module class file carries it too. Whatever this prints is
        // what Kettle's emitter must mirror; paste the three booleans into the plan summary.
        println(
            $$"TASTY-attribute placement: Solo$=" + carriesTasty(solo.outDir.resolve($$"kettle/ref/Solo$.class")) +
                $$" Pair$=" + carriesTasty(pair.outDir.resolve($$"kettle/ref/Pair$.class")) +
                $$" Tops$package$=" + carriesTasty(tops.outDir.resolve($$"kettle/ref/Tops$package$.class")),
        )
    }

    @Test
    fun `the oracle version under test is one of the two matrix legs`() {
        assertTrue(
            ScalaOracle.scalaVersion == "3.3.8" || ScalaOracle.scalaVersion == "3.8.4",
            "unexpected -PscalaTestVersion: " + ScalaOracle.scalaVersion,
        )
    }
}
