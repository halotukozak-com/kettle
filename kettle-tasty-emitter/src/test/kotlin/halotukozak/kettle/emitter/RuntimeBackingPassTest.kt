package halotukozak.kettle.emitter

import halotukozak.kettle.emitter.asm.APIVersion
import halotukozak.kettle.emitter.asm.AccessFlag
import halotukozak.kettle.emitter.asm.ClassFileVersion
import halotukozak.kettle.emitter.asm.ClassReader
import halotukozak.kettle.emitter.asm.ClassVisitor
import halotukozak.kettle.emitter.asm.ClassWriter
import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_CODE
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_DEBUG
import halotukozak.kettle.emitter.asm.ParsingOptions.Companion.SKIP_FRAMES
import halotukozak.kettle.emitter.classfile.DefaultReceiverSource
import halotukozak.kettle.emitter.classfile.JvmNames
import halotukozak.kettle.emitter.classfile.RuntimeBackingPass
import halotukozak.kettle.emitter.classfile.RuntimeBackingSpec
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.emitter.classfile.parse
import halotukozak.kettle.emitter.classfile.render
import halotukozak.kettle.emitter.testing.shouldHaveBackedCount
import halotukozak.kettle.model.scala3.CONSTRUCTOR_NAME
import halotukozak.kettle.model.scala3.Scala3CaseClass
import halotukozak.kettle.model.scala3.Scala3ClassAndObjectUnit
import halotukozak.kettle.model.scala3.Scala3ClassDef
import halotukozak.kettle.model.scala3.Scala3ObjectDef
import halotukozak.kettle.model.scala3.Scala3Param
import halotukozak.kettle.model.scala3.Scala3TypeRef
import halotukozak.kettle.model.scala3.Scala3ValDef
import halotukozak.kettle.testkit.ClassFileFacts
import halotukozak.kettle.testkit.shouldHaveMethod
import halotukozak.kettle.testkit.shouldNotHaveMethod
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldNotExist
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Pins [RuntimeBackingPass] — the sidecar-driven post-compile step wired into [TastyAttributionPass] —
 * unit level, no kotlinc: a hand-written `.kettle-backing` sidecar plus a kotlinc-shaped stub `.class`.
 */
class RuntimeBackingPassTest {
    private val pkg = NES("kettle.sample")

    private val caseClassDef = Scala3ClassDef(
        packageName = pkg,
        simpleName = NES("Point"),
        classParent = Scala3TypeRef.OBJECT,
        kind = Scala3CaseClass(
            caseAccessors = [
                Scala3ValDef(
                    NES("x"),
                    Scala3TypeRef.INT,
                ), Scala3ValDef(NES("y"), Scala3TypeRef.INT),
            ],
        ),
        ctorParams = [
            Scala3Param(
                NES("x"),
                Scala3TypeRef.INT,
            ), Scala3Param(NES("y"), Scala3TypeRef.INT),
        ],
    )
    private val caseObjectDef = Scala3ObjectDef(packageName = pkg, simpleName = NES("Point"))
    internal val caseUnit = Scala3ClassAndObjectUnit(pkg, NES("Point"), caseClassDef, caseObjectDef)

