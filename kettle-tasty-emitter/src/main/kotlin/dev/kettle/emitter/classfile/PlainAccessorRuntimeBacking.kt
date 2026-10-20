package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking.kotlinGetterName
import dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking.kotlinSetterName
import org.objectweb.asm.ClassReader
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for a PLAIN (non-case, non-enum) Kotlin class's own constructor
 * `val`/`var` property accessors, for a class's OWN root, not a
 * companion/module: `Scala3TreePickler` already pickles [Scala3ClassDef.values][
 * dev.kettle.model.scala3.Scala3ClassDef.values] as real class-body `VALDEF` members regardless of
 * case-ness (`cls.values.map { plain(valDef(it, cls)) }`), so e.g. `class Box<out T>(val value: T)`'s
 * `.value` genuinely TYPECHECKS from Scala 3 today — [RuntimeBackingSpec] simply never gave it any runtime
 * implementation, a real, reproduced `NoSuchMethodError`.
 *
 * The fix reuses [CaseClassRuntimeBacking]'s own proven shape for its case-accessor methods verbatim
 * (`ALOAD 0; GETFIELD root.name descriptor; <return>`) — a Kotlin constructor property's backing field is
 * always named exactly the property name, the same fact that makes case-class accessors work, so no
 * getter-method-name translation (unlike [ModuleFacadeRuntimeBacking]'s `hostName`) is needed for THAT case.
 *
 * A class-BODY property whose real backing
 * field is NOT named exactly the property name — a Kotlin DELEGATED property (`val x by lazy { ... }`
 * compiles a field literally named `x$delegate`, holding the WRAPPED `Lazy<T>`/delegate instance, never a
 * same-named `T`-typed field) is the measured example, but this also covers any other body property whose
 * getter does real work beyond a trivial field read — falls back to `INVOKEVIRTUAL`ing the real, already-
 * correct JavaBean-style getter method (`getX()`, Kotlin's own universal property-accessor convention,
 * [kotlinGetterName]) whenever no same-named field exists.
 *
 * A MUTABLE (`var`) body
 * property now gets a real, executable `<name>_=(T)Unit` setter too, backing the `MUTABLE`-flagged VALDEF +
 * sibling setter DEFDEF `Scala3TreePickler.mutableSetterDefDef` pickles — the write-side mirror of the
 * getter fix above, same field-then-real-setter-method fallback ([kotlinSetterName]/[ResolvedSetter]).
 *
 * Deliberately does NOT attempt a plain class's own companion (its OWN extra methods, if any) — that stays
 * the explicitly out-of-scope shape `RuntimeBackingSpecTest` documents ("of returns null only for a plain
 * class with a companion").
 */
internal object PlainAccessorRuntimeBacking {
    /** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName] -- a
     *  deliberate duplicate of [RuntimeBackingSpec]'s own private `kotlinGetterName`, per this file set's
     *  established small-helper-duplication convention (see this file's own class KDoc). A name already
     *  shaped like `isValid` (its 3rd char not lowercase) keeps its own name verbatim, no `get` prefix. */
    private fun kotlinGetterName(propertyName: String): String =
        if (startsWithIsPrefix(propertyName)) {
            propertyName
        } else {
            "get" + propertyName.replaceFirstChar { it.uppercaseChar() }
        }

    /** Kotlin's own JavaBean-style SETTER-method convention for a property named [propertyName] -- the
     *  write-side mirror of [kotlinGetterName]. `isValid`'s setter is `setValid`, dropping the `is`. */
    private fun kotlinSetterName(propertyName: String): String =
        "set" + if (startsWithIsPrefix(propertyName)) {
            propertyName.substring(2)
        } else {
            propertyName.replaceFirstChar { it.uppercaseChar() }
        }

    private fun startsWithIsPrefix(name: String): Boolean =
        name.startsWith("is") && name.length > 2 && name[2] !in 'a'..'z'

    private const val OBJECT_INTERNAL_NAME = "java/lang/Object"
    private const val MAX_SUPERCLASS_CHAIN_HOPS = 16

    /** Final, non-private instance methods declared anywhere up [rootClassBytes]' superclass chain, as far
     *  as [hostClassBytes] can read it. A subclass that re-declares one of these fails to load with
     *  IncompatibleClassChangeError, and kotlinc's own final Java-interop bridges (`size()` over
     *  `getSize()`) already dispatch virtually to the subclass's getter, so no accessor is needed there. */
    private fun inheritedFinalMethods(rootClassBytes: ByteArray, hostClassBytes: (String) -> ByteArray?): Set<String> {
        val result = mutableSetOf<String>()
        var current: String? = ClassReader(rootClassBytes).superName
        var hops = 0
        while (current != null && current != OBJECT_INTERNAL_NAME && hops < MAX_SUPERCLASS_CHAIN_HOPS) {
            val bytes = hostClassBytes(current) ?: break
            result += ClassMemberTable.read(bytes).finalInstanceMethods
            current = ClassReader(bytes).superName
            hops++
        }
        return result
    }

    /** Where a resolved accessor's real value comes from — a same-named field (the common case,
     *  `GETFIELD`), or a JavaBean-style getter method when no same-named field exists (a
     *  delegated property, or any other body property whose getter does real work). */
    private sealed interface ResolvedAccessor {
        val name: String
        val descriptor: String

        data class Field(override val name: String, override val descriptor: String) : ResolvedAccessor

        data class Getter(
            override val name: String,
            override val descriptor: String,
            val getterMethodName: String,
        ) : ResolvedAccessor
    }

    /** Where a resolved MUTABLE accessor's write goes — a same-named field (`PUTFIELD`), or a JavaBean-style
     *  setter method when no same-named field exists (the write-side mirror of [ResolvedAccessor]).
     *  Resolved independently of the accessor's own getter — in practice a real Kotlin `var` always compiles
     *  both `getX()`/`setX()` (or both are absent) together, but the DESCRIPTOR SAFETY RULE still applies
     *  per direction: a readable-but-unresolvable-to-write property keeps its getter and simply has no
     *  setter emitted, never bytecode that lies. */
    private sealed interface ResolvedSetter {
        val name: String
        val descriptor: String

        data class Field(override val name: String, override val descriptor: String) : ResolvedSetter

        data class Setter(
            override val name: String,
            override val descriptor: String,
            val setterMethodName: String,
        ) : ResolvedSetter
    }

    /**
     * Augments [rootClassBytes] (kotlinc's real root `.class`) with one accessor method per
     * [RuntimeBackingSpec.accessors] entry. Tries a same-named field first (`GETFIELD`, the common case,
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
        spec: RuntimeBackingSpec,
        rootClassBytes: ByteArray,
        hostClassBytes: (String) -> ByteArray? = { null },
    ): BackingResult<ByteArray> {
        require(spec.kind == RuntimeBackingKind.PLAIN_ACCESSORS) {
            "PlainAccessorRuntimeBacking.apply called with kind=${spec.kind} -- not a PLAIN_ACCESSORS spec"
        }
        val root = spec.rootInternalName
        val table = ClassMemberTable.read(rootClassBytes)
        val fieldDescriptors = table.instanceFields

        val realAccessors = spec.accessors.mapNotNull { accessor ->
            fieldDescriptors[accessor.name]?.let { real ->
                return@mapNotNull ResolvedAccessor.Field(accessor.name, real)
            }
            val getterName = kotlinGetterName(accessor.name)
            val getterDescriptor = "()${accessor.descriptor}"
            if (table.methods["$getterName$getterDescriptor"] == false) {
                return@mapNotNull ResolvedAccessor.Getter(accessor.name, accessor.descriptor, getterName)
            }
            // kotlinc mangles a value-class-typed getter (`getLm-OiqZhf4`); take it only when unambiguous.
            table.mangledCandidates(getterName, getterDescriptor, static = false).singleOrNull()?.let { real ->
                return@mapNotNull ResolvedAccessor.Getter(accessor.name, accessor.descriptor, real)
            }
            null
        }
        // The write-side mirror, only attempted for a MUTABLE
        // accessor -- a same-named field first (PUTFIELD, matching the getter's own GETFIELD fast path),
        // falling back to the real JavaBean-style setter method, then its own mangled fallback.
        val realSetters = spec.accessors.filter { it.isMutable }.mapNotNull { accessor ->
            fieldDescriptors[accessor.name]?.let { real ->
                return@mapNotNull ResolvedSetter.Field(accessor.name, real)
            }
            val setterName = kotlinSetterName(accessor.name)
            val setterDescriptor = "(${accessor.descriptor})V"
            if (table.methods["$setterName$setterDescriptor"] == false) {
                return@mapNotNull ResolvedSetter.Setter(accessor.name, accessor.descriptor, setterName)
            }
            table.mangledCandidates(setterName, setterDescriptor, static = false).singleOrNull()?.let { real ->
                return@mapNotNull ResolvedSetter.Setter(accessor.name, accessor.descriptor, real)
            }
            null
        }
        if (realAccessors.isEmpty()) {
            return BackingResult.Skipped(
                "kettle: $root has none of its expected fields or getter methods " +
                    "(${spec.accessors.map { it.name }}); runtime backing skipped",
            )
        }

        val inheritedFinal = inheritedFinalMethods(rootClassBytes, hostClassBytes)
        val accessorsToWrite = realAccessors.filterNot { "${it.name}()${it.descriptor}" in inheritedFinal }
        val settersToWrite = realSetters.filterNot { "${it.name}_\$eq(${it.descriptor})V" in inheritedFinal }
        if (accessorsToWrite.isEmpty() && settersToWrite.isEmpty()) return BackingResult.Backed(rootClassBytes)

        val augmentedRoot = ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
            for (accessor in accessorsToWrite) {
                method(accessor.name, "()${accessor.descriptor}") {
                    visitVarInsn(Opcodes.ALOAD, 0)
                    when (accessor) {
                        is ResolvedAccessor.Field -> {
                            visitFieldInsn(Opcodes.GETFIELD, root, accessor.name, accessor.descriptor)
                        }

                        is ResolvedAccessor.Getter -> {
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                root,
                                accessor.getterMethodName,
                                "()${accessor.descriptor}",
                                false,
                            )
                        }
                    }
                    visitInsn(Type.getType(accessor.descriptor).getOpcode(Opcodes.IRETURN))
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
                method("${setter.name}_\$eq", "(${setter.descriptor})V") {
                    visitVarInsn(Opcodes.ALOAD, 0)
                    visitVarInsn(Type.getType(setter.descriptor).getOpcode(Opcodes.ILOAD), 1)
                    when (setter) {
                        is ResolvedSetter.Field -> {
                            visitFieldInsn(Opcodes.PUTFIELD, root, setter.name, setter.descriptor)
                        }

                        is ResolvedSetter.Setter -> {
                            visitMethodInsn(
                                Opcodes.INVOKEVIRTUAL,
                                root,
                                setter.setterMethodName,
                                "(${setter.descriptor})V",
                                false,
                            )
                        }
                    }
                    visitInsn(Opcodes.RETURN)
                }
            }
        }
        return BackingResult.Backed(augmentedRoot)
    }
}
