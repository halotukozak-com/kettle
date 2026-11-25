package halotukozak.kettle.util

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class JvmInternalNameTest {
    @Test
    fun `plain, nested, synthetic and default-package names are accepted`() {
        listOf(
            "kettle/sample/Widget",
            "arrow/core/Widget\$Companion",
            "kettle/sample/Registry\$",
            "kettle/sample/Tops\$package",
            "kettle/sample/TopsKt",
            "bar\$default",
            "Solo",
        ).forEach { JvmInternalName(it).toString() shouldEqual it }
    }

    @Test
    fun `array forms are accepted`() {
        listOf("[I", "[[J", "[Ljava/lang/String;", "[[Lkettle/sample/Widget;").forEach {
            JvmInternalName(it).toString() shouldEqual it
        }
    }

    @Test
    fun `blank, dotted, parenthesised and misplaced descriptor characters are rejected`() {
        listOf(
            "",
            "   ",
            "kettle.sample.Widget",
            "kettle/sample/Widget;",
            "Lkettle/sample/Widget;",
            "kettle/sample/[Widget",
            "(I)V",
            "kettle/sample/Widget()",
        ).forEach { shouldThrow<IllegalArgumentException> { JvmInternalName(it) } }
    }

    @Test
    fun `toString is the raw value so sidecar text is unchanged`() {
        "kettle/sample/Point\$".let { JvmInternalName(it).toString() shouldEqual it }
        "kettle/sample/Point\$".let { "root ${JvmInternalName(it)}" shouldEqual "root $it" }
    }

    @Test
    fun `is a CharSequence so string predicates work without toString`() {
        val name = JvmInternalName($$"kettle/sample/Point$DefaultImpls")
        (name as CharSequence).length shouldEqual 32
        name.endsWith($$"$DefaultImpls") shouldEqual true
        name.startsWith("kettle/") shouldEqual true
        name.contains("sample") shouldEqual true
        name[0] shouldEqual 'k'
    }

    @Test
    fun `toNonEmptyString bridges to the shared name type`() {
        JvmInternalName("kettle/sample/Widget").toNonEmptyString() shouldEqual NES("kettle/sample/Widget")
    }

    @Test
    fun `names compare by their raw value`() {
        (JvmInternalName("a/B") < JvmInternalName("a/C")) shouldEqual true
        listOf(JvmInternalName("b/A"), JvmInternalName("a/Z")).sorted() shouldEqual
            listOf(JvmInternalName("a/Z"), JvmInternalName("b/A"))
    }

    @Test
    fun `package path and simple name split at the last slash`() {
        JvmInternalName("kettle/sample/Widget").packagePath shouldEqual "kettle/sample"
        JvmInternalName("kettle/sample/Widget").simpleName shouldEqual "Widget"
        JvmInternalName("Solo").packagePath shouldEqual ""
        JvmInternalName("Solo").simpleName shouldEqual "Solo"
    }

    @Test
    fun `child joins a nested class name with a dollar`() {
        JvmInternalName("kettle/sample/Outer").child("Inner") shouldEqual JvmInternalName("kettle/sample/Outer\$Inner")
    }

    @Test
    fun `toJvmInternalName validates and toJvmInternalNameOrNull returns null for invalid input`() {
        "kettle/sample/Widget".toJvmInternalName() shouldEqual JvmInternalName("kettle/sample/Widget")
        shouldThrow<IllegalArgumentException> { "kettle.sample.Widget".toJvmInternalName() }
        "[I".toJvmInternalNameOrNull() shouldEqual JvmInternalName("[I")
        "kettle.sample.Widget".toJvmInternalNameOrNull() shouldEqual null
        "".toJvmInternalNameOrNull() shouldEqual null
        "(I)V".toJvmInternalNameOrNull() shouldEqual null
    }

    @Test
    fun `chars and codePoints stream the raw value`() {
        val name = JvmInternalName("a/B")
        name.chars().toArray().toList() shouldEqual listOf('a'.code, '/'.code, 'B'.code)
        name.codePoints().toArray().toList() shouldEqual listOf('a'.code, '/'.code, 'B'.code)
    }

    @Test
    fun `plus appends a segment and keeps the type`() {
        JvmInternalName("kettle/sample") + "/Widget" shouldEqual JvmInternalName("kettle/sample/Widget")
        shouldThrow<IllegalArgumentException> { JvmInternalName("kettle/sample") + ".Widget" }
    }
}
