package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.JvmErasure.descriptor
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.scalaJvmName
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.plus

/**
 * The facade's own JVM overload identity, used only for the erased-signature collision guard in
 * [halotukozak.kettle.mapper.resolveDefaultOverloadCollisions]. Always computed scalac-side, so
 * [JvmErasure.descriptorOf]'s `hostAliases` stays empty here -- see `JvmDescriptors` in kettle-tasty-emitter,
 * the other caller of that same table, for the one place that does pass one.
 *
 * Name + erased parameter descriptors — the JVM's own overload identity. The RETURN type is deliberately
 * excluded: the JVM permits two methods differing only in return type, but scalac will not let a consumer
 * disambiguate them, and Kettle must not emit a pair a consumer cannot call. A suspend def's trailing
 * `using` Continuation is a real JVM parameter and is included here too.
 */
internal val Scala3DefDef.jvmOverloadKey: NonEmptyString
    get() = name + erasedParameters

private val Scala3DefDef.erasedParameters: String
    get() = (
        listOfNotNull(receiverParam) + contextParams + params + listOfNotNull(suspendClause?.param) +
            reifiedTagParams
    ).joinToString("", "(", ")") { it.type.descriptor() }

/**
 * [jvmOverloadKey] with each type parameter erased to its bound the way kotlinc erases it, so
 * `fun <E : Expression<S>> update(value: E)` and `fun update(value: Expression<*>)` share a key.
 */
internal val Scala3DefDef.boundedJvmOverloadKey: NonEmptyString
    get() {
        val bounds = typeParams.associate { it.name to it.upperBound }
        return name + (
            listOfNotNull(receiverParam) + contextParams + params + listOfNotNull(suspendClause?.param) +
                reifiedTagParams
        ).joinToString("", "(", ")") { it.type.descriptor(bounds) }
    }

/** [jvmOverloadKey] of a [Scala3DefDef.usingLast] def in the clause order Scala declares, under its JVM name. */
internal val Scala3DefDef.scalaOrderKey: NonEmptyString
    get() = (targetName ?: name) +
        (
            listOfNotNull(receiverParam) + params + contextParams + listOfNotNull(suspendClause?.param) +
                reifiedTagParams
        ).joinToString("", "(", ")") { it.type.descriptor() }

/** [jvmOverloadKey] under the real compiled JVM name, which differs from [Scala3DefDef.name] when the declaration carries a JVM-name override. */
internal val Scala3DefDef.realJvmOverloadKey: NonEmptyString
    get() = (jvmMethodName ?: name) + erasedParameters

/**
 * [jvmOverloadKey] under the name scalac compiles a call to this member with, or null when that name is
 * the member's own name, that is when [Scala3DefDef.name] is a plain identifier.
 */
internal val Scala3DefDef.encodedJvmOverloadKey: NonEmptyString?
    get() = scalaJvmName(name).takeIf { it != name }?.let { it + erasedParameters }
