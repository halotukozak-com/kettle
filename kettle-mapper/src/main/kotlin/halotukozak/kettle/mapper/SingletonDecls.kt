package halotukozak.kettle.mapper

import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3ConstructorApply
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3KotlinCompanion
import halotukozak.kettle.model.scala3.Scala3KotlinObject
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.model.scala3.isConstructor
import halotukozak.kettle.model.scala3.namespaceHandleName
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * A Kotlin object as Scala sees it. [classDef] is its real class. [namespace] is a module class without a module
 * value that owns the declarations nested in the object, under the `X$Nested` JVM names kotlinc gave them. [values]
 * go into the scope that declares the object: its one instance, and the handle to [namespace].
 */
internal class SingletonDecls(
    val classDef: Scala3ClassDef,
    val namespace: Scala3ObjectDef?,
    val values: List<Scala3ValDef>,
)

/**
 * [members] holds the object's own parents, methods and properties, and [namespace] its nested declarations. The
 * class re-exposes those as type members and values, which is what a Scala `X.Nested` selects.
 */
internal fun singletonDecls(
    members: Scala3ObjectDef,
    namespace: Scala3ObjectDef?,
    selfRef: Scala3TypeRef,
    owner: Scala3TypeRef?,
): SingletonDecls {
    // A `@JvmStatic` member, and each reduced-arity overload `@JvmOverloads` gave it, leaves no room for an instance
    // method of the same signature on the real class.
    val methods = members.methods.map {
        val renamable = it.synthesis == null || it.synthesis is Scala3DefaultForward
        if (it.jvmOwnerIsStatic && renamable && it.targetName == null) {
            it.copy(targetName = NES("${it.name}\$static"))
        } else {
            it
        }
    }
    val classDef = Scala3ClassDef(
        packageName = members.packageName,
        simpleName = members.simpleName,
        kind = Scala3KotlinObject,
        classParent = members.classParent,
        traitParents = members.traitParents,
        methods = methods,
        values = members.values + namespace?.exposedTerms(selfRef, methods, members.values).orEmpty(),
        isAbstract = true,
        owner = owner,
        typeAliases = namespace?.typeAliasesFor(selfRef).orEmpty(),
    )
    val values = listOfNotNull(
        instanceValue(selfRef, members.simpleName),
        namespace?.let { namespaceHandle(selfRef, members.simpleName) },
    )
    return SingletonDecls(classDef, namespace, values)
}

/** The class unit of a top-level object, and the synthetic package object that declares its instance value. */
internal fun SingletonDecls.topLevelUnits(): List<MappedUnit> {
    val pkg = classDef.packageName
    val name = classDef.simpleName
    val classUnit = namespace
        ?.let { Scala3ClassAndObjectUnit(pkg, name, classDef, it) }
        ?: Scala3ClassUnit(pkg, name, classDef)
    val holderName = NES("$name\$object\$package")
    val holder = Scala3ObjectDef(packageName = pkg, simpleName = holderName, isSynthetic = true, values = values)
    return [
        MappedUnit(classUnit, kettleMustCreateRootClassFile = false),
        MappedUnit(Scala3ObjectUnit(pkg, holderName, holder), kettleMustCreateRootClassFile = true),
    ]
}

private fun instanceValue(ref: Scala3TypeRef, name: NonEmptyString) = Scala3ValDef(
    name,
    ref,
    jvmOwnerInternalName = JvmErasure.internalNameOf(ref),
    jvmGetterName = null,
    jvmFieldName = NES("INSTANCE"),
    role = Scala3ValRole.OBJECT_INSTANCE,
)

private fun namespaceHandle(ref: Scala3TypeRef, name: NonEmptyString) =
    moduleValue(namespaceHandleName(name), ref, Scala3ValRole.NAMESPACE_HANDLE)

internal fun moduleValue(
    name: NonEmptyString,
    ref: Scala3TypeRef,
    role: Scala3ValRole = Scala3ValRole.MEMBER,
) = Scala3ValDef(
    name,
    Scala3TypeRef.ModuleSingleton(ref, isScalaModule = true),
    jvmOwnerInternalName = JvmInternalName("${JvmErasure.internalNameOf(ref)}$"),
    jvmGetterName = null,
    jvmFieldName = NES("MODULE$"),
    role = role,
)

