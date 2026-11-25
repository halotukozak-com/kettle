package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeParam
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NonEmptyString

/*
 * kotlinc erases `Array<T>` to `Object[]` for every type parameter, because a Kotlin array element is always a
 * reference. scalac erases `Array[T]` to plain `Object` when nothing but `Any` bounds `T`, since `T` could then be a
 * primitive. A member whose signature holds such an array would link against a descriptor the Kotlin class does not
 * have, so every array element that is an unbounded type parameter becomes `T & AnyRef`, which scalac erases to
 * `Object[]`. A parameter bounded by a class already erases to that class's array on both sides and stays as it is.
 */

internal fun Scala3SourceUnit.withReferenceArrayElements(): Scala3SourceUnit = when (this) {
    is Scala3ClassUnit -> copy(classDef = classDef.withReferenceArrayElements())

    is Scala3ObjectUnit -> copy(objectDef = objectDef.withReferenceArrayElements())

    is Scala3ClassAndObjectUnit -> copy(
        classDef = classDef.withReferenceArrayElements(),
        objectDef = objectDef.withReferenceArrayElements(),
    )
}

private fun Scala3ObjectDef.withReferenceArrayElements(): Scala3ObjectDef = copy(
    methods = methods.map { it.withReferenceArrayElements(emptySet()) },
    values = values.map { it.withReferenceArrayElements(emptySet()) },
    nestedClasses = nestedClasses.map { it.withReferenceArrayElements() },
    nestedObjects = nestedObjects.map { it.withReferenceArrayElements() },
)

private fun Scala3ClassDef.withReferenceArrayElements(): Scala3ClassDef {
    val unbounded = typeParams.unboundedNames(emptySet())
    val caseKind = kind as? Scala3CaseClass
    return copy(
        kind = caseKind?.let { Scala3CaseClass(it.caseAccessors.map { v -> v.withReferenceArrayElements(unbounded) }) }
            ?: kind,
        methods = methods.map { it.withReferenceArrayElements(unbounded) },
        values = values.map { it.withReferenceArrayElements(unbounded) },
        ctorParams = ctorParams.map { it.withReferenceArrayElements(unbounded) },
    )
}

private fun Scala3DefDef.withReferenceArrayElements(enclosing: Set<NonEmptyString>): Scala3DefDef {
    val unbounded = typeParams.unboundedNames(enclosing)
    return copy(
        returnType = returnType.withReferenceArrayElements(unbounded),
        receiverParam = receiverParam?.withReferenceArrayElements(unbounded),
        contextParams = contextParams.map { it.withReferenceArrayElements(unbounded) },
        params = params.map { it.withReferenceArrayElements(unbounded) },
    )
}

private fun Scala3ValDef.withReferenceArrayElements(unbounded: Set<NonEmptyString>): Scala3ValDef =
    copy(type = type.withReferenceArrayElements(unbounded))

// A vararg's own array pickles as a repeated parameter, which erases to a Seq, so only its element is rewritten.
private fun Scala3Param.withReferenceArrayElements(unbounded: Set<NonEmptyString>): Scala3Param = copy(
    type = if (isVararg) {
        type.withTypeArguments(type.typeArguments.map { it.withReferenceArrayElements(unbounded) })
    } else {
        type.withReferenceArrayElements(unbounded)
    },
)

/**
 * The names of the type parameters in scope that only `Any` bounds, directly or through another such parameter.
 * [declared] shadows a same-named [enclosing] parameter.
 */
private fun List<Scala3TypeParam>.unboundedNames(enclosing: Set<NonEmptyString>): Set<NonEmptyString> {
    val declared = map { it.name }.toSet()
    val unbounded = (enclosing - declared).toMutableSet()
    var changed = true
    while (changed) {
        changed = false
        for (param in this) {
            if (param.name !in unbounded && param.isUnboundedGiven(unbounded)) {
                unbounded += param.name
                changed = true
            }
        }
    }
    return unbounded
}

private fun Scala3TypeParam.isUnboundedGiven(unbounded: Set<NonEmptyString>): Boolean {
    if (additionalUpperBounds.isNotEmpty()) return false
    val bound = upperBound
    return bound == Scala3TypeRef.ANY || (bound is Scala3TypeRef.TypeParam && bound.simpleName in unbounded)
}

private fun Scala3TypeRef.withReferenceArrayElements(unbounded: Set<NonEmptyString>): Scala3TypeRef = when {
    this is Scala3TypeRef.UpperBoundedWildcard -> Scala3TypeRef.UpperBoundedWildcard(
        upperBound.withReferenceArrayElements(unbounded),
    )

    !isApplied -> this

    isScalaArray -> withTypeArguments([typeArguments.single().asReferenceArrayElement(unbounded)])

    else -> withTypeArguments(typeArguments.map { it.withReferenceArrayElements(unbounded) })
}

private fun Scala3TypeRef.asReferenceArrayElement(unbounded: Set<NonEmptyString>): Scala3TypeRef = when {
    this is Scala3TypeRef.TypeParam && simpleName in unbounded -> copy(andAnyRef = true)

    this is Scala3TypeRef.UpperBoundedWildcard -> Scala3TypeRef.UpperBoundedWildcard(
        upperBound.asReferenceArrayElement(unbounded),
    )

    else -> withReferenceArrayElements(unbounded)
}
