package dev.kettle.testkit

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
    val ownerInternalName: String,
    val name: String,
    val descriptor: String,
)

/** One member a class file DECLARES. [access] is the raw JVM access_flags value. */
data class DeclaredMember(
    val name: String,
    val descriptor: String,
    val access: Int,
)

data class ClassFacts(
    val internalName: String,
    val superName: String?,
    val interfaces: List<String>,
    val access: Int,
    val methods: List<DeclaredMember>,
    val fields: List<DeclaredMember>,
) {
    fun hasMethod(
        name: String,
        descriptor: String,
    ): Boolean = methods.any { it.name == name && it.descriptor == descriptor }

    fun hasField(
        name: String,
        descriptor: String,
    ): Boolean = fields.any { it.name == name && it.descriptor == descriptor }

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
        var superName: String? = null
        var interfaces: List<String> = emptyList()
        var classAccess = 0
        val methods = mutableListOf<DeclaredMember>()
        val fields = mutableListOf<DeclaredMember>()

        val visitor =
            object : ClassVisitor(Opcodes.ASM9) {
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
                    superName = superClassName
                    interfaces = interfaceNames?.toList() ?: emptyList()
                }

                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    methods += DeclaredMember(name, descriptor, access)
                    return null
                }

                override fun visitField(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    value: Any?,
                ): FieldVisitor? {
                    fields += DeclaredMember(name, descriptor, access)
                    return null
                }
            }
        reader.accept(visitor, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)

        return ClassFacts(
            internalName = internalName,
            superName = superName,
            interfaces = interfaces,
            access = classAccess,
            methods = methods.sortedWith(compareBy({ it.name }, { it.descriptor })),
            fields = fields.sortedWith(compareBy({ it.name }, { it.descriptor })),
        )
    }

    /** internalName -> facts for every `.class` under [rootDir], recursively. */
    fun readAll(rootDir: Path): Map<String, ClassFacts> {
        val result = mutableMapOf<String, ClassFacts>()
        Files.walk(rootDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.toString().endsWith(".class") }
                .forEach { file ->
                    val facts = read(file)
                    result[facts.internalName] = facts
                }
        }
        return result
    }

    /**
     * Every member reference made by any `.class` under [rootDir] whose owner internal name starts with
     * [ownerPrefix]. Owners are internal names, so [ownerPrefix] is slash-separated, e.g. `kettle/sample/`.
     */
    fun referencesFrom(
        rootDir: Path,
        ownerPrefix: String,
    ): Set<MemberRef> {
        val refs = mutableSetOf<MemberRef>()
        Files.walk(rootDir).use { stream ->
            stream
                .filter { Files.isRegularFile(it) && it.toString().endsWith(".class") }
                .forEach { file ->
                    val bytes = Files.readAllBytes(file)
                    val reader = ClassReader(bytes)
                    val visitor =
                        object : ClassVisitor(Opcodes.ASM9) {
                            override fun visitMethod(
                                access: Int,
                                name: String,
                                descriptor: String,
                                signature: String?,
                                exceptions: Array<out String>?,
                            ): MethodVisitor =
                                object : MethodVisitor(Opcodes.ASM9) {
                                    override fun visitMethodInsn(
                                        opcode: Int,
                                        owner: String,
                                        insnName: String,
                                        insnDescriptor: String,
                                        isInterface: Boolean,
                                    ) {
                                        if (owner.startsWith(ownerPrefix)) {
                                            val kind = if (isInterface) RefKind.INTERFACE_METHOD else RefKind.METHOD
                                            refs += MemberRef(kind, owner, insnName, insnDescriptor)
                                        }
                                    }

                                    override fun visitFieldInsn(
                                        opcode: Int,
                                        owner: String,
                                        insnName: String,
                                        insnDescriptor: String,
                                    ) {
                                        if (owner.startsWith(ownerPrefix)) {
                                            refs += MemberRef(RefKind.FIELD, owner, insnName, insnDescriptor)
                                        }
                                    }
                                }
                        }
                    reader.accept(visitor, ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES)
                }
        }
        return refs
    }
}
