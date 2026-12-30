@file:OptIn(ExperimentalStdlibApi::class)
@file:JvmName("RuntimeBackingSpecBuildersKt")
@file:JvmMultifileClass

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Accessor
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CaseClass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.CopyOverload
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.EnumClass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ModuleFacade
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.PlainAccessors
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassErasureBridge
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.ValueClassMemberBridgeRoot
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ConstructorApply
import halotukozak.kettle.model.scala3.Scala3CopyOverload
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.model.scala3.Scala3ValRole
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * A private nested class or object is a hidden implementor of a sealed type that exists in the Scala view only;
 * no client can name it and its real JVM class (if any) is the Kotlin compiler's, so neither walk below writes
 * a spec for it or for anything hosted beneath it.
 *
 * One [RuntimeBackingSpec] per STANDALONE nested singleton in [objectDef] — a `nestedObjects`
 * entry with NO matching `nestedClasses` sibling, i.e. a Kotlin `object`/`data object` that is a
 * sealed-hierarchy child declared in its parent's class body (http4k's real `sealed class BodyMode
 * { data object Memory }` shape). Without this, `Body2.Mem` would TYPECHECK (once the
 * mapper/pickler routes it) but fail at EXECUTION with a missing `MODULE$`, exactly like the
 * top-level `object` gap [ModuleFacade] already closed.
 * [JvmDescriptors.internalNameOf] does the SAME `$`-joining [nestedSpecsFor] already uses for a
 * nested case class's companion — no second owner-computation path. Recurses into the standalone
 * object's own [Scala3ObjectDef.nestedObjects] for symmetry with [nestedSpecsFor]'s own recursion,
 * even though the current mapper never nests one two levels deep.
 */
private fun standaloneNestedModuleSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
    mutableListOf<RuntimeBackingSpec>().also {
        standaloneNestedModuleSpecsForFunction(NestedWalk(objectDef, null, null, it))
    }

/**
 * One step of the walk over nested objects and classes: [objectDef], the owner of [objectDef] itself (`null` for a
 * top-level object, so an object hosted in a nested class companion qualifies its own nested objects by the real
 * chain `Outer$Mid$Deep$`, not by a flat `pkg.Mid`), the internal name of [objectDef]'s own reference when the
 * caller already knows it (`null` otherwise), so a nested object is named from its parent's name instead of by
 * walking the whole owner chain again, and the one list every spec is appended to, so no level copies the list
 * below it.
 */
private data class NestedWalk(
    val objectDef: Scala3ObjectDef,
    val objectOwner: Scala3TypeRef?,
    val objectInternalName: JvmInternalName?,
    val out: MutableList<RuntimeBackingSpec>,
)

private val standaloneNestedModuleSpecsForFunction: DeepRecursiveFunction<NestedWalk, Unit> =
    DeepRecursiveFunction { (objectDef, objectOwner, objectInternalName, out) ->
        val pairedNames = objectDef.nestedClasses.map { it.simpleName }.toSet()
        val ownerRef = objectDef.ownRef(objectOwner)
        val ownerInternalName by lazy { objectInternalName ?: JvmDescriptors.internalNameOf(ownerRef) }
        for (nested in objectDef.nestedObjects.filterNot { it.simpleName in pairedNames || it.isPrivate }) {
            val nestedRootInternalName = ownerInternalName.child(nested.simpleName.toString())
            val facade = RuntimeBackingSpec.facadeForwarders(nested)
            out += ModuleFacade(
                rootInternalName = nestedRootInternalName,
                moduleInternalName = JvmInternalName("$nestedRootInternalName\$"),
                simpleName = nested.simpleName,
                facade = facade,
                interfaceInternalNames = nested.traitParents.map { JvmDescriptors.internalNameOf(it) },
            )
            nestedSpecsForFunction.callRecursive(NestedWalk(nested, ownerRef, nestedRootInternalName, out))
        }
    }

