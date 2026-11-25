package halotukozak.kettle.metadata

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.substringAfterLast
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test

class ClassNamesTest {
    @Test
    fun `a nested class type reference keeps the dot-qualified simple name`() {
        val (packageName, simpleName) = splitClassName("com/widget/Outer.Companion")
        packageName shouldEqual NES("com.widget")
        simpleName shouldEqual NES("Outer.Companion")
    }

    @Test
    fun `a top-level class in a package splits on the last slash`() {
        val (packageName, simpleName) = splitClassName("a/b/C")
        packageName shouldEqual NES("a.b")
        simpleName shouldEqual NES("C")
    }

    @Test
    fun `a default-package top-level class has no package name`() {
        val (packageName, simpleName) = splitClassName("Top")
        packageName.shouldBeNull()
        simpleName shouldEqual NES("Top")
    }

    @Test
    fun `a default-package nested class stays dot-qualified with no package name`() {
        val (packageName, simpleName) = splitClassName("Outer.Inner")
        packageName.shouldBeNull()
        simpleName shouldEqual NES("Outer.Inner")
    }

    @Test
    fun `a declaration's own bare simple name strips to the last dot segment`() {
        splitClassName("com/widget/Outer.Companion").simpleName.substringAfterLast('.') shouldEqual NES("Companion")
        splitClassName("a/B.C.D").simpleName.substringAfterLast('.') shouldEqual NES("D")
        splitClassName("kotlin/collections/Map.Entry").simpleName.substringAfterLast('.') shouldEqual NES("Entry")
        splitClassName("Top").simpleName.substringAfterLast('.') shouldEqual NES("Top")
        splitClassName("Outer.Inner").simpleName.substringAfterLast('.') shouldEqual NES("Inner")
    }

    @Test
    fun `a blank simple name after the last slash is rejected`() {
        shouldThrow<IllegalArgumentException> { splitClassName("a/b/") }
    }
}
