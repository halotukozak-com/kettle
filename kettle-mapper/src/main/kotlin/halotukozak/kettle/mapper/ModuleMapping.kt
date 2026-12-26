@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.mapper

import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KSourceLocation
import halotukozak.kettle.model.intermediate.KTypeAliasDecl
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.intermediate.UnsupportedConstruct
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3DefaultForward
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3OperatorAlias
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeAlias
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.model.scala3.kotlinGetterName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.assume
import halotukozak.kettle.util.dot
import halotukozak.kettle.util.nullable

/** The Scala units mapped from one Kotlin source file. */
internal data class MappedFile(val file: KFileDecl, val units: List<MappedUnit>)

context(mapper: KotlinToScala3Mapper)
internal fun KModule.mapModule(): MappedModule {
    mapper.unsupported.clear()
    mapper.topLevelDeclsByFullName = files.flatMap { it.classes }.associateBy { it.fullName }
    mapper.topLevelMemberNames = files
        .flatMap { file ->
            (file.topLevelFunctions.map { it.name } + file.topLevelProperties.map { it.name }).map {
                file.packageName dot it
            }
        }.toSet()
    var perFile = files.map { file -> MappedFile(file, file.toScala3()) }
    if (hasSealedChildHostedElsewhere()) {
        // A sealed class mapped before the unrelated class that hosts its child could not see the child yet, so
        // the module is mapped once more now that every hosted name is known.
        mapper.unsupported.clear()
        perFile = files.map { file -> MappedFile(file, file.toScala3()) }
    }
    val units = relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))
        .withUniformContextLayout()
        .map { it.copy(unit = it.unit.withReferenceArrayElements().withRepeatedOverloads()) }
    return MappedModule(units, mapper.unsupported.toList())
}

/** Whether a top-level sealed class lists a child that another top-level class hosts and this mapper has hosted. */
context(mapper: KotlinToScala3Mapper)
private fun KModule.hasSealedChildHostedElsewhere(): Boolean = files.any { file ->
    file.classes.any { decl ->
        decl.isSealed && decl.sealedSubclasses.any { sub ->
            !sub.isTopLevel &&
                !sub.type.dottedName
                    .toString()
                    .startsWith("${decl.fullName}.") &&
                sub.type.dottedName in mapper.hostedNestedNames
        }
    }
}

/**
 * Scala 3 keeps only one of two same-named toplevel definitions that come from separately pickled
 * `$package` units and silently drops the other, so a call needing the dropped overload's receiver
 * fails; overloads of one name must share one toplevel unit. Every overload of a name declared by
 * several files of one package is therefore moved into the contributing facade whose name sorts first,
 * keeping the real JVM owner of the file it came from, which the runtime-backing forwarder targets.
 * Names that do not collide stay in their own facade. Two overloads with one erased signature both
 * stay: the emitter gives each but the first its own JVM name. A top-level property sharing such a name
 * moves the same way; its getter erases to `name()`, which a zero-argument overload would share, so the
 * property is aliased to its real getter name instead (a getter-less property skips that overload).
 */
internal fun Scala3SourceUnit.asFacadeUnit(): Scala3ObjectUnit? = (this as? Scala3ObjectUnit)?.takeIf { unit ->
    val facade = unit.objectDef
    // The other synthetic package object holds a Kotlin object's instance, not a file's top-level members.
    facade.isSynthetic && facade.simpleName.endsWith($$"$package") &&
        facade.values.none { it.role == Scala3ValRole.OBJECT_INSTANCE }
}