/**
 * The [PlainAccessors] spec for a class's own constructor `val`/`var` properties — shared by the
 * top-level `ownSpec` branch above and [nestedSpecsFor] below, so a nested plain class gets exactly
 * the same accessor resolution ([PlainAccessorRuntimeBacking]) a top-level one already does.
 *
 * Excludes an `isAbstract` [Scala3ValDef]: an abstract property (e.g. an open class re-declaring an
 * inherited Kotlin interface property, like `kotlin.collections.AbstractList` re-abstracting
 * `Collection.size`) has no concrete implementation on THIS class to back -- real, measured crash
 * without this filter: `PlainAccessorRuntimeBacking` wrote a brand-new, non-final `size()` forwarder
 * directly onto `AbstractList.class` (`INVOKEVIRTUAL getSize(); IRETURN`), which collides with the
 * REAL, inherited, Kotlin-compiled `AbstractCollection.size()` -- a permanently `final` Java-interop
 * bridge method completely unrelated to this property's own getter -- producing a real JVM
 * `IncompatibleClassChangeError: class AbstractList overrides final method
 * AbstractCollection.size()I` the moment anything loads the class. A genuinely abstract property has
 * nothing to forward to yet; only a concrete class further down the hierarchy should ever get backing
 * for it.
 *
 * Also excludes a `valueClassMemberBridge` [Scala3ValDef] (`kotlin.Result.isFailure`, real compiled
 * `isFailure-impl(Object): Boolean`, static-only, no field of that name exists to back a plain
 * accessor from): real, measured gap -- this property was silently routed through THIS accessor
 * kind, which assumes a real instance FIELD under the property's own name, producing a
 * `NoSuchMethodError` (the bogus accessor either never matched the real class shape or patched a
 * wrong body) the moment anything calls `result.isFailure`. [ValueClassMemberBridgeRoot]'s own spec
 * (see its KDoc) backs it correctly instead.
 */
internal fun plainAccessorsSpec(
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
    values: List<Scala3ValDef>,
): PlainAccessors = PlainAccessors(
    rootInternalName = rootInternalName,
    moduleInternalName = null,
    simpleName = simpleName,
    accessors = values
        .asSequence()
        .filterNot { it.isAbstract || it.valueClassMemberBridge || it.directBridgeGetter }
        .flatMap {
            val descriptor = JvmDescriptors.descriptorOf(it.type)
            listOfNotNull(
                Accessor(
                    it.name,
                    descriptor,
                    isMutable = it.isMutable,
                    hostDescriptor = ifOrNull(it.type.isNullableAnyVal) {
                        JvmDescriptors.descriptorOf(it.type, kotlincHost = true)
                    },
                ),
                it.targetName?.let { getter -> Accessor(it.name, descriptor, jvmGetterName = getter) },
            )
        }.toList(),
)

/**
 * The [PlainAccessors] spec for the properties a case class's own [CaseClass] backing leaves out: those declared in
 * its body, and the setter of a `var` constructor property. Null when it has none or [cls] is not a case class.
 * A constructor `var` keeps its getter in this spec as well; the case-class backing runs first, so that duplicate
 * is dropped.
 */
internal fun caseBodyAccessorsSpec(
    cls: Scala3ClassDef,
    rootInternalName: JvmInternalName,
    simpleName: NonEmptyString,
): PlainAccessors? = ifOrNull(cls.isCase) {
    val ctorNames = cls.ctorParams.mapTo(mutableSetOf()) { it.name }
    plainAccessorsSpec(rootInternalName, simpleName, cls.values.filter { it.name !in ctorNames || it.isMutable })
        .takeIf { it.accessors.isNotEmpty() }
}

/**
 * One [RuntimeBackingSpec] per nested case OR plain class in [objectDef], recursing into each one's
 * own companion. A nested case class gets a [CaseClass] spec; a nested plain
 * (non-case, non-enum, non-trait) class with constructor properties gets [plainAccessorsSpec] instead
 * — the same PlainAccessors mechanism a top-level plain class already gets. [JvmDescriptors.internalNameOf]
 * does the `$`-joining — byte-identical to kotlinc's own real nested-class JVM naming (see that
 * function's own KDoc). Also yields one spec per STANDALONE nested singleton — see
 * [standaloneNestedModuleSpecsFor].
 */
