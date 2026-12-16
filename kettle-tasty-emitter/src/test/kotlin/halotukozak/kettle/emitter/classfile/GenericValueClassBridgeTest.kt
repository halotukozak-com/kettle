@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.support.instructionsOf
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.Type

/**
 * A generic `@JvmInline value class` in a direct signature position is compiled by kotlinc to its erased
 * underlying type (`Object` for an unbounded type parameter, the bound for a bounded one) under a hash-mangled
 * method name. The runtime backing patches a method taking and returning the box class that unboxes each
 * marked parameter, calls the real host and boxes a marked return, with the box class and the underlying
 * type read from the bridge descriptors and the resolved host.
 */
class GenericValueClassBridgeTest {
    private val pkg = NES("kettle.sample")
    private val facadeInternalName = JvmInternalName("kettle/sample/BoxKt")
    private val boxInternalName = "kettle/sample/Box"
    private val boxOfString = Scala3TypeRef(pkg, NES("Box"), typeArguments = [Scala3TypeRef.STRING])
    private val boxOfInt = Scala3TypeRef(pkg, NES("Box"), typeArguments = [Scala3TypeRef.INT])

    private class StubMethod(
        val name: String,
        val descriptor: String,
        val isStatic: Boolean,
        val isFinal: Boolean = false,
    )

