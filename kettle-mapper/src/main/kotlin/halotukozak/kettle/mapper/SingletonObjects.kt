package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.NES

// A Kotlin object is described as its own real class plus a stable value holding that class's INSTANCE, so there
// is only ever one instance. An object that hosts nested declarations keeps the module shape.
private val Scala3ObjectDef.isSingletonCandidate: Boolean
    get() = isKotlinObject && !isPrivate && nestedClasses.isEmpty() && nestedObjects.isEmpty() &&
        enumCases.isEmpty() && typeAliases.isEmpty()

private fun Scala3ObjectDef.asClass(owner: Scala3TypeRef?): Scala3ClassDef = Scala3ClassDef(
    packageName = packageName,
    simpleName = simpleName,
    classParent = classParent,
    traitParents = traitParents,
    // A `@JvmStatic` member leaves no room for an instance method of the same signature on the real class.
    methods = methods.map {
        if (it.jvmOwnerIsStatic && it.synthesis == null && it.targetName == null) {
            it.copy(targetName = NES("${it.name}\$static"))
        } else {
            it
        }
    },
    values = values,
    isAbstract = true,
    owner = owner,
    singleton = this,
).let { cls -> cls.copy(singleton = copy(methods = cls.methods)) }

private fun singletonValue(ref: Scala3TypeRef, name: halotukozak.kettle.util.NonEmptyString) = Scala3ValDef(
    name,
    ref,
    jvmOwnerInternalName = JvmErasure.internalNameOf(ref),
    jvmGetterName = null,
    jvmFieldName = NES("INSTANCE"),
    isSingletonCase = true,
)

private fun Scala3ObjectDef.hostSingletons(selfRef: Scala3TypeRef): Scala3ObjectDef {
    val classNames = nestedClasses.map { it.simpleName }.toSet()
    val (singletons, others) = nestedObjects.partition { it.simpleName !in classNames && it.isSingletonCandidate }
    val rewritten = others.map { it.hostSingletons(Scala3TypeRef(null, it.simpleName, owner = selfRef)) }
    return copy(
        nestedClasses = nestedClasses + singletons.map { it.asClass(selfRef) },
        nestedObjects = rewritten,
        values = values + singletons.map {
            singletonValue(Scala3TypeRef(null, it.simpleName, owner = selfRef), it.simpleName)
        },
    )
}

internal fun MappedUnit.withSingletonObjects(): List<MappedUnit> {
    val unit = unit
    return when (unit) {
        is Scala3ClassUnit -> [this]

        is Scala3ClassAndObjectUnit -> {
            val ref = Scala3TypeRef.inPackage(unit.packageName, unit.rootName)
            [copy(unit = unit.copy(objectDef = unit.objectDef.hostSingletons(ref)))]
        }

        is Scala3ObjectUnit -> {
            val obj = unit.objectDef
            val ref = Scala3TypeRef.inPackage(unit.packageName, unit.rootName)
            if (!obj.isSingletonCandidate) {
                [copy(unit = unit.copy(objectDef = obj.hostSingletons(ref)))]
            } else {
                val holderName = NES("${obj.simpleName}\$object\$package")
                val holder = Scala3ObjectDef(
                    packageName = unit.packageName,
                    simpleName = holderName,
                    isSynthetic = true,
                    values = [singletonValue(ref, obj.simpleName)],
                )
                [
                    MappedUnit(
                        Scala3ClassUnit(unit.packageName, unit.rootName, obj.asClass(null)),
                        kettleMustCreateRootClassFile = false,
                    ),
                    MappedUnit(
                        Scala3ObjectUnit(unit.packageName, holderName, holder),
                        kettleMustCreateRootClassFile = true,
                    ),
                ]
            }
        }
    }
}
