package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KDeclKind
import halotukozak.kettle.model.intermediate.KSealedSubclass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.JvmErasure
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.BreakContext
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.asExtension
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.nn
import halotukozak.kettle.util.nullable
import halotukozak.kettle.util.replace

/**
 * Why Kettle refuses this `inner class`, or null if it is a supported shape.
 * Ordered most-specific-first so the diagnostic names the real cause, never a generic "inner class"
 * message. Every branch here corresponds to a deliberately-deferred inner-class shape, or to a
 * hazard measured against real Scala 3 tooling.
 */
internal fun innerRefusalReason(owner: KClassDecl, inner: KClassDecl): String? = when {
    // Every isOuterGeneric inner class is promoted (promoteOuterTypeParams, called in
    // mapTopLevelClass BEFORE this refusal pass) before it ever reaches here, so this only guards the
    // structurally-impossible case where an isInner class's own outer-ctor-param-first invariant did
    // not hold -- mirrors mapClassDef's isValueClass backstop.
    inner.isOuterGeneric && inner.primaryConstructorParams.isEmpty() ->
        "an inner class of a generic outer is missing its folded outer constructor parameter, so the outer's captured type parameters could not be promoted onto its own declared list"

    inner.isData ->
        "an inner `data class` would expose the folded-in outer instance as a data component of the synthesized copy/componentN/Mirror surface; not representable"

    owner.isCompanion || owner.kind == KDeclKind.OBJECT ->
        "an inner class declared inside a companion object or an `object` is not supported"

    else -> null
}

/**
 * Promotes [owner]'s own declared type parameters onto [inner]'s own declared `typeParameters` list, so
 * an inner class of a generic outer is constructible through the SAME class-level type-parameter
 * machinery every other class already uses. The folded outer constructor parameter (always
 * [KClassDecl.primaryConstructorParams]'s first entry for an `isInner` class) has its applied type
 * arguments rewritten to name the promoted parameters explicitly.
 *
 * Real kotlinc permits an inner class's own declared type parameter to shadow its outer's name
 * (measured ground truth, not assumed) -- a promoted name colliding with one of [inner]'s own is
 * renamed to a fresh name before being appended, with the rename threaded through the renamed
 * parameter's own upper bounds, any sibling promoted parameter's upper bounds, and the folded outer
 * constructor parameter's applied type arguments.
 */
internal fun promoteOuterTypeParams(owner: KClassDecl, inner: KClassDecl): KClassDecl {
    if (owner.typeParameters.isEmpty()) return inner

    val innerOwnNames = inner.typeParameters.map { it.name }.toSet()
    val usedNames = (innerOwnNames + owner.typeParameters.map { it.name }).map { it.toString() }.toMutableSet()
    val renames = buildMap {
        for ((name) in owner.typeParameters) {
            if (name in innerOwnNames) {
                var candidate = "${name}Outer"
                while (candidate in usedNames) {
                    candidate += "0"
                }
                usedNames += candidate
                put(name, NES(candidate))
            }
        }
    }

    val renamed: KTypeRef.() -> KTypeRef = DeepRecursiveFunction<KTypeRef, KTypeRef> { ref ->
        val self = if (ref.isTypeParameterRef && ref.simpleName in renames) {
            ref.copy(simpleName = renames.getValue(ref.simpleName))
        } else {
            ref
        }
        self.copy(typeArguments = self.typeArguments.map { callRecursive(it) })
    }.asExtension()

    val promoted = owner.typeParameters.map { param ->
        param.copy(
            name = renames[param.name] ?: param.name,
            upperBounds = param.upperBounds.map { it.renamed() },
        )
    }

    val outerParam = inner.primaryConstructorParams.first()
    val rewrittenOuterParam = outerParam.copy(
        type = outerParam.type.copy(typeArguments = promoted.map { KTypeRef.typeParameter(it.name) }),
    )

    return inner.copy(
        typeParameters = promoted + inner.typeParameters,
        primaryConstructorParams = listOf(rewrittenOuterParam) + inner.primaryConstructorParams.drop(1),
    )
}

// Kotlin's `internal` visibility has no JVM-level representation for a TYPE itself (only member
// names are mangled), so an internal class/interface is always JVM-public bytecode and admissible
// the same way a Kotlin-public one is. An internal object or enum class nested in a class is not hosted.
private fun KClassDecl.isJvmPubliclyVisible(): Boolean = visibility == KVisibility.PUBLIC ||
    (visibility == KVisibility.INTERNAL && (kind == KDeclKind.CLASS || kind == KDeclKind.INTERFACE))

