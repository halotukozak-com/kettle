package dev.kettle.metadata

import kotlin.metadata.KmFunction
import kotlin.metadata.KmProperty
import kotlin.metadata.jvm.fieldSignature
import kotlin.metadata.jvm.getterSignature
import kotlin.metadata.jvm.setterSignature
import kotlin.metadata.jvm.signature

/**
 * The erased descriptor, the real JVM method name (including a `@JvmName` rename or a value-class mangle)
 * and the real accessor/field names come off `KmFunction.signature` /
 * `KmProperty.getterSignature`/`setterSignature`/`fieldSignature` — do not ASM-scan for these; zero ASM
 * involvement in this file.
 */
object JvmSignatureFacts {
    fun jvmName(fn: KmFunction): String? = fn.signature?.name

    fun erasedDescriptor(fn: KmFunction): String? = fn.signature?.descriptor

    fun getterName(p: KmProperty): String? = p.getterSignature?.name

    fun setterName(p: KmProperty): String? = p.setterSignature?.name

    fun fieldName(p: KmProperty): String? = p.fieldSignature?.name

    fun fieldDescriptor(p: KmProperty): String? = p.fieldSignature?.descriptor
}
