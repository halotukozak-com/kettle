package halotukozak.kettle.emitter

import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.SuspendClause
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test

/**
 * Pins [VarargOverloadDisambiguation.descriptorsOf]'s suspend-aware branch: a suspend-derived
 * [Scala3DefDef]'s computed descriptor hardcodes `Ljava/lang/Object;` for the return component
 * regardless of the real logical return type -- matching the real compiled Kotlin ABI's own measured
 * primitive-return erasure verbatim -- and appends the trailing `Continuation` parameter AFTER
 * [Scala3DefDef.params] for BOTH the facade and host descriptor (no divergence, unlike vararg's own
 * Seq/Array split).
 */
class VarargOverloadDisambiguationSuspendTest {
    private fun ownerStatic(def: Scala3DefDef) = def.copy(
        jvmOwnerInternalName = JvmInternalName("kettle/sample/SuspendKt"),
        jvmOwnerIsStatic = true,
    )

    @Test
    fun `a primitive-returning suspend def with one Int param hardcodes Object return and appends Continuation`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = NES("answer"),
                returnType = Scala3TypeRef.INT,
                params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
                suspendClause = SuspendClause(
                    Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                ),
            ),
        )
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def).shouldNotBeNull()
        descriptors.host shouldEqual Descriptor("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        descriptors.host shouldEqual descriptors.facade
        descriptors.varargElementInternalName.shouldBeNull()
    }

    @Test
    fun `a reference-returning suspend def with zero params hardcodes Object, never the declared reference type`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = NES("greet"),
                returnType = Scala3TypeRef.STRING,
                params = [],
                suspendClause = SuspendClause(
                    Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
                ),
            ),
        )
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def).shouldNotBeNull()
        descriptors.host shouldEqual Descriptor("(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;")
        descriptors.host shouldEqual descriptors.facade
    }

    @Test
    fun `a suspend def with a leading context param and a receiver keeps leading order, trailing continuation last`() {
        val loggerType = Scala3TypeRef(NES("kettle.sample"), NES("Logger"))
        val boxType = Scala3TypeRef(NES("kettle.sample"), NES("Box"))
        val def = ownerStatic(
            Scala3DefDef(
                name = NES("described"),
                returnType = Scala3TypeRef.INT,
                contextParams = [Scala3Param(NES("logger"), loggerType)],
                receiverParam = Scala3Param(NES("b"), boxType),
                params = [Scala3Param(NES("x"), Scala3TypeRef.INT)],
                suspendClause = SuspendClause(
                    Scala3Param(NES("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                ),
            ),
        )
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def).shouldNotBeNull()
        descriptors.host shouldEqual
            Descriptor(
                "(Lkettle/sample/Logger;Lkettle/sample/Box;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            )
        descriptors.host shouldEqual descriptors.facade
    }

    @Test
    fun `a non-suspend def's descriptor is byte-identical to before this task -- regression`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = NES("plain"),
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param(NES("x"), Scala3TypeRef.INT)),
            ),
        )
        val descriptors = VarargOverloadDisambiguation.descriptorsOf(def).shouldNotBeNull()
        descriptors.host shouldEqual Descriptor("(I)I")
        descriptors.host shouldEqual descriptors.facade
    }
}