context(mapper: KotlinToScala3Mapper)
internal fun KClassDecl.mapTopLevelClass(pkg: NonEmptyString?): List<MappedUnit> = nullable {
    when (kind) {
        KDeclKind.OBJECT ->
            mapSingleton(pkg, Scala3TypeRef.inPackage(pkg, simpleName), owner = null).nn().topLevelUnits()

        KDeclKind.CLASS, KDeclKind.INTERFACE -> {
            // A nested (non-`inner`) public class, interface, object or enum class becomes a member of the
            // OUTER's companion object (Scala3ObjectDef.nestedClasses / nestedObjects) -- never a
            // class-body-nested Scala3ClassDef. Computed BEFORE mapClassDef(decl) so a sealed decl's own
            // childIsEmittable predicate (below) can see which nested children actually mapped.
            val emittableNested = emittableNestedDecls()
            val mapped = buildCompanionObjectDef(pkg, emittableNested)
            val objectDef = mapped.objectDef
            val unit = if (objectDef != null) {
                Scala3ClassAndObjectUnit(pkg, simpleName, mapped.classDef, objectDef)
            } else {
                Scala3ClassUnit(pkg, simpleName, mapped.classDef)
            }
            val holderUnit = mapped.instanceHolder?.let {
                MappedUnit(Scala3ObjectUnit(pkg, it.simpleName, it), kettleMustCreateRootClassFile = true)
            }
            listOfNotNull(MappedUnit(unit, kettleMustCreateRootClassFile = false), holderUnit)
        }

        // A Kotlin enum class maps to a Scala 3 enum root (ENUM/SEALED/ABSTRACT, one @Child
        // per case) plus a companion carrying the case vals and Mirror.Sum scaffolding, synthesized by
        // EnumSynthesis exactly as CaseClassSynthesis does for data classes.
        KDeclKind.ENUM_CLASS -> listOfNotNull(this.mapEnumClass(pkg))
    }
}.orEmpty()

/** Scala can call an `internal` constructor as it can a public one. */
internal val KVisibility?.isVisibleToScala: Boolean
    get() = this == KVisibility.PUBLIC || this == KVisibility.INTERNAL

/** Whether Scala can construct this class, which then needs `apply` members on its companion for `Owner(...)`. */
private val KClassDecl.isConstructible: Boolean
    get() = kind == KDeclKind.CLASS && !isAbstract &&
        (
            primaryConstructorVisibility.isVisibleToScala ||
                secondaryConstructors.any { it.visibility == KVisibility.PUBLIC }
        )

/** The nested declarations this class can host in its companion, after refusing unsupported inner classes. */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.emittableNestedDecls(): List<KClassDecl> {
    val (plainNamed, oddlyNamed) = nested
        .filterNot { it.isCompanion }
        .filter { it.isJvmPubliclyVisible() }
        .partition { Scala3TypeMapping.PLAIN_IDENTIFIER.matches(it.simpleName) }
    for (bad in oddlyNamed) {
        context(bad.location) {
            mapper.refuse(
                UnsupportedConstruct.NESTED_TYPE_REFERENCE,
                "nested class",
                fullName dot bad.simpleName,
                "its name `${bad.simpleName}` is not a plain identifier, so scalac would flat-encode it to a JVM " +
                    "class name other than the one kotlinc emitted and no Scala reference could reach the real class",
            )
        }
        mapper.refusedNestedTypeNames += fullName dot bad.simpleName
    }
    val nestedDecls = plainNamed
        .asSequence()
        // An inner class of a generic outer is promoted here, BEFORE the refusal pass below --
        // the outer's own type parameters become genuinely the inner's own, so a promoted
        // class never reaches `mapper.refuse`.
        .map { if (it.isInner && it.isOuterGeneric) promoteOuterTypeParams(this, it) else it }
        .toList()
    // An `inner class` is routed through the SAME companion-hosted nested-class mechanism as a static nested
    // class, with its outer instance folded into primaryConstructorParams as a leading value parameter by
    // IrModuleExtractor -- not Scala's path-dependent `outer.Inner` model (needs SELECTtpt, which this
    // pickler never writes). This branch must be evaluated BEFORE `nestedDecls` is consumed below, so a
    // refused sub-case never reaches the routing that would emit it, and it must never alter the non-`inner`
    // path, whose TASTY triple (TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)) is frozen by
    // ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS. The extractor cannot mapper.refuse anything itself
    // (the UnsupportedFeature registry is populated exclusively by `mapper.refuse` here), so it threads flags
    // through instead.
    val refusedInner = nestedDecls
        .filter { it.isInner }
        .mapNotNull { inner -> innerRefusalReason(this, inner)?.let { inner to it } }
    for ([bad, reason] in refusedInner) {
        context(bad.location) {
            mapper.refuse(UnsupportedConstruct.INNER_CLASS, "inner class", bad.fullName, reason)
        }
    }
    return nestedDecls - refusedInner.map { it.first }.toSet()
}

