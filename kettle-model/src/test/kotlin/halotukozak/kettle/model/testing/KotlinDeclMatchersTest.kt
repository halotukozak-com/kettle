package halotukozak.kettle.model.testing

import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class KotlinDeclMatchersTest {
    private val twin = KFunctionDecl(NES("greet"), KTypeRef.INT, hasDispatchableTwin = true)
    private val staticOnly =
        KFunctionDecl(NES("answer"), KTypeRef.INT, jvmMethodName = NES("realName"), hasDispatchableTwin = false)
    private val boxed = KTypeRef.INT.copy(overridesPrimitiveGenericSupertypeMember = true)

    @Test
    fun `shouldHaveDispatchableTwin returns the function when the flag is set`() {
        twin.shouldHaveDispatchableTwin() shouldEqual twin
    }

    @Test
    fun `shouldHaveDispatchableTwin fails naming the function and its jvm name`() {
        val error = shouldThrow<AssertionError> { staticOnly.shouldHaveDispatchableTwin() }

        error.message.orEmpty() shouldContain
            "function answer (jvmMethodName=realName) should have a dispatchable twin but hasDispatchableTwin was false"
    }

    @Test
    fun `shouldNotHaveDispatchableTwin returns the function when the flag is clear`() {
        staticOnly.shouldNotHaveDispatchableTwin() shouldEqual staticOnly
    }

    @Test
    fun `shouldNotHaveDispatchableTwin fails naming the function`() {
        val error = shouldThrow<AssertionError> { twin.shouldNotHaveDispatchableTwin() }

        error.message.orEmpty() shouldContain
            "function greet (jvmMethodName=<same as name>) should have no dispatchable twin but " +
            "hasDispatchableTwin was true"
    }

    @Test
    fun `shouldOverridePrimitiveGenericSupertypeMember accepts a flagged type`() {
        boxed.shouldOverridePrimitiveGenericSupertypeMember() shouldEqual boxed
    }

    @Test
    fun `shouldOverridePrimitiveGenericSupertypeMember fails on an unflagged type with the expected value`() {
        val error = shouldThrow<AssertionError> { KTypeRef.INT.shouldOverridePrimitiveGenericSupertypeMember() }

        error.message.orEmpty() shouldContain
            "should have overridesPrimitiveGenericSupertypeMember=true but was false"
    }

    @Test
    fun `shouldOverridePrimitiveGenericSupertypeMember fails on null`() {
        val missing: KTypeRef? = null

        val error = shouldThrow<AssertionError> { missing.shouldOverridePrimitiveGenericSupertypeMember() }

        error.message.orEmpty() shouldContain
            "type null should have overridesPrimitiveGenericSupertypeMember=true but was null"
    }

    @Test
    fun `shouldNotOverridePrimitiveGenericSupertypeMember accepts an unflagged type`() {
        KTypeRef.INT.shouldNotOverridePrimitiveGenericSupertypeMember() shouldEqual KTypeRef.INT
    }

    @Test
    fun `shouldNotOverridePrimitiveGenericSupertypeMember fails on a flagged type`() {
        val error = shouldThrow<AssertionError> { boxed.shouldNotOverridePrimitiveGenericSupertypeMember() }

        error.message.orEmpty() shouldContain
            "should have overridesPrimitiveGenericSupertypeMember=false but was true"
    }
}
