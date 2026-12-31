package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes

/**
 * What a host receives for the reified type parameter [name]: a `ClassTag`, a `KType` when [type] says so, or, for a
 * type a class the host instantiates captures in its generic superclass, the object of that superclass itself.
 */
internal class ReifiedEvidence(val name: String, val type: JvmInternalName) {
    val isKType: Boolean = type == JvmTypes.KTYPE
    val isClassTag: Boolean = type == JvmTypes.SCALA_CLASS_TAG
}
