package dev.kettle.emitter.classfile

import dev.kettle.emitter.asm.ClassReader
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.asm.Type
import dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking.kotlinGetterName
import dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking.kotlinSetterName
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.plus
import dev.kettle.util.replaceFirstChar
import dev.kettle.util.substring

/**
 * Generates real, executable JVM bytecode for a PLAIN (non-case, non-enum) Kotlin class's own constructor
 * `val`/`var` property accessors, on the class's own root (not a companion/module). `Scala3TreePickler`
 * already pickles [Scala3ClassDef.values][dev.kettle.model.scala3.Scala3ClassDef.values] as real
 * class-body `VALDEF` members regardless of case-ness, so e.g. `class Box<out T>(val value: T)`'s `.value`
 * genuinely TYPECHECKS from Scala 3 today — [RuntimeBackingSpec] simply never gave it a runtime
 * implementation, a real, reproduced `NoSuchMethodError`.
 *
 * The fix reuses [CaseClassRuntimeBacking]'s proven case-accessor shape verbatim (`ALOAD 0; GETFIELD
 * root.name descriptor; <return>`): a constructor property's backing field is always named exactly the
 * property name, so no getter-name translation (unlike [ModuleFacadeRuntimeBacking]'s `hostName`) is
 * needed there.
 *
 * A class-BODY property's backing field can be named differently — a DELEGATED property (`val x by lazy {
 * ... }`) compiles a field literally named `x$delegate`, holding the wrapped `Lazy<T>` instance, never a
 * same-named `T`-typed field; this also covers any other body property whose getter does real work beyond
 * a trivial field read. Falls back to `INVOKEVIRTUAL`ing the real JavaBean-style getter ([kotlinGetterName])
 * whenever no same-named field exists. A MUTABLE (`var`) body property gets a real `<name>_=(T)Unit`
 * setter the same way, backing the `MUTABLE`-flagged VALDEF + sibling setter DEFDEF
 * `Scala3TreePickler.mutableSetterDefDef` pickles ([kotlinSetterName]/[ResolvedSetter]).
 *
 * Deliberately does NOT attempt a plain class's own companion — stays the out-of-scope shape
 * `RuntimeBackingSpecTest` documents ("of returns null only for a plain class with a companion").
 */
internal object PlainAccessorRuntimeBacking {
    /** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName] -- a
     *  deliberate duplicate of [RuntimeBackingSpec]'s own private `kotlinGetterName`, per this file set's
     *  established small-helper-duplication convention (see this file's own class KDoc). A name already
     *  shaped like `isValid` (its 3rd char not lowercase) keeps its own name verbatim, no `get` prefix. */
    private fun kotlinGetterName(propertyName: NonEmptyString): NonEmptyString = if (startsWithIsPrefix(propertyName)) {
        propertyName
    } else {
        NES("get") + propertyName.replaceFirstChar { it.uppercaseChar() }
    }

    /** Kotlin's own JavaBean-style SETTER-method convention for a property named [propertyName] -- the
     *  write-side mirror of [kotlinGetterName]. `isValid`'s setter is `setValid`, dropping the `is`. */
    private fun kotlinSetterName(propertyName: NonEmptyString): NonEmptyString =
        NES("set") + if (startsWithIsPrefix(propertyName)) {
            propertyName.substring(2)
        } else {
            propertyName.replaceFirstChar { it.uppercaseChar() }
        }

    private fun startsWithIsPrefix(name: NonEmptyString): Boolean =
        name.startsWith("is") && name.length > 2 && name[2] !in 'a'..'z'

    private val OBJECT_INTERNAL_NAME = NES("java/lang/Object")
    private const val MAX_SUPERCLASS_CHAIN_HOPS = 16

