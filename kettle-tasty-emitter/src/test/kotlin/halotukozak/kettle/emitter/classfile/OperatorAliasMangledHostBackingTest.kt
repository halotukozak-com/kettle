@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.support.instructionsOf
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KPlainClass
import halotukozak.kettle.model.intermediate.KTypeParam
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.model.scala3.Scala3SourceUnit
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test

/**
 * The symbolic alias (`a + b`) of an operator whose real method has a name-mangled value-class host rides the spec
 * kind its primary already uses, with the symbolic name as the new method and the plain Kotlin name as the host
 * prefix. It never also becomes an operator-alias entry or an ordinary forwarder, which would target a descriptor
 * the real class does not declare.
 */
class OperatorAliasMangledHostBackingTest {
    private val pkg = NES("kettle.sample")
    private val tally = KTypeRef(
        pkg,
        NES("Tally"),
        isValueClass = true,
        typeArguments = [KTypeRef.STRING],
        valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
    )

    private fun plusDecl(jvmMethodName: String? = null) = KFunctionDecl(
        NES("plus"),
        tally,
        valueParameters = [KValueParam(NES("other"), tally)],
        extensionReceiver = KValueParam(NES("self"), tally),
        isOperator = true,
        jvmMethodName = jvmMethodName?.let(::NES),
        jvmOwnerInternalName = JvmInternalName("kettle/sample/TallyKt"),
    )

    private fun mapped(vararg classes: KClassDecl, topLevel: List<KFunctionDecl> = []): Scala3SourceUnit =
        KModule([KFileDecl(pkg, NES("Tally.kt"), classes = classes.toList(), topLevelFunctions = topLevel)])
            .mapped()
            .units
            .single()
            .unit

    private fun stubHostBytes(internalName: String, vararg methods: Triple<String, String, Boolean>): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.SUPER,
                JvmInternalName(internalName),
                superName = JvmInternalName("java/lang/Object"),
            )
            for ([name, descriptor, isStatic] in methods) {
                val access = AccessFlag.PUBLIC or (if (isStatic) AccessFlag.STATIC else AccessFlag(0))
                with(visitMethod(access, NES(name), Descriptor(descriptor)).shouldNotBeNull()) {
                    visitCode()
                    visitInsn(Opcode.ACONST_NULL)
                    visitInsn(Opcode.ARETURN)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
            visitEnd()
            toByteArray()
        }

    private fun facadeOf(unit: Scala3SourceUnit): RuntimeBackingSpec.ModuleFacade =
        RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()

    @Test
    fun `an extension alias becomes one direct box bridge named like the alias and hosted by the plain name`() {
        val facade = facadeOf(mapped(topLevel = [plusDecl()]))

        facade.facade.directBoxBridges.map { it.name.toString() } shouldEqual listOf("plus", "\$plus")
        val alias = facade.facade.directBoxBridges.single { it.name == NES("\$plus") }
        alias.hostName shouldEqual NES("plus")
        alias.paramBridgedIndices shouldEqual setOf(0, 1)
        alias.returnBridged shouldEqual true
        facade.facade.operatorAliases.shouldBeEmpty()
        facade.facade.forwarders.shouldBeEmpty()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(facade)) shouldEqual facade
    }

    @Test
    fun `an extension alias keeps the full mangled name a jar front end reports`() {
        val facade = facadeOf(mapped(topLevel = [plusDecl(jvmMethodName = "plus-4ecDKKo")]))

        facade.facade.directBoxBridges
            .single { it.name == NES("\$plus") }
            .hostName shouldEqual NES("plus-4ecDKKo")
    }

    @Test
    fun `an extension alias unboxes both operands and boxes the result like its primary`() {
        val facade = facadeOf(mapped(topLevel = [plusDecl()]))
        val host = stubHostBytes(
            "kettle/sample/TallyKt",
            Triple("plus-4ecDKKo", "(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;", true),
        )
        val result = ModuleFacadeRuntimeBacking.apply(facade) { name ->
            if (name == JvmInternalName("kettle/sample/TallyKt")) host else null
        }

        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()
        val instructions = instructionsOf(
            result.value.moduleBytes,
            "\$plus",
            "(Lkettle/sample/Tally;Lkettle/sample/Tally;)Lkettle/sample/Tally;",
        )
        instructions shouldContain
            "INVOKESTATIC kettle/sample/TallyKt.plus-4ecDKKo(Ljava/lang/Object;Ljava/lang/Object;)Ljava/lang/Object;"
        instructions.count { it.startsWith("INVOKEVIRTUAL kettle/sample/Tally.unbox-impl") } shouldEqual 2
    }

    @Test
    fun `a class member alias is one root direct box bridge and never an operator alias entry`() {
        val ledgerRef = KTypeRef(pkg, NES("Ledger"))
        val ledger = KClassDecl(
            packageName = pkg,
            simpleName = NES("Ledger"),
            shape = KPlainClass(),
            functions = [
                KFunctionDecl(
                    NES("plus"),
                    ledgerRef,
                    valueParameters = [KValueParam(NES("t"), tally)],
                    isOperator = true,
                ),
            ],
        )
        val specs = RuntimeBackingSpec.allFor(mapped(ledger))

        specs.filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().shouldBeEmpty()
        val bridges = specs.filterIsInstance<RuntimeBackingSpec.DirectBoxBridgeRoot>().single().directBoxBridges
        bridges.map { it.name.toString() } shouldEqual listOf("plus", "\$plus")
        val alias = bridges.single { it.name == NES("\$plus") }
        alias.hostName shouldEqual NES("plus")
        alias.paramBridgedIndices shouldEqual setOf(0)
        alias.receiverSource shouldEqual DefaultReceiverSource.ALOAD_THIS
    }

    @Test
    fun `a value class member alias is one member bridge named like the alias and hosted by the plain name`() {
        val spanRef = KTypeRef(
            pkg,
            NES("Span"),
            isValueClass = true,
            typeArguments = [KTypeRef.STRING],
            valueClassUnderlying = KTypeRef.typeParameter(NES("T")),
        )
        val span = KClassDecl(
            packageName = pkg,
            simpleName = NES("Span"),
            shape = KPlainClass(isValueClass = true),
            typeParameters = [KTypeParam(NES("T"))],
            primaryConstructorParams = [KValueParam(NES("raw"), KTypeRef.typeParameter(NES("T")))],
            functions = [
                KFunctionDecl(
                    NES("plus"),
                    spanRef,
                    valueParameters = [KValueParam(NES("other"), spanRef)],
                    isOperator = true,
                    hasDispatchableTwin = false,
                ),
            ],
        )
        val specs = RuntimeBackingSpec.allFor(mapped(span))

        specs.filterIsInstance<RuntimeBackingSpec.OperatorAliasRoot>().shouldBeEmpty()
        val bridges = specs
            .filterIsInstance<RuntimeBackingSpec.ValueClassMemberBridgeRoot>()
            .single()
            .valueClassMemberBridges
        bridges.map { it.name.toString() } shouldEqual listOf("plus", "\$plus")
        val alias = bridges.single { it.name == NES("\$plus") }
        alias.hostName shouldEqual NES("plus")
        alias.paramBridgedIndices shouldEqual setOf(0)
        alias.returnBridged shouldEqual true
        alias.descriptor shouldEqual bridges.single { it.name == NES("plus") }.descriptor
    }
}
