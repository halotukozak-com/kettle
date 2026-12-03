package halotukozak.kettle.testkit

import halotukozak.kettle.util.urlClassLoaderOf
import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.io.PrintWriter
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/** Outcome of one in-process Scala 3 compilation. */
class ScalaCompileResult(
    val success: Boolean,
    val errorCount: Int,
    val output: String,
    val outDir: Path,
)

/**
 * Tier-3 acceptance oracle: a real Scala 3 compiler (`dotty.tools.dotc.Driver`) invoked in-process,
 * but inside an isolated [URLClassLoader] whose parent is the platform classloader.
 *
 * Isolation is mandatory: tasty-query drags scala3-library 3.8.3 onto the test runtime classpath,
 * so without it the `-PscalaTestVersion=3.3.8` CI leg would not really exercise the LTS floor.
 */
object ScalaOracle {
    const val CLASSPATH_PROPERTY: String = "kettle.scalaOracle.classpath"
    const val VERSION_PROPERTY: String = "kettle.scalaOracle.version"

    val classpathEntries: List<Path> by lazy {
        val raw = System.getProperty(CLASSPATH_PROPERTY)
            ?: error(
                "System property $CLASSPATH_PROPERTY is not set. Run via Gradle: ./gradlew :kettle-testkit:test",
            )
        raw
            .split(File.pathSeparator)
            .asSequence()
            .filter { it.isNotBlank() }
            .map(Path::of)
            .toList()
    }

    val scalaVersion: String by lazy {
        System.getProperty(VERSION_PROPERTY)
            ?: error("System property $VERSION_PROPERTY is not set. Run via Gradle: ./gradlew :kettle-testkit:test")
    }

    val scala3CompilerJar: Path by lazy { requireJar("scala3-compiler_3") }

    val scala3LibraryJar: Path by lazy { requireJar("scala3-library_3") }

    private fun requireJar(prefix: String): Path =
        classpathEntries.firstOrNull { it.fileName.toString().startsWith(prefix) }
            ?: error("No jar starting with '$prefix' on the oracle classpath: $classpathEntries")

    private val loader: URLClassLoader by lazy {
        urlClassLoaderOf(classpathEntries, ClassLoader.getPlatformClassLoader())
    }

    /**
     * Compiles [sources] (file name to source text) into [outDir] with the isolated Scala 3 compiler.
     * [extraClasspath] is appended to the oracle's own jars on `-classpath` — this is how a consumer
     * file is compiled against previously emitted TASTY.
     */
    fun compile(
        sources: Map<String, String>,
        outDir: Path,
        extraClasspath: List<Path> = [],
        options: List<String> = [],
    ): ScalaCompileResult {
        Files.createDirectories(outDir)
        val srcDir = Files.createTempDirectory("kettle-scala-src")
        val sourceFiles = sources.map { [name, text] ->
            val file = srcDir.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text)
            file.toAbsolutePath().toString()
        }
        val classpath = (classpathEntries + extraClasspath)
            .joinToString(File.pathSeparator) { it.toAbsolutePath().toString() }
        val args = (
            sourceFiles + listOf(
                "-d",
                outDir.toAbsolutePath().toString(),
                "-classpath",
                classpath,
                "-color:never",
            ) + options
        ).toTypedArray()

        val driverClass = loader.loadClass("dotty.tools.dotc.Driver")
        val driver = driverClass.getDeclaredConstructor().newInstance()

        // Explicit process(String[], Reporter, CompilerCallback) overload — NOT the 1-arg
        // process(String[]) convenience method. The 1-arg form (and the 3-arg form's default
        // reporter) builds its ConsoleReporter with scala.Console.out/err, whose DynamicVariable
        // snapshots the real java.lang.System.out/err the first time the Console object is
        // initialized in this classloader (typically during Driver class loading, i.e. BEFORE
        // any redirect below takes effect). That makes the resulting ScalaCompileResult.output
        // permanently empty regardless of System.setOut/setErr. Passing our own ConsoleReporter,
        // built with an explicit PrintWriter over `captured`, sidesteps Console entirely.
        val processMethod = driverClass.methods.first { m ->
            m.name == "process" &&
                m.parameterCount == 3 &&
                m.parameterTypes[0] == Array<String>::class.java &&
                m.parameterTypes[1].name == "dotty.tools.dotc.reporting.Reporter"
        }