context(mapper: KotlinToScala3Mapper)
internal fun mergeCrossFileToplevelCollisions(perFile: List<MappedFile>): List<MappedFile> {
    val facadeRefs = perFile.flatMapIndexed { fileIndex, [file, units] ->
        units.mapIndexedNotNull { unitIndex, (unit) ->
            unit.asFacadeUnit()?.let { FacadeRef(fileIndex, unitIndex, file, it.packageName) }
        }
    }

    val byPackage = facadeRefs.groupBy { it.packageName }
    if (byPackage.values.none { it.size > 1 }) return perFile

    val working = perFile.map { [_, units] -> units.toMutableList() }

    fun facadeUnitAt(ref: FacadeRef): Scala3ObjectUnit =
        checkNotNull(working[ref.fileIndex][ref.unitIndex].unit as? Scala3ObjectUnit) {
            "FacadeRef(${ref.fileIndex}, ${ref.unitIndex}) in package ${ref.packageName} no longer has an objectDef"
        }

    fun objectDefAt(ref: FacadeRef): Scala3ObjectDef = facadeUnitAt(ref).objectDef

    fun updateFacade(ref: FacadeRef, newObjectDef: Scala3ObjectDef) {
        val unit = facadeUnitAt(ref)
        working[ref.fileIndex][ref.unitIndex] =
            working[ref.fileIndex][ref.unitIndex].copy(unit = unit.copy(objectDef = newObjectDef))
    }

    for ([pkg, refs] in byPackage) {
        if (refs.size >= 2) {
            val facades = refs.map(::objectDefAt)
            val plans = planCollisions(pkg, refs, facades)
            for ((index, facade) in applyCollisionPlans(facades, plans)) {
                updateFacade(refs[index], facade)
            }
        }
    }

    return perFile.mapIndexed { fileIndex, [file, _] ->
        MappedFile(
            file,
            working[fileIndex].filter { mappedUnit ->
                val facade = mappedUnit.unit.asFacadeUnit()?.objectDef
                facade == null || facade.methods.isNotEmpty() || facade.values.isNotEmpty() ||
                    facade.typeAliases.isNotEmpty()
            },
        )
    }
}

private class FacadeRef(
    val fileIndex: Int,
    val unitIndex: Int,
    val file: KFileDecl,
    val packageName: NonEmptyString?,
)

/**
 * How one top-level name declared by several facades of a package is resolved. [ordered] lists the facades
 * (as indexes into the package's facade list) that declare the name, sorted by facade name; the first one
 * hosts every overload, the others hand theirs over. [valueFacade] is the single facade declaring a
 * property of this name, and [getterAlias] the accessor name that property is re-pointed at when a
 * zero-argument overload would share its erased signature.
 */
private class CollisionPlan(
    val name: NonEmptyString,
    val ordered: List<Int>,
    val valueFacade: Int?,
    val getterAlias: NonEmptyString?,
) {
    val host: Int get() = ordered.first()
    val movers: List<Int> get() = ordered.drop(1)
}

/**
 * Decides, for every name that more than one facade of the package declares, who hosts it. Names are visited
 * in the order the facades first mention them (functions before properties), so refusals come out in a
 * stable order. Nothing is rewritten here: every decision reads the facades as they were before any move,
 * which is sound because moving one name never touches the members of another.
 */
context(mapper: KotlinToScala3Mapper)
private fun planCollisions(
    pkg: NonEmptyString?,
    refs: List<FacadeRef>,
    facades: List<Scala3ObjectDef>,
): List<CollisionPlan> {
    val methodFacades = LinkedHashMap<NonEmptyString, MutableList<Int>>()
    val valueFacades = LinkedHashMap<NonEmptyString, MutableList<Int>>()
    for ((index, facade) in facades.withIndex()) {
        for (name in facade.methods.mapTo(LinkedHashSet()) { it.name }) {
            methodFacades.getOrPut(name) { mutableListOf() } += index
        }
        for (name in facade.values.mapTo(LinkedHashSet()) { it.name }) {
            valueFacades.getOrPut(name) { mutableListOf() } += index
        }
    }
    return (methodFacades.keys + valueFacades.keys).distinct().mapNotNull { name ->
        planName(name, pkg, refs, facades, methodFacades[name].orEmpty(), valueFacades[name].orEmpty())
    }
}