private class ClassWithCompanion(
    val classDef: Scala3ClassDef,
    val objectDef: Scala3ObjectDef?,
    val instanceHolder: Scala3ObjectDef? = null,
)

private class HostedClass(val classDef: Scala3ClassDef, val companion: Scala3ObjectDef?)

/**
 * Maps a nested class owned by [ownerRef] together with the companion that hosts it: a case class's
 * synthesized companion, and every class and enum declared in its own body (each hosted one level
 * deeper in this class's companion, so `Host.Mid.Leaf` mirrors kotlinc's `Host$Mid$Leaf`). The nested
 * declarations are hosted first, so a sealed class whose children are declared inside it sees which of
 * them were emitted before it decides to be sealed.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.mapHostedClass(pkg: NonEmptyString?, ownerRef: Scala3TypeRef): HostedClass? {
    val selfRef = Scala3TypeRef(null, simpleName, owner = ownerRef)
    val emittableNested = emittableNestedDecls()
    val hostedObjects = hostNestedObjects(emittableNested, pkg, selfRef)
    val hostedEnums = hostNestedEnums(emittableNested, pkg, selfRef)
    val hostedClasses = hostNestedClasses(emittableNested, pkg, selfRef)
    val companionHosted = hostCompanionNestedDecls(pkg, selfRef)
    val hiddenChildren = if (isSealed) {
        hostHiddenChildren(pkg, selfRef, selfRef.pathWithin(pkg), null)
    } else {
        NO_HIDDEN_CHILDREN
    }
    val classDef = mapClassDef(
        pkg,
        { sub -> mapper.isEmittableChild(sub) },
        owner = ownerRef,
        hostedHiddenChildren = hiddenChildren.hostedByKotlinName,
    )
    if (classDef == null) {
        // The nested declarations are dropped with their owner, so none of them may be offered as a sealed child.
        mapper.hostedNestedNames.removeAll { it.toString().startsWith("${selfRef.dottedName}.") }
        return null
    }
    mapper.hostedNestedNames += selfRef.dottedName
    val nestedClasses = hostedClasses.map { it.classDef } + hostedEnums.map { it.classDef } +
        hiddenChildren.classes + companionHosted.classes + hostedObjects.map { it.classDef }
    val nestedObjects = hostedClasses.mapNotNull { it.companion } + hostedObjects.mapNotNull { it.namespace } +
        hostedEnums.map { it.objectDef } + hiddenChildren.objects + companionHosted.objects
    val kotlinCompanion = companion
    val ownCompanion = kotlinCompanion
        ?.let { mapObjectDef(pkg, simpleName, it, isSynthetic = false) }
        ?.let { it.copy(typeAliases = it.typeAliases + companionHosted.aliases) }
        ?.withCompanionHandle(pkg, selfRef, kotlinCompanion, carriesInstanceMembers = true)
    val baseCompanion = when {
        classDef.isCase -> context(location) { classDef.nestedCaseCompanion(pkg, ownCompanion) }
        ownCompanion != null -> ownCompanion
        nestedClasses.isNotEmpty() || nestedObjects.isNotEmpty() -> Scala3ObjectDef(pkg, simpleName)
        else -> null
    }
    val hostedCompanion = baseCompanion?.copy(
        nestedClasses = baseCompanion.nestedClasses + nestedClasses,
        nestedObjects = baseCompanion.nestedObjects + nestedObjects,
        values = baseCompanion.values + hostedObjects.flatMap { it.values } + companionHosted.values,
        typeAliases = (baseCompanion.typeAliases + companionHosted.aliases).distinct(),
    )
    return HostedClass(classDef, hostedCompanion)
}

/**
 * Hosts the nested classes and interfaces among [emittableNested], each owned by [ownerRef], and returns them in
 * declaration order. A sealed class is hosted after the siblings it lists as children, whatever order the source
 * declares them in, so its sealed check sees which of them were emitted. Sealed hierarchies are acyclic, so the
 * recursion ends.
 */
context(_: KotlinToScala3Mapper, _: BreakContext)
private fun hostNestedClasses(
    emittableNested: List<KClassDecl>,
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
): List<HostedClass> {
    val classes = emittableNested.filter { it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE }
    val bySiblingName = classes.associateBy { Scala3TypeRef(null, it.simpleName, owner = ownerRef).dottedName }
    val hosted = mutableMapOf<NonEmptyString, HostedClass?>()

    fun host(decl: KClassDecl) {
        if (decl.simpleName in hosted) return
        for (child in decl.sealedSubclasses) {
            bySiblingName[child.type.dottedName]?.let(::host)
        }
        hosted[decl.simpleName] = decl.mapHostedClass(pkg, ownerRef)
    }
    classes.forEach(::host)
    return classes.mapNotNull { hosted[it.simpleName] }
}

