package halotukozak.kettle.plugin.support

import com.tschuchort.compiletesting.KotlinCompilation
import com.tschuchort.compiletesting.SourceFile
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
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
    extraArgs: List<String> = [],
): Path = compilePlainFixtureJar(tmp, [fileName to source], jarName, extraArgs)

/** Compiles several [sources] (file name to text) into one plain jar, as [compilePlainFixtureJar] does for one. */
internal fun compilePlainFixtureJar(
    tmp: Path,
    sources: List<Pair<String, String>>,
    jarName: String = "plain-fixture.jar",
    extraArgs: List<String> = [],
): Path {
    val fileNames = sources.map { (name, _) -> name }
    val compilation = KotlinCompilation().apply {
        this.sources = sources.map { (name, text) -> SourceFile.kotlin(name, text.trimIndent()) }
        compilerPluginRegistrars = []
        applyStdlibClasspathOverride()
        messageOutputStream = ByteArrayOutputStream()
        workingDir = Files.createDirectories(tmp.resolve("kctfork")).toFile()
        jvmTarget = "21"
        if (extraArgs.isNotEmpty()) kotlincArguments = kotlincArguments + extraArgs
    }
    val result = compilation.compile()
    withClue({ "plain fixture $fileNames did not compile: ${result.messages}" }) {
        result.exitCode shouldEqual KotlinCompilation.ExitCode.OK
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
