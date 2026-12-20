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
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.emitter.support.isStaticMethod
import halotukozak.kettle.emitter.support.shouldHaveRootAndModule
import halotukozak.kettle.emitter.testing.shouldBeConsumedByPass
import halotukozak.kettle.emitter.testing.shouldHaveNoInstructionStartingWith
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.intermediate.KVisibility
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * [RuntimeBackingSpec.allFor] builds one root-direct [RuntimeBackingSpec.ValueClassMemberBridgeRoot] spec
 * for a value class carrying at least one member marked [halotukozak.kettle.model.scala3.Scala3DefDef.valueClassMemberBridge]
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
        spec.shouldHaveRootAndModule("kettle/sample/Meters", null)
        spec.valueClassMemberBridges shouldEqual
            listOf(
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("plus"),
                    Descriptor("(Lkettle/sample/Meters;)Lkettle/sample/Meters;"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("plus"),
                    NES("v"),
                    returnBridged = true,
                    paramBridgedIndices = setOf(0),
                    hostDescriptor = Descriptor("(D)D"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("scaled"),
                    Descriptor("(I)D"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("scaled"),
                    NES("v"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("compareTo"),
                    Descriptor("(Lkettle/sample/Meters;)I"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("compareTo"),
                    NES("v"),
                    paramBridgedIndices = setOf(0),
                    hostDescriptor = Descriptor("(D)I"),
                ),
            )
        withClue(
            "toString has an unmangled dispatchable twin and must not be bridged: ${spec.valueClassMemberBridges}",
        ) {
            spec.valueClassMemberBridges.filter { it.name == NES("toString") }.shouldBeEmpty()
        }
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
        RuntimeBackingSpec
            .allFor(
                unit,
            ).filterIsInstance<RuntimeBackingSpec.ValueClassMemberBridgeRoot>()
            .firstOrNull()
            .shouldBeNull()
    }

    @Test
    fun `a public-constructor value class with a marked member gets both VALUE_CLASS and the member-bridge spec`() {
        val plusOnly: (KTypeRef) -> List<KFunctionDecl> = { self -> [standardMembers(self)[0]] }
        val privateUnit = mapMeters(visibility = KVisibility.PRIVATE, functions = plusOnly)
        val publicUnit = mapMeters(visibility = KVisibility.PUBLIC, functions = plusOnly)

        val privateValueClassSpec = RuntimeBackingSpec
            .allFor(privateUnit)
            .filterIsInstance<RuntimeBackingSpec.ValueClass>()
            .singleOrNull()
        privateValueClassSpec.shouldBeNull()

        val publicSpecs = RuntimeBackingSpec.allFor(publicUnit)
        val publicValueClassSpec = publicSpecs.filterIsInstance<RuntimeBackingSpec.ValueClass>().single()
        publicValueClassSpec.moduleInternalName?.toString() shouldEqual "kettle/sample/Meters\$"
        publicValueClassSpec.accessors shouldEqual listOf(RuntimeBackingSpec.Accessor(NES("v"), Descriptor("D")))

        val bridgeSpec = publicSpecs.filterIsInstance<RuntimeBackingSpec.ValueClassMemberBridgeRoot>().single()
        bridgeSpec.valueClassMemberBridges shouldEqual
            listOf(
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("plus"),
                    Descriptor("(Lkettle/sample/Meters;)Lkettle/sample/Meters;"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("plus"),
                    NES("v"),
                    returnBridged = true,
                    paramBridgedIndices = setOf(0),
                    hostDescriptor = Descriptor("(D)D"),
                ),
            )
    }

    @Test
    fun `a VALUE_CLASS_MEMBER_BRIDGE spec round-trips through render and parse`() {
        val spec = RuntimeBackingSpec.ValueClassMemberBridgeRoot(
            rootInternalName = JvmInternalName("kettle/sample/Meters"),
            moduleInternalName = null,
            simpleName = NES("Meters"),
            valueClassMemberBridges = [
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("plus"),
                    Descriptor("(Lkettle/sample/Meters;)Lkettle/sample/Meters;"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("plus"),
                    NES("v"),
                    returnBridged = true,
                    paramBridgedIndices = setOf(0),
                    hostDescriptor = Descriptor("(D)D"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("scaled"),
                    Descriptor("(I)D"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("scaled"),
                    NES("v"),
                ),
                RuntimeBackingSpec.ValueClassMemberBridge(
                    NES("compareTo"),
                    Descriptor("(Lkettle/sample/Meters;)I"),
                    JvmInternalName("kettle/sample/Meters"),
                    NES("compareTo"),
                    NES("v"),
                    paramBridgedIndices = setOf(0),
                    hostDescriptor = Descriptor("(D)I"),
                ),
            ],
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    // ---- ValueClassMemberBridgeRuntimeBacking: synthetic real class files, real ASM resolution ----

    private fun bridge(
        name: String,
        descriptor: String,
        hostName: String = name,
        underlyingFieldName: String = "v",
    ) = RuntimeBackingSpec.ValueClassMemberBridge(
        NES(name),
        Descriptor(descriptor),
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
     *  fields) and [methods] (each a stub body just returning a zero/null sentinel of its own return type)
     *  -- just enough for [ClassMemberTable.read]/[ValueClassMemberBridgeRuntimeBacking.resolve] to see the
     *  real declared shape a synthetic value-class root would carry. */
    private fun buildRootBytes(
        internalName: JvmInternalName,
        fields: List<String> = [],
        methods: List<StubMethod> = [],
        fieldDescriptor: String = "D",
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            ClassFileVersion.V1_8,
            AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
            internalName,
            superName = JvmInternalName("java/lang/Object"),
        )

        with(visitMethod(AccessFlag.PUBLIC, NES("<init>"), Descriptor("()V")).shouldNotBeNull()) {
            visitCode()
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName("java/lang/Object"),
                NES("<init>"),
                Descriptor("()V"),
                false,
            )
            visitInsn(Opcode.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }

        for (field in fields) {
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES(field), Descriptor(fieldDescriptor))
        }

        for ((name, descriptor, isStatic) in methods) {
            val access = AccessFlag.PUBLIC or (if (isStatic) AccessFlag.STATIC else AccessFlag(0))
            val mv = visitMethod(access, NES(name), Descriptor(descriptor)).shouldNotBeNull()
            mv.visitCode()
            mv.stubReturn(Type.getReturnType(Descriptor(descriptor)))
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
                    descriptor: Descriptor,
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
                                owner: JvmInternalName,
                                name: NonEmptyString,
                                descriptor: Descriptor,
                            ) {
                                insns += "FIELD_$opcode $owner.$name:$descriptor"
                            }

                            override fun visitMethodInsn(
                                opcode: Opcode,
                                owner: JvmInternalName,
                                name: NonEmptyString,
                                descriptor: Descriptor,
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

    @Test
    fun `shape 1 -- exact body, one value param`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("plus-AbCdEf1", "(DD)D", isStatic = true)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "plus", "(D)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.plus-AbCdEf1(DD)D",
                "INSN_${Opcode.DRETURN}",
            )
        isStaticMethod(result.value.rootBytes, "plus", "(D)D").shouldBeFalse()
    }

    @Test
    fun `shape 1 -- slot math, two double params`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("between-Zz9", "(DDD)D", isStatic = true)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("between", "(DD)D")), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "between", "(DD)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "VAR_${Opcode.DLOAD} 3",
                "INVOKESTATIC $ROOT.between-Zz9(DDD)D",
                "INSN_${Opcode.DRETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "label", "()Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "INVOKESTATIC $ROOT.label-Qq1(D)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "scaled", "(I)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.ILOAD} 1",
                "INVOKESTATIC $ROOT.scaled-impl(DI)D",
                "INSN_${Opcode.DRETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "times", "(I)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.ILOAD} 1",
                "INVOKESTATIC $ROOT.times-Uw1(DI)D",
                "INSN_${Opcode.DRETURN}",
            )
        instructionsOf(result.value.rootBytes, "times", "(D)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.times-Uw1(DD)D",
                "INSN_${Opcode.DRETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        val insns = instructionsOf(result.value.rootBytes, "compareTo", "(D)I")
        // Shape 2's exact instance-only body -- the real Duration `compareTo-LRDsOJo(J)I` shape this
        // whole kind is measured against, spelled out literally (not via the $ROOT template) so it is
        // grep-able verbatim: INVOKEVIRTUAL kettle/sample/Meters.compareTo-LRDsOJo(D)I
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL kettle/sample/Meters.compareTo-LRDsOJo(D)I",
                "INSN_${Opcode.IRETURN}",
            )
        insns shouldHaveNoInstructionStartingWith "FIELD_"
        isStaticMethod(result.value.rootBytes, "compareTo", "(D)I").shouldBeFalse()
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        val insns = instructionsOf(result.value.rootBytes, "compareTo", "(D)I")
        insns shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.compareTo-LRDsOJo(D)I",
                "INSN_${Opcode.IRETURN}",
            )
        insns shouldHaveNoInstructionStartingWith "INVOKESTATIC"
        insns shouldHaveNoInstructionStartingWith "FIELD_${Opcode.GETFIELD}"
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "compareTo", "(D)I") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.compareTo-LRDsOJo(D)I",
                "INSN_${Opcode.IRETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "describe", "(Ljava/lang/String;)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $ROOT.describe-Hh2(Ljava/lang/String;)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `skip -- zero candidates`() {
        val root = buildRootBytes(ROOT, fields = ["v"])
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "value-class member bridge"
        result.reason shouldContain "found 0"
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
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "found 2"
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
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "non-static"
        result.reason shouldContain "found 2"
    }

    @Test
    fun `skip -- wrong-descriptor instance method only`() {
        val root = buildRootBytes(
            ROOT,
            fields = ["v"],
            methods = [StubMethod("plus-A", "(DD)D", isStatic = false)],
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "found 0"
    }

    @Test
    fun `skip -- missing field on the shape-1 path`() {
        val root = buildRootBytes(ROOT, fields = ["w"], methods = [StubMethod("plus-A", "(DD)D", isStatic = true)])
        val result = ValueClassMemberBridgeRuntimeBacking.apply(specFor(bridge("plus", "(D)D")), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "no instance field 'v'"
    }

    @Test
    fun `partial -- one good and one bad bridge in the same spec`() {
        val root = buildRootBytes(ROOT, fields = ["v"], methods = [StubMethod("plus-A", "(DD)D", isStatic = true)])
        val result = ValueClassMemberBridgeRuntimeBacking.apply(
            specFor(bridge("plus", "(D)D"), bridge("scaled", "(I)D")),
            root,
        )
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped shouldHaveSize 1
        instructionsOf(result.value.rootBytes, "plus", "(D)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.plus-A(DD)D",
                "INSN_${Opcode.DRETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "plus", "(D)D") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $ROOT.v:D",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKESTATIC $ROOT.plus-A(DD)D",
                "INSN_${Opcode.DRETURN}",
            )
        instructionsOf(result.value.rootBytes, "compareTo", "(D)I") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.DLOAD} 1",
                "INVOKEVIRTUAL $ROOT.compareTo-A(D)I",
                "INSN_${Opcode.IRETURN}",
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
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "plus", "(D)D") shouldEqual originalPlus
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
        report.backed shouldContain classFile
        report.skipped.shouldBeEmpty()
        sidecar.shouldBeConsumedByPass()

        val patched = Files.readAllBytes(classFile)
        isStaticMethod(patched, "plus", "(D)D").shouldBeFalse()
        isStaticMethod(patched, "compareTo", "(D)I").shouldBeFalse()
    }

    private val nel = JvmInternalName("kettle/sample/Nel")
    private val nelBox = "Lkettle/sample/Nel;"

    private fun genericBridge(
        name: String,
        descriptor: String,
        hostDescriptor: String,
        returnBridged: Boolean = false,
        paramBridgedIndices: Set<Int> = [],
    ) = RuntimeBackingSpec.ValueClassMemberBridge(
        NES(name),
        Descriptor(descriptor),
        nel,
        NES(name),
        NES("all"),
        returnBridged = returnBridged,
        paramBridgedIndices = paramBridgedIndices,
        hostDescriptor = Descriptor(hostDescriptor),
    )

    private fun nelSpec(vararg bridges: RuntimeBackingSpec.ValueClassMemberBridge) =
        RuntimeBackingSpec.ValueClassMemberBridgeRoot(
            rootInternalName = nel,
            moduleInternalName = null,
            simpleName = NES("Nel"),
            valueClassMemberBridges = bridges.toList(),
        )

    @Test
    fun `a generic box parameter and return are unboxed and boxed around the static twin of the matching erased shape`() {
        val root = buildRootBytes(
            nel,
            fields = ["all"],
            fieldDescriptor = "Ljava/util/List;",
            methods = [
                StubMethod("plus-4ecDKKo", "(Ljava/util/List;Ljava/util/List;)Ljava/util/List;", isStatic = true),
                StubMethod("plus-GRJclVI", "(Ljava/util/List;Ljava/lang/Iterable;)Ljava/util/List;", isStatic = true),
            ],
        )
        val bridge = genericBridge(
            "plus",
            "($nelBox)$nelBox",
            "(Ljava/util/List;)Ljava/util/List;",
            returnBridged = true,
            paramBridgedIndices = setOf(0),
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(nelSpec(bridge), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "plus", "($nelBox)$nelBox") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "FIELD_${Opcode.GETFIELD} $nel.all:Ljava/util/List;",
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $nel.unbox-impl()Ljava/util/List;",
                "INVOKESTATIC $nel.plus-4ecDKKo(Ljava/util/List;Ljava/util/List;)Ljava/util/List;",
                "INVOKESTATIC $nel.box-impl(Ljava/util/List;)$nelBox",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a generic box return resolves the dispatchable instance twin before any static twin`() {
        val root = buildRootBytes(
            nel,
            fields = ["all"],
            fieldDescriptor = "Ljava/util/List;",
            methods = [
                StubMethod("distinct-YP0kYWs", "(Ljava/util/List;)Ljava/util/List;", isStatic = true),
                StubMethod("distinct-YP0kYWs", "()Ljava/util/List;", isStatic = false),
            ],
        )
        val bridge = genericBridge("distinct", "()$nelBox", "()Ljava/util/List;", returnBridged = true)
        val result = ValueClassMemberBridgeRuntimeBacking.apply(nelSpec(bridge), root)
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        instructionsOf(result.value.rootBytes, "distinct", "()$nelBox") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL $nel.distinct-YP0kYWs()Ljava/util/List;",
                "INVOKESTATIC $nel.box-impl(Ljava/util/List;)$nelBox",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a generic box member whose erased shape matches several real overloads is skipped, never bound to one of them`() {
        val root = buildRootBytes(
            nel,
            fields = ["all"],
            fieldDescriptor = "Ljava/util/List;",
            methods = [
                StubMethod("plus-aaaa", "(Ljava/util/List;Ljava/util/List;)Ljava/util/List;", isStatic = true),
                StubMethod("plus-bbbb", "(Ljava/util/List;Ljava/util/List;)Ljava/util/List;", isStatic = true),
            ],
        )
        val bridge = genericBridge(
            "plus",
            "($nelBox)$nelBox",
            "(Ljava/util/List;)Ljava/util/List;",
            returnBridged = true,
            paramBridgedIndices = setOf(0),
        )
        val result = ValueClassMemberBridgeRuntimeBacking.apply(nelSpec(bridge), root)
        result.shouldBeInstanceOf<BackingResult.Skipped>()
        result.reason shouldContain "plus"
    }

    @Test
    fun `a generic box member bridge round-trips its host descriptor through render and parse`() {
        val spec = nelSpec(
            genericBridge(
                "plus",
                "($nelBox)$nelBox",
                "(Ljava/util/List;)Ljava/util/List;",
                returnBridged = true,
                paramBridgedIndices = setOf(0),
            ),
            genericBridge("distinct", "()$nelBox", "()Ljava/util/List;", returnBridged = true),
        )
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    // kotlinc's hash for this parameter type is `-15C34E`: URL-safe Base64 uses '-' as a digit.
    private val minusOffset = bridge("minus", "(Lkettle/sample/Offset;)J").copy(
        paramBridgedIndices = setOf(0),
        hostDescriptor = Descriptor("(J)J"),
    )

    @Test
    fun `a hash containing a hyphen wins over an instance method of the same erased shape`() {
        val table = ClassMemberTable.read(
            buildRootBytes(
                ROOT,
                fields = ["v"],
                fieldDescriptor = "J",
                methods = [
                    StubMethod("minus-LRDsOJo", "(J)J", isStatic = false),
                    StubMethod("minus--15C34E", "(JJ)J", isStatic = true),
                ],
            ),
        )

        val result = ValueClassMemberBridgeRuntimeBacking.resolve(minusOffset, table)

        result.shouldBeInstanceOf<BackingResult.Backed<ValueClassMemberBridgeRuntimeBacking.Target>>()
        result.value.methodName shouldEqual NES("minus--15C34E")
    }

    @Test
    fun `a hash containing a hyphen tells apart two static methods of the same shape`() {
        val table = ClassMemberTable.read(
            buildRootBytes(
                ROOT,
                fields = ["v"],
                fieldDescriptor = "J",
                methods = [
                    StubMethod("minus-LRDsOJo", "(JJ)J", isStatic = true),
                    StubMethod("minus--15C34E", "(JJ)J", isStatic = true),
                ],
            ),
        )

        val result = ValueClassMemberBridgeRuntimeBacking.resolve(minusOffset, table)

        result.shouldBeInstanceOf<BackingResult.Backed<ValueClassMemberBridgeRuntimeBacking.Target>>()
        result.value.methodName shouldEqual NES("minus--15C34E")
    }

    companion {
        private val PKG = NES("kettle.sample")
        private val ROOT = JvmInternalName("kettle/sample/Meters")
    }
}
