@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.ModuleFacadeRuntimeBacking
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.emitter.support.platformClassLoaderOf
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3ObjectUnit
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes

/**
 * Proves a top-level function whose receiver, parameter or return names a Kotlin object gets a facade forwarder over
 * the object's module class (`Registry$`): it passes `Registry.INSTANCE` to the host and returns `Registry$.MODULE$`
 * for an object return, on a real JVM. The host is a hand-assembled `RegistryKt` with static members.
 */
class ObjectTypeFacadeForwarderTest {
    private val registry = JvmInternalName("kettle/sample/Registry")
    private val registryModule = JvmInternalName("kettle/sample/Registry\$")
    private val hostKt = JvmInternalName("kettle/sample/RegistryKt")
    private val facade = JvmInternalName("kettle/sample/Registry\$package")
    private val facadeModule = JvmInternalName("kettle/sample/Registry\$package\$")

    private val hostRegistry = "Lkettle/sample/Registry;"
    private val moduleRegistry = "Lkettle/sample/Registry\$;"

    private fun ClassWriter.newSingleton(
        owner: String,
        fieldName: String,
        withField: Boolean = true
    ) {
        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        if (!withField) return
        val descriptor = "L$owner;"
        visitField(Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC or Opcodes.ACC_FINAL, fieldName, descriptor, null, null)
        with(visitMethod(Opcodes.ACC_STATIC, "<clinit>", "()V", null, null)) {
            visitCode()
            visitTypeInsn(Opcodes.NEW, owner)
            visitInsn(Opcodes.DUP)
            visitMethodInsn(Opcodes.INVOKESPECIAL, owner, "<init>", "()V", false)
            visitFieldInsn(Opcodes.PUTSTATIC, owner, fieldName, descriptor)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    private fun registryBytes(withInstance: Boolean = true): ByteArray = with(
        ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS),
    ) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            registry.toString(),
            null,
            "java/lang/Object",
            null,
        )
        newSingleton(registry.toString(), "INSTANCE", withInstance)
        with(visitMethod(Opcodes.ACC_PUBLIC, "label", "()Ljava/lang/String;", null, null)) {
            visitCode()
            visitLdcInsn("registry")
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    private fun registryModuleBytes(): ByteArray = with(
        ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS),
    ) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            registryModule.toString(),
            null,
            "java/lang/Object",
            null,
        )
        newSingleton(registryModule.toString(), "MODULE\$")
        visitEnd()
        toByteArray()
    }

    /**
     * `kettle/sample/RegistryKt`: `describe(Registry, String, int)` returns `s + n + r.label()` (an extension
     * receiver with an `Int` and a `String` next to it), `registry()` returns `Registry.INSTANCE`, and
     * `listOf(Registry, Object, Object)` returns `java.util.Arrays.asList(first, second)`.
     */
    private fun hostKtBytes(): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(
            Opcodes.V1_8,
            Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER,
            hostKt.toString(),
            null,
            "java/lang/Object",
            null,
        )
        val staticPublic = Opcodes.ACC_PUBLIC or Opcodes.ACC_STATIC
        with(
            visitMethod(staticPublic, "describe", "(${hostRegistry}Ljava/lang/String;I)Ljava/lang/String;", null, null),
        ) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 1)
            visitVarInsn(Opcodes.ILOAD, 2)
            visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/String", "valueOf", "(I)Ljava/lang/String;", false)
            visitMethodInsn(
                Opcodes.INVOKEVIRTUAL,
                "java/lang/String",
                "concat",
                "(Ljava/lang/String;)Ljava/lang/String;",
                false,
            )
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, registry.toString(), "label", "()Ljava/lang/String;", false)
            visitMethodInsn(
                Opcodes.INVOKEVIRTUAL,
                "java/lang/String",
                "concat",
                "(Ljava/lang/String;)Ljava/lang/String;",
                false,
            )
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(staticPublic, "registry", "()$hostRegistry", null, null)) {
            visitCode()
            visitFieldInsn(Opcodes.GETSTATIC, registry.toString(), "INSTANCE", hostRegistry)
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(
            visitMethod(
                staticPublic,
                "listOf",
                "(${hostRegistry}Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;",
                null,
                null,
            ),
        ) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, registry.toString(), "label", "()Ljava/lang/String;", false)
            visitInsn(Opcodes.POP)
            visitInsn(Opcodes.ICONST_2)
            visitTypeInsn(Opcodes.ANEWARRAY, "java/lang/Object")
            visitInsn(Opcodes.DUP)
            visitInsn(Opcodes.ICONST_0)
            visitVarInsn(Opcodes.ALOAD, 1)
            visitInsn(Opcodes.AASTORE)
            visitInsn(Opcodes.DUP)
            visitInsn(Opcodes.ICONST_1)
            visitVarInsn(Opcodes.ALOAD, 2)
            visitInsn(Opcodes.AASTORE)
            visitMethodInsn(
                Opcodes.INVOKESTATIC,
                "java/util/Arrays",
                "asList",
                "([Ljava/lang/Object;)Ljava/util/List;",
                false,
            )
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        visitEnd()
        toByteArray()
    }

    private val describe = RuntimeBackingSpec.Forwarder(
        name = NES("describe"),
        descriptor = Descriptor("(${moduleRegistry}Ljava/lang/String;I)Ljava/lang/String;"),
        hostDescriptor = Descriptor("(${hostRegistry}Ljava/lang/String;I)Ljava/lang/String;"),
        hostInternalName = hostKt,
        hostIsStatic = true,
    )
    private val registryFn = RuntimeBackingSpec.Forwarder(
        name = NES("registry"),
        descriptor = Descriptor("()$moduleRegistry"),
        hostDescriptor = Descriptor("()$hostRegistry"),
        hostInternalName = hostKt,
        hostIsStatic = true,
    )
    private val listOfFn = RuntimeBackingSpec.Forwarder(
        name = NES("listOf"),
        descriptor = Descriptor("(${moduleRegistry}Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;"),
        hostDescriptor = Descriptor("(${hostRegistry}Ljava/lang/Object;Ljava/lang/Object;)Ljava/util/List;"),
        hostInternalName = hostKt,
        hostIsStatic = true,
    )

    private fun specOf(vararg forwarders: RuntimeBackingSpec.Forwarder) = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = facade,
        moduleInternalName = facadeModule,
        simpleName = NES("Registry\$package"),
        facade = RuntimeBackingSpec.FacadeForwarders(forwarders = forwarders.toList(), defaultForwarders = []),
    )

    private fun hostLookup(withInstance: Boolean = true): (JvmInternalName) -> ByteArray? = { name ->
        when (name) {
            hostKt -> hostKtBytes()
            registry -> registryBytes(withInstance)
            else -> null
        }
    }

    @Test
    fun `facade forwarders over the module class pass INSTANCE and return MODULE`() {
        val result = ModuleFacadeRuntimeBacking.apply(specOf(describe, registryFn), hostClassBytes = hostLookup())
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val loader = platformClassLoaderOf(
            registry.toString() to registryBytes(),
            registryModule.toString() to registryModuleBytes(),
            hostKt.toString() to hostKtBytes(),
            facadeModule.toString() to result.value.moduleBytes,
        )
        val facadeClass = loader.loadClass("kettle.sample.Registry\$package\$")
        val moduleClass = loader.loadClass("kettle.sample.Registry\$")
        val module = moduleClass.getField("MODULE\$").get(null)
        val facadeInstance = facadeClass.getField("MODULE\$").get(null)

        // extension receiver, with a String and an Int next to it
        facadeClass
            .getMethod("describe", moduleClass, String::class.java, Int::class.javaPrimitiveType)
            .invoke(facadeInstance, module, "!", 4) shouldEqual "!4registry"
        // object return: the module singleton
        val returned = facadeClass
            .getMethod("registry")
            .also { it.returnType shouldEqual moduleClass }
            .invoke(facadeInstance)
        returned shouldBeSameInstanceAs module
        // the descriptors that name the host class are replaced, not kept
        facadeClass.methods.filter { it.name == "describe" } shouldHaveSize 1
    }

    @Test
    fun `a facade object receiver with a generic extension forwards the erased type parameters`() {
        val spec = specOf(listOfFn)
        val result = ModuleFacadeRuntimeBacking.apply(spec, hostClassBytes = hostLookup())
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers.shouldBeEmpty()

        val loader = platformClassLoaderOf(
            registry.toString() to registryBytes(),
            registryModule.toString() to registryModuleBytes(),
            hostKt.toString() to hostKtBytes(),
            facadeModule.toString() to result.value.moduleBytes,
        )
        val facadeClass = loader.loadClass("kettle.sample.Registry\$package\$")
        val moduleClass = loader.loadClass("kettle.sample.Registry\$")
        facadeClass
            .getMethod("listOf", moduleClass, Any::class.java, Any::class.java)
            .invoke(
                facadeClass.getField("MODULE\$").get(null),
                moduleClass.getField("MODULE\$").get(null),
                1,
                2,
            ) shouldEqual listOf(1, 2)
    }

    @Test
    fun `an object whose class has no INSTANCE field is skipped without an exception`() {
        val result = ModuleFacadeRuntimeBacking
            .apply(specOf(describe), hostClassBytes = hostLookup(withInstance = false))
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1
        result.value.skippedMembers.single() shouldContain "INSTANCE"
    }

    @Test
    fun `an object class that cannot be read is skipped without an exception`() {
        val result = ModuleFacadeRuntimeBacking.apply(specOf(registryFn)) { name ->
            ifOrNull(name == hostKt) { hostKtBytes() }
        }
        result.shouldBeInstanceOf<BackingResult.Backed<ModuleFacadeRuntimeBacking.Applied>>()
        result.value.skippedMembers shouldHaveSize 1
    }

    @Test
    fun `the spec builder gives the facade forwarder the module class descriptor and keeps the host one`() {
        val pkg = NES("kettle.sample")
        val objectType = Scala3TypeRef.ModuleSingleton(Scala3TypeRef(pkg, NES("Registry")))
        val unit = Scala3ObjectUnit(
            pkg,
            NES("Registry\$package"),
            objectDef = Scala3ObjectDef(
                packageName = pkg,
                simpleName = NES("Registry\$package"),
                isSynthetic = true,
                jvmFacadeInternalName = hostKt,
                methods = [
                    Scala3DefDef(
                        name = NES("describe"),
                        returnType = Scala3TypeRef.STRING,
                        receiverParam = Scala3Param(NES("self"), objectType),
                        params = [
                            Scala3Param(NES("s"), Scala3TypeRef.STRING),
                            Scala3Param(NES("n"), Scala3TypeRef.INT),
                        ],
                        jvmOwnerInternalName = hostKt,
                    ),
                    Scala3DefDef(
                        name = NES("registry"),
                        returnType = objectType,
                        jvmOwnerInternalName = hostKt,
                    ),
                ],
            ),
        )
        val spec = RuntimeBackingSpec.allFor(unit).filterIsInstance<RuntimeBackingSpec.ModuleFacade>().single()
        val forwarders = spec.facade.forwarders.associateBy { it.name }

        forwarders.getValue(NES("describe")).descriptor shouldEqual describe.descriptor
        forwarders.getValue(NES("describe")).hostDescriptor shouldEqual describe.hostDescriptor
        forwarders.getValue(NES("registry")).descriptor shouldEqual registryFn.descriptor
        forwarders.getValue(NES("registry")).hostDescriptor shouldEqual registryFn.hostDescriptor
    }
}