internal fun nestedSpecsFor(objectDef: Scala3ObjectDef): List<RuntimeBackingSpec> =
    mutableListOf<RuntimeBackingSpec>().also { nestedSpecsForFunction(NestedWalk(objectDef, null, null, it)) }

private fun Scala3ObjectDef.ownRef(owner: Scala3TypeRef?): Scala3TypeRef = if (owner ==
    null
) {
    Scala3TypeRef.inPackage(packageName, simpleName)
} else {
    Scala3TypeRef(null, simpleName, owner = owner)
}

private val nestedSpecsForFunction: DeepRecursiveFunction<NestedWalk, Unit> =
    DeepRecursiveFunction { walk ->
        val (objectDef, _, _, out) = walk
        for (cls in objectDef.nestedClasses.filterNot { it.isPrivate }) {
            val nestedRef =
                // a nested class always has an owner when its parent is being walked
                Scala3TypeRef(null, cls.simpleName, owner = @Suppress("ForbiddenMethodCall") requireNotNull(cls.owner))
            val nestedRootInternalName = JvmDescriptors.internalNameOf(nestedRef)
            val nestedCompanion = objectDef.nestedObjects.firstOrNull { it.simpleName == cls.simpleName }
            val ownSpecs = when {
                cls.isKotlinObject -> {
                    [kotlinObjectSpec(nestedRootInternalName, cls)]
                }

                // The companion's instance is the owner's static `Companion` field, not an `INSTANCE` of its own.
                cls.isKotlinCompanion -> {
                    val owner = cls.owner
                    if (owner == null) {
                        []
                    } else {
                        val ownerInternalName = JvmDescriptors.internalNameOf(owner)
                        listOfNotNull(
                            kotlinObjectSpec(nestedRootInternalName, cls, ownerInternalName),
                            companionCreatorsSpec(nestedRootInternalName, ownerInternalName, cls),
                        )
                    }
                }

                cls.isEnum -> {
                    listOfNotNull(
                        nestedCompanion?.let { companion ->
                            EnumClass(
                                rootInternalName = nestedRootInternalName,
                                moduleInternalName = JvmInternalName("$nestedRootInternalName\$"),
                                simpleName = cls.simpleName,
                                entryNames = companion.enumCases.sortedBy { it.ordinal }.map { it.name },
                                accessors = plainAccessorsSpec(nestedRootInternalName, cls.simpleName, cls.values)
                                    .accessors,
                                facade = RuntimeBackingSpec
                                    .facadeForwarders(companion, companionOuterInternalName = nestedRootInternalName)
                                    .takeUnless { it.isEmpty() },
                            )
                        },
                    )
                }

                cls.isCase -> {
                    [
                        CaseClass(
                            rootInternalName = nestedRootInternalName,
                            moduleInternalName = JvmInternalName("$nestedRootInternalName\$"),
                            simpleName = cls.simpleName,
                            accessors = cls.caseAccessors.map {
                                Accessor(it.name, JvmDescriptors.descriptorOf(it.type))
                            },
                            // Partial `copy` is TOP-LEVEL-data-class only (see
                            // CaseClassSynthesis.classMembers' `synthesizePartialCopy` KDoc) -- a nested case
                            // class never carries a Scala3DefDef whose synthesis is Scala3CopyOverload, so no
                            // entry is produced here.
                            copyOverloads = cls.methods
                                .mapNotNull { m -> m.synthesis as? Scala3CopyOverload }
                                .map { CopyOverload(it.suppliedIndices) },
                            facade = nestedCompanion?.let { companion ->
                                RuntimeBackingSpec
                                    .facadeForwarders(companion, companionOuterInternalName = nestedRootInternalName)
                                    .takeUnless { it.isEmpty() }
                            },
                        ),
                    ]
                }

                !cls.isEnum && !cls.isTrait &&
                    cls.values.any { !it.isAbstract && !it.valueClassMemberBridge && !it.directBridgeGetter } -> {
                    [plainAccessorsSpec(nestedRootInternalName, cls.simpleName, cls.values)]
                }

                else -> {
                    []
                }
            }
            out += ownSpecs
            out += listOfNotNull(caseBodyAccessorsSpec(cls, nestedRootInternalName, cls.simpleName))
            if (!cls.isKotlinObject && !cls.isKotlinCompanion) {
                out += listOfNotNull(defaultForwardSpecFor(cls, nestedRootInternalName, cls.simpleName))
                out += listOfNotNull(operatorAliasRootSpecFor(cls, nestedRootInternalName, cls.simpleName))
                out += listOfNotNull(ctorDefaultForwardSpecFor(cls, nestedRootInternalName, cls.simpleName))
                out += listOfNotNull(valueClassMemberBridgeSpec(cls, nestedRootInternalName, cls.simpleName))
                out += listOfNotNull(nestedGenericCtorBridgeSpec(cls, nestedRootInternalName))
                out += listOfNotNull(erasureOverloadRootFor(cls, nestedRootInternalName, cls.simpleName))
                out += listOfNotNull(reifiedMemberSpec(cls, nestedRootInternalName, cls.simpleName))
                if (!cls.isCase && !cls.isEnum && !cls.isValueClass) {
                    val bridges = memberBoxBridges(cls, nestedRootInternalName) +
                        propertyBridges(cls, nestedRootInternalName)
                    out += listOfNotNull(directBoxBridgeSpecFor(nestedRootInternalName, cls.simpleName, bridges))
                }
            }
            // A nested class companion that only exists to hold object values still needs its forwarders.
            if (nestedCompanion != null && !cls.isCase && !cls.isEnum &&
                (
                    nestedCompanion.isNamespace ||
                        nestedCompanion.nestedClasses.isNotEmpty() ||
                        nestedCompanion.nestedObjects.isNotEmpty() ||
                        nestedCompanion.values.any { it.role == Scala3ValRole.OBJECT_INSTANCE }
                )
            ) {
                out += ModuleFacade(
                    rootInternalName = if (nestedCompanion.isNamespace) {
                        JvmInternalName("$nestedRootInternalName\$ns")
                    } else {
                        nestedRootInternalName
                    },
                    moduleInternalName = JvmInternalName("$nestedRootInternalName\$"),
                    simpleName = cls.simpleName,
                    facade = RuntimeBackingSpec.facadeForwarders(
                        nestedCompanion,
                        companionOuterInternalName = nestedRootInternalName,
                    ),
                )
            }
            if (nestedCompanion != null) callRecursive(NestedWalk(nestedCompanion, cls.owner, null, out))
        }
        standaloneNestedModuleSpecsForFunction.callRecursive(walk)
    }

