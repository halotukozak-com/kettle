@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.emitter.classfile

import dev.kettle.mapper.KotlinToScala3Mapper
import dev.kettle.mapper.mapped
import dev.kettle.metadata.MetadataModuleExtractor
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KFunctionDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KObject
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.util.Name
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * 22-02 Task 2 (CPARITY-04, extension-operator alias -- the emitter-side composition, verified against real
 * compiled bytes). Drives [RuntimeBackingSpec.allFor]/[ModuleFacadeRuntimeBacking.apply] end to end from a
 * REAL [dev.kettle.model.intermediate.KModule] extracted the SAME way `kettle-consumer`'s
 * `DerivedJarAssembler` does ([MetadataModuleExtractor.extractFrom] over 22-01's real
 * `extContextFixtureJar`), then [KotlinToScala3Mapper] (unchanged, carrying Task 1's mapper relaxation) --
 * never a hand-built [Scala3DefDef] in isolation, so every descriptor/name shape here is the REAL one this
 * plan's production code actually sees.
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

    private fun entryBytes(jar: Path, name: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
        val entry = requireNotNull(zip.getEntry(name)) { "$name not found in $jar" }
        zip.getInputStream(entry).use { it.readBytes() }
    }

    /** The real, kotlinc-compiled `plus(Lkettle/extctx/Point;Lkettle/extctx/Point;)Lkettle/extctx/Point;` descriptor,
     *  read directly off the fixture's own `PointKt.class` bytes -- never hand-typed. */
    private fun realPlusDescriptor(): String {
        var found: String? = null
        ClassReader(entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (name == "plus") found = descriptor
                    return null
                }
            },
            ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
        )
        return requireNotNull(found) { "PointKt.class declares no 'plus' method" }
    }

    private fun mapPointPackageUnit(): dev.kettle.model.scala3.Scala3SourceUnit {
        val extracted = MetadataModuleExtractor.extractFrom(extContextFixtureJar, [kotlinStdlibJar])
        val mapped = extracted.module.mapped()
        return mapped.units.map { it.unit }.single { it.objectDef?.simpleName?.toString() == "Point\$package" }
    }

    /** Records the exact instruction stream a method visit produces, as printable strings. */
    private class Recorder : MethodVisitor(Opcodes.ASM9) {
        val insns = mutableListOf<String>()

        override fun visitVarInsn(opcode: Int, varIndex: Int) {
            insns += "${opcodeName(opcode)} $varIndex"
        }

        override fun visitInsn(opcode: Int) {
            insns += opcodeName(opcode)
        }

        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            name: String,
            descriptor: String,
            isInterface: Boolean,
        ) {
            insns += "${opcodeName(opcode)} $owner.$name$descriptor"
        }

        companion {
            private fun opcodeName(op: Int): String = when (op) {
                Opcodes.ALOAD -> "ALOAD"
                Opcodes.ARETURN -> "ARETURN"
                Opcodes.INVOKESTATIC -> "INVOKESTATIC"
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
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? = ifOrNull(name == methodName && descriptor == methodDescriptor) { recorder }
            },
            0,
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
            .allFor(
                mapPointPackageUnit(),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        assertTrue(
            spec.facade.operatorAliases.none { it.name == Name("\$plus") },
            "the extension-operator alias must NOT be built as an OperatorAlias -- ${spec.facade.operatorAliases}",
        )
        val forwarder = spec.facade.forwarders.single { it.name == Name("\$plus") }
        assertEquals(
            realDescriptor,
            forwarder.descriptor.toString(),
            "the alias forwarder's descriptor must match the REAL host method's, receiver included",
        )
        assertEquals("plus", forwarder.hostName.toString(), "the alias forwards to the REAL, unaliased Kotlin method name")
        assertEquals("kettle/extctx/PointKt", forwarder.hostInternalName.toString())
        assertTrue(forwarder.hostIsStatic)

        // The ordinary, ALREADY-PROVEN-WORKING dot-syntax forwarder for the SAME function is unaffected --
        // both forwarders target the identical real host method with the identical descriptor.
        val dotSyntax = spec.facade.forwarders.single { it.name == Name("plus") }
        assertEquals(realDescriptor, dotSyntax.descriptor.toString())
        assertEquals(forwarder.hostInternalName, dotSyntax.hostInternalName)
    }

    @Test
    fun `ModuleFacadeRuntimeBacking verifies and emits the alias forwarder against the REAL compiled host -- DESCRIPTOR SAFETY positive control`() {
        val pointKtBytes = entryBytes(extContextFixtureJar, "kettle/extctx/PointKt.class")
        val spec = RuntimeBackingSpec
            .allFor(
                mapPointPackageUnit(),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()

        val result = ModuleFacadeRuntimeBacking.apply(spec) { host ->
            ifOrNull(host == "kettle/extctx/PointKt") {
                pointKtBytes
            }
        }
        check(result is BackingResult.Backed) { "expected Backed, got $result" }
        assertTrue(
            result.value.skippedMembers.none { it.contains("\$plus") },
            "the alias forwarder must verify cleanly against the real host -- skips were: ${result.value.skippedMembers}",
        )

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
            .allFor(
                mapPointPackageUnit(),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        val realForwarder = realSpec.facade.forwarders.single { it.name == Name("\$plus") }

        // A fabricated Forwarder pointing at a descriptor that genuinely does not exist on the real host --
        // the exact negative control the DESCRIPTOR SAFETY RULE (OperatorAliasRuntimeBacking's own KDoc,
        // restated for every runtime-backing kind in this file set) requires.
        val bogus = realForwarder.copy(
            descriptor = Name("(Lkettle/extctx/Point;)Lkettle/extctx/Point;"),
            hostDescriptor = Name("(Lkettle/extctx/Point;)Lkettle/extctx/Point;"),
        )
        val bogusSpec = realSpec.copy(facade = realSpec.facade.copy(forwarders = [bogus]))

        val result = ModuleFacadeRuntimeBacking.apply(bogusSpec) { host ->
            ifOrNull(host == "kettle/extctx/PointKt") {
                pointKtBytes
            }
        }
        check(result is BackingResult.Backed) {
            "expected Backed (never aborts), got $result"
        }
        val reason = result.value.skippedMembers.singleOrNull { it.contains("\$plus") }
        assertNotNull(reason, "a mismatched descriptor must be SKIPPED, never emitted as bytecode that lies")
        assertTrue(reason!!.contains("declares under"), "reason was: $reason")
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
        val plus =
            KFunctionDecl(
                Name("plus"),
                plusInt,
                valueParameters = [KValueParam(Name("other"), plusInt)],
                isOperator = true,
            )
        val origin = KClassDecl(
            packageName = Name("kettle.sample"),
            simpleName = Name("Origin"),
            shape = KObject(),
            functions = [plus],
        )
        val file = KFileDecl(Name("kettle.sample"), Name("Origin.kt"), classes = [origin])
        val mapped = KModule([file]).mapped()
        val unit = mapped.units.single().unit

        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        assertTrue(
            spec.facade.forwarders.none { it.name == Name("\$plus") },
            "must NOT reach the new extension-only Forwarder path",
        )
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
            .allFor(
                mapPointPackageUnit(),
            ).filterIsInstance<RuntimeBackingSpec.ModuleFacade>()
            .single()
        assertTrue(
            spec.facade.forwarders.any { it.name == Name("doubled") },
            "doubled's own ordinary forwarder must still exist",
        )
        assertTrue(
            spec.facade.forwarders.none {
                it.name != Name("doubled") && it.hostName == Name("doubled")
            },
            "no alias sibling for doubled",
        )
        assertTrue(spec.facade.operatorAliases.none { it.realMethodName == Name("doubled") })
    }
}
