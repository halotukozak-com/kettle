@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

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
import halotukozak.kettle.model.scala3.kotlinSetterName
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.plus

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
    val pkg = checkNotNull(packageName) { "$dottedName has no package" }
    return if (isNullable) {
        Scala3TypeRef.TopLevel(pkg, simpleName, orNull = true)
    } else {
        Scala3TypeRef.TopLevel(pkg, simpleName, valueErasure = underlying.toScala3())
    }
}

/** [anyValReference] for a class derived as `AnyVal`, else [Scala3TypeMapping.tableStakesValueClassUnderlying]. */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeRef.erasedValueClassReference(): Scala3TypeRef? =
    if (isAnyValValueClass()) anyValReference() else Scala3TypeMapping.tableStakesValueClassUnderlying(this)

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
            properties.flatMap { it.toAnyValAccessors(fullName, param.name) }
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
private fun KTypeRef.isBridgedAnyValMemberType(): Boolean = isBridgedGenericValueClass || isBridgedNonGenericValueClass

context(mapper: KotlinToScala3Mapper)
private fun KTypeRef.isUnsupportedAnyValMemberType(): Boolean =
    isValueClass && !isAnyValValueClass() && !isBridgedAnyValMemberType() && !isErasedNullableValueClass() &&
        !isBoxedNullableValueClass() && !isDirectResult

/**
 * A nullable value class over a reference type: kotlinc passes the underlying value or null, so the position
 * keeps the erased underlying type, as it does in a member of any other class.
 */
context(mapper: KotlinToScala3Mapper)
private fun KTypeRef.isErasedNullableValueClass(): Boolean = isNullable && erasedValueClassReference() != null

/** A nullable non-generic value class over a primitive: kotlinc keeps it boxed, as in a member of any other class. */
private fun KTypeRef.isBoxedNullableValueClass(): Boolean = isNullable && !isResult && typeArguments.isEmpty()

context(mapper: KotlinToScala3Mapper)
private fun KFunctionDecl.unsupportedAnyValMemberReason(): String? {
    val types = listOfNotNull(returnType) + valueParameters.map { it.type }
    return when {
        isSuspend && types.any { it.isResult } ->
            "a suspend member holding a kotlin.Result, whose suspension marker the bridge would box"

        types.any { it.isResult && it.isNullable } ->
            "a nullable kotlin.Result, which kotlinc boxes under a mangled name"

        types.any { it.isUnsupportedAnyValMemberType() && !bridgesPosition(it, false) } ->
            "a member whose signature holds a value class not derived as a Scala AnyVal class"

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

/** The getter of a public property of the value class and, for a `var`, its setter, both as `def`s. */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.toAnyValAccessors(
    ownerFullName: NonEmptyString,
    underlying: NonEmptyString,
): List<Scala3DefDef> {
    val getter = toAnyValGetter(ownerFullName, underlying) ?: return []
    return if (isMutable) [getter, toAnyValSetter(getter.returnType)] else [getter]
}

context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.toAnyValSetter(valueType: Scala3TypeRef): Scala3DefDef {
    val bridged = type.isBridgedAnyValMemberType()
    return Scala3DefDef(
        name = name + "_=",
        params = [Scala3Param(NES("value"), valueType)],
        returnType = Scala3TypeRef.UNIT,
        hasParamClause = true,
        jvmOwnerIsStatic = false,
        hostSourceName = kotlinSetterName(name),
        directBridgeParamIndices = if (bridged) [0] else [],
        directBridgeUnderlying = if (bridged) {
            listOfNotNull(type.bridgedUnderlying?.let { 0 to it }).toMap()
        } else {
            emptyMap()
        },
    )
}

/**
 * A public property of the value class as a parameterless `def`: scalac does not forward a `val` of a value class,
 * but it does forward a `def`.
 */
context(mapper: KotlinToScala3Mapper)
private fun KPropertyDecl.toAnyValGetter(ownerFullName: NonEmptyString, underlying: NonEmptyString): Scala3DefDef? {
    if (visibility != KVisibility.PUBLIC || name == underlying) return null
    val bridged = type.isBridgedAnyValMemberType()
    val reason = when {
        type.isResult -> "a property of type kotlin.Result, whose getter name is mangled"
        type.isUnsupportedAnyValMemberType() -> "a property holding a value class not derived as a Scala AnyVal class"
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
        returnType = if (bridged) type.toScala3() else type.erasedValueClassReference() ?: type.toScala3(),
        hasParamClause = false,
        jvmOwnerIsStatic = false,
        hostSourceName = kotlinGetterName(name),
        directBridgeReturn = bridged,
        directBridgeUnderlying = if (bridged) {
            listOfNotNull(type.bridgedUnderlying?.let { Scala3DefDef.BRIDGE_RETURN to it }).toMap()
        } else {
            emptyMap()
        },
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
