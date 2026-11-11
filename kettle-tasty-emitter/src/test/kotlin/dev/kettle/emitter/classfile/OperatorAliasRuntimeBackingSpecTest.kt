@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import dev.kettle.emitter.asm.APIVersion
import dev.kettle.emitter.asm.AccessFlag
import dev.kettle.emitter.asm.ClassReader
import dev.kettle.emitter.asm.ClassVisitor
import dev.kettle.emitter.asm.MethodVisitor
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import dev.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import dev.kettle.mapper.KotlinToScala3Mapper
import dev.kettle.mapper.mapped
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.util.NES
import dev.kettle.util.NonEmptyString
import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * The extension-operator alias emitter-side composition, verified against real compiled bytes. Drives
 * [RuntimeBackingSpec.allFor]/[ModuleFacadeRuntimeBacking.apply] end to end from a
 * REAL [dev.kettle.model.intermediate.KModule] extracted the SAME way `kettle-consumer`'s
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
        System.getProperty("kettle.extContextFixture.jar") ?: error("kettle.extContextFixture.jar is not set"),
    )
    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    private fun entryBytes(jar: Path, name: String): ByteArray =
        requireNotNull(ZipFile(jar.toFile()).getBytes(name)) { "$name not found in $jar" }

    /** The real, kotlinc-compiled `plus(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;` descriptor,
     *  read directly off the fixture's own `PointKt.class` bytes -- never hand-typed. */
    private fun realPlusDescriptor(): String {
        var found: String? = null
        ClassReader(entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitMethod(
                    access: AccessFlag,
                    name: NonEmptyString,
                    descriptor: NonEmptyString,
                    signature: String?,
                    exceptions: List<NonEmptyString>,
                ): MethodVisitor? {
                    if (name.toString() == "plus") found = descriptor.toString()
                    return null
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        return requireNotNull(found) { "PointKt.class declares no 'plus' method" }
    }

    private fun mapPointPackageUnit(): dev.kettle.model.scala3.Scala3SourceUnit {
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
            owner: NonEmptyString,
            name: NonEmptyString,
            descriptor: NonEmptyString,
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
                    descriptor: NonEmptyString,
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
        assertEquals(
            "(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;",
            realDescriptor,
            "sanity: the real host method takes the receiver as an ordinary leading static parameter",
        )

        val spec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        withClue(
            "the extension-operator alias must NOT be built as an OperatorAlias -- ${spec.facade.operatorAliases}",
        ) {
            spec.facade.operatorAliases.filter { it.name == NES("\$plus") }.shouldBeEmpty()
        }
        val forwarder = spec.facade.forwarders.single { it.name == NES("\$plus") }
        assertEquals(
            realDescriptor,
            forwarder.descriptor.toString(),
            "the alias forwarder's descriptor must match the REAL host method's, receiver included",
        )
        assertEquals(
            "plus",
            forwarder.hostName.toString(),
            "the alias forwards to the REAL, unaliased Kotlin method name",
        )
        assertEquals("kettle/extctx/PointKt", forwarder.hostInternalName.toString())
        forwarder.hostIsStatic.shouldBeTrue()

        // The ordinary, ALREADY-PROVEN-WORKING dot-syntax forwarder for the SAME function is unaffected --
        // both forwarders target the identical real host method with the identical descriptor.
        val dotSyntax = spec.facade.forwarders.single { it.name == NES("plus") }
        assertEquals(realDescriptor, dotSyntax.descriptor.toString())
        assertEquals(forwarder.hostInternalName, dotSyntax.hostInternalName)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking verifies and emits the alias forwarder against the REAL compiled host -- DESCRIPTOR SAFETY positive control`() {
        val pointKtBytes = entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")
        val spec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == NES("kettle/extctx/PointKt")) {
                pointKtBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        withClue(
            "the alias forwarder must verify cleanly against the real host -- skips were: ${result.value.skippedMembers}",
        ) {
            result.value.skippedMembers.filter { it.contains("\$plus") }.shouldBeEmpty()
        }

        // Bytecode-level proof (not just "it didn't throw"): ALOAD 1 (receiver); ALOAD 2 (other);
        // INVOKESTATIC PointKt.plus(...); ARETURN -- byte-for-byte the SAME shape the pre-existing,
        // proven-working dot-syntax "plus" forwarder on this SAME class already uses.
        val realDescriptor = realPlusDescriptor()
        val aliasInsns = instructionsOf(result.value.moduleBytes, "\$plus", realDescriptor)
        val dotSyntaxInsns = instructionsOf(result.value.moduleBytes, "plus", realDescriptor)
        assertEquals(
            listOf("ALOAD 1", "ALOAD 2", "INVOKESTATIC kettle/extctx/PointKt.plus$realDescriptor", "ARETURN"),
            aliasInsns,
        )
        assertEquals(
            dotSyntaxInsns,
            aliasInsns,
            "the alias and the dot-syntax forwarder must emit BYTE-IDENTICAL bodies",
        )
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
            descriptor = NES("(Lkettle/extctx/Point;)Lkettle/extctx/Point;"),
            hostDescriptor = NES("(Lkettle/extctx/Point;)Lkettle/extctx/Point;"),
        )
        val bogusSpec = realSpec.copy(facade = realSpec.facade.copy(forwarders = [bogus]))

        val result = ModuleFacadeRuntimeBacking.apply(bogusSpec) { host ->
            ifOrNull(host == NES("kettle/extctx/PointKt")) {
                pointKtBytes
            }
        }
        check(result is BackingResult.Backed) {
            "expected Backed (never aborts), got $result"
        }
        val reason = result.value.skippedMembers.singleOrNull { it.contains("\$plus") }
        assertNotNull(reason, "a mismatched descriptor must be SKIPPED, never emitted as bytecode that lies")
        reason.shouldNotBeNull() shouldContain "declares under"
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
        withClue(
            "must NOT reach the new extension-only Forwarder path",
        ) {
            spec.facade.forwarders.filter { it.name == NES("\$plus") }.shouldBeEmpty()
        }
        val alias = spec.facade.operatorAliases.single()
        assertEquals("\$plus", alias.name.toString())
        assertEquals("plus", alias.realMethodName.toString())
        assertEquals(DefaultReceiverSource.GETSTATIC_INSTANCE, alias.receiverSource)
        assertEquals(
            "(I)I",
            alias.descriptor.toString(),
            "receiverless: descriptor is params-only, exactly as before this plan",
        )
    }

    @Test
    fun `the plain, non-operator extension function doubled needs no operator-alias entry at all -- scope discipline`() {
        val spec = RuntimeBackingSpec
            .allFor(mapPointPackageUnit())
            .filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        withClue(
            "doubled's own ordinary forwarder must still exist",
        ) {
            spec.facade.forwarders.shouldExist { it.name == NES("doubled") }
        }
        withClue(
            "no alias sibling for doubled",
        ) {
            spec.facade.forwarders.filter { it.name != NES("doubled") && it.hostName == NES("doubled") }.shouldBeEmpty()
        }
        spec.facade.operatorAliases.filter { it.realMethodName == NES("doubled") }.shouldBeEmpty()
    }
}
