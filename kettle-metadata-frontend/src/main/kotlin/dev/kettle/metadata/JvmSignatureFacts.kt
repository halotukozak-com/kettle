package dev.kettle.metadata

import dev.kettle.util.NonEmptyString
import dev.kettle.util.toNonEmpty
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
fun KmFunction.jvmName(): NonEmptyString? = signature?.name?.toNonEmpty()

fun KmFunction.erasedDescriptor(): NonEmptyString? = signature?.descriptor?.toNonEmpty()

fun KmProperty.getterName(): NonEmptyString? = getterSignature?.name?.toNonEmpty()

fun KmProperty.setterName(): NonEmptyString? = setterSignature?.name?.toNonEmpty()

fun KmProperty.fieldName(): NonEmptyString? = fieldSignature?.name?.toNonEmpty()

fun KmProperty.fieldDescriptor(): NonEmptyString? = fieldSignature?.descriptor?.toNonEmpty()
