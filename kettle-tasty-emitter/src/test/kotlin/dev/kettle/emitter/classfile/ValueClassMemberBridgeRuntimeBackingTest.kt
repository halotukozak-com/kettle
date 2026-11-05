@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import dev.kettle.emitter.APIVersion
import dev.kettle.emitter.AccessFlag
import dev.kettle.emitter.ClassReader
import dev.kettle.emitter.ClassVisitor
import dev.kettle.emitter.MethodVisitor
import dev.kettle.emitter.Opcode
import dev.kettle.emitter.ParsingOptions.Companion.SKIP_CODE
import dev.kettle.emitter.ParsingOptions.Companion.SKIP_DEBUG
import dev.kettle.emitter.ParsingOptions.Companion.SKIP_FRAMES
import dev.kettle.mapper.mapped
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KPlainClass
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.model.intermediate.KVisibility
import dev.kettle.model.scala3.Scala3SourceUnit
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import dev.kettle.emitter.ClassFileVersion
import dev.kettle.emitter.ClassWriter
import dev.kettle.emitter.Type
import java.nio.file.Files
import java.nio.file.Path

/**
 * [RuntimeBackingSpec.allFor] builds one root-direct [RuntimeBackingSpec.ValueClassMemberBridgeRoot] spec
 * for a value class carrying at least one member marked [dev.kettle.model.scala3.Scala3DefDef.valueClassMemberBridge]
 * (either shape), composing alongside an unchanged [RuntimeBackingSpec.ValueClass] spec when the primary
 * constructor is public. The sidecar round-trips it losslessly.
 */
class ValueClassMemberBridgeRuntimeBackingTest {
    private val metersRef =
        KTypeRef(PKG, NES("Meters"), isValueClass = true, valueClassUnderlying = KTypeRef.DOUBLE)

    /** Builds a value class named Meters, with a Comparable<Meters> supertype when [withComparable]. */
    private fun mapMeters(
        visibility: KVisibility = KVisibility.INTERNAL,
        withComparable: Boolean = true,
        functions: (metersSelfRef: KTypeRef) -> List<KFunctionDecl> = { [] },
    ): Scala3SourceUnit {
        val metersSelfRef = metersRef.copy(valueClassHasExtraSupertype = withComparable)
        val meters = KClassDecl(
            packageName = PKG,
            simpleName = NES("Meters"),
            shape = KPlainClass(isValueClass = true),
            primaryConstructorVisibility = visibility,
            primaryConstructorParams = [KValueParam(NES("v"), KTypeRef.DOUBLE)],
            superInterfaces = if (withComparable) {
                [KTypeRef(NES("kotlin"), NES("Comparable"), typeArguments = [metersSelfRef])]
            } else {
                []
            },
            functions = functions(metersSelfRef),
        )
        val file = KFileDecl(PKG, NES("Meters.kt"), classes = [meters])
        val mapped = KModule([file]).mapped()
        return mapped.units.single().unit
    }

    /** `plus(other: Meters): Meters` (twin=false), `scaled(factor: Int): Double` (twin=false),
     *  `compareTo(other: Meters): Int` (twin=true), `toString(): String` (twin=true), in declaration order. */
    private fun standardMembers(metersSelfRef: KTypeRef): List<KFunctionDecl> = [
        KFunctionDecl(
            NES("plus"),
            metersSelfRef,
            valueParameters = [KValueParam(NES("other"), metersSelfRef)],
            hasDispatchableTwin = false,
        ),
        KFunctionDecl(
            NES("scaled"),
            KTypeRef.DOUBLE,
            valueParameters = [KValueParam(NES("factor"), KTypeRef.INT)],
            hasDispatchableTwin = false,
        ),
        KFunctionDecl(
            NES("compareTo"),
            KTypeRef.INT,
            valueParameters = [KValueParam(NES("other"), metersSelfRef)],
            hasDispatchableTwin = true,
        ),
        KFunctionDecl(
            NES("toString"),
            KTypeRef.STRING,
            hasDispatchableTwin = true,
        ),
    ]

