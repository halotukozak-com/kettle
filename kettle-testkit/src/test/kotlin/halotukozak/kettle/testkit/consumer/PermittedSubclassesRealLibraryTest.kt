package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.mapper.mapped
import halotukozak.kettle.metadata.MetadataModuleExtractor
import halotukozak.kettle.model.intermediate.KClassDecl
import halotukozak.kettle.model.intermediate.KModule
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.ints.shouldBeGreaterThanOrEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import java.io.File
import java.nio.file.Path

/**
 * Measures the `PermittedSubclasses`/`@Metadata` precedence rule on real, unmodified, published Kotlin
 * libraries: zero disagreements expected, since real kotlinc always emits both lists in agreement. Also
 * records each library's per-class-version coverage so the outcome is a real measurement, not an assumed one.
 */
class PermittedSubclassesRealLibraryTest {
    private data class WalkedClass(val decl: KClassDecl, val internalName: String)

    private fun walk(decl: KClassDecl, ownerInternalName: String?): List<WalkedClass> {
        val internalName = if (ownerInternalName != null) {
            $$"$$ownerInternalName$$${decl.simpleName}"
        } else if (decl.packageName == null) {
            decl.simpleName.toString()
        } else {
            "${decl.packageName.toString().replace('.', '/')}/${decl.simpleName}"
        }
        return listOf(WalkedClass(decl, internalName)) + decl.nested.flatMap { walk(it, internalName) }
    }

    private fun walkClasses(module: KModule): List<WalkedClass> = module.files.flatMap { file ->
        file.classes.flatMap {
            walk(it, null)
        }
    }

    private fun majorVersionOf(jar: Path, internalName: String): Int? =
        ZipFile(jar.toFile()).getBytes("$internalName.class")?.let { ClassReader(it).readShort(6).toInt() and 0xFFFF }

    private fun resolveFiles(property: String): List<Path> = (
        System.getProperty(property) ?: return []
    ).split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }

    /** One measured library: its main jar (extraction target) plus every other resolved jar (classpath). */
    private data class LibraryProbe(
        val label: String,
        val libJar: Path,
        val classpath: List<Path>,
    )

    private fun probeFor(
        property: String,
        label: String,
        mainJarPrefix: String,
    ): LibraryProbe? {
        val files = resolveFiles(property)
        if (files.isEmpty()) return null
        val libJar = withClue({ "expected exactly one $mainJarPrefix*.jar in $property, got: $files" }) {
            files.singleOrNull { it.fileName.toString().startsWith(mainJarPrefix) }.shouldNotBeNull()
        }
        return LibraryProbe(label, libJar, files.filterNot { it == libJar })
    }

    private fun measure(probe: LibraryProbe): String {
        val result = MetadataModuleExtractor.extractFrom(probe.libJar, probe.classpath)
        val walked = walkClasses(result.module)
        val sealed = walked.filter { it.decl.isSealed }
        val withAttribute = sealed.filter { it.decl.permittedSubclasses.isNotEmpty() }
        val maxMajor = sealed.mapNotNull { majorVersionOf(probe.libJar, it.internalName) }.maxOrNull() ?: 0

        val mapped = result.module.mapped()
        val disagreements = mapped.unsupported.count { it.reason.contains("PermittedSubclasses") }

        withClue(
            "expected zero PermittedSubclasses disagreements for ${probe.label}, got: " +
                mapped.unsupported.filter { it.reason.contains("PermittedSubclasses") },
        ) {
            disagreements shouldEqual 0
        }

        val line = "PERMITTED[${probe.label}]: sealed=${sealed.size} withAttribute=${withAttribute.size} " +
            "maxMajor=$maxMajor disagreements=$disagreements"
        println(line)
        return line
    }

    @Test
    fun `real published libraries measure zero PermittedSubclasses disagreements`() {
        val probes = listOfNotNull(
            probeFor("kettle.http4kJvm.files", "http4k-core", "http4k-core"),
            probeFor("kettle.okhttpJvm.files", "okhttp", "okhttp-jvm"),
            probeFor("kettle.kotlinxDatetimeJvm.files", "kotlinx-datetime", "kotlinx-datetime-jvm"),
            probeFor("kettle.arrowCore.files", "arrow-core", "arrow-core-jvm"),
        )
        probes.size shouldBeGreaterThanOrEqual 3

        val lines = probes.map(::measure)

        val totalWithAttribute = probes.sumOf { probe ->
            val result = MetadataModuleExtractor.extractFrom(probe.libJar, probe.classpath)
            walkClasses(result.module).count { it.decl.isSealed && it.decl.permittedSubclasses.isNotEmpty() }
        }
        withClue(
            "expected at least one real library to carry a non-empty PermittedSubclasses attribute " +
                "(measured: org/http4k/core/BodyMode.class is major version 65, JVM 17+ -- see evidence file); " +
                "got lines: $lines",
        ) {
            totalWithAttribute shouldBeGreaterThan 0
        }
    }
}
