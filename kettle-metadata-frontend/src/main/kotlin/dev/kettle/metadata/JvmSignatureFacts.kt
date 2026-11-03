package dev.kettle.metadata

import dev.kettle.util.Name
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
fun KmFunction.jvmName(): Name? = signature?.name?.let { Name(it) }

fun KmFunction.erasedDescriptor(): Name? = signature?.descriptor?.let { Name(it) }

fun KmProperty.getterName(): Name? = getterSignature?.name?.let { Name(it) }

fun KmProperty.setterName(): Name? = setterSignature?.name?.let { Name(it) }

fun KmProperty.fieldName(): Name? = fieldSignature?.name?.let { Name(it) }

fun KmProperty.fieldDescriptor(): Name? = fieldSignature?.descriptor?.let { Name(it) }