    private fun stubHostBytes(internalName: String, vararg methods: StubMethod): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.SUPER,
                JvmInternalName(internalName),
                superName = JvmInternalName("java/lang/Object"),
            )
            for (method in methods) {
                val access = AccessFlag.PUBLIC or (if (method.isStatic) AccessFlag.STATIC else AccessFlag(0)) or
                    (if (method.isFinal) AccessFlag.FINAL else AccessFlag(0))
                with(visitMethod(access, NES(method.name), Descriptor(method.descriptor)).shouldNotBeNull()) {
                    visitCode()
                    when (Type.getReturnType(method.descriptor).sort) {
                        Type.OBJECT, Type.ARRAY -> {
                            visitInsn(Opcode.ACONST_NULL)
                            visitInsn(Opcode.ARETURN)
                        }

                        else -> {
                            visitInsn(Opcode.ICONST_0)
                            visitInsn(Opcode.IRETURN)
                        }
                    }
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
            toByteArray()
        }

    private fun facadeUnit(vararg methods: Scala3DefDef): Scala3SourceUnit = Scala3ObjectUnit(
        pkg,
        NES($$"Box$package"),
        objectDef = Scala3ObjectDef(
            packageName = pkg,
            simpleName = NES($$"Box$package"),
            isSynthetic = true,
            methods = methods.toList(),
            jvmFacadeInternalName = facadeInternalName,
        ),
    )

    private fun applyFacade(
        unit: Scala3SourceUnit,
        hostBytes: ByteArray,
        roundTrip: Boolean = false
    ): BackingResult<*> {
        val allFor = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val spec = if (roundTrip) {
            RuntimeBackingSpec.parse(RuntimeBackingSpec.render(allFor)) as RuntimeBackingSpec.ModuleFacade
        } else {
            allFor
        }
        return ModuleFacadeRuntimeBacking.apply(
            spec,
        ) { host ->
            ifOrNull(host == facadeInternalName) {
                hostBytes
            }
        }
    }

    private fun moduleBytes(result: BackingResult<*>): ByteArray {
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()
        return result.value.moduleBytes
    }

    private val describe = Scala3DefDef(
        name = NES("describe"),
        returnType = Scala3TypeRef.STRING,
        params = [Scala3Param(NES("b"), boxOfString)],
        jvmOwnerInternalName = facadeInternalName,
        valueClassMangledHost = true,
        directBridgeParamIndices = [0],
    )

    @Test
    fun `a boxed parameter is unboxed through the box class before the mangled static host call`() {
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("describe-fmjqIBg", "(Ljava/lang/Object;)Ljava/lang/String;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(describe), host))

        instructionsOf(bytes, "describe", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/lang/Object;",
                "INVOKESTATIC kettle/sample/BoxKt.describe-fmjqIBg(Ljava/lang/Object;)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    private val millis = Scala3TypeRef(NES("kettle.sample"), NES("Millis"))

    private val waitFor = Scala3DefDef(
        name = NES("waitFor"),
        returnType = Scala3TypeRef.STRING,
        params = [Scala3Param(NES("ms"), millis)],
        jvmOwnerInternalName = facadeInternalName,
        valueClassMangledHost = true,
        directBridgeParamIndices = [0],
        directBridgeUnderlying = mapOf(0 to Scala3TypeRef.LONG),
    )

    @Test
    fun `a bridged parameter reaches the mangled host and never a plain overload with the same descriptor`() {
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("waitFor", "(J)Ljava/lang/String;", isStatic = true),
            StubMethod("waitFor-AbCdEfG", "(J)Ljava/lang/String;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(waitFor), host))

        instructionsOf(bytes, "waitFor", "(Lkettle/sample/Millis;)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL kettle/sample/Millis.unbox-impl()J",
                "INVOKESTATIC kettle/sample/BoxKt.waitFor-AbCdEfG(J)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    private val makeAll = Scala3DefDef(
        name = NES("makeAll"),
        returnType = boxOfString,
        params = [
            Scala3Param(NES("head"), Scala3TypeRef.STRING),
            Scala3Param(NES("tail"), Scala3TypeRef.array(Scala3TypeRef.STRING), isVararg = true),
        ],
        jvmOwnerInternalName = facadeInternalName,
        valueClassMangledHost = true,
        directBridgeReturn = true,
    )

    @Test
    fun `a vararg function returning a boxed value converts the Seq to the host array before the call`() {
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("makeAll", "(Ljava/lang/String;[Ljava/lang/String;)Ljava/lang/Object;", isStatic = true),
        )
        for (roundTrip in listOf(false, true)) {
            val bytes = moduleBytes(applyFacade(facadeUnit(makeAll), host, roundTrip))

            instructionsOf(
                bytes,
                "makeAll",
                "(Ljava/lang/String;Lscala/collection/immutable/Seq;)Lkettle/sample/Box;",
            ) shouldEqual
                listOf(
                    "VAR_${Opcode.ALOAD} 1",
                    "VAR_${Opcode.ALOAD} 2",
                    "INSN_${Opcode.DUP}",
                    "OP_${Opcode.INVOKEINTERFACE} scala/collection/immutable/Seq.size()I",
                    "INSN_${Opcode.DUP_X1}",
                    "OP_${Opcode.INVOKEINTERFACE} scala/collection/immutable/Seq.copyToArray(Ljava/lang/Object;)I",
                    "INSN_${Opcode.POP}",
                    "INVOKESTATIC kettle/sample/BoxKt.makeAll(Ljava/lang/String;[Ljava/lang/String;)Ljava/lang/Object;",
                    "INVOKESTATIC $boxInternalName.box-impl(Ljava/lang/Object;)L$boxInternalName;",
                    "INSN_${Opcode.ARETURN}",
                )
        }
    }

    @Test
    fun `the resolved mangled host survives the sidecar round trip`() {
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("describe-fmjqIBg", "(Ljava/lang/Object;)Ljava/lang/String;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(describe), host, roundTrip = true))

        instructionsOf(bytes, "describe", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/lang/Object;",
                "INVOKESTATIC kettle/sample/BoxKt.describe-fmjqIBg(Ljava/lang/Object;)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a boxed return is boxed through the box class, with or without a mangled host name`() {
        val make = Scala3DefDef(
            name = NES("make"),
            returnType = boxOfString,
            params = [Scala3Param(NES("s"), Scala3TypeRef.STRING)],
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeReturn = true,
        )
        for (hostName in listOf("make", "make-oS-7MA8")) {
            val host = stubHostBytes(
                facadeInternalName.toString(),
                StubMethod(hostName, "(Ljava/lang/String;)Ljava/lang/Object;", isStatic = true),
            )
            val bytes = moduleBytes(applyFacade(facadeUnit(make), host))

            instructionsOf(bytes, "make", "(Ljava/lang/String;)Lkettle/sample/Box;") shouldEqual
                listOf(
                    "VAR_${Opcode.ALOAD} 1",
                    "INVOKESTATIC kettle/sample/BoxKt.$hostName(Ljava/lang/String;)Ljava/lang/Object;",
                    "INVOKESTATIC $boxInternalName.box-impl(Ljava/lang/Object;)L$boxInternalName;",
                    "INSN_${Opcode.ARETURN}",
                )
        }
    }

    @Test
    fun `a nullable boxed return passes null through and boxes only a non-null host result, also after a sidecar round trip`() {
        val maybe = Scala3DefDef(
            name = NES("maybe"),
            returnType = boxOfString,
            params = [Scala3Param(NES("s"), Scala3TypeRef.STRING)],
            jvmOwnerInternalName = facadeInternalName,
            directBridgeReturn = true,
            directBridgeReturnNullable = true,
            directBridgeUnderlying = mapOf(Scala3DefDef.BRIDGE_RETURN to Scala3TypeRef(NES("java.util"), NES("List"))),
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("maybe", "(Ljava/lang/String;)Ljava/util/List;", isStatic = true),
        )
        for (roundTrip in listOf(false, true)) {
            val bytes = moduleBytes(applyFacade(facadeUnit(maybe), host, roundTrip))

            instructionsOf(bytes, "maybe", "(Ljava/lang/String;)Lkettle/sample/Box;") shouldEqual
                listOf(
                    "VAR_${Opcode.ALOAD} 1",
                    "INVOKESTATIC kettle/sample/BoxKt.maybe(Ljava/lang/String;)Ljava/util/List;",
                    "INSN_${Opcode.DUP}",
                    "INVOKESTATIC $boxInternalName.box-impl(Ljava/util/List;)L$boxInternalName;",
                    "INSN_${Opcode.POP}",
                    "INSN_${Opcode.ACONST_NULL}",
                    "INSN_${Opcode.ARETURN}",
                )
        }
    }

    @Test
    fun `a bounded underlying type is read from the resolved host, not assumed to be Object`() {
        val bounded = Scala3DefDef(
            name = NES("bounded"),
            returnType = Scala3TypeRef.INT,
            params = [Scala3Param(NES("b"), boxOfString)],
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeParamIndices = [0],
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("bounded-jjFKhiU", "(Ljava/lang/CharSequence;)I", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(bounded), host))

        instructionsOf(bytes, "bounded", "(Lkettle/sample/Box;)I") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/lang/CharSequence;",
                "INVOKESTATIC kettle/sample/BoxKt.bounded-jjFKhiU(Ljava/lang/CharSequence;)I",
                "INSN_${Opcode.IRETURN}",
            )
    }

    @Test
    fun `a boxed receiver of an extension function is unboxed like a parameter`() {
        val shout = Scala3DefDef(
            name = NES("shout"),
            returnType = Scala3TypeRef.STRING,
            receiverParam = Scala3Param(NES("receiver"), boxOfString),
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeReceiver = true,
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("shout-fmjqIBg", "(Ljava/lang/Object;)Ljava/lang/String;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(shout), host))

        instructionsOf(bytes, "shout", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/lang/Object;",
                "INVOKESTATIC kettle/sample/BoxKt.shout-fmjqIBg(Ljava/lang/Object;)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `an unbridged type-parameter position resolves to a host that erased it to its bound`() {
        val least = Scala3DefDef(
            name = NES("least"),
            returnType = Scala3TypeRef.OBJECT,
            receiverParam = Scala3Param(NES("receiver"), boxOfString),
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeReceiver = true,
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("least-GZgkXh4", "(Ljava/util/List;)Ljava/lang/Comparable;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(least), host))

        instructionsOf(bytes, "least", "(Lkettle/sample/Box;)Ljava/lang/Object;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/util/List;",
                "INVOKESTATIC kettle/sample/BoxKt.least-GZgkXh4(Ljava/util/List;)Ljava/lang/Comparable;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `overloads over value classes with different underlying types resolve by the underlying type`() {
        fun gather(underlying: Scala3TypeRef) = Scala3DefDef(
            name = NES("gather"),
            returnType = Scala3TypeRef.STRING,
            receiverParam = Scala3Param(NES("receiver"), boxOfString),
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeReceiver = true,
            directBridgeUnderlying = mapOf(Scala3DefDef.BRIDGE_RECEIVER to underlying),
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("gather-aaaa", "(Ljava/util/List;)Ljava/lang/String;", isStatic = true),
            StubMethod("gather-bbbb", "(Ljava/util/Set;)Ljava/lang/String;", isStatic = true),
        )
        val set = Scala3TypeRef(NES("java.util"), NES("Set"))
        val list = Scala3TypeRef.LIST

        val viaSet = moduleBytes(applyFacade(facadeUnit(gather(set)), host))
        val viaList = moduleBytes(applyFacade(facadeUnit(gather(list)), host))

        instructionsOf(viaSet, "gather", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldContain
            "INVOKESTATIC kettle/sample/BoxKt.gather-bbbb(Ljava/util/Set;)Ljava/lang/String;"
        instructionsOf(viaList, "gather", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldContain
            "INVOKESTATIC kettle/sample/BoxKt.gather-aaaa(Ljava/util/List;)Ljava/lang/String;"
    }

    @Test
    fun `a renamed host keeps its JvmName instead of the Kotlin source name`() {
        val joined = Scala3DefDef(
            name = NES("joined"),
            returnType = Scala3TypeRef.STRING,
            receiverParam = Scala3Param(NES("receiver"), boxOfString),
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeReceiver = true,
            jvmMethodName = NES("joinedRenamed"),
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("joinedRenamed", "(Ljava/util/List;)Ljava/lang/String;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(joined), host))

        instructionsOf(bytes, "joined", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldContain
            "INVOKESTATIC kettle/sample/BoxKt.joinedRenamed(Ljava/util/List;)Ljava/lang/String;"
    }

    @Test
    fun `two same-prefix overloads over different box instantiations resolve to their own host`() {
        val describeTwo = Scala3DefDef(
            name = NES("describe"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(NES("b"), boxOfInt), Scala3Param(NES("n"), Scala3TypeRef.INT)],
            jvmOwnerInternalName = facadeInternalName,
            valueClassMangledHost = true,
            directBridgeParamIndices = [0],
        )
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("describe-fmjqIBg", "(Ljava/lang/Object;)Ljava/lang/String;", isStatic = true),
            StubMethod("describe-h61HYVY", "(Ljava/lang/Object;I)Ljava/lang/String;", isStatic = true),
        )
        val bytes = moduleBytes(applyFacade(facadeUnit(describe, describeTwo), host))

        instructionsOf(bytes, "describe", "(Lkettle/sample/Box;I)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/lang/Object;",
                "VAR_${Opcode.ILOAD} 2",
                "INVOKESTATIC kettle/sample/BoxKt.describe-h61HYVY(Ljava/lang/Object;I)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a host with no method of the right shape is skipped with a reason, never emitted`() {
        val host = stubHostBytes(
            facadeInternalName.toString(),
            StubMethod("describe-fmjqIBg", "(I)Ljava/lang/String;", isStatic = true),
        )
        val result = applyFacade(facadeUnit(describe), host)

        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.single() shouldContain "describe"
    }

    @Test
    fun `a class member resolves its mangled instance host and patches the box class bridge onto the root`() {
        val member = Scala3DefDef(
            name = NES("take"),
            returnType = Scala3TypeRef.STRING,
            params = [Scala3Param(NES("b"), boxOfString)],
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Holder"),
            jvmOwnerIsStatic = false,
            valueClassMangledHost = true,
            directBridgeParamIndices = [0],
        )
        val unit = Scala3ClassUnit(
            pkg,
            NES("Holder"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Holder"),
                classParent = Scala3TypeRef.OBJECT,
                methods = [member],
            ),
        )
        val spec = RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.DirectBoxBridgeRoot>()
            .single()
        val host = stubHostBytes(
            "kettle/sample/Holder",
            StubMethod("take-fmjqIBg", "(Ljava/lang/Object;)Ljava/lang/String;", isStatic = false, isFinal = true),
        )
        val result = DirectBoxBridgeRuntimeBacking.apply(spec, host)

        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "take", "(Lkettle/sample/Box;)Ljava/lang/String;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "VAR_${Opcode.ALOAD} 1",
                "INVOKEVIRTUAL $boxInternalName.unbox-impl()Ljava/lang/Object;",
                "INVOKEVIRTUAL kettle/sample/Holder.take-fmjqIBg(Ljava/lang/Object;)Ljava/lang/String;",
                "INSN_${Opcode.ARETURN}",
            )
    }

    @Test
    fun `a generic value class property getter boxes the mangled real getter`() {
        val prop = Scala3ValDef(
            name = NES("prop"),
            type = boxOfString,
            jvmOwnerInternalName = JvmInternalName("kettle/sample/Holder"),
            jvmOwnerIsStatic = false,
            directBridgeGetter = true,
        )
        val unit = Scala3ClassUnit(
            pkg,
            NES("Holder"),
            classDef = Scala3ClassDef(
                packageName = pkg,
                simpleName = NES("Holder"),
                classParent = Scala3TypeRef.OBJECT,
                values = [prop],
            ),
        )
        val spec = RuntimeBackingSpec
            .allFor(unit)
            .filterIsInstance<RuntimeBackingSpec.DirectBoxBridgeRoot>()
            .single()
        val host = stubHostBytes(
            "kettle/sample/Holder",
            StubMethod("getProp--5rKJa8", "()Ljava/lang/Object;", isStatic = false, isFinal = true),
        )
        val result = DirectBoxBridgeRuntimeBacking.apply(spec, host)

        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()
        instructionsOf(result.value.rootBytes, "prop", "()Lkettle/sample/Box;") shouldEqual
            listOf(
                "VAR_${Opcode.ALOAD} 0",
                "INVOKEVIRTUAL kettle/sample/Holder.getProp--5rKJa8()Ljava/lang/Object;",
                "INVOKESTATIC $boxInternalName.box-impl(Ljava/lang/Object;)L$boxInternalName;",
                "INSN_${Opcode.ARETURN}",
            )
    }
}
