@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.JvmDescriptors
import halotukozak.kettle.emitter.classfile.isNestedArrayDescriptor
import halotukozak.kettle.emitter.classfile.isObjectArrayDescriptor
import halotukozak.kettle.emitter.classfile.isPrimitiveArrayDescriptor
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.catchToNull
import halotukozak.kettle.util.removePrefix
import halotukozak.kettle.util.removeSuffix
import halotukozak.kettle.util.substringAfterLast

/**
 * The one place BOTH the pickler and the runtime-backing forwarder consult to decide which same-named
 * vararg overloads on a facade need a distinct real JVM name. A pure function of a
 * [halotukozak.kettle.model.scala3.Scala3ObjectDef]'s own methods, computed from real JVM descriptors, so both
 * consumers always agree with no threading and no ordering requirement between them.
 */
internal object VarargOverloadDisambiguation {
    private data class DescribedDef(val def: Scala3DefDef, val descriptors: ForwarderDescriptors)

    /** The facade's own scalac-erased descriptor (Seq-shaped when `def`'s last parameter is a vararg)
     *  alongside the real kotlinc host's descriptor (array-shaped for that same vararg) -- the two also
     *  diverge on a `Nothing` component (facade keeps `scala.runtime.Nothing$`, host erases to
     *  `java.lang.Void`), and are identical for every other ordinary, non-vararg, Nothing-free def. */
    data class ForwarderDescriptors(
        val facade: Descriptor,
        val host: Descriptor,
        /** The element's internal name for a reference array, or the whole array descriptor (`[B`, `[[I`,
         *  `[[Ljava/lang/String;`) when the elements are primitives or arrays; null when the last parameter
         *  is not a repeated one. */
        val varargElementInternalName: JvmInternalName?,
    )

    /**
     * Computes [def]'s own facade descriptor and its real host descriptor. The non-vararg components
     * diverge ONLY on `scala.Nothing`: the FACADE keeps scalac's own `Lscala/runtime/Nothing$;` (what a
     * Scala call site links against), while the REAL kotlinc host erases it to `Ljava/lang/Void;` (computed
     * in [JvmDescriptors]' own host-erasure mode) -- see [JvmDescriptors.descriptorOf]'s own KDoc. They
     * ALSO diverge when [def]'s last parameter is a vararg -- dotc's own measured erasure of a
     * `scala.<repeated>[T]` parameter is [Scala3TypeRef.SCALA_IMMUTABLE_SEQ], never a raw array, so the
     * FACADE must declare the Seq shape while the REAL kotlinc host keeps its array shape; the vararg's own
     * array descriptor and element name stay scalac-mode (Kotlin forbids `Array<Nothing>`, so no Nothing
     * vararg element can ever reach this branch). Returns null when the vararg's own array descriptor is
     * neither a reference array (`^\[L.+;$`, rebuilt with `ANEWARRAY`), a one-dimensional primitive
     * array (`[B`, rebuilt with `NEWARRAY`) nor an array of arrays (`[[I`, rebuilt with `ANEWARRAY [I`) --
     * no forwarder can be emitted for it at all. `typeParamBounds` is computed internally, so no caller has to supply it.
     *
     * A type parameter carrying a [halotukozak.kettle.model.scala3.Scala3TypeParam.scalaErasure] erases to it in the
     * FACADE descriptor and to its first bound in the HOST descriptor.
     *
     * [Scala3DefDef.suspendClause]: the return component is hardcoded [Scala3TypeRef.OBJECT], never derived
     * from [Scala3DefDef.returnType]'s own erasure rule (real dotc's own `T | CoroutineSuspended` erasure is
     * unconditionally `Object` for every `T`, matching the real compiled Kotlin ABI), and
     * [Scala3DefDef.suspendClause]'s own param type is
     * appended AFTER `own` (and after the vararg-Seq substitution, if any) for BOTH `facade` and `host` --
     * no divergence between them for the trailing/return components beyond the Nothing/Void and
     * vararg Seq/Array splits above.
     */
    fun descriptorsOf(def: Scala3DefDef): ForwarderDescriptors? {
        val typeParamBounds = def.typeParams.associate { it.name to it.upperBound }
        val facadeBounds = def.typeParams.associate { it.name to (it.scalaErasure ?: it.upperBound) }
        val leading = def.contextParams.map { it.type } + listOfNotNull(def.receiverParam?.type)
        val own = def.params.map { it.type }
        val trailing = listOfNotNull(def.suspendClause?.param?.type)
        val tags = def.reifiedTagParams.map { it.type }
        val effectiveReturn = if (def.suspendClause != null) Scala3TypeRef.OBJECT else def.returnType
        val host = JvmDescriptors.methodDescriptor(
            leading + own + trailing,
            effectiveReturn,
            typeParamBounds,
            kotlincHost = true,
        )
        val facadeOwn = JvmDescriptors.methodDescriptor(
            leading + own + trailing + tags,
            effectiveReturn,
            facadeBounds,
            moduleSingletons = true,
            unitAsBoxed = true,
        )
        val varargIndex = def.params.indexOfFirst { it.isVararg }
        if (varargIndex < 0) return ForwarderDescriptors(facadeOwn, host, null)
        val varargParam = def.params[varargIndex]

        val arrayDescriptor = JvmDescriptors.descriptorOf(varargParam.type, typeParamBounds)
        return ifOrNull(
            arrayDescriptor.isObjectArrayDescriptor ||
                arrayDescriptor.isPrimitiveArrayDescriptor ||
                arrayDescriptor.isNestedArrayDescriptor,
        ) {
            val facade = JvmDescriptors.methodDescriptor(
                leading +
                    own.mapIndexed { i, type -> if (i == varargIndex) Scala3TypeRef.SCALA_IMMUTABLE_SEQ else type } +
                    trailing + tags,
                effectiveReturn,
                facadeBounds,
                moduleSingletons = true,
                unitAsBoxed = true,
            )
            val element = if (arrayDescriptor.isObjectArrayDescriptor) {
                arrayDescriptor.removePrefix("[L").removeSuffix(";")
            } else {
                arrayDescriptor
            }
            ForwarderDescriptors(facade, host, JvmInternalName(element.toString()))
        }
    }

