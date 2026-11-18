package halotukozak.kettle.emitter.support

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test

class RuntimeBackingSpecMatchersTest {
    private val withModule = RuntimeBackingSpec.PlainAccessors(
        rootInternalName = JvmInternalName("kettle/sample/Point"),
        moduleInternalName = JvmInternalName("kettle/sample/Point$"),
        simpleName = NES("Point"),
    )
    private val withoutModule = RuntimeBackingSpec.PlainAccessors(
        rootInternalName = JvmInternalName("kettle/sample/Widget"),
        moduleInternalName = null,
        simpleName = NES("Widget"),
    )

    @Test
    fun `shouldHaveNames passes for matching names and returns the spec`() {
        withModule.shouldHaveNames("kettle/sample/Point", "kettle/sample/Point$", "Point") shouldEqual withModule
        withoutModule.shouldHaveNames("kettle/sample/Widget", null, "Widget") shouldEqual withoutModule
    }

    @Test
    fun `shouldHaveNames reports expected and actual names, printing a missing module as null`() {
        shouldThrow<AssertionError> { withModule.shouldHaveNames("kettle/sample/Point", null, "Point") }
            .message
            .orEmpty() shouldContain
            "spec should have root kettle/sample/Point, module null, simple name Point " +
            "but had root kettle/sample/Point, module kettle/sample/Point$, simple name Point"
        shouldThrow<AssertionError> { withoutModule.shouldHaveNames("kettle/sample/Widget", null, "Other") }
            .message
            .orEmpty() shouldContain
            "spec should have root kettle/sample/Widget, module null, simple name Other " +
            "but had root kettle/sample/Widget, module null, simple name Widget"
    }

    @Test
    fun `shouldHaveRootAndModule passes for matching names and returns the spec`() {
        withModule.shouldHaveRootAndModule("kettle/sample/Point", "kettle/sample/Point$") shouldEqual withModule
        withoutModule.shouldHaveRootAndModule("kettle/sample/Widget", null) shouldEqual withoutModule
    }

    @Test
    fun `shouldHaveRootAndModule reports expected and actual names`() {
        shouldThrow<AssertionError> { withModule.shouldHaveRootAndModule("kettle/sample/Point", null) }
            .message
            .orEmpty() shouldContain
            "spec should have root kettle/sample/Point and module null " +
            "but had root kettle/sample/Point and module kettle/sample/Point$"
        shouldThrow<AssertionError> { withoutModule.shouldHaveRootAndModule("kettle/sample/Other", null) }
            .message
            .orEmpty() shouldContain
            "spec should have root kettle/sample/Other and module null " +
            "but had root kettle/sample/Widget and module null"
    }
}
