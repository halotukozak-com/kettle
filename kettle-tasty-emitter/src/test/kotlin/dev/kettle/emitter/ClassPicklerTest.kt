package dev.kettle.emitter

import dev.kettle.emitter.model.MinimalClassDef
import dev.kettle.emitter.model.QualifiedRef
import dev.kettle.emitter.pickle.ClassPickler
import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.stdlib.StdlibSymbols
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import java.nio.file.Files

class ClassPicklerTest {
    companion object {
        private lateinit var stdlib: StdlibSymbols

        @JvmStatic
        @BeforeAll
        fun openStdlib() {
            stdlib = StdlibSymbols.open(ScalaOracle.classpathEntries)
        }

        /** Golden ASTs bytes measured during planning for `package kettle.emitted; class Bar`. */
        val GOLDEN_ASTS: ByteArray =
            byteArrayOf(
                0x80.toByte(),
                0x9e.toByte(),
                0x40,
                0x83.toByte(),
                0x83.toByte(),
                0x9a.toByte(),
                0x84.toByte(),
                0x9c.toByte(),
                0x97.toByte(),
                0x88.toByte(),
                0x8c.toByte(),
                0xb0.toByte(),
                0x8a.toByte(),
                0x8b.toByte(),
                0x5f,
                0x75,
                0x89.toByte(),
                0x40,
                0x88.toByte(),
                0x75,
                0x89.toByte(),
                0x40,
                0x88.toByte(),
                0x82.toByte(),
                0x87.toByte(),
                0x85.toByte(),
                0x2d,
                0x75,
                0x8c.toByte(),
                0x40,
                0x8d.toByte(),
                0x20,
            )

        val BAR: MinimalClassDef = MinimalClassDef("kettle.emitted", "Bar")
    }

    /**
     * Structurally decodes the node-tag sequence of a single-class `ASTs` section (either Kettle's own
     * shape, with a duplicated owner `TYPEREF`, or real scalac's shape, with a `SHAREDtype`
     * back-reference), returning only the meaningful node tags in pre-order.
     *
     * A naive flat byte scan (classifying each byte as "tag" vs "nat operand" purely by numeric range)
     * is unsound here: nat-encoded name-table indices are written with their continuation bit set
     * (`0x80 | value`), so small indices collide numerically with real node tags (e.g. name-table index 3
     * encodes to the same byte, `0x83`, as the `TYPEDEF` tag). This decoder instead knows the exact,
     * fixed grammar of the minimal-class shape documented in the plan's ground truth, and skips operands
     * by their known shape rather than by guessing from byte value. The owner-type node (Kettle's
     * duplicated `TYPEREF`, scalac's `SHAREDtype`) and any trailing content after the constructor
     * `DEFDEF` (e.g. scalac's `@SourceFile` `ANNOTATION`) are consumed but not recorded, which is the
     * normalisation the differential test needs.
     */
    private fun coreTagSequence(asts: ByteArray): List<Int> {
        var i = 0

        fun readByte(): Int {
            val b = asts[i].toInt() and 0xFF
            i++
            return b
        }

        fun readNat(): Int {
            var x = 0
            while (true) {
                val b = readByte()
                x = (x shl 7) or (b and 0x7F)
                if (b and 0x80 != 0) return x
            }
        }

        // TYPEREF -> TERMREFpkg, the only nested-tree shape used by this grammar's TYPEREFs.
        fun skipTypeRefTree(tags: MutableList<Int>) {
            tags += readByte() // TYPEREF
            readNat() // simple-name ref
            tags += readByte() // TERMREFpkg
            readNat() // package ref
        }

        val tags = mutableListOf<Int>()
        tags += readByte() // PACKAGE
        readNat() // len
        tags += readByte() // TERMREFpkg (package)
        readNat() // package ref
        tags += readByte() // TYPEDEF
        readNat() // len
        readNat() // class simple-name ref
        tags += readByte() // TEMPLATE
        readNat() // len
        tags += readByte() // APPLY (parent constructor call)
        readNat() // len
        tags += readByte() // SELECTin
        readNat() // len
        readNat() // SIGNED("<init>", ...) ref
        tags += readByte() // NEW
        skipTypeRefTree(tags) // NEW's operand: TYPEREF -> TERMREFpkg

        // Owner type: Kettle repeats the TYPEREF -> TERMREFpkg pair; scalac writes a single SHAREDtype
        // back-reference. Both are consumed as pure normalisation and neither contributes a tag.
        when (val ownerTag = readByte()) {
            TastyFormat.TYPEREF() -> {
                readNat()
                readByte() // TERMREFpkg
                readNat()
            }

            TastyFormat.SHAREDtype() -> {
                readNat()
            }

            else -> {
                error("unexpected owner-type tag $ownerTag at byte ${i - 1}")
            }
        }

        tags += readByte() // DEFDEF (primary constructor)
        readNat() // len
        readNat() // "<init>" ref
        tags += readByte() // EMPTYCLAUSE
        skipTypeRefTree(tags) // return type: TYPEREF -> TERMREFpkg
        tags += readByte() // STABLE
        return tags
    }

