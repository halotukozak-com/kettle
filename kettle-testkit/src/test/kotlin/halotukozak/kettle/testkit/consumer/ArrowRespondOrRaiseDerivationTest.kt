package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.util.JvmTypes
import halotukozak.kettle.util.ZipFile
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import org.objectweb.asm.ClassReader
import org.objectweb.asm.ClassVisitor
import org.objectweb.asm.MethodVisitor
import org.objectweb.asm.Opcodes
import java.io.File
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * The published `respondOrRaise` of arrow-raise-ktor-server has two reified overloads. The one that only calls the
 * overload taking a `TypeInfo` derives as a delegation; the one that wraps the body in `withError` derives through
 * kotlinc's coroutine transformer. Both are emitted with their default bridges.
 */
class ArrowRespondOrRaiseDerivationTest {
    private val kettleRuntimeJar: Path = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    @Timeout(15, unit = TimeUnit.MINUTES)
    fun `the plain respondOrRaise and the errorResponse one derive as KType variants with their default bridge`(
        @TempDir tmp: Path,
    ) {
        val files = System
            .getProperty("kettle.arrowCensus.arrow-raise-ktor-server.files")
            .shouldNotBeNull()
            .split(File.pathSeparatorChar)
            .filter { it.isNotBlank() }
            .map { Path.of(it) }
        val jar = files.single { it.fileName.toString().startsWith("arrow-raise-ktor-server-jvm-") }
        val derived = DerivedJarAssembler
            .assemble(jar, files - jar + listOf(kettleRuntimeJar), tmp.resolve("work"), tmp.resolve("derived.jar"))

        val refused = derived.mapperUnsupported.filter { it.declarationName.toString().endsWith("respondOrRaise") }
        refused.shouldBeEmpty()
        derived.skipped.shouldBeEmpty()
        val facade = ZipFile(derived.jar.toFile()).use { zip ->
            zip.getBytes("arrow/raise/ktor/server/response/RespondOrRaise\$package\$.class").shouldNotBeNull()
        }
        val descriptors = kTypeDescriptors(facade)
        val transformedHelpers = descriptors.keys.filter {
            it.startsWith("respondOrRaise\$ktype\$") && it.endsWith("\$kettleState")
        }
        transformedHelpers.size shouldEqual 2
        descriptors.getValue("respondOrRaise\$default").size shouldEqual 2
    }

    private fun kTypeDescriptors(facade: ByteArray): Map<String, Set<String>> {
        val found = mutableMapOf<String, MutableSet<String>>()
        ClassReader(facade).accept(
            object : ClassVisitor(Opcodes.ASM9) {
                override fun visitMethod(
                    access: Int,
                    name: String,
                    descriptor: String,
                    signature: String?,
                    exceptions: Array<out String>?,
                ): MethodVisitor? {
                    if (descriptor.contains(JvmTypes.KTYPE_DESCRIPTOR.toString())) {
                        found.getOrPut(name) {
                            mutableSetOf()
                        } +=
                            descriptor
                    }
                    return null
                }
            },
            ClassReader.SKIP_CODE,
        )
        return found
    }
}