context(mapper: KotlinToScala3Mapper)
private fun planName(
    name: NonEmptyString,
    pkg: NonEmptyString?,
    refs: List<FacadeRef>,
    facades: List<Scala3ObjectDef>,
    methodContributors: List<Int>,
    valueContributors: List<Int>,
): CollisionPlan? {
    val contributors = (methodContributors + valueContributors).distinct()
    if (contributors.size < 2) return null

    val ordered = contributors.sortedBy { facades[it].simpleName }
    if (valueContributors.size > 1) {
        for (index in ordered.drop(1)) {
            context(KSourceLocation(refs[index].file.fileName, 0)) {
                mapper.refuse(
                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                    "property",
                    facades[index].fullName dot name,
                    "is declared as a top-level property in more than one file of package $pkg; both getters " +
                        "share the erased JVM signature $name(), which one Scala object cannot hold twice, " +
                        "so " +
                        "$name stays split and selections may not resolve from Scala",
                )
            }
        }
        return null
    }

    val valueFacade = valueContributors.singleOrNull()
    return CollisionPlan(
        name,
        ordered,
        valueFacade,
        valueFacade?.let { getterAliasIfClashing(name, it, methodContributors, facades) },
    )
}

/**
 * A property's getter erases to `name()`, so it coexists with every same-named function overload except one
 * that also takes no arguments. The property is then aliased to its own JVM accessor name (the real getter,
 * or the conventional one for a getter-less @JvmField property, whose facade accessor reads the static field)
 * and both stay.
 */
private fun getterAliasIfClashing(
    name: NonEmptyString,
    valueFacade: Int,
    methodContributors: List<Int>,
    facades: List<Scala3ObjectDef>,
): NonEmptyString? {
    val propertyKey = NES("$name()")
    val clashes = methodContributors.any { index ->
        facades[index].methods.any { it.name == name && it.jvmOverloadKey == propertyKey }
    }
    if (!clashes) return null
    val property = facades[valueFacade].values.single { it.name == name }
    return property.jvmGetterName ?: kotlinGetterName(name)
}

/**
 * Applies every plan in one rebuild per facade and returns the facades that changed, by index. A hosting
 * facade keeps its own members in place and then receives the moved overloads name by name, each name's
 * donors in plan order, which is the member order moving one name at a time produces.
 */
private fun applyCollisionPlans(
    facades: List<Scala3ObjectDef>,
    plans: List<CollisionPlan>,
): Map<Int, Scala3ObjectDef> {
    val moves = FacadeMoves(facades)
    for (plan in plans) moves.record(plan)
    return moves.rebuiltFacades()
}

/**
 * The members each facade of a package loses, gains and re-owns once every [CollisionPlan] is recorded.
 * Every overload of a contributing facade gets its real JVM owner filled in from its origin facade BEFORE it
 * moves -- RuntimeBackingSpec falls back to the OWNING object's own jvmFacadeInternalName when a def's owner
 * is empty, which after a move would resolve to the wrong class.
 */
private class FacadeMoves(private val facades: List<Scala3ObjectDef>) {
    private val methodsByName = facades.map { facade -> facade.methods.groupBy { it.facadeGroupName } }
    private val touched = sortedSetOf<Int>()
    private val ownerBackfilled = List(facades.size) { mutableSetOf<NonEmptyString>() }
    private val leavingMethods = List(facades.size) { mutableSetOf<NonEmptyString>() }
    private val arrivingMethods = List(facades.size) { mutableListOf<Scala3DefDef>() }
    private val aliasedValues = List(facades.size) { mutableMapOf<NonEmptyString, NonEmptyString>() }
    private val leavingValues = List(facades.size) { mutableSetOf<NonEmptyString>() }
    private val arrivingValues = List(facades.size) { mutableListOf<Scala3ValDef>() }

    fun record(plan: CollisionPlan) {
        touched += plan.ordered
        for (index in plan.ordered) ownerBackfilled[index] += plan.name
        for (index in plan.movers) {
            leavingMethods[index] += plan.name
            arrivingMethods[plan.host] +=
                methodsByName[index][plan.name].orEmpty().map { withOwner(it, facades[index]) }
        }
        plan.valueFacade?.let { recordValue(plan, it) }
    }

