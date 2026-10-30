package dev.kettle.mapper

import dev.kettle.mapper.Scala3TypeMapping.isKotlinFunctionType
import dev.kettle.mapper.Scala3TypeMapping.toScala3
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPropertyDecl
import dev.kettle.model.intermediate.KSealedSubclass
import dev.kettle.model.intermediate.KSourceLocation
import dev.kettle.model.intermediate.KTypeAliasDecl
import dev.kettle.model.intermediate.KTypeParam
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KVariance
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.intermediate.UnsupportedConstruct
import dev.kettle.model.intermediate.UnsupportedFeature
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.JvmErasure
import dev.kettle.model.scala3.Scala3CaseClass
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3ClassKind
import dev.kettle.model.scala3.Scala3CopyOverload
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3DefaultForward
import dev.kettle.model.scala3.Scala3EnumRoot
import dev.kettle.model.scala3.Scala3ObjectDef
import dev.kettle.model.scala3.Scala3OperatorAlias
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3PlainClass
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3Trait
import dev.kettle.model.scala3.Scala3TypeAlias
import dev.kettle.model.scala3.Scala3TypeParam
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValDef
import dev.kettle.model.scala3.Scala3ValueClassConstructor
import dev.kettle.model.scala3.Scala3ValueClassRoot
import dev.kettle.model.scala3.Scala3Variance
import dev.kettle.model.scala3.SuspendClause
import dev.kettle.util.BreakContext
import dev.kettle.util.Name
import dev.kettle.util.abort
import dev.kettle.util.assume
import dev.kettle.util.ifOrNull
import dev.kettle.util.nn
import dev.kettle.util.nullable
import dev.kettle.util.onNull
import dev.kettle.util.reason
import dev.kettle.util.success
import dev.kettle.util.toNonEmpty

/**
 * One Scala 3 source unit plus what the emitter needs to know about its class files.
 *
 * [kettleMustCreateRootClassFile] is true only for the `<FileBase>$package` facade: kotlinc emits
 * `TopsKt.class` and never `Tops$package.class`, so Kettle has to author that carrier itself. For every
 * other unit kotlinc produces a class file whose name already matches [Scala3SourceUnit.rootName], which
 * the emitter patches with the TASTY attribute rather than replacing.
 */
data class MappedUnit(val unit: Scala3SourceUnit, val kettleMustCreateRootClassFile: Boolean)

/**
 * Everything one Kotlin module maps to, plus every declaration that could not be mapped.
 *
 * [unsupported] exists so an unsupported declaration is DIAGNOSABLE — a category, a declaration
 * identity, a source location, and a reason — rather than a bare string. The compiler plugin reports each
 * rendered line as a warning. Non-public declarations are omitted without a diagnostic: they are
 * intentionally not part of the exported API surface.
 */
data class MappedModule(val units: List<MappedUnit>, val unsupported: List<UnsupportedFeature>) {
    /** Backward-compatible rendered diagnostics; existing callers read this and are unaffected. */
    val diagnostics: List<String> get() = unsupported.map { it.render() }
}

/** Fresh [KotlinToScala3Mapper] instance per call -- [KotlinToScala3Mapper.unsupported]/
 * [KotlinToScala3Mapper.topLevelDeclsByFullName] are per-mapping-run state, never shared across calls or
 * callers. */
fun KModule.mapped(): MappedModule = with(KotlinToScala3Mapper()) { this@mapped.mapModule() }

/**
 * Turns the language-neutral [KModule] the IR extractor produces into the [Scala3SourceUnit] values the
 * TASTY pickler consumes. This is the seam the pipeline's module boundary is built around.
 *
 * Kotlin's and Scala 3's shapes are close enough at this feature tier that most of this is structural
 * re-labelling; the real work is the variance flag, the class/trait/object split, companion renaming, the
 * `$package` facade, and refusing anything `Scala3TreePickler` cannot pickle. Nothing here knows about
 * Kotlin IR or about TASTY tag numbers.
 *
 * Data classes and enum classes are where the work stops being relabelling: [CaseClassSynthesis] invents
 * the Scala 3 case-class member set (`copy`/`equals`/`hashCode`/`productN`/`unapply`/...) fresh from a data
 * class's primary-constructor parameters, and [EnumSynthesis] invents the enum root/companion shape
 * (`@Child` annotations, case vals, `values`/`valueOf`/`fromOrdinal`/`ordinal`, `Mirror.Sum`) fresh from an
 * enum class's entries — Kotlin's own synthetic members are never reused.
 *
 * [SealedHierarchySynthesis] is applied uniformly to a sealed root AND to an intermediate sealed node (no
 * root-detection anywhere): a Kotlin sealed class/interface maps to a Scala 3 `sealed trait`/`sealed
 * abstract class` carrying one `@Child` per direct subclass, UNLESS any subclass cannot itself be emitted
 * — nested inside another class body, or otherwise unrepresentable — in which case the hierarchy is
 * emitted as an ordinary open type with a diagnostic, rather than risk a Scala 3 consumer trusting a
 * false-safe exhaustive `match`.
 *
 * Every refusal is recorded through [refuse] as a categorised, located [UnsupportedFeature] rather than a
 * free-text string — the reusable, NOT-Arrow-specific "skip with warning, never abort the module" registry.
 * Behaviour is unchanged: `mapNotNull`-and-continue is still what skips one declaration and lets the rest
 * of the module emit; this only makes WHY diagnosable.
 */
class KotlinToScala3Mapper {
    private companion object {
        /**
         * Operator alias table: Kotlin `operator` function name -> the Scala 3 method name a caller needs
         * to invoke via operator/indexing syntax. Measured by javap (real kotlinc 2.4.0): the compiled JVM
         * method name for an `operator fun` is ALWAYS the plain Kotlin name (`plus`, `get`, `invoke`, ...) --
         * `operator` never mangles the bytecode name. Scala 3 instead dispatches purely on the METHOD NAME:
         * a SYMBOLIC name (`+`, `-`, ...) for infix/prefix operator syntax, or the fixed names `apply`/
         * `update` for indexing/call syntax (`a(i)`, `a(i) = v`, `a(x)`). Unary operators use Scala's own
         * `unary_X` convention, distinct from infix `X`.
         */
        val OPERATOR_ALIAS_MAP: Map<String, String> = mapOf(
            "plus" to "+",
            "minus" to "-",
            "times" to "*",
            "div" to "/",
            "rem" to "%",
            "unaryPlus" to "unary_+",
            "unaryMinus" to "unary_-",
            "not" to "unary_!",
            "get" to "apply",
            "invoke" to "apply",
            "set" to "update",
        )

        /**
         * A repeated parameter's forwarder adapter rebuilds a real JVM array from a `Seq` via `ANEWARRAY`,
         * which only builds REFERENCE arrays. A primitive-element vararg (`vararg xs: Int`, erasing through
         * `kotlin.IntArray` to `scala.Array[scala.Int]`) is refused rather than mis-emitted -- it would need
         * `NEWARRAY` plus unmeasured primitive-aware `copyToArray` behaviour, out of scope for the concrete
         * REFERENCE-element case this handles.
         */
        val SCALA_PRIMITIVE_NAMES: Set<String> =
            setOf("Int", "Long", "Short", "Byte", "Boolean", "Char", "Float", "Double", "Unit")

        /**
         * Caps the omittable-subset overloads synthesized per function or constructor at either
         * enumeration site. Over the cap, the shipped trailing-suffix-plus-single-drop set is kept
         * unchanged, so a pathological signature never gains new overloads or new diagnostics.
         */
        const val MAX_DEFAULT_SUBSET_CANDIDATES: Int = 64
    }

    private val unsupported = mutableListOf<UnsupportedFeature>()

    /** Dot-qualified names (e.g. `"pkg.Outer.E"`) of nested `object`/`enum class` declarations already
     * refused as structurally unrepresentable, populated as a side effect of that refusal loop below.
     * Consulted by [refuseAndAbortIfUnrepresentable] so any OTHER declaration referencing an already-refused
     * nested type is refused too, instead of silently carrying a dangling reference to a type that was never
     * written anywhere. */
    private val refusedNestedTypeNames = mutableSetOf<String>()

    /** Every top-level class in the module being mapped, keyed by [KClassDecl.fullName] — built once per
     * [mapModule] call so [sealedChildMappingFailureReason] can look up a sealed subclass's own declaration,
     * which may live in a different file than its sealed parent. */
    private var topLevelDeclsByFullName: Map<String, KClassDecl> = emptyMap()

