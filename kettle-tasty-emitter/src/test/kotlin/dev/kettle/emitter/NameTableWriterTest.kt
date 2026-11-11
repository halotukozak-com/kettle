package dev.kettle.emitter

import dev.kettle.emitter.pickle.NameTableWriter
import dev.kettle.emitter.pickle.TastyVersionTarget
import dev.kettle.util.NES
import dotty.tools.tasty.TastyFormat
import dotty.tools.tasty.TastyReader
import io.kotest.assertions.withClue
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets

class NameTableWriterTest {
    private fun decode(nameTable: ByteArray): List<String> {
        val reader = TastyReader(nameTable)
        val names = mutableListOf<String>()
        while (!reader.isAtEnd) {
            val tag = reader.readByte()
            val len = reader.readNat()
            val end = reader.currentAddr() + len
            names += when (tag) {
                1 -> {
                    reader.readBytes(len).toString(StandardCharsets.UTF_8)
                }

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
        TastyVersionTarget.MAJOR shouldBe 28
        TastyVersionTarget.MINOR shouldBe 3
        TastyVersionTarget.EXPERIMENTAL shouldBe 0
        TastyFormat.MajorVersion() shouldBe 28
        withClue(
            "tasty-core's own minor version must differ from Kettle's target, otherwise this guard is vacuous",
        ) {
            TastyFormat.MinorVersion() shouldNotBe TastyVersionTarget.MINOR
        }
    }

    @Test
    fun `ASTs is interned at index 0 without being asked for`() {
        val names = NameTableWriter()
        names.size shouldBe 1
        names.utf8("ASTs") shouldBe 0
    }

    @Test
    fun `names are interned, not duplicated`() {
        val names = NameTableWriter()
        val first = names.utf8("Bar")
        val second = names.utf8("Bar")
        second shouldBe first
        names.size shouldBe 2
    }

    @Test
    fun `dotted names nest left-associatively`() {
        val names = NameTableWriter()
        names.qualified(NES("scala.annotation.internal.SourceFile"))
        val decoded = decode(names.toByteArray())
        decoded shouldBe
            listOf(
                "ASTs",
                "scala",
                "annotation",
                "scala.annotation",
                "internal",
                "scala.annotation.internal",
                "SourceFile",
                "scala.annotation.internal.SourceFile",
            )
    }

    @Test
    fun `the Bar fixture name table matches the byte-level reference measured from scalac`() {
        val names = NameTableWriter()
        names.qualified(NES("kettle.emitted"))
        names.utf8("Bar")
        names.signed("<init>", NES("java.lang.Object"))
        names.utf8("Unit")
        names.utf8("scala")

        val bytes = names.toByteArray()
        withClue("name table byte length drifted from the planning reference") { bytes.size shouldBe 85 }
        decode(bytes) shouldBe
            listOf(
                "ASTs",
                "kettle",
                "emitted",
                "kettle.emitted",
                "Bar",
                "<init>",
                "java",
                "lang",
                "java.lang",
                "Object",
                "java.lang.Object",
                "<init>[Signed():java.lang.Object]",
                "Unit",
                "scala",
            )
    }

    @Test
    fun `objectClass appends a tag 23 entry carrying the base name ref`() {
        val names = NameTableWriter()
        val base = names.utf8("Solo")
        val moduleClass = names.objectClass(base)
        withClue("objectClass must append immediately after the base name") { moduleClass shouldBe base + 1 }
        withClue("objectClass must be idempotent") { names.objectClass(base) shouldBe moduleClass }
        val bytes = names.toByteArray()
        // last entry: tag 23, nat-encoded payload length 1 (continuation bit set: 0x80 | 1), payload = nat(base)
        (bytes[bytes.size - 3].toInt() and 0xFF) shouldBe 23
        (bytes[bytes.size - 2].toInt() and 0xFF) shouldBe (0x80 or 1)
        (bytes[bytes.size - 1].toInt() and 0xFF) shouldBe (0x80 or base)
    }

    @Test
    fun `signedRef and signed agree byte-for-byte for a dotted result`() {
        val viaStrings = NameTableWriter()
            .also {
                it.signed(
                    "<init>",
                    NES("java.lang.Object"),
                )
            }.toByteArray()
        val refs = NameTableWriter()
        val original = refs.utf8("<init>")
        val result = refs.qualified(NES("java.lang.Object"))
        refs.signedRef(original, result)
        withClue("ref-taking overload drifted from the string one") { refs.toByteArray() shouldBe viaStrings }
    }

    @Test
    fun `a module constructor signature can name an OBJECTCLASS result`() {
        val names = NameTableWriter()
        val pkg = names.qualified(NES("kettle.emitted"))
        val simple = names.utf8("Solo")
        val fq = names.qualified(NES("kettle.emitted.Solo"))
        val ctor = names.signedRef(names.utf8("<init>"), names.objectClass(fq))
        ctor shouldBeGreaterThan 0
        simple shouldNotBe pkg
    }
}
