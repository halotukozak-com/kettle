package halotukozak.kettle.emitter.coroutines

import java.io.Closeable
import java.net.JarURLConnection
import java.nio.file.Path
import java.util.jar.JarFile
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.isRegularFile
import kotlin.io.path.name

/**
 * Where kotlinc's coroutine transformer comes from for one derivation: the compiler jar the user's own class path
 * carries, else the compiler already loaded in this process (the compiler plugin runs inside it). The jar is never
 * bundled. It is opened on first use and closed with the source.
 */
internal class CoroutineTransformerSource(
    private val classpath: List<Path> = [],
    private val inProcess: () -> Path? = ::compilerJarInProcess,
) : Closeable {
    sealed interface Availability {
        class Available(val transformer: KotlincCoroutineTransformer) : Availability

        class Unavailable(val reason: String) : Availability
    }

    private val availability: Lazy<Availability> = lazy(::open)

    fun transformer(): Availability = availability.value

    override fun close() {
        if (availability.isInitialized()) (availability.value as? Availability.Available)?.transformer?.close()
    }

    private fun open(): Availability {
        val jar = compilerJarOnClasspath() ?: inProcess()
            ?: return Availability.Unavailable(MISSING_JAR)
        val version = versionOf(jar) ?: return Availability.Unavailable("${jar.name} states no Kotlin version")
        if (version.major != SUPPORTED_MAJOR || version.minor !in SUPPORTED_MINORS) {
            return Availability.Unavailable(
                "its adapter covers the Kotlin compiler lines 2.1 to 2.3, and ${jar.name} is ${version.major}.${version.minor}",
            )
        }
        val runtime = runtimeJar() ?: return Availability.Unavailable("the Kotlin standard library is not a file")
        return try {
            Availability.Available(KotlincCoroutineTransformer.open(jar, [runtime]))
        } catch (failure: ReflectiveOperationException) {
            Availability.Unavailable("kotlinc's coroutine transformer cannot be loaded from ${jar.name}: $failure")
        } catch (failure: LinkageError) {
            Availability.Unavailable("kotlinc's coroutine transformer cannot be loaded from ${jar.name}: $failure")
        }
    }

    private fun compilerJarOnClasspath(): Path? = classpath.firstOrNull(::isCompilerJar)

    private fun isCompilerJar(path: Path): Boolean =
        path.name.startsWith(COMPILER_JAR_PREFIX) && path.extension == "jar" && path.isRegularFile() &&
            JarFile(path.toFile()).use { it.manifest?.mainAttributes?.getValue(TITLE) in COMPILER_TITLES }

    private fun runtimeJar(): Path? = Unit::class.java.protectionDomain
        ?.codeSource
        ?.location
        ?.let { Path.of(it.toURI()) }
        ?.takeIf { it.exists() }

    private fun versionOf(jar: Path): CompilerVersion? = JarFile(jar.toFile()).use { file ->
        val text = file.manifest?.mainAttributes?.getValue(VERSION) ?: return null
        VERSION_PATTERN.find(text)?.destructured?.let { (major, minor) ->
            CompilerVersion(major.toInt(), minor.toInt())
        }
    }

    private data class CompilerVersion(val major: Int, val minor: Int)

    companion {
        /** The reason that is reported, whatever the host, when no compiler jar was found. */
        const val MISSING_JAR: String =
            "no kotlin-compiler-embeddable jar of the Kotlin version that compiled the input is on the class path"

        private const val SUPPORTED_MAJOR = 2
        private val SUPPORTED_MINORS = 1..3
        private const val COMPILER_JAR_PREFIX = "kotlin-compiler"
        private const val TITLE = "Implementation-Title"
        private const val VERSION = "Implementation-Version"
        private val COMPILER_TITLES = setOf("kotlin-compiler-embeddable", "kotlin-compiler")
        private val VERSION_PATTERN = Regex("""^(\d+)\.(\d+)""")
    }
}

private fun compilerJarInProcess(): Path? {
    val loaders = listOfNotNull(Thread.currentThread().contextClassLoader, ClassLoader.getSystemClassLoader())
    val resource = loaders.firstNotNullOfOrNull { it.getResource(COMPILER_PROBE) } ?: return null
    val connection = resource.openConnection() as? JarURLConnection ?: return null
    return Path.of(connection.jarFileURL.toURI()).takeIf { it.exists() }
}

private const val COMPILER_PROBE = "org/jetbrains/kotlin/codegen/ClassBuilder.class"