    internal fun KModule.mapModule(): MappedModule {
        unsupported.clear()
        topLevelDeclsByFullName = files.flatMap { it.classes }.associateBy { it.fullName }
        val perFile = files.map { file -> file to file.map() }
        val units = relocateCompanionNamedFactories(mergeCrossFileToplevelCollisions(perFile))
        return MappedModule(units, unsupported.toList())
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
    private fun mergeCrossFileToplevelCollisions(
        perFile: List<Pair<KFileDecl, List<MappedUnit>>>,
    ): List<Pair<KFileDecl, List<MappedUnit>>> {
        data class FacadeRef(
            val fileIndex: Int,
            val unitIndex: Int,
            val file: KFileDecl,
        )

        fun isFacadeUnit(unit: Scala3SourceUnit): Boolean {
            val facade = unit.objectDef
            return unit.classDef == null && facade != null && facade.isSynthetic &&
                facade.simpleName.endsWith($$"$package")
        }

        val facadeRefs = perFile.flatMapIndexed { fileIndex, (file, units) ->
            units.mapIndexedNotNull { unitIndex, (unit) ->
                ifOrNull(isFacadeUnit(unit)) {
                    FacadeRef(fileIndex, unitIndex, file)
                }
            }
        }

        val byPackage = facadeRefs.groupBy {
            perFile[it.fileIndex]
                .second[it.unitIndex]
                .unit.objectDef!!
                .packageName
        }
        if (byPackage.values.none { it.size > 1 }) return perFile

        val working = perFile.map { (_, units) -> units.toMutableList() }

        fun objectDefAt(ref: FacadeRef): Scala3ObjectDef = working[ref.fileIndex][ref.unitIndex].unit.objectDef!!

        fun updateFacade(ref: FacadeRef, newObjectDef: Scala3ObjectDef) {
            val unit = working[ref.fileIndex][ref.unitIndex].unit
            working[ref.fileIndex][ref.unitIndex] =
                working[ref.fileIndex][ref.unitIndex].copy(unit = unit.copy(objectDef = newObjectDef))
        }

        fun processNameCollision(
            pkg: String,
            refs: List<FacadeRef>,
            name: String,
            initialByRef: Map<FacadeRef, Scala3ObjectDef>,
            methodNamesByRef: Map<FacadeRef, List<String>>,
            valueNamesByRef: Map<FacadeRef, Set<String>>,
        ) {
            val methodContributors = refs.filter { name in methodNamesByRef.getValue(it) }
            val valueContributors = refs.filter { name in valueNamesByRef.getValue(it) }
            val contributors = (methodContributors + valueContributors).distinct()
            if (contributors.size < 2) return

            val ordered = contributors.sortedBy { initialByRef.getValue(it).simpleName }

            if (valueContributors.size > 1) {
                for (ref in ordered.drop(1)) {
                    val facade = objectDefAt(ref)
                    context(KSourceLocation(ref.file.fileName, 0)) {
                        refuse(
                            UnsupportedConstruct.MEMBER_NAME_COLLISION,
                            "property",
                            "$pkg.${facade.simpleName}.$name",
                            "is declared as a top-level property in more than one file of package $pkg; both getters " +
                                "share the erased JVM signature $name(), which one Scala object cannot hold twice, so " +
                                "$name stays split and selections may not resolve from Scala",
                        )
                    }
                }
                return
            }
            val valueRef = valueContributors.singleOrNull()
            if (valueRef != null) {
                // A property's getter erases to `name()`, so it coexists with every same-named function
                // overload except one that also takes no arguments; that overload is skipped and the
                // property kept.
                val propertyKey = "$name()"
                for (ref in methodContributors) {
                    val facade = objectDefAt(ref)
                    val clashing = facade.methods.filter {
                        it.name == name && jvmOverloadKey(it) == propertyKey
                    }
                    if (clashing.isNotEmpty()) {
                        for ((name1) in clashing) {
                            context(KSourceLocation(ref.file.fileName, 0)) {
                                refuse(
                                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                    "function",
                                    "$pkg.${facade.simpleName}.$name1",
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
                                    it.name == name && jvmOverloadKey(it) == propertyKey
                                },
                            ),
                        )
                    }
                }
            }

            val hostRef = ordered.first()
            val nonHostRefs = ordered.drop(1)

            // Fill in every contributing def's real JVM owner from its own origin facade BEFORE any
            // move -- RuntimeBackingSpec falls back to the OWNING object's own jvmFacadeInternalName
            // when a def's owner is empty, which after a move would resolve to the wrong class.
            for (ref in ordered) {
                val facade = objectDefAt(ref)
                val updatedMethods = facade.methods.map { m ->
                    if (m.name == name) {
                        m.copy(
                            jvmOwnerInternalName = m.jvmOwnerInternalName.ifEmpty { facade.jvmFacadeInternalName },
                        )
                    } else {
                        m
                    }
                }
                updateFacade(ref, facade.copy(methods = updatedMethods))
            }

            var hostFacade = objectDefAt(hostRef)
            val seen = hostFacade.methods.filter { it.name == name }.mapTo(
                mutableSetOf(),
            ) { jvmOverloadKey(it) }

            for (ref in nonHostRefs) {
                val originFacade = objectDefAt(ref)
                val moving = originFacade.methods.filter { it.name == name }
                if (moving.isNotEmpty()) {
                    updateFacade(ref, originFacade.copy(methods = originFacade.methods.filterNot { it.name == name }))

                    val keptMoving = mutableListOf<Scala3DefDef>()
                    for (def in moving) {
                        val key = jvmOverloadKey(def)
                        if (key in seen) {
                            context(KSourceLocation(ref.file.fileName, 0)) {
                                refuse(
                                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                    "function",
                                    "$pkg.${originFacade.simpleName}.${def.name}",
                                    "is declared in another file of package $pkg with the same erased " +
                                        "JVM signature $key; Scala 3 cannot hold both in one package, so " +
                                        "this copy is skipped",
                                )
                            }
                        } else {
                            seen += key
                            keptMoving += def
                        }
                    }
                    hostFacade = hostFacade.copy(methods = hostFacade.methods + keptMoving)
                }
            }
            updateFacade(hostRef, hostFacade)

            if (valueRef != null && valueRef != hostRef) {
                val origin = objectDefAt(valueRef)
                val movingValues = origin.values.asSequence().filter { it.name == name }.map {
                    it.copy(
                        jvmOwnerInternalName = it.jvmOwnerInternalName.ifEmpty { origin.jvmFacadeInternalName },
                    )
                }
                updateFacade(valueRef, origin.copy(values = origin.values.filterNot { it.name == name }))
                val host = objectDefAt(hostRef)
                updateFacade(hostRef, host.copy(values = host.values + movingValues))
            }
        }

        fun processPackage(pkg: String, refs: List<FacadeRef>) {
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
                processNameCollision(pkg, refs, name, initialByRef, methodNamesByRef, valueNamesByRef)
            }
        }

        for ((pkg, refs) in byPackage) {
            processPackage(pkg, refs)
        }

        return perFile.mapIndexed { fileIndex, (file, _) ->
            file to working[fileIndex].filter { mappedUnit ->
                val objectDef = mappedUnit.unit.objectDef
                !isFacadeUnit(mappedUnit.unit) || objectDef!!.methods.isNotEmpty() || objectDef.values.isNotEmpty() ||
                    objectDef.typeAliases.isNotEmpty()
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
    private fun relocateCompanionNamedFactories(perFile: List<Pair<KFileDecl, List<MappedUnit>>>): List<MappedUnit> {
        val flat = perFile.flatMap { (file, units) -> units.map { file to it } }
        val result = flat.map { it.second }.toMutableList()

        val companionIndex = flat
            .mapIndexedNotNull { i, (_, mappedUnit) ->
                val unit = mappedUnit.unit
                val classDef = unit.classDef
                ifOrNull(classDef != null && unit.objectDef != null && !classDef.isEnum) {
                    unit.fullName to i
                }
            }.toMap()

        val removedIndices = flat.mapIndexedNotNull { i, (file, mappedUnit) ->
            val unit = mappedUnit.unit
            val facade = unit.objectDef
            val isFacade = unit.classDef == null && facade != null && facade.isSynthetic &&
                facade.simpleName.endsWith($$"$package")

            ifOrNull(isFacade) {
                context(KSourceLocation(file.fileName, 0)) {
                    val pkg = facade.packageName
                    val keptMethods = mutableListOf<Scala3DefDef>()
                    for (m in facade.methods) {
                        val targetIndex = companionIndex["$pkg.${m.name}"]
                        if (targetIndex == null) {
                            keptMethods += m
                            continue
                        }

                        val eligible =
                            m.receiverParam == null && m.contextParams.isEmpty() && m.suspendClause == null &&
                                m.synthesis !is Scala3OperatorAlias && m.synthesis !is Scala3CopyOverload &&
                                !(m.valueClassMangledHost && m.synthesis is Scala3DefaultForward)
                        if (!eligible) {
                            val reason = when {
                                m.receiverParam != null -> "extension receiver"
                                m.contextParams.isNotEmpty() -> "context parameters"
                                m.suspendClause != null -> "suspend"
                                m.synthesis is Scala3OperatorAlias -> "operator alias"
                                m.valueClassMangledHost && m.synthesis is Scala3DefaultForward -> "value-class mangled default"
                                else -> "synthesized copy overload"
                            }
                            keptMethods += m
                            refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "function",
                                "$pkg.${facade.simpleName}.${m.name}",
                                "shares its name with companion object ${m.name} but cannot be re-homed there as " +
                                    "apply ($reason); it stays a package-level member, so selections through " +
                                    "${m.name} may not resolve from Scala",
                            )
                            continue
                        }

                        val moved = m.copy(
                            name = "apply",
                            jvmMethodName = m.jvmMethodName ?: m.name,
                            jvmOwnerInternalName = m.jvmOwnerInternalName.ifEmpty { facade.jvmFacadeInternalName },
                            jvmOwnerIsStatic = true,
                        )
                        val key = jvmOverloadKey(moved)
                        val targetUnit = result[targetIndex].unit
                        val targetObjectDef = targetUnit.objectDef!!
                        if (targetObjectDef.methods.any { jvmOverloadKey(it) == key }) {
                            refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "function",
                                "$pkg.${facade.simpleName}.${m.name}",
                                "re-homing it onto companion object ${m.name} as apply would produce the JVM " +
                                    "signature $key, which an existing apply already occupies; this overload is " +
                                    "skipped",
                            )
                            continue
                        }

                        result[targetIndex] = result[targetIndex].copy(
                            unit = targetUnit.copy(
                                objectDef = targetObjectDef.copy(methods = targetObjectDef.methods + moved),
                            ),
                        )
                    }

                    // Every top-level property is kept regardless of a companion-name clash (unlike methods,
                    // it is never re-homed) -- this is a side-effecting notification pass only, so `continue`
                    // was already a no-op skip; the loop is a straight filter-then-notify.
                    for ((name) in facade.values) {
                        if (companionIndex["$pkg.$name"] != null) {
                            refuse(
                                UnsupportedConstruct.MEMBER_NAME_COLLISION,
                                "property",
                                "$pkg.${facade.simpleName}.$name",
                                "a top-level property shares its name with companion object $name; it stays a " +
                                    "package-level member, so selections through $name may not resolve from Scala",
                            )
                        }
                    }

                    val reducedFacade = facade.copy(methods = keptMethods, values = facade.values)
                    result[i] = result[i].copy(unit = unit.copy(objectDef = reducedFacade))
                    ifOrNull(
                        reducedFacade.methods.isEmpty() && reducedFacade.values.isEmpty() &&
                            reducedFacade.typeAliases.isEmpty(),
                    ) {
                        i
                    }
                }
            }
        }

        return result.filterIndexed { index, _ -> index !in removedIndices }
    }

    private fun KFileDecl.map(): List<MappedUnit> = nullable {
        context(KSourceLocation(fileName, 0)) {
            // Kotlin's default (unnamed) package has no measured TASTY shape — every fixture measured
            // pickles a named `TERMREFpkg`, and `NameTableWriter.qualified` rejects a blank dotted name outright.
            // Skip with a diagnostic rather than let the pickler crash and take the whole Kotlin build down with
            // it; a real Kotlin/Scala interop target is expected to declare a package in practice.
            if (packageName.isBlank()) {
                refuseAndAbort(
                    UnsupportedConstruct.UNNAMED_PACKAGE,
                    "file",
                    fileName.value,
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
                    .flatMap { it.map(facadeBaseName) }
                    .toList()
                    .resolveOperatorAliasCollisions(facadeBaseName)
                    .resolveDefaultOverloadCollisions(facadeBaseName)

                val values = topLevelProperties
                    .asSequence()
                    .filter { it.visibility == KVisibility.PUBLIC }
                    .mapNotNull { it.map(facadeBaseName) }
                    .toList()

                val typeAliases = topLevelTypeAliases.mapNotNull { it.map(packageName) }
                ifOrNull(methods.isNotEmpty() || values.isNotEmpty() || typeAliases.isNotEmpty()) {
                    val facadeName = $$"$${facadeBaseName}$package"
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
    private fun KTypeAliasDecl.map(pkg: String): Scala3TypeAlias? = nullable {
        context(location) {
            val fullName = "$pkg.$name"
            if (typeParameterNames.isNotEmpty() && !expandsToPlatformClass) {
                refuseAndAbort(
                    UnsupportedConstruct.TYPE_ALIAS,
                    "type alias",
                    fullName,
                    "a generic type alias needs a Scala 3 type lambda (LAMBDAtpt), whose TASTY shape Kettle has not measured",
                )
            }
            refuseAndAbortIfUnrepresentable(target, "type alias", fullName, UnsupportedConstruct.TYPE_ALIAS)
            Scala3TypeAlias(name = name, target = target.toScala3(), typeParams = typeParameterNames)
        }
    }

    /**
     * Why Kettle refuses this `inner class`, or null if it is the single-level case that's supported.
     * Ordered most-specific-first so the diagnostic names the real cause, never a generic "inner class"
     * message. Every branch here corresponds to a deliberately-deferred (v2+) inner-class shape, or to a
     * hazard measured against real Scala 3 tooling.
     */
    private fun innerRefusalReason(owner: KClassDecl, inner: KClassDecl): String? = when {
        // Every isOuterGeneric inner class is promoted (promoteOuterTypeParams, called in
        // mapTopLevelClass BEFORE this refusal pass) before it ever reaches here, so this only guards the
        // structurally-impossible case where an isInner class's own outer-ctor-param-first invariant did
        // not hold -- mirrors mapClassDef's isValueClass backstop.
        inner.isOuterGeneric && inner.primaryConstructorParams.isEmpty() -> {
            "an inner class of a generic outer is missing its folded outer constructor parameter, so the " +
                "outer's captured type parameters could not be promoted onto its own declared list"
        }

        inner.isData -> {
            "an inner `data class` would expose the folded-in outer instance as a data component of the " +
                "synthesized copy/componentN/Mirror surface; not representable"
        }

        owner.isCompanion || owner.kind == KDeclKind.OBJECT -> {
            "an inner class declared inside a companion object or an `object` is not supported"
        }

        inner.nested.any { it.isInner } -> {
            "a multi-level nested inner class (Outer.Middle.Inner) is not supported; only single-level is"
        }

        else -> {
            null
        }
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
    private fun promoteOuterTypeParams(owner: KClassDecl, inner: KClassDecl): KClassDecl {
        if (owner.typeParameters.isEmpty()) return inner

        val innerOwnNames = inner.typeParameters.map { it.name }.toSet()
        val usedNames = (innerOwnNames + owner.typeParameters.map { it.name }).toMutableSet()
        val renames = mutableMapOf<String, String>()
        for ((name) in owner.typeParameters) {
            if (name in innerOwnNames) {
                var candidate = "${name}Outer"
                while (candidate in usedNames) {
                    candidate += "0"
                }
                usedNames += candidate
                renames[name] = candidate
            }
        }

        fun KTypeRef.renamed(): KTypeRef {
            val self = if (isTypeParameterRef && simpleName in renames) {
                copy(simpleName = renames.getValue(simpleName))
            } else {
                this
            }
            return self.copy(typeArguments = self.typeArguments.map { it.renamed() })
        }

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

    /** Declares the Kotlin companion's own class as a nested type plus a field-backed `val` of it, so
     *  `Owner.Companion` resolves in type AND value position; erases to the real `Owner$Companion`. The
     *  handle extends whatever the companion itself really extends (`Object` for the overwhelmingly common
     *  unnamed companion, but a companion explicitly declared `: Outer(...)` -- kotlinx-serialization's
     *  `Json.Default : Json(...)` -- really does extend the outer class at the real JVM level too, and the
     *  handle must mirror that so a direct member select like `Json.Default.configuration` resolves via
     *  ordinary inheritance instead of needing an explicit cast). Falls back to `Object`, unchanged, for
     *  any superclass this mapper can't represent as a type -- a handle's own supertype is never worth
     *  aborting the whole derivation over. */
    private fun Scala3ObjectDef.withCompanionHandle(
        pkg: String,
        ownerSimpleName: String,
        companion: KClassDecl,
    ): Scala3ObjectDef {
        val name = companion.simpleName.substringAfterLast('.')
        val owner = Scala3TypeRef(pkg, ownerSimpleName)
        val handle = Scala3TypeRef("", name, owner = owner)
        return if (nestedClasses.any { it.simpleName == name } || values.any { it.name == name }) {
            this
        } else {
            val ownerPath = if (pkg.isEmpty()) ownerSimpleName else "${pkg.replace('.', '/')}/$ownerSimpleName"
            val handleParent =
                companion.superClass?.takeIf { Scala3TypeMapping.unrepresentableReason(it) == null }?.toScala3()
                    ?: Scala3TypeRef.OBJECT
            copy(
                nestedClasses = nestedClasses + Scala3ClassDef(
                    pkg,
                    name,
                    classParent = handleParent,
                    owner = owner,
                ),
                values = values + Scala3ValDef(
                    name,
                    handle,
                    jvmOwnerInternalName = $$"$$ownerPath$$$name",
                    jvmGetterName = null,
                    jvmFieldName = name,
                ),
            )
        }
    }

    private fun KClassDecl.mapTopLevelClass(pkg: String): List<MappedUnit> = nullable {
        when (kind) {
            KDeclKind.OBJECT -> {
                val objectDef = mapObjectDef(pkg, simpleName, this, isSynthetic = false).nn()
                val unit = Scala3SourceUnit(packageName = pkg, rootName = simpleName, objectDef = objectDef)
                listOf(MappedUnit(unit, kettleMustCreateRootClassFile = false))
            }

            KDeclKind.CLASS, KDeclKind.INTERFACE -> {
                // A nested (non-`inner`) public class/interface becomes a member of the OUTER's
                // companion object (Scala3ObjectDef.nestedClasses), following the companion-object-member
                // model -- never a class-body-nested Scala3ClassDef. Computed
                // BEFORE mapClassDef(decl) so a sealed decl's own childIsEmittable predicate (below) can see
                // which nested children actually mapped. A nested OBJECT/ENUM_CLASS stays out of
                // scope here and is refused as NESTED_CLASS.
                val nestedDecls = nested
                    .asSequence()
                    .filterNot { it.isCompanion }
                    // Kotlin's `internal` visibility has no JVM-level representation for a TYPE itself
                    // (only member names are mangled) -- a nested interface/class with `internal`
                    // visibility is always JVM-public bytecode and must be admitted the same way a
                    // Kotlin-public one is. A genuinely JVM-private/protected nested class/interface stays
                    // excluded, as does a nested object/enum class, for the OTHER, orthogonal reason
                    // handled below (the structural NESTED_CLASS representability limit).
                    .filter {
                        it.visibility == KVisibility.PUBLIC ||
                            (
                                it.visibility == KVisibility.INTERNAL &&
                                    (it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE)
                            )
                    }
                    // An inner class of a generic outer is promoted here, BEFORE the refusal pass below --
                    // the outer's own type parameters become genuinely the inner's own, so a promoted
                    // class never reaches `refuse`.
                    .map { if (it.isInner && it.isOuterGeneric) promoteOuterTypeParams(this, it) else it }
                    .toList()
                // An `inner class` is routed through the SAME companion-hosted
                // nested-class mechanism as a static nested class — with its outer instance
                // folded into primaryConstructorParams as a leading value parameter by IrModuleExtractor
                // ("Option B"). That is deliberately NOT Scala's own path-dependent
                // `outer.Inner` model (Option A needs SELECTtpt, a node this pickler has never written);
                // it is an honest, documented partial. This branch must be evaluated BEFORE `nestedDecls`
                // is consumed below, so a refused sub-case never reaches the routing that would emit it —
                // and it must never alter the non-`inner` path, whose TASTY triple
                // (TYPEDEF(Inner), VALDEF(Inner), TYPEDEF(Inner$)) is frozen by
                // ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS and carries Arrow's Either.Left /
                // Ior.Both. The extractor cannot refuse anything itself (the UnsupportedFeature registry is
                // populated exclusively by `refuse` here), so it threads flags through instead — the same
                // pattern mapTypeAlias uses for a generic alias.
                val refusedInner = nestedDecls.filter { it.isInner && innerRefusalReason(this, it) != null }
                for (bad in refusedInner) {
                    context(bad.location) {
                        refuse(
                            UnsupportedConstruct.INNER_CLASS,
                            "inner class",
                            bad.fullName,
                            innerRefusalReason(this, bad)!!,
                        )
                    }
                }
                val emittableNested = nestedDecls - refusedInner.toSet()
                // The general "a nested object is not representable" exclusion is narrowed by
                // EXACTLY ONE case -- a nested `object`/`data object` that is a SEALED-HIERARCHY CHILD of the class it is
                // declared in. Routed through the same companion-hosted mechanism already used for nested `data
                // class` children, so `sealed class BodyMode { data object Memory }` (http4k's real shape) stays sealed +
                // exhaustive instead of degrading to an ordinary open type with no @Child annotations. Every OTHER nested
                // object -- non-sealed owner, not a declared subclass, or a nested enum class -- keeps the pre-existing
                // refusal and its pre-existing message.
                val sealedChildSimpleNames: Set<String> = if (isSealed) {
                    sealedSubclasses.asSequence().map { it.type.simpleName.substringAfterLast('.') }.toSet()
                } else {
                    emptySet()
                }
                val nestedSealedChildObjects = emittableNested.filter {
                    it.kind == KDeclKind.OBJECT && !it.isCompanion && it.simpleName in sealedChildSimpleNames
                }
                for (bad in emittableNested) {
                    if ((bad.kind == KDeclKind.OBJECT || bad.kind == KDeclKind.ENUM_CLASS) &&
                        bad !in nestedSealedChildObjects
                    ) {
                        // `bad.fullName` is bare (a nested KClassDecl's own packageName/simpleName never
                        // carry the outer class's segment) -- the outer-qualified form is built here once
                        // and used both for the refusal's own declarationName and as the registry key
                        // below, so a referencing KTypeRef's dottedName (which IS already outer-qualified)
                        // can match it directly.
                        val qualifiedName = "${this.fullName}.${bad.simpleName}"
                        refusedNestedTypeNames += qualifiedName
                        context(bad.location) {
                            val kindLabel = if (bad.kind == KDeclKind.OBJECT) "object" else "enum class"
                            refuse(
                                UnsupportedConstruct.NESTED_CLASS,
                                kindLabel,
                                qualifiedName,
                                "a Kotlin $kindLabel nested in a class body is not representable; only a nested " +
                                    "(non-inner) class/interface is, via the outer's companion object",
                            )
                        }
                    }
                }
                val nestedClasses =
                    emittableNested
                        .asSequence()
                        .filter { it.kind == KDeclKind.CLASS || it.kind == KDeclKind.INTERFACE }
                        .mapNotNull { it.mapClassDef(pkg, nested = true) }
                        .map { it.copy(owner = Scala3TypeRef(pkg, simpleName)) }
                        .toList()
                val nestedObjects = nestedClasses.filter { it.isCase }.map { it.nestedCaseCompanion(pkg) }
                // Each nested sealed-child object is mapped through the EXISTING mapObjectDef -- never
                // mapDataClassCompanion/CaseClassSynthesis, so no apply/unapply/copy/componentN is ever synthesised for
                // it (a Kotlin `data object` has none of them by design). `mapObjectDef` computes `jvmFacadeInternalName`
                // as `<pkg>/<simpleName>`, which is wrong for a nested object (the real Kotlin class is
                // `<pkg>/<Owner>$<Case>`) -- fixed at the call site with the same `$`-joining
                // `JvmErasure.internalNameOf` performs for a nested Scala3TypeRef. A null result (an
                // unrepresentable super-interface, say) is simply left out of the emittable set, so
                // `childIsEmittable` below correctly returns false and the hierarchy degrades gracefully --
                // SealedHierarchySynthesis' entire reason to exist.
                val nestedSealedChildMapped = nestedSealedChildObjects.mapNotNull { childDecl ->
                    mapObjectDef(pkg, childDecl.simpleName, childDecl, isSynthetic = false)?.let { mapped ->
                        val ownerRef = Scala3TypeRef(pkg, simpleName)
                        mapped.copy(
                            jvmFacadeInternalName = JvmErasure.internalNameOf(
                                Scala3TypeRef("", childDecl.simpleName, owner = ownerRef),
                            ),
                        )
                    }
                }
                val nestedSimpleNames = nestedClasses.map { it.simpleName }.toSet()
                val nestedSealedChildNames = nestedSealedChildMapped.map { it.simpleName }.toSet()
                val childIsEmittable: (KSealedSubclass) -> Boolean = { sub ->
                    val prefix = "$simpleName."
                    val bareName = sub.type.simpleName.removePrefix(prefix)
                    sub.isTopLevel ||
                        (
                            sub.type.simpleName.startsWith(prefix) &&
                                (bareName in nestedSimpleNames || bareName in nestedSealedChildNames)
                        )
                }

                val classDef = mapClassDef(pkg, childIsEmittable).nn()
                val companion = companion
                var objectDef = when {
                    isData -> mapDataClassCompanion(pkg, this, classDef, companion).nn()
                    isValueClass -> mapValueClassCompanion(pkg, this, classDef, companion)
                    companion != null -> mapObjectDef(pkg, simpleName, companion, isSynthetic = false).nn()
                    else -> null
                }
                if (nestedClasses.isNotEmpty() || nestedSealedChildMapped.isNotEmpty()) {
                    // A plain `sealed class` with no Kotlin companion at all still needs somewhere to host
                    // its nested children -- synthesize an empty-but-real companion rather than dropping
                    // them; Arrow's own Either/Ior happen to declare a companion, so this path exists for
                    // the general case, not for Arrow specifically. http4k's own `BodyMode` shape
                    // has NO nested classes at all, only nested sealed-child objects, so this condition must
                    // fire on nestedSealedChildMapped alone too.
                    objectDef = (objectDef ?: Scala3ObjectDef(pkg, simpleName)).copy(
                        nestedClasses = nestedClasses,
                        nestedObjects = nestedObjects + nestedSealedChildMapped,
                    )
                }
                if (companion != null) {
                    objectDef = objectDef?.withCompanionHandle(pkg, simpleName, companion)
                }
                val unit = Scala3SourceUnit(
                    packageName = pkg,
                    rootName = simpleName,
                    classDef = classDef,
                    objectDef = objectDef,
                )
                listOf(MappedUnit(unit, kettleMustCreateRootClassFile = false))
            }

            // A Kotlin enum class maps to a Scala 3 enum root (ENUM/SEALED/ABSTRACT, one @Child
            // per case) plus a companion carrying the case vals and Mirror.Sum scaffolding, synthesized by
            // EnumSynthesis exactly as CaseClassSynthesis does for data classes.
            KDeclKind.ENUM_CLASS -> {
                listOfNotNull(this.mapEnumClass(pkg))
            }
        }
    }.orEmpty()

    /**
     * Maps a Kotlin `enum class` to a Scala 3 enum root plus its companion. [EnumSynthesis] holds the
     * synthesis rules themselves and the exact member table they produce.
     */
    private fun KClassDecl.mapEnumClass(pkg: String): MappedUnit? = nullable {
        context(location) {
            if (enumEntries.isEmpty()) {
                refuseAndAbort(UnsupportedConstruct.OTHER, "enum class", fullName, "has no entries")
            }
            val typeParams = typeParameters.map { it.map(fullName, ownerIsClass = true).nn() }

            // An enum class is never a value class -- its own ctor param always erases.
            val mappedCtorParams = primaryConstructorParams.map { (name, type) ->
                val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(type).onNull {
                    refuseAndAbortIfUnrepresentable(type, "enum class", fullName)
                }
                Scala3Param(name, erased ?: type.toScala3())
            }

            val mappedInterfaces = superInterfaces.map { ref ->
                refuseAndAbortIfUnrepresentable(ref, "enum class", fullName)
                ref.toScala3()
            }

            // An enum root's own methods get no module-class forwarder -- CASE_CLASS/ENUM already own real
            // runtime backing for the root class itself; jvmOwnerIsStatic is irrelevant here.
            val methods = functions
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .flatMap { it.map(fullName, jvmOwnerIsStatic = false) }
                .toList()
                .resolveOperatorAliasCollisions(fullName)
                .resolveDefaultOverloadCollisions(fullName)

            val values = properties
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .mapNotNull { it.map(fullName, jvmOwnerIsStatic = false, eraseValueClass = true) }
                .toList()

            val selfType = Scala3TypeRef(pkg, simpleName)
            val entryNames = enumEntries.map { it.name }

            // Every entry is a plain companion val, even one with a body override — the
            // anonymous-class body is dropped and reported, never silently mangled into a nested TYPEDEF.
            for ((name, hasBodyOverride) in enumEntries) {
                if (hasBodyOverride) {
                    refuse(
                        UnsupportedConstruct.OTHER,
                        "enum entry",
                        "$fullName.$name",
                        "its anonymous-class body is dropped; Scala 3 enum cases carry no per-entry members",
                    )
                }
            }

            val classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = simpleName,
                typeParams = typeParams,
                classParent = Scala3TypeRef.OBJECT,
                traitParents = listOf(Scala3TypeRef.REFLECT_ENUM) + mappedInterfaces,
                methods = methods,
                values = values,
                kind = Scala3EnumRoot,
                isSealed = true,
                isAbstract = true,
                ctorParams = mappedCtorParams,
                annotations = EnumSynthesis.childAnnotations(selfType, entryNames),
            )

            val companion = companion

            // The enum's companion is backed by ENUM runtime backing, not MODULE_FACADE -- same
            // "irrelevant" reasoning as decl.functions above.
            val companionMethods = companion
                ?.functions
                ?.asSequence()
                ?.filter { it.visibility == KVisibility.PUBLIC }
                ?.flatMap { it.map(companion.fullName, jvmOwnerIsStatic = false) }
                ?.toList()
                ?.resolveOperatorAliasCollisions(companion.fullName)
                ?.let { context(companion.location) { it.resolveDefaultOverloadCollisions(companion.fullName) } }
                .orEmpty() + EnumSynthesis.companionMembers(selfType)

            val objectDef = Scala3ObjectDef(
                packageName = pkg,
                simpleName = simpleName,
                traitParents = listOf(Scala3TypeRef.MIRROR_SUM),
                methods = companionMethods,
                enumCases = EnumSynthesis.enumCases(selfType, entryNames),
                typeAliases = listOf(Scala3TypeAlias(Name("MirroredMonoType"), selfType)),
            )

            val unit = Scala3SourceUnit(
                packageName = pkg,
                rootName = simpleName,
                classDef = classDef,
                objectDef = objectDef,
            )
            MappedUnit(unit, kettleMustCreateRootClassFile = false)
        }
    }

    /**
     * Builds the companion for a data class: [CaseClassSynthesis.companionMembers] (`apply`/`unapply`) plus
     * the `Mirror.Product` surface ([CaseClassSynthesis.mirrorParent]/`mirrorTypeAlias`/`mirrorMembers`)
     * merged into the Kotlin companion's own mapped members if one exists, or a freshly synthesized
     * companion if it does not. A name collision (the user's own `apply`/`unapply`) means the user's
     * definition wins and a diagnostic is reported rather than emitting two members of the same name.
     *
     * For a GENERIC data class (e.g. Arrow's own `data class Some<out T>(val value: T)`), `apply`/
     * `unapply` are companion (object) members, so — unlike `copy` (a CLASS member, already correctly
     * resolving the class's own type parameter through [Scala3TreePickler]'s existing owner-qualified
     * chain) — they need to declare THEIR OWN type parameter(s) mirroring the class's, resolved through
     * the SAME method-type-parameter self-reference machinery already built and proved for that purpose
     * (`Scala3TreePickler.selfAwareTpt`); real Scala 3 companion `apply`/`unapply` for a generic case class
     * are themselves generic for exactly this reason (`def apply[T](value: T): Some[T]`). Declaration-site
     * variance does not apply to a method type parameter, so each is forced INVARIANT.
     *
     * The `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`) is deliberately NOT
     * synthesized for a generic data class: `MirroredMonoType`'s real TASTY shape for a generic type has
     * never been measured against real scalac (only the non-generic case, e.g. `Point`, has been), and
     * per this project's own ground-truth-measurement discipline this does not guess at an
     * unmeasured shape. A Mirror surface for data classes generally is already a deliberately
     * deferred (v2) requirement, so skipping it here for the generic case narrows an already-partial
     * feature rather than regressing something the Arrow support (which never mentions `derives`/`Mirror`)
     * needs.
     */
    private fun mapDataClassCompanion(
        pkg: String,
        decl: KClassDecl,
        classDef: Scala3ClassDef,
        companion: KClassDecl?,
    ): Scala3ObjectDef? = nullable {
        context(decl.location) {
            val isGeneric = classDef.typeParams.isNotEmpty()
            val selfType = Scala3TypeRef(
                pkg,
                decl.simpleName,
                typeArguments = classDef.typeParams.map { Scala3TypeRef.typeParam(it.name) },
            )
            val companionTypeParams = classDef.typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
            val synthesized = CaseClassSynthesis.companionMembers(
                selfType,
                classDef.ctorParams,
                companionTypeParams,
            ) + if (isGeneric) emptyList() else CaseClassSynthesis.mirrorMembers(selfType)
            val mirrorTraitParents = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorParent())
            val mirrorTypeAliases = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorTypeAlias(selfType))
            if (companion == null) {
                return Scala3ObjectDef(
                    pkg,
                    decl.simpleName,
                    traitParents = mirrorTraitParents,
                    methods = synthesized,
                    typeAliases = mirrorTypeAliases,
                )
            }
            val mapped = mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false).nn()
            val existingNames = mapped.methods.map { it.name }.toSet()
            val toAppend = synthesized.filter { member ->
                val collision = member.name in existingNames
                if (collision) {
                    refuse(
                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                        "data class",
                        decl.fullName,
                        "its companion already declares '${member.name}'; Kettle's synthesized " +
                            "case-class ${member.name} was not emitted",
                    )
                }
                !collision
            }
            return mapped.copy(
                traitParents = mapped.traitParents + mirrorTraitParents,
                methods = mapped.methods + toAppend,
                typeAliases = mapped.typeAliases + mirrorTypeAliases,
            )
        }
    }

    /**
     * Builds the companion for a value class: a synthesized `apply(<underlying>: U): V` construction entry
     * point -- the ONLY construction path a derived value class's real ABI supports (its real `<init>` is
     * JVM-private; the real static `box-impl` allocator is what `apply` forwards to, patched in by
     * `kettle-tasty-emitter`'s `ValueClassRuntimeBacking` at emission time).
     *
     * Present only when [decl]'s primary constructor is public -- real, measured bytecode shows `box-impl`
     * stays public even for a `private`-constructor value class, so Kettle's own IR/metadata-level
     * visibility signal is the ONLY thing that can enforce this boundary. When not public, no `apply` is
     * synthesized and a located diagnostic is recorded, but the class itself still derives and ships --
     * only its construction path is refused.
     *
     * Merges into an existing Kotlin companion's own mapped members exactly like
     * [mapDataClassCompanion]'s own `apply`/`unapply` synthesis: a user's own colliding `apply` wins, with
     * a diagnostic, and this synthesized one is dropped.
     */
    private fun mapValueClassCompanion(
        pkg: String,
        decl: KClassDecl,
        classDef: Scala3ClassDef,
        companion: KClassDecl?,
    ): Scala3ObjectDef? = nullable {
        context(decl.location) {
            val selfType = Scala3TypeRef(pkg, decl.simpleName)
            // kotlinc's box-impl takes the nested chain's root type, not the declared value-class param type.
            val underlying = classDef.ctorParams.singleOrNull()?.let { param ->
                decl.primaryConstructorParams
                    .singleOrNull()
                    ?.type
                    ?.takeIf { it.isValueClass }
                    ?.let(Scala3TypeMapping::tableStakesValueClassUnderlying)
                    ?.let { root -> param.copy(type = root) }
                    ?: param
            }
            val synthesized = if (underlying == null) {
                emptyList()
            } else if (decl.primaryConstructorVisibility == KVisibility.PUBLIC) {
                listOf(
                    Scala3DefDef(
                        name = "apply",
                        returnType = selfType,
                        params = listOf(Scala3Param(underlying.name, underlying.type)),
                        synthesis = Scala3ValueClassConstructor,
                    ),
                )
            } else {
                refuse(
                    UnsupportedConstruct.VALUE_CLASS,
                    "class",
                    decl.fullName,
                    "its primary constructor is not public; construction is refused even though the class " +
                        "itself is represented -- only a public-constructor @JvmInline value class can be " +
                        "constructed from Scala",
                )
                emptyList()
            }
            if (companion == null) {
                return ifOrNull(synthesized.isNotEmpty()) {
                    Scala3ObjectDef(pkg, decl.simpleName, methods = synthesized)
                }
            }
            val mapped = mapObjectDef(pkg, decl.simpleName, companion, isSynthetic = false).nn()
            val existingNames = mapped.methods.map { it.name }.toSet()
            val toAppend = synthesized.filter { member ->
                val collision = member.name in existingNames
                if (collision) {
                    refuse(
                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                        "value class",
                        decl.fullName,
                        "its companion already declares '${member.name}'; Kettle's synthesized value-class " +
                            "construction entry point was not emitted",
                    )
                }
                !collision
            }
            return mapped.copy(methods = mapped.methods + toAppend)
        }
    }

    /**
     * Builds the companion for a NESTED case class (`Either.Left`, `Ior.Both`), mirroring
     * [mapDataClassCompanion]'s own `isGeneric` gating exactly: `apply`/`unapply` are always synthesized,
     * but the `Mirror.Product` surface (`mirrorParent`/`mirrorTypeAlias`/`mirrorMembers`) is synthesized
     * ONLY when [this@nestedCaseCompanion] has zero type parameters — `MirroredMonoType`'s real TASTY shape for a
     * generic type has never been measured against real scalac (only the non-generic case has been),
     * and every Arrow target actually needed (`Either.Left<A>`, `Either.Right<B>`, `Ior.Left<A>`,
     * `Ior.Right<B>`, `Ior.Both<A, B>`) has its own type parameter, so for this scope the Mirror
     * surface is skipped entirely rather than guessed at.
     */
    private fun Scala3ClassDef.nestedCaseCompanion(pkg: String): Scala3ObjectDef {
        val owner = requireNotNull(owner) {
            "$simpleName has no owner; Task 1's invariant was violated"
        }
        val isGeneric = typeParams.isNotEmpty()
        val selfType = Scala3TypeRef(
            "",
            simpleName,
            typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) },
            owner = owner,
        )
        val companionTypeParams = typeParams.map { it.copy(variance = Scala3Variance.INVARIANT) }
        val synthesized = CaseClassSynthesis.companionMembers(
            selfType,
            ctorParams,
            companionTypeParams,
        ) + if (isGeneric) emptyList() else CaseClassSynthesis.mirrorMembers(selfType)
        val mirrorTraitParents = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorParent())
        val mirrorTypeAliases = if (isGeneric) emptyList() else listOf(CaseClassSynthesis.mirrorTypeAlias(selfType))
        return Scala3ObjectDef(
            pkg,
            simpleName,
            traitParents = mirrorTraitParents,
            methods = synthesized,
            typeAliases = mirrorTypeAliases,
        )
    }

    private fun KClassDecl.mapClassDef(
        pkg: String,
        childIsEmittable: (KSealedSubclass) -> Boolean = { it.isTopLevel },
        nested: Boolean = false,
    ): Scala3ClassDef? = nullable {
        context(location) {
            // A @JvmInline value class derives as an ordinary Scala3ClassDef through the SAME machinery
            // below -- superClass/superInterfaces/methods/properties -- with two adjustments applied
            // further down: it is forced ABSTRACT (no Scala consumer can `new` it; the real <init> is
            // JVM-private) and an own-declared member with no instance-dispatchable twin is refused
            // per-member inside KFunctionDecl.map, not here. A value class declaring its OWN type
            // parameter(s) still stays refused at the class level -- its box/unbox ABI is not yet
            // derivable in general -- except kotlin.Result, whose own measured shape (single type
            // parameter, public box-impl/unbox-impl/constructor-impl) is already fully derivable.
            if (isValueClass && typeParameters.isNotEmpty() && fullName != "kotlin.Result") {
                refuseAndAbort(
                    UnsupportedConstruct.VALUE_CLASS,
                    "class",
                    fullName,
                    "declares its own type parameter(s); a generic @JvmInline value class's box/unbox ABI " +
                        "is not yet representable",
                )
            }

            val typeParams = typeParameters.map { it.map(fullName, ownerIsClass = true).nn() }

            val isTrait = kind == KDeclKind.INTERFACE

            val classParent: Scala3TypeRef? = ifOrNull(!isTrait) {
                when (val superRef = superClass) {
                    null -> {
                        Scala3TypeRef.OBJECT
                    }

                    else -> {
                        refuseAndAbortIfUnrepresentable(superRef, "class", fullName)
                        superRef.toScala3()
                    }
                }
            }

            val mappedInterfaces = superInterfaces.map { ref ->
                refuseAndAbortIfUnrepresentable(ref, "class", fullName)
                ref.toScala3()
            }

            // Measured against a real scalac: a trait that itself extends another trait needs
            // java.lang.Object explicit in ITS OWN parents list too, not only when it has no interface parent
            // at all -- omitting it produced "bad parents" from dotc's Erasure phase for `trait Round : Shape`.
            // The no-interface case already carried this; unify both under one rule.
            val traitParents = if (isTrait) listOf(Scala3TypeRef.OBJECT) + mappedInterfaces else mappedInterfaces

            // A value class's own ctor param stays unerased: mapValueClassCompanion derives box-impl's root type from it.
            var anyCtorParamErased = false
            val mappedCtorParams = primaryConstructorParams.map { (name, type) ->
                val erased = if (isValueClass) null else Scala3TypeMapping.tableStakesValueClassUnderlying(type)
                if (erased == null) refuseAndAbortIfUnrepresentable(type, "class", fullName)
                if (erased != null) anyCtorParamErased = true
                Scala3Param(name, erased ?: type.toScala3())
            }

            // Applied when the class is generic (e.g. Arrow's own `data class Some<out T>(val value: T)`)
            // so a synthesized member returning "the class's own type" -- copy's return type, most directly --
            // actually names Some[T], not the un-parametrized (and TASTY-invalid for a generic class) bare
            // `Some`. Non-generic classes (typeParams empty) keep the exact prior bare-reference shape.
            val selfType = Scala3TypeRef(
                pkg,
                simpleName,
                typeArguments = typeParams.map { Scala3TypeRef.typeParam(it.name) },
            )

            // A root class's own methods get no module-class forwarder -- CASE_CLASS runtime backing
            // already owns the root class itself; jvmOwnerIsStatic is irrelevant here.
            val methods = functions
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .flatMap { it.map(fullName, jvmOwnerIsStatic = false, ownerIsValueClass = isValueClass) }
                .toList()
                .resolveOperatorAliasCollisions(fullName)
                .resolveDefaultOverloadCollisions(fullName)
                .toMutableList()

            val values = properties
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .mapNotNull {
                    it.map(
                        fullName,
                        jvmOwnerIsStatic = false,
                        ownerIsValueClass = isValueClass,
                        eraseValueClass = !isValueClass,
                        // Only a top-level class's own unit gets the emitter's property-name bridge.
                        abstractAccessorBridged = !isTrait && !nested,
                    )
                }.toList()

            // A defaulted PRIMARY-constructor parameter gets a real, reduced-arity Scala constructor overload --
            // appended to Scala3ClassDef.methods as an ordinary Scala3DefDef named CONSTRUCTOR_NAME ("<init>"),
            // through the exact SAME generic defDef() pickler writer an auxiliary Scala constructor already
            // rides (measured: AUX_MATCHES_ORDINARY_DEFDEF == true) -- NEVER a DefaultConstructorMarker/int-mask
            // parameter in Kettle's OWN emitted TASTY. The
            // overload's BODY (CtorDefaultForwarderRuntimeBacking, kettle-tasty-emitter) calls INTO kotlinc's
            // real marker+mask <init>; that is bytecode Kettle authors, not TASTY Kettle emits.
            //
            // Scoped to TOP-LEVEL classes only (!nested), mirroring the equivalent nested-class scoping for
            // auxiliary constructors: synthesizing more than one member of the same kind inside a NESTED class's
            // TEMPLATE was measured to crash real scalac's patternMatcher for `copy` (a pickler-level
            // owner-qualification interaction). The identical TEMPLATE shape risk
            // plausibly applies to a second `<init>` DEFDEF and was NOT re-measured here -- staying conservative
            // is safer than risking the same crash for a nested class with a defaulted primary-constructor
            // parameter. A documented limitation, not a regression: nested classes never had this before either.
            val ctorOverloads = mutableListOf<Scala3DefDef>()
            if (!nested && primaryConstructorParams.any { it.hasDefault }) {
                val trailingDefaultRun = primaryConstructorParams.asReversed().takeWhile { it.hasDefault }.size
                // `isAbstract` stays at its default `false` here, deliberately --
                // constructors are structurally exempt from dotc's `Deferred` inference
                // (`!name.isConstructorName` in `TreeUnpickler.normalizeFlags`), and a probe that
                // wrote a placeholder rhs on EVERY DEFDEF unconditionally found real scalac accepted it at rung 3.
                val ctorTemplate = Scala3DefDef(
                    name = CONSTRUCTOR_NAME,
                    returnType = Scala3TypeRef.UNIT,
                    typeParams = emptyList(),
                    params = mappedCtorParams,
                    hasParamClause = true,
                    jvmOwnerInternalName = "",
                    jvmOwnerIsStatic = false,
                )
                for (dropCount in 1..trailingDefaultRun) {
                    val keepCount = mappedCtorParams.size - dropCount
                    ctorOverloads += ctorTemplate.copy(
                        params = mappedCtorParams.subList(0, keepCount).toList(),
                        synthesis = Scala3DefaultForward(
                            droppedParams = mappedCtorParams.subList(keepCount, mappedCtorParams.size).toNonEmpty(),
                            mask = (keepCount until mappedCtorParams.size).sumOf { 1 shl it },
                        ),
                    )
                }
                // Every omittable subset of the non-trailing defaulted constructor parameters -- alone,
                // or combined with a trailing-suffix drop -- gets its own <init> overload, mirroring the
                // function/method path's identical subset enumeration above.
                val trailingRunStart = mappedCtorParams.size - trailingDefaultRun
                val nonTrailingDefaulted = (0 until trailingRunStart).filter { primaryConstructorParams[it].hasDefault }
                val suffixes = listOf(emptySet<Int>()) + (1..trailingDefaultRun).map { k ->
                    (mappedCtorParams.size - k until mappedCtorParams.size).toSet()
                }
                for (dropped in defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)) {
                    ctorOverloads += ctorTemplate.copy(
                        params = mappedCtorParams.filterIndexed { i, _ -> i !in dropped },
                        synthesis = Scala3DefaultForward(
                            droppedParams = dropped.sorted().map { mappedCtorParams[it] }.toNonEmpty(),
                            mask = dropped.sumOf { 1 shl it },
                        ),
                    )
                }
            }
            if (ctorOverloads.isNotEmpty()) {
                methods += ctorOverloads.resolveDefaultOverloadCollisions(fullName)
            }

            // A Kotlin secondary
            // constructor is entirely invisible to Kettle's emitted model -- KClassDecl.secondaryConstructors
            // exists ONLY so this diagnosis can happen; it is never turned into a Scala3DefDef anywhere. The
            // refusal is scoped EXACTLY to a secondary constructor that carries a defaulted parameter -- one
            // without defaults keeps today's silent, unrepresented behaviour unchanged (widening this would fire
            // a new warning on every existing fixture/vendored Arrow declaration with an ordinary secondary
            // constructor, turning kettleWarnings.isEmpty() red across the suite).
            for ((params, location) in secondaryConstructors) {
                if (params.any { it.hasDefault }) {
                    context(location) {
                        refuse(
                            UnsupportedConstruct.DEFAULT_ARGUMENT,
                            "secondary constructor",
                            fullName,
                            "its defaulted parameters cannot be omitted from Scala: Kettle emits exactly one " +
                                "constructor per class and secondary constructors are not represented; call the " +
                                "primary constructor, or supply every parameter through a factory function",
                        )
                    }
                }
            }

            // Data classes: synthesize the full Scala 3 case-class member set fresh from the
            // constructor parameters rather than relabelling Kotlin's own componentN/copy/equals/hashCode —
            // the two languages' shapes are different protocols, not
            // different spellings.
            val finalTraitParents = if (isData) {
                listOf(Scala3TypeRef.PRODUCT, Scala3TypeRef.SERIALIZABLE) + traitParents
            } else {
                traitParents
            }
            if (isData) {
                methods += CaseClassSynthesis.classMembers(
                    selfType,
                    mappedCtorParams,
                    synthesizePartialCopy = !nested,
                )
            }
            val caseAccessors = if (isData) mappedCtorParams.map { Scala3ValDef(it.name, it.type) } else emptyList()

            // The child list comes from Kotlin's own whole-module frontend analysis
            // (IrClass.sealedSubclasses, read by IrModuleExtractor) — Kettle runs no discovery pass
            // of its own. Applied uniformly to a root and to an intermediate sealed node; there is
            // deliberately no root detection here.
            val sealedReason = ifOrNull(isSealed) {
                SealedHierarchySynthesis.unrepresentableReason(
                    this,
                    ::sealedChildMappingFailureReason,
                    childIsEmittable,
                )
            }

            if (sealedReason != null) {
                refuse(
                    UnsupportedConstruct.SEALED_HIERARCHY_NOT_EMITTABLE,
                    if (isTrait) "sealed interface" else "sealed class",
                    fullName,
                    sealedReason,
                )
            }
            val emitSealed = isSealed && sealedReason == null

            // A Kotlin class's shape is exactly one of these -- isTrait/isData/isValueClass are
            // mutually exclusive by Kotlin's own language rules (KClassDecl.isData already requires
            // kind == CLASS || OBJECT, never INTERFACE; an interface or a value class can never be a
            // data class either). [Scala3ClassKind] makes that exclusivity a property of the type Kettle
            // emits, not merely of the Kotlin source it was read from.
            val kind: Scala3ClassKind = when {
                isTrait -> Scala3Trait
                isData -> Scala3CaseClass(caseAccessors)
                isValueClass -> Scala3ValueClassRoot
                else -> Scala3PlainClass
            }

            return Scala3ClassDef(
                packageName = pkg,
                simpleName = simpleName,
                kind = kind,
                typeParams = typeParams,
                classParent = classParent,
                traitParents = finalTraitParents,
                methods = methods,
                values = values,
                ctorParams = mappedCtorParams,
                // A value class's own ctor param always stays unerased (mappedCtorParams above), so
                // anyCtorParamErased is only ever true here for a non-value class whose own ctor param
                // happens to be value-class-typed -- see Scala3ClassDef.valueClassErasedCtor's own KDoc.
                valueClassErasedCtor = anyCtorParamErased,
                isSealed = emitSealed,
                // A value class is forced ABSTRACT regardless of its own (always-false) Kotlin modality --
                // this is the mechanism that keeps a Scala consumer from `new`-ing it directly (its real
                // <init> is JVM-private); the same, already-proven pattern EnumSynthesis uses to keep an
                // enum root un-instantiable while still declaring real constructor parameters.
                isAbstract = (isAbstract || isValueClass) && !isTrait,
                annotations = if (emitSealed) {
                    SealedHierarchySynthesis.childAnnotations(
                        sealedSubclasses,
                    )
                } else {
                    emptyList()
                },
            )
        }
    }

