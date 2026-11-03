package dev.kettle.emitter

import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.SuspendClause
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import dev.kettle.util.Name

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
        jvmOwnerInternalName = Name("kettle/sample/SuspendKt"),
        jvmOwnerIsStatic = true,
    )

    @Test
    fun `a primitive-returning suspend def with one Int param hardcodes Object return and appends Continuation`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = Name("answer"),
                returnType = Scala3TypeRef.INT,
                params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
                suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT))),
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals(Name("(ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"), descriptors.host)
        assertEquals(descriptors.facade, descriptors.host)
        assertEquals(null, descriptors.varargElementInternalName)
    }

    @Test
    fun `a reference-returning suspend def with zero params hardcodes Object, never the declared reference type`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = Name("greet"),
                returnType = Scala3TypeRef.STRING,
                params = [],
                suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.STRING))),
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals(Name("(Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"), descriptors.host)
        assertEquals(descriptors.facade, descriptors.host)
    }

    @Test
    fun `a suspend def with a leading context param and a receiver keeps leading order, trailing continuation last`() {
        val loggerType = Scala3TypeRef(Name("kettle.sample"), Name("Logger"))
        val boxType = Scala3TypeRef(Name("kettle.sample"), Name("Box"))
        val def = ownerStatic(
            Scala3DefDef(
                name = Name("described"),
                returnType = Scala3TypeRef.INT,
                contextParams = [Scala3Param(Name("logger"), loggerType)],
                receiverParam = Scala3Param(Name("b"), boxType),
                params = [Scala3Param(Name("x"), Scala3TypeRef.INT)],
                suspendClause = SuspendClause(Scala3Param(Name("c"), Scala3TypeRef.continuation(Scala3TypeRef.INT))),
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals(
            Name("(Lkettle/sample/Logger;Lkettle/sample/Box;ILkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
            descriptors.host,
        )
        assertEquals(descriptors.facade, descriptors.host)
    }

    @Test
    fun `a non-suspend def's descriptor is byte-identical to before this task -- regression`() {
        val def = ownerStatic(
            Scala3DefDef(
                name = Name("plain"),
                returnType = Scala3TypeRef.INT,
                params = listOf(Scala3Param(Name("x"), Scala3TypeRef.INT)),
            ),
        )
        val descriptors = requireNotNull(VarargOverloadDisambiguation.descriptorsOf(def))
        assertEquals(Name("(I)I"), descriptors.host)
        assertEquals(descriptors.facade, descriptors.host)
    }
}
