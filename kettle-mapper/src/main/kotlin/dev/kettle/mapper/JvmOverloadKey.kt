package dev.kettle.mapper

import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.util.Name
import dev.kettle.util.invoke

/**
 * The facade's own JVM overload identity, used only for the erased-signature collision guard in
 * [KotlinToScala3Mapper.resolveDefaultOverloadCollisions]. Always computed scalac-side, so
 * [JvmErasure.descriptorOf]'s `hostAliases` stays empty here -- see `JvmDescriptors` in kettle-tasty-emitter,
 * the other caller of that same table, for the one place that does pass one.
 *
 * Name + erased parameter descriptors — the JVM's own overload identity. The RETURN type is deliberately
 * excluded: the JVM permits two methods differing only in return type, but scalac will not let a consumer
 * disambiguate them, and Kettle must not emit a pair a consumer cannot call. A suspend def's trailing
 * `using` Continuation is a real JVM parameter and is included here too.
 */
internal val Scala3DefDef.jvmOverloadKey: Name
    get() = Name(
        name.toString() +
            (listOfNotNull(receiverParam) + contextParams + params + listOfNotNull(suspendClause?.param))
                .joinToString("", "(", ")") { JvmErasure.descriptorOf(it.type, emptyMap(), emptyMap()) },
    )
