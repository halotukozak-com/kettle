@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.scala3.Scala3CopyOverload
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.ScalaRuntimeMemberNames
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.abort
import dev.kettle.util.assume
import dev.kettle.util.breakable
import dev.kettle.util.nullable

context(mapper: KotlinToScala3Mapper)
internal fun KModule.mapModule(): MappedModule {
    mapper.unsupported.clear()
    mapper.topLevelDeclsByFullName = files.flatMap { it.classes }.associateBy { it.fullName }
    val perFile = files.map { file -> file to file.toScala3() }
    val units = relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))
    return MappedModule(units, mapper.unsupported.toList())
}

/**
 * Scala 3 keeps only one of two same-named toplevel definitions that come from separately pickled
 * `$package` units and silently drops the other, so a call needing the dropped overload's receiver
 * fails; overloads of one name must share one toplevel unit. Every overload of a name declared by
 * several files of one package is therefore moved into the contributing facade whose name sorts first,
 * keeping the real JVM owner of the file it came from, which the runtime-backing forwarder targets.
 * Names that do not collide stay in their own facade. A top-level property sharing such a name moves
 * the same way, because its getter erases to `name()` and so coexists with every function overload
 * except one that also takes no arguments, which is skipped and reported while the property is kept.
 */
context(mapper: KotlinToScala3Mapper)
internal fun mergeCrossFileToplevelCollisions(
    perFile: List<Pair<KFileDecl, List<MappedUnit>>>,
): List<Pair<KFileDecl, List<MappedUnit>>> {
    data class FacadeRef(
        val fileIndex: Int,
        val unitIndex: Int,
        val file: KFileDecl,
        val packageName: NonEmptyString?,
    )

    fun isFacadeUnit(unit: Scala3SourceUnit): Boolean {
        val facade = unit.objectDef
        return unit.classDef == null && facade != null && facade.isSynthetic &&
            facade.simpleName.endsWith($$"$package")
    }

    val facadeRefs = perFile.flatMapIndexed { fileIndex, [file, units] ->
        units.mapIndexedNotNull { unitIndex, (unit) ->
            val facade = unit.objectDef
            ifOrNull(isFacadeUnit(unit) && facade != null) {
                FacadeRef(fileIndex, unitIndex, file, facade.packageName)
            }
        }
    }

    val byPackage = facadeRefs.groupBy { it.packageName }
    if (byPackage.values.none { it.size > 1 }) return perFile

    val working = perFile.map { [_, units] -> units.toMutableList() }

    fun objectDefAt(ref: FacadeRef): Scala3ObjectDef {
        val unit = working[ref.fileIndex][ref.unitIndex].unit
        return checkNotNull(unit.objectDef) {
            "FacadeRef(${ref.fileIndex}, ${ref.unitIndex}) in package ${ref.packageName} no longer has an objectDef"
        }
    }

    fun updateFacade(ref: FacadeRef, newObjectDef: Scala3ObjectDef) {
        val unit = working[ref.fileIndex][ref.unitIndex].unit
        working[ref.fileIndex][ref.unitIndex] =
            working[ref.fileIndex][ref.unitIndex].copy(unit = unit.copy(objectDef = newObjectDef))
    }

    fun resolveNameCollision(
        pkg: NonEmptyString?,
        refs: List<FacadeRef>,
        name: NonEmptyString,
        initialByRef: Map<FacadeRef, Scala3ObjectDef>,
        methodNamesByRef: Map<FacadeRef, List<NonEmptyString>>,
        valueNamesByRef: Map<FacadeRef, Set<NonEmptyString>>,
    ) = breakable {
        fun refuseValueValueCollisions(ordered: List<FacadeRef>, valueContributors: List<FacadeRef>) {
            if (valueContributors.size > 1) {
                for (ref in ordered.drop(1)) {
                    val facade = objectDefAt(ref)
                    context(KSourceLocation(ref.file.fileName, 0)) {
                        mapper.refuse(
                            UnsupportedConstruct.MEMBER_NAME_COLLISION,
                            "property",
                            NES("${facade.fullName}.$name"),
                            "is declared as a top-level property in more than one file of package $pkg; both getters " +
                                "share the erased JVM signature $name(), which one Scala object cannot hold twice, so " +
                                "$name stays split and selections may not resolve from Scala",
                        )
                    }
                }
                abort()
            }
        }

        fun filterErasureClashes(methodContributors: List<FacadeRef>, valueContributors: List<FacadeRef>): FacadeRef? =
            valueContributors.singleOrNull()?.also {
                // A property's getter erases to `name()`, so it coexists with every same-named function
                // overload except one that also takes no arguments; that overload is skipped and the
                // property kept.
                val propertyKey = NES("$name()")
                for (ref in methodContributors) {
                    val facade = objectDefAt(ref)
                    val clashing = facade.methods.filter {
                        it.name == name && it.jvmOverloadKey == propertyKey
                    }
                    if (clashing.isNotEmpty()) {
                        for ((name) in clashing) {
                            context(KSourceLocation(ref.file.fileName, 0)) {
                                mapper.refuse(
                                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                    "function",
                                    NES("${facade.fullName}.$name"),
                                    "takes no arguments, so it has the same erased JVM signature $propertyKey as the getter " +
                                        "of the top-level property $name in package $pkg; one Scala object cannot hold two " +
                                        "members with one erased signature, so this overload is skipped and the property is kept",
                                )
                            }
                        }
                        updateFacade(
                            ref,
                            facade.copy(
                                methods = facade.methods.filterNot {
                                    it.name == name && it.jvmOverloadKey == propertyKey
                                },
                            ),
                        )
                    }
                }
            }

        // Fill in every contributing def's real JVM owner from its own origin facade BEFORE any
        // move -- RuntimeBackingSpec falls back to the OWNING object's own jvmFacadeInternalName
        // when a def's owner is empty, which after a move would resolve to the wrong class.
        fun backfillOwnership(ordered: List<FacadeRef>) {
            for (ref in ordered) {
                val facade = objectDefAt(ref)
                val updatedMethods = facade.methods.map { m ->
                    if (m.name == name) {
                        m.copy(jvmOwnerInternalName = m.jvmOwnerInternalName ?: facade.jvmFacadeInternalName)
                    } else {
                        m
                    }
                }
                updateFacade(ref, facade.copy(methods = updatedMethods))
            }
        }

        fun keptMovingMethods(
            ref: FacadeRef,
            originFacade: Scala3ObjectDef,
            moving: List<Scala3DefDef>,
            seen: MutableSet<NonEmptyString>,
        ): List<Scala3DefDef> = buildList {
            for (def in moving) {
                val key = def.jvmOverloadKey
                if (!seen.add(key)) {
                    context(KSourceLocation(ref.file.fileName, 0)) {
                        mapper.refuse(
                            UnsupportedConstruct.MEMBER_NAME_COLLISION,
                            "function",
                            NES("${originFacade.fullName}.${def.name}"),
                            "is declared in another file of package $pkg with the same erased " +
                                "JVM signature $key; Scala 3 cannot hold both in one package, so " +
                                "this copy is skipped",
                        )
                    }
                } else {
                    this += def
                }
            }
        }

        fun migrateMethods(hostRef: FacadeRef, nonHostRefs: List<FacadeRef>) {
            var hostFacade = objectDefAt(hostRef)
            val seen = hostFacade.methods.filter { it.name == name }.mapTo(mutableSetOf()) { it.jvmOverloadKey }

            for (ref in nonHostRefs) {
                val originFacade = objectDefAt(ref)
                val moving = originFacade.methods.filter { it.name == name }
                if (moving.isNotEmpty()) {
                    updateFacade(ref, originFacade.copy(methods = originFacade.methods.filterNot { it.name == name }))

                    val keptMoving = keptMovingMethods(ref, originFacade, moving, seen)
                    hostFacade = hostFacade.copy(methods = hostFacade.methods + keptMoving)
                }
            }
            updateFacade(hostRef, hostFacade)
        }

        fun migrateValue(valueRef: FacadeRef?, hostRef: FacadeRef) {
            if (valueRef != null && valueRef != hostRef) {
                val origin = objectDefAt(valueRef)
                val movingValues = origin.values.asSequence().filter { it.name == name }.map {
                    it.copy(jvmOwnerInternalName = it.jvmOwnerInternalName ?: origin.jvmFacadeInternalName)
                }
                updateFacade(valueRef, origin.copy(values = origin.values.filterNot { it.name == name }))
                val host = objectDefAt(hostRef)
                updateFacade(hostRef, host.copy(values = host.values + movingValues))
            }
        }

        val methodContributors = refs.filter { name in methodNamesByRef.getValue(it) }
        val valueContributors = refs.filter { name in valueNamesByRef.getValue(it) }
        val contributors = (methodContributors + valueContributors).distinct()
        assume(contributors.size >= 2)

        val ordered = contributors.sortedBy { initialByRef.getValue(it).simpleName }

        refuseValueValueCollisions(ordered, valueContributors)
        val valueRef = filterErasureClashes(methodContributors, valueContributors)

        val hostRef = ordered.first()
        val nonHostRefs = ordered.drop(1)

        backfillOwnership(ordered)
        migrateMethods(hostRef, nonHostRefs)
        migrateValue(valueRef, hostRef)
    }

    fun resolveCollisionsInPackage(pkg: NonEmptyString?, refs: List<FacadeRef>) {
        if (refs.size < 2) return

        val initialByRef = refs.associateWith { objectDefAt(it) }
        val methodNamesByRef = refs.associateWith { ref ->
            initialByRef
                .getValue(ref)
                .methods
                .map { it.name }
                .distinct()
        }
        val valueNamesByRef = refs.associateWith { ref ->
            initialByRef
                .getValue(ref)
                .values
                .map { it.name }
                .toSet()
        }
        val allNames = (methodNamesByRef.values.flatten() + valueNamesByRef.values.flatten()).distinct()

        for (name in allNames) {
            resolveNameCollision(pkg, refs, name, initialByRef, methodNamesByRef, valueNamesByRef)
        }
    }

    for ([pkg, refs] in byPackage) {
        resolveCollisionsInPackage(pkg, refs)
    }

    return perFile.mapIndexed { fileIndex, [file, _] ->
        file to working[fileIndex].filter { mappedUnit ->
            val unit = mappedUnit.unit
            if (!isFacadeUnit(unit)) {
                true
            } else {
                val facade = checkNotNull(unit.objectDef) { "isFacadeUnit($unit) was true but objectDef is null" }
                facade.methods.isNotEmpty() || facade.values.isNotEmpty() || facade.typeAliases.isNotEmpty()
            }
        }
    }
}

