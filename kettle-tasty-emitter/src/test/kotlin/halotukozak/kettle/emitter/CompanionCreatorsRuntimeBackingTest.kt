package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.CompanionCreatorsRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class CompanionCreatorsRuntimeBackingTest {
    private val spec = RuntimeBackingSpec.CompanionCreators(
        rootInternalName = JvmInternalName("p/Owner\$Companion"),
        moduleInternalName = null,
        simpleName = NES("Companion"),
        ownerInternalName = JvmInternalName("p/Owner"),
        constructorDescriptors = [Descriptor("(I)V")],
    )

    @Test
    fun `an owner without a class file is skipped rather than given creators that cannot run`() {
        val result = CompanionCreatorsRuntimeBacking.apply(spec, ByteArray(0), ownerBytes = null)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
    }
}
