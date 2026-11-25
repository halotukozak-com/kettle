package halotukozak.kettle.emitter.testing

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

class EmitterMatchersPart3Test {
    private fun forwarder(name: String) = RuntimeBackingSpec.Forwarder(
        name = NES(name),
        descriptor = Descriptor("()I"),
        hostInternalName = JvmInternalName("kettle/sample/HostKt"),
        hostIsStatic = true,
    )

    @Test
    fun `forwarder name matchers pass on the matching list`() {
        val forwarders = [forwarder("plain"), forwarder("other")]

        forwarders shouldHaveForwarderNamed NES("plain")
        forwarders shouldNotHaveForwarderNamed NES("missing")
    }

    @Test
    fun `shouldHaveForwarderNamed fails with the wanted name and the names present`() {
        val error = shouldThrow<AssertionError> {
            [forwarder("plain")] shouldHaveForwarderNamed NES("sibling")
        }

        error.message.orEmpty() shouldContain "expected a forwarder named sibling but the forwarders were: [plain]"
    }

    @Test
    fun `shouldNotHaveForwarderNamed fails with the offending forwarders`() {
        val error = shouldThrow<AssertionError> {
            [forwarder("plain"), forwarder("other")] shouldNotHaveForwarderNamed NES("plain")
        }

        error.message.orEmpty() shouldContain "expected no forwarder named plain but found 1: [Forwarder(name=plain"
    }

    @Test
    fun `shouldHaveNoInstructionStartingWith passes when no instruction has the prefix`() {
        ["ALOAD 0", "INVOKEVIRTUAL a.b()V"] shouldHaveNoInstructionStartingWith "FIELD_"
    }

    @Test
    fun `shouldHaveNoInstructionStartingWith fails with the offenders and the whole body`() {
        val error = shouldThrow<AssertionError> {
            ["ALOAD 0", "FIELD_180 a.b", "RETURN"] shouldHaveNoInstructionStartingWith "FIELD_"
        }

        error.message.orEmpty() shouldContain
            "expected no instruction starting with \"FIELD_\" but found [FIELD_180 a.b], body was: " +
            "[ALOAD 0, FIELD_180 a.b, RETURN]"
    }

    @Test
    fun `shouldBeConsumedByPass passes on a missing file`(
        @TempDir tmp: Path,
    ) {
        tmp.resolve("gone.sidecar").shouldBeConsumedByPass()
    }

    @Test
    fun `shouldBeConsumedByPass fails naming the path that survived`(
        @TempDir tmp: Path,
    ) {
        val sidecar = Files.write(tmp.resolve("left.sidecar"), byteArrayOf(1))

        val error = shouldThrow<AssertionError> { sidecar.shouldBeConsumedByPass() }

        error.message.orEmpty() shouldContain
            "expected the sidecar $sidecar to be deleted by the pass but it still exists"
    }
}