    /** kotlinc-shaped stub `Point`: private final int x, y; public <init>(II)V; public getX()I/getY()I. */
    internal fun stubPointBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/Point"),
                superName = JvmInternalName("java/lang/Object"),
            )
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("x"), Descriptor("I"))
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("y"), Descriptor("I"))
            with(visitMethod(AccessFlag.PUBLIC, CONSTRUCTOR_NAME, Descriptor("(II)V")).shouldNotBeNull()) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/Object"),
                    CONSTRUCTOR_NAME,
                    JvmNames.NO_ARG_VOID_DESCRIPTOR,
                    false,
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ILOAD, 1)
                visitFieldInsn(
                    Opcode.PUTFIELD,
                    JvmInternalName("kettle/sample/Point"),
                    NES("x"),
                    Descriptor("I"),
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ILOAD, 2)
                visitFieldInsn(
                    Opcode.PUTFIELD,
                    JvmInternalName("kettle/sample/Point"),
                    NES("y"),
                    Descriptor("I"),
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    private fun writeFixture(tmp: Path) {
        Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)
        Files.write(tmp.resolve("kettle/sample/Point.class"), stubPointBytes())
    }

    @Test
    fun `run backs the root and module class files and deletes the sidecar`(
        @TempDir tmp: Path,
    ) {
        writeFixture(tmp)

        val report = TastyAttributionPass.run(tmp)

        report.runtimeBacking shouldHaveBackedCount 2
        report.runtimeBacking.skipped.shouldBeEmpty()

        val sidecars = Files.walk(tmp).use { stream ->
            stream.filter { it.toString().endsWith(".kettle-backing") }.toList()
        }
        sidecars.shouldBeEmpty()

        val moduleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Point$.class"))
        moduleFacts.methods.shouldNotBeEmpty()

        val classBytes = Files.readAllBytes(tmp.resolve("kettle/sample/Point.class"))
        classBytes.toString(Charsets.ISO_8859_1) shouldContain "TASTY"
    }

    @Test
    fun `running twice leaves both class files byte-identical`(
        @TempDir tmp: Path,
    ) {
        writeFixture(tmp)

        TastyAttributionPass.run(tmp)
        val rootAfterFirst = Files.readAllBytes(tmp.resolve("kettle/sample/Point.class"))
        val moduleAfterFirst = Files.readAllBytes(tmp.resolve($$"kettle/sample/Point$.class"))

        val second = TastyAttributionPass.run(tmp)

        second.runtimeBacking shouldHaveBackedCount 0
        Files.readAllBytes(tmp.resolve("kettle/sample/Point.class")).toList() shouldEqual rootAfterFirst.toList()
        Files.readAllBytes(tmp.resolve($$"kettle/sample/Point$.class")).toList() shouldEqual moduleAfterFirst.toList()
    }

    internal val colorSpec = RuntimeBackingSpec.EnumClass(
        rootInternalName = JvmInternalName("kettle/sample/Color"),
        moduleInternalName = JvmInternalName($$"kettle/sample/Color$"),
        simpleName = NES("Color"),
        entryNames = [NES("RED"), NES("GREEN"), NES("BLUE")],
    )

    /** A kotlinc-shaped stub `Color`: a real `java.lang.Enum<Color>` subclass with RED/GREEN/BLUE constants. */
    internal fun stubColorBytes(): ByteArray {
        val internalName = JvmInternalName("kettle/sample/Color")
        val descriptor = Descriptor("L$internalName;")
        val arrayDescriptor = Descriptor("[$descriptor")
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER or AccessFlag.ENUM,
                internalName,
                signature = "Ljava/lang/Enum<L$internalName;>;",
                superName = JvmInternalName("java/lang/Enum"),
            )
            val entryNames = [NES("RED"), NES("GREEN"), NES("BLUE")]
            entryNames.forEach { name ->
                visitField(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.ENUM,
                    name,
                    descriptor,
                )
            }
            visitField(
                AccessFlag.PRIVATE or AccessFlag.STATIC or AccessFlag.FINAL or AccessFlag.SYNTHETIC,
                NES($$"$VALUES"),
                arrayDescriptor,
            )

            with(
                visitMethod(AccessFlag.PRIVATE, CONSTRUCTOR_NAME, Descriptor("(Ljava/lang/String;I)V"))
                    .shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ALOAD, 1)
                visitVarInsn(Opcode.ILOAD, 2)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/Enum"),
                    CONSTRUCTOR_NAME,
                    Descriptor("(Ljava/lang/String;I)V"),
                    false,
                )
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(visitMethod(AccessFlag.STATIC, JvmNames.CLINIT, JvmNames.NO_ARG_VOID_DESCRIPTOR).shouldNotBeNull()) {
                visitCode()
                entryNames.forEachIndexed { index, name ->
                    visitTypeInsn(Opcode.NEW, internalName)
                    visitInsn(Opcode.DUP)
                    visitLdcInsn(name.toString())
                    visitLdcInsn(index)
                    visitMethodInsn(
                        Opcode.INVOKESPECIAL,
                        internalName,
                        CONSTRUCTOR_NAME,
                        Descriptor("(Ljava/lang/String;I)V"),
                        false,
                    )
                    visitFieldInsn(Opcode.PUTSTATIC, internalName, name, descriptor)
                }
                visitLdcInsn(entryNames.size)
                visitTypeInsn(Opcode.ANEWARRAY, internalName)
                entryNames.forEachIndexed { index, name ->
                    visitInsn(Opcode.DUP)
                    visitLdcInsn(index)
                    visitFieldInsn(Opcode.GETSTATIC, internalName, name, descriptor)
                    visitInsn(Opcode.AASTORE)
                }
                visitFieldInsn(Opcode.PUTSTATIC, internalName, NES($$"$VALUES"), arrayDescriptor)
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("values"),
                    Descriptor("()$arrayDescriptor"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitFieldInsn(Opcode.GETSTATIC, internalName, NES($$"$VALUES"), arrayDescriptor)
                visitMethodInsn(
                    Opcode.INVOKEVIRTUAL,
                    JvmInternalName(arrayDescriptor.toString()),
                    NES("clone"),
                    Descriptor("()Ljava/lang/Object;"),
                    false,
                )
                visitTypeInsn(Opcode.CHECKCAST, JvmInternalName(arrayDescriptor.toString()))
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC,
                    NES("valueOf"),
                    Descriptor("(Ljava/lang/String;)$descriptor"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitLdcInsn(
                    org.objectweb.asm.Type
                        .getObjectType(internalName.toString()),
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESTATIC,
                    JvmInternalName("java/lang/Enum"),
                    NES("valueOf"),
                    Descriptor("(Ljava/lang/Class;Ljava/lang/String;)Ljava/lang/Enum;"),
                    false,
                )
                visitTypeInsn(Opcode.CHECKCAST, internalName)
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }

            visitEnd()
            toByteArray()
        }
    }

    @Test
    fun `an ENUM-kind sidecar backs both the root and module class files`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        Files.writeString(tmp.resolve("kettle/sample/Color.kettle-backing"), RuntimeBackingSpec.render(colorSpec))
        Files.write(tmp.resolve("kettle/sample/Color.class"), stubColorBytes())

        val report = RuntimeBackingPass.run(tmp)

        report shouldHaveBackedCount 2
        report.skipped.shouldBeEmpty()
        tmp.resolve("kettle/sample/Color.kettle-backing").shouldNotExist()

        val moduleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Color$.class"))
        moduleFacts.methods.shouldNotBeEmpty()
    }

    @Test
    fun `a missing root class file is reported skipped and the sidecar is still deleted`(
        @TempDir tmp: Path,
    ) {
        Scala3TastyEmitter().writeTo(caseUnit, tmp, createRootClassFile = false)
        // deliberately do not write kettle/sample/Point.class

        val report = RuntimeBackingPass.run(tmp)

        report.backed.shouldBeEmpty()
        report.skipped shouldHaveSize 1
        report.skipped.single() shouldContain "Point.class not found"
        tmp.resolve("kettle/sample/Point.kettle-backing").shouldNotExist()
    }

    @Test
    fun `run on a nonexistent directory returns an empty report rather than throwing`(
        @TempDir tmp: Path,
    ) {
        val report = RuntimeBackingPass.run(tmp.resolve("does/not/exist"))
        report.backed.shouldBeEmpty()
        report.skipped.shouldBeEmpty()
    }

    // ---- 08-05: MODULE_FACADE sidecars ----

    internal val facadeSpec = RuntimeBackingSpec.ModuleFacade(
        rootInternalName = JvmInternalName($$"kettle/sample/Tops$package"),
        moduleInternalName = JvmInternalName($$"kettle/sample/Tops$package$"),
        simpleName = NES("Tops"),
        facade = RuntimeBackingSpec.FacadeForwarders(
            forwarders = [
                RuntimeBackingSpec.Forwarder(
                    name = NES("greet"),
                    descriptor = Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                    hostInternalName = JvmInternalName("kettle/sample/TopsKt"),
                    hostIsStatic = true,
                ),
            ],
            defaultForwarders = [],
        ),
    )

    /** kotlinc-shaped stub `TopsKt`: `public static String greet(String)`. */
    internal fun stubTopsKtBytes(): ByteArray =
        with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.FINAL or AccessFlag.SUPER,
                JvmInternalName("kettle/sample/TopsKt"),
                superName = JvmInternalName("java/lang/Object"),
            )
            with(
                visitMethod(
                    AccessFlag.PUBLIC or AccessFlag.STATIC or AccessFlag.FINAL,
                    NES("greet"),
                    Descriptor("(Ljava/lang/String;)Ljava/lang/String;"),
                ).shouldNotBeNull(),
            ) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitInsn(Opcode.ARETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }

    @Test
    fun `a MODULE_FACADE sidecar produces a real module class file and is deleted afterwards`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        val sidecarPath = tmp.resolve($$"kettle/sample/Tops$package.kettle-backing")
        Files.writeString(sidecarPath, RuntimeBackingSpec.render(facadeSpec))
        Files.write(tmp.resolve("kettle/sample/TopsKt.class"), stubTopsKtBytes())

        val report = RuntimeBackingPass.run(tmp)

        report shouldHaveBackedCount 1
        report.skipped.shouldBeEmpty()
        sidecarPath.shouldNotExist()

        val moduleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Tops$package$.class"))
        moduleFacts.fields.shouldExist { it.name == NES($$"MODULE$") }
        moduleFacts shouldHaveMethod ("greet" to "(Ljava/lang/String;)Ljava/lang/String;")
    }

    @Test
    fun `a MODULE_FACADE sidecar whose host is missing is backed with an empty module and the miss reported`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        val sidecarPath = tmp.resolve($$"kettle/sample/Tops$package.kettle-backing")
        Files.writeString(sidecarPath, RuntimeBackingSpec.render(facadeSpec))
        // deliberately do not write kettle/sample/TopsKt.class

        val report = RuntimeBackingPass.run(tmp)

        report shouldHaveBackedCount 1
        report.skipped shouldHaveSize 1
        report.skipped.single() shouldContain "TopsKt"
        sidecarPath.shouldNotExist()
    }

    // ---- 08-07: two sidecars for one Scala3TastyEmitter.writeTo call (a unit plus its nested case class) ----

    private val nestedLeftSpec = RuntimeBackingSpec.CaseClass(
        rootInternalName = JvmInternalName($$"kettle/sample/Either$Left"),
        moduleInternalName = JvmInternalName($$"kettle/sample/Either$Left$"),
        simpleName = NES("Left"),
        accessors = [RuntimeBackingSpec.Accessor(NES("value"), Descriptor("I"))],
    )
    private val nestedRightSpec = nestedLeftSpec.copy(
        rootInternalName = JvmInternalName($$"kettle/sample/Either$Right"),
        moduleInternalName = JvmInternalName($$"kettle/sample/Either$Right$"),
        simpleName = NES("Right"),
    )

    /** kotlinc-shaped stub for a nested case class: one private final int field, one `(I)V` constructor. */
    private fun stubNestedCaseBytes(internalNameString: String): ByteArray {
        val internalName = JvmInternalName(internalNameString)
        return with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
            visit(
                ClassFileVersion.V1_8,
                AccessFlag.PUBLIC or AccessFlag.SUPER,
                internalName,
                superName = JvmInternalName("java/lang/Object"),
            )
            visitField(AccessFlag.PRIVATE or AccessFlag.FINAL, NES("value"), Descriptor("I"))
            with(visitMethod(AccessFlag.PUBLIC, CONSTRUCTOR_NAME, Descriptor("(I)V")).shouldNotBeNull()) {
                visitCode()
                visitVarInsn(Opcode.ALOAD, 0)
                visitMethodInsn(
                    Opcode.INVOKESPECIAL,
                    JvmInternalName("java/lang/Object"),
                    CONSTRUCTOR_NAME,
                    JvmNames.NO_ARG_VOID_DESCRIPTOR,
                    false,
                )
                visitVarInsn(Opcode.ALOAD, 0)
                visitVarInsn(Opcode.ILOAD, 1)
                visitFieldInsn(Opcode.PUTFIELD, internalName, NES("value"), Descriptor("I"))
                visitInsn(Opcode.RETURN)
                visitMaxs(0, 0)
                visitEnd()
            }
            visitEnd()
            toByteArray()
        }
    }

    @Test
    fun `two nested-case-class sidecars in the same directory are both backed independently`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        Files.writeString(
            tmp.resolve($$"kettle/sample/Either$Left.kettle-backing"),
            RuntimeBackingSpec.render(nestedLeftSpec),
        )
        Files.writeString(
            tmp.resolve($$"kettle/sample/Either$Right.kettle-backing"),
            RuntimeBackingSpec.render(nestedRightSpec),
        )
        Files.write(
            tmp.resolve($$"kettle/sample/Either$Left.class"),
            stubNestedCaseBytes($$"kettle/sample/Either$Left"),
        )
        Files.write(
            tmp.resolve($$"kettle/sample/Either$Right.class"),
            stubNestedCaseBytes($$"kettle/sample/Either$Right"),
        )

        val report = RuntimeBackingPass.run(tmp)

        report shouldHaveBackedCount 4
        report.skipped.shouldBeEmpty()
        tmp.resolve($$"kettle/sample/Either$Left.kettle-backing").shouldNotExist()
        tmp.resolve($$"kettle/sample/Either$Right.kettle-backing").shouldNotExist()

        val leftModuleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Either$Left$.class"))
        leftModuleFacts.methods.shouldNotBeEmpty()
        val rightModuleFacts = ClassFileFacts.read(tmp.resolve($$"kettle/sample/Either$Right$.class"))
        rightModuleFacts.methods.shouldNotBeEmpty()
    }

    /** kotlinc-shaped JVM 17 `sealed interface`: an interface carrying [permitted] as its `PermittedSubclasses`. */
    internal fun sealedInterfaceBytes(internalName: String, permitted: List<String>): ByteArray = with(ClassWriter(0)) {
        visit(
            ClassFileVersion.V17,
            AccessFlag.PUBLIC or AccessFlag.INTERFACE or AccessFlag.ABSTRACT,
            JvmInternalName(internalName),
            superName = JvmInternalName("java/lang/Object"),
        )
        permitted.forEach { visitPermittedSubclass(NES(it)) }
        visitEnd()
        toByteArray()
    }

    private fun permittedSubclassesOf(classFile: Path): List<String> {
        val found = mutableListOf<String>()
        ClassReader(Files.readAllBytes(classFile)).accept(
            object : ClassVisitor(APIVersion.ASM9) {
                override fun visitPermittedSubclass(permittedSubclass: NonEmptyString) {
                    found += permittedSubclass.toString()
                }
            },
            SKIP_CODE or SKIP_DEBUG or SKIP_FRAMES,
        )
        return found
    }

    @Test
    fun `a MODULE_FACADE implementing a JVM-sealed interface is added to its PermittedSubclasses`(
        @TempDir tmp: Path,
    ) {
        Files.createDirectories(tmp.resolve("kettle/sample"))
        val dotSpec = RuntimeBackingSpec.ModuleFacade(
            rootInternalName = JvmInternalName("kettle/sample/Dot"),
            moduleInternalName = JvmInternalName($$"kettle/sample/Dot$"),
            simpleName = NES("Dot"),
            interfaceInternalNames = [JvmInternalName("kettle/sample/Shape")],
            facade = RuntimeBackingSpec.FacadeForwarders(
                forwarders = [],
                defaultForwarders = [],
            ),
        )
        Files.writeString(tmp.resolve("kettle/sample/Dot.kettle-backing"), RuntimeBackingSpec.render(dotSpec))
        val shapeClassFile = tmp.resolve("kettle/sample/Shape.class")
        Files.write(
            shapeClassFile,
            sealedInterfaceBytes("kettle/sample/Shape", ["kettle/sample/Dot", "kettle/sample/Line"]),
        )

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        permittedSubclassesOf(shapeClassFile) shouldEqual
            listOf("kettle/sample/Dot", "kettle/sample/Line", $$"kettle/sample/Dot$")
        report.backed shouldContain shapeClassFile

        // The JVM itself enforces PermittedSubclasses when it defines the implementing class.
        urlClassLoaderOf([tmp], null).use { loader ->
            Class.forName($$"kettle.sample.Dot$", false, loader)
        }
    }

    // ---- inherited-final accessor collisions: a subclass may not re-declare a method its own
    // ---- superclass chain already declares ACC_FINAL, or the JVM refuses to link it at all. ----

    /** One field declaration for [buildClass]. */
    internal data class FieldSpec(
        val access: AccessFlag,
        val name: String,
        val descriptor: String
    )

    /** One method declaration for [buildClass]: a null [body] declares the method ABSTRACT (no Code
     *  attribute at all); otherwise [body] emits instructions onto the bound [halotukozak.kettle.emitter.asm.MethodVisitor]
     *  receiver between a `visitCode()`/`visitMaxs(0, 0)` pair. */
    internal data class MethodSpec(
        val access: AccessFlag,
        val name: String,
        val descriptor: String,
        val body: (MethodVisitor.() -> Unit)? = null,
    )

    /** Builds a minimal class from [internalName]/[superName]/[access] plus [fields] and [methods], in the
     *  same `COMPUTE_FRAMES`/`COMPUTE_MAXS`/`ClassFileVersion.V1_8` style as [stubPointBytes]. */
    internal fun buildClass(
        internalName: String,
        superName: String,
        access: AccessFlag = AccessFlag.PUBLIC or AccessFlag.SUPER,
        fields: List<FieldSpec> = [],
        methods: List<MethodSpec> = [],
    ): ByteArray = with(ClassWriter(ClassWriter.COMPUTE_FRAMES or ClassWriter.COMPUTE_MAXS)) {
        visit(ClassFileVersion.V1_8, access, JvmInternalName(internalName), superName = JvmInternalName(superName))
        for (field in fields) visitField(field.access, NES(field.name), Descriptor(field.descriptor))
        for (methodSpec in methods) {
            with(
                visitMethod(
                    methodSpec.access,
                    NES(methodSpec.name),
                    Descriptor(methodSpec.descriptor),
                ).shouldNotBeNull(),
            ) {
                if (methodSpec.body == null) {
                    visitEnd()
                } else {
                    visitCode()
                    methodSpec.body.invoke(this)
                    visitMaxs(0, 0)
                    visitEnd()
                }
            }
        }
        visitEnd()
        toByteArray()
    }

    /** `<init>()V` calling [superInternalName]'s own no-arg `<init>()V`. */
    private fun noArgCtorCalling(superInternalName: String): MethodSpec =
        MethodSpec(AccessFlag.PUBLIC, "<init>", "()V") {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName(superInternalName),
                CONSTRUCTOR_NAME,
                JvmNames.NO_ARG_VOID_DESCRIPTOR,
                false,
            )
            visitInsn(Opcode.RETURN)
        }

    /** `<init>(I)V` calling [superInternalName]'s own no-arg `<init>()V`, then storing the single `int`
     *  argument into [internalName]'s own `size:I` field — the shape kotlinc compiles for a constructor
     *  `val size: Int` property. */
    internal fun intFieldCtorCalling(internalName: String, superInternalName: String): MethodSpec =
        MethodSpec(AccessFlag.PUBLIC, "<init>", "(I)V") {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKESPECIAL,
                JvmInternalName(superInternalName),
                CONSTRUCTOR_NAME,
                JvmNames.NO_ARG_VOID_DESCRIPTOR,
                false,
            )
            visitVarInsn(Opcode.ALOAD, 0)
            visitVarInsn(Opcode.ILOAD, 1)
            visitFieldInsn(Opcode.PUTFIELD, JvmInternalName(internalName), NES("size"), Descriptor("I"))
            visitInsn(Opcode.RETURN)
        }

    /** `public getSize()I` returning [internalName]'s own `size:I` field — the real JVM accessor a
     *  kotlinc-compiled `val size: Int` property gets, which [PlainAccessorRuntimeBacking] then wraps with
     *  a bare `size()I` Scala-callable accessor, UNLESS an ancestor already bridges that exact name and
     *  descriptor as `final` -- the collision this whole test group pins. */
    internal fun getSizeReturningField(internalName: String): MethodSpec =
        MethodSpec(AccessFlag.PUBLIC, "getSize", "()I") {
            visitVarInsn(Opcode.ALOAD, 0)
            visitFieldInsn(Opcode.GETFIELD, JvmInternalName(internalName), NES("size"), Descriptor("I"))
            visitInsn(Opcode.IRETURN)
        }

    /** A Java-interop bridge method `size()I` that dispatches virtually to `getSize()I` -- kotlinc's own
     *  real compiled shape for a class exposing a `getSize`-backed property as the plain JavaBean `size()`
     *  name too (the measured real-world case: `kotlin.collections.AbstractMutableList.size()I` calling its
     *  own abstract `getSize()I`). [final] controls whether the JVM forbids a subclass from re-declaring
     *  this exact name+descriptor; [private] controls whether a subclass re-declaring it is even a
     *  collision in the first place (a private method is never inherited, so never blocks a subclass). */
    private fun sizeBridge(
        declaringInternalName: String,
        final: Boolean,
        private: Boolean = false
    ): MethodSpec {
        var access = AccessFlag.PUBLIC
        if (final) access = access or AccessFlag.FINAL
        if (private) access = (access and AccessFlag.PUBLIC.inv()) or AccessFlag.PRIVATE
        return MethodSpec(access, "size", "()I") {
            visitVarInsn(Opcode.ALOAD, 0)
            visitMethodInsn(
                Opcode.INVOKEVIRTUAL,
                JvmInternalName(declaringInternalName),
                NES("getSize"),
                Descriptor("()I"),
                false,
            )
            visitInsn(Opcode.IRETURN)
        }
    }

    private fun writeClass(
        tmp: Path,
        internalName: String,
        bytes: ByteArray
    ) {
        val path = tmp.resolve("$internalName.class")
        Files.createDirectories(path.parent)
        Files.write(path, bytes)
    }

    private fun writeSidecar(tmp: Path, spec: RuntimeBackingSpec) {
        val path = tmp.resolve("${spec.rootInternalName}.kettle-backing")
        Files.createDirectories(path.parent)
        Files.writeString(path, RuntimeBackingSpec.render(spec))
    }

    /** Constructs `kettle.sample.Leaf` with [arg] via reflection in an isolated classloader over [tmp], and
     *  invokes its `size()` method reflectively — proving the inherited `final` bridge really dispatches, at
     *  real JVM link and call time, to the subclass's own `getSize()` override. */
    private fun loadLeafAndInvokeSize(tmp: Path, arg: Int): Int {
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            val leafClass = Class.forName("kettle.sample.Leaf", true, loader)
            val instance = leafClass.getConstructor(Int::class.javaPrimitiveType).newInstance(arg)
            return leafClass.getMethod("size").invoke(instance) as Int
        }
    }

    private fun leafAccessorSpec(isMutable: Boolean = false) = RuntimeBackingSpec.PlainAccessors(
        rootInternalName = JvmInternalName("kettle/sample/Leaf"),
        moduleInternalName = null,
        simpleName = NES("Leaf"),
        accessors = [RuntimeBackingSpec.Accessor(NES("size"), Descriptor("I"), isMutable = isMutable)],
    )

    @Test
    fun `an accessor already bridged final by the direct superclass is not re-declared and the class still loads`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        ClassFileFacts.read(tmp.resolve("kettle/sample/Leaf.class")).shouldNotHaveMethod("size", "()I")
        loadLeafAndInvokeSize(tmp, 7) shouldEqual 7
    }

    @Test
    fun `a final bridge two superclasses up is also honoured`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Root",
            buildClass(
                "kettle/sample/Root",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Root", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Mid",
            buildClass(
                "kettle/sample/Mid",
                "kettle/sample/Root",
                access = AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.SUPER,
                methods = [noArgCtorCalling("kettle/sample/Root")],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Mid",
                fields = [FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Mid"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        ClassFileFacts.read(tmp.resolve("kettle/sample/Leaf.class")).shouldNotHaveMethod("size", "()I")
        loadLeafAndInvokeSize(tmp, 7) shouldEqual 7
    }

    @Test
    fun `a non-final inherited method of the same name still gets the accessor`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = false),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        withClue("a non-final same-name ancestor method is not a real collision; Leaf keeps its own accessor") {
            ClassFileFacts.read(tmp.resolve("kettle/sample/Leaf.class")).shouldHaveMethod("size", "()I")
        }
    }

    @Test
    fun `a private final inherited method does not block the accessor`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "()I") {
                        visitLdcInsn(0)
                        visitInsn(Opcode.IRETURN)
                    },
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I")],
                methods = [intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base")],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        withClue("a private ancestor method is never inherited, so it never blocks the accessor") {
            ClassFileFacts.read(tmp.resolve("kettle/sample/Leaf.class")).shouldHaveMethod("size", "()I")
        }
    }

    @Test
    fun `only the bridged accessor is dropped when a class has several`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [
                    FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I"),
                    FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "label", "Ljava/lang/String;"),
                ],
                methods = [
                    MethodSpec(AccessFlag.PUBLIC, "<init>", "(ILjava/lang/String;)V") {
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitMethodInsn(
                            Opcode.INVOKESPECIAL,
                            JvmInternalName("kettle/sample/Base"),
                            CONSTRUCTOR_NAME,
                            JvmNames.NO_ARG_VOID_DESCRIPTOR,
                            false,
                        )
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitVarInsn(Opcode.ILOAD, 1)
                        visitFieldInsn(
                            Opcode.PUTFIELD,
                            JvmInternalName("kettle/sample/Leaf"),
                            NES("size"),
                            Descriptor("I"),
                        )
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitVarInsn(Opcode.ALOAD, 2)
                        visitFieldInsn(
                            Opcode.PUTFIELD,
                            JvmInternalName("kettle/sample/Leaf"),
                            NES("label"),
                            Descriptor("Ljava/lang/String;"),
                        )
                        visitInsn(Opcode.RETURN)
                    },
                    getSizeReturningField("kettle/sample/Leaf"),
                    MethodSpec(AccessFlag.PUBLIC, "getLabel", "()Ljava/lang/String;") {
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitFieldInsn(
                            Opcode.GETFIELD,
                            JvmInternalName("kettle/sample/Leaf"),
                            NES("label"),
                            Descriptor("Ljava/lang/String;"),
                        )
                        visitInsn(Opcode.ARETURN)
                    },
                ],
            ),
        )
        writeSidecar(
            tmp,
            RuntimeBackingSpec.PlainAccessors(
                rootInternalName = JvmInternalName("kettle/sample/Leaf"),
                moduleInternalName = null,
                simpleName = NES("Leaf"),
                accessors = [
                    RuntimeBackingSpec.Accessor(NES("size"), Descriptor("I")),
                    RuntimeBackingSpec.Accessor(NES("label"), Descriptor("Ljava/lang/String;")),
                ],
            ),
        )

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        val leafClassFile = tmp.resolve("kettle/sample/Leaf.class")
        ClassFileFacts.read(leafClassFile).shouldHaveMethod("label", "()Ljava/lang/String;")
        ClassFileFacts.read(leafClassFile).shouldNotHaveMethod("size", "()I")
    }

    @Test
    fun `a mutable bridged property keeps its Scala setter`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Base",
            buildClass(
                "kettle/sample/Base",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.ABSTRACT or AccessFlag.SUPER,
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "getSize", "()I"),
                    sizeBridge("kettle/sample/Base", final = true),
                ],
            ),
        )
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Base",
                fields = [FieldSpec(AccessFlag.PRIVATE, "size", "I")],
                methods = [
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Base"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ],
            ),
        )
        writeSidecar(tmp, leafAccessorSpec(isMutable = true))

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        val leafClassFile = tmp.resolve("kettle/sample/Leaf.class")
        ClassFileFacts.read(leafClassFile).shouldHaveMethod($$"size_$eq", "(I)V")
        ClassFileFacts.read(leafClassFile).shouldNotHaveMethod("size", "()I")

        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            Class.forName("kettle.sample.Leaf", true, loader)
        }
    }

    @Test
    fun `an unreadable superclass leaves today's behaviour unchanged`(
        @TempDir tmp: Path,
    ) {
        // deliberately do not write kettle/sample/Missing.class
        writeClass(
            tmp,
            "kettle/sample/Leaf",
            buildClass(
                "kettle/sample/Leaf",
                "kettle/sample/Missing",
                fields = listOf(FieldSpec(AccessFlag.PRIVATE or AccessFlag.FINAL, "size", "I")),
                methods = listOf(
                    intFieldCtorCalling("kettle/sample/Leaf", "kettle/sample/Missing"),
                    getSizeReturningField("kettle/sample/Leaf"),
                ),
            ),
        )
        writeSidecar(tmp, leafAccessorSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        withClue(
            "an unreadable ancestor cannot be proven to collide, so today's behaviour (write the accessor) stays",
        ) {
            ClassFileFacts.read(tmp.resolve("kettle/sample/Leaf.class")).shouldHaveMethod("size", "()I")
        }
    }

    @Test
    fun `a box-typed var whose real setter takes the primitive gets a setter that unboxes`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/IntCell",
            buildClass(
                "kettle/sample/IntCell",
                "java/lang/Object",
                fields = [FieldSpec(AccessFlag.PRIVATE, "stored", "I")],
                methods = [
                    noArgCtorCalling("java/lang/Object"),
                    MethodSpec(AccessFlag.PUBLIC, "getValue", "()Ljava/lang/Integer;") {
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitFieldInsn(
                            Opcode.GETFIELD,
                            JvmInternalName("kettle/sample/IntCell"),
                            NES("stored"),
                            Descriptor("I"),
                        )
                        visitMethodInsn(
                            Opcode.INVOKESTATIC,
                            JvmInternalName("java/lang/Integer"),
                            NES("valueOf"),
                            Descriptor("(I)Ljava/lang/Integer;"),
                            false,
                        )
                        visitInsn(Opcode.ARETURN)
                    },
                    MethodSpec(AccessFlag.PUBLIC, "setValue", "(I)V") {
                        visitVarInsn(Opcode.ALOAD, 0)
                        visitVarInsn(Opcode.ILOAD, 1)
                        visitFieldInsn(
                            Opcode.PUTFIELD,
                            JvmInternalName("kettle/sample/IntCell"),
                            NES("stored"),
                            Descriptor("I"),
                        )
                        visitInsn(Opcode.RETURN)
                    },
                ],
            ),
        )
        writeSidecar(
            tmp,
            RuntimeBackingSpec.PlainAccessors(
                rootInternalName = JvmInternalName("kettle/sample/IntCell"),
                moduleInternalName = null,
                simpleName = NES("IntCell"),
                accessors = [
                    RuntimeBackingSpec
                        .Accessor(NES("value"), Descriptor("Ljava/lang/Integer;"), isMutable = true),
                ],
            ),
        )

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        ClassFileFacts
            .read(tmp.resolve("kettle/sample/IntCell.class"))
            .shouldHaveMethod($$"value_$eq", "(Ljava/lang/Integer;)V")
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            val cell = Class.forName("kettle.sample.IntCell", true, loader)
            val instance = cell.getConstructor().newInstance()
            cell.getMethod($$"value_$eq", Class.forName("java.lang.Integer")).invoke(instance, 9)
            cell.getMethod("getValue").invoke(instance) shouldEqual 9
        }
    }

    internal fun greeterInterfaceBytes(): ByteArray = buildClass(
        "kettle/sample/Greeter",
        "java/lang/Object",
        access = AccessFlag.PUBLIC or AccessFlag.INTERFACE or AccessFlag.ABSTRACT,
        methods = [
            MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "name", "()Ljava/lang/String;"),
            MethodSpec(AccessFlag.PUBLIC, "hello", "(IJ)Ljava/lang/String;") {
                visitLdcInsn("hi")
                visitInsn(Opcode.ARETURN)
            },
        ],
    )

    internal fun interfaceStaticForwardersSpec() = RuntimeBackingSpec.InterfaceStaticForwarders(
        rootInternalName = JvmInternalName("kettle/sample/Greeter"),
        moduleInternalName = null,
        simpleName = NES("Greeter"),
    )

    @Test
    fun `a derived interface gets a dollar-suffixed static for each concrete member and none for an abstract one`(
        @TempDir tmp: Path,
    ) {
        writeClass(tmp, "kettle/sample/Greeter", greeterInterfaceBytes())
        writeSidecar(tmp, interfaceStaticForwardersSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        val facts = ClassFileFacts.read(tmp.resolve("kettle/sample/Greeter.class"))
        facts.shouldHaveMethod($$"hello$", "(Lkettle/sample/Greeter;IJ)Ljava/lang/String;")
        facts.shouldNotHaveMethod($$"name$", "(Lkettle/sample/Greeter;)Ljava/lang/String;")
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            val greeter = Class.forName("kettle.sample.Greeter", true, loader)
            val proxy = java.lang.reflect.Proxy
                .newProxyInstance(loader, arrayOf(greeter)) { _, _, _ -> null }
            greeter
                .getMethod($$"hello$", greeter, Int::class.javaPrimitiveType, Long::class.javaPrimitiveType)
                .invoke(null, proxy, 1, 2L) shouldEqual "hi"
        }
    }

    @Test
    fun `interface static forwarders run after the sibling spec that adds a member to the same interface`(
        @TempDir tmp: Path,
    ) {
        val defaultForwardSpec = RuntimeBackingSpec.DefaultForward(
            rootInternalName = JvmInternalName("kettle/sample/Greeter"),
            moduleInternalName = null,
            simpleName = NES("Greeter"),
            defaultForwarders = [
                RuntimeBackingSpec.DefaultForwarder(
                    name = NES("hello"),
                    descriptor = Descriptor("()Ljava/lang/String;"),
                    hostInternalName = JvmInternalName("kettle/sample/Greeter"),
                    defaultMethodDescriptor = Descriptor(
                        "(Lkettle/sample/Greeter;IJILjava/lang/Object;)Ljava/lang/String;",
                    ),
                    receiverSource = DefaultReceiverSource.ALOAD_THIS,
                    mask = 3,
                    droppedParamDescriptors = [Descriptor("I"), Descriptor("J")],
                ),
            ],
        )
        writeClass(
            tmp,
            "kettle/sample/Greeter",
            buildClass(
                "kettle/sample/Greeter",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.INTERFACE or AccessFlag.ABSTRACT,
                methods = [
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "name", "()Ljava/lang/String;"),
                    MethodSpec(
                        AccessFlag.PUBLIC or AccessFlag.STATIC,
                        $$"hello$default",
                        "(Lkettle/sample/Greeter;IJILjava/lang/Object;)Ljava/lang/String;",
                    ) {
                        visitLdcInsn("hi")
                        visitInsn(Opcode.ARETURN)
                    },
                ],
            ),
        )
        // The sidecar of the static forwarders sorts BEFORE the default-forward one here on purpose.
        Files.writeString(
            tmp.resolve("kettle/sample/Greeter.a.kettle-backing"),
            RuntimeBackingSpec.render(interfaceStaticForwardersSpec()),
        )
        Files.writeString(
            tmp.resolve("kettle/sample/Greeter.b.kettle-backing"),
            RuntimeBackingSpec.render(defaultForwardSpec),
        )

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        ClassFileFacts
            .read(tmp.resolve("kettle/sample/Greeter.class"))
            .shouldHaveMethod($$"hello$", "(Lkettle/sample/Greeter;)Ljava/lang/String;")
    }

    @Test
    fun `a legacy default-impls interface gets a dollar-suffixed static that calls the DefaultImpls body`(
        @TempDir tmp: Path,
    ) {
        writeClass(
            tmp,
            "kettle/sample/Greeter",
            buildClass(
                "kettle/sample/Greeter",
                "java/lang/Object",
                access = AccessFlag.PUBLIC or AccessFlag.INTERFACE or AccessFlag.ABSTRACT,
                methods = [
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "hello", "()Ljava/lang/String;"),
                    MethodSpec(AccessFlag.PUBLIC or AccessFlag.ABSTRACT, "name", "()Ljava/lang/String;"),
                ],
            ),
        )
        writeClass(
            tmp,
            $$"kettle/sample/Greeter$DefaultImpls",
            buildClass(
                $$"kettle/sample/Greeter$DefaultImpls",
                "java/lang/Object",
                methods = [
                    MethodSpec(
                        AccessFlag.PUBLIC or AccessFlag.STATIC,
                        "hello",
                        "(Lkettle/sample/Greeter;)Ljava/lang/String;",
                    ) {
                        visitLdcInsn("hi")
                        visitInsn(Opcode.ARETURN)
                    },
                ],
            ),
        )
        writeSidecar(tmp, interfaceStaticForwardersSpec())

        val report = RuntimeBackingPass.run(tmp)

        report.skipped.shouldBeEmpty()
        val facts = ClassFileFacts.read(tmp.resolve("kettle/sample/Greeter.class"))
        facts.shouldHaveMethod($$"hello$", "(Lkettle/sample/Greeter;)Ljava/lang/String;")
        facts.shouldNotHaveMethod($$"name$", "(Lkettle/sample/Greeter;)Ljava/lang/String;")
        urlClassLoaderOf([tmp], ClassLoader.getPlatformClassLoader()).use { loader ->
            val greeter = Class.forName("kettle.sample.Greeter", true, loader)
            val proxy = java.lang.reflect.Proxy
                .newProxyInstance(loader, arrayOf(greeter)) { _, _, _ -> null }
            greeter.getMethod($$"hello$", greeter).invoke(null, proxy) shouldEqual "hi"
        }
    }

    @Test
    fun `an interface static forwarders sidecar round-trips`() {
        val spec = interfaceStaticForwardersSpec()
        RuntimeBackingSpec.parse(RuntimeBackingSpec.render(spec)) shouldEqual spec
    }
}
