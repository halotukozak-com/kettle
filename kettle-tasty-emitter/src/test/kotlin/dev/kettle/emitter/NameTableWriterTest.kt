package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.TastyVersionTarget
import dotty.tools.tasty.TastyFormat
import dotty.tools.tasty.TastyReader
import java.nio.charset.StandardCharsets
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Test

class NameTableWriterTest {

    private fun decode(nameTable: ByteArray): List<String> {
        val reader = TastyReader(nameTable)
        val names = mutableListOf<String>()
        while (!reader.isAtEnd) {
            val tag = reader.readByte()
            val len = reader.readNat()
            val end = reader.currentAddr() + len
            names += when (tag) {
                1 -> String(reader.readBytes(len), StandardCharsets.UTF_8)
                2 -> {
                    val qualifier = names[reader.readNat()]
                    val selector = names[reader.readNat()]
                    "$qualifier.$selector"
                }
                63 -> {
                    val original = names[reader.readNat()]
                    val result = names[reader.readNat()]
                    val params = mutableListOf<String>()
                    while (reader.currentAddr() < end) params += names[reader.readNat()]
                    "$original[Signed(${params.joinToString(",")}):$result]"
                }
                else -> {
                    reader.readBytes(len)
                    "<tag$tag>"
                }
            }
        }
        return names
    }

    @Test
    fun `the emitter target version is pinned to the LTS floor and drifts from the tasty-core artifact`() {
        assertEquals(28, TastyVersionTarget.MAJOR)
        assertEquals(3, TastyVersionTarget.MINOR)
        assertEquals(0, TastyVersionTarget.EXPERIMENTAL)
        assertEquals(28, TastyFormat.MajorVersion())
        assertNotEquals(
            TastyVersionTarget.MINOR,
            TastyFormat.MinorVersion(),
            "tasty-core's own minor version must differ from Kettle's target, otherwise this guard is vacuous",
        )
    }

    @Test
    fun `ASTs is interned at index 0 without being asked for`() {
        val names = NameTableWriter()
        assertEquals(1, names.size)
        assertEquals(0, names.utf8("ASTs"))
    }

    @Test
    fun `names are interned, not duplicated`() {
        val names = NameTableWriter()
        val first = names.utf8("Bar")
        val second = names.utf8("Bar")
        assertEquals(first, second)
        assertEquals(2, names.size)
    }

    @Test
    fun `dotted names nest left-associatively`() {
        val names = NameTableWriter()
        names.qualified("scala.annotation.internal.SourceFile")
        val decoded = decode(names.toByteArray())
        assertEquals(
            listOf(
                "ASTs", "scala", "annotation", "scala.annotation", "internal",
                "scala.annotation.internal", "SourceFile", "scala.annotation.internal.SourceFile",
            ),
            decoded,
        )
    }

    @Test
    fun `the Bar fixture name table matches the byte-level reference measured from scalac`() {
        val names = NameTableWriter()
        names.qualified("kettle.emitted")
        names.utf8("Bar")
        names.signed("<init>", "java.lang.Object")
        names.utf8("Unit")
        names.utf8("scala")

        val bytes = names.toByteArray()
        assertEquals(85, bytes.size, "name table byte length drifted from the planning reference")
        assertEquals(
            listOf(
                "ASTs", "kettle", "emitted", "kettle.emitted", "Bar", "<init>",
                "java", "lang", "java.lang", "Object", "java.lang.Object",
                "<init>[Signed():java.lang.Object]", "Unit", "scala",
            ),
            decode(bytes),
        )
    }
}