/**
 * [objectDef] with this declaration's nested classes, interfaces, enums and objects hosted in it, owned by
 * [ownerRef]; Kotlin's `Holder$Kind` is the class a Scala client reaches as `Holder.Kind`.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
internal fun KClassDecl.withHostedDeclarations(
    objectDef: Scala3ObjectDef,
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
): Scala3ObjectDef {
    val emittableNested = emittableNestedDecls()
    val hostedObjects = hostNestedObjects(emittableNested, pkg, ownerRef)
    val hostedEnums = hostNestedEnums(emittableNested, pkg, ownerRef)
    val hostedClasses = hostNestedClasses(emittableNested, pkg, ownerRef)
    return objectDef.copy(
        nestedClasses = objectDef.nestedClasses + hostedClasses.map { it.classDef } + hostedEnums.map { it.classDef } +
            hostedObjects.map { it.classDef },
        nestedObjects = objectDef.nestedObjects + hostedClasses.mapNotNull { it.companion } +
            hostedObjects.mapNotNull { it.namespace } + hostedEnums.map { it.objectDef },
        values = objectDef.values + hostedObjects.flatMap { it.values },
    )
}

// An object is mapped through mapObjectDef -- never mapDataClassCompanion or CaseClassSynthesis, so no
// apply/unapply/copy/componentN is synthesised for it (a Kotlin `data object` has none of them by design). Null (an
// unrepresentable super-interface, say) leaves it out, so a sealed parent's `childIsEmittable` returns false and the
// hierarchy degrades gracefully.
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.mapSingleton(
    pkg: NonEmptyString?,
    selfRef: Scala3TypeRef,
    owner: Scala3TypeRef?,
): SingletonDecls? {
    val members = mapObjectDef(pkg, simpleName, this, isSynthetic = false) ?: return null
    val namespace = withHostedDeclarations(Scala3ObjectDef(pkg, simpleName, isNamespace = true), pkg, selfRef)
    return singletonDecls(members, namespace.takeIf { it.nestedClasses.isNotEmpty() }, selfRef, owner)
}

context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.hostNestedObjects(
    emittableNested: List<KClassDecl>,
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
): List<SingletonDecls> = emittableNested
    .filter { it.kind == KDeclKind.OBJECT }
    .mapNotNull { objectDecl ->
        val objectRef = Scala3TypeRef(null, objectDecl.simpleName, owner = ownerRef)
        objectDecl
            .mapSingleton(pkg, objectRef, owner = ownerRef)
            .also {
                when (it) {
                    null -> mapper.refusedNestedTypeNames += fullName dot objectDecl.simpleName
                    else -> mapper.hostedNestedNames += objectRef.dottedName
                }
            }
    }

// A nested enum class is an enum root plus its own companion, hosted as a nestedClasses/nestedObjects
// pair keyed by the enum's name; its JVM names `Outer$Mode` and `Outer$Mode$` match kotlinc's class.
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.hostNestedEnums(
    emittableNested: List<KClassDecl>,
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
) = emittableNested
    .filter { it.kind == KDeclKind.ENUM_CLASS }
    .mapNotNull { enumDecl ->
        enumDecl
            .mapEnumDecls(pkg, owner = ownerRef)
            .also { if (it == null) mapper.refusedNestedTypeNames += fullName dot enumDecl.simpleName }
    }

private class HostedHidden(val classes: List<Scala3ClassDef>, val objects: List<Scala3ObjectDef>)

private class HiddenChildren(
    val classes: List<Scala3ClassDef>,
    val objects: List<Scala3ObjectDef>,
    val hostedByKotlinName: Map<NonEmptyString, KSealedSubclass>,
)

private val NO_HIDDEN_CHILDREN = HiddenChildren([], [], emptyMap())

/**
 * The declaration of sealed child [sub] that is not visible to clients, or null when [sub] is visible or not
 * found in this module. [ownerHidden] is true for the children of a hosted sealed node, which are hidden with it.
 */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.hiddenChildDecl(sub: KSealedSubclass, ownerHidden: Boolean): KClassDecl? = if (sub.isTopLevel) {
    mapper.topLevelDeclsByFullName[sub.type.dottedName]
        ?.takeIf { it.visibility != KVisibility.PUBLIC }
} else {
    nested
        .firstOrNull { "$simpleName.${it.simpleName}" == sub.type.simpleName.toString() }
        ?.takeIf { ownerHidden || !it.isJvmPubliclyVisible() }
}

/**
 * The declaration of sealed child [sub] when it is nested in another class of this module that is not public, so
 * the class that holds it is never emitted and the child cannot be reached from where it is declared; null otherwise.
 */
