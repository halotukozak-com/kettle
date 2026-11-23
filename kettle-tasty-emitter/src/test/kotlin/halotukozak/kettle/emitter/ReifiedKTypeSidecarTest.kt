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

class ReifiedKTypeSidecarTest {
    private val host = JvmInternalName("kettle/sample/Tops\$package")

    private fun facade(
        forwarders: List<RuntimeBackingSpec.Forwarder> = [],
        defaults: List<RuntimeBackingSpec.DefaultForwarder> = [],
    ) = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = host,
        moduleInternalName = JvmInternalName("kettle/sample/Tops\$package\$"),
        simpleName = NES("Tops"),
        facade = RuntimeBackingSpec.FacadeForwarders(forwarders = forwarders, defaultForwarders = defaults),
    )

    @Test
    fun `a forwarder keeps which reified parameters take a KType evidence through the sidecar`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES("describe"),
            descriptor = Descriptor(
                "(Ljava/lang/Object;Lscala/reflect/ClassTag;Lkotlin/reflect/KType;)Ljava/lang/String;",
            ),
            hostInternalName = host,
            hostIsStatic = true,
            hostDescriptor = Descriptor("(Ljava/lang/Object;)Ljava/lang/String;"),
            reifiedClassParams = [NES("A"), NES("B")],
            reifiedKTypeParams = [NES("B")],
        )
        val rendered = RuntimeBackingSpec.render(facade(forwarders = [forwarder]))
        rendered shouldContain "reified A,B ktype B"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.forwarders shouldEqual [forwarder]
    }

    @Test
    fun `a default forwarder keeps which reified parameters take a KType evidence through the sidecar`() {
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
        )
        val rendered = RuntimeBackingSpec.render(facade(defaults = [forwarder]))
        rendered shouldContain "reified T ktype T"
        val parsed = RuntimeBackingSpec.parse(rendered).shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
        parsed.facade.defaultForwarders shouldEqual [forwarder]
    }
}