    private fun recordValue(plan: CollisionPlan, valueFacade: Int) {
        val alias = plan.getterAlias
        if (valueFacade == plan.host) {
            if (alias != null) aliasedValues[valueFacade][plan.name] = alias
            return
        }
        val origin = facades[valueFacade]
        leavingValues[valueFacade] += plan.name
        arrivingValues[plan.host] += origin.values.filter { it.name == plan.name }.map {
            val aliased = if (alias != null) it.copy(targetName = alias) else it
            aliased.copy(jvmOwnerInternalName = aliased.jvmOwnerInternalName ?: origin.jvmFacadeInternalName)
        }
    }

    fun rebuiltFacades(): Map<Int, Scala3ObjectDef> = touched.associateWith { index ->
        val facade = facades[index]
        facade.copy(
            methods = facade.methods
                .filter { it.facadeGroupName !in leavingMethods[index] }
                .map { if (it.facadeGroupName in ownerBackfilled[index]) withOwner(it, facade) else it } +
                arrivingMethods[index],
            values = facade.values
                .map { value -> aliasedValues[index][value.name]?.let { value.copy(targetName = it) } ?: value }
                .filter { it.name !in leavingValues[index] } +
                arrivingValues[index],
        )
    }
}

/** The name a method moves between facades under: the flat method of an inline twin goes wherever the twin goes. */
private val Scala3DefDef.facadeGroupName: NonEmptyString
    get() = if ("\$captured\$" in name.toString()) NES(name.toString().substringBefore("\$captured\$")) else name

private fun withOwner(method: Scala3DefDef, facade: Scala3ObjectDef): Scala3DefDef =
    method.copy(jvmOwnerInternalName = method.jvmOwnerInternalName ?: facade.jvmFacadeInternalName)

/**
 * Scala cannot have a package-level term and a companion object sharing one name: Scala source rejects
 * that pair outright, and when both arrive separately as pre-pickled TASTY, Dotty unions the package
 * facade's own member with the companion module's member into one overloaded term, so a selection like
 * `X.Member` fails to resolve against either side alone. Scala's own idiom for "a factory named like its
 * type" is a companion `apply`, so a same-package top-level function sharing a class's name is re-homed
 * there instead of staying on the file facade. Enum companions are excluded on purpose: the ENUM
 * runtime-backing spec builds no forwarders for its companion, so a relocated `apply` there would
 * compile but have nothing behind it at runtime. A shape that cannot become an ordinary `apply` (an
 * extension receiver or an operator alias)
 * is left exactly where it is and reported, rather than risk emitting a broken companion member.
 */
private val MappedUnit.isCaseClassUnit: Boolean
    get() = (unit as? Scala3ClassAndObjectUnit)?.classDef?.isCase == true

