package halotukozak.kettle.util

import io.kotest.matchers.shouldBe
import org.junit.jupiter.api.Test

class QualifiedNameTest {
    @Test
    fun `a null package leaves the simple name unchanged`() {
        (null dot NES("Foo")) shouldBe NES("Foo")
    }

    @Test
    fun `a present package is dot-joined before the simple name`() {
        (NES("kettle.sample") dot NES("Foo")) shouldBe NES("kettle.sample.Foo")
    }

    @Test
    fun `a dollar-suffixed facade-object simple name joins the same way`() {
        (NES("kettle.sample") dot NES("Box\$package")) shouldBe NES($$"kettle.sample.Box$package")
    }

    @Test
    fun `a non-nullable package value passes in directly`() {
        val pkg: NonEmptyString = NES("kettle.emitted")
        (pkg dot NES("Foo")) shouldBe NES("kettle.emitted.Foo")
    }
}
