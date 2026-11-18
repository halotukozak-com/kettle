package halotukozak.kettle.testkit

import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path

/** Kind of member a class file references via its constant pool, reached by executable code. */
enum class RefKind { METHOD, INTERFACE_METHOD, FIELD }

/** One member a class file REFERENCES (constant-pool Methodref/InterfaceMethodref/Fieldref reached by code). */
data class MemberRef(
    val kind: RefKind,
    val ownerInternalName: JvmInternalName,
    val name: NonEmptyString,
    val descriptor: Descriptor,
)

/** One member a class file DECLARES. [access] is the raw JVM access_flags value. */
class DeclaredMember(
    val name: NonEmptyString,
    val descriptor: Descriptor,
    val access: Int,
)

data class ClassFacts(
    val internalName: JvmInternalName,
    val superName: JvmInternalName?,
    val interfaces: List<JvmInternalName>,
    val access: Int,
    val methods: List<DeclaredMember>,
    val fields: List<DeclaredMember>,
) {
    fun hasMethod(name: NonEmptyString, descriptor: Descriptor): Boolean = methods.any {
        it.name == name && it.descriptor == descriptor
    }

    fun hasField(name: NonEmptyString, descriptor: Descriptor): Boolean = fields.any {
        it.name == name && it.descriptor == descriptor
    }

    /** name+descriptor pairs, e.g. `x()I`, `copy(II)Lkettle/gt/Point;` — for readable assertion messages. */
    val methodSignatures: List<String>
        get() = methods.map { "${it.name}${it.descriptor}" }.sorted()
}

/**
 * ASM-backed reader over real compiled `.class` files: declared members/interfaces, and outgoing member
 * references (the constant-pool Methodref/InterfaceMethodref/Fieldref entries a class's own code actually
 * reaches for). Replaces hand-rolled constant-pool walking (see `CompanionClassWriter`) with ASM for
 * test-only introspection.
 */
object ClassFileFacts {
    fun read(classFile: Path): ClassFacts = read(Files.readAllBytes(classFile))

    fun read(classBytes: ByteArray): ClassFacts {
        val reader = ClassReader(classBytes)
        var internalName = ""
        var superName: JvmInternalName? = null
        var interfaces: List<JvmInternalName> = []
        var classAccess = 0
        val methods = mutableListOf<DeclaredMember>()
        val fields = mutableListOf<DeclaredMember>()

        val visitor = object : ClassVisitor(Opcodes.ASM9) {
            override fun visit(
                version: Int,
                access: Int,
                name: String,
                signature: String?,
                superClassName: String?,
                interfaceNames: Array<out String>?,
            ) {
                internalName = name
                classAccess = access
                superName = superClassName?.let(::JvmInternalName)
                interfaces = interfaceNames?.map(::JvmInternalName).orEmpty()
            }

            override fun visitMethod(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                exceptions: Array<out String>?,
            ): MethodVisitor? {
                methods += DeclaredMember(NES(name), Descriptor(descriptor), access)
                return null
            }

            override fun visitField(
                access: Int,
                name: String,
                descriptor: String,
                signature: String?,
                value: Any?,
            ): FieldVisitor? {
                fields += DeclaredMember(NES(name), Descriptor(descriptor), access)
                return null
            }
        }
        reader.accept(visitor, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)

        return ClassFacts(
            internalName = JvmInternalName(internalName),
            superName = superName,
            interfaces = interfaces,
            access = classAccess,
            methods = methods.sortedWith(compareBy({ it.name }, { it.descriptor })),
            fields = fields.sortedWith(compareBy({ it.name }, { it.descriptor })),
        )
    }

    /** internalName -> facts for every `.class` under [rootDir], recursively. */
    fun readAll(rootDir: Path): Map<JvmInternalName, ClassFacts> =
        classFilesUnder(rootDir).map { read(it) }.associateBy { it.internalName }

    /**
     * Every member reference made by any `.class` under [rootDir] whose owner internal name starts with
     * [ownerPrefix]. Owners are internal names, so [ownerPrefix] is slash-separated, e.g. `kettle/sample/`.
     */
    fun referencesFrom(rootDir: Path, ownerPrefix: CharSequence): Set<MemberRef> = buildSet {
        for (file in classFilesUnder(rootDir)) {
            val bytes = Files.readAllBytes(file)
            val reader = ClassReader(bytes)
            val visitor = object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor = MemberRefMethodVisitor(ownerPrefix.toString(), this@buildSet)
            }
            reader.accept(visitor, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
        }
    }

    private fun classFilesUnder(rootDir: Path): List<Path> = Files.walk(rootDir).use { stream ->
        stream.filter { Files.isRegularFile(it) && it.toString().endsWith(".class") }.toList()
    }

    private class MemberRefMethodVisitor(private val ownerPrefix: String, private val sink: MutableSet<MemberRef>,) :
        MethodVisitor(Opcodes.ASM9) {
        override fun visitMethodInsn(
            opcode: Int,
            owner: String,
            insnName: String,
            insnDescriptor: String,
            isInterface: Boolean,
        ) {
            if (owner.startsWith(ownerPrefix)) {
                val kind = if (isInterface) RefKind.INTERFACE_METHOD else RefKind.METHOD
                sink += MemberRef(kind, JvmInternalName(owner), NES(insnName), Descriptor(insnDescriptor))
            }
        }

        override fun visitFieldInsn(
            opcode: Int,
            owner: String,
            insnName: String,
            insnDescriptor: String,
        ) {
            if (owner.startsWith(ownerPrefix)) {
                sink += MemberRef(RefKind.FIELD, JvmInternalName(owner), NES(insnName), Descriptor(insnDescriptor))
            }
        }
    }
}
