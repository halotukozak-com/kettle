package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

/**
 * A Kotlin member whose name is not a plain identifier keeps its raw JVM name, while scalac compiles every
 * call to it under the encoded name, so the backing must expose the encoded name and forward to the raw one.
 */
class NonIdentifierNameBackingSpecTest {
    private val pkg = NES("kettle.sample")

    @Test
    fun `a facade forwarder is named by the encoded name and targets the raw host name`() {
        val unit = Scala3ObjectUnit(
            pkg,
            NES("Registry"),
            objectDef = Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Registry"),
                methods = [
                    Scala3DefDef(
                        NES("list all"),
                        Scala3TypeRef.STRING,
                        jvmOwnerInternalName = JvmInternalName("kettle/sample/Registry"),
                        jvmOwnerIsStatic = false,
                    ),
                ],
            ),
        )

        val facade = RuntimeBackingSpec
            .allFor(unit)
            .single()
            .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()
            .facade
        val forwarder = facade.forwarders.single()

        forwarder.name shouldEqual NES($$"list$u0020all")
        forwarder.hostName shouldEqual NES("list all")
    }

    @Test
    fun `a class member gets an encoded-name alias that forwards to the raw name`() {
        val unit = Scala3ClassUnit(
            pkg,
            NES("Counter"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [Scala3DefDef(NES("add one"), Scala3TypeRef.INT)],
            ),
        )

        val alias = RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>()
            .single()
            .operatorAliases
            .single()

        alias.name shouldEqual NES($$"add$u0020one")
        alias.realMethodName shouldEqual NES("add one")
        alias.descriptor shouldEqual Descriptor("()I")
    }

    @Test
    fun `a class member extension alias carries the receiver as its first parameter`() {
        val unit = Scala3ClassUnit(
            pkg,
            NES("Counter"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [
                    Scala3DefDef(
                        NES("tag it"),
                        Scala3TypeRef.INT,
                        receiverParam = Scala3Param(NES("self"), Scala3TypeRef.STRING),
                        params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
                    ),
                ],
            ),
        )

        RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>()
            .single()
            .operatorAliases
            .single()
            .descriptor shouldEqual Descriptor("(Ljava/lang/String;I)I")
    }

    @Test
    fun `a value class member compiled under a mangled -impl name gets no encoded-name alias`() {
        val unit = Scala3ClassUnit(
            pkg,
            NES("Meters"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Meters"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [
                    Scala3DefDef(
                        NES("equals-impl"),
                        Scala3TypeRef.BOOLEAN,
                        params = [Scala3Param(NES("other"), Scala3TypeRef.OBJECT)],
                        jvmMethodName = NES("equals-impl"),
                    ),
                ],
            ),
        )

        RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>() shouldHaveSize 0
    }

    @Test
    fun `a plain identifier member needs no alias`() {
        val unit = Scala3ClassUnit(
            pkg,
            NES("Counter"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Counter"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [Scala3DefDef(NES("addOne"), Scala3TypeRef.INT)],
            ),
        )

        RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>() shouldHaveSize 0
    }

    @Test
    fun `names containing spaces and percent signs survive the sidecar text`() {
        val forwarder = RuntimeBackingSpec.Forwarder(
            name = NES($$"a$u0020b"),
            descriptor = Descriptor("()I"),
            hostInternalName = JvmInternalName("kettle/sample/Registry"),
            hostIsStatic = true,
            hostName = NES("a b%20c"),
        )
        val spec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Registry"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Registry$"),
            simpleName = NES("Registry"),
            facade = RuntimeBackingSpec.FacadeForwarders(forwarders = [forwarder], defaultForwarders = []),
        )

        val parsed = RuntimeBackingSpec
            .parse(RuntimeBackingSpec.render(spec))
            .shouldBeInstanceOf<RuntimeBackingSpec.ModuleFacade>()

        parsed.facade.forwarders
            .single()
            .hostName shouldEqual NES("a b%20c")
    }
}