context(mapper: KotlinToScala3Mapper)
internal fun relocateCompanionNamedFactories(perFile: List<MappedFile>): List<MappedUnit> {
    val flat = perFile.flatMap { [file, units] -> units.map { file to it } }
    val result = flat.map { it.second }.toMutableList()

    val companionIndex = flat
        .mapIndexedNotNull { i, [_, mappedUnit] ->
            val unit = mappedUnit.unit
            ifOrNull(
                unit is Scala3ClassAndObjectUnit && !unit.classDef.isEnum && !unit.classDef.isKotlinObject &&
                    !unit.objectDef.isNamespace,
            ) { unit.fullName to i }
        }.toMap()

    val removedIndices = flat.mapIndexedNotNull { i, [file, mappedUnit] ->
        nullable {
            val unit = mappedUnit.unit.asFacadeUnit()
            assume(unit != null)
            val facade = unit.objectDef

            context(KSourceLocation(file.fileName, 0)) {
                val pkg = facade.packageName
                val keptMethods = mutableListOf<Scala3DefDef>()
                for (m in facade.methods) {
                    val targetIndex = companionIndex[pkg dot m.name]
                    when {
                        targetIndex == null -> keptMethods += m

                        m.receiverParam != null || m.synthesis is Scala3OperatorAlias -> {
                            val reason = if (m.receiverParam != null) "extension receiver" else "operator alias"
                            keptMethods += m
                            mapper.refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "function",
                                facade.fullName dot m.name,
                                "shares its name with companion object ${m.name} but cannot be re-homed there as " +
                                    "apply ($reason); it stays a package-level member, so selections through " +
                                    "${m.name} may not resolve from Scala",
                            )
                        }

                        // An inline twin calls its flat sibling on the facade object, which is no longer its
                        // owner once that sibling moves to the companion; it is dropped, not re-homed.
                        m.isInlineTwin -> Unit

                        // A case class's companion is backed by forwarders that cannot rewrite a reified host into its
                        // evidence-taking variant, and the function cannot stay beside the companion either.
                        m.reifiedClassParams.isNotEmpty() && result[targetIndex].isCaseClassUnit -> mapper.refuse(
                            UnsupportedConstruct.REIFIED_TYPE_PARAMETER,
                            "function",
                            facade.fullName dot m.name,
                            "a factory with a reified type parameter named like the case class ${m.name} cannot be " +
                                "re-homed onto its companion as apply; it is skipped",
                        )

                        else -> {
                            val moved = m.copy(
                                name = ScalaRuntimeMemberNames.APPLY,
                                jvmMethodName = m.jvmMethodName ?: m.name,
                                hostSourceName = ifOrNull(m.valueClassMangledHost) { m.name },
                                jvmOwnerInternalName = m.jvmOwnerInternalName ?: facade.jvmFacadeInternalName,
                                jvmOwnerIsStatic = true,
                            )
                            val key = moved.jvmOverloadKey
                            val targetUnit = checkNotNull(result[targetIndex].unit as? Scala3ClassAndObjectUnit) {
                                "companionIndex entry $pkg.${m.name} -> $targetIndex has no objectDef"
                            }
                            val targetObjectDef = targetUnit.objectDef
                            val occupant = targetObjectDef.methods.firstOrNull { it.jvmOverloadKey == key }
                            val relocated = when {
                                occupant == null -> targetObjectDef.methods + moved

                                // A declared overload wins over a default-argument overload of another facade:
                                // Kotlin resolves the call to the one that needs no default.
                                occupant.synthesis is Scala3DefaultForward && moved.synthesis == null ->
                                    targetObjectDef.methods.map { if (it === occupant) moved else it }

                                moved.synthesis is Scala3DefaultForward && occupant.sameScalaCallShape(moved) ->
                                    targetObjectDef.methods

                                else -> {
                                    mapper.refuse(
                                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                        "function",
                                        facade.fullName dot m.name,
                                        "re-homing it onto companion object ${m.name} as apply would produce the " +
                                            "JVM signature $key, which an existing apply already occupies; this " +
                                            "overload is skipped",
                                    )
                                    targetObjectDef.methods
                                }
                            }
                            result[targetIndex] = result[targetIndex].copy(
                                unit = targetUnit.copy(objectDef = targetObjectDef.copy(methods = relocated)),
                            )
                        }
                    }
                }

                // Every top-level property is kept regardless of a companion-name clash (unlike methods,
                // it is never re-homed) -- this is a side-effecting notification pass only, so `continue`
                // was already a no-op skip; the loop is a straight filter-then-notify.
                for ((name) in facade.values) {
                    if (pkg dot name in companionIndex) {
                        mapper.refuse(
                            UnsupportedConstruct.MEMBER_NAME_COLLISION,
                            "property",
                            facade.fullName dot name,
                            "a top-level property shares its name with companion object $name; it stays a " +
                                "package-level member, so selections through $name may not resolve from Scala",
                        )
                    }
                }

                val reducedFacade = facade.copy(methods = keptMethods, values = facade.values)
                result[i] = result[i].copy(unit = unit.copy(objectDef = reducedFacade))
                assume(
                    reducedFacade.methods.isEmpty() && reducedFacade.values.isEmpty() &&
                        reducedFacade.typeAliases.isEmpty(),
                )
                i
            }
        }
    }

    return result.filterIndexed { index, _ -> index !in removedIndices }
}

