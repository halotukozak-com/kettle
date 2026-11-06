@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import dev.kettle.emitter.asm.APIVersion
import dev.kettle.emitter.asm.AccessFlag
import dev.kettle.emitter.asm.ClassFileVersion
import dev.kettle.emitter.asm.ClassReader
import dev.kettle.emitter.asm.ClassVisitor
import dev.kettle.emitter.asm.ClassWriter
import dev.kettle.emitter.asm.MethodVisitor
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import dev.kettle.emitter.asm.Type
import dev.kettle.model.scala3.CONSTRUCTOR_NAME
import dev.kettle.model.scala3.Scala3ClassDef
import dev.kettle.model.scala3.Scala3DefDef
import dev.kettle.model.scala3.Scala3Param
import dev.kettle.model.scala3.Scala3PlainClass
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.model.scala3.Scala3TypeRef
import dev.kettle.model.scala3.Scala3ValueClassRoot
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.toNonEmpty
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * [RuntimeBackingSpec.allFor] builds one root-direct [RuntimeBackingSpec.ValueClassErasureBridge] spec
 * for an ORDINARY class's member whose parameter erases through a value class
 * ([dev.kettle.model.scala3.Scala3DefDef.valueClassMangledHost], never [dev.kettle.model.scala3.Scala3DefDef.valueClassMemberBridge]
 * -- that marker is a value class's own member instead). The sidecar round-trips it losslessly, and
 * [ValueClassErasureBridgeRuntimeBacking] patches a plain-named forwarder onto the real, kotlinc-mangled
 * instance method when exactly one candidate matches.
 */
class ValueClassErasureBridgeRuntimeBackingTest {
    private fun rulerUnit(mangled: Boolean, isValueClass: Boolean = false): Scala3SourceUnit {
        val classDef = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Ruler"),
            classParent = Scala3TypeRef.OBJECT,
            kind = if (isValueClass) Scala3ValueClassRoot else Scala3PlainClass,
            ctorParams = if (isValueClass) [Scala3Param(NES("v"), Scala3TypeRef.DOUBLE)] else [],
            methods = [
                Scala3DefDef(
                    name = NES("lengthPlusOne"),
                    returnType = Scala3TypeRef.DOUBLE,
                    params = [Scala3Param(NES("x"), Scala3TypeRef.DOUBLE)],
                    valueClassMangledHost = mangled,
                ),
            ],
        )
        return Scala3SourceUnit(PKG, NES("Ruler"), classDef)
    }

    @Test
    fun `allFor builds one VALUE_CLASS_ERASURE_BRIDGE spec for a valueClassMangledHost member`() {
        val unit = rulerUnit(mangled = true)
        val spec = RuntimeBackingSpec
            .allFor(
                unit,
            ).filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()
        assertEquals("kettle/sample/Ruler", spec.rootInternalName.toString())
        assertNull(spec.moduleInternalName?.toString())
        assertEquals(
            listOf(
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    NES("lengthPlusOne"),
                    NES("(D)D"),
                    NES("kettle/sample/Ruler"),
                    NES("lengthPlusOne"),
                ),
            ),
            spec.valueClassErasureForwarders,
        )
    }

    @Test
    fun `a member with no value-class erasure gets no VALUE_CLASS_ERASURE_BRIDGE spec`() {
        val unit = rulerUnit(mangled = false)
        assertNull(
            RuntimeBackingSpec
                .allFor(unit)
                .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
                .firstOrNull(),
        )
    }

    @Test
    fun `the same marked member on a value class root gets no VALUE_CLASS_ERASURE_BRIDGE spec`() {
        val unit = rulerUnit(mangled = true, isValueClass = true)
        assertNull(
            RuntimeBackingSpec
                .allFor(unit)
                .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
                .firstOrNull(),
        )
    }

    @Test
    fun `a VALUE_CLASS_ERASURE_BRIDGE spec round-trips through render and parse`() {
        val spec = RuntimeBackingSpec.ValueClassErasureBridge(
            rootInternalName = NES("kettle/sample/Ruler"),
            moduleInternalName = null,
            simpleName = NES("Ruler"),
            valueClassErasureForwarders = [
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    NES("lengthPlusOne"),
                    NES("(D)D"),
                    NES("kettle/sample/Ruler"),
                    NES("lengthPlusOne"),
                ),
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    NES("scaled"),
                    NES("(DI)D"),
                    NES("kettle/sample/Ruler"),
                    NES("scaled"),
                ),
            ],
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    // ---- ValueClassErasureBridgeRuntimeBacking: synthetic real class files, real ASM resolution ----

    private fun forwarder(
        name: String,
        descriptor: String,
        hostName: String = name,
    ) = RuntimeBackingSpec.ValueClassErasureForwarder(NES(name), NES(descriptor), ROOT, NES(hostName))

    private fun specFor(vararg forwarders: RuntimeBackingSpec.ValueClassErasureForwarder) =
        RuntimeBackingSpec.ValueClassErasureBridge(
            rootInternalName = ROOT,
            moduleInternalName = null,
            simpleName = NES("Ruler"),
            valueClassErasureForwarders = forwarders.toList(),
        )

    private data class StubMethod(
        val name: String,
        val descriptor: String,
        val isStatic: Boolean = false,
        /** Overrides the default `PUBLIC`(`|STATIC`) access -- needed to build a PRIVATE `<init>`
         *  overload for the constructor-widening tests below. */
        val access: AccessFlag? = null,
    )

    private fun MethodVisitor.stubReturn(returnType: Type) = when (returnType.sort) {
        Type.Sort.VOID -> {
            visitInsn(Opcode.RETURN)
        }

        Type.Sort.OBJECT, Type.Sort.ARRAY -> {
            visitInsn(Opcode.ACONST_NULL)
            visitInsn(Opcode.ARETURN)
        }

        Type.Sort.LONG -> {
            visitInsn(Opcode.LCONST_0)
            visitInsn(Opcode.LRETURN)
        }

        Type.Sort.DOUBLE -> {
            visitInsn(Opcode.DCONST_0)
            visitInsn(Opcode.DRETURN)
        }

        Type.Sort.FLOAT -> {
            visitInsn(Opcode.FCONST_0)
            visitInsn(Opcode.FRETURN)
        }

        else -> {
            visitInsn(Opcode.ICONST_0)
            visitInsn(Opcode.IRETURN)
        }
    }

    /** A minimal, real, loadable class named [internalName] declaring [fields] (all private instance
     *  fields, descriptor D) and [methods] (each a stub body just returning a zero/null sentinel of its
     *  own return type) -- just enough for [ClassMemberTable.read]/this file's own backing resolution to
     *  see the real declared shape a synthetic root would carry. */
    private fun buildRootBytes(
        internalName: NonEmptyString,
        fields: List<String> = [],
        methods: List<StubMethod> = [],
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            internalName,
            null,
            NES("java/lang/Object"),
        )

        with(visitMethod(AccessFlag.PUBLIC, CONSTRUCTOR_NAME, JvmNames.NO_ARG_VOID_DESCRIPTOR)!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                NES("java/lang/Object"),
                CONSTRUCTOR_NAME,
                JvmNames.NO_ARG_VOID_DESCRIPTOR,
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        for (field in fields) {
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES(field), NES("D"), null, null)
        }

        for (m in methods) {
            val access = m.access ?: (AccessFlag.PUBLIC or (if (m.isStatic) AccessFlag.STATIC else AccessFlag(0)))
            val mv = visitMethod(access, NES(m.name), NES(m.descriptor))!!
            mv.visitCode()
            mv.stubReturn(Type.getReturnType(NES(m.descriptor)))
            with(mv) {
                visitMaxs(0, 0)
                visitEnd()
            }
        }

        visitEnd()
        toByteArray()
    }

    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): List<String> {
        val insns = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? =
                    ifOrNull(name.toString() == methodName && descriptor.toString() == methodDescriptor) {
                        object : MethodVisitor(APIVersion.ASM9) {
                            override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
                                insns += "VAR_$opcode $varIndex"
                            }

                            override fun visitInsn(opcode: Opcode) {
                                insns += "INSN_$opcode"
                            }

                            override fun visitMethodInsn(
                                opcode: Opcode,
                                owner: NonEmptyString,
                                name: NonEmptyString,
                                descriptor: NonEmptyString,
                                isInterface: Boolean,
                            ) {
                                val op = when (opcode) {
                                    Opcode.INVOKESTATIC -> "INVOKESTATIC"
                                    Opcode.INVOKEVIRTUAL -> "INVOKEVIRTUAL"
                                    else -> "OP_$opcode"
                                }
                                insns += "$op $owner.$name$descriptor"
                            }
                        }
                    }
            },
        )
        return insns
    }

    /** [name]+[descriptor]'s own real ASM access flags, or null when no such method is declared. */
    private fun accessFlagsOf(
        classBytes: ByteArray,
        name: String,
        descriptor: String,
    ): AccessFlag? {
        var found: AccessFlag? = null
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    methodName: NonEmptyString,
                    methodDescriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (methodName.toString() == name && methodDescriptor.toString() == descriptor) found = access
                    return null
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        return found
    }

    private fun isStaticMethod(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): Boolean {
        var static = false
        var found = false
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() == methodName && descriptor.toString() == methodDescriptor) {
                        found = true
                        static = access.isStatic
                    }
                    return null
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        check(found) { "method $methodName$methodDescriptor not found in patched class" }
        return static
    }

    @Test
    fun `apply patches a plain-named forwarder that INVOKEVIRTUALs the real mangled instance method`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("lengthPlusOne-WBzxQrk", "(D)D")])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("lengthPlusOne", "(D)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.lengthPlusOne-WBzxQrk(D)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "lengthPlusOne", "(D)D"),
        )
        assertFalse(isStaticMethod(result.value.rootBytes, "lengthPlusOne", "(D)D"))
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")
    }

    @Test
    fun `apply patches a forwarder with a trailing non-value-class parameter`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("scaled-Qq1", "(DI)D")])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("scaled", "(DI)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "VAR_${Opcode.ILOAD} 3",
                "INVOKEVIRTUAL $ROOT.scaled-Qq1(DI)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "scaled", "(DI)D"),
        )
    }

    @Test
    fun `two candidates is a located skip naming both`() {
        val root = buildRootBytes(
            ROOT,
            methods = [StubMethod("f-aaa", "(D)D"), StubMethod("f-bbb", "(D)D")],
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("f", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("f-aaa"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("f-bbb"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("found 2"), "reason was: ${result.reason}")
    }

    @Test
    fun `zero candidates is a located skip`() {
        val root = buildRootBytes(ROOT)
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("f", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("found 0"), "reason was: ${result.reason}")
    }

    @Test
    fun `a member with no value-class erasure in its signature is unaffected -- control`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("plain", "(I)I")])
        val originalPlain = instructionsOf(root, "plain", "(I)I")
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("lengthPlusOne", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped (plain is not in the spec at all), got $result" }
        assertEquals(originalPlain, instructionsOf(root, "plain", "(I)I"), "plain's own body must stay untouched")
    }

    @Test
    fun `already declared -- a forwarder whose method the root already declares is dropped silently`() {
        val root = buildRootBytes(
            ROOT,
            methods = [
                // The root already has a REAL instance lengthPlusOne(D)D -- unrelated to the
                // mangled-forwarder shape, a distinguishable stub body so the test can confirm it stays
                // untouched.
                StubMethod("lengthPlusOne", "(D)D"),
                StubMethod("scaled-impl", "(DI)D"),
            ],
        )
        val originalLengthPlusOne = instructionsOf(root, "lengthPlusOne", "(D)D")
        val result = ValueClassErasureBridgeRuntimeBacking.apply(
            specFor(forwarder("lengthPlusOne", "(D)D"), forwarder("scaled", "(DI)D")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(
            result.value.skipped.isEmpty(),
            "the already-declared forwarder must be dropped silently, not skipped-with-reason: ${result.value.skipped}",
        )
        assertEquals(
            originalLengthPlusOne,
            instructionsOf(result.value.rootBytes, "lengthPlusOne", "(D)D"),
            "lengthPlusOne's own body must stay untouched",
        )
    }

    // ---- PlainAccessorRuntimeBacking: kotlinc's mangled getter/setter fallback (Task 3) ----

    private fun accessorSpec(name: String, descriptor: String) = RuntimeBackingSpec.PlainAccessors(
        rootInternalName = ROOT,
        moduleInternalName = null,
        simpleName = NES("Lazy"),
        accessors = [RuntimeBackingSpec.Accessor(NES(name), NES(descriptor))],
    )

    @Test
    fun `PlainAccessor fallback resolves kotlinc's mangled getter when unambiguous`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("getLm-OiqZhf4", "()D")))
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getLm-OiqZhf4()D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value, "lm", "()D"),
        )
    }

    @Test
    fun `PlainAccessor fallback stays unresolved with two mangled getter candidates`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("getLm-OiqZhf4", "()D"), StubMethod("getLm-zzz", "()D")),
        )
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
    }

    @Test
    fun `PlainAccessor fallback prefers an exact getter over a mangled one`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("getLm", "()D"), StubMethod("getLm-zzz", "()D")),
        )
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getLm()D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value, "lm", "()D"),
        )
    }

    // ---- allFor: erasedCtorDescriptor ----

    private fun boxUnit(
        valueClassErasedCtor: Boolean,
        isAbstract: Boolean = false,
        isSealed: Boolean = false,
    ): Scala3SourceUnit {
        val classDef = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Box"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = listOf(Scala3Param(NES("m"), Scala3TypeRef.DOUBLE)),
            valueClassErasedCtor = valueClassErasedCtor,
            isAbstract = isAbstract,
            isSealed = isSealed,
        )
        return Scala3SourceUnit(PKG, NES("Box"), classDef)
    }

    @Test
    fun `allFor builds a VALUE_CLASS_ERASURE_BRIDGE spec carrying erasedCtorDescriptor when the ctor param erased`() {
        val unit = boxUnit(valueClassErasedCtor = true)
        val spec = RuntimeBackingSpec
            .allFor(
                unit,
            ).filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()
        assertEquals("(D)V", spec.erasedCtorDescriptor?.toString())
        assertTrue(spec.valueClassErasureForwarders.isEmpty())
    }

    @Test
    fun `allFor builds no VALUE_CLASS_ERASURE_BRIDGE spec when the ctor param did not erase`() {
        val unit = boxUnit(valueClassErasedCtor = false)
        assertNull(
            RuntimeBackingSpec
                .allFor(unit)
                .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
                .firstOrNull(),
        )
    }

    @Test
    fun `allFor builds no erasedCtorDescriptor spec for an abstract host -- nothing a real new could call`() {
        val unit = boxUnit(valueClassErasedCtor = true, isAbstract = true)
        assertNull(
            RuntimeBackingSpec
                .allFor(unit)
                .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
                .firstOrNull(),
            "an abstract host has no erased ctor-descriptor spec and no forwarders, so no spec at all",
        )
    }

    @Test
    fun `allFor builds no erasedCtorDescriptor spec for a sealed host`() {
        val unit = boxUnit(valueClassErasedCtor = true, isSealed = true)
        assertNull(
            RuntimeBackingSpec
                .allFor(unit)
                .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
                .firstOrNull(),
        )
    }

    @Test
    fun `a VALUE_CLASS_ERASURE_BRIDGE spec with only erasedCtorDescriptor round-trips through render and parse`() {
        val spec = RuntimeBackingSpec.ValueClassErasureBridge(
            rootInternalName = ROOT,
            moduleInternalName = null,
            simpleName = NES("Box"),
            erasedCtorDescriptor = NES("(D)V"),
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    // ---- ClassFileEditor.widenToPublic ----

    @Test
    fun `widenToPublic rewrites one method's access from private to public, body and other methods untouched`() {
        val root = buildRootBytes(
            ROOT,
            methods = [
                StubMethod("<init>", "(D)V", access = AccessFlag.PRIVATE),
                StubMethod("<init>", "(D$MARKER_DESC)V", access = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC),
                StubMethod("other", "(I)I"),
            ],
        )
        val originalOther = instructionsOf(root, "other", "(I)I")
        val widened = ClassFileEditor.widenToPublic(root, "<init>(D)V")
        val widenedCtorAccess = accessFlagsOf(widened, "<init>", "(D)V")!!
        assertTrue(widenedCtorAccess.isPublic, "the widened ctor must be public")
        assertTrue(!widenedCtorAccess.isPrivate, "the widened ctor must no longer be private")
        assertEquals(
            AccessFlag.PUBLIC or AccessFlag.SYNTHETIC,
            accessFlagsOf(widened, "<init>", "(D$MARKER_DESC)V"),
            "the marker twin's own access must stay untouched",
        )
        assertEquals(
            originalOther,
            instructionsOf(widened, "other", "(I)I"),
            "an unrelated method's body must stay untouched",
        )
    }

    @Test
    fun `widenToPublic is a byte-for-byte no-op when the key is absent`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("other", "(I)I")])
        val result = ClassFileEditor.widenToPublic(root, "<init>(D)V")
        assertNull(accessFlagsOf(result, "<init>", "(D)V"))
    }

    // ---- ValueClassErasureBridgeRuntimeBacking.apply: constructor widening ----

    private fun ctorSpec(
        erasedCtorDescriptor: String?,
        vararg forwarders: RuntimeBackingSpec.ValueClassErasureForwarder,
    ) = RuntimeBackingSpec.ValueClassErasureBridge(
        rootInternalName = ROOT,
        moduleInternalName = null,
        simpleName = NES("Box"),
        valueClassErasureForwarders = forwarders.toList(),
        erasedCtorDescriptor = erasedCtorDescriptor?.toNonEmpty(),
    )

    @Test
    fun `apply widens the measured private erased ctor to public when no forwarders are present`() {
        val root = buildRootBytes(
            ROOT,
            methods = [
                StubMethod("<init>", "(D)V", access = AccessFlag.PRIVATE),
                StubMethod("<init>", "(D$MARKER_DESC)V", access = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC),
            ],
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(ctorSpec("(D)V"), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")
        val ctorAccess = accessFlagsOf(result.value.rootBytes, "<init>", "(D)V")!!
        assertTrue(ctorAccess.isPublic)
        assertTrue(!ctorAccess.isPrivate)
    }

    @Test
    fun `apply widens the ctor AND patches a forwarder in the same pass`() {
        val root = buildRootBytes(
            ROOT,
            methods = [
                StubMethod("<init>", "(D)V", access = AccessFlag.PRIVATE),
                StubMethod("<init>", "(D$MARKER_DESC)V", access = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC),
                StubMethod("lengthPlusOne-WBzxQrk", "(D)D"),
            ],
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(
            ctorSpec("(D)V", forwarder("lengthPlusOne", "(D)D")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")
        val ctorAccess = accessFlagsOf(result.value.rootBytes, "<init>", "(D)V")!!
        assertTrue(ctorAccess.isPublic)
        val table = ClassMemberTable.read(result.value.rootBytes)
        assertTrue(NES("lengthPlusOne(D)D") in table.methods)
    }

    @Test
    fun `apply located-skips a private erased ctor with no marker twin, leaving its flags unchanged`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("<init>", "(D)V", access = AccessFlag.PRIVATE)])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(ctorSpec("(D)V"), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("<init>(D)V"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("DefaultConstructorMarker"), "reason was: ${result.reason}")
        val ctorAccess = accessFlagsOf(root, "<init>", "(D)V")!!
        assertTrue(ctorAccess.isPrivate, "the ctor's own flags must stay unchanged")
    }

    @Test
    fun `apply is a silent no-op (not a skip reason) when the erased ctor is already public, but still skips overall with no forwarders`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("<init>", "(D)V", access = AccessFlag.PUBLIC)])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(ctorSpec("(D)V"), root)
        check(result is BackingResult.Skipped) { "expected Skipped (nothing to back at all), got $result" }
        assertTrue(
            result.reason.contains("has no representable value-class erasure forwarders"),
            "the already-public ctor must not contribute its own skip reason: ${result.reason}",
        )
    }

    @Test
    fun `a spec carrying only a ctor descriptor does not hit the no-forwarders skip when widening actually happens`() {
        val root = buildRootBytes(
            ROOT,
            methods = [
                StubMethod("<init>", "(D)V", access = AccessFlag.PRIVATE),
                StubMethod("<init>", "(D$MARKER_DESC)V", access = AccessFlag.PUBLIC or AccessFlag.SYNTHETIC),
            ],
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(ctorSpec("(D)V"), root)
        assertTrue(
            result is BackingResult.Backed,
            "a spec with only a ctor descriptor must still be Backed once widened, got $result",
        )
    }

    @Test
    fun `pass integration -- RuntimeBackingPass dispatches a VALUE_CLASS_ERASURE_BRIDGE sidecar to ValueClassErasureBridgeRuntimeBacking`(
        @TempDir tempDir: Path,
    ) {
        val root = buildRootBytes(ROOT, methods = [StubMethod("lengthPlusOne-WBzxQrk", "(D)D")])
        val spec = specFor(forwarder("lengthPlusOne", "(D)D"))
        val classFile = tempDir.resolve("$ROOT.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, root)

        val expected = ValueClassErasureBridgeRuntimeBacking.apply(spec, root)
        check(expected is BackingResult.Backed) { "expected Backed, got $expected" }

        val sidecar = tempDir.resolve("$ROOT.value_class_erasure_bridge.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        assertFalse(Files.exists(sidecar), "the sidecar must be deleted after the pass runs")
        assertTrue(report.verified.isEmpty(), "unexpected verified entries: ${report.verified}")
        assertEquals(listOf(classFile), report.backed)
        assertEquals(expected.value.skipped, report.skipped)
        assertArrayEquals(expected.value.rootBytes, Files.readAllBytes(classFile))
    }

    companion {
        private val PKG = NES("kettle.sample")
        private val ROOT = NES("kettle/sample/Ruler")
        private const val MARKER_DESC = "Lkotlin/jvm/internal/DefaultConstructorMarker;"
    }
}
