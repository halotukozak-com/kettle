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
 * `KmProperty.getterSignature`/`setterSignature`/`fieldSignature` -- do not ASM-scan for these; zero ASM
 * involvement in this file.
 */
fun KmFunction.jvmName(): String? = signature?.name

fun KmFunction.erasedDescriptor(): String? = signature?.descriptor

fun KmProperty.getterName(): String? = getterSignature?.name

fun KmProperty.setterName(): String? = setterSignature?.name

fun KmProperty.fieldName(): String? = fieldSignature?.name

fun KmProperty.fieldDescriptor(): String? = fieldSignature?.descriptor
