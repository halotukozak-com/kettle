package dev.kettle.mapper

import dev.kettle.model.scala3.JvmErasureTable
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.util.invoke

/**
 * JVM-erasure descriptor computation, used only for the erased-signature collision guard in
 * [KotlinToScala3Mapper.resolveDefaultOverloadCollisions]. A thin forwarder onto
 * [JvmErasureTable] (kettle-model), which this table models the scalac-side erasure of (the facade's own
 * overload identity is always scalac-side, so [JvmErasureTable]'s own kotlinc-host override hook is never
 * exercised here -- see `JvmDescriptors` in kettle-tasty-emitter, the other caller of that same table, for
 * the one place that does use it).
 *
 * [overloadKey] deliberately keeps the empty-map default -- speculatively widening it is an anti-pattern to
 * avoid.
 */
internal object JvmErasure {
    /** The JVM internal name of [ref]. See [JvmErasureTable.internalNameOf]. */
    fun internalNameOf(ref: Scala3TypeRef): String = JvmErasureTable.internalNameOf(ref)

    /** The exact JVM descriptor `ref` erases to, given `typeParamBounds`. See [JvmErasureTable.descriptorOf]. */
    fun descriptorOf(input: Pair<Scala3TypeRef, Map<String, Scala3TypeRef>>): String {
        val (ref, typeParamBounds) = input
        return JvmErasureTable.descriptorOf(ref, typeParamBounds, emptyMap())
    }

    /** Name + erased parameter descriptors — the JVM's own overload identity. The RETURN type is
     *  deliberately excluded: the JVM permits two methods differing only in return type, but scalac will
     *  not let a consumer disambiguate them, and Kettle must not emit a pair a consumer cannot call. A
     *  suspend def's trailing `using` Continuation is a real JVM parameter and is included here too. */
    fun overloadKey(def: Scala3DefDef): String = def.name +
        (listOfNotNull(def.receiverParam) + def.contextParams + def.params + listOfNotNull(def.suspendClause?.param))
            .joinToString("", "(", ")") { descriptorOf(it.type to emptyMap()) }
}
