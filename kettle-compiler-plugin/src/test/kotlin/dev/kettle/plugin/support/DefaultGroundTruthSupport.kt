package dev.kettle.plugin.support

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.FieldVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/** One class's declared members, read back from real, kotlinc-emitted bytecode via ASM. */
class ClassMembers(
    val methods: List<String>,
    val fields: List<String>,
    val staticMethods: List<String>,
) {
    /** Sorted `<init>` descriptors (the `"<init> "` prefix stripped). */
    val initDescriptors: List<String>
        get() = methods.filter { it.startsWith("<init> ") }.map { it.removePrefix("<init> ") }.sorted()
}

/**
 * Compiles [sources] with the real Kettle-attached kotlinc, asserts success, then reads back EVERY
 * `.class` file kotlinc wrote under [tmp]'s output directory with ASM (`SKIP_CODE or SKIP_DEBUG or
 * SKIP_FRAMES`), keyed by '/'-separated internal class name. Also returns the output directory so a
 * caller can load the real classes for reflective execution.
 */
fun compiledMembers(
    tmp: Path,
    vararg sources: Pair<String, String>,
): Pair<Path, Map<String, ClassMembers>> {
    val out = Files.createDirectories(tmp.resolve("classes"))
    val result = KettleCompilation.compile(
        *sources,
        workingDir = tmp.toFile(),
        outputDir = out.toFile(),
    )
    withClue("reference compile failed:\n" + result.messages) { result.success.shouldBeTrue() }

    val members = Files
        .walk(out)
        .use { paths -> paths.filter { it.name.endsWith(".class") }.toList() }
        .associate { classFile ->
            val methods = mutableListOf<String>()
            val fields = mutableListOf<String>()
            val staticMethods = mutableListOf<String>()
            var internalName = ""
            ClassReader(Files.readAllBytes(classFile)).accept(
                object : ClassVisitor(Opcodes.ASM9) {
                    override fun visit(
                        version: Int,
                        access: Int,
                        name: String,
                        signature: String?,
                        superName: String?,
                        interfaces: Array<out String>?,
                    ) {
                        internalName = name
                    }

                    override fun visitMethod(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        exceptions: Array<out String>?,
                    ): MethodVisitor? {
                        val entry = "$name $descriptor"
                        methods += entry
                        if (access and Opcodes.ACC_STATIC != 0) staticMethods += entry
                        return null
                    }

                    override fun visitField(
                        access: Int,
                        name: String,
                        descriptor: String,
                        signature: String?,
                        value: Any?,
                    ): FieldVisitor? {
                        fields += "$name $descriptor"
                        return null
                    }
                },
                ClassReader.SKIP_CODE or ClassReader.SKIP_DEBUG or ClassReader.SKIP_FRAMES,
            )
            internalName to ClassMembers(methods, fields, staticMethods)
        }
    return out to members
}

/** The mask bit for a defaulted parameter at 0-based value-parameter index `i` (receiver excluded) is `1 shl i`. */
fun maskFor(vararg droppedZeroBasedIndices: Int): Int = droppedZeroBasedIndices.sumOf { 1 shl it }
