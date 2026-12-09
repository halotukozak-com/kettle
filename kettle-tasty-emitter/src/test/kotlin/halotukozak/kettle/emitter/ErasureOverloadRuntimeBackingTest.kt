@file:OptIn(ExperimentalStdlibApi::class)

package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.classfile.BackingResult
import halotukozak.kettle.emitter.classfile.ErasureOverloadRuntimeBacking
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
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.types.shouldBeInstanceOf
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassWriter
import org.objectweb.asm.Opcodes

/**
 * Proves [ErasureOverloadRuntimeBacking] adds, next to a host member whose Scala-side descriptor names a different
 * reference type than the host (`String` where the host has `CharSequence`), an overload with the Scala-side
 * descriptor that casts and delegates, on a real JVM through an in-memory class loader. Every host class is a
 * hand-assembled ASM stub, and every case keeps an `Int` or a `String` next to the changed type so a permuted
 * descriptor cannot pass.
 */
class ErasureOverloadRuntimeBackingTest {
    private val holder = JvmInternalName("kettle/sample/Holder")
    private val picker = JvmInternalName("kettle/sample/Picker")

    private val hostText = "Ljava/lang/CharSequence;"
    private val scalaText = "Ljava/lang/String;"

    private fun classWriter(
        access: Int,
        name: String,
        interfaces: Array<String>? = null,
    ) = ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS).apply {
        visit(Opcodes.V1_8, access, name, null, "java/lang/Object", interfaces)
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

    private fun ClassWriter.method(
        name: String,
        descriptor: String,
        body: org.objectweb.asm.MethodVisitor.() -> Unit
    ) {
        with(visitMethod(Opcodes.ACC_PUBLIC, name, descriptor, null, null)) {
            visitCode()
            body()
            visitMaxs(0, 0)
            visitEnd()
        }
    }

    private fun org.objectweb.asm.MethodVisitor.concat() = visitMethodInsn(
        Opcodes.INVOKEVIRTUAL,
        "java/lang/String",
        "concat",
        "(Ljava/lang/String;)Ljava/lang/String;",
        false,
    )

    private fun org.objectweb.asm.MethodVisitor.textToString() = visitMethodInsn(
        Opcodes.INVOKEINTERFACE,
        "java/lang/CharSequence",
        "toString",
        "()Ljava/lang/String;",
        true,
    )

    /**
     * `kettle/sample/Holder`: `take(CharSequence, int, String)` returns `n + s + text`, `give(int)` returns the
     * `CharSequence` "given", and `both(CharSequence, CharSequence)` concatenates both texts.
     */
    private fun holderBytes(extraMethod: Pair<String, String>? = null): ByteArray = with(
        classWriter(Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, holder.toString()),
    ) {
        constructor()
        method("take", "(${hostText}ILjava/lang/String;)Ljava/lang/String;") {
            visitVarInsn(Opcodes.ILOAD, 2)
            visitMethodInsn(Opcodes.INVOKESTATIC, "java/lang/String", "valueOf", "(I)Ljava/lang/String;", false)
            visitVarInsn(Opcodes.ALOAD, 3)
            concat()
            visitVarInsn(Opcodes.ALOAD, 1)
            textToString()
            concat()
            visitInsn(Opcodes.ARETURN)
        }
        method("give", "(I)$hostText") {
            visitLdcInsn("given")
            visitInsn(Opcodes.ARETURN)
        }
        method("both", "($hostText$hostText)Ljava/lang/String;") {
            visitVarInsn(Opcodes.ALOAD, 1)
            textToString()
            visitVarInsn(Opcodes.ALOAD, 2)
            textToString()
            concat()
            visitInsn(Opcodes.ARETURN)
        }
        extraMethod?.let { [name, descriptor] ->
            method(name, descriptor) {
                visitInsn(Opcodes.ACONST_NULL)
                visitInsn(Opcodes.ARETURN)
            }
        }
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/Picker`: an interface with the abstract `pick(CharSequence, String)`. */
    private fun pickerBytes(): ByteArray = with(
        classWriter(Opcodes.ACC_PUBLIC or Opcodes.ACC_INTERFACE or Opcodes.ACC_ABSTRACT, picker.toString()),
    ) {
        visitMethod(
            Opcodes.ACC_PUBLIC or Opcodes.ACC_ABSTRACT,
            "pick",
            "(${hostText}Ljava/lang/String;)Ljava/lang/String;",
            null,
            null,
        ).visitEnd()
        visitEnd()
        toByteArray()
    }

    /** `kettle/sample/PickerImpl`: implements [pickerBytes] and returns `s + text`. */
    private fun pickerImplBytes(): ByteArray = with(
        classWriter(Opcodes.ACC_PUBLIC or Opcodes.ACC_SUPER, "kettle/sample/PickerImpl", arrayOf(picker.toString())),
    ) {
        constructor()
        method("pick", "(${hostText}Ljava/lang/String;)Ljava/lang/String;") {
            visitVarInsn(Opcodes.ALOAD, 2)
            visitVarInsn(Opcodes.ALOAD, 1)
            textToString()
            concat()
            visitInsn(Opcodes.ARETURN)
        }
        visitEnd()
        toByteArray()
    }

    private val takeOverload = RuntimeBackingSpec.ErasureOverload(
        name = NES("take"),
        descriptor = Descriptor("(${scalaText}ILjava/lang/String;)Ljava/lang/String;"),
        hostName = NES("take"),
        hostDescriptor = Descriptor("(${hostText}ILjava/lang/String;)Ljava/lang/String;"),
    )
    private val giveOverload = RuntimeBackingSpec.ErasureOverload(
        name = NES("give"),
        descriptor = Descriptor("(I)$scalaText"),
        hostName = NES("give"),
        hostDescriptor = Descriptor("(I)$hostText"),
    )
    private val bothOverload = RuntimeBackingSpec.ErasureOverload(
        name = NES("both"),
        descriptor = Descriptor("($scalaText$scalaText)Ljava/lang/String;"),
        hostName = NES("both"),
        hostDescriptor = Descriptor("($hostText$hostText)Ljava/lang/String;"),
    )

    private fun specOf(root: JvmInternalName, vararg overloads: RuntimeBackingSpec.ErasureOverload) =
        RuntimeBackingSpec.ErasureOverloadRoot(
            rootInternalName = root,
            moduleInternalName = null,
            simpleName = NES(root.toString().substringAfterLast('/')),
            erasureOverloads = overloads.toList(),
        )

    @Test
    fun `a class member gets overloads that cast the changed types and delegate`() {
        val result = ErasureOverloadRuntimeBacking.apply(
            specOf(holder, takeOverload, giveOverload, bothOverload),
            holderBytes(),
        )
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped.shouldBeEmpty()

        val loader = platformClassLoaderOf(holder.toString() to result.value.rootBytes)
        val holderClass = loader.loadClass("kettle.sample.Holder")
        val instance = holderClass.getDeclaredConstructor().newInstance()

        // the original host member is untouched
        holderClass
            .getMethod("take", CharSequence::class.java, Int::class.javaPrimitiveType, String::class.java)
            .invoke(instance, "text", 7, "-") shouldEqual "7-text"

        holderClass
            .getMethod("take", String::class.java, Int::class.javaPrimitiveType, String::class.java)
            .invoke(instance, "text", 7, "-") shouldEqual "7-text"
        val give = holderClass.getMethod("give", Int::class.javaPrimitiveType)
        give.returnType shouldEqual String::class.java
        give.invoke(instance, 3) shouldEqual "given"
        holderClass.getMethod("both", String::class.java, String::class.java).invoke(instance, "a", "b") shouldEqual
            "ab"
    }

    @Test
    fun `an interface member gets a default bridge an implementing class needs no method for`() {
        val spec = specOf(
            picker,
            RuntimeBackingSpec.ErasureOverload(
                name = NES("pick"),
                descriptor = Descriptor("(${scalaText}Ljava/lang/String;)Ljava/lang/String;"),
                hostName = NES("pick"),
                hostDescriptor = Descriptor("(${hostText}Ljava/lang/String;)Ljava/lang/String;"),
            ),
        )
        val result = ErasureOverloadRuntimeBacking.apply(spec, pickerBytes())
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()

        val loader = platformClassLoaderOf(
            picker.toString() to result.value.rootBytes,
            "kettle/sample/PickerImpl" to pickerImplBytes(),
        )
        val pickerClass = loader.loadClass("kettle.sample.Picker")
        val impl = loader.loadClass("kettle.sample.PickerImpl").getDeclaredConstructor().newInstance()

        val bridge = pickerClass.getMethod("pick", String::class.java, String::class.java)
        bridge.isDefault shouldEqual true
        bridge.invoke(impl, "text", "x:") shouldEqual "x:text"
    }

    @Test
    fun `an overload whose descriptor the class already declares is skipped and the class is not corrupted`() {
        val result = ErasureOverloadRuntimeBacking.apply(
            specOf(holder, takeOverload, giveOverload),
            holderBytes(extraMethod = "take" to takeOverload.descriptor.toString()),
        )
        result.shouldBeInstanceOf<BackingResult.Backed<RootBytesWithSkips>>()
        result.value.skipped shouldHaveSize 1
        result.value.skipped.single() shouldContain "already declares"

        val loader = platformClassLoaderOf(holder.toString() to result.value.rootBytes)
        val holderClass = loader.loadClass("kettle.sample.Holder")
        holderClass
            .getMethod("give", Int::class.javaPrimitiveType)
            .invoke(holderClass.getDeclaredConstructor().newInstance(), 1) shouldEqual "given"
    }

    @Test
    fun `an overload whose host method does not exist is skipped`() {
        val missing = takeOverload.copy(hostName = NES("absent"))
        val result = ErasureOverloadRuntimeBacking.apply(specOf(holder, missing), holderBytes())
        result.shouldBeInstanceOf<BackingResult.Skipped>().reason shouldContain "absent"
    }

    @Test
    fun `an overload that differs from the host somewhere other than a reference type is skipped`() {
        val permuted = takeOverload.copy(
            descriptor = Descriptor("(${scalaText}Ljava/lang/String;I)Ljava/lang/String;"),
        )
        val result = ErasureOverloadRuntimeBacking.apply(specOf(holder, permuted), holderBytes())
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
            .joinToString("\n") { if (it.startsWith("erasureoverload ")) "erasureoverload take" else it }
        val failure = runCatching { RuntimeBackingSpec.parse(text) }.exceptionOrNull()
        failure.shouldBeInstanceOf<IllegalArgumentException>()
    }

    private val pkg = NES("kettle.sample")
    private val registryRef = Scala3TypeRef(pkg, NES("Registry"))
    private val objectType = Scala3TypeRef.ModuleSingleton(registryRef)

    @Test
    fun `the spec builder emits no overload for a class member that names an object, which erases to its own class`() {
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
            ],
        )
        RuntimeBackingSpec
            .allFor(Scala3ClassUnit(pkg, NES("Holder"), classDef))
            .filterIsInstance<RuntimeBackingSpec.ErasureOverloadRoot>()
            .shouldBeEmpty()
    }

    @Test
    fun `the spec builder emits no overload for an interface member that names an object`() {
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
        RuntimeBackingSpec
            .allFor(Scala3ClassUnit(pkg, NES("Picker"), traitDef))
            .filterIsInstance<RuntimeBackingSpec.ErasureOverloadRoot>()
            .shouldBeEmpty()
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
            .filterIsInstance<RuntimeBackingSpec.ErasureOverloadRoot>()
            .shouldBeEmpty()
    }
}