context(mapper: KotlinToScala3Mapper)
internal fun KFileDecl.toScala3(): List<MappedUnit> = nullable {
    context(KSourceLocation(fileName, 0)) {
        val classUnits = classes
            .asSequence()
            .filter { it.visibility == KVisibility.PUBLIC }
            .flatMap { decl -> decl.mapTopLevelClass(packageName).asSequence() }
            .toList()

        val facadeUnit = ifOrNull(hasTopLevelDeclarations) {
            // File-facade members are JVM STATICS on the real Kotlin host class (measured fact) --
            // ModuleFacadeRuntimeBacking's forwarder must therefore INVOKESTATIC, never GETSTATIC INSTANCE.
            val methods = topLevelFunctions
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .flatMap { it.toScala3(facadeBaseName) }
                .toList()
                .resolveOperatorAliasCollisions(facadeBaseName)
                .resolveValueClassOverloadCollisions(facadeBaseName)
                .resolveDefaultOverloadCollisions(facadeBaseName)

            val values = topLevelProperties
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .mapNotNull { it.toScala3(facadeBaseName) }
                .toList()

            val typeAliases = topLevelTypeAliases.mapNotNull { it.toScala3(packageName) }
            ifOrNull(methods.isNotEmpty() || values.isNotEmpty() || typeAliases.isNotEmpty()) {
                val facadeName = NES($$"$${facadeBaseName}$package")
                val objectDef = Scala3ObjectDef(
                    packageName = packageName,
                    simpleName = facadeName,
                    isSynthetic = true,
                    methods = methods,
                    values = values,
                    typeAliases = typeAliases,
                    jvmFacadeInternalName = jvmFacadeInternalName,
                )
                val unit = Scala3ObjectUnit(
                    packageName = packageName,
                    rootName = facadeName,
                    objectDef = objectDef,
                )
                MappedUnit(unit, kettleMustCreateRootClassFile = true)
            }
        }

        classUnits + listOfNotNull(facadeUnit)
    }
}.orEmpty()

/**
 * A top-level Kotlin `typealias` -> a Scala 3 `type` member of the file's `$package` module. The
 * `$package`-module placement — rather than a third top-level PACKAGE child — is the shape real scalac
 * itself produces, frozen by
 * `TypeAliasGroundTruthTest.PACKAGE_LEVEL_ALIAS_LIVES_IN_PACKAGE_MODULE`.
 *
 * A generic alias keeps its type parameters and the emitter writes it as a type lambda.
 *
 * Returns null (after refusing, with a located diagnostic) for an alias whose TARGET is itself
 * unrepresentable — in which case the underlying [Scala3TypeMapping.unrepresentableReason] (a
 * value-class target, a non-identifier nested reference, ...) is propagated verbatim rather than
 * replaced by a generic "type alias" message, so the diagnostic still names the real cause.
 *
 * Alias CYCLES need no path here: kotlinc's own frontend rejects them before IR
 * (`TypeAliasExtractionTest`).
 *
 * A GENERIC alias is refused unless [KTypeAliasDecl.expandsToPlatformClass]: the emitter writes
 * `LAMBDAtpt` generic aliases, but the mapper gate only admits a target that expands to a Java/metadataless
 * platform class (the jar-local alias-name-preservation case; see `KTypeAbbreviation`); an ordinary
 * generic alias to a Kotlin-compiled target stays refused.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeAliasDecl.toScala3(pkg: NonEmptyString?): Scala3TypeAlias? = nullable {
    context(location) {
        val fullName = pkg dot name
        mapper.refuseAndAbortIfUnrepresentable(target, "type alias", fullName, genericValueClassBridged = true)
        Scala3TypeAlias(name = name, target = target.toScala3(), typeParams = typeParameterNames)
    }
}
