package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3TypeRef
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/**
 * Pins [VarargOverloadDisambiguation.descriptorsOf]'s suspend-aware branch (SUSPEND-02, 51-01-PLAN.md
 * Task 3): a suspend-derived [Scala3DefDef]'s computed descriptor hardcodes `Ljava/lang/Object;` for the
 * return component regardless of the real logical return type -- matching
 * `49-VERDICT.md`'s own measured `ABI-DESCRIPTOR-PRIMITIVE-RETURN` verbatim -- and appends the trailing
 * `Continuation` parameter AFTER [Scala3DefDef.params] for BOTH the facade and host descriptor (no
 * divergence, unlike vararg's own Seq/Array split).
 */
class VarargOverloadDisambiguationSuspendTest {
    private fun ownerStatic(def: Scala3DefDef) = def.copy(
        jvmOwnerInternalName = "kettle/sample/SuspendKt",
        jvmOwnerIsStatic = true,
    )

    @Test
    fun `a primitive-returning suspend def with one Int param hardcodes Object return and appends Continuation`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = "answer",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
                trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                isSuspend = true,
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;", descriptors.host)
        assertEquals(descriptors.facade, descriptors.host)
        assertEquals(null, descriptors.varargElementInternalName)
    }

    @Test
    fun `a reference-returning suspend def with zero params hardcodes Object, never the declared reference type`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = "greet",
                returnType = Scala3TypeRef.STRING,
                params = emptyList(),
                trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.STRING)),
                isSuspend = true,
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals("(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;", descriptors.host)
        assertEquals(descriptors.facade, descriptors.host)
    }

    @Test
    fun `a suspend def with a leading context param and a receiver keeps leading order, trailing continuation last`() {
        val loggerType = Scala3TypeRef("kettle.sample", "Logger")
        val boxType = Scala3TypeRef("kettle.sample", "Box")
        val def = ownerStatic(
            Scala3DefDef(
                name = "described",
                returnType = Scala3TypeRef.INT,
                contextParams = listOf(Scala3Param("logger", loggerType)),
                receiverParam = Scala3Param("b", boxType),
                params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
                trailingUsingParam = Scala3Param("c", Scala3TypeRef.continuation(Scala3TypeRef.INT)),
                isSuspend = true,
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals(
            "(Lkettle/sample/Logger;Lkettle/sample/Box;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;",
            descriptors.host,
        )
        assertEquals(descriptors.facade, descriptors.host)
    }

    @Test
    fun `a non-suspend def's descriptor is byte-identical to before this task -- regression`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = "plain",
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param("x", Scala3TypeRef.INT)),
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals("(I)I", descriptors.host)
        assertEquals(descriptors.facade, descriptors.host)
    }
}