    /**
     * Why sealed subclass [sub] would itself fail to map to Scala 3, for a reason UNRELATED to sealedness
     * (its position is already checked by [SealedHierarchySynthesis.unrepresentableReason] itself), or
     * null when it maps cleanly.
     *
     * Sealing a hierarchy around a child Kettle cannot actually emit is exactly as unsafe whether the
     * child is nested (already handled) or simply unrepresentable for some other reason — e.g. an
     * unrepresentable constructor-parameter type. Checked directly against the child's own declared
     * supertypes/constructor-parameter/type-parameter shapes, the same representability rules
     * [mapClassDef]/[mapObjectDef] themselves apply, rather than by a recursive trial mapping — this
     * cannot loop even through a chain of intermediate sealed nodes.
     */
    private fun sealedChildMappingFailureReason(sub: KSealedSubclass): String? = reason {
        // A NESTED child's own representability is already checked by childIsEmittable -- it only
        // appears in the outer's nestedClasses (and so only passes childIsEmittable) once mapClassDef has
        // ALREADY mapped it successfully. topLevelDeclsByFullName is keyed by TOP-LEVEL declarations only
        // (map()'s own module.files.flatMap { it.classes }), so looking a nested child up there would
        // always miss and wrongly refuse to seal every hierarchy with a genuinely-mappable nested child.
        if (!sub.isTopLevel) success()
        val childDecl = topLevelDeclsByFullName[sub.type.dottedName]
        assume(childDecl != null) {
            "no public top-level declaration named ${sub.type.dottedName} was found in this module"
        }
        assume(childDecl.visibility == KVisibility.PUBLIC) { "${sub.type.dottedName} is not public" }
        val typeRefs = buildList {
            childDecl.superClass?.let { add(it) }
            addAll(childDecl.superInterfaces)
            addAll(childDecl.primaryConstructorParams.map { it.type })
        }
        val badRefReason = typeRefs.firstNotNullOfOrNull { Scala3TypeMapping.unrepresentableReason(it) }
        assume(badRefReason == null) { badRefReason }
        assume(childDecl.typeParameters.all { it.isMappable }) {
            "one of ${sub.type.dottedName}'s type parameters is not representable"
        }
    }

