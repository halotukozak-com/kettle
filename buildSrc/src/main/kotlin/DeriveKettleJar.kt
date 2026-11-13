import org.gradle.api.DefaultTask
import org.gradle.api.file.ConfigurableFileCollection
import org.gradle.api.file.RegularFileProperty
import org.gradle.api.provider.Property
import org.gradle.api.tasks.CacheableTask
import org.gradle.api.tasks.Classpath
import org.gradle.api.tasks.InputFiles
import org.gradle.api.tasks.Nested
import org.gradle.api.tasks.OutputFile
import org.gradle.api.tasks.PathSensitive
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskAction
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.process.ExecOperations
import java.io.ByteArrayOutputStream
import javax.inject.Inject

/**
 * Derives TASTY for a WHOLE real jar through the unmodified `halotukozak.kettle.consumer.ConsumerMain`
 * (`ConsumerMain <plainJar> <outJar> [<classpathRoot> ...]`) -- shared by `kettle-runtime`'s own
 * `deriveStdlibJar` (the real `kotlin-stdlib` jar) and `kettle-coroutines-runtime`'s own
 * `deriveCoroutinesJar` (the real `kotlinx-coroutines-core-jvm` jar).
 */
@CacheableTask
abstract class DeriveKettleJar
    @Inject
    constructor(private val exec: ExecOperations) : DefaultTask() {
        @get:InputFiles
        @get:PathSensitive(PathSensitivity.NAME_ONLY)
        abstract val sourceJar: ConfigurableFileCollection

        @get:Classpath
        abstract val toolClasspath: ConfigurableFileCollection

        @get:Classpath
        abstract val classpathRoots: ConfigurableFileCollection

        @get:Nested
        abstract val launcher: Property<JavaLauncher>

        @get:OutputFile
        abstract val derivedJar: RegularFileProperty

        @get:OutputFile
        abstract val report: RegularFileProperty

        @TaskAction
        fun derive() {
            val out = derivedJar.get().asFile
            out.parentFile.mkdirs()
            val buffer = ByteArrayOutputStream()
            exec.javaexec {
                executable = launcher
                    .get()
                    .executablePath.asFile.absolutePath
                classpath(toolClasspath)
                mainClass.set("halotukozak.kettle.consumer.ConsumerMain")
                args = listOf(sourceJar.singleFile.absolutePath, out.absolutePath) +
                    classpathRoots.files.map { f -> f.absolutePath }
                standardOutput = buffer
            }
            val output = buffer.toString(Charsets.UTF_8)
            print(output)

            val reportFile = report.get().asFile
            reportFile.parentFile.mkdirs()
            reportFile.writeText(output)
        }
    }
