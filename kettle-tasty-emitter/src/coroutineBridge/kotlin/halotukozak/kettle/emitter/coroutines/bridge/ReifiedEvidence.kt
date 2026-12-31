package halotukozak.kettle.emitter.coroutines.bridge

import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmTypes

/** What a host receives for the reified type parameter [name]: a `ClassTag`, or a `KType` when [type] says so. */
internal class ReifiedEvidence(val name: String, val type: JvmInternalName) {
    val isKType: Boolean = type == JvmTypes.KTYPE

    init {
        if (!isKType &&
            type != JvmTypes.SCALA_CLASS_TAG
        ) {
            refuse("the evidence of $name is neither a ClassTag nor a KType")
        }
    }
}
