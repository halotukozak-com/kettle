package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

class UsingLastSidecarTest {
    @Test
    fun `adapters and context counts survive a sidecar round trip`() {
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Ctx\$package"),
            moduleInternalName = JvmInternalName("kettle/sample/Ctx\$package\$"),
            simpleName = NES("Ctx\$package"),
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [
                    RuntimeBackingSpec.DefaultForwarder(
                        name = NES("f"),
                        descriptor = Descriptor("(Lkettle/sample/Base;I)I"),
                        hostInternalName = JvmInternalName("kettle/sample/CtxKt"),
                        defaultMethodDescriptor = Descriptor("(Lkettle/sample/Base;IIILjava/lang/Object;)I"),
                        receiverSource = DefaultReceiverSource.NONE,
                        mask = 2,
                        droppedParamDescriptors = [Descriptor("I")],
                        contextCount = 1,
                    ),
                ],
                usingLastAdapters = [
                    RuntimeBackingSpec.UsingLastAdapter(
                        name = NES("f\$usingLast"),
                        targetName = NES("f"),
                        targetDescriptor = Descriptor("(Lkettle/sample/Base;I)I"),
                        contextCount = 1,
                        valueCount = 1,
                    ),
                ],
            ),
        )

        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `the adapters of a class survive a sidecar round trip`() {
        val spec = RuntimeBackingSpec.UsingLastRoot(
            rootInternalName = JvmInternalName("kettle/sample/Host"),
            moduleInternalName = null,
            simpleName = NES("Host"),
            adapters = [
                RuntimeBackingSpec.UsingLastAdapter(
                    name = NES("member\$usingLast"),
                    targetName = NES("member"),
                    targetDescriptor = Descriptor("(Lkettle/sample/Base;I)I"),
                    contextCount = 1,
                    valueCount = 1,
                ),
            ],
        )

        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }
}