    @Test
    fun `allFor builds one root-direct VALUE_CLASS_MEMBER_BRIDGE spec for both bridge shapes`() {
        val unit = mapMeters(visibility = KVisibility.INTERNAL, functions = ::standardMembers)
        val spec = RuntimeBackingSpec
            .allFor(
                unit,
            ).filterIsInstance<RuntimeBackingSpec.ValueClassMemberBridgeRoot>()
            .single()
        assertEquals("kettle/sample/Meters", spec.rootInternalName.toString())
        assertNull(spec.moduleInternalName?.toString())
        assertEquals(
            listOf(
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("plus"),
                    NES("(D)D"),
                    NES("kettle/sample/Meters"),
                    NES("plus"),
                    NES("v"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("scaled"),
                    NES("(I)D"),
                    NES("kettle/sample/Meters"),
                    NES("scaled"),
                    NES("v"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("compareTo"),
                    NES("(D)I"),
                    NES("kettle/sample/Meters"),
                    NES("compareTo"),
                    NES("v"),
                ),
            ),
            spec.valueClassMemberBridges,
        )
        assertTrue(
            spec.valueClassMemberBridges.none { it.name == NES("toString") },
            "toString has an unmangled dispatchable twin and must not be bridged: ${spec.valueClassMemberBridges}",
        )
    }

    @Test
    fun `a value class with only unmangled dispatchable members gets no VALUE_CLASS_MEMBER_BRIDGE spec`() {
        val unit = mapMeters(
            visibility = KVisibility.INTERNAL,
            withComparable = false,
            functions = {
                [
                    KFunctionDecl(NES("toString"), KTypeRef.STRING, hasDispatchableTwin = true),
                    KFunctionDecl(NES("hashCode"), KTypeRef.INT, hasDispatchableTwin = true),
                    KFunctionDecl(
                        NES("equals"),
                        KTypeRef.BOOLEAN,
                        valueParameters = [
                            KValueParam(
                                NES("other"),
                                KTypeRef(NES("kotlin"), NES("Any"), isNullable = true),
                            ),
                        ],
                        hasDispatchableTwin = true,
                    ),
                ]
            },
        )
        assertNull(
            RuntimeBackingSpec
                .allFor(
                    unit,
                ).filterIsInstance<RuntimeBackingSpec.ValueClassMemberBridgeRoot>()
                .firstOrNull(),
        )
    }

    @Test
    fun `a public-constructor value class with a marked member gets both VALUE_CLASS and the member-bridge spec`() {
        val plusOnly: (KTypeRef) -> List<KFunctionDecl> = { self -> [standardMembers(self)[0]] }
        val internalUnit = mapMeters(visibility = KVisibility.INTERNAL, functions = plusOnly)
        val publicUnit = mapMeters(visibility = KVisibility.PUBLIC, functions = plusOnly)

        val internalValueClassSpec = RuntimeBackingSpec
            .allFor(internalUnit)
            .filterIsInstance<RuntimeBackingSpec.ValueClass>()
            .singleOrNull()
        assertNull(internalValueClassSpec, "an internal-constructor value class must not get a VALUE_CLASS spec")

        val publicSpecs = RuntimeBackingSpec.allFor(publicUnit)
        val publicValueClassSpec = publicSpecs.filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        assertEquals("kettle/sample/Meters\$", publicValueClassSpec.moduleInternalName?.toString())
        assertEquals(listOf(RuntimeBackingSpec.Accessor(NES("v"), NES("D"))), publicValueClassSpec.accessors)

        val bridgeSpec = publicSpecs.filterIsInstance<RuntimeBackingSpec.ValueClassMemberBridgeRoot>().single()
        assertEquals(
            listOf(
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("plus"),
                    NES("(D)D"),
                    NES("kettle/sample/Meters"),
                    NES("plus"),
                    NES("v"),
                ),
            ),
            bridgeSpec.valueClassMemberBridges,
        )
    }