/**
 * Scala cannot have a package-level term and a companion object sharing one name: Scala source rejects
 * that pair outright, and when both arrive separately as pre-pickled TASTY, Dotty unions the package
 * facade's own member with the companion module's member into one overloaded term, so a selection like
 * `X.Member` fails to resolve against either side alone. Scala's own idiom for "a factory named like its
 * type" is a companion `apply`, so a same-package top-level function sharing a class's name is re-homed
 * there instead of staying on the file facade. Enum companions are excluded on purpose: the ENUM
 * runtime-backing spec builds no forwarders for its companion, so a relocated `apply` there would
 * compile but have nothing behind it at runtime. A shape that cannot become an ordinary `apply` (an
 * extension receiver, context parameters, suspend, an operator alias, or a value-class-mangled default)
 * is left exactly where it is and reported, rather than risk emitting a broken companion member.
 */
context(mapper: KotlinToScala3Mapper)
internal fun relocateCompanionNamedFactories(perFile: List<Pair<KFileDecl, List<MappedUnit>>>): List<MappedUnit> {
    val flat = perFile.flatMap { [file, units] -> units.map { file to it } }
    val result = flat.map { it.second }.toMutableList()

    val companionIndex = flat
        .mapIndexedNotNull { i, [_, mappedUnit] ->
            val unit = mappedUnit.unit
            val classDef = unit.classDef
            ifOrNull(classDef != null && unit.objectDef != null && !classDef.isEnum) { unit.fullName to i }
        }.toMap()

    val removedIndices = flat.mapIndexedNotNull { i, [file, mappedUnit] ->
        nullable {
            val unit = mappedUnit.unit
            val facade = unit.objectDef
            val isFacade = unit.classDef == null && facade != null && facade.isSynthetic &&
                facade.simpleName.endsWith($$"$package")

            assume(isFacade)

            context(KSourceLocation(file.fileName, 0)) {
                val pkg = facade.packageName
                val keptMethods = mutableListOf<Scala3DefDef>()
                for (m in facade.methods) {
                    val targetIndex = companionIndex[NES("$pkg.${m.name}")]
                    when {
                        targetIndex == null -> {
                            keptMethods += m
                        }

                        m.receiverParam != null || m.contextParams.isNotEmpty() || m.suspendClause != null ||
                            m.synthesis is Scala3OperatorAlias ||
                            m.synthesis is Scala3CopyOverload ||
                            (m.valueClassMangledHost && m.synthesis is Scala3DefaultForward)
                            -> {
                            val reason = when {
                                m.receiverParam != null -> "extension receiver"
                                m.contextParams.isNotEmpty() -> "context parameters"
                                m.suspendClause != null -> "suspend"
                                m.synthesis is Scala3OperatorAlias -> "operator alias"
                                m.valueClassMangledHost && m.synthesis is Scala3DefaultForward -> "value-class mangled default"
                                else -> "synthesized copy overload"
                            }
                            keptMethods += m
                            mapper.refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "function",
                                NES("${facade.fullName}.${m.name}"),
                                "shares its name with companion object ${m.name} but cannot be re-homed there as " +
                                    "apply ($reason); it stays a package-level member, so selections through " +
                                    "${m.name} may not resolve from Scala",
                            )
                        }

                        else -> {
                            val moved = m.copy(
                                name = ScalaRuntimeMemberNames.APPLY,
                                jvmMethodName = m.jvmMethodName ?: m.name,
                                jvmOwnerInternalName = m.jvmOwnerInternalName ?: facade.jvmFacadeInternalName,
                                jvmOwnerIsStatic = true,
                            )
                            val key = moved.jvmOverloadKey
                            val targetUnit = result[targetIndex].unit
                            val targetObjectDef = checkNotNull(targetUnit.objectDef) {
                                "companionIndex entry $pkg.${m.name} -> $targetIndex has no objectDef"
                            }
                            if (targetObjectDef.methods.any { it.jvmOverloadKey == key }) {
                                mapper.refuse(
                                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                    "function",
                                    NES("${facade.fullName}.${m.name}"),
                                    "re-homing it onto companion object ${m.name} as apply would produce the JVM " +
                                        "signature $key, which an existing apply already occupies; this overload is " +
                                        "skipped",
                                )
                            } else {
                                result[targetIndex] = result[targetIndex].copy(
                                    unit = targetUnit.copy(
                                        objectDef = targetObjectDef.copy(methods = targetObjectDef.methods + moved),
                                    ),
                                )
                            }
                        }
                    }
                }

                // Every top-level property is kept regardless of a companion-name clash (unlike methods,
                // it is never re-homed) -- this is a side-effecting notification pass only, so `continue`
                // was already a no-op skip; the loop is a straight filter-then-notify.
                for ((name) in facade.values) {
                    if (NES("$pkg.$name") in companionIndex) {
                        mapper.refuse(
                            UnsupportedConstruct.MEMBER_NAME_COLLISION,
                            "property",
                            NES("${facade.fullName}.$name"),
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
        // Kotlin's default (unnamed) package has no measured TASTY shape — every fixture measured
        // pickles a named `TERMREFpkg`, and `NameTableWriter.qualified` rejects a blank dotted name outright.
        // Skip with a diagnostic rather than let the pickler crash and take the whole Kotlin build down with
        // it; a real Kotlin/Scala interop target is expected to declare a package in practice.
        if (packageName == null) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.UNNAMED_PACKAGE,
                "file",
                fileName,
                "declarations in the default (unnamed) package have no representable TASTY shape",
            )
        }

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
                val unit = Scala3SourceUnit(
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
 * Returns null (after refusing, with a located diagnostic) for the cases not supported here:
 * a GENERIC alias, which needs a Scala 3 type lambda (`LAMBDAtpt`, unmeasured TASTY shape), and an
 * alias whose TARGET is itself unrepresentable — in which case the underlying
 * [Scala3TypeMapping.unrepresentableReason] (a value-class target, a non-identifier nested reference,
 * a higher-kinded target, ...) is propagated verbatim rather than replaced by a generic "type alias"
 * message, so the diagnostic still names the real cause.
 *
 * Alias CYCLES need no path here: kotlinc's own frontend rejects them before IR
 * (`TypeAliasExtractionTest`).
 *
 * A GENERIC alias is refused unless [KTypeAliasDecl.expandsToPlatformClass] -- Kettle has measured the
 * generic-alias TASTY shape (`LAMBDAtpt`) only for a target that expands to a Java/metadataless
 * platform class (the jar-local alias-name-preservation case; see `KTypeAbbreviation`); an ordinary
 * generic alias to a Kotlin-compiled target stays refused exactly as before.
 */
context(mapper: KotlinToScala3Mapper)
internal fun KTypeAliasDecl.toScala3(pkg: NonEmptyString?): Scala3TypeAlias? = nullable {
    context(location) {
        val fullName = NES("$pkg.$name")
        if (typeParameterNames.isNotEmpty() && !expandsToPlatformClass) {
            mapper.refuseAndAbort(
                UnsupportedConstruct.TYPE_ALIAS,
                "type alias",
                fullName,
                "a generic type alias needs a Scala 3 type lambda (LAMBDAtpt), whose TASTY shape Kettle has not measured",
            )
        }
        mapper.refuseAndAbortIfUnrepresentable(target, "type alias", fullName)
        Scala3TypeAlias(name = name, target = target.toScala3(), typeParams = typeParameterNames)
    }
}
