package dev.kettle.emitter.classfile

import dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking.kotlinGetterName
import dev.kettle.emitter.classfile.PlainAccessorRuntimeBacking.kotlinSetterName
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type

/**
 * Generates real, executable JVM bytecode for a PLAIN (non-case, non-enum) Kotlin class's own constructor
 * `val`/`var` property accessors — FIDELITY-09/10's sibling gap, but for a class's OWN root, not a
 * companion/module: `Scala3TreePickler` already pickles [Scala3ClassDef.values][
 * dev.kettle.model.scala3.Scala3ClassDef.values] as real class-body `VALDEF` members regardless of
 * case-ness (`cls.values.map { plain(valDef(it, cls)) }`), so e.g. `class Box<out T>(val value: T)`'s
 * `.value` genuinely TYPECHECKS from Scala 3 today — [RuntimeBackingSpec] simply never gave it any runtime
 * implementation, a real, reproduced `NoSuchMethodError` (FIDELITY-11 in `.planning/REQUIREMENTS.md`).
 *
 * The fix reuses [CaseClassRuntimeBacking]'s own proven shape for its case-accessor methods verbatim
 * (`ALOAD 0; GETFIELD root.name descriptor; <return>`) — a Kotlin constructor property's backing field is
 * always named exactly the property name, the same fact that makes case-class accessors work, so no
 * getter-method-name translation (unlike [ModuleFacadeRuntimeBacking]'s `hostName`) is needed for THAT case.
 *
 * FIDELITY-04 (found 2026-08-29, verifying delegated properties): a class-BODY property whose real backing
 * field is NOT named exactly the property name — a Kotlin DELEGATED property (`val x by lazy { ... }`
 * compiles a field literally named `x$delegate`, holding the WRAPPED `Lazy<T>`/delegate instance, never a
 * same-named `T`-typed field) is the measured example, but this also covers any other body property whose
 * getter does real work beyond a trivial field read — falls back to `INVOKEVIRTUAL`ing the real, already-
 * correct JavaBean-style getter method (`getX()`, Kotlin's own universal property-accessor convention,
 * [kotlinGetterName]) whenever no same-named field exists.
 *
 * Row 26 (`.planning/FEATURE-PARITY.md`, found the same day, fixed 2026-08-29): a MUTABLE (`var`) body
 * property now gets a real, executable `<name>_=(T)Unit` setter too, backing the `MUTABLE`-flagged VALDEF +
 * sibling setter DEFDEF `Scala3TreePickler.mutableSetterDefDef` pickles — the write-side mirror of the
 * getter fix above, same field-then-real-setter-method fallback ([kotlinSetterName]/[ResolvedSetter]).
 *
 * Deliberately does NOT attempt a plain class's own companion (its OWN extra methods, if any) — that stays
 * the explicitly out-of-scope shape `RuntimeBackingSpecTest` documents ("of returns null only for a plain
 * class with a companion").
 */
internal object PlainAccessorRuntimeBacking {
    /** What [apply] produced. */
    sealed interface BackingResult {
        /** [rootBytes] is the augmented root class. */
        data class Backed(val rootBytes: ByteArray) : BackingResult

        /** [reason] is a human-readable explanation, safe to print in a build log. */
        data class Skipped(val reason: String) : BackingResult
    }