context(mapper: KotlinToScala3Mapper)
private fun foreignHiddenChildDecl(sub: KSealedSubclass): KClassDecl? = nullable {
    assume(!sub.isTopLevel)
    val path = sub.type.simpleName
        .toString()
        .split('.')
    val outerName = sub.type
        .copy(simpleName = NES(path.first()))
        .dottedName
    val outer = mapper.topLevelDeclsByFullName[outerName].nn()
    assume(outer.visibility != KVisibility.PUBLIC)
    val child = path.drop(1).fold(outer) { holder, name ->
        holder.nested.firstOrNull { it.simpleName.toString() == name }.nn()
    }
    assume(child.isJvmPubliclyVisible())
    child
}

private fun Scala3TypeRef.pathWithin(pkg: NonEmptyString?): NonEmptyString =
    NES(dottedName.toString().removePrefix(pkg?.let { "$it." }.orEmpty()))

/**
 * Hosts each non-public child of this sealed type under [ownerRef] (path [hostPath]) as a private declaration,
 * so the type keeps `sealed` and a client's match over only the visible children draws the compiler's own
 * exhaustivity warning. A child whose bare name would collide with another nested declaration is left out,
 * which refuses the seal. [parentRewrite] is set when this type is itself a hosted node.
 */
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.hostHiddenChildren(
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
    hostPath: NonEmptyString,
    parentRewrite: ParentRewrite?,
): HiddenChildren {
    val classes = mutableListOf<Scala3ClassDef>()
    val objects = mutableListOf<Scala3ObjectDef>()
    val hosted = mutableMapOf<NonEmptyString, KSealedSubclass>()
    val takenNames = nested.map { it.simpleName }.toMutableSet()
    for (sub in sealedSubclasses) {
        val own = hiddenChildDecl(sub, ownerHidden = parentRewrite != null)
        val decl = own ?: foreignHiddenChildDecl(sub) ?: continue
        val rehosted = sub.isTopLevel || own == null
        if (rehosted && decl.simpleName in takenNames) continue
        val member = decl.mapHiddenChild(pkg, ownerRef, hostPath, parentRewrite) ?: continue
        classes += member.classes
        objects += member.objects
        if (rehosted || parentRewrite != null) {
            takenNames += decl.simpleName
            hosted[sub.type.dottedName] =
                sub.copy(type = sub.type.copy(simpleName = hostPath dot decl.simpleName), isTopLevel = false)
        }
    }
    return HiddenChildren(classes, objects, hosted)
}

context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.mapHiddenChild(
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
    hostPath: NonEmptyString,
    parentRewrite: ParentRewrite?,
): HostedHidden? = when (kind) {
    KDeclKind.OBJECT -> mapHiddenSealedObject(pkg, parentRewrite)?.let { HostedHidden([], [it]) }

    KDeclKind.ENUM_CLASS -> mapHiddenEnum(pkg, ownerRef)

    KDeclKind.CLASS, KDeclKind.INTERFACE -> if (isSealed) {
        mapHiddenSealedNode(pkg, ownerRef, hostPath, parentRewrite)
    } else {
        mapHiddenSealedChild(pkg, ownerRef, parentRewrite)?.let { HostedHidden([it], []) }
    }
}

// The enum root and its companion are hosted private and member-less: members are mapped from a copy with none,
// so nothing a client cannot name is mapped or refused.
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.mapHiddenEnum(pkg: NonEmptyString?, ownerRef: Scala3TypeRef): HostedHidden? = nullable {
    assume(superInterfaces.all { Scala3TypeMapping.unrepresentableReason(it) == null })
    val memberless = copy(functions = [], properties = [], primaryConstructorParams = [], nested = [])
    val decls = memberless.mapEnumDecls(pkg, owner = ownerRef).nn()
    HostedHidden([decls.classDef.copy(isPrivate = true)], [decls.objectDef.copy(isPrivate = true)])
}

// A hidden sealed node is a private sealed class whose own hidden children are hosted in a private companion of
// its own, one level deeper, through the same function.
context(mapper: KotlinToScala3Mapper)
private fun KClassDecl.mapHiddenSealedNode(
    pkg: NonEmptyString?,
    ownerRef: Scala3TypeRef,
    hostPath: NonEmptyString,
    parentRewrite: ParentRewrite?,
): HostedHidden? = nullable {
    val nodeRef = Scala3TypeRef(null, simpleName, owner = ownerRef)
    val children = hostHiddenChildren(pkg, nodeRef, hostPath dot simpleName, ParentRewrite(this, nodeRef))
    val classDef = mapHiddenSealedChild(pkg, ownerRef, parentRewrite, children.hostedByKotlinName).nn()
    val companion = Scala3ObjectDef(
        packageName = pkg,
        simpleName = simpleName,
        nestedClasses = children.classes,
        nestedObjects = children.objects,
        isPrivate = true,
    )
    HostedHidden([classDef], [companion])
}

