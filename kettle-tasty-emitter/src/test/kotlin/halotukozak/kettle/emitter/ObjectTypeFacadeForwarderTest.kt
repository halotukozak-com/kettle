@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test

/**
 * Proves a top-level function whose receiver or return names a Kotlin object keeps the object's own class in the
 * facade forwarder's descriptor, the same as the host member, so no module-class bridging is needed.
 */
class ObjectTypeFacadeForwarderTest {
    private val hostKt = JvmInternalName("kettle/sample/RegistryKt")

    @Test
    fun `the spec builder gives an object-typed facade forwarder the object class descriptor, the same as the host`() {
        val pkg = NES("kettle.sample")
        val objectType = Scala3TypeRef.ModuleSingleton(Scala3TypeRef(pkg, NES("Registry")))
        val unit = Scala3ObjectUnit(
            pkg,
            NES("Registry\$package"),
            objectDef = Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Registry\$package"),
                isSynthetic = true,
                jvmFacadeInternalName = hostKt,
                methods = [
                    Scala3DefDef(
                        name = NES("describe"),
                        returnType = Scala3TypeRef.STRING,
                        receiverParam = Scala3Param(NES("self"), objectType),
                        params = [
                            Scala3Param(NES("s"), Scala3TypeRef.STRING),
                            Scala3Param(NES("n"), Scala3TypeRef.INT),
                        ],
                        jvmOwnerInternalName = hostKt,
                    ),
                    Scala3DefDef(
                        name = NES("registry"),
                        returnType = objectType,
                        jvmOwnerInternalName = hostKt,
                    ),
                ],
            ),
        )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarders = spec.facade.forwarders.associateBy { it.name }

        forwarders.getValue(NES("describe")).descriptor shouldEqual
            Descriptor("(Lkettle/sample/Registry;Ljava/lang/String;I)Ljava/lang/String;")
        forwarders.getValue(NES("registry")).descriptor shouldEqual Descriptor("()Lkettle/sample/Registry;")
    }
}
