@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.mapper.Scala3TypeMapping.toScala3
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KPropertyDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3AnyValClass
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.kotlinGetterName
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

/**
 * Refuses a function whose direct receiver, parameter or return type is a class derived as `AnyVal` in a shape that
 * is not supported yet: one that is not top-level, or is nullable, `suspend`, defaulted, `vararg`, contextual or
 * reified.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext, _: KSourceLocation)
internal fun KFunctionDecl.refuseUnsupportedAnyValPositions(fullName: NonEmptyString) {
    val direct = listOfNotNull(returnType, extensionReceiver?.type) + valueParameters.map { it.type } +
        contextParameters.map { it.type }
    val varargElements = valueParameters.mapNotNull { it.varargElementType }
    if ((direct + varargElements).none { it.isAnyValValueClass() }) return
    val shape = when {
        (direct + varargElements).any { it.isAnyValValueClass() && it.isNullable } -> "a nullable one"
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

/**
 * The class an `AnyVal` value class derives to: one constructor parameter, a private constructor and its public
 * members. scalac calls a member as `name$extension` on the companion, which the runtime backing forwards to kotlinc's
 * static `name-impl`.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapAnyValClassDef(pkg: NonEmptyString?): Scala3ClassDef {
    val param = primaryConstructorParams.single()
    val underlyingIsPrivate = properties.singleOrNull { it.name == param.name }?.visibility != KVisibility.PUBLIC
    val supported = functions
        .filter { it.visibility == KVisibility.PUBLIC && it.name.toString() !in ANY_MEMBERS }
        .filter { function -> function.supportedAsAnyValMember(fullName) }
    val methods = context(location) {
        copy(functions = supported).mapMemberFunctions(fullName, false) +
            properties.mapNotNull { it.toAnyValGetter(fullName, param.name) }
    }
    return Scala3ClassDef(
        packageName = pkg,
        simpleName = simpleName,
        kind = Scala3AnyValClass(underlyingIsPrivate),
        classParent = Scala3TypeRef.ANY_VAL,
        ctorParams = [Scala3Param(param.name, param.type.toScala3())],
        methods = methods.map { it.copy(valueClassMemberBridge = true) },
    )
}

/** `toString`, `hashCode` and `equals` need nothing: Scala boxes the value and kotlinc's own methods run. */
private val ANY_MEMBERS: Set<String> = setOf("toString", "hashCode", "equals")

context(mapper: KotlinToScala3Mapper)
private fun KTypeRef.isUnsupportedAnyValMemberType(): Boolean = isValueClass && (isNullable || !isAnyValValueClass())

context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.unsupportedAnyValMemberReason(): String? {
    val types = listOfNotNull(returnType) + valueParameters.map { it.type }
    return when {
        isSuspend -> "a suspend member"

        typeParameters.isNotEmpty() -> "a generic member"

        extensionReceiver != null -> "a member extension"

        contextParameters.isNotEmpty() -> "a member with a context parameter"

        valueParameters.any { it.isVararg } -> "a member with a vararg"

        types.any { it.isUnsupportedAnyValMemberType() } ->
            "a member whose signature holds a nullable value class or one not derived as a Scala AnyVal class"

        else -> null
    }
}

context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.supportedAsAnyValMember(ownerFullName: NonEmptyString): Boolean {
    val reason = unsupportedAnyValMemberReason() ?: return true
    context(location) {
        mapper.refuse(
            UnsupportedConstruct.VALUE_CLASS,
            "function",
            ownerFullName dot name,
            "is a member of a value class derived as a Scala AnyVal class in a shape that is not supported yet: $reason",
        )
    }
    return false
}

/**
 * A public, read-only property of the value class as a parameterless `def`: scalac does not forward a `val` of a
 * value class, but it does forward a `def`.
 */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.toAnyValGetter(ownerFullName: NonEmptyString, underlying: NonEmptyString): Scala3DefDef? {
    if (visibility != KVisibility.PUBLIC || name == underlying) return null
    val reason = when {
        isMutable -> "a mutable property, whose setter name is mangled"

        type.isNullable || type.isUnsupportedAnyValMemberType() ->
            "a nullable property or one holding a value class not derived as a Scala AnyVal class"

        else -> null
    }
    if (reason != null) {
        context(location) {
            mapper.refuse(
                UnsupportedConstruct.VALUE_CLASS,
                "property",
                ownerFullName dot name,
                "is a member of a value class derived as a Scala AnyVal class in a shape that is not supported yet: $reason",
            )
        }
        return null
    }
    return Scala3DefDef(
        name = name,
        returnType = if (type.isAnyValValueClass()) type.anyValReference() else type.toScala3(),
        hasParamClause = false,
        jvmOwnerIsStatic = false,
        hostSourceName = kotlinGetterName(name),
    )
}

context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.mentionsAnyVal(): Boolean =
    (listOfNotNull(returnType, extensionReceiver?.type) + valueParameters.map { it.type }).any {
        it.isAnyValValueClass()
    }

/**
 * True for an open, public member with a body whose signature holds a class derived as `AnyVal` in a shape the
 * runtime backing can bridge in both directions: Scala links the typed name and kotlinc compiled the mangled host,
 * so an override of either one has to reach the other. Every other value class position, a nullable one, a
 * `suspend` or `vararg` member and a default argument keep the member final or refused.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.dispatchesAnyValOverride(): Boolean = mentionsAnyVal() && isOpenPlainMember() &&
    (listOfNotNull(returnType) + valueParameters.map { it.type }).all { it.isOverridableAnyValPosition() }

private fun KFunctionDecl.isOpenPlainMember(): Boolean =
    !isAbstract && !isFinal && visibility == KVisibility.PUBLIC && !isSuspend && extensionReceiver == null &&
        contextParameters.isEmpty() && typeParameters.isEmpty() && valueParameters.none { it.isVararg || it.hasDefault }

/** A type that is no value class, or one derived as `AnyVal`, and not a `kotlin.Result`. */
context(mapper: KotlinToScala3Mapper)
private fun KTypeRef.isOverridableAnyValPosition(): Boolean =
    !isResult && (!isValueClass || (isAnyValValueClass() && !isNullable))

/**
 * An interface member with a body that takes or returns a value class derived as `AnyVal` is not derived yet: a
 * Scala implementor inherits it through a forwarder that would bypass a Kotlin override of the mangled method.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KFunctionDecl.refuseAnyValInterfaceDefault(ownerFullName: NonEmptyString): Boolean {
    if (isAbstract || !mentionsAnyVal() || dispatchesAnyValOverride()) return false
    context(location) {
        mapper.refuse(
            UnsupportedConstruct.VALUE_CLASS,
            "function",
            ownerFullName dot name,
            "is an interface member with a body that takes or returns a value class derived as a Scala AnyVal " +
                "class, which is not supported yet",
        )
    }
    return true
}
