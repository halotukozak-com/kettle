package halotukozak.kettle.metadata

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toDescriptor
import halotukozak.kettle.util.toNonEmpty
import kotlin.metadata.KmConstructor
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
internal val KmFunction.jvmName: NonEmptyString?
    get() = signature?.name?.toNonEmpty()

internal val KmFunction.erasedDescriptor: Descriptor?
    get() = signature?.descriptor?.toDescriptor()

/** The `name + descriptor` of the JVM method this function compiles to, the key [AsmClassFacts.hiddenMethodsOf] lists. */
internal val KmFunction.jvmMethodKey: String?
    get() = signature?.let { it.name + it.descriptor }

internal val KmConstructor.jvmMethodKey: String?
    get() = signature?.let { it.name + it.descriptor }

internal val KmProperty.getterName: NonEmptyString?
    get() = getterSignature?.name?.toNonEmpty()

internal val KmProperty.setterName: NonEmptyString?
    get() = setterSignature?.name?.toNonEmpty()

internal val KmProperty.fieldName: NonEmptyString?
    get() = fieldSignature?.name?.toNonEmpty()

internal val KmProperty.fieldDescriptor: Descriptor?
    get() = fieldSignature?.descriptor?.toDescriptor()
