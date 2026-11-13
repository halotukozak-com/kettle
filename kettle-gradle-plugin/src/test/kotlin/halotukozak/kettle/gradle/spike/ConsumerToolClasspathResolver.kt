package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.ciMirrorArgs
import io.kotest.assertions.withClue
import io.kotest.matchers.paths.shouldBeADirectory
import io.kotest.matchers.paths.shouldBeAFile
import org.gradle.testkit.runner.GradleRunner
import java.nio.file.Files
import java.nio.file.Path

/**
 * Resolves `com.halotukozak:kettle-consumer` and its full transitive closure from the build-local Maven repo,
 * by writing a throwaway single-project build into [workDir] and running it with GradleRunner. The
 * resolution therefore happens while the test JVM is running -- the moment at which the snapshot the
 * surrounding build publishes actually exists on disk.
 *
 * A resolution failure surfaces as GradleRunner's own exception: there is deliberately no fallback to a
 * directory listing, which would return only the published `com.halotukozak` jars and silently drop asm,
 * kotlin-metadata-jvm, kotlin-stdlib and the Scala jars.
 */
internal object ConsumerToolClasspathResolver {
    fun resolve(
        workDir: Path,
        kettleTestRepo: Path,
        kettleVersion: String,
    ): List<Path> {
        withClue({ "kettle.testRepo does not name an existing directory: $kettleTestRepo" }) {
            kettleTestRepo.shouldBeADirectory()
        }
        Files.createDirectories(workDir)
        Files.writeString(
            workDir.resolve("settings.gradle.kts"),
            "rootProject.name = \"kettle-tool-classpath-probe\"\n",
        )
        Files.writeString(workDir.resolve("build.gradle.kts"), buildScript(kettleTestRepo, kettleVersion))

        GradleRunner
            .create()
            .withProjectDir(workDir.toFile())
            .withArguments(*ciMirrorArgs, "writeToolCp")
            .forwardOutput()
            .build()

        val classpathFile = workDir.resolve("build").resolve(OUTPUT_FILE)
        withClue({ "the probe build reported success but wrote no $OUTPUT_FILE in $workDir" }) {
            classpathFile.shouldBeAFile()
        }
        return Files
            .readAllLines(classpathFile)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { Path.of(it) }
    }

    private const val OUTPUT_FILE = "tool-classpath.txt"

    private fun buildScript(kettleTestRepo: Path, kettleVersion: String): String = """
        repositories {
            mavenCentral()
            maven { url = uri("${kettleTestRepo.toUri()}") }
        }

        val tool = configurations.create("tool") {
            isCanBeConsumed = false
            isCanBeResolved = true
        }

        dependencies { add("tool", "com.halotukozak:kettle-consumer:$kettleVersion") }

        tasks.register("writeToolCp") {
            val cp = tool.incoming.files
            val out = layout.buildDirectory.file("$OUTPUT_FILE")
            outputs.file(out)
            doLast { out.get().asFile.writeText(cp.files.joinToString("\n") { it.absolutePath }) }
        }
        """.trimIndent() + "\n"
}
