package dev.kettle.testkit

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/** Outcome of one in-process Scala 3 compilation. */
data class ScalaCompileResult(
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
            ?: error("System property $CLASSPATH_PROPERTY is not set. Run via Gradle: ./gradlew :kettle-testkit:test")
        raw.split(File.pathSeparator).filter { it.isNotBlank() }.map { Path.of(it) }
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
        URLClassLoader(
            classpathEntries.map { it.toUri().toURL() }.toTypedArray(),
            ClassLoader.getPlatformClassLoader(),
        )
    }

    /**
     * Compiles [sources] (file name to source text) into [outDir] with the isolated Scala 3 compiler.
     * [extraClasspath] is appended to the oracle's own jars on `-classpath` — this is how a consumer
     * file is compiled against previously emitted TASTY.
     */
    fun compile(
        sources: Map<String, String>,
        outDir: Path,
        extraClasspath: List<Path> = emptyList(),
        options: List<String> = emptyList(),
    ): ScalaCompileResult {
        Files.createDirectories(outDir)
        val srcDir = Files.createTempDirectory("kettle-scala-src")
        val sourceFiles = sources.map { (name, text) ->
            val file = srcDir.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text)
            file.toAbsolutePath().toString()
        }
        val classpath = (classpathEntries + extraClasspath)
            .joinToString(File.pathSeparator) { it.toAbsolutePath().toString() }
        val args = (
            sourceFiles + listOf(
                "-d", outDir.toAbsolutePath().toString(),
                "-classpath", classpath,
                "-color:never",
            ) + options
            ).toTypedArray()

        val driverClass = loader.loadClass("dotty.tools.dotc.Driver")
        val driver = driverClass.getDeclaredConstructor().newInstance()
        // Both 3.3.8 and 3.8.4 expose `process(String[]): Reporter`; the 3-arg overload is the fallback.
        val processMethod = driverClass.methods.firstOrNull { m ->
            m.name == "process" && m.parameterCount == 1 && m.parameterTypes[0] == Array<String>::class.java
        } ?: driverClass.methods.first { m ->
            m.name == "process" && m.parameterCount == 3 && m.parameterTypes[0] == Array<String>::class.java
        }

        val captured = ByteArrayOutputStream()
        val originalOut = System.out
        val originalErr = System.err
        val originalContextLoader = Thread.currentThread().contextClassLoader
        val reporter: Any = try {
            PrintStream(captured, true, StandardCharsets.UTF_8).use { stream ->
                System.setOut(stream)
                System.setErr(stream)
                Thread.currentThread().contextClassLoader = loader
                if (processMethod.parameterCount == 1) {
                    processMethod.invoke(driver, args)
                } else {
                    processMethod.invoke(driver, args, null, null)
                }
            } ?: error("dotc Driver.process returned null")
        } finally {
            System.setOut(originalOut)
            System.setErr(originalErr)
            Thread.currentThread().contextClassLoader = originalContextLoader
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
    fun invokeObjectMethod(classpath: List<Path>, objectFqn: String, methodName: String): Any? {
        val urls = (classpath + classpathEntries).map { it.toUri().toURL() }.distinct().toTypedArray()
        val runLoader = URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
        val originalContextLoader = Thread.currentThread().contextClassLoader
        return try {
            Thread.currentThread().contextClassLoader = runLoader
            val moduleClass = runLoader.loadClass(objectFqn + "$")
            val module = moduleClass.getField("MODULE$").get(null)
            moduleClass.getMethod(methodName).invoke(module)
        } finally {
            Thread.currentThread().contextClassLoader = originalContextLoader
            runLoader.close()
        }
    }
}
