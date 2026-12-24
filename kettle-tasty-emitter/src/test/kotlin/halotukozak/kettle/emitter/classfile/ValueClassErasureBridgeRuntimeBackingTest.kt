@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.support.instructionsOf
import halotukozak.kettle.emitter.support.isStaticMethod
import halotukozak.kettle.emitter.support.shouldHaveRootAndModule
import halotukozak.kettle.emitter.testing.shouldBeConsumedByPass
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3PlainClass
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValueClassRoot
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.JvmNames
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.toDescriptor
import halotukozak.kettle.util.toNonEmpty
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.maps.shouldContainKey
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * [RuntimeBackingSpec.allFor] builds one root-direct [RuntimeBackingSpec.ValueClassErasureBridge] spec
 * for an ORDINARY class's member whose parameter erases through a value class
 * ([halotukozak.kettle.model.scala3.Scala3DefDef.valueClassMangledHost], never [halotukozak.kettle.model.scala3.Scala3DefDef.valueClassMemberBridge]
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
        return Scala3ClassUnit(PKG, NES("Ruler"), classDef)
    }

    @Test
    fun `allFor builds one VALUE_CLASS_ERASURE_BRIDGE spec for a valueClassMangledHost member`() {
        val unit = rulerUnit(mangled = true)
        val spec = RuntimeBackingSpec
            .allFor(
                unit,
            ).filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()
        spec.shouldHaveRootAndModule("kettle/sample/Ruler", null)
        spec.valueClassErasureForwarders shouldEqual
            listOf(
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    NES("lengthPlusOne"),
                    Descriptor("(D)D"),
                    JvmInternalName("kettle/sample/Ruler"),
                    NES("lengthPlusOne"),
                ),
            )
    }

    @Test
    fun `a member with no value-class erasure gets no VALUE_CLASS_ERASURE_BRIDGE spec`() {
        val unit = rulerUnit(mangled = false)
        RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .firstOrNull()
            .shouldBeNull()
    }

    @Test
    fun `the same marked member on a value class root gets no VALUE_CLASS_ERASURE_BRIDGE spec`() {
        val unit = rulerUnit(mangled = true, isValueClass = true)
        RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .firstOrNull()
            .shouldBeNull()
    }

    @Test
    fun `a VALUE_CLASS_ERASURE_BRIDGE spec round-trips through render and parse`() {
        val spec = RuntimeBackingSpec.ValueClassErasureBridge(
            rootInternalName = JvmInternalName("kettle/sample/Ruler"),
            moduleInternalName = null,
            simpleName = NES("Ruler"),
            valueClassErasureForwarders = [
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    NES("lengthPlusOne"),
                    Descriptor("(D)D"),
                    JvmInternalName("kettle/sample/Ruler"),
                    NES("lengthPlusOne"),
                ),
                RuntimeBackingSpec.ValueClassErasureForwarder(
                    NES("scaled"),
                    Descriptor("(DI)D"),
                    JvmInternalName("kettle/sample/Ruler"),
                    NES("scaled"),
                ),
            ],
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    // ---- ValueClassErasureBridgeRuntimeBacking: synthetic real class files, real ASM resolution ----

    private fun forwarder(
        name: String,
        descriptor: String,
        hostName: String = name,
    ) = RuntimeBackingSpec
        .ValueClassErasureForwarder(NES(name), Descriptor(descriptor), ROOT, NES(hostName))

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
        Type.Sort.VOID -> visitInsn(Opcode.RETURN)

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
        internalName: JvmInternalName,
        fields: List<String> = [],
        methods: List<StubMethod> = [],
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            internalName,
            null,
            JvmInternalName("java/lang/Object"),
        )

        with(visitMethod(AccessFlag.PUBLIC, CONSTRUCTOR_NAME, JvmNames.NO_ARG_VOID_DESCRIPTOR).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                CONSTRUCTOR_NAME,
                JvmNames.NO_ARG_VOID_DESCRIPTOR,
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        for (field in fields) {
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES(field), Descriptor("D"), null, null)
        }

        for (m in methods) {
            val access = m.access ?: (AccessFlag.PUBLIC or (if (m.isStatic) AccessFlag.STATIC else AccessFlag(0)))
            val mv = visitMethod(access, NES(m.name), Descriptor(m.descriptor)).shouldNotBeNull()
            mv.visitCode()
            mv.stubReturn(Type.getReturnType(Descriptor(m.descriptor)))
            with(mv) {
                visitMaxs(0, 0)
                visitEnd()
            }
        }

        visitEnd()
        toByteArray()
    }

    /** [methodName]+[methodDescriptor]'s own real ASM access flags, or null when no such method is declared. */
    private fun accessFlagsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): AccessFlag? {
        var found: AccessFlag? = null
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() == methodName && descriptor.toString() == methodDescriptor) found = access
                    return null
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        return found
    }

    @Test
    fun `apply patches a plain-named forwarder that INVOKEVIRTUALs the real mangled instance method`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("lengthPlusOne-WBzxQrk", "(D)D")])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("lengthPlusOne", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "lengthPlusOne", "(D)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.lengthPlusOne-WBzxQrk(D)D",
                "INSN_${Opcode.DRETURN}",
            )
        isStaticMethod(result.value.rootBytes, "lengthPlusOne", "(D)D").shouldBeFalse()
        result.value.skipped.shouldBeEmpty()
    }

    @Test
    fun `apply patches a forwarder with a trailing non-value-class parameter`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("scaled-Qq1", "(DI)D")])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("scaled", "(DI)D")), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "scaled", "(DI)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "VAR_${Opcode.ILOAD} 3",
                "INVOKEVIRTUAL $ROOT.scaled-Qq1(DI)D",
                "INSN_${Opcode.DRETURN}",
            )
    }

    @Test
    fun `two candidates is a located skip naming both`() {
        val root = buildRootBytes(
            ROOT,
            methods = [StubMethod("f-aaa", "(D)D"), StubMethod("f-bbb", "(D)D")],
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("f", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "f-aaa"
        result.reason shouldContain "f-bbb"
        result.reason shouldContain "found 2"
    }

    @Test
    fun `zero candidates is a located skip`() {
        val root = buildRootBytes(ROOT)
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("f", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "found 0"
    }

    @Test
    fun `a member with no value-class erasure in its signature is unaffected -- control`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("plain", "(I)I")])
        val originalPlain = instructionsOf(root, "plain", "(I)I")
        val result = ValueClassErasureBridgeRuntimeBacking.apply(specFor(forwarder("lengthPlusOne", "(D)D")), root)
        withClue("plain is not in the spec at all") { result.shouldBeInstanceOf<BackingResult.Skipped>() }
        instructionsOf(root, "plain", "(I)I") shouldEqual originalPlain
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "lengthPlusOne", "(D)D") shouldEqual originalLengthPlusOne
    }

    // ---- PlainAccessorRuntimeBacking: kotlinc's mangled getter/setter fallback (Task 3) ----

    private fun accessorSpec(name: String, descriptor: String) = RuntimeBackingSpec.PlainAccessors(
        rootInternalName = ROOT,
        moduleInternalName = null,
        simpleName = NES("Lazy"),
        accessors = [RuntimeBackingSpec.Accessor(NES(name), Descriptor(descriptor))],
    )

    @Test
    fun `PlainAccessor fallback resolves kotlinc's mangled getter when unambiguous`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("getLm-OiqZhf4", "()D")))
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        result.shouldBeInstanceOf<BackingResult.Backed<ByteArray>>()
        instructionsOf(result.value, "lm", "()D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getLm-OiqZhf4()D",
                "INSN_${Opcode.DRETURN}",
            )
    }

    @Test
    fun `PlainAccessor fallback stays unresolved with two mangled getter candidates`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("getLm-OiqZhf4", "()D"), StubMethod("getLm-zzz", "()D")),
        )
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
    }

    @Test
    fun `PlainAccessor fallback prefers an exact getter over a mangled one`() {
        val root = buildRootBytes(
            ROOT,
            methods = listOf(StubMethod("getLm", "()D"), StubMethod("getLm-zzz", "()D")),
        )
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("lm", "D"), root)
        result.shouldBeInstanceOf<BackingResult.Backed<ByteArray>>()
        instructionsOf(result.value, "lm", "()D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getLm()D",
                "INSN_${Opcode.DRETURN}",
            )
    }

    private fun checkcastsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String
    ): List<String> {
        val casts = mutableListOf<String>()
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? = if (name.toString() == methodName && descriptor.toString() == methodDescriptor) {
                    object : MethodVisitor(APIVersion.ASM9) {
                        override fun visitTypeInsn(opcode: Opcode, typeName: JvmInternalName) {
                            if (opcode == Opcode.CHECKCAST) casts += typeName.toString()
                        }
                    }
                } else {
                    null
                }
            },
        )
        return casts
    }

    @Test
    fun `PlainAccessor reads a Nothing-typed property through kotlinc's Void getter`() {
        val root = buildRootBytes(ROOT, methods = listOf(StubMethod("getValue", "()Ljava/lang/Void;")))
        val result = PlainAccessorRuntimeBacking.apply(accessorSpec("value", "Lscala/runtime/Nothing$;"), root)
        result.shouldBeInstanceOf<BackingResult.Backed<ByteArray>>()
        val facade = "()Lscala/runtime/Nothing$;"
        instructionsOf(result.value, "value", facade) shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL $ROOT.getValue()Ljava/lang/Void;",
                "INSN_${Opcode.ARETURN}",
            )
        checkcastsOf(result.value, "value", facade) shouldEqual listOf("scala/runtime/Nothing$")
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
        return Scala3ClassUnit(PKG, NES("Box"), classDef)
    }

    @Test
    fun `allFor builds a VALUE_CLASS_ERASURE_BRIDGE spec carrying erasedCtorDescriptor when the ctor param erased`() {
        val unit = boxUnit(valueClassErasedCtor = true)
        val spec = RuntimeBackingSpec
            .allFor(
                unit,
            ).filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()
        spec.erasedCtorDescriptor?.toString() shouldEqual "(D)V"
        spec.valueClassErasureForwarders.shouldBeEmpty()
    }

    @Test
    fun `allFor builds no VALUE_CLASS_ERASURE_BRIDGE spec when the ctor param did not erase`() {
        val unit = boxUnit(valueClassErasedCtor = false)
        RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .firstOrNull()
            .shouldBeNull()
    }

    @Test
    fun `allFor builds no erasedCtorDescriptor spec for an abstract host -- nothing a real new could call`() {
        val unit = boxUnit(valueClassErasedCtor = true, isAbstract = true)
        withClue("an abstract host has no erased ctor-descriptor spec and no forwarders, so no spec at all") {
            RuntimeBackingSpec
                .allFor(unit)
                .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
                .firstOrNull()
                .shouldBeNull()
        }
    }

    @Test
    fun `allFor builds no erasedCtorDescriptor spec for a sealed host`() {
        val unit = boxUnit(valueClassErasedCtor = true, isSealed = true)
        RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .firstOrNull()
            .shouldBeNull()
    }

    @Test
    fun `a VALUE_CLASS_ERASURE_BRIDGE spec with only erasedCtorDescriptor round-trips through render and parse`() {
        val spec = RuntimeBackingSpec.ValueClassErasureBridge(
            rootInternalName = ROOT,
            moduleInternalName = null,
            simpleName = NES("Box"),
            erasedCtorDescriptor = Descriptor("(D)V"),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    // ---- GenericCtorBridge ----

    private fun genericCtorSpec() = RuntimeBackingSpec.ValueClassErasureBridge(
        rootInternalName = ROOT,
        moduleInternalName = null,
        simpleName = NES("Ruler"),
        genericCtorBridge = RuntimeBackingSpec.GenericCtorBridge(
            Descriptor("(Lkettle/sample/Box;I)V"),
            Descriptor("(Ljava/lang/Object;I)V"),
        ),
    )

    @Test
    fun `allFor builds a spec carrying genericCtorBridge for a class with a generic value class ctor param`() {
        val classDef = Scala3ClassDef(
            packageName = PKG,
            simpleName = NES("Ruler"),
            classParent = Scala3TypeRef.OBJECT,
            ctorParams = [
                Scala3Param(NES("b"), Scala3TypeRef.inPackage(PKG, NES("Box"))),
                Scala3Param(NES("n"), Scala3TypeRef.INT),
            ],
            genericValueClassCtorParams = mapOf(0 to Scala3TypeRef.OBJECT),
        )
        val spec = RuntimeBackingSpec
            .allFor(Scala3ClassUnit(PKG, NES("Ruler"), classDef))
            .filterIsInstance<RuntimeBackingSpec.ValueClassErasureBridge>()
            .single()
        spec.genericCtorBridge shouldEqual genericCtorSpec().genericCtorBridge
    }

    @Test
    fun `a spec with a genericCtorBridge round-trips through render and parse`() {
        val spec = genericCtorSpec()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `apply adds a constructor that unboxes the value class argument into the private erased one`() {
        val root = buildRootBytes(
            ROOT,
            methods = [
                StubMethod("<init>", "(Ljava/lang/Object;I)V", access = AccessFlag.PRIVATE),
            ],
        )
        val result = ValueClassErasureBridgeRuntimeBacking.apply(genericCtorSpec(), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        accessFlagsOf(result.value.rootBytes, "<init>", "(Lkettle/sample/Box;I)V")
            .shouldNotBeNull()
            .isPublic
            .shouldBeTrue()
        val instructions = instructionsOf(result.value.rootBytes, "<init>", "(Lkettle/sample/Box;I)V")
        instructions.any { it.contains("unbox-impl") }.shouldBeTrue()
        instructions.any { it.contains("(Ljava/lang/Object;I)V") }.shouldBeTrue()
    }

    @Test
    fun `apply located-skips the generic ctor bridge when the erased constructor is missing`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("other", "(I)I")])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(genericCtorSpec(), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "<init>(Ljava/lang/Object;I)V"
        accessFlagsOf(root, "<init>", "(Lkettle/sample/Box;I)V").shouldBeNull()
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
        val widenedCtorAccess = accessFlagsOf(widened, "<init>", "(D)V").shouldNotBeNull()
        widenedCtorAccess.isPublic.shouldBeTrue()
        widenedCtorAccess.isPrivate.shouldBeFalse()
        accessFlagsOf(widened, "<init>", "(D$MARKER_DESC)V") shouldEqual (AccessFlag.PUBLIC or AccessFlag.SYNTHETIC)
        instructionsOf(widened, "other", "(I)I") shouldEqual originalOther
    }

    @Test
    fun `widenToPublic is a byte-for-byte no-op when the key is absent`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("other", "(I)I")])
        val result = ClassFileEditor.widenToPublic(root, "<init>(D)V")
        accessFlagsOf(result, "<init>", "(D)V").shouldBeNull()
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
        erasedCtorDescriptor = erasedCtorDescriptor?.toDescriptor(),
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        val ctorAccess = accessFlagsOf(result.value.rootBytes, "<init>", "(D)V").shouldNotBeNull()
        ctorAccess.isPublic.shouldBeTrue()
        ctorAccess.isPrivate.shouldBeFalse()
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        val ctorAccess = accessFlagsOf(result.value.rootBytes, "<init>", "(D)V").shouldNotBeNull()
        ctorAccess.isPublic.shouldBeTrue()
        val table = ClassMemberTable.read(result.value.rootBytes)
        table.methods shouldContainKey NES("lengthPlusOne(D)D")
    }

    @Test
    fun `apply located-skips a private erased ctor with no marker twin, leaving its flags unchanged`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("<init>", "(D)V", access = AccessFlag.PRIVATE)])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(ctorSpec("(D)V"), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "<init>(D)V"
        result.reason shouldContain "DefaultConstructorMarker"
        val ctorAccess = accessFlagsOf(root, "<init>", "(D)V").shouldNotBeNull()
        ctorAccess.isPrivate.shouldBeTrue()
    }

    @Test
    fun `apply is a silent no-op (not a skip reason) when the erased ctor is already public, but still skips overall with no forwarders`() {
        val root = buildRootBytes(ROOT, methods = [StubMethod("<init>", "(D)V", access = AccessFlag.PUBLIC)])
        val result = ValueClassErasureBridgeRuntimeBacking.apply(ctorSpec("(D)V"), root)
        val skipped = withClue("nothing to back at all") { result.shouldBeInstanceOf<BackingResult.Skipped>() }
        skipped.reason shouldContain "has no representable value-class erasure forwarders"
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
        result.shouldBeInstanceOf<BackingResult.Backed<*>>()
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
        expected.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val sidecar = tempDir.resolve("$ROOT.value_class_erasure_bridge.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        sidecar.shouldBeConsumedByPass()
        report.verified.shouldBeEmpty()
        report.backed shouldEqual listOf(classFile)
        report.skipped shouldEqual expected.value.skipped
        Files.readAllBytes(classFile).toList() shouldEqual expected.value.rootBytes.toList()
    }

    companion {
        private val PKG = NES("kettle.sample")
        private val ROOT = JvmInternalName("kettle/sample/Ruler")
        private const val MARKER_DESC = "Lkotlin/jvm/internal/DefaultConstructorMarker;"
    }
}