    /**
     * Mirrors [map]'s own success condition without reporting diagnostics — used only to predict
     * whether a sealed child's own type parameter would map cleanly.
     *
     * The old `remaining.size <= 1` cap is gone — a type parameter with 2+ upper
     * bounds is now emitted as a Scala 3 intersection bound, not refused. The only real failure mode left
     * is an individually-unrepresentable bound, handled by the check below.
     */
    private val KTypeParam.isMappable: Boolean
        get() = !upperBounds.any { Scala3TypeMapping.unrepresentableReason(it) != null }

    /**
     * [simpleName] is taken separately from [decl] so a companion can be renamed to its owner: the Kotlin
     * companion is named `Companion`, but measured TASTY companionship is same-package +
     * same-base-name + same-file with no link node, so the emitted object must carry the OWNER's name.
     */
    private fun mapObjectDef(
        pkg: String,
        simpleName: String,
        decl: KClassDecl,
        isSynthetic: Boolean,
    ): Scala3ObjectDef? = nullable {
        context(decl.location) {
            val mappedInterfaces = decl.superInterfaces.map { ref ->
                refuseAndAbortIfUnrepresentable(ref, "object", decl.fullName)
                ref.toScala3()
            }

            // A Kotlin `object` can be a sealed subtype of a sealed CLASS, not only of a sealed interface.
            // Before this was handled it was silently dropped: every module class was parented to
            // java.lang.Object, so a `@Child` on the sealed class would have pointed at an object that is not
            // actually a subtype and real scalac would reject the hierarchy. Mirrors mapClassDef's own
            // superClass handling, including its diagnostic-and-bail behaviour.
            val superRef = decl.superClass
            val classParent: Scala3TypeRef = if (superRef == null) {
                Scala3TypeRef.OBJECT
            } else {
                refuseAndAbortIfUnrepresentable(superRef, "object", decl.fullName)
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
                .flatMap { it.map(decl.fullName, jvmOwnerIsStatic = !it.hasDispatchableTwin) }
                .toList()
                .resolveOperatorAliasCollisions(decl.fullName)
                .resolveDefaultOverloadCollisions(decl.fullName)

            val values = decl.properties
                .asSequence()
                .filter { it.visibility == KVisibility.PUBLIC }
                .mapNotNull { it.map(decl.fullName, jvmOwnerIsStatic = it.jvmGetterIsStatic) }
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
                // real JVM host (e.g. `Widget$Companion`) is a different, unmeasured shape this plan's scope
                // does not cover; leaving it empty means ModuleFacadeRuntimeBacking safely SKIPS a companion
                // member rather than guessing a host that is not actually correct.
                jvmFacadeInternalName = when {
                    decl.isCompanion -> ""
                    pkg.isEmpty() -> simpleName
                    else -> "${pkg.replace('.', '/')}/$simpleName"
                },
            )
        }
    }

