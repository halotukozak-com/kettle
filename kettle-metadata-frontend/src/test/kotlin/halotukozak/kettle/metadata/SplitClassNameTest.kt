package halotukozak.kettle.metadata

import halotukozak.kettle.util.NES
import halotukozak.kettle.util.substringAfterLast
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class SplitClassNameTest {
    @Test
    fun `a nested class type reference keeps the dot-qualified simple name`() {
        val (packageName, simpleName) = splitClassName("com/widget/Outer.Companion")
        packageName shouldBe NES("com.widget")
        simpleName shouldBe NES("Outer.Companion")
    }

    @Test
    fun `a top-level class in a package splits on the last slash`() {
        val (packageName, simpleName) = splitClassName("a/b/C")
        packageName shouldBe NES("a.b")
        simpleName shouldBe NES("C")
    }

    @Test
    fun `a default-package top-level class has no package name`() {
        val (packageName, simpleName) = splitClassName("Top")
        packageName.shouldBeNull()
        simpleName shouldBe NES("Top")
    }

    @Test
    fun `a default-package nested class stays dot-qualified with no package name`() {
        val (packageName, simpleName) = splitClassName("Outer.Inner")
        packageName.shouldBeNull()
        simpleName shouldBe NES("Outer.Inner")
    }

    @Test
    fun `a declaration's own bare simple name strips to the last dot segment`() {
        splitClassName("com/widget/Outer.Companion").simpleName.substringAfterLast('.') shouldBe NES("Companion")
        splitClassName("a/B.C.D").simpleName.substringAfterLast('.') shouldBe NES("D")
        splitClassName("kotlin/collections/Map.Entry").simpleName.substringAfterLast('.') shouldBe NES("Entry")
        splitClassName("Top").simpleName.substringAfterLast('.') shouldBe NES("Top")
        splitClassName("Outer.Inner").simpleName.substringAfterLast('.') shouldBe NES("Inner")
    }

    @Test
    fun `a blank simple name after the last slash is rejected`() {
        shouldThrow<IllegalArgumentException> { splitClassName("a/b/") }
    }
}