    /** Final, non-private instance methods declared anywhere up [rootClassBytes]' superclass chain, as far
     *  as [hostClassBytes] can read it. A subclass that re-declares one of these fails to load with
     *  IncompatibleClassChangeError, and kotlinc's own final Java-interop bridges (`size()` over
     *  `getSize()`) already dispatch virtually to the subclass's getter, so no accessor is needed there. */
    private fun inheritedFinalMethods(
        rootClassBytes: ByteArray,
        hostClassBytes: (NonEmptyString) -> ByteArray?,
    ): Set<NonEmptyString> {
        val firstHostBytes = ClassReader(rootClassBytes)
            .superName
            .takeIf { it != OBJECT_INTERNAL_NAME }
            ?.let(hostClassBytes)
        return generateSequence(firstHostBytes) { bytes ->
            ClassReader(bytes).superName.takeIf { it != OBJECT_INTERNAL_NAME }?.let(hostClassBytes)
        }.take(MAX_SUPERCLASS_CHAIN_HOPS)
            .flatMap { ClassMemberTable.read(it).finalInstanceMethods }
            .toSet()
    }

    /** Where a resolved accessor's real value comes from — a same-named field (the common case,
     *  `GETFIELD`), or a JavaBean-style getter method when no same-named field exists (a
     *  delegated property, or any other body property whose getter does real work). */
    private sealed interface ResolvedAccessor {
        val name: NonEmptyString
        val descriptor: NonEmptyString

        data class Field(override val name: NonEmptyString, override val descriptor: NonEmptyString) : ResolvedAccessor

        data class Getter(
            override val name: NonEmptyString,
            override val descriptor: NonEmptyString,
            val getterMethodName: NonEmptyString,
        ) : ResolvedAccessor
    }

    /** Where a resolved MUTABLE accessor's write goes — a same-named field (`PUTFIELD`), or a JavaBean-style
     *  setter method when no same-named field exists (the write-side mirror of [ResolvedAccessor]).
     *  Resolved independently of the accessor's own getter — in practice a real Kotlin `var` always compiles
     *  both `getX()`/`setX()` (or both are absent) together, but the DESCRIPTOR SAFETY RULE still applies
     *  per direction: a readable-but-unresolvable-to-write property keeps its getter and simply has no
     *  setter emitted, never bytecode that lies. */
    private sealed interface ResolvedSetter {
        val name: NonEmptyString
        val descriptor: NonEmptyString

        data class Field(override val name: NonEmptyString, override val descriptor: NonEmptyString) : ResolvedSetter

