@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.ObjectTypeOverloadRuntimeBacking
import halotukozak.kettle.emitter.classfile.RootBytesWithSkips
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.allFor
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.support.platformClassLoaderOf
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ClassUnit
import halotukozak.kettle.model.scala3.Scala3DefDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3Trait
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import io.kotest.matchers.types.shouldBeSameInstanceAs
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes

/**
 * Proves [ObjectTypeOverloadRuntimeBacking] adds, next to a host member whose signature names a Kotlin object's own
 * class (`Registry`), an overload naming the object's module class (`Registry$`) that passes `Registry.INSTANCE` to
 * the host and returns `Registry$.MODULE$` for an object return, on a real JVM through an in-memory class loader.
 * Every host class is a hand-assembled ASM stub, and every case keeps an `Int` or a `String` next to the object so
 * a permuted descriptor cannot pass.
 */
class ObjectTypeOverloadRuntimeBackingTest {
    private val registry = JvmInternalName("kettle/sample/Registry")
    private val registryModule = JvmInternalName("kettle/sample/Registry\$")
    private val holder = JvmInternalName("kettle/sample/Holder")
    private val picker = JvmInternalName("kettle/sample/Picker")

    private val hostRegistry = "Lkettle/sample/Registry;"
    private val moduleRegistry = "Lkettle/sample/Registry\$;"