private fun nestedGenericCtorBridgeSpec(cls: Scala3ClassDef, rootInternalName: JvmInternalName): RuntimeBackingSpec? =
    ifOrNull(cls.genericValueClassCtorParams.isNotEmpty() && !cls.isTrait) {
        genericCtorBridgeOf(cls)?.let {
            ValueClassErasureBridge(
                rootInternalName = rootInternalName,
                moduleInternalName = null,
                simpleName = cls.simpleName,
                valueClassErasureForwarders = [],
                genericCtorBridge = it,
            )
        }
    }

private fun companionCreatorsSpec(
    rootInternalName: JvmInternalName,
    ownerInternalName: JvmInternalName,
    companionClass: Scala3ClassDef,
): RuntimeBackingSpec? {
    val creators = companionClass.methods.filter { it.synthesis is Scala3ConstructorApply }
    val descriptors = creators.map { creator ->
        val typeParamBounds = creator.typeParams.associate { it.name to it.upperBound }
        JvmDescriptors.methodDescriptor(creator.params.map { it.type }, Scala3TypeRef.UNIT, typeParamBounds)
    }
    if (descriptors.isEmpty()) return null
    return RuntimeBackingSpec.CompanionCreators(
        rootInternalName = rootInternalName,
        moduleInternalName = null,
        simpleName = companionClass.simpleName,
        ownerInternalName = ownerInternalName,
        constructorDescriptors = descriptors,
    )
}
