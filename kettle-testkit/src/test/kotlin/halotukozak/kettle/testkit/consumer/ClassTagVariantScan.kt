package halotukozak.kettle.testkit.consumer

import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import org.objectweb.asm.Type
import java.nio.file.Path
import java.util.zip.ZipFile

/** Lists the `Facade.method` names of every ClassTag-taking variant a derived jar carries on its `$package$` facades. */
internal object ClassTagVariantScan {
    private const val CLASS_TAG = "Lscala/reflect/ClassTag;"

    fun variants(derivedJar: Path): List<String> = signatures(derivedJar).map { it.substringBefore(':') }.sorted()

    /** `Facade.method:descriptor` of every ClassTag-taking variant on the `$package$` facades of [derivedJar]. */
    fun signatures(derivedJar: Path): List<String> = ZipFile(derivedJar.toFile()).use { zip ->
        zip
            .entries()
            .asSequence()
            .filter { it.name.endsWith($$"$package$.class") }
            .flatMap { entry ->
                val found = mutableListOf<String>()
                val reader = zip.getInputStream(entry).use { ClassReader(it) }
                reader.accept(
                    object : ClassVisitor(Opcodes.ASM9) {
                        override fun visitMethod(
                            access: Int,
                            name: String,
                            descriptor: String,
                            signature: String?,
                            exceptions: Array<out String>?,
                        ): MethodVisitor? {
                            // A `$`-prefixed or synthetic method is a helper a variant calls, not public surface.
                            val public = !name.startsWith('$') && access and Opcodes.ACC_SYNTHETIC == 0
                            if (public && Type.getArgumentTypes(descriptor).lastOrNull()?.descriptor == CLASS_TAG) {
                                found += "${reader.className.substringAfterLast('/')}.$name:$descriptor"
                            }
                            return null
                        }
                    },
                    ClassReader.SKIP_CODE,
                )
                found
            }.sorted()
            .toList()
    }
}