    private fun classWriter(
        access: Int,
        name: String,
        superName: String = "java/lang/Object",
        interfaces: Array<String>? = null,
    ) = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS).apply {
        visit(Opcodes.V1_8, access, name, null, superName, interfaces)
    }

    private fun ClassWriter.constructor() {
        with(visitMethod(Opcodes.ACC_PUBLIC, "<init>", "()V", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 0)
            visitMethodInsn(Opcodes.INVOKESPECIAL, "java/lang/Object", "<init>", "()V", false)
            visitInsn(Opcodes.RETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    /** A class with a public static final [fieldName] of its own type, assigned in `<clinit>`. */
    private fun ClassWriter.singletonField(owner: String, fieldName: String) {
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

    /** `kettle/sample/Registry`: `INSTANCE` (unless [withInstance] is false) and `label()` returning `"registry"`. */
    private fun registryBytes(withInstance: Boolean = true): ByteArray = with(
        classWriter(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER, registry.toString()),
    ) {
        constructor()
        if (withInstance) singletonField(registry.toString(), "INSTANCE")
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

    /** `kettle/sample/Registry$`: the Scala module class, `MODULE$` only. */
    private fun registryModuleBytes(): ByteArray = with(
        classWriter(Opcodes.ACC_PUBLIC or Opcodes.ACC_FINAL or Opcodes.ACC_SUPER, registryModule.toString()),
    ) {
        constructor()
        singletonField(registryModule.toString(), "MODULE\$")
        visitEnd()
        toByteArray()
    }

    /**
     * `kettle/sample/Holder`:
     * `take(Registry, int, String)` returns `n + s + r.label()`, `give(int)` returns `Registry.INSTANCE`, and
     * `both(Registry, Registry)` concatenates both labels (the all-same-type control).
     */
    private fun holderBytes(extraMethod: Pair<String, String>? = null): ByteArray = with(
        classWriter(Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, holder.toString()),
    ) {
        constructor()
        with(
            visitMethod(
                Opcodes.ACC_PUBLIC,
                "take",
                "(${hostRegistry}ILjava/lang/String;)Ljava/lang/String;",
                null,
                null,
            ),
        ) {
            visitCode()
            visitVarInsn(Opcodes.ILOAD, 2)
            visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/String", "valueOf", "(I)Ljava/lang/String;", false)
            visitVarInsn(Opcodes.ALOAD, 3)
            visitMethodInsn(
                Opcodes.INVOKEVIRTUAL,
                "java/lang/String",
                "concat",
                "(Ljava/lang/String;)Ljava/lang/String;",
                false,
            )
            visitVarInsn(Opcodes.ALOAD, 1)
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
        with(visitMethod(Opcodes.ACC_PUBLIC, "give", "(I)$hostRegistry", null, null)) {
            visitCode()
            visitFieldInsn(Opcodes.GETSTATIC, registry.toString(), "INSTANCE", hostRegistry)
            visitInsn(Opcodes.ARETURN)
            visitMaxs(0, 0)
            visitEnd()
        }
        with(visitMethod(Opcodes.ACC_PUBLIC, "both", "($hostRegistry$hostRegistry)Ljava/lang/String;", null, null)) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 1)
            visitMethodInsn(Opcodes.INVOKEVIRTUAL, registry.toString(), "label", "()Ljava/lang/String;", false)
            visitVarInsn(Opcodes.ALOAD, 2)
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
        extraMethod?.let { [name, descriptor] ->
            with(visitMethod(Opcodes.ACC_PUBLIC, name, descriptor, null, null)) {
                visitCode()
                visitInsn(Opcodes.ACONST_NULL)
                visitInsn(Opcodes.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
        }
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/Picker`: an interface with the abstract `pick(Registry, String)`. */
    private fun pickerBytes(): ByteArray = with(
        classWriter(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT,
            picker.toString(),
        ),
    ) {
        visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
            "pick",
            "(${hostRegistry}Ljava/lang/String;)Ljava/lang/String;",
            null,
            null,
        ).visitEnd()
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/PickerImpl`: implements [pickerBytes] and returns `s + r.label()`. */
    private fun pickerImplBytes(): ByteArray = with(
        classWriter(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER,
            "kettle/sample/PickerImpl",
            interfaces = arrayOf(picker.toString()),
        ),
    ) {
        constructor()
        with(
            visitMethod(
                Opcodes.ACC_PUBLIC,
                "pick",
                "(${hostRegistry}Ljava/lang/String;)Ljava/lang/String;",
                null,
                null,
            ),
        ) {
            visitCode()
            visitVarInsn(Opcodes.ALOAD, 2)
            visitVarInsn(Opcodes.ALOAD, 1)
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
        visitEnd()
        toByteArray()
    }

    private val takeOverload = RuntimeBackingSpec.ObjectTypeOverload(
        name = NES("take"),
        descriptor = Descriptor("(${moduleRegistry}ILjava/lang/String;)Ljava/lang/String;"),
        hostName = NES("take"),
        hostDescriptor = Descriptor("(${hostRegistry}ILjava/lang/String;)Ljava/lang/String;"),
    )
    private val giveOverload = RuntimeBackingSpec.ObjectTypeOverload(
        name = NES("give"),
        descriptor = Descriptor("(I)$moduleRegistry"),
        hostName = NES("give"),
        hostDescriptor = Descriptor("(I)$hostRegistry"),
    )
    private val bothOverload = RuntimeBackingSpec.ObjectTypeOverload(
        name = NES("both"),
        descriptor = Descriptor("($moduleRegistry$moduleRegistry)Ljava/lang/String;"),
        hostName = NES("both"),
        hostDescriptor = Descriptor("($hostRegistry$hostRegistry)Ljava/lang/String;"),
    )

    private fun specOf(root: JvmInternalName, vararg overloads: RuntimeBackingSpec.ObjectTypeOverload) =
        RuntimeBackingSpec.ObjectTypeOverloadRoot(
            rootInternalName = root,
            moduleInternalName = null,
            simpleName = NES(root.toString().substringAfterLast('/')),
            objectTypeOverloads = overloads.toList(),
        )

    private fun hostLookup(registryBytes: ByteArray = registryBytes()): (JvmInternalName) -> ByteArray? = { name ->
        when (name) {
            registry -> registryBytes
            else -> null
        }
    }

    @Test
    fun `a class member gets module-class overloads that pass INSTANCE and return MODULE`() {
        val result = ObjectTypeOverloadRuntimeBacking.apply(
            specOf(holder, takeOverload, giveOverload, bothOverload),
            holderBytes(),
            hostLookup(),
        )
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()

        val loader = platformClassLoaderOf(
            registry.toString() to registryBytes(),
            registryModule.toString() to registryModuleBytes(),
            holder.toString() to result.value.rootBytes,
        )
        val holderClass = loader.loadClass("kettle.sample.Holder")
        val hostClass = loader.loadClass("kettle.sample.Registry")
        val moduleClass = loader.loadClass("kettle.sample.Registry\$")
        val instance = holderClass.getDeclaredConstructor().newInstance()
        val module = moduleClass.getField("MODULE\$").get(null)

        // the original host members are untouched
        holderClass
            .getMethod("take", hostClass, Int::class.javaPrimitiveType, String::class.java)
            .invoke(instance, hostClass.getField("INSTANCE").get(null), 7, "-") shouldEqual "7-registry"

        // parameter position, an Int and a String next to the object
        holderClass
            .getMethod("take", moduleClass, Int::class.javaPrimitiveType, String::class.java)
            .invoke(instance, module, 7, "-") shouldEqual "7-registry"
        // return position: the module singleton, not the host instance
        val returned = holderClass
            .getMethod("give", Int::class.javaPrimitiveType)
            .also {
                it.returnType shouldEqual moduleClass
            }.invoke(instance, 3)
        returned.shouldNotBeNull() shouldBeSameInstanceAs module
        // control: two parameters of the same type
        holderClass.getMethod("both", moduleClass, moduleClass).invoke(instance, module, module) shouldEqual
            "registryregistry"
    }

    @Test
    fun `an interface member gets a default bridge an implementing class needs no method for`() {
        val spec = specOf(
            picker,
            RuntimeBackingSpec.ObjectTypeOverload(
                name = NES("pick"),
                descriptor = Descriptor("(${moduleRegistry}Ljava/lang/String;)Ljava/lang/String;"),
                hostName = NES("pick"),
                hostDescriptor = Descriptor("(${hostRegistry}Ljava/lang/String;)Ljava/lang/String;"),
            ),
        )
        val result = ObjectTypeOverloadRuntimeBacking.apply(spec, pickerBytes(), hostLookup())
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val loader = platformClassLoaderOf(
            registry.toString() to registryBytes(),
            registryModule.toString() to registryModuleBytes(),
            picker.toString() to result.value.rootBytes,
            "kettle/sample/PickerImpl" to pickerImplBytes(),
        )
        val pickerClass = loader.loadClass("kettle.sample.Picker")
        val moduleClass = loader.loadClass("kettle.sample.Registry\$")
        val impl = loader.loadClass("kettle.sample.PickerImpl").getDeclaredConstructor().newInstance()

        val bridge = pickerClass.getMethod("pick", moduleClass, String::class.java)
        bridge.isDefault shouldEqual true
        bridge.invoke(impl, moduleClass.getField("MODULE\$").get(null), "x:") shouldEqual "x:registry"
    }

    @Test
    fun `a host whose object class has no INSTANCE field is left unchanged without an exception`() {
        val original = holderBytes()
        val result = ObjectTypeOverloadRuntimeBacking.apply(
            specOf(holder, takeOverload),
            original,
            hostLookup(registryBytes(withInstance = false)),
        )
        val skipped = result.shouldBeInstanceOf<BackingResult.Skipped>()
        skipped.reason shouldContain "INSTANCE"
    }

    @Test
    fun `an unreadable object class leaves the host unchanged without an exception`() {
        val result = ObjectTypeOverloadRuntimeBacking.apply(specOf(holder, takeOverload), holderBytes()) { null }
        result.shouldBeInstanceOf<BackingResult.Skipped>()
    }

    @Test
    fun `an overload whose descriptor the class already declares is skipped and the class is not corrupted`() {
        val result = ObjectTypeOverloadRuntimeBacking.apply(
            specOf(holder, takeOverload, giveOverload),
            holderBytes(extraMethod = "take" to takeOverload.descriptor.toString()),
            hostLookup(),
        )
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped shouldHaveSize 1
        result.value.skipped.single() shouldContain "already declares"

        val loader = platformClassLoaderOf(
            registry.toString() to registryBytes(),
            registryModule.toString() to registryModuleBytes(),
            holder.toString() to result.value.rootBytes,
        )
        val holderClass = loader.loadClass("kettle.sample.Holder")
        val module = loader.loadClass("kettle.sample.Registry\$").getField("MODULE\$").get(null)
        holderClass
            .getMethod("give", Int::class.javaPrimitiveType)
            .invoke(holderClass.getDeclaredConstructor().newInstance(), 1) shouldBeSameInstanceAs module
    }

    @Test
    fun `an overload whose host method does not exist is skipped`() {
        val missing = takeOverload.copy(hostName = NES("absent"))
        val result = ObjectTypeOverloadRuntimeBacking.apply(specOf(holder, missing), holderBytes(), hostLookup())
        result.shouldBeInstanceOf<BackingResult.Skipped>().reason shouldContain "absent"
    }

    @Test
    fun `an overload that differs from the host somewhere other than an object position is skipped`() {
        val permuted = takeOverload.copy(
            descriptor = Descriptor("(${moduleRegistry}Ljava/lang/String;I)Ljava/lang/String;"),
        )
        val result = ObjectTypeOverloadRuntimeBacking.apply(specOf(holder, permuted), holderBytes(), hostLookup())
        result.shouldBeInstanceOf<BackingResult.Skipped>()
    }

    @Test
    fun `the spec survives a sidecar render and parse`() {
        val spec = specOf(holder, takeOverload, giveOverload, bothOverload)
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }

    @Test
    fun `a malformed overload line is rejected as an unreadable spec`() {
        val text = RuntimeBackingSpec
            .render(specOf(holder, takeOverload))
            .lines()
            .joinToString("\n") { if (it.startsWith("objecttypeoverload ")) "objecttypeoverload take" else it }
        val failure = runCatching { RuntimeBackingSpec.parse(text) }.exceptionOrNull()
        failure.shouldBeInstanceOf<IllegalArgumentException>()
    }

    private val pkg = NES("kettle.sample")
    private val registryRef = Scala3TypeRef(pkg, NES("Registry"))
    private val objectType = Scala3TypeRef.ModuleSingleton(registryRef)

    @Test
    fun `the spec builder emits one overload per class member whose signature names an object`() {
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Holder"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [
                Scala3DefDef(
                    name = NES("take"),
                    returnType = Scala3TypeRef.STRING,
                    params = [
                        Scala3Param(NES("r"), objectType),
                        Scala3Param(NES("n"), Scala3TypeRef.INT),
                        Scala3Param(NES("s"), Scala3TypeRef.STRING),
                    ],
                    jvmOwnerIsStatic = false,
                ),
                Scala3DefDef(
                    name = NES("give"),
                    returnType = objectType,
                    params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
                    jvmOwnerIsStatic = false,
                ),
                Scala3DefDef(
                    name = NES("plain"),
                    returnType = Scala3TypeRef.STRING,
                    params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
                    jvmOwnerIsStatic = false,
                ),
            ],
        )
        val spec = RuntimeBackingSpec
            .allFor(Scala3ClassUnit(pkg, NES("Holder"), classDef))
            .filterIsInstance<RuntimeBackingSpec.ObjectTypeOverloadRoot>()
            .single()

        spec.rootInternalName shouldEqual holder
        spec.objectTypeOverloads shouldEqual [takeOverload, giveOverload]
    }

    @Test
    fun `the spec builder gives an interface member the same overload`() {
        val traitDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Picker"),
            kind = Scala3Trait,
            methods = [
                Scala3DefDef(
                    name = NES("pick"),
                    returnType = Scala3TypeRef.STRING,
                    params = [Scala3Param(NES("r"), objectType), Scala3Param(NES("s"), Scala3TypeRef.STRING)],
                    jvmOwnerIsStatic = false,
                    isAbstract = true,
                ),
            ],
        )
        val spec = RuntimeBackingSpec
            .allFor(Scala3ClassUnit(pkg, NES("Picker"), traitDef))
            .filterIsInstance<RuntimeBackingSpec.ObjectTypeOverloadRoot>()
            .single()
        spec.objectTypeOverloads.single().descriptor shouldEqual
            Descriptor("(${moduleRegistry}Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `a class whose members name no object gets no overload spec`() {
        val classDef = Scala3ClassDef(
            packageName = pkg,
            simpleName = NES("Plain"),
            classParent = Scala3TypeRef.OBJECT,
            methods = [
                Scala3DefDef(
                    name = NES("plain"),
                    returnType = Scala3TypeRef.STRING,
                    params = [Scala3Param(NES("n"), Scala3TypeRef.INT)],
                    jvmOwnerIsStatic = false,
                ),
            ],
        )
        RuntimeBackingSpec
            .allFor(Scala3ClassUnit(pkg, NES("Plain"), classDef))
            .filterIsInstance<RuntimeBackingSpec.ObjectTypeOverloadRoot>()
            .shouldBeEmpty()
    }
}
