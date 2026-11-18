@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.emitter.testing.shouldHaveForwarderNamed
import halotukozak.kettle.emitter.testing.shouldNotHaveForwarderNamed
import halotukozak.kettle.mapper.KotlinToScala3Mapper
import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KFileDecl
import halotukozak.kettle.model.intermediate.KFunctionDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.model.intermediate.KObject
import halotukozak.kettle.model.intermediate.KTypeRef
import halotukozak.kettle.model.intermediate.KValueParam
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * The extension-operator alias emitter-side composition, verified against real compiled bytes. Drives
 * [RuntimeBackingSpec.allFor]/[ModuleFacadeRuntimeBacking.apply] end to end from a
 * REAL [halotukozak.kettle.model.intermediate.KModule] extracted the SAME way `kettle-consumer`'s
 * `DerivedJarAssembler` does ([MetadataModuleExtractor.extractFrom] over the real
 * `extContextFixtureJar`), then [KotlinToScala3Mapper] (unchanged, carrying the mapper's extension-operator
 * relaxation) -- never a hand-built [Scala3DefDef] in isolation, so every descriptor/name shape here is the
 * REAL one production code actually sees.
 *
 * FIX DESIGN (b), confirmed by this test: the extension-operator alias for `plus` is a real host, STATIC
 * `PointKt.plus(Point,Point)Point` reached by an ordinary [RuntimeBackingSpec.Forwarder] (`hostIsStatic = * true`, `hostName = "plus"`, `name = "$plus"`) -- structurally identical to the ALREADY-PROVEN-WORKING
 * dot-syntax `Forwarder` this SAME function also gets (22-01's own rung-3 evidence:
 * `Point(1,1).plus(Point(2,2)).x == 3`) -- landing in `spec.facade.forwarders`, NEVER `spec.facade.operatorAliases`. Zero
 * new [DefaultReceiverSource] variant; [OperatorAliasRuntimeBacking]/[ModuleFacadeRuntimeBacking] carry no
 * production changes for this plan.
 */
class OperatorAliasRuntimeBackingSpecTest {
    private val extContextFixtureJar: Path = Path.of(
        withClue("kettle.extContextFixture.jar is not set") {
            System.getProperty("kettle.extContextFixture.jar").shouldNotBeNull()
        },
    )
    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private fun entryBytes(jar: Path, name: String): ByteArray =
        withClue("$name not found in $jar") { ZipFile(jar.toFile()).getBytes(name).shouldNotBeNull() }

    /** The real, kotlinc-compiled `plus(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;` descriptor,
     *  read directly off the fixture's own `PointKt.class` bytes -- never hand-typed. */
    private fun realPlusDescriptor(): String {
        var found: String? = null
        ClassReader(entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() == "plus") found = descriptor.toString()
                    return null
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        return withClue("PointKt.class declares no 'plus' method") { found.shouldNotBeNull() }
    }

    private fun mapPointPackageUnit(): halotukozak.kettle.model.scala3.Scala3SourceUnit {
        val extracted = MetadataModuleExtractor.extractFrom(extContextFixtureJar, [kotlinStdlibJar])
        val mapped = extracted.module.mapped()
        return mapped.units.map { it.unit }.single { it.objectDef?.simpleName?.toString() == "Point\$package" }
    }

    /** Records the exact instruction stream a method visit produces, as printable strings. */
    private class Recorder : MethodVisitor(APIVersion.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitVarInsn(opcode: Opcode, varIndex: Int) {
            insns += "${opcodeName(opcode)} $varIndex"
        }

        override fun visitInsn(opcode: Opcode) {
            insns += opcodeName(opcode)
        }

        override fun visitMethodInsn(
            opcode: Opcode,
            owner: JvmInternalName,
            name: NonEmptyString,
            descriptor: Descriptor,
            isInterface: Boolean,
        ) {
            insns += "${opcodeName(opcode)} $owner.$name$descriptor"
        }

        companion {
            private fun opcodeName(op: Opcode): String = when (op) {
                Opcode.ALOAD -> "ALOAD"
                Opcode.ARETURN -> "ARETURN"
                Opcode.INVOKESTATIC -> "INVOKESTATIC"
                else -> "OP_$op"
            }
        }
    }