private class CompanionHosted(
    val classes: List<Scala3ClassDef>,
    val objects: List<Scala3ObjectDef>,
    val values: List<Scala3ValDef>,
    val aliases: List<Scala3TypeAlias>,
)

/**
 * Hosts the declarations nested in this class's Kotlin companion (`Widget$Companion$Row`) on the Scala companion
 * object. A Scala class nested in object `Widget` is the JVM class `Widget$Row`, so each one is named
 * `<Companion>$<Name>`, which flat-encodes to the real `Widget$Companion$Row`, and the bare name a Scala client
 * writes (`Widget.Row`) is a type alias onto it.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.hostCompanionNestedDecls(pkg: NonEmptyString?, ownerRef: Scala3TypeRef): CompanionHosted {
    val companion = companion ?: return CompanionHosted([], [], [], [])
    val prefix = "${companion.simpleName}$"
    val nestedInCompanion = companion.emittableNestedDecls()
    for (decl in nestedInCompanion) {
        mapper.companionHostedNames += ownerRef.dottedName dot companion.simpleName dot decl.simpleName
    }
    val prefixed = nestedInCompanion.map { it.copy(simpleName = NES(prefix + it.simpleName)) }
    val hostedEnums = companion.hostNestedEnums(prefixed, pkg, ownerRef)
    val hostedObjects = companion.hostNestedObjects(prefixed, pkg, ownerRef)
    val hostedClasses = hostNestedClasses(prefixed, pkg, ownerRef)
    val classes = hostedClasses.map { it.classDef } + hostedEnums.map { it.classDef }
    val aliases = classes.map { hosted ->
        Scala3TypeAlias(
            NES(hosted.simpleName.toString().removePrefix(prefix)),
            Scala3TypeRef(null, hosted.simpleName, owner = ownerRef),
        )
    }
    val enumFacades = prefixed
        .filter {
            it.kind == KDeclKind.ENUM_CLASS && hostedEnums.any { hosted -> hosted.classDef.simpleName == it.simpleName }
        }.map { it.enumFacade(pkg, prefix, ownerRef) }
    return CompanionHosted(
        classes + hostedObjects.map { it.classDef },
        hostedClasses.mapNotNull { it.companion } + hostedObjects.mapNotNull { it.namespace } +
            hostedEnums.map { it.objectDef } + enumFacades,
        hostedObjects.flatMap { it.values } + bareTerms(prefix, ownerRef, hostedObjects, hostedClasses),
        aliases,
    )
}

/**
 * The terms a Scala client writes for the declarations hosted under `<Companion>$<Name>`: `Widget.Reg` for an
 * object and `Widget.Deep` for the companion of a class, each pointing at the prefixed object it stands for.
 */
private fun bareTerms(
    prefix: String,
    ownerRef: Scala3TypeRef,
    hostedObjects: List<SingletonDecls>,
    hostedClasses: List<HostedClass>,
): List<Scala3ValDef> {
    val objectTerms = hostedObjects.flatMap { it.values }.filter { it.role == Scala3ValRole.OBJECT_INSTANCE }.map {
        it.copy(
            name = NES(it.name.toString().removePrefix(prefix)),
            type = Scala3TypeRef.ModuleSingleton(it.type),
            role = Scala3ValRole.MEMBER,
        )
    }
    val companionTerms = hostedClasses.mapNotNull { it.companion }.map {
        moduleValue(
            NES(it.simpleName.toString().removePrefix(prefix)),
            Scala3TypeRef(null, it.simpleName, owner = ownerRef),
        )
    }
    return objectTerms + companionTerms
}

/**
 * The object a Scala client reaches as `Widget.Kind` for an enum declared in a Kotlin companion. The enum's own
 * companion is named `Companion$Kind` like its class, so this facade carries the bare name and forwards `values`,
 * `valueOf` and the entries to the static members of the real enum class.
 */
private fun KClassDecl.enumFacade(
    pkg: NonEmptyString?,
    prefix: String,
    ownerRef: Scala3TypeRef
): Scala3ObjectDef {
    val enumRef = Scala3TypeRef(null, simpleName, owner = ownerRef)
    val enumInternalName = JvmErasure.internalNameOf(enumRef)
    return Scala3ObjectDef(
        packageName = pkg,
        simpleName = NES(simpleName.toString().removePrefix(prefix)),
        methods = [
            Scala3DefDef(
                NES("values"),
                Scala3TypeRef.array(enumRef),
                hasParamClause = false,
                jvmOwnerInternalName = enumInternalName,
            ),
            Scala3DefDef(
                ScalaRuntimeMemberNames.VALUE_OF,
                enumRef,
                params = [Scala3Param(NES("name"), Scala3TypeRef.STRING)],
                jvmOwnerInternalName = enumInternalName,
            ),
        ],
        values = enumEntries.map {
            Scala3ValDef(
                it.name,
                enumRef,
                jvmOwnerInternalName = enumInternalName,
                jvmGetterName = null,
                jvmFieldName = it.name,
            )
        },
        jvmFacadeInternalName = enumInternalName,
    )
}