    @Test
    fun `a VALUE_CLASS_MEMBER_BRIDGE spec round-trips through render and parse`() {
        val spec = RuntimeBackingSpec.ValueClassMemberBridgeRoot(
            rootInternalName = NES("kettle/sample/Meters"),
            moduleInternalName = null,
            simpleName = NES("Meters"),
            valueClassMemberBridges = [
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("plus"),
                    NES("(D)D"),
                    NES("kettle/sample/Meters"),
                    NES("plus"),
                    NES("v"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("scaled"),
                    NES("(I)D"),
                    NES("kettle/sample/Meters"),
                    NES("scaled"),
                    NES("v"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("compareTo"),
                    NES("(D)I"),
                    NES("kettle/sample/Meters"),
                    NES("compareTo"),
                    NES("v"),
                ),
            ],
        )
        assertEquals(spec, RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)))
    }

    // ---- ValueClassMemberBridgeRuntimeBacking: synthetic real class files, real ASM resolution ----

    private fun bridge(
        name: String,
        descriptor: String,
        hostName: String = name,
        underlyingFieldName: String = "v",
    ) = RuntimeBackingSpec.ValueClassMemberBridge(
        NES(name),
        NES(descriptor),
        ROOT,
        NES(hostName),
        NES(underlyingFieldName),
    )

    private fun specFor(vararg bridges: RuntimeBackingSpec.ValueClassMemberBridge) =
        RuntimeBackingSpec.ValueClassMemberBridgeRoot(
            rootInternalName = ROOT,
            moduleInternalName = null,
            simpleName = NES("Meters"),
            valueClassMemberBridges = bridges.toList(),
        )

    private data class StubMethod(
        val name: String,
        val descriptor: String,
        val isStatic: Boolean,
    )

    private fun MethodVisitor.stubReturn(returnType: Type): Unit = when (returnType.sort) {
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
     *  fields) and [methods] (each a stub body just returning a zero/null sentinel of its own return type)
     *  -- just enough for [ClassMemberTable.read]/[ValueClassMemberBridgeRuntimeBacking.resolve] to see the
     *  real declared shape a synthetic value-class root would carry. */
    private fun buildRootBytes(
        internalName: NonEmptyString,
        fields: List<String> = [],
        methods: List<StubMethod> = [],
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            internalName,
            superName = NES("java/lang/Object"),
        )

        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), NES("()V"))!!) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(Opcode.INVOKESPECIAL, NES("java/lang/Object"), NES("<init>"), NES("()V"), false)
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        for (field in fields) {
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES(field), NES("D"))
        }

        for ((name, descriptor, isStatic) in methods) {
            val access = AccessFlag.PUBLIC or (if (isStatic) AccessFlag.STATIC else AccessFlag(0))
            val mv = visitMethod(access, NES(name), NES(descriptor))!!
            mv.visitCode()
            mv.stubReturn(Type.getReturnType(NES(descriptor)))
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

                            override fun visitFieldInsn(
                                opcode: Opcode,
                                owner: NonEmptyString,
                                name: NonEmptyString,
                                descriptor: NonEmptyString,
                            ) {
                                insns += "FIELD_$opcode $owner.$name:$descriptor"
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
    fun `shape 1 -- exact body, one value param`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("plus-AbCdEf1", "(DD)D", isStatic = true)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.plus-AbCdEf1(DD)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "plus", "(D)D"),
        )
        assertFalse(isStaticMethod(result.value.rootBytes, "plus", "(D)D"))
    }

    @Test
    fun `shape 1 -- slot math, two double params`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("between-Zz9", "(DDD)D", isStatic = true)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("between", "(DD)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "VAR_${Opcode.DLOAD} 3",
                "INVOKESTATIC $ROOT.between-Zz9(DDD)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "between", "(DD)D"),
        )
    }

    @Test
    fun `shape 1 -- different return type`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("label-Qq1", "(D)Ljava/lang/String;", isStatic = true)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("label", "()Ljava/lang/String;")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "INVOKESTATIC $ROOT.label-Qq1(D)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            ),
            instructionsOf(result.value.rootBytes, "label", "()Ljava/lang/String;"),
        )
    }

    @Test
    fun `shape 1 -- -impl suffix`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("scaled-impl", "(DI)D", isStatic = true)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("scaled", "(I)D")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.ILOAD} 1",
                "INVOKESTATIC $ROOT.scaled-impl(DI)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "scaled", "(I)D"),
        )
    }

    @Test
    fun `shape 1 -- overload disambiguation resolves each bridge to its own descriptor`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("times-Uw1", "(DI)D", isStatic = true),
                StubMethod("times-Uw1", "(DD)D", isStatic = true),
            ],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("times", "(I)D"), bridge("times", "(D)D")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.ILOAD} 1",
                "INVOKESTATIC $ROOT.times-Uw1(DI)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "times", "(I)D"),
        )
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.times-Uw1(DD)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "times", "(D)D"),
        )
    }

    @Test
    fun `shape 2 -- instance-only`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("compareTo-LRDsOJo", "(D)I", isStatic = false)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("compareTo", "(D)I")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        val insns = instructionsOf(result.value.rootBytes, "compareTo", "(D)I")
        // Shape 2's exact instance-only body -- the real Duration `compareTo-LRDsOJo(J)I` shape this
        // whole kind is measured against, spelled out literally (not via the $ROOT template) so it is
        // grep-able verbatim: INVOKEVIRTUAL kettle/sample/Meters.compareTo-LRDsOJo(D)I
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL kettle/sample/Meters.compareTo-LRDsOJo(D)I",
                "INSN_${Opcode.IRETURN}",
            ),
            insns,
        )
        assertTrue(insns.none { it.startsWith("FIELD_") }, "shape 2 must never GETFIELD: $insns")
        assertFalse(isStaticMethod(result.value.rootBytes, "compareTo", "(D)I"))
    }

    @Test
    fun `shape 2 -- both instance and static twins present resolves to the instance one`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("compareTo-LRDsOJo", "(D)I", isStatic = false),
                StubMethod("compareTo-LRDsOJo", "(DD)I", isStatic = true),
            ],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("compareTo", "(D)I")), root)
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        val insns = instructionsOf(result.value.rootBytes, "compareTo", "(D)I")
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.compareTo-LRDsOJo(D)I",
                "INSN_${Opcode.IRETURN}",
            ),
            insns,
        )
        assertTrue(insns.none { it.startsWith("INVOKESTATIC") }, "must not fall back to the static twin: $insns")
        assertTrue(insns.none { it.startsWith("FIELD_${Opcode.GETFIELD}") }, "must not GETFIELD: $insns")
    }

    @Test
    fun `shape 2 -- needs no underlying field, even when the field is named differently`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["w"],
            methods = [StubMethod("compareTo-LRDsOJo", "(D)I", isStatic = false)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("compareTo", "(D)I", underlyingFieldName = "v")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.compareTo-LRDsOJo(D)I",
                "INSN_${Opcode.IRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "compareTo", "(D)I"),
        )
    }

    @Test
    fun `shape 2 -- reference-typed`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("describe-Hh2", "(Ljava/lang/String;)Ljava/lang/String;", isStatic = false),
            ],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("describe", "(Ljava/lang/String;)Ljava/lang/String;")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $ROOT.describe-Hh2(Ljava/lang/String;)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            ),
            instructionsOf(result.value.rootBytes, "describe", "(Ljava/lang/String;)Ljava/lang/String;"),
        )
    }

    @Test
    fun `skip -- zero candidates`() {
        val root = buildRootBytes(ROOT, fields = ["v"])
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("value-class member bridge"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("found 0"), "reason was: ${result.reason}")
    }

    @Test
    fun `skip -- two static candidates`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("plus-A", "(DD)D", isStatic = true),
                StubMethod("plus-B", "(DD)D", isStatic = true),
            ],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("found 2"), "reason was: ${result.reason}")
    }

    @Test
    fun `skip -- two instance candidates`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("compareTo-A", "(D)I", isStatic = false),
                StubMethod("compareTo-B", "(D)I", isStatic = false),
            ],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("compareTo", "(D)I")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("non-static"), "reason was: ${result.reason}")
        assertTrue(result.reason.contains("found 2"), "reason was: ${result.reason}")
    }

    @Test
    fun `skip -- wrong-descriptor instance method only`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("plus-A", "(DD)D", isStatic = false)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("found 0"), "reason was: ${result.reason}")
    }

    @Test
    fun `skip -- missing field on the shape-1 path`() {
        val root = buildRootBytes(ROOT, fields = ["w"], methods = [StubMethod("plus-A", "(DD)D", isStatic = true)])
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        check(result is BackingResult.Skipped) { "expected Skipped, got $result" }
        assertTrue(result.reason.contains("no instance field 'v'"), "reason was: ${result.reason}")
    }

    @Test
    fun `partial -- one good and one bad bridge in the same spec`() {
        val root = buildRootBytes(ROOT, fields = ["v"], methods = [StubMethod("plus-A", "(DD)D", isStatic = true)])
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("plus", "(D)D"), bridge("scaled", "(I)D")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertEquals(1, result.value.skipped.size, "expected exactly one skip reason: ${result.value.skipped}")
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.plus-A(DD)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "plus", "(D)D"),
        )
    }

    @Test
    fun `mixed shapes -- plus (shape 1) and compareTo (shape 2) both patched, no skips`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("plus-A", "(DD)D", isStatic = true),
                StubMethod("compareTo-A", "(D)I", isStatic = false),
            ],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("plus", "(D)D"), bridge("compareTo", "(D)I")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(result.value.skipped.isEmpty(), "unexpected skips: ${result.value.skipped}")
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.plus-A(DD)D",
                "INSN_${Opcode.DRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "plus", "(D)D"),
        )
        assertEquals(
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.compareTo-A(D)I",
                "INSN_${Opcode.IRETURN}",
            ),
            instructionsOf(result.value.rootBytes, "compareTo", "(D)I"),
        )
    }

    @Test
    fun `already declared -- a bridge whose method the root already declares is dropped silently`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                // The root already has a REAL instance plus(D)D -- unrelated to the bridge shape, a
                // distinguishable stub body so the test can confirm it stays untouched.
                StubMethod("plus", "(D)D", isStatic = false),
                StubMethod("scaled-impl", "(DI)D", isStatic = true),
            ],
        )
        val originalPlus = instructionsOf(root, "plus", "(D)D")
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("plus", "(D)D"), bridge("scaled", "(I)D")),
            root,
        )
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(
            result.value.skipped.isEmpty(),
            "the already-declared bridge must be dropped silently, not skipped-with-reason: ${result.value.skipped}",
        )
        assertEquals(
            originalPlus,
            instructionsOf(result.value.rootBytes, "plus", "(D)D"),
            "plus's own body must stay untouched",
        )
    }

    @Test
    fun `pass integration -- RuntimeBackingPass patches a real class from its sidecar`(
        @TempDir tempDir: Path,
    ) {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [
                StubMethod("plus-A", "(DD)D", isStatic = true),
                StubMethod("compareTo-B", "(D)I", isStatic = false),
                StubMethod("compareTo-B", "(DD)I", isStatic = true),
            ],
        )
        val classFile = tempDir.resolve("$ROOT.class")
        Files.createDirectories(classFile.parent)
        Files.write(classFile, root)

        val spec =
            specFor(bridge("plus", "(D)D", hostName = "plus"), bridge("compareTo", "(D)I", hostName = "compareTo"))
        val sidecar = tempDir.resolve("$ROOT.value_class_member_bridge.${RuntimeBackingSpec.SIDECAR_EXTENSION}")
        Files.write(sidecar, RuntimeBackingSpec.render(spec).toByteArray())

        val report = RuntimeBackingPass.run(tempDir)
        assertTrue(report.backed.contains(classFile), "expected $classFile in ${report.backed}")
        assertTrue(report.skipped.isEmpty(), "unexpected skips: ${report.skipped}")
        assertFalse(Files.exists(sidecar), "the sidecar must be deleted after the pass runs")

        val patched = Files.readAllBytes(classFile)
        assertFalse(isStaticMethod(patched, "plus", "(D)D"))
        assertFalse(isStaticMethod(patched, "compareTo", "(D)I"))
    }

    companion {
        private val PKG = NES("kettle.sample")
        private val ROOT = NES("kettle/sample/Meters")
    }
}