    private fun instructionsOf(
        classBytes: ByteArray,
        methodName: String,
        methodDescriptor: String,
    ): List<String> {
        val recorder = Recorder()
        ClassReader(classBytes).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: Descriptor,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? =
                    ifOrNull(name.toString() == methodName && descriptor.toString() == methodDescriptor) { recorder }
            },
        )
        return recorder.insns
    }

    @Test
    fun `allFor produces a Forwarder -- not an OperatorAlias -- for the extension operator, with the real receiver-inclusive descriptor`() {
        val realDescriptor = realPlusDescriptor()
        withClue("sanity: the real host method takes the receiver as an ordinary leading static parameter") {
            realDescriptor shouldEqual "(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;"
        }

        val spec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        spec.facade.operatorAliases
            .filter { it.name == NES("\$plus") }
            .shouldBeEmpty()
        val forwarder = spec.facade.forwarders.single { it.name == NES("\$plus") }
        forwarder.descriptor.toString() shouldEqual realDescriptor
        forwarder.hostName.toString() shouldEqual "plus"
        forwarder.hostInternalName.toString() shouldEqual "kettle/extctx/PointKt"
        forwarder.hostIsStatic.shouldBeTrue()

        // The ordinary, ALREADY-PROVEN-WORKING dot-syntax forwarder for the SAME function is unaffected --
        // both forwarders target the identical real host method with the identical descriptor.
        val dotSyntax = spec.facade.forwarders.single { it.name == NES("plus") }
        dotSyntax.descriptor.toString() shouldEqual realDescriptor
        dotSyntax.hostInternalName shouldEqual forwarder.hostInternalName
    }

    @Test
    fun `ModuleFacadeRuntimeBacking verifies and emits the alias forwarder against the REAL compiled host -- DESCRIPTOR SAFETY positive control`() {
        val pointKtBytes = entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")
        val spec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == JvmInternalName("kettle/extctx/PointKt")) {
                pointKtBytes
            }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers
            .filter { it.contains("\$plus") }
            .shouldBeEmpty()

        // Bytecode-level proof (not just "it didn't throw"): ALOAD 1 (receiver); ALOAD 2 (other);
        // INVOKESTATIC PointKt.plus(...); ARETURN -- byte-for-byte the SAME shape the pre-existing,
        // proven-working dot-syntax "plus" forwarder on this SAME class already uses.
        val realDescriptor = realPlusDescriptor()
        val aliasInsns = instructionsOf(result.value.moduleBytes, "\$plus", realDescriptor)
        val dotSyntaxInsns = instructionsOf(result.value.moduleBytes, "plus", realDescriptor)
        aliasInsns shouldEqual
            listOf("ALOAD 1", "ALOAD 2", "INVOKESTATIC kettle/extctx/PointKt.plus$realDescriptor", "ARETURN")
        aliasInsns shouldEqual dotSyntaxInsns
    }

    @Test
    fun `ModuleFacadeRuntimeBacking skips a deliberately mismatched alias descriptor -- DESCRIPTOR SAFETY negative control`() {
        val pointKtBytes = entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")
        val realSpec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val realForwarder = realSpec.facade.forwarders.single { it.name == NES("\$plus") }

        // A fabricated Forwarder pointing at a descriptor that genuinely does not exist on the real host --
        // the exact negative control the DESCRIPTOR SAFETY RULE (OperatorAliasRuntimeBacking's own KDoc,
        // restated for every runtime-backing kind in this file set) requires.
        val bogus = realForwarder.copy(
            descriptor = Descriptor("(Lkettle/extctx/Point;)Lkettle/extctx/Point;"),
            hostDescriptor = Descriptor("(Lkettle/extctx/Point;)Lkettle/extctx/Point;"),
        )
        val bogusSpec = realSpec.copy(facade = realSpec.facade.copy(forwarders = [bogus]))

        val result = ModuleFacadeRuntimeBacking.apply(bogusSpec) { host ->
            ifOrNull(host == JvmInternalName("kettle/extctx/PointKt")) {
                pointKtBytes
            }
        }
        val backed = withClue("a mismatched descriptor never aborts the pass") {
            result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        }
        val reason = withClue("a mismatched descriptor must be SKIPPED, never emitted as bytecode that lies") {
            backed.value.skippedMembers
                .singleOrNull { it.contains("\$plus") }
                .shouldNotBeNull()
        }
        reason shouldContain "declares under"
    }

    @Test
    fun `a companion-object operator member (receiverless, NOT an extension) still builds an OperatorAlias exactly as before -- zero regression`() {
        // Hand-built, mirroring OperatorAliasMappingTest's own "get and invoke each alias to apply" fixture --
        // a receiverless (non-extension) operator member function, the ONLY shape `facadeForwarders`'s own
        // change adds a new `def.receiverParam != null` EXCLUSION for. This fixture takes
        // that exclusion's OTHER branch (false), so `buildOperatorAlias` must still be reached exactly as it
        // was before this fix -- confirmed by asserting the resulting OperatorAlias's own shape, not by
        // re-deriving it from a git-stash byte diff.
        val plusInt = KTypeRef.INT
        val plus = KFunctionDecl(
            NES("plus"),
            plusInt,
            valueParameters = [KValueParam(NES("other"), plusInt)],
            isOperator = true,
        )
        val origin = KClassDecl(
            packageName = NES("kettle.sample"),
            simpleName = NES("Origin"),
            shape = KObject(),
            functions = [plus],
        )
        val file = KFileDecl(NES("kettle.sample"), NES("Origin.kt"), classes = [origin])
        val mapped = KModule([file]).mapped()
        val unit = mapped.units.single().unit

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        spec.facade.forwarders shouldNotHaveForwarderNamed NES("\$plus")
        val alias = spec.facade.operatorAliases.single()
        alias.name.toString() shouldEqual "\$plus"
        alias.realMethodName.toString() shouldEqual "plus"
        alias.receiverSource shouldEqual DefaultReceiverSource.GETSTATIC_INSTANCE
        withClue("receiverless: descriptor is params-only, exactly as before this plan") {
            alias.descriptor.toString() shouldEqual "(I)I"
        }
    }

    @Test
    fun `the plain, non-operator extension function doubled needs no operator-alias entry at all -- scope discipline`() {
        val spec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        spec.facade.forwarders shouldHaveForwarderNamed NES("doubled")
        spec.facade.forwarders
            .filter { it.name != NES("doubled") && it.hostName == NES("doubled") }
            .shouldBeEmpty()
        spec.facade.operatorAliases
            .filter { it.realMethodName == NES("doubled") }
            .shouldBeEmpty()
    }
}
