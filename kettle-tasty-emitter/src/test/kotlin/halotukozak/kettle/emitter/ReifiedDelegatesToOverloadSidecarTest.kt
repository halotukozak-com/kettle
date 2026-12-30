package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

class ReifiedDelegatesToOverloadSidecarTest {
    private val host = JvmInternalName("kettle/sample/Tops\$package")

    private fun facade(
        forwarders: List<RuntimeBackingSpec.Forwarder> = [],
        defaults: List<RuntimeBackingSpec.DefaultForwarder> = [],
    ) = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = host,
        moduleInternalName = JvmInternalName("kettle/sample/Tops\$package\$"),
        simpleName = NES("Tops"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [],
            suspendForwarders = forwarders,
            defaultForwarders = defaults,
        ),
    )

    @Test
    fun `a suspend forwarder keeps the delegation flag through the sidecar`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("describe"),
            descriptor = Descriptor("(Ljava/lang/String;Lkotlin/reflect/KType;)Ljava/lang/String;"),
            hostInternalName = host,
            hostIsStatic = true,
            hostDescriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
            reifiedClassParams = [NES("R")],
            reifiedKTypeParams = [NES("R")],
            reifiedDelegatesToOverload = true,
        )
        val rendered = RuntimeBackingSpec.render(facade(forwarders = [forwarder]))
        rendered shouldContain "delegating"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.suspendForwarders shouldEqual [forwarder]
    }

    @Test
    fun `a default forwarder keeps the delegation flag through the sidecar`() {
        val forwarder = RuntimeBackingSpec.DefaultForwarder(
            name = NES("describe"),
            descriptor = Descriptor("(Lkotlin/reflect/KType;)Ljava/lang/String;"),
            hostInternalName = host,
            defaultMethodDescriptor = Descriptor("(Ljava/lang/String;ILjava/lang/Object;)Ljava/lang/String;"),
            receiverSource = DefaultReceiverSource.NONE,
            mask = 1,
            droppedParamDescriptors = [Descriptor("Ljava/lang/String;")],
            reifiedClassParams = [NES("T")],
            reifiedKTypeParams = [NES("T")],
            reifiedDelegatesToOverload = true,
        )
        val rendered = RuntimeBackingSpec.render(facade(defaults = [forwarder]))
        rendered shouldContain "delegating"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.defaultForwarders shouldEqual [forwarder]
    }
}
