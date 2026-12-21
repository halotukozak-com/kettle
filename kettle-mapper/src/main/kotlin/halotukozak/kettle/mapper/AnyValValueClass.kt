@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3AnyValClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot

/*
 * A `@JvmInline value class` as a Scala `AnyVal` class, behind the `valueClassAnyVal` feature.
 *
 * Whether a class takes this representation is decided from facts a use site can read off a KTypeRef, so a
 * declaration, a signature in another module and a dependency's signature all agree: the class is non-generic and
 * top-level, in a package outside `kotlin`, has no supertype and wraps a primitive. Anything else keeps the abstract
 * class representation. A member or position that is not supported under this representation yet is refused with a
 * diagnostic, never emitted in a shape that links but misbehaves.
 */

private val KOTLIN_ANY: NonEmptyString = NES("kotlin.Any")

private val PRIMITIVE_UNDERLYING: Set<NonEmptyString> = setOf(
    "kotlin.Int",
    "kotlin.Long",
    "kotlin.Short",
    "kotlin.Byte",
    "kotlin.Boolean",
    "kotlin.Char",
    "kotlin.Float",
    "kotlin.Double",
).mapTo(mutableSetOf()) { NES(it) }

private fun NonEmptyString?.isUserPackage(): Boolean =
    this != null && toString() != "kotlin" && !toString().startsWith("kotlin.")

private fun KTypeRef?.isPrimitiveUnderlying(): Boolean =
    this != null && !isNullable && abbreviation == null && dottedName in PRIMITIVE_UNDERLYING

/** True when this reference names a value class that the feature derives as a Scala `AnyVal` class. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.isAnyValValueClass(): Boolean = mapper.features.valueClassAnyVal && isValueClass &&
    typeArguments.isEmpty() && !valueClassHasExtraSupertype && '.' !in simpleName && packageName.isUserPackage() &&
    valueClassUnderlying.isPrimitiveUnderlying()

/** True when this declaration is a top-level value class that the feature derives as a Scala `AnyVal` class. */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.isAnyValClass(): Boolean = mapper.features.valueClassAnyVal && isValueClass &&
    typeParameters.isEmpty() && superInterfaces.isEmpty() &&
    (superClass == null || superClass?.dottedName == KOTLIN_ANY) &&
    '.' !in simpleName && packageName.isUserPackage() &&
    primaryConstructorParams.singleOrNull()?.type.isPrimitiveUnderlying()

/**
 * The reference to a value class at a position where scalac erases it to its underlying type: it pickles as the
 * class and erases to the underlying primitive, like kotlinc's own signature does.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.anyValReference(): Scala3TypeRef {
    require(isAnyValValueClass()) { "$dottedName is not derived as a Scala AnyVal class" }
    val underlying = checkNotNull(valueClassUnderlying) { "$dottedName has no underlying type" }
    return Scala3TypeRef.TopLevel(
        checkNotNull(packageName) { "$dottedName has no package" },
        simpleName,
        valueErasure = underlying.toScala3(),
    )
}

/** [anyValReference] for a class derived as `AnyVal`, else [Scala3TypeMapping.tableStakesValueClassUnderlying]. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.erasedValueClassReference(): Scala3TypeRef? =
    if (isAnyValValueClass()) anyValReference() else Scala3TypeMapping.tableStakesValueClassUnderlying(this)

/** True when a def's receiver, a parameter or the return type is a class that erases as a Scala `AnyVal` class. */
internal fun Scala3DefDef.erasesAnyVal(): Boolean =
    (listOfNotNull(receiverParam) + params).any { it.type.erasesAnyVal() } || returnType.erasesAnyVal()

private fun Scala3TypeRef.erasesAnyVal(): Boolean = this is Scala3TypeRef.TopLevel && valueErasure != null

/**
 * Refuses a function whose direct receiver, parameter or return type is a class derived as `AnyVal` in a shape that
 * is not supported yet: one that is not top-level, or is nullable, `suspend`, defaulted, `vararg`, contextual or
 * reified.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
internal fun KFunctionDecl.refuseUnsupportedAnyValPositions(fullName: NonEmptyString, topLevel: Boolean) {
    val direct = listOfNotNull(returnType, extensionReceiver?.type) + valueParameters.map { it.type } +
        contextParameters.map { it.type }
    val varargElements = valueParameters.mapNotNull { it.varargElementType }
    if ((direct + varargElements).none { it.isAnyValValueClass() }) return
    val shape = when {
        !topLevel -> "a member of a class, object or interface"
        (direct + varargElements).any { it.isAnyValValueClass() && it.isNullable } -> "a nullable one"
        isSuspend -> "a suspend function"
        valueParameters.any { it.hasDefault } -> "a function with a default argument"
        varargElements.any { it.isAnyValValueClass() } -> "a vararg"
        contextParameters.any { it.type.isAnyValValueClass() } -> "a context parameter"
        typeParameters.any { it.isReified } -> "a reified function"
        else -> null
    }
    if (shape != null) {
        mapper.refuseAndAbort(
            UnsupportedConstruct.VALUE_CLASS,
            "function",
            fullName,
            "takes or returns a value class derived as a Scala AnyVal class in a position that is not supported yet: $shape",
        )
    }
}

/** The class an `AnyVal` value class derives to: one constructor parameter, no members, a private constructor. */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapAnyValClassDef(pkg: NonEmptyString?): Scala3ClassDef {
    val param = primaryConstructorParams.single()
    refuseMembers(param.name)
    val underlyingIsPrivate = properties.singleOrNull { it.name == param.name }?.visibility != KVisibility.PUBLIC
    return Scala3ClassDef(
        packageName = pkg,
        simpleName = simpleName,
        kind = Scala3AnyValClass(underlyingIsPrivate),
        classParent = Scala3TypeRef.ANY_VAL,
        ctorParams = [Scala3Param(param.name, param.type.toScala3())],
    )
}

private val ANY_MEMBERS: Set<String> = setOf("toString", "hashCode", "equals")

/**
 * A member of an `AnyVal` value class is not derived yet. `toString`, `hashCode` and `equals` need nothing: Scala
 * boxes the value and kotlinc's own methods run.
 */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.refuseMembers(underlying: NonEmptyString) {
    val reason = "a member of a value class derived as a Scala AnyVal class is not supported yet, so it is not derived"
    for (function in functions.filter { it.visibility == KVisibility.PUBLIC && it.name.toString() !in ANY_MEMBERS }) {
        context(function.location) {
            mapper.refuse(UnsupportedConstruct.VALUE_CLASS, "function", fullName dot function.name, reason)
        }
    }
    for (property in properties.filter { it.visibility == KVisibility.PUBLIC && it.name != underlying }) {
        context(property.location) {
            mapper.refuse(UnsupportedConstruct.VALUE_CLASS, "property", fullName dot property.name, reason)
        }
    }
}