    /** name -> descriptor for declared fields, gathered without visiting any code. */
    private fun readFieldDescriptors(rootClassBytes: ByteArray): Map<String, String> {
        val fields = mutableMapOf<String, String>()
        ClassReader(rootClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    fields[name] = descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return fields
    }

    /** "name descriptor" -> true when declared non-static, gathered without visiting any code -- the same
     *  idiom [DefaultForwarderRuntimeBacking.readStaticMembers]/[ModuleFacadeRuntimeBacking] already use. A
     *  deliberate, documented duplicate, not a visibility widening (see this file's own class KDoc). */
    private fun readInstanceMethodDescriptors(rootClassBytes: ByteArray): Map<String, String> {
        val methods = mutableMapOf<String, String>()
        ClassReader(rootClassBytes).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): org.objectweb.asm.MethodVisitor? {
                    if (access and Opcodes.ACC_STATIC == 0) methods[name] = descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return methods
    }

    /** Kotlin's own JavaBean-style getter-method convention for a property named [propertyName] -- a
     *  deliberate duplicate of [RuntimeBackingSpec]'s own private `kotlinGetterName`, per this file set's
     *  established small-helper-duplication convention (see this file's own class KDoc). */
    private fun kotlinGetterName(propertyName: String): String =
        "get" + propertyName.replaceFirstChar { it.uppercaseChar() }

    /** Kotlin's own JavaBean-style SETTER-method convention for a property named [propertyName] (row 26,
     *  `.planning/FEATURE-PARITY.md`) -- the write-side mirror of [kotlinGetterName]. */
    private fun kotlinSetterName(propertyName: String): String =
        "set" + propertyName.replaceFirstChar { it.uppercaseChar() }

    /** Where a resolved accessor's real value comes from — a same-named field (the common case,
     *  `GETFIELD`), or a JavaBean-style getter method when no same-named field exists (FIDELITY-04: a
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
     *  setter method when no same-named field exists (row 26: the write-side mirror of [ResolvedAccessor]).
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
     * the real JavaBean-style getter method (FIDELITY-04) when no same-named field exists — the
     * DESCRIPTOR SAFETY RULE either way: an accessor resolving to neither a matching field NOR a matching
     * getter method is SKIPPED (not emitted as bytecode that lies), and only the accessors that resolve
     * cleanly are backed — a single unrepresentable property does not sacrifice every other property on the
     * same class.
     */
    fun apply(spec: RuntimeBackingSpec, rootClassBytes: ByteArray): BackingResult {
        require(spec.kind == RuntimeBackingKind.PLAIN_ACCESSORS) {
            "PlainAccessorRuntimeBacking.apply called with kind=${spec.kind} -- not a PLAIN_ACCESSORS spec"
        }
        val root = spec.rootInternalName
        val fieldDescriptors = readFieldDescriptors(rootClassBytes)
        val methodDescriptors = readInstanceMethodDescriptors(rootClassBytes)

        val realAccessors =
            spec.accessors.mapNotNull { accessor ->
                fieldDescriptors[accessor.name]?.let { real ->
                    return@mapNotNull ResolvedAccessor.Field(accessor.name, real)
                }
                val getterName = kotlinGetterName(accessor.name)
                val getterDescriptor = "()${accessor.descriptor}"
                if (methodDescriptors[getterName] == getterDescriptor) {
                    return@mapNotNull ResolvedAccessor.Getter(accessor.name, accessor.descriptor, getterName)
                }
                null
            }
        // row 26 (`.planning/FEATURE-PARITY.md`): the write-side mirror, only attempted for a MUTABLE
        // accessor -- a same-named field first (PUTFIELD, matching the getter's own GETFIELD fast path),
        // falling back to the real JavaBean-style setter method.
        val realSetters =
            spec.accessors.filter { it.isMutable }.mapNotNull { accessor ->
                fieldDescriptors[accessor.name]?.let { real ->
                    return@mapNotNull ResolvedSetter.Field(accessor.name, real)
                }
                val setterName = kotlinSetterName(accessor.name)
                val setterDescriptor = "(${accessor.descriptor})V"
                if (methodDescriptors[setterName] == setterDescriptor) {
                    return@mapNotNull ResolvedSetter.Setter(accessor.name, accessor.descriptor, setterName)
                }
                null
            }
        if (realAccessors.isEmpty()) {
            return BackingResult.Skipped(
                "kettle: $root has none of its expected fields or getter methods " +
                    "(${spec.accessors.map { it.name }}); runtime backing skipped",
            )
        }

        val augmentedRoot =
            ClassFileEditor.augment(rootClassBytes, addInterfaces = emptyList()) {
                realAccessors.forEach { accessor ->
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
                realSetters.forEach { setter ->
                    // NameTransformer encoding (FIDELITY-02's own finding, reproduced here): TASTY's own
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
