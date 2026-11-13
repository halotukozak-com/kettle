package halotukozak.kettle.mapper.testing

import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class MapperMatchersTest {
    private val diagnostics = ["Box: FUTURE-05 refused", "asT: not public"]

    private fun method(name: String) = Scala3DefDef(name = NES(name), returnType = Scala3TypeRef.UNIT)

    private val methods = [method("apply"), method("plus")]

    @Test
    fun `shouldHaveDiagnosticContaining passes when one diagnostic holds every fragment`() {
        diagnostics.shouldHaveDiagnosticContaining("Box", "FUTURE-05")
    }

    @Test
    fun `shouldHaveDiagnosticContaining fails naming the fragments and the diagnostics`() {
        val error = shouldThrow<AssertionError> {
            diagnostics.shouldHaveDiagnosticContaining("Box", "not public")
        }

        error.message.orEmpty() shouldContain
            "expected a diagnostic containing all of [Box, not public] but diagnostics were: " +
            "[Box: FUTURE-05 refused, asT: not public]"
    }

    @Test
    fun `shouldHaveNoDiagnosticContaining passes when no diagnostic holds every fragment`() {
        diagnostics.shouldHaveNoDiagnosticContaining("Box", "not public")
    }

    @Test
    fun `shouldHaveNoDiagnosticContaining fails naming the matching diagnostics`() {
        val error = shouldThrow<AssertionError> {
            diagnostics.shouldHaveNoDiagnosticContaining("asT")
        }

        error.message.orEmpty() shouldContain
            "expected no diagnostic containing all of [asT] but found: [asT: not public]"
    }

    @Test
    fun `shouldDeclareMethodNamed passes when a method has the name`() {
        methods shouldDeclareMethodNamed NES("plus")
    }

    @Test
    fun `shouldDeclareMethodNamed fails naming the expected name and the method names`() {
        val error = shouldThrow<AssertionError> { methods shouldDeclareMethodNamed NES("minus") }

        error.message.orEmpty() shouldContain "expected a method named minus but methods were: [apply, plus]"
    }

    @Test
    fun `shouldHaveNoMethodNamed passes when no method has the name`() {
        methods shouldHaveNoMethodNamed NES("minus")
    }

    @Test
    fun `shouldHaveNoMethodNamed fails naming the unexpected name and the method names`() {
        val error = shouldThrow<AssertionError> { methods shouldHaveNoMethodNamed NES("apply") }

        error.message.orEmpty() shouldContain "expected no method named apply but methods were: [apply, plus]"
    }
}
