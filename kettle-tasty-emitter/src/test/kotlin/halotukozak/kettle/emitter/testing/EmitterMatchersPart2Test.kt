package halotukozak.kettle.emitter.testing

import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.support.shouldHaveNoVarargElement
import halotukozak.kettle.emitter.support.shouldHaveVarargElement
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class EmitterMatchersPart2Test {
    private fun forwarder(varargElement: String?) = RuntimeBackingSpec.Forwarder(
        name = NES("routes"),
        descriptor = Descriptor("(Lscala/collection/immutable/Seq;)I"),
        hostInternalName = JvmInternalName("kettle/sample/VarargKt"),
        hostIsStatic = true,
        varargElementInternalName = varargElement?.let { JvmInternalName(it) },
    )

    @Test
    fun `shouldHaveBackedCount passes on the matching count`() {
        RuntimeBackingPass.Report(backed = [Path.of("A.class"), Path.of("A$.class")]) shouldHaveBackedCount 2
    }

    @Test
    fun `shouldHaveBackedCount fails with both counts and the report`() {
        val error = shouldThrow<AssertionError> {
            RuntimeBackingPass.Report(backed = [Path.of("A.class")]) shouldHaveBackedCount 2
        }

        error.message.orEmpty() shouldContain
            "expected 2 backed class file(s) but 1 were backed, report was: Report(backed=[A.class]"
    }

    @Test
    fun `vararg element matchers pass on the matching forwarder`() {
        forwarder("java/lang/String").shouldHaveVarargElement()
        forwarder(null).shouldHaveNoVarargElement()
    }

    @Test
    fun `shouldHaveNoVarargElement fails with the element and the forwarder`() {
        val error = shouldThrow<AssertionError> { forwarder("java/lang/String").shouldHaveNoVarargElement() }

        error.message.orEmpty() shouldContain
            "expected no vararg element internal name but it was java/lang/String, forwarder was: Forwarder("
    }

    @Test
    fun `shouldHaveVarargElement fails with the forwarder`() {
        val error = shouldThrow<AssertionError> { forwarder(null).shouldHaveVarargElement() }

        error.message.orEmpty() shouldContain
            "expected a vararg element internal name but it was null, forwarder was: Forwarder("
    }

    @Test
    fun `shouldExistAfterWrite passes on an existing file`(
        @TempDir tmp: Path
    ) {
        val file = Files.writeString(tmp.resolve("a.kettle-backing"), "x")

        file shouldExistAfterWrite listOf(file)
    }

    @Test
    fun `shouldExistAfterWrite fails with the path and the written list`(
        @TempDir tmp: Path
    ) {
        val missing = tmp.resolve("missing.kettle-backing")

        val error = shouldThrow<AssertionError> { missing shouldExistAfterWrite listOf(tmp.resolve("other")) }

        error.message.orEmpty() shouldContain
            "expected $missing to exist after the write, written was: [${tmp.resolve("other")}]"
    }

    @Test
    fun `shouldReportNonExhaustiveMatch passes on an exhaustivity diagnostic`() {
        "warning: match may not be exhaustive".shouldReportNonExhaustiveMatch()
    }

    @Test
    fun `shouldReportNonExhaustiveMatch fails with the compiler output`() {
        val error = shouldThrow<AssertionError> { "error: value not found".shouldReportNonExhaustiveMatch() }

        error.message.orEmpty() shouldContain
            "expected the diagnostic to mention exhaustiveness or the match itself, output was:\nerror: value not found"
    }
}