context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.mapTopLevelClassDef(
    pkg: NonEmptyString?,
    childIsEmittable: (KSealedSubclass) -> Boolean,
    hostedHiddenChildren: Map<NonEmptyString, KSealedSubclass>,
): Scala3ClassDef = if (isAnyValClass()) {
    mapAnyValClassDef(pkg)
} else {
    mapClassDef(pkg, childIsEmittable, hostedHiddenChildren = hostedHiddenChildren).nn()
}

/**
 * Maps the class with its nested declarations hosted in its companion; nested children map first so the
 * class's sealed check sees which ones mapped.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.buildCompanionObjectDef(
    pkg: NonEmptyString?,
    emittableNested: List<KClassDecl>,
): ClassWithCompanion {
    val ownerRef = Scala3TypeRef.inPackage(pkg, simpleName)
    val nestedObjects = hostNestedObjects(emittableNested, pkg, ownerRef)
    val nestedEnums = hostNestedEnums(emittableNested, pkg, ownerRef)
    val hostedClasses = hostNestedClasses(emittableNested, pkg, ownerRef)
    val nestedPlainClasses = hostedClasses.map { it.classDef }
    val nestedClassCompanions = hostedClasses.mapNotNull { it.companion }
    val hiddenChildren = if (isSealed) hostHiddenChildren(pkg, ownerRef, simpleName, null) else NO_HIDDEN_CHILDREN
    val companionHosted = hostCompanionNestedDecls(pkg, ownerRef)
    val nestedClasses = nestedPlainClasses + nestedEnums.map { it.classDef } + hiddenChildren.classes +
        companionHosted.classes + nestedObjects.map { it.classDef }
    val nestedSimpleNames = nestedClasses.map { it.simpleName.toString() }.toSet()
    val standaloneObjects =
        nestedObjects.mapNotNull { it.namespace } + hiddenChildren.objects + companionHosted.objects
    val nestedObjectNames = standaloneObjects.map { it.simpleName.toString() }.toSet()
    val childIsEmittable: (KSealedSubclass) -> Boolean = { sub ->
        val prefix = "$simpleName."
        val bareName = sub.type.simpleName.removePrefix(prefix)
        sub.isTopLevel ||
            (
                sub.type.simpleName.startsWith(prefix) &&
                    (bareName in nestedSimpleNames || bareName in nestedObjectNames)
            ) ||
            mapper.isEmittableChild(sub)
    }

    val classDef = mapTopLevelClassDef(pkg, childIsEmittable, hiddenChildren.hostedByKotlinName)
    val companion = companion
    var objectDef = when {
        isData -> mapDataClassCompanion(pkg, this, classDef, companion).nn()
        isValueClass -> mapValueClassCompanion(pkg, this, classDef, companion)
        companion != null -> mapObjectDef(pkg, simpleName, companion, isSynthetic = false).nn()
        else -> null
    }
    if (nestedClasses.isNotEmpty() || standaloneObjects.isNotEmpty()) {
        // A class with no Kotlin companion at all still needs somewhere to host its nested declarations --
        // synthesize an empty-but-real companion rather than dropping them.
        objectDef = (objectDef ?: Scala3ObjectDef(pkg, simpleName)).copy(
            nestedClasses = nestedClasses,
            nestedObjects = nestedClassCompanions + standaloneObjects + nestedEnums.map { it.objectDef },
            values = objectDef?.values.orEmpty() + nestedObjects.flatMap { it.values } + companionHosted.values,
            typeAliases = objectDef?.typeAliases.orEmpty() + companionHosted.aliases,
        )
    }
    return withCompanionRepresentation(
        pkg,
        classDef,
        objectDef,
        hostsNothing = nestedClasses.isEmpty() && standaloneObjects.isEmpty(),
    )
}

/** [objectDef] as the companion module with its handle, or the companion's own instance where this class allows it. */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.withCompanionRepresentation(
    pkg: NonEmptyString?,
    classDef: Scala3ClassDef,
    objectDef: Scala3ObjectDef?,
    hostsNothing: Boolean,
): ClassWithCompanion {
    val companion = companion ?: return ClassWithCompanion(classDef, objectDef)
    val instance = mapCompanionInstance(pkg, companion, classDef, hostsNothing)
    return if (instance != null) {
        ClassWithCompanion(classDef, instance.namespace, instance.holder)
    } else {
        ClassWithCompanion(classDef, objectDef?.withCompanionHandle(pkg, simpleName, companion))
    }
}