    /**
     * Drops a synthesized operator-alias [Scala3DefDef] (`synthesis is Scala3OperatorAlias`, never a
     * real, ordinarily-named one) whose (name, receiver type, parameter types) signature collides with an
     * earlier entry already produced for the SAME owner, keeping the earlier entry and refusing the later
     * one as [UnsupportedConstruct.MEMBER_NAME_COLLISION] rather than emitting a duplicate-signature TASTY
     * member (a real scalac double-definition error at the CONSUMER'S compile time, not Kettle's own).
     *
     * The only realistic collision is two DIFFERENT Kotlin operator functions of the same owner mapping to
     * the SAME Scala alias name with the SAME parameter types — e.g. both `get(Int)` and `invoke(Int)`
     * alias to `apply(Int)`. An ordinary, plain-Kotlin-named method can never coincidentally collide with a
     * symbolic alias (`+`, `-`, ...): those characters are not legal Kotlin identifiers. Kotlin itself
     * already rejects two members sharing (name, erased parameter types), so a non-alias entry never needs
     * dropping here — this function only ever removes an alias, never original user code.
     */
    private fun List<Scala3DefDef>.resolveOperatorAliasCollisions(ownerFullName: String): List<Scala3DefDef> =
        context(KSourceLocation.UNKNOWN) {
            val seenSignatures = mutableSetOf<Triple<String, Scala3TypeRef?, List<Scala3TypeRef>>>()
            mapNotNull { method ->
                val signature = Triple(method.name, method.receiverParam?.type, method.params.map { it.type })
                val alias = method.synthesis as? Scala3OperatorAlias
                when {
                    seenSignatures.add(signature) || alias == null -> method

                    else -> refuse(
                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                        "operator alias",
                        "$ownerFullName.${method.name}",
                        "the Scala alias '${method.name}' for Kotlin operator '${alias.realMethodName}' collides " +
                            "with another already-mapped member of the same signature on the same owner; the " +
                            "alias is skipped, the original plain-named Kotlin method is unaffected",
                    )
                }
            }
        }

    /**
     * The mandatory erased-signature collision guard for synthesized default-argument overloads. Two Scala
     * overloads whose JVM-erased
     * parameter lists are identical cannot both exist on one class; emitting both produces ambiguous or
     * outright invalid bytecode. Removes any SYNTHESIZED default overload (`synthesis is Scala3DefaultForward`)
     * whose [jvmOverloadKey] duplicates an earlier entry's, and refuses it with a located
     * diagnostic -- skip with warning, never abort. A declared overload always wins over a synthesized
     * one with the same erasure, regardless of declaration order; two declared overloads are both kept,
     * as before.
     *
     * Deliberately compares JVM ERASURE, not `Scala3TypeRef` structural equality the way
     * [resolveOperatorAliasCollisions] does: two structurally distinct Scala3TypeRefs can erase
     * identically (a type-parameter reference and `Any`, `Box[String]` and `Box[Int]`), and only the
     * erased form determines whether the JVM accepts both methods.
     */
    context(location: KSourceLocation)
    private fun List<Scala3DefDef>.resolveDefaultOverloadCollisions(ownerFullName: String): List<Scala3DefDef> {
        val declaredKeys =
            filter { it.synthesis !is Scala3DefaultForward }.mapTo(mutableSetOf()) { jvmOverloadKey(it) }

        val seen = mutableSetOf<String>()
        val kept = mutableListOf<Scala3DefDef>()
        for (def in this) {
            val key = jvmOverloadKey(def)
            when {
                def.synthesis !is Scala3DefaultForward -> {
                    seen += key
                    kept += def
                }

                key in seen || key in declaredKeys -> {
                    refuse(
                        UnsupportedConstruct.DEFAULT_ARGUMENT,
                        "function",
                        "$ownerFullName.${def.name}",
                        "omitting its defaulted parameter would produce the JVM signature $key, which another " +
                            "overload of the same name already occupies; that specific overload is skipped and " +
                            "the parameter must be supplied explicitly",
                    )
                }

                else -> {
                    seen += key
                    kept += def
                }
            }
        }
        return kept
    }

    /**
     * The dropped-index SETS for every default-argument overload beyond the full-arity def itself, shared
     * by the function/method and primary-constructor enumeration sites. [nonTrailingDefaulted] is every
     * defaulted parameter's index outside the trailing run, in ascending order; [suffixes] is the empty
     * set plus every trailing-suffix drop already built by the (unchanged) trailing-run loop.
     *
     * Returns the size-1 subsets of [nonTrailingDefaulted] first (ascending index, T empty) -- these ARE
     * today's single-drop siblings -- followed by every other `S union T` (S a non-empty subset of
     * [nonTrailingDefaulted], T drawn from [suffixes]), sorted by dropped-count ascending then mask
     * ascending, so first-seen-wins collision resolution never displaces an already-shipped sibling for a
     * new one. Over [MAX_DEFAULT_SUBSET_CANDIDATES] candidates, returns exactly the size-1 subsets alone
     * (today's set), silently -- no new overload, no new diagnostic, for a pathological signature.
     */
    private fun defaultOverloadDroppedIndexSets(
        nonTrailingDefaulted: List<Int>,
        suffixes: List<Set<Int>>,
    ): List<Set<Int>> {
        val d = nonTrailingDefaulted.size
        return when {
            d == 0 -> {
                emptyList()
            }

            ((1L shl d) - 1) * suffixes.size > MAX_DEFAULT_SUBSET_CANDIDATES -> {
                nonTrailingDefaulted.map { setOf(it) }
            }

            else -> {
                val followers = (1 until (1 shl d))
                    .flatMap { bits ->
                        val subset =
                            (0 until d).filter { bits and (1 shl it) != 0 }.map { nonTrailingDefaulted[it] }.toSet()
                        suffixes
                            .filterNot { suffix -> subset.size == 1 && suffix.isEmpty() }
                            .map { suffix -> subset + suffix }
                    }.sortedWith(compareBy({ it.size }, { dropped -> dropped.sumOf { 1 shl it } }))

                nonTrailingDefaulted.map { setOf(it) } + followers
            }
        }
    }

