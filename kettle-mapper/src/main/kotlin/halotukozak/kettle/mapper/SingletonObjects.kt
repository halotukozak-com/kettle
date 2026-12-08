package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

// A Kotlin object is described as its own real class plus a stable value holding that class's INSTANCE, so there
// is only ever one instance. Declarations nested in the object stay members of a module class with no module value
// (`X$`, the owner every reference to them already names, with kotlinc's `X$Nested` JVM names), and the object's
// class re-exposes them as type members and values, which is what a Scala `X.Nested` selects.
private val Scala3ObjectDef.isSingleton: Boolean get() = isKotlinObject && !isPrivate

private val Scala3ObjectDef.hostsDeclarations: Boolean
    get() = nestedClasses.isNotEmpty() || nestedObjects.isNotEmpty() || typeAliases.isNotEmpty()

private class Singleton(val classDef: Scala3ClassDef, val namespace: Scala3ObjectDef?)

private fun singletonValue(ref: Scala3TypeRef, name: NonEmptyString) = Scala3ValDef(
    name,
    ref,
    jvmOwnerInternalName = JvmErasure.internalNameOf(ref),
    jvmGetterName = null,
    jvmFieldName = NES("INSTANCE"),
    isSingletonCase = true,
)

private fun Scala3ObjectDef.asSingleton(selfRef: Scala3TypeRef, owner: Scala3TypeRef?): Singleton {
    // A `@JvmStatic` member leaves no room for an instance method of the same signature on the real class.
    val members = methods.map {
        if (it.jvmOwnerIsStatic && it.synthesis == null && it.targetName == null) {
            it.copy(targetName = NES("${it.name}\$static"))
        } else {
            it
        }
    }
    val namespace = if (hostsDeclarations) {
        copy(
            classParent = Scala3TypeRef.OBJECT,
            traitParents = [],
            methods = [],
            values = [],
            isNamespace = true,
        ).hostSingletons(selfRef)
    } else {
        null
    }
    val taken = (members.map { it.name } + values.map { it.name }).toSet()
    val nestedTypes = namespace?.let { hosted -> hosted.nestedClasses.filterNot { it.isPrivate } }.orEmpty()
    // Types and terms are separate namespaces: a member function named like a nested class does not hide its type.
    val aliases = nestedTypes.map { nested ->
        val parameters = nested.typeParams.map { it.name }
        Scala3TypeAlias(
            name = nested.simpleName,
            target = Scala3TypeRef(
                null,
                nested.simpleName,
                typeArguments = parameters.map { Scala3TypeRef.typeParam(it) },
                owner = selfRef,
            ),
            typeParams = parameters.map { it.toString() },
        )
    }
    // The terms a Scala `X.name` selects: a nested object's own value, or a nested class's companion module.
    val singletonNames = namespace?.values.orEmpty().filter { it.isSingletonCase }.map { it.name }.toSet()
    val objectTerms = namespace?.values.orEmpty().filter { it.isSingletonCase }.map {
        it.copy(type = Scala3TypeRef.ModuleSingleton(it.type), isSingletonCase = false)
    }
    val moduleTerms = namespace
        ?.nestedObjects
        .orEmpty()
        .filterNot { it.isPrivate || it.isNamespace || it.simpleName in singletonNames }
        .map {
            val ref = Scala3TypeRef(null, it.simpleName, owner = selfRef)
            Scala3ValDef(
                it.simpleName,
                Scala3TypeRef.ModuleSingleton(ref, isScalaModule = true),
                jvmOwnerInternalName = JvmInternalName("${JvmErasure.internalNameOf(ref)}$"),
                jvmGetterName = null,
                jvmFieldName = NES("MODULE$"),
                isSingletonCase = false,
            )
        }
    val exposed = (objectTerms + moduleTerms).filterNot { it.name in taken }
    val classDef = Scala3ClassDef(
        packageName = packageName,
        simpleName = simpleName,
        classParent = classParent,
        traitParents = traitParents,
        methods = members,
        values = values + exposed,
        isAbstract = true,
        owner = owner,
        typeAliases = aliases,
        singleton = copy(
            methods = members,
            values = values + exposed,
            nestedClasses = [],
            nestedObjects = [],
            typeAliases = [],
        ),
    )
    return Singleton(classDef, namespace)
}

private fun namespaceHandle(ref: Scala3TypeRef, name: NonEmptyString) = Scala3ValDef(
    NES("$name\$ns"),
    Scala3TypeRef.ModuleSingleton(ref, isScalaModule = true),
    jvmOwnerInternalName = JvmInternalName("${JvmErasure.internalNameOf(ref)}$"),
    jvmGetterName = null,
    jvmFieldName = NES("MODULE$"),
    isNamespaceHandle = true,
)

/** Replaces every Kotlin object nested in this module class, at any depth, by its class, namespace and value. */
private fun Scala3ObjectDef.hostSingletons(selfRef: Scala3TypeRef): Scala3ObjectDef {
    val classNames = nestedClasses.map { it.simpleName }.toSet()
    val (objects, others) = nestedObjects.partition { it.simpleName !in classNames && it.isSingleton }
    val hosted = objects.map {
        val ref = Scala3TypeRef(null, it.simpleName, owner = selfRef)
        it.asSingleton(ref, selfRef)
    }
    val rewritten = others.map { it.hostSingletons(Scala3TypeRef(null, it.simpleName, owner = selfRef)) }
    return copy(
        nestedClasses = nestedClasses + hosted.map { it.classDef },
        nestedObjects = rewritten + hosted.mapNotNull { it.namespace },
        values = values + objects.map {
            singletonValue(Scala3TypeRef(null, it.simpleName, owner = selfRef), it.simpleName)
        } + hosted.mapNotNull { it.namespace }.map {
            namespaceHandle(Scala3TypeRef(null, it.simpleName, owner = selfRef), it.simpleName)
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
            if (!obj.isSingleton) {
                [copy(unit = unit.copy(objectDef = obj.hostSingletons(ref)))]
            } else {
                val singleton = obj.asSingleton(ref, owner = null)
                val classUnit = singleton.namespace
                    ?.let { Scala3ClassAndObjectUnit(unit.packageName, unit.rootName, singleton.classDef, it) }
                    ?: Scala3ClassUnit(unit.packageName, unit.rootName, singleton.classDef)
                val holderName = NES("${obj.simpleName}\$object\$package")
                val holder = Scala3ObjectDef(
                    packageName = unit.packageName,
                    simpleName = holderName,
                    isSynthetic = true,
                    values = listOfNotNull(
                        singletonValue(ref, obj.simpleName),
                        singleton.namespace?.let { namespaceHandle(ref, obj.simpleName) },
                    ),
                )
                [
                    MappedUnit(classUnit, kettleMustCreateRootClassFile = false),
                    MappedUnit(
                        Scala3ObjectUnit(unit.packageName, holderName, holder),
                        kettleMustCreateRootClassFile = true,
                    ),
                ]
            }
        }
    }
}