/**
 * The companion as its own instance, or null when this class keeps a companion module: it hosts nested declarations,
 * is a data, value or sealed class, has no primary constructor Scala can call although it can be constructed, or shares its
 * name with a top-level function or property.
 */
context(mapper: KotlinToScala3Mapper, _: BreakContext)
private fun KClassDecl.mapCompanionInstance(
    pkg: NonEmptyString?,
    companion: KClassDecl,
    classDef: Scala3ClassDef,
    hostsNothing: Boolean,
): CompanionInstance? {
    val keepsModule = isData || isValueClass || isSealed || !hostsNothing || fullName in mapper.topLevelMemberNames
    if (keepsModule) return null
    val creators = if (isConstructible) {
        constructorApplies(
            classDef,
            primaryConstructorVisibility.isVisibleToScala,
            hasPrimaryConstructor,
        ) ?: return null
    } else {
        []
    }
    val companionName = NES(companion.simpleName.toString().substringAfterLast('.'))
    return companionInstance(
        pkg,
        simpleName,
        companionName,
        mapObjectDef(pkg, simpleName, companion, isSynthetic = false).nn(),
        creators,
    )
}

/**
 * [simpleName] is taken separately from [decl] so a companion can be renamed to its owner: the Kotlin
 * companion is named `Companion`, but measured TASTY companionship is same-package +
 * same-base-name + same-file with no link node, so the emitted object must carry the OWNER's name.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mapObjectDef(
    pkg: NonEmptyString?,
    simpleName: NonEmptyString,
    decl: KClassDecl,
    isSynthetic: Boolean,
): Scala3ObjectDef? = nullable {
    context(decl.location) {
        val mappedInterfaces = decl.superInterfaces.map { ref ->
            mapper.refuseAndAbortIfUnrepresentable(ref, "object", decl.fullName)
            ref.toScala3()
        }

        // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface,
        // so its superClass becomes the module class's parent; parenting it to java.lang.Object instead
        // would leave the sealed class's `@Child` pointing at a non-subtype, which real scalac rejects.
        // Mirrors mapClassDef's own superClass handling, including its diagnostic-and-bail behaviour.
        val superRef = decl.superClass
        val classParent: Scala3TypeRef = if (superRef == null) {
            Scala3TypeRef.OBJECT
        } else {
            mapper.refuseAndAbortIfUnrepresentable(superRef, "object", decl.fullName)
            superRef.toScala3()
        }

        // A plain Kotlin object's own methods are usually JVM INSTANCE methods on the object's own
        // class, reached through its INSTANCE field -- ModuleFacadeRuntimeBacking's forwarder must then
        // GETSTATIC INSTANCE; INVOKEVIRTUAL, never INVOKESTATIC. A `@JvmStatic` member (function or
        // property getter) is the real exception: it compiles with zero instance-dispatchable twin, so
        // its forwarder must INVOKESTATIC with no receiver at all. Both cases thread through the real,
        // per-declaration fact (`hasDispatchableTwin`/`jvmGetterIsStatic`) instead of a hardcoded value.
        val methods = decl.functions
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .map { it.openIfMayOverride(decl) }
            .flatMap {
                it.toScala3(decl.fullName, jvmOwnerIsStatic = !it.hasDispatchableTwin, memberOwner = MemberOwner.OBJECT)
            }.toList()
            .resolveOperatorAliasCollisions(decl.fullName)
            .resolveValueClassOverloadCollisions(decl.fullName)
            .resolveDefaultOverloadCollisions(decl.fullName)

        val values = decl.properties
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .mapNotNull { it.toScala3(decl.fullName, jvmOwnerIsStatic = it.jvmGetterIsStatic) }
            .toList()

        return Scala3ObjectDef(
            packageName = pkg,
            simpleName = simpleName,
            classParent = classParent,
            traitParents = mappedInterfaces,
            methods = methods,
            values = values,
            isSynthetic = isSynthetic,
            // Only a PLAIN top-level object's own class carries jvmFacadeInternalName here -- a companion's
            // real JVM host (e.g. `Widget$Companion`) is a different, unmeasured shape; leaving it null means
            // ModuleFacadeRuntimeBacking safely SKIPS a companion member rather than guessing a host.
            jvmFacadeInternalName = when {
                decl.isCompanion -> null
                pkg == null -> JvmInternalName(simpleName.toString())
                else -> JvmInternalName("${pkg.replace('.', '/')}/$simpleName")
            },
        )
    }
}