    @Test
    fun `Bar pickles into the golden ASTs bytes and the golden name table`() {
        val names = NameTableWriter()
        val asts = ClassPickler(names).pickle(BAR, listOf(stdlib.resolve(QualifiedRef.OBJECT)))

        assertArrayEquals(GOLDEN_ASTS, asts, "ASTs bytes drifted from the planning reference")
        assertEquals(85, names.toByteArray().size, "name table byte length drifted")
        assertEquals(14, names.size, "name table entry count drifted")
    }

    @Test
    fun `the section is a single PACKAGE node whose declared length covers the rest`() {
        val asts = ClassPickler(NameTableWriter()).pickle(BAR, listOf(stdlib.resolve(QualifiedRef.OBJECT)))
        assertEquals(TastyFormat.PACKAGE(), asts[0].toInt() and 0xFF)
        val declared = asts[1].toInt() and 0x7F
        assertEquals(asts.size - 2, declared, "PACKAGE length must cover exactly the remaining bytes")
    }

    @Test
    fun `a scala Any parent produces the same tag sequence with different name refs`() {
        val objectNames = NameTableWriter()
        val objectAsts = ClassPickler(objectNames).pickle(BAR, listOf(stdlib.resolve(QualifiedRef.OBJECT)))
        val anyNames = NameTableWriter()
        val anyAsts = ClassPickler(anyNames).pickle(BAR, listOf(stdlib.resolve(QualifiedRef.ANY)))
        assertEquals(coreTagSequence(objectAsts), coreTagSequence(anyAsts))
        assertTrue(
            anyNames.toByteArray().size < objectNames.toByteArray().size,
            "scala.Any has a shorter name table than java.lang.Object",
        )
    }

    @Test
    fun `more than one parent is rejected`() {
        val twoParents = BAR.copy(parents = listOf(QualifiedRef.OBJECT, QualifiedRef.PRODUCT))
        val resolved = twoParents.parents.map { stdlib.resolve(it) }
        val error =
            assertThrows(IllegalArgumentException::class.java) {
                ClassPickler(NameTableWriter()).pickle(twoParents, resolved)
            }
        assertTrue(error.message!!.contains("kettle.emitted.Bar"), "message was: " + error.message)
    }

    @Test
    fun `a trait parent is rejected`() {
        val error =
            assertThrows(IllegalArgumentException::class.java) {
                ClassPickler(NameTableWriter()).pickle(
                    BAR.copy(parents = listOf(QualifiedRef.PRODUCT)),
                    listOf(stdlib.resolve(QualifiedRef.PRODUCT)),
                )
            }
        assertTrue(error.message!!.contains("trait"), "message was: " + error.message)
    }

    @Test
    fun `Kettle's tag sequence matches real scalac's, modulo SHAREDtype and the SourceFile annotation`() {
        val out = Files.createTempDirectory("kettle-pickler-ref")
        val result =
            ScalaOracle.compile(
                mapOf("Bar.scala" to "package kettle.emitted\n\nclass Bar\n"),
                out,
            )
        check(result.success) { "reference compile failed:\n" + result.output }
        val reference = TastyDump.parse(Files.readAllBytes(out.resolve("kettle/emitted/Bar.tasty")))
        val referenceTags = coreTagSequence(reference.section("ASTs")!!.bytes)

        val kettleTags =
            coreTagSequence(
                ClassPickler(NameTableWriter()).pickle(BAR, listOf(stdlib.resolve(QualifiedRef.OBJECT))),
            )

        // coreTagSequence already normalises away the owner-type node (Kettle's duplicated
        // TYPEREF/TERMREFpkg pair vs. scalac's SHAREDtype back-reference) and any trailing content after
        // the constructor DEFDEF (scalac's @SourceFile ANNOTATION); no further filtering is needed.
        assertEquals(
            referenceTags,
            kettleTags,
            "Kettle tag sequence: $kettleTags\nscalac tag sequence: $referenceTags",
        )
    }
}