private fun Scala3ObjectDef.typeAliasesFor(selfRef: Scala3TypeRef): List<Scala3TypeAlias> =
    nestedClasses.filterNot { it.isPrivate }.map { nested ->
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

/**
 * The terms a Scala `X.name` selects: a nested object's instance, or a nested class's companion module. A member of
 * the object with the same name wins. Types and terms are separate namespaces, so the type alias stays.
 */
private fun Scala3ObjectDef.exposedTerms(
    selfRef: Scala3TypeRef,
    methods: List<Scala3DefDef>,
    members: List<Scala3ValDef>,
): List<Scala3ValDef> {
    val instances = values.filter { it.role == Scala3ValRole.OBJECT_INSTANCE }
    val instanceNames = instances.map { it.name }.toSet()
    val objectTerms = instances.map {
        it.copy(type = Scala3TypeRef.ModuleSingleton(it.type), role = Scala3ValRole.MEMBER)
    }
    val companionTerms = nestedObjects
        .filterNot { it.isPrivate || it.isNamespace || it.simpleName in instanceNames }
        .map { moduleValue(it.simpleName, Scala3TypeRef(null, it.simpleName, owner = selfRef)) }
    val taken = (methods.map { it.name } + members.map { it.name }).toSet()
    return (objectTerms + companionTerms).filterNot { it.name in taken }
}

/**
 * A Kotlin class whose companion is represented by its one real instance. [namespace] owns the companion's class
 * under the `Owner$Companion` JVM name kotlinc gave it, and [holder] declares the value a bare `Owner` stands for.
 */
internal class CompanionInstance(val namespace: Scala3ObjectDef, val holder: Scala3ObjectDef)

/**
 * One `apply` per constructor of [classDef], so `Owner(...)` keeps working on a value named after the owner. The
 * constructors are the primary one and the overloads Scala sees next to it. Null when the primary constructor is not
 * visible to Scala, since the owner then keeps a module whose creator application the Scala compiler derives itself.
 */
internal fun constructorApplies(
    classDef: Scala3ClassDef,
    primaryIsVisible: Boolean,
    hasPrimary: Boolean = true,
): List<Scala3DefDef>? {
    if (!primaryIsVisible) return null
    val selfType = Scala3TypeRef.inPackage(
        classDef.packageName,
        classDef.simpleName,
        typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) },
    )
    val overloads = classDef.methods.filter { it.name.isConstructor }
    val parameterLists = (if (hasPrimary) listOf(classDef.ctorParams) else []) + overloads.map { it.params }
    return parameterLists.map {
        Scala3DefDef(
            name = ScalaRuntimeMemberNames.APPLY,
            returnType = selfType,
            typeParams = classDef.typeParams,
            params = it,
            synthesis = Scala3ConstructorApply,
        )
    }
}

/**
 * The companion described by [members] as the class of the owner's static `Companion` field, or null when a member
 * needs something that class cannot carry: a static or field-backed member lives on the owner, not on the companion.
 */
internal fun companionInstance(
    pkg: NonEmptyString?,
    ownerName: NonEmptyString,
    companionName: NonEmptyString,
    members: Scala3ObjectDef,
    creators: List<Scala3DefDef> = [],
): CompanionInstance? {
    val ownerRef = Scala3TypeRef.inPackage(pkg, ownerName)
    val companionRef = Scala3TypeRef(null, companionName, owner = ownerRef)
    val ownerPath = JvmErasure.internalNameOf(ownerRef)
    val ownsEverything = members.methods.none { it.jvmOwnerIsStatic } &&
        members.values.none { it.jvmOwnerIsStatic || it.jvmFieldName != null }
    val clashesWithCreator = creators.isNotEmpty() && members.methods.any { it.name == ScalaRuntimeMemberNames.APPLY }
    if (!ownsEverything || clashesWithCreator) return null
    val self = Scala3ValDef(
        companionName,
        companionRef,
        jvmOwnerInternalName = ownerPath,
        jvmGetterName = null,
        jvmFieldName = companionName,
    )
    val classDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = companionName,
        kind = Scala3KotlinCompanion,
        classParent = members.classParent,
        traitParents = members.traitParents,
        methods = members.methods + creators,
        values = members.values + self,
        isAbstract = true,
        owner = ownerRef,
        typeAliases = [Scala3TypeAlias(companionName, companionRef)],
    )
    val namespace = Scala3ObjectDef(pkg, ownerName, isNamespace = true, nestedClasses = [classDef])
    val instance = self.copy(
        name = ownerName,
        jvmOwnerInternalName = ownerPath,
        role = Scala3ValRole.OBJECT_INSTANCE,
    )
    val holderName = NES("$ownerName\$object\$package")
    val holder = Scala3ObjectDef(
        packageName = pkg,
        simpleName = holderName,
        isSynthetic = true,
        values = [instance, namespaceHandle(ownerRef, ownerName)],
    )
    return CompanionInstance(namespace, holder)
}