    /** A key stable across two structurally identical [def]s, and distinct for two overloads that differ
     *  only in their vararg element type or in the Kotlin facade that declares them -- name, real host
     *  descriptor and JVM owner capture that. */
    fun keyOf(def: Scala3DefDef): String {
        val host = descriptorsOf(def)?.host ?: ""
        return "${def.name}|$host|${def.jvmOwnerInternalName ?: ""}"
    }

    /**
     * The collision decision: [methods] whose real facade descriptors collide (same name, same Seq-shaped
     * facade descriptor, at least one of them a vararg) each need a distinct real JVM name so both can keep
     * `T*` call-site syntax. Declines (returns no entry for that group) when the proposed names would
     * themselves collide -- with each other, or with any other method already named that -- leaving the
     * array-revert fallback to handle it. Independent of input order: no positional information
     * (declaration index) ever enters the decision or the generated name.
     */
    fun targetNames(methods: List<Scala3DefDef>): Map<String, String> {
        // A method whose own type is not descriptor-representable (e.g. an unrepresentable context
        // parameter) must drop out of collision consideration exactly the way every OTHER descriptorsOf
        // consumer already tolerates it (RuntimeBackingSpec's own per-forwarder runCatching contract) --
        // never propagate the exception into a caller that computes this for a WHOLE object's members.
        val withDescriptors = methods.mapNotNull { def ->
            catchToNull { descriptorsOf(def) }?.let { DescribedDef(def, it) }
        }
        val existingNames = methods.map { it.name.toString() }.toSet()
        val sameFacadeSignature = withDescriptors
            .groupBy { [def, d] -> def.name to d.facade }
            .values
            .filter { it.size > 1 }
        return buildMap {
            for (group in sameFacadeSignature) {
                putAll(
                    if (group.any { it.descriptors.varargElementInternalName != null }) {
                        varargNames(group, existingNames)
                    } else {
                        ownerNames(group, existingNames)
                    },
                )
            }
        }
    }

    private fun varargNames(group: List<DescribedDef>, existingNames: Set<String>,): Map<String, String> {
        val varargs = group.mapNotNull { [def, d] -> d.varargElementInternalName?.let { def to it } }
        val proposed = varargs.associate { [def, elementName] ->
            keyOf(def) to $$"$${def.name}$vararg$$${simpleElementName(elementName)}"
        }
        val values = proposed.values.toList()
        val safe = values.size == values.toSet().size &&
            values.none { it in existingNames } &&
            proposed.size == varargs.size
        return if (safe) proposed else emptyMap()
    }

    /**
     * Gives every def of [group] but the one with the smallest owner the name `<name>$<owner simple name>`,
     * so a same-named overload merged in from another Kotlin facade keeps a distinct real JVM name while
     * its forwarder still targets that facade's own method. Declines when an owner is unknown or repeats,
     * or when a proposed name is already taken.
     */
    private fun ownerNames(group: List<DescribedDef>, existingNames: Set<String>,): Map<String, String> {
        val owners = group.map { [def, _] -> def.jvmOwnerInternalName }
        val known = owners.filterNotNull()
        if (known.size != owners.size || known.toSet().size != known.size) return emptyMap()
        val renamed = group.sortedBy { [def, _] -> def.jvmOwnerInternalName.toString() }.drop(1)
        val proposed = renamed.associate { [def, _] ->
            keyOf(def) to $$"$${def.name}$$${def.jvmOwnerInternalName.toString().substringAfterLast('/')}"
        }
        val safe = proposed.values.toSet().size == proposed.size && proposed.values.none { it in existingNames }
        return if (safe) proposed else emptyMap()
    }

    private val PRIMITIVE_ELEMENT_NAMES = mapOf(
        'Z' to "Boolean",
        'B' to "Byte",
        'C' to "Char",
        'S' to "Short",
        'I' to "Int",
        'J' to "Long",
        'F' to "Float",
        'D' to "Double",
    )

    /** `java/lang/String` -> `String`, `[I` -> `Int`, `[[I` -> `IntArray`, `[[Ljava/lang/String;` -> `StringArray`. */
    private fun simpleElementName(internalName: JvmInternalName): String {
        val name = internalName.toString()
        if (!name.startsWith('[')) return simpleClassName(name)
        val base = name.trimStart('[')
        val baseName = if (base.length == 1) {
            PRIMITIVE_ELEMENT_NAMES.getValue(base[0])
        } else {
            simpleClassName(base.removePrefix("L").removeSuffix(";"))
        }
        return baseName + "Array".repeat(name.length - base.length - 1)
    }

    private fun simpleClassName(internalName: String): String =
        internalName.substringAfterLast('/').substringAfterLast('$')
}
