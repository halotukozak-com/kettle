package dev.kettle.testkit.consumer

import dev.kettle.testkit.ConsumerJarOracle
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.net.URLClassLoader
import java.nio.file.Path
import java.util.concurrent.TimeUnit
import java.util.jar.JarFile

/**
 * Kettle's whole-jar stdlib derivation must produce a jar whose every class links on a real JVM, and a
 * real Scala caller must be able to use a derived collection through its supertype, not only through its
 * own declared type.
 */
class DerivedStdlibSelfConsistencyTest {
    private val derivedStdlibJar: Path = run {
        val candidates = System
            .getProperty("java.class.path")
            .orEmpty()
            .split(File.pathSeparator)
            .filter { it.isNotBlank() }
            .map { Path.of(it) }
            .filter { it.fileName.toString().startsWith("kotlin-stdlib") }
        candidates.singleOrNull { it.fileName.toString() == "kotlin-stdlib-derived.jar" }
            ?: error(
                "expected exactly one kotlin-stdlib-derived.jar on java.class.path, " +
                    "found kotlin-stdlib* entries: $candidates",
            )
    }

    /** Every `*.class` entry name in [jar], in `Class.forName`-ready dotted form, skipping `META-INF/` and
     *  `module-info.class`. */
    private fun classNamesOf(jar: Path): List<String> = JarFile(jar.toFile()).use { jarFile ->
        jarFile
            .entries()
            .asSequence()
            .map { it.name }
            .filter { it.endsWith(".class") && !it.startsWith("META-INF/") && it != "module-info.class" }
            .map { it.removeSuffix(".class").replace('/', '.') }
            .toList()
    }

    /** One failed [Class.forName] load: the class name, the exception's own simple name, and its message. */
    private data class LoadFailure(
        val className: String,
        val exceptionType: String,
        val message: String?
    )

    /** Loads (verify-only, `initialize = false`) every class of [jar] in an isolated
     *  `URLClassLoader([jar] + [ScalaOracle.classpathEntries], platform)` -- the Scala library jars must be
     *  on the loader too, or Kettle-authored `scala.reflect.Enum`/`scala.deriving.Mirror` references
     *  surface as unrelated `NoClassDefFoundError`s that would hide the real linkage failures this scan
     *  looks for. */
    private fun loadScan(jar: Path): List<LoadFailure> {
        val classNames = classNamesOf(jar)
        val urls = (listOf(jar) + ScalaOracle.classpathEntries).map { it.toUri().toURL() }.toTypedArray()
        val loader = URLClassLoader(urls, ClassLoader.getPlatformClassLoader())
        val failures = mutableListOf<LoadFailure>()
        for (className in classNames) {
            try {
                Class.forName(className, false, loader)
            } catch (t: Throwable) {
                failures += LoadFailure(className, t::class.simpleName ?: t.javaClass.name, t.message)
            }
        }
        println("[DerivedStdlibSelfConsistencyTest] $jar: classes=${classNames.size} failures=${failures.size}")
        failures.forEach { println("  ${it.className}: ${it.exceptionType}: ${it.message}") }
        return failures
    }

    @Test
    fun `every class in the derived stdlib jar loads without a linkage error`() {
        val failures = loadScan(derivedStdlibJar)
        assertTrue(failures.isEmpty(), "linkage failures in $derivedStdlibJar: $failures")
    }

    @Test
    fun `the real stdlib jar loads cleanly under the same scan`() {
        val failures = loadScan(ConsumerJarOracle.kotlinStdlibJar)
        assertTrue(failures.isEmpty(), "linkage failures in ${ConsumerJarOracle.kotlinStdlibJar} (control): $failures")
    }

    @Test
    @Timeout(value = 10, unit = TimeUnit.MINUTES)
    fun `a Scala consumer mutates a derived ArrayDeque through its AbstractMutableList supertype`(
        @TempDir outDir: Path,
    ) {
        val source = mapOf(
            "ArrayDequeThroughSupertype.scala" to $$"""
                package kettle.consumer.stdlibpair

                import kotlin.collections.{AbstractMutableList, ArrayDeque}

                object ArrayDequeThroughSupertype {
                  def run(): String = {
                    val deque = new ArrayDeque[String]()
                    val list: AbstractMutableList[String] = deque
                    list.add("a")
                    list.add("b")
                    list.add("c")
                    list.remove("b")
                    list.add(0, "z")
                    val sb = new java.lang.StringBuilder
                    var i = 0
                    while (i < list.size) { sb.append(list.get(i)); i += 1 }
                    s"${list.size}:$sb"
                  }
                }
            """.trimIndent(),
        )

        val compileResult = ConsumerJarOracle.compileAgainst(source, outDir, [derivedStdlibJar])
        println("[DerivedStdlibSelfConsistencyTest] S1 compile output:\n${compileResult.output}")
        assertTrue(
            compileResult.success,
            "compile failed (errorCount=${compileResult.errorCount}):\n${compileResult.output}",
        )

        val result = ScalaOracle.invokeObjectMethod(
            [outDir, derivedStdlibJar],
            "kettle.consumer.stdlibpair.ArrayDequeThroughSupertype",
            "run",
        )
        assertEquals("3:zac", result)
    }
}