        val consoleReporterClass = loader.loadClass("dotty.tools.dotc.reporting.ConsoleReporter")
        val consoleReporterModule = loader
            .loadClass("dotty.tools.dotc.reporting.ConsoleReporter$")
            .getField("MODULE$")
            .get(null)
        val defaultReaderMethod = consoleReporterModule.javaClass.getMethod($$"$lessinit$greater$default$1")
        val defaultReader = defaultReaderMethod.invoke(consoleReporterModule)

        val captured = ByteArrayOutputStream()
        val originalContextLoader = Thread.currentThread().contextClassLoader
        val reporter: Any = try {
            PrintStream(captured, true, StandardCharsets.UTF_8).use { stream ->
                val writer = PrintWriter(stream, true)
                val ourReporter = consoleReporterClass
                    .getDeclaredConstructor(
                        BufferedReader::class.java,
                        PrintWriter::class.java,
                        PrintWriter::class.java,
                    ).newInstance(defaultReader, writer, writer)
                Thread.currentThread().contextClassLoader = loader
                processMethod.invoke(driver, args, ourReporter, null)
            } ?: error("dotc Driver.process returned null")
        } finally {
            Thread.currentThread().contextClassLoader = originalContextLoader
            srcDir.toFile().deleteRecursively()
        }

        val hasErrors = reporter.javaClass.getMethod("hasErrors").invoke(reporter) as Boolean
        val errorCount = reporter.javaClass.getMethod("errorCount").invoke(reporter) as Int
        return ScalaCompileResult(
            success = !hasErrors,
            errorCount = errorCount,
            output = captured.toString(StandardCharsets.UTF_8),
            outDir = outDir,
        )
    }

    /**
     * Loads a compiled Scala 3 `object` from [classpath] in a fresh isolated classloader and invokes a
     * zero-argument method on it. This is the "execute" half of the tier-3 round trip.
     */
    @IgnorableReturnValue
    fun invokeObjectMethod(
        classpath: List<Path>,
        objectFqn: String,
        methodName: String,
    ): Any? {
        val runLoader =
            urlClassLoaderOf((classpath + classpathEntries).distinct(), ClassLoader.getPlatformClassLoader())
        val originalContextLoader = Thread.currentThread().contextClassLoader
        return try {
            Thread.currentThread().contextClassLoader = runLoader
            val moduleClass = runLoader.loadClass("$objectFqn$")
            val module = moduleClass.getField("MODULE$").get(null)
            moduleClass.getMethod(methodName).invoke(module)
        } finally {
            Thread.currentThread().contextClassLoader = originalContextLoader
            runLoader.close()
        }
    }

    private val standardOutLock = Any()

    /**
     * Like [invokeObjectMethod], but returns what the method printed to standard output (line endings normalised to
     * `\n`) and ignores its return value. The run loader is fresh, so Scala's `Console` binds to the replaced
     * stream; the lock keeps two concurrent captures from swapping the global stream under each other.
     */
    fun invokeObjectMethodCapturingStdout(
        classpath: List<Path>,
        objectFqn: String,
        methodName: String,
    ): String = synchronized(standardOutLock) {
        val original = System.out
        val buffer = ByteArrayOutputStream()
        System.setOut(PrintStream(buffer, true, StandardCharsets.UTF_8))
        try {
            invokeObjectMethod(classpath, objectFqn, methodName)
        } finally {
            System.setOut(original)
        }
        buffer.toString(StandardCharsets.UTF_8).replace("\r\n", "\n")
    }
}