        data class Setter(
            override val name: NonEmptyString,
            override val descriptor: NonEmptyString,
            val setterMethodName: NonEmptyString,
        ) : ResolvedSetter
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real root `.class`) with one accessor method per
     * [RuntimeBackingSpec.PlainAccessors.accessors] entry. Tries a same-named field first (`GETFIELD`, the common case,
     * matching [CaseClassRuntimeBacking.apply]'s own proven shape), then falls back to `INVOKEVIRTUAL`ing
     * the real JavaBean-style getter method when no same-named field exists — the
     * DESCRIPTOR SAFETY RULE either way: an accessor resolving to neither a matching field NOR a matching
     * getter method is SKIPPED (not emitted as bytecode that lies), and only the accessors that resolve
     * cleanly are backed — a single unrepresentable property does not sacrifice every other property on the
     * same class. An accessor whose exact name+descriptor an ancestor already declares final (readable via
     * [hostClassBytes]) is not written either — the JVM forbids re-declaring it, and the inherited final
     * bridge already dispatches virtually to this class's own getter.
     */
    fun apply(
        spec: RuntimeBackingSpec.PlainAccessors,
        rootClassBytes: ByteArray,
        hostClassBytes: (NonEmptyString) -> ByteArray? = { null },
    ): BackingResult<ByteArray> {
        val root = spec.rootInternalName
        val table = ClassMemberTable.read(rootClassBytes)
        val fieldDescriptors = table.instanceFields

        val realAccessors = spec.accessors.mapNotNull { accessor ->
            when (val real = fieldDescriptors[accessor.name]) {
                null -> {
                    val getterName = kotlinGetterName(accessor.name)
                    val getterDescriptor = accessor.descriptor.asNoArgMethodDescriptor()
                    if (table.methods[NES("$getterName$getterDescriptor")] == false) {
                        ResolvedAccessor.Getter(accessor.name, accessor.descriptor, getterName)
                    } else {
                        // kotlinc mangles a value-class-typed getter (`getLm-OiqZhf4`); take it only when unambiguous.
                        table
                            .mangledCandidates(getterName, getterDescriptor, static = false)
                            .singleOrNull()
                            ?.let { real ->
                                ResolvedAccessor.Getter(accessor.name, accessor.descriptor, real)
                            }
                    }
                }

                else -> {
                    ResolvedAccessor.Field(accessor.name, real)
                }
            }
        }
        // The write-side mirror, only attempted for a MUTABLE
        // accessor -- a same-named field first (PUTFIELD, matching the getter's own GETFIELD fast path),
        // falling back to the real JavaBean-style setter method, then its own mangled fallback.
        val realSetters = spec.accessors.filter { it.isMutable }.mapNotNull { accessor ->
            when (
                val real = fieldDescriptors[accessor.name]
            ) {
                null -> {
                    val setterName = kotlinSetterName(accessor.name)
                    val setterDescriptor = NES("(${accessor.descriptor})V")
                    if (table.methods[NES("$setterName$setterDescriptor")] == false) {
                        ResolvedSetter.Setter(accessor.name, accessor.descriptor, setterName)
                    } else {
                        table
                            .mangledCandidates(setterName, setterDescriptor, static = false)
                            .singleOrNull()
                            ?.let { real ->
                                ResolvedSetter.Setter(accessor.name, accessor.descriptor, real)
                            }
                    }
                }

                else -> {
                    ResolvedSetter.Field(accessor.name, real)
                }
            }
        }
        if (realAccessors.isEmpty()) {
            return BackingResult.Skipped(
                "kettle: $root has none of its expected fields or getter methods " +
                    "(${spec.accessors.map { it.name }}); runtime backing skipped",
            )
        }

        val inheritedFinal = inheritedFinalMethods(rootClassBytes, hostClassBytes)
        val accessorsToWrite = realAccessors.filterNot {
            NES("${it.name}()${it.descriptor}") in
                inheritedFinal
        }
        val settersToWrite = realSetters.filterNot {
            NES($$"$${it.name}_$eq($${it.descriptor})V") in inheritedFinal
        }
        if (accessorsToWrite.isEmpty() && settersToWrite.isEmpty()) return BackingResult.Backed(rootClassBytes)

        val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = []) {
            for (accessor in accessorsToWrite) {
                method(accessor.name, accessor.descriptor.asNoArgMethodDescriptor()) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    when (accessor) {
                        is ResolvedAccessor.Field -> {
                            visitFieldInsn(Opcode.GETFIELD, root, accessor.name, accessor.descriptor)
                        }

                        is ResolvedAccessor.Getter -> {
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                root,
                                accessor.getterMethodName,
                                accessor.descriptor.asNoArgMethodDescriptor(),
                                false,
                            )
                        }
                    }
                    visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcode.IRETURN))
                }
            }
            for (setter in settersToWrite) {
                // NameTransformer encoding: TASTY's own
                // setter name stays the bare `x_=` (Scala3TreePickler.mutableSetterDefDef's own name,
                // matching real dotc's own TASTY spelling, measured by MutablePropertyGroundTruthTest),
                // but real scalac's OWN compiled JVM method name encodes the symbolic `=` character to
                // `$eq` -- `x_$eq`, not the bare `x_=` -- or a real consumer's compiled call site finds
                // no such method (measured: NoSuchMethodError: Counter.label_$eq(...) before this fix).
                // The suffix is always exactly "_=" (never a general operator name), so a fixed
                // substitution suffices -- no need for RuntimeBackingSpec's own general per-character
                // scalaJvmOperatorName encoder.
                method(NES($$"$${setter.name}_$eq"), NES("(${setter.descriptor})V")) {
                    visitVarInsn(Opcode.ALOAD, 0)
                    visitVarInsn(Type.getType(setter.descriptor).getOpcode(Opcode.ILOAD), 1)
                    when (setter) {
                        is ResolvedSetter.Field -> {
                            visitFieldInsn(Opcode.PUTFIELD, root, setter.name, setter.descriptor)
                        }

                        is ResolvedSetter.Setter -> {
                            visitMethodInsn(
                                Opcode.INVOKEVIRTUAL,
                                root,
                                setter.setterMethodName,
                                NES("(${setter.descriptor})V"),
                                false,
                            )
                        }
                    }
                    visitInsn(Opcode.RETURN)
                }
            }
        }
        return BackingResult.Backed(augmentedRoot)
    }
}
