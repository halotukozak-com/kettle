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
        val line = CompilerLine.of(version.major, version.minor)
            ?: return Availability.Unavailable(
                "its adapters cover the Kotlin compiler lines ${CompilerLine.COVERED}, and ${jar.name} is " +
                    "${version.major}.${version.minor}",
            )
        val runtime = runtimeJar() ?: return Availability.Unavailable("the Kotlin standard library is not a file")
        val trove = if (line.needsTrove) troveJar() else null
        if (line.needsTrove && trove == null) {
            return Availability.Unavailable("${jar.name} needs trove4j, which is not on the class path")
        }
        return try {
            Availability.Available(KotlincCoroutineTransformer.open(jar, listOfNotNull(runtime, trove), line))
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

    private fun troveJar(): Path? = classpath.firstOrNull { it.name.startsWith(TROVE_JAR_PREFIX) && it.isRegularFile() }
        ?: jarOfResource(TROVE_PROBE)

    /**
     * The Kotlin standard library the compiler runs on. A derived standard library on the class path declares the same
     * classes with Scala parents, which kotlinc cannot run on, so a jar named `kotlin-stdlib` that is not derived wins over the first one.
     */
    private fun runtimeJar(): Path? {
        val loaders = listOfNotNull(Thread.currentThread().contextClassLoader, ClassLoader.getSystemClassLoader())
        val jars = loaders
            .flatMap { it.getResources(STDLIB_PROBE).toList() }
            .mapNotNull { (it.openConnection() as? JarURLConnection)?.jarFileURL?.toURI()?.let(Path::of) }
            .filter { it.exists() }
        return jars.firstOrNull { it.name.startsWith(STDLIB_JAR_PREFIX) && DERIVED_MARK !in it.name }
            ?: jars.firstOrNull()
            ?: Unit::class.java.protectionDomain
                ?.codeSource
                ?.location
                ?.let { Path.of(it.toURI()) }
                ?.takeIf { it.exists() }
    }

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

        private const val TROVE_JAR_PREFIX = "trove4j"
        private const val TROVE_PROBE = "gnu/trove/THashMap.class"
        private const val COMPILER_JAR_PREFIX = "kotlin-compiler"
        private const val TITLE = "Implementation-Title"
        private const val VERSION = "Implementation-Version"
        private val COMPILER_TITLES = setOf("kotlin-compiler-embeddable", "kotlin-compiler")
        private val VERSION_PATTERN = Regex("""^(\d+)\.(\d+)""")
    }
}

private fun compilerJarInProcess(): Path? = jarOfResource(COMPILER_PROBE)

private fun jarOfResource(name: String): Path? {
    val loaders = listOfNotNull(Thread.currentThread().contextClassLoader, ClassLoader.getSystemClassLoader())
    val resource = loaders.firstNotNullOfOrNull { it.getResource(name) } ?: return null
    val connection = resource.openConnection() as? JarURLConnection ?: return null
    return Path.of(connection.jarFileURL.toURI()).takeIf { it.exists() }
}

private const val STDLIB_PROBE = "kotlin/Unit.class"
private const val STDLIB_JAR_PREFIX = "kotlin-stdlib"
private const val DERIVED_MARK = "derived"
private const val COMPILER_PROBE = "org/jetbrains/kotlin/codegen/ClassBuilder.class"
