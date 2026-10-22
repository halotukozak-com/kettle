package dev.kettle.plugin.support

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.io.path.outputStream

/**
 * Compiles [source] with a plain kctfork `KotlinCompilation` -- no `KettlePluginRegistrar` attached -- and
 * re-jars the output deterministically (sorted entry names, `ZipEntry.time = 0L`). This is the input the
 * metadata/derived-jar path derives from, exactly as a real published Kotlin jar would be, with no Kettle
 * registrar attached.
 */
internal fun compilePlainFixtureJar(
    tmp: Path,
    fileName: String,
    source: String,
    jarName: String = "plain-fixture.jar",
): Path {
    val compilation = KotlinCompilation().apply {
        sources = listOf(SourceFile.kotlin(fileName, source.trimIndent()))
        compilerPluginRegistrars = emptyList()
        applyStdlibClasspathOverride()
        messageOutputStream = ByteArrayOutputStream()
        workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
        jvmTarget = "21"
    }
    val result = compilation.compile()
    check(result.exitCode == KotlinCompilation.ExitCode.OK) {
        "plain fixture $fileName did not compile: ${result.messages}"
    }
    val classesDir = result.outputDirectory.toPath()
    val out = tmp.resolve(jarName)
    val names = Files.walk(classesDir).use { s ->
        s
            .filter { Files.isRegularFile(it) }
            .map { classesDir.relativize(it).toString().replace('\\', '/') }
            .sorted()
            .toList()
    }
    ZipOutputStream(BufferedOutputStream(out.outputStream())).use { zos ->
        for (name in names) {
            val entry = ZipEntry(name)
            entry.time = 0L
            zos.putNextEntry(entry)
            zos.write(Files.readAllBytes(classesDir.resolve(name)))
            zos.closeEntry()
        }
    }
    return out
}
