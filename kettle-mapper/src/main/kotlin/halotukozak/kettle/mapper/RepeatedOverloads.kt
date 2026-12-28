package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3CurriedInline
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef

/*
 * A class body has no facade forwarder, so the `vararg` of a class member stays the host array. A member that no
 * subclass can override additionally gets a twin whose last parameter is repeated, so `f(x, 1, 2)`, `f(x)` and
 * `f(x, xs*)` compile; so does each overload that omits a default. The runtime backing adds the method that copies the `Seq` into the host array.
 */

/** Whether [this] is a member whose trailing `vararg` can also be taken as a repeated parameter. */
internal fun KFunctionDecl.hasRepeatedTwinIn(owner: KClassDecl, nested: Boolean): Boolean =
    owner.kind == KDeclKind.CLASS && !nested && !owner.isValueClass && isFinal && !isAbstract &&
        valueParameters.lastOrNull()?.isVararg == true

internal fun Scala3DefDef.markedForRepeatedTwin(): Scala3DefDef =
    if (synthesis is Scala3CurriedInline) this else copy(hasRepeatedTwin = true)

internal fun Scala3SourceUnit.withRepeatedOverloads(): Scala3SourceUnit = when (this) {
    is Scala3ClassUnit -> copy(classDef = classDef.withRepeatedOverloads())
    is Scala3ClassAndObjectUnit -> copy(classDef = classDef.withRepeatedOverloads())
    is Scala3ObjectUnit -> this
}

private fun Scala3ClassDef.withRepeatedOverloads(): Scala3ClassDef =
    copy(repeatedOverloads = methods.filter { it.hasRepeatedTwin }.mapNotNull { it.repeatedTwin() })

private fun Scala3DefDef.repeatedTwin(): Scala3DefDef? {
    val last = params.lastOrNull() ?: return null
    val element = last.type.typeArguments.singleOrNull()
    // An array of a type parameter would make `f(xs)` ambiguous between `Array[T]` and a repeated `T`.
    val repeatable = !last.isVararg && last.type.isScalaArray && element != null && element !is Scala3TypeRef.TypeParam
    return if (repeatable) {
        copy(
            params = params.dropLast(1) + last.copy(isVararg = true),
            hasRepeatedTwin = false,
            // `f(x, 1, 2)` would also fit the overload that omits a defaulted `Int`, so its repeated parameter goes in a list of its own.
            splitBefore = if (omitsParamThatFits(element)) [params.size - 1] else splitBefore,
        )
    } else {
        null
    }
}

private fun Scala3DefDef.omitsParamThatFits(element: Scala3TypeRef): Boolean =
    (synthesis as? Scala3DefaultForward)?.droppedParams?.any { it.type == element || it.type == Scala3TypeRef.ANY } ==
        true
