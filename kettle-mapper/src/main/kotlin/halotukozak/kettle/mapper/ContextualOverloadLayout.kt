package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.dot

/**
 * A contextual member without defaults that may replace one of a supertype has to keep the leading `using` clause
 * of the member it overrides, so it is treated as open. An override cannot declare defaults of its own.
 */
internal fun KFunctionDecl.openIfMayOverride(owner: KClassDecl): KFunctionDecl {
    val hasSupertypes = owner.superInterfaces.isNotEmpty() ||
        owner.superClass.let { it != null && it.dottedName != KOTLIN_ANY }
    return if (hasSupertypes && contextParameters.isNotEmpty() && valueParameters.none { it.hasDefault }) {
        copy(isFinal = false)
    } else {
        this
    }
}

private val KOTLIN_ANY: NonEmptyString = NES("kotlin.Any")

/**
 * Gives every same-named contextual overload of an owner one clause order, since Scala cannot resolve a pair that
 * mixes them. The `using` clause goes last on all of them when one needs that to omit a default and all of them can;
 * otherwise all keep it first and the default overloads are dropped with a diagnostic. The package facades of all
 * units count as one owner. Members inherited from a supertype are not seen.
 */
context(mapper: KotlinToScala3Mapper)
internal fun List<MappedUnit>.withUniformContextLayout(): List<MappedUnit> {
    val facadeLayouts = mapNotNull { it.unit.asFacadeUnit()?.objectDef }
        .groupBy { it.packageName }
        .mapValues { [packageName, facades] -> layoutOf(facades.flatMap { it.methods }, packageName) }

    return map { mapped ->
        val unit = when (val unit = mapped.unit) {
            is Scala3ObjectUnit -> if (unit.asFacadeUnit() != null) {
                val layout = facadeLayouts.getValue(unit.packageName)
                unit.copy(objectDef = unit.objectDef.copy(methods = layout.applyTo(unit.objectDef.methods)))
            } else {
                unit.copy(objectDef = unit.objectDef.withUniformContextLayout())
            }

            is Scala3ClassUnit -> unit.copy(classDef = unit.classDef.withUniformContextLayout())

            is Scala3ClassAndObjectUnit -> unit.copy(
                classDef = unit.classDef.withUniformContextLayout(),
                objectDef = unit.objectDef.withUniformContextLayout(),
            )
        }
        mapped.copy(unit = unit)
    }
}

context(mapper: KotlinToScala3Mapper)
private fun Scala3ClassDef.withUniformContextLayout(): Scala3ClassDef =
    copy(methods = layoutOf(methods, packageName dot simpleName).applyTo(methods))

context(mapper: KotlinToScala3Mapper)
private fun Scala3ObjectDef.withUniformContextLayout(): Scala3ObjectDef = copy(
    methods = layoutOf(methods, packageName dot simpleName).applyTo(methods),
    nestedClasses = nestedClasses.map { it.withUniformContextLayout() },
    nestedObjects = nestedObjects.map { it.withUniformContextLayout() },
)

/** The names whose contextual overloads move the `using` clause last, and those that must all keep it first. */
private class ContextLayout(private val trailing: Set<NonEmptyString>, private val leading: Set<NonEmptyString>) {
    fun applyTo(methods: List<Scala3DefDef>): List<Scala3DefDef> = methods.mapNotNull { def ->
        when {
            def.contextParams.isEmpty() || def.name in trailing -> def
            def.name in leading && def.synthesis != null -> null
            def.usingLast -> def.copy(usingLast = false)
            else -> def
        }
    }
}

context(mapper: KotlinToScala3Mapper)
private fun layoutOf(methods: List<Scala3DefDef>, ownerFullName: NonEmptyString?): ContextLayout {
    val trailing = mutableSetOf<NonEmptyString>()
    val leading = mutableSetOf<NonEmptyString>()
    val contextual = methods.filter { it.contextParams.isNotEmpty() }
    val omitting = contextual.filter { it.usingLast && it.synthesis is Scala3DefaultForward }
    // The alias under the real JVM name of a renamed function follows the function it names.
    val needTrailing = omitting.flatMapTo(mutableSetOf()) { listOfNotNull(it.name, it.jvmMethodName) }
    for ([name, overloads] in contextual.groupBy { it.name }) {
        if (name !in needTrailing) {
            if (overloads.keepsReceiverFirst()) trailing += name
            continue
        }
        val staysFirst = overloads.firstOrNull { !it.usingLast }
        val declaredTwice = overloads.groupBy { it.scalaOrderKey }.values.firstOrNull { it.size > 1 }
        if (staysFirst == null && declaredTwice == null) {
            trailing += name
        } else {
            leading += name
            mapper.refuseMixedContextLayout(ownerFullName?.let { it dot name } ?: name, staysFirst)
        }
    }
    return ContextLayout(trailing, leading)
}

/**
 * Scala puts a leading `using` clause before the extension receiver, which hides `recv.f[T](x)` from a caller and
 * leaves a `reified` type argument no way in. When every overload of the name can take the clause last and one is an
 * extension, they all do, so the receiver call form works.
 */
private fun List<Scala3DefDef>.keepsReceiverFirst(): Boolean = any { it.receiverParam != null } && all { it.usingLast }

private fun KotlinToScala3Mapper.refuseMixedContextLayout(fullName: NonEmptyString, staysFirst: Scala3DefDef?) {
    val cause = if (staysFirst == null) {
        "two overloads of the same name would declare one signature with the `using` clause last"
    } else {
        val types = staysFirst.params.joinToString(", ") { it.type.simpleName.toString() }
        "another overload of the same name, taking ($types), keeps its `using` clause first because it is open, " +
            "abstract, an extension member or may override an inherited member"
    }
    context(KSourceLocation.UNKNOWN) {
        refuse(
            UnsupportedConstruct.DEFAULT_ARGUMENT,
            "function",
            fullName,
            "it has a context parameter and $cause, so its defaulted parameters must be supplied explicitly and " +
                "the context is passed first, as in `f(using c)(x)`",
        )
    }
}