    private fun KFunctionDecl.valueClassMemberBridgeGap(prefix: String): String? = when {
        extensionReceiver != null -> {
            "$prefix with an extension receiver; the real form's receiver ordering is not bridged"
        }

        contextParameters.isNotEmpty() -> {
            "$prefix with a context parameter; the real form's context-argument ordering is not bridged"
        }

        isSuspend -> {
            "$prefix that is a suspend function; its Continuation-carrying real form is not bridged"
        }

        valueParameters.any { it.hasDefault } -> {
            $$"$$prefix with a default-valued parameter; kotlinc's <name>-<suffix>$default overload is not bridged"
        }

        valueParameters.any { it.isVararg } -> {
            "$prefix with a vararg parameter; the repeated-parameter bridge shape is not bridged"
        }

        returnType.isDirectResult() || valueParameters.any { it.type.isDirectResult() } -> {
            "$prefix taking or returning kotlin.Result directly; combining it with the Result box bridge is not bridged"
        }

        else -> {
            null
        }
    }

    private fun KTypeRef.isDirectResult(): Boolean = dottedName == "kotlin.Result" && !isNullable

    /**
     * Maps one Kotlin function to one or more [Scala3DefDef]s, the SINGLE shared mapping point for all
     * three routings (top-level facade, class member, object member): the ordinary, unchanged full-arity
     * one, PLUS one extra SYNTHESIZED overload per dropped-defaulted-parameter combination (below).
     *
     * When [this@mapFunction] carries an [KFunctionDecl.extensionReceiver], it becomes parameter clause 1
     * of the resulting [Scala3DefDef] ([Scala3DefDef.receiverParam]) — validated by the exact same
     * [Scala3TypeMapping.unrepresentableReason] machinery as every other type reference, so a generic
     * (applied) receiver type is rejected here for free, not specially handled. There is deliberately NO
     * grouping of same-receiver functions: measurement showed that Scala 3 itself desugars `extension (x:
     * T) { ... }` clauses into independent DEFDEFs before pickling, so one Kotlin extension function maps
     * to one independent [Scala3DefDef], exactly as any other function. This is also why two same-named
     * extension functions declared on different receiver types are intentionally BOTH emitted as sibling
     * members of their owner — that is exactly the Scala 3 overload shape required, and collapsing them
     * here would silently drop one.
     *
     * [jvmOwnerIsStatic] is passed IN by the caller, because this function cannot tell the three routings
     * apart from [this@mapFunction] alone -- true for a file-facade member (a static on the real Kotlin
     * host class), false for a plain object's member (an INSTANCE method reached through `INSTANCE`), and
     * false-but-irrelevant for a class/enum member (no module-class forwarder is ever built for a root
     * class's own methods).
     *
     * Each SYNTHESIZED overload drops a member of a strict TRAILING run of Kotlin default-valued
     * parameters, Scala-callable with that many fewer trailing arguments — `kettle-tasty-emitter`'s
     * runtime backing gives each a real forwarding body that computes kotlinc's own `<name>$default` mask
     * and `INVOKESTATIC`s it (`DefaultArgumentGroundTruthTest` measures that ABI). Returns `emptyList()` on
     * refusal (mirrors the old `mapFunction(...): Scala3DefDef?` returning null — every call site now
     * `flatMap`s instead of `mapNotNull`s).
     *
     * The trailing run gets one overload per dropped suffix length; a second, more general rule
     * additionally gives every non-empty SUBSET of the defaulted parameters that are NOT in the trailing
     * run its own overload dropping exactly that subset — alone, or combined with a trailing-suffix drop
     * (`fun f(a: Int, b: Int = 1, c: Int, d: Int = 2)` becomes callable as `f(a, c)` / `f(a, c, d = ..)` /
     * `f(a = .., c = ..)`, with `b` and/or `d` holding kotlinc's real defaults). One exclusion: a subset
     * drawn only from inside the trailing run gets no sibling of its own (the trailing-run overloads
     * already cover it, and a sibling would collide on erasure with one of them). The candidate count is
     * capped at `MAX_DEFAULT_SUBSET_CANDIDATES`; over the cap, only the single-parameter subsets are
     * generated, exactly as the trailing-run and single-drop rules alone would have produced, with no new
     * diagnostic.
     *
     * An ABSTRACT member (`fn.isAbstract`) gets the SAME overloads as a concrete one: each reduced-arity
     * overload is pickled as a concrete method backed by kotlinc's own shared `$default` static bridge,
     * while the unchanged full-arity def alone stays deferred. An extension receiver or a context
     * parameter also suppresses the extra overloads (the existing exclusion guard below, inherited
     * unchanged by the subset rule): kotlinc's `$default` leading-parameter shape for those combinations
     * was not part of `DefaultArgumentGroundTruthTest`'s measurement, so rather than guess, Kettle degrades
     * to the pre-existing behaviour (full-arity method only, defaults unrepresented) for exactly those
     * functions. A synthesized overload whose JVM-erased signature collides with an existing overload of
     * the same name is refused per-overload by `resolveDefaultOverloadCollisions` (the module still
     * compiles).
     */
    private fun KFunctionDecl.map(
        ownerFullName: String,
        jvmOwnerIsStatic: Boolean = true,
        ownerIsValueClass: Boolean = false,
    ): List<Scala3DefDef> = nullable {
        context(location) {
            val fullName = "$ownerFullName.$name"

            // Previously an UNUSED registry entry -- reified functions were
            // silently mapped as ordinary generic methods with no refusal at all: a `reified` type parameter
            // is achieved ENTIRELY by kotlinc inlining the function's SOURCE at every call site; its own
            // separately-compiled fallback method (kept for Java interop) carries no runtime type info a Scala
            // caller could ever supply, so calling it directly -- unavoidable, since Scala cannot inline Kotlin
            // source -- throws at runtime (measured: a real InvocationTargetException) rather than doing
            // anything useful. Refused here, before any other mapping, so the whole function is excluded from
            // TASTY with a located, categorised warning instead of being silently exposed as a runtime trap.
            if (typeParameters.any { it.isReified }) {
                refuseAndAbort(
                    UnsupportedConstruct.REIFIED_TYPE_PARAMETER,
                    "function",
                    fullName,
                    "has a reified type parameter -- only reachable via kotlinc's own source inlining, which " +
                        "a Scala caller can never trigger; the compiled fallback method has no representable " +
                        "runtime shape",
                )
            }

            // A value class's own static-only member ships behind a patched instance bridge; only the
            // shapes that bridge does not cover stay refused. Gated on ownerIsValueClass (matching this
            // check's two siblings below) because hasDispatchableTwin=false also means "a plain/companion
            // object's own static-only member" since the extractor-side fix widened that fact -- that
            // shape is bridged entirely differently (jvmOwnerIsStatic, no value-class erasure involved) and
            // must never hit this value-class-specific refusal.
            if (ownerIsValueClass && !hasDispatchableTwin) {
                valueClassMemberBridgeGap("is a static-only @JvmInline value class member")?.let { reason ->
                    refuseAndAbort(UnsupportedConstruct.VALUE_CLASS_MEMBER_BRIDGE, "function", fullName, reason)
                }
            }

            // A method-level type parameter is representable -- measurement showed the DEFDEF-level
            // TYPEPARAM's flags match constructorLevelTypeParam's shape exactly (no PRIVATE/LOCAL/variance), so
            // Scala3TreePickler needs no new writer, only this mapper-gate change. Reuse mapTypeParam, which
            // already refuses+diagnoses an unrepresentable bound or a multiple-upper-bounds shape via the
            // UnsupportedFeature registry. Kotlin method type parameters are always KVariance.INVARIANT (declaration-site variance
            // is a class-level construct in Kotlin), so mapVariance needs no special-casing here.
            val mappedTypeParams = typeParameters.map { param ->
                param.map(fullName, ownerIsMethod = true).nn()
            }
            if (isOutOfScope) {
                refuseAndAbort(
                    UnsupportedConstruct.CONTEXT_RECEIVER_OR_RAISE,
                    "function",
                    fullName,
                    "uses parameter kinds $skippedParameterKinds, which Kettle cannot represent",
                )
            }
            if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(name)) {
                refuseAndAbort(
                    UnsupportedConstruct.NON_IDENTIFIER_NAME,
                    "function",
                    fullName,
                    "name is not a plain identifier",
                )
            }

            // A table-stakes `@JvmInline value class` at a DIRECT non-nullable return
            // position erases to its underlying primitive/String; every other value-class shape (generic,
            // nullable, non-primitive underlying, nested) falls through to the unchanged unrepresentableReason
            // refusal.
            val erasedReturn = Scala3TypeMapping.tableStakesValueClassUnderlying(returnType)
            if (erasedReturn == null) {
                refuseAndAbortIfUnrepresentable(returnType, "function", fullName)
            }

            // Kotlin context parameters become a leading Scala 3 `using` clause. Each is
            // gated by the same representability machinery every other parameter gets -- an unrepresentable
            // context type refuses the whole function with a diagnostic rather than emitting a broken clause.
            // Measurement found EXTENSION_WITH_USING_IS_REPRODUCIBLE == true: the context+extension-receiver
            // combination needs no refusal here -- real scalac's own using-clause TASTY shape for it is exactly
            // what Kettle's existing receiverClause/splitClause/clause pickler machinery already produces once
            // a leading context clause is prepended.
            val contextParams = contextParameters.map { (name, type) ->
                if (!Scala3TypeMapping.PLAIN_IDENTIFIER.matches(name)) {
                    refuseAndAbort(
                        UnsupportedConstruct.NON_IDENTIFIER_NAME,
                        "contextual function",
                        fullName,
                        "its context parameter name '$name' is not a plain identifier",
                    )
                }
                refuseAndAbortIfUnrepresentable(type, "contextual function", fullName)
                Scala3Param(name, type.toScala3())
            }

            // Same direct-position erase as a value parameter -- a receiver is an ordinary leading
            // parameter at the real compiled ABI, so a table-stakes value class receiver (Meters, no
            // own type params, no interface) must erase here too, not fall through to class-derivation
            // representability: erasing is the already-proven, forwarder-backed path; boxing a value
            // class into a position kotlinc itself never boxes would typecheck from Scala and throw at
            // runtime, exactly the hazard this whole mechanism exists to avoid.
            val erasedReceiver = extensionReceiver?.let { Scala3TypeMapping.tableStakesValueClassUnderlying(it.type) }
            val receiverParam: Scala3Param? = extensionReceiver?.let { receiver ->
                erasedReceiver.onNull {
                    // Same machinery as every other type reference: a generic (applied) receiver type
                    // such as `Either<A, B>` is rejected here, not specially handled — this is a
                    // pre-existing limit, not specific to extension functions.
                    val receiverReason = Scala3TypeMapping.unrepresentableReason(receiver.type)
                    if (receiverReason != null) {
                        refuseAndAbort(
                            Scala3TypeMapping.unrepresentableConstruct(receiver.type)!!,
                            "extension function",
                            fullName,
                            receiverReason,
                        )
                    }
                }
                if (valueParameters.any { it.name == receiver.name }) {
                    refuseAndAbort(
                        UnsupportedConstruct.MEMBER_NAME_COLLISION,
                        "extension function",
                        fullName,
                        "its receiver name '${receiver.name}' collides with one of its own parameters",
                    )
                }
                Scala3Param(receiver.name, erasedReceiver ?: receiver.type.toScala3())
            }

            var valueClassMangledHost = erasedReturn != null || erasedReceiver != null
            // MEASURED: the real compiled host name is mangled only by a PARAMETER-position erasure --
            // a return-only erasure (`fun mint(raw: Long): UserId`) compiles to a plain, unmangled name.
            // Tracked separately from `valueClassMangledHost` (which stays return-inclusive, driving the
            // unrelated suspend/default-argument refusals below) to pick the correct host-name lookup.
            var realHostNameMangled = erasedReceiver != null
            val params = valueParameters.mapIndexed { index, vp ->
                // Same direct-position erase as the return type above.
                val erased = Scala3TypeMapping.tableStakesValueClassUnderlying(vp.type).onNull {
                    refuseAndAbortIfUnrepresentable(vp.type, "function", fullName)
                }
                if (erased != null) {
                    valueClassMangledHost = true
                    realHostNameMangled = true
                }
                // A NULLABLE value-class parameter is boxed, not erased -- but real kotlinc still
                // name-mangles it exactly like a direct-position one (measured: `show-YmLhRnQ`). Only a
                // RETURN position skips the mangle (return type never participates in JVM overload
                // resolution), so this check is parameter-scoped, mirroring the erase check above.
                if (erased == null && vp.type.isValueClass && vp.type.isNullable) {
                    valueClassMangledHost = true
                    realHostNameMangled = true
                }

                if (vp.isVararg && index != valueParameters.lastIndex) {
                    refuseAndAbort(
                        UnsupportedConstruct.OTHER,
                        "function",
                        fullName,
                        "its vararg parameter '${vp.name}' is not the last parameter; Scala 3 requires a " +
                            "repeated parameter to be last in its clause",
                    )
                }

                // A value-class-erased repeated parameter is unmeasured and outside this phase's locked
                // scope -- refuse rather than pickle a shape nothing has proven.
                if (erased != null && vp.isVararg) {
                    refuseAndAbort(
                        UnsupportedConstruct.VALUE_CLASS,
                        "function",
                        fullName,
                        "its vararg parameter '${vp.name}' erases to a @JvmInline value class underlying " +
                            "type; a value-class-erased repeated parameter is not yet representable",
                    )
                }

                // Abstract member, direct Result param: no DirectBoxBridge to hide behind, so pickle
                // the real raw-erased Object type directly instead of Result[T].
                val mapped = erased ?: if (isAbstract && vp.type.dottedName == "kotlin.Result" && !vp.type.isNullable) {
                    Scala3TypeRef.OBJECT
                } else {
                    vp.type.toScala3()
                }
                if (vp.isVararg && mapped.simpleName == "Array" && mapped.typeArguments.singleOrNull()?.let {
                        it.packageName == "scala" && it.simpleName in SCALA_PRIMITIVE_NAMES
                    } == true
                ) {
                    refuseAndAbort(
                        UnsupportedConstruct.OTHER,
                        "function",
                        fullName,
                        "its vararg parameter '${vp.name}' has a JVM-primitive element type; only " +
                            "reference element types are supported",
                    )
                }

                Scala3Param(vp.name, mapped, isVararg = vp.isVararg)
            }

            // A DIRECT, non-nullable kotlin.Result<T> reference -- the position real kotlinc compiles
            // to a bare java.lang.Object, never box-impl'd. Computed from the ORIGINAL KTypeRef (still
            // nullability-aware), before .toScala3() drops it -- a nullable or generic-argument-nested
            // Result position (kotlinc already boxes those itself) deliberately stays unmarked. Result
            // is always excluded from tableStakesValueClassUnderlying (erasedReturn/erased above are
            // always null for it), so no interaction with the value-class erase path exists here.
            // Scoped to concrete members only -- an abstract member has no forwarder to bridge.
            val directBridgeReturn = !isAbstract && returnType.dottedName == "kotlin.Result" && !returnType.isNullable
            val directBridgeParamIndices = if (isAbstract) {
                emptySet()
            } else {
                valueParameters
                    .asSequence()
                    .withIndex()
                    .filter { (_, vp) -> vp.type.dottedName == "kotlin.Result" && !vp.type.isNullable }
                    .map { it.index }
                    .toSet()
            }
            // The receiver is the same direct position, checked against the ORIGINAL extensionReceiver's
            // KTypeRef for the identical reason: a nullable or generic-argument-nested receiver is already
            // boxed by kotlinc itself. Scoped to concrete members only, same as the return/param siblings
            // above -- an abstract member has no forwarder to bridge.
            val receiverType = extensionReceiver?.type
            val directBridgeReceiver =
                !isAbstract && receiverType != null && receiverType.dottedName == "kotlin.Result" &&
                    !receiverType.isNullable

            // A value-class-mangled function with a Kotlin default parameter is a documented narrow
            // gap -- the reduced-arity default overload would need its own mangled-name resolution AND kotlinc's
            // `<name>$default` is itself mangled; deferred. Refuse the whole function with a located diagnostic
            // rather than emit a forwarder that cannot resolve.
            if (valueClassMangledHost && valueParameters.any { it.hasDefault }) {
                refuseAndAbort(
                    UnsupportedConstruct.VALUE_CLASS,
                    "function",
                    fullName,
                    "takes or returns a @JvmInline value class AND has a default-valued parameter; the " +
                        "name-mangled reduced-arity overload is not yet representable",
                )
            }

            // The interaction between the trailing Continuation parameter and kotlinc's own
            // `<name>$default` mask-based overload synthesis has not been measured against a real
            // fixture (SUSPEND-02 SC4) -- refusing the whole function rather than emitting an unverified
            // shape, mirroring the valueClassMangledHost+default precedent immediately above.
            if (isSuspend && valueParameters.any { it.hasDefault }) {
                refuseAndAbort(
                    UnsupportedConstruct.SUSPEND_DEFAULT_ARGUMENT_COMPOUNDING,
                    "function",
                    fullName,
                    "is a suspend function AND has a default-valued parameter; the interaction between the " +
                        $$"trailing Continuation parameter and kotlinc's own $default overload synthesis has not " +
                        "been measured against a real fixture (SUSPEND-02 SC4) -- refusing rather than emitting " +
                        "an unverified shape",
                )
            }

            // 51-04's own real end-to-end measurement: SuspendRuntimeBacking.verify (51-03) performs an
            // EXACT host-name/descriptor lookup only for a suspend forwarder, never consulting
            // hostNameResolution/KOTLIN_VALUE_CLASS_MANGLED the way an ordinary forwarder does -- so a
            // value-class-erased suspend function's real, kotlinc-mangled host method name is never found
            // and its forwarder is silently SKIPPED, even though the function's own TASTY signature would
            // otherwise still be emitted (a real, measured NoSuchMethodError-shaped trap). Refused here,
            // before emission, mirroring the suspend+default-argument refusal immediately above.
            if (isSuspend && valueClassMangledHost) {
                refuseAndAbort(
                    UnsupportedConstruct.SUSPEND_VALUE_CLASS_COMPOUNDING,
                    "function",
                    fullName,
                    "is a suspend function AND takes or returns a @JvmInline value class; the real compiled " +
                        "host method's name-mangled form is not resolvable by the suspend forwarder's exact " +
                        "host-name lookup (measured: a real, located runtime-backing skip, SUSPEND-02 SC4) -- " +
                        "refusing rather than emitting a signature with no working forwarder behind it",
                )
            }

            // A kotlin.Any return needs nothing special: the real host boxes the value itself and returns
            // an Object. A bare type-parameter return stays refused -- its boxing depends on the call site.
            if (valueClassMangledHost && returnType.isTypeParameterRef) {
                refuseAndAbort(
                    UnsupportedConstruct.VALUE_CLASS,
                    "function",
                    fullName,
                    "takes or returns a @JvmInline value class AND returns a type parameter; whether the " +
                        "returned value class is boxed depends on the call site's type argument",
                )
            }

            // Scala3DefDef's own invariants THROW on a collision; a throw inside the mapper is not a
            // diagnostic, it aborts the whole module. Refuse explicitly, in the mapper's own established
            // refuse-and-return-null style, before ever constructing the Scala3DefDef.
            if (contextParams.any { cp -> params.any { it.name == cp.name } } ||
                (receiverParam != null && contextParams.any { it.name == receiverParam.name })
            ) {
                refuseAndAbort(
                    UnsupportedConstruct.MEMBER_NAME_COLLISION,
                    "contextual function",
                    fullName,
                    "one of its context parameter names collides with its receiver or one of its own parameters",
                )
            }

            // The trailing `using Continuation[T]` clause 51-01 built the pickler-side machinery for --
            // T is the function's own real (possibly value-class-erased) return type, never the
            // pickler's own `T | CoroutineSuspended` wrap (that stays Scala3TreePickler's job). `$completion`
            // is a fixed, Kettle-synthesized identifier that can never collide with a Kotlin-sourced name
            // (Kotlin identifiers cannot start with `$` followed by a reserved word this way in source, and
            // this is never a real Kotlin-sourced parameter name).
            val trailingUsingParam = ifOrNull(isSuspend) {
                Scala3Param($$"$completion", Scala3TypeRef.continuation(returnType.toScala3()))
            }

            val valueClassMemberBridge = ownerIsValueClass && (!hasDispatchableTwin || realHostNameMangled)
            if (valueClassMemberBridge && hasDispatchableTwin) {
                valueClassMemberBridgeGap("is a name-mangled @JvmInline value class member")?.let { reason ->
                    refuseAndAbort(UnsupportedConstruct.VALUE_CLASS_MEMBER_BRIDGE, "function", fullName, reason)
                }
            }

            val primary = Scala3DefDef(
                name = name,
                returnType = erasedReturn
                    ?: (
                        if (isAbstract && returnType.dottedName == "kotlin.Result" && !returnType.isNullable) {
                            Scala3TypeRef.OBJECT
                        } else {
                            returnType.toScala3()
                        }
                    ),
                typeParams = mappedTypeParams,
                receiverParam = receiverParam,
                contextParams = contextParams,
                params = params,
                hasParamClause = true,
                jvmOwnerInternalName = jvmOwnerInternalName,
                jvmOwnerIsStatic = jvmOwnerIsStatic,
                valueClassMangledHost = realHostNameMangled,
                isAbstract = isAbstract,
                jvmMethodName = jvmMethodName,
                suspendClause = trailingUsingParam?.let(::SuspendClause),
                directBridgeReturn = directBridgeReturn,
                directBridgeParamIndices = directBridgeParamIndices,
                directBridgeReceiver = directBridgeReceiver,
                valueClassMemberBridge = valueClassMemberBridge,
            )

            // Default-value overloads: no context parameter, and EITHER no extension receiver OR a
            // JVM-static owner. An ABSTRACT member is now INCLUDED here too -- each synthesized
            // overload is pickled concrete (`isAbstract = false` below), backed by kotlinc's own
            // shared `$default` static bridge; only `primary` (the unchanged full-arity def) stays
            // deferred. `params`/`fn.valueParameters` are the same length and order (the loop above
            // builds `params` by iterating `fn.valueParameters` 1:1), so index-aligning them is safe.
            if (contextParams.isNotEmpty()) {
                return listOf(primary)
            }
            val forwarders = mutableListOf<Scala3DefDef>()

            if (receiverParam == null || jvmOwnerIsStatic) {
                // A strict TRAILING run of Kotlin default-valued value
                // parameters gets one extra Scala-callable overload per dropped suffix length.
                val trailingDefaultRun = valueParameters.asReversed().takeWhile { it.hasDefault }.size
                if (trailingDefaultRun > 0) {
                    forwarders += (1..trailingDefaultRun).map { dropCount ->
                        val keepCount = params.size - dropCount
                        val droppedParams = params.subList(keepCount, params.size).toNonEmpty()
                        val mask = (keepCount until params.size).sumOf { 1 shl it }
                        primary.copy(
                            params = params.subList(0, keepCount).toList(),
                            isAbstract = false,
                            synthesis = Scala3DefaultForward(droppedParams = droppedParams, mask = mask),
                            // A dropped-suffix overload's own params list shrinks -- keep only indices
                            // that still exist, so Scala3DefDef's own indices-in-range invariant never
                            // trips. DIRECT_BOX_BRIDGE never bridges a defaultForward sibling anyway
                            // (it forwards through kotlinc's own $default bounce, a different real host
                            // ABI entirely) -- this is purely a safety clamp, not a behavior this
                            // sibling needs.
                            directBridgeParamIndices = directBridgeParamIndices.filter { it < keepCount }.toSet(),
                        )
                    }
                }

                // Every non-empty subset of the non-trailing defaulted parameters -- alone, or unioned
                // with a trailing-suffix drop -- gets its own overload (the size-1 subsets ARE the
                // single-drop siblings this loop used to build on its own). Each forwarder's body
                // still bounces through kotlinc's own real `<name>$default` method with the subset's
                // mask; no Scala default-getter is needed for that. A subset drawn only from inside
                // the trailing run stays excluded, apart from the trailing-block shapes below, which
                // keep a function-typed last parameter and so cannot share a suffix sibling's erasure
                // unless the pre-filter drops them (nonTrailingDefaulted's own range already excludes
                // it): on a same-typed signature it would collide on erasure with a trailing-suffix
                // sibling above (e.g. `sum3(a, b = 10, c = 100)`: drop-b-only would erase to the same
                // `(II)I` the drop-c suffix sibling already owns). Already-shipped siblings (the
                // trailing suffixes above, then each single non-trailing index) are generated first,
                // so a collision in resolveDefaultOverloadCollisions below only ever refuses a NEW
                // candidate, never displaces one of them. Over MAX_DEFAULT_SUBSET_CANDIDATES
                // candidates, only the single-index siblings are generated, exactly as before --
                // silently, with no new diagnostic.
                val trailingRunStart = params.size - trailingDefaultRun
                val nonTrailingDefaulted = (0 until trailingRunStart).filter { valueParameters[it].hasDefault }
                val suffixes =
                    listOf(emptySet<Int>()) +
                        (1..trailingDefaultRun).map { k -> (params.size - k until params.size).toSet() }

                fun forwarderDropping(dropped: Set<Int>): Scala3DefDef = primary.copy(
                    params = params.filterIndexed { i, _ -> i !in dropped },
                    isAbstract = false,
                    synthesis = Scala3DefaultForward(
                        droppedParams = dropped.sorted().map { params[it] }.toNonEmpty(),
                        mask = dropped.sumOf { 1 shl it },
                    ),
                    // Generalizes the single-index safety clamp above to an arbitrary dropped SET:
                    // every bridged index that is itself dropped is excluded, and every surviving
                    // index shifts down by however many dropped indices precede it.
                    directBridgeParamIndices = directBridgeParamIndices
                        .filter { it !in dropped }
                        .map { i -> i - dropped.count { it < i } }
                        .toSet(),
                )
                for (dropped in defaultOverloadDroppedIndexSets(nonTrailingDefaulted, suffixes)) {
                    forwarders += forwarderDropping(dropped)
                }

                // Kotlin's trailing-lambda call passes a positional prefix of the defaulted parameters and then the block
                // alone, so each prefix length gets a flat overload that keeps the block. A candidate whose erasure an
                // earlier sibling already owns is dropped silently instead of refused: it adds a call shape, and its
                // absence breaks no existing one.
                val lastParam = valueParameters.lastOrNull()
                if (trailingDefaultRun >= 2 && lastParam != null && lastParam.type.isKotlinFunctionType()) {
                    val blockIndex = params.size - 1
                    val occupied = (listOf(primary) + forwarders).mapTo(mutableSetOf()) { jvmOverloadKey(it) }
                    for (k in 1 until trailingDefaultRun) {
                        val candidate = forwarderDropping((blockIndex - k until blockIndex).toSet())
                        if (occupied.add(jvmOverloadKey(candidate))) forwarders += candidate
                    }
                }
            }

            // A Kotlin `operator`-flagged function whose name matches a recognized Scala operator
            // convention (measured by javap: the compiled JVM method name is UNCHANGED by `operator`, e.g.
            // `plus`/`get`/`invoke` -- Scala instead relies on the METHOD NAME matching its own symbolic/
            // `apply`/`update` conventions) gets one extra alias forwarding to the real, unchanged, plain-named
            // method. Deliberately excludes `contains` (Scala already calls a plain-named `contains` method
            // directly, no alias needed) and `compareTo`/`rangeTo`/`plusAssign`-style compound-assignment
            // operators (a different Scala mechanism -- `Ordered`, `Range`, `var`-rebinding -- not a simple
            // rename; a separate, larger problem if ever revisited).
            // An operator alias forwarding to a name-mangled value-class method is out of
            // table-stakes scope (the alias would need the same .class-scan resolution); skip it.
            // Still excludes an ABSTRACT member -- unlike a default-value overload's `$default`
            // INVOKESTATIC bounce, `OperatorAliasRuntimeBacking.emitBody` always emits a hardcoded,
            // unconditional `INVOKEVIRTUAL` to the real method, which is invalid bytecode against an
            // interface's own abstract member (needs `INVOKEINTERFACE`) -- unverified, out of DEFARG-04's
            // own narrow scope. Also excludes a marked bridge member of either shape: an alias would
            // INVOKEVIRTUAL a method that only exists after the emitter's own bridge patching runs.
            if (!isAbstract && isOperator && !valueClassMangledHost && !valueClassMemberBridge) {
                OPERATOR_ALIAS_MAP[name]?.let { aliasName ->
                    // Scala 3's prefix-unary convention (`-v`, `!v`) requires the method be declared with NO
                    // parameter clause AT ALL -- `def unary_-: Vec`, never `def unary_-(): Vec` -- ground-truth
                    // measured (real scalac 3.x, OperatorOverloadAcceptanceTest): a paramful nullary alias
                    // rejects bare prefix syntax ("method unary_- ... must be called with () argument"),
                    // forcing callers to write `v.unary_-()` explicitly instead. This mirrors the SAME
                    // hasParamClause = false idiom CaseClassSynthesis/EnumSynthesis already use for their own
                    // genuinely-nullary synthesized members (toString/hashCode/productArity/...) -- every OTHER
                    // Kotlin-derived member, including this SAME function's own primary plain-named copy, keeps
                    // hasParamClause = true unconditionally (Kotlin call syntax always uses explicit parens,
                    // even for a zero-arg method).
                    // EXCEPT when `primary` itself is a Kotlin EXTENSION function (receiverParam != null):
                    // Scala3DefDef's own invariant requires hasParamClause = true whenever a receiver is
                    // present -- a real kotlin-stdlib crash (operator fun T.unaryMinus() declared as an
                    // extension) hit this exact combination (BISECT probe, minimal fix only).
                    val isUnaryAlias = aliasName.startsWith("unary_")
                    forwarders += primary.copy(
                        name = aliasName,
                        synthesis = Scala3OperatorAlias(Name(name)),
                        hasParamClause = !isUnaryAlias || primary.receiverParam != null,
                    )
                }
            }

            // An @JvmName-renamed declaration is reachable in real Kotlin bytecode under a name the
            // Kotlin source never spells (http4k's `@JvmName("create") operator fun invoke`). Expose that REAL name as
            // an additional, ordinarily-named Scala member pointing at the SAME declaration -- without this, `create`
            // is absent from the derived .tasty's own names table and a Scala consumer's `Response.create(...)` fails
            // to COMPILE, not merely at runtime (measured). Deliberately NOT gated on `fn.isOperator`:
            // @JvmName divergence is independent of the operator modifier. Still excludes an ABSTRACT
            // member for the same reason as the operator alias above: this alternate-named alias is
            // unverified against an abstract member's real ABI, and out of DEFARG-04's own narrow scope.
            // Also excludes a marked value-class member bridge (either shape): unlike a genuine, author-
            // chosen `@JvmName` divergence, `jvmMethodName` here is kotlinc's OWN internal ABI-mangling
            // hash suffix -- a nonsensical, redundant extra Scala member to expose -- and a `.copy()`
            // alias inherits `valueClassMemberBridge = true` too, which would mark a SECOND bridge
            // candidate whose own name IS the real mangled name; `ValueClassMemberBridgeRuntimeBacking`'s
            // resolve() always looks for a FURTHER `<hostName>-<hash>` suffix beyond `hostName`, so that
            // second candidate can never resolve (measured: 62.1-03's own real kotlin.time.Duration
            // proof -- every arithmetic member's alias entry produced a spurious skip).
            // Same reasoning applies to `realHostNameMangled` (an ORDINARY function/member whose own
            // PARAMETER directly erases to a value class's underlying, e.g. `render`/`twice`/`metersRaw`):
            // its `jvmMethodName` is ALSO kotlinc's own mangle, not an author `@JvmName`, and
            // `ModuleFacadeRuntimeBacking`'s `KOTLIN_VALUE_CLASS_MANGLED` resolution for THIS alias would
            // scan for a further `<hostName>-<hash>` suffix beyond the already-mangled `hostName` --
            // exactly the same never-resolves shape, measured via a real derive of `render`: it silently
            // skips a redundant, nonexistent alias while the primary, plain-named `render` forwarder
            // itself already resolves and executes correctly.
            if (!isAbstract && !valueClassMemberBridge && !realHostNameMangled) {
                jvmMethodName?.let { realJvmName ->
                    forwarders += primary.copy(name = realJvmName)
                }
            }

            // Refuse any synthesized overload whose JVM-erased signature collides with an earlier
            // entry of the same name (e.g. `fun clash(a, b = 1, c, d = 2)` -- drop-d and drop-b both erase to
            // `(III)`). Done here, with this function's own precise `fn.location`, so a single-declaration
            // collision names the function's real source line; the same pass is also chained at every mapped-
            // function call site to catch a cross-declaration collision.
            (listOf(primary) + forwarders).resolveDefaultOverloadCollisions(ownerFullName)
        }
    }.orEmpty()

    private fun KPropertyDecl.map(
        ownerFullName: String,
        jvmOwnerIsStatic: Boolean = true,
        ownerIsValueClass: Boolean = false,
        eraseValueClass: Boolean = false,
        abstractAccessorBridged: Boolean = false,
    ): Scala3ValDef? = nullable {
        context(location) {
            // kotlinc erases a table-stakes value class at a class property's field and accessors.
            val erased = ifOrNull(eraseValueClass) { Scala3TypeMapping.tableStakesValueClassUnderlying(type) }.onNull {
                refuseAndAbortIfUnrepresentable(type, "property", "$ownerFullName.$name")
            }
            // Mirrors KFunctionDecl.map's own `valueClassMemberBridge` computation -- a property getter
            // has no params/receiver/suspend shape to gap-check (unlike a method), so this is simply
            // "owned by a value class AND no real instance-dispatchable getter form exists".
            Scala3ValDef(
                name,
                erased ?: type.toScala3(),
                jvmOwnerInternalName = jvmOwnerInternalName,
                jvmOwnerIsStatic = jvmOwnerIsStatic,
                isMutable = isMutable,
                // `prop.isAbstract` was NOT read anywhere in this mapper before this
                // change -- thread it into the constructed Scala3ValDef.
                isAbstract = isAbstract,
                jvmGetterName = jvmGetterName,
                jvmFieldName = jvmFieldName,
                // Abstract property: alias to the real JVM accessor name, or overrides go unimplemented.
                // Also extended to a CONCRETE property that itself overrides something (e.g. a kotlinc
                // DELEGATED_MEMBER forwarder implementing an interface member) -- @targetName does not
                // propagate from an abstract declaration to its override, so the override needs the SAME
                // alias or scalac treats the two as unrelated, ambiguous members (measured: delegated
                // `var cursor`). NOT extended to concrete properties in general -- measured regression
                // (Arrow Either/Option, JvmStaticObjectMember, ValueClass, TypeAlias): a concrete property
                // that overrides nothing has no real accessor name to match, so aliasing it to the naive
                // getX convention creates a spurious duplicate/ambiguous overload instead.
                // A fresh abstract property of a top-level class is the exception: dotc makes every Scala
                // override repeat an inherited @targetName (E164), so it stays unaliased and the emitter
                // patches a two-way name bridge onto the class instead (RuntimeBackingSpec's
                // propertyNameBridges). An abstract OVERRIDE keeps the alias -- bridging it could shadow
                // a final accessor kotlinc already generated higher up (AbstractList.size).
                targetName = ifOrNull((isAbstract && !abstractAccessorBridged) || isOverride) { jvmGetterName },
                valueClassMemberBridge = ownerIsValueClass && !hasDispatchableTwin,
            )
        }
    }

    context(ownerLocation: KSourceLocation)
    private fun KTypeParam.map(
        ownerFullName: String,
        ownerIsClass: Boolean = false,
        ownerIsMethod: Boolean = false,
    ): Scala3TypeParam? = nullable {
        // Real kotlinc always erases a multi-bound type parameter with a class bound first, regardless of
        // `where`-clause declaration order -- interface bounds keep their relative declaration order after
        // it (ground-truth kotlinc+javap check). `sortedBy` is a stable sort, so this only moves a class
        // bound forward; interface-only or class-only bound lists are unaffected.
        val remainingBounds = upperBounds
            .filter { bound ->
                refuseAndAbortIfUnrepresentable(bound, "type parameter", "$ownerFullName.$name")
                bound.toScala3().dottedName != "java.lang.Object"
            }.sortedBy { it.isInterface }

        // A type parameter with 2+ representable upper bounds becomes a Scala 3
        // intersection bound (`T <: A & B`) -- the first bound in `upperBound`, bounds 2..n in
        // `additionalUpperBounds`. The `0 -> Any` and `1 -> single` behaviours fall straight out: `drop(1)`
        // on a 0- or 1-element list is empty. The per-bound `unrepresentableReason` refusal in the
        // `remainingBounds` filter above still refuses a multi-bound with one unrepresentable bound.
        val mapped = remainingBounds.map { it.toScala3() }

        // A single self-referencing class bound (`Sorter<T : Comparable<T>>`) is pickled with address-based
        // references; several bounds, or a bound naming another type parameter, have no measured TASTY form yet.
        if (ownerIsClass && mapped.any { it.isApplied }) {
            val appliedBound = mapped.first { it.isApplied }
            if (remainingBounds.size > 1 || remainingBounds.any { boundReferencesOtherTypeParam(it, name) }) {
                refuseAndAbort(
                    UnsupportedConstruct.CLASS_LEVEL_APPLIED_FBOUND,
                    "type parameter",
                    "$ownerFullName.$name",
                    "class-level bound '$appliedBound' is one of several bounds or references another type parameter; " +
                        "Kettle cannot yet emit this shape for a real Scala consumer",
                )
            }
        }

        // A METHOD-level type
        // parameter whose own upper bound transitively references itself (`fun <T : Comparable<T>>
        // maxOf(...)`) USED to hit a descriptor bug: the module-facade forwarder's erasure table erased the
        // bounded method type-param to `Object` in its descriptor, mismatching kotlinc's real, bound-erased
        // method. This was fixed for the SINGLE-bound case: a `typeParamBounds: Map<String, Scala3TypeRef>`
        // threaded into the bound-aware `JvmErasure.descriptorOf`, via `def.typeParams.associate { it.name to
        // it.upperBound }` at `VarargOverloadDisambiguation`'s method-forwarder call site, now erases a single bound
        // to that bound's OWN raw erasure (`Ljava/lang/Comparable;`), matching kotlinc's real
        // `(Ljava/lang/Comparable;Ljava/lang/Comparable;)Ljava/lang/Comparable;` descriptor -- confirmed by
        // fresh kotlinc+javap ground truth. The single-bound case is therefore SUPPORTED; the guard below
        // is narrowed, not deleted, to `remainingBounds.size > 1`.
        //
        // The MULTI-bound case (`where T : Comparable<T>, T : Serializable`) remains refused -- NOT because
        // of Object erasure anymore, but because Kotlin erases a multi-bound method type parameter to its
        // FIRST bound while Scala's `TypeErasure.erasedGlb` uses a lexicographic tie-break
        // (`Comparable & Serializable` -> `Serializable` in Scala, `Comparable` in Kotlin) -- a real,
        // still-unfixed descriptor divergence, descoped to v2; do NOT fix `TypeErasure.erasedGlb`'s
        // ordering here. `FBoundedMethodTypeParamNarrowingTest` pins this exact boundary -- do not widen
        // or delete this guard without updating that test's own KDoc first.
        //
        // A SIBLING-typed bound (Arrow's `Atomic.update <V, U: V, R>` -- U's bound is V, not U) is NOT
        // self-referential and must NOT be refused; `boundReferencesTypeParam` below only matches when
        // `param.name` itself appears, transitively, inside one of `param`'s own upper bounds' type
        // arguments -- untouched by this narrowing.
        if (ownerIsMethod && remainingBounds.size > 1 && remainingBounds.any { boundReferencesTypeParam(it, name) }) {
            refuseAndAbort(
                UnsupportedConstruct.FBOUNDED_METHOD_TYPE_PARAMETER,
                "type parameter",
                "$ownerFullName.$name",
                "the method type parameter has MULTIPLE upper bounds and one of them references itself; " +
                    "Kotlin erases a multi-bound to its FIRST bound while Scala's TypeErasure.erasedGlb " +
                    "uses a lexicographic tie-break, so Kettle's forwarder descriptor cannot match " +
                    "kotlinc's erased signature for this case; only the single-bound case is supported.",
            )
        }

        // An enclosing-class-type-parameter-bound refuse (ENCLOSING_CLASS_TYPE_PARAM_BOUND) used to live
        // here. It was removed once the pickler crash it guarded against was fixed -- Scala3TreePickler
        // .defDef now threads its real enclosing Scala3ClassDef through selfAwareConstructorLevelTypeParam,
        // so a method type parameter bounded by an enclosing class type parameter emits a real
        // TYPEREF -> THIS -> TYPEREF <owner> chain. The corresponding UnsupportedConstruct enum entry is
        // RETAINED but unused, per UnsupportedFeature.kt's retained-but-unused convention.

        return Scala3TypeParam(
            name = name,
            variance = this.variance.toScala3(),
            upperBound = mapped.firstOrNull() ?: Scala3TypeRef.ANY,
            additionalUpperBounds = mapped.drop(1),
        )
    }

    /** True when [bound] transitively refers to the type parameter named [paramName] in one of its own type arguments. */
    private fun boundReferencesTypeParam(bound: KTypeRef, paramName: String): Boolean = bound.typeArguments.any { arg ->
        (arg.isTypeParameterRef && arg.simpleName == paramName) || boundReferencesTypeParam(arg, paramName)
    }

    /** True when [bound] transitively refers to a type parameter other than [paramName] in its type arguments. */
    private fun boundReferencesOtherTypeParam(bound: KTypeRef, paramName: String): Boolean =
        bound.typeArguments.any { arg ->
            (arg.isTypeParameterRef && arg.simpleName != paramName) || boundReferencesOtherTypeParam(arg, paramName)
        }

    private fun KVariance.toScala3(): Scala3Variance = when (this) {
        KVariance.INVARIANT -> Scala3Variance.INVARIANT
        KVariance.IN -> Scala3Variance.CONTRAVARIANT
        KVariance.OUT -> Scala3Variance.COVARIANT
    }

    context(location: KSourceLocation)
    private fun refuse(
        construct: UnsupportedConstruct,
        kind: String,
        fullName: String,
        reason: String?,
    ): Nothing? {
        if (reason != null) {
            unsupported += UnsupportedFeature(construct, kind, fullName, reason, location)
        }
        return null
    }

    context(_: BreakContext, location: KSourceLocation)
    private fun refuseAndAbort(
        construct: UnsupportedConstruct,
        kind: String,
        fullName: String,
        reason: String,
    ): Nothing? {
        unsupported += UnsupportedFeature(construct, kind, fullName, reason, location)
        abort()
    }

    // fallbackConstruct only matters for the type-alias site, where unrepresentableConstruct(this) can be
// null (no single offending inner type) even though unrepresentableReason(this) is not.
    context(_: BreakContext, location: KSourceLocation)
    private fun refuseAndAbortIfUnrepresentable(
        ref: KTypeRef,
        kind: String,
        fullName: String,
        fallbackConstruct: UnsupportedConstruct? = null,
    ) {
        when (val reason = Scala3TypeMapping.unrepresentableReason(ref)) {
            is String -> {
                val construct = Scala3TypeMapping.unrepresentableConstruct(ref) ?: fallbackConstruct
                refuseAndAbort(construct!!, kind, fullName, reason)
            }

            else -> {
                if (ref.dottedName in refusedNestedTypeNames) {
                    refuseAndAbort(
                        UnsupportedConstruct.NESTED_TYPE_REFERENCE,
                        kind,
                        fullName,
                        "references ${ref.dottedName}, a nested enum class/object Kettle already refused as not " +
                            "representable; the reference cannot be emitted either",
                    )
                }
            }
        }
    }
}
