package halotukozak.kettle.testkit.spike

import halotukozak.kettle.testkit.ScalaCompileResult
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.nulls.shouldNotBeNull
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.PrintStream
import java.io.PrintWriter
import java.lang.reflect.Method
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/** Whether each compile gets its own dotc `ContextBase`, or they all share one. */
internal enum class ContextStrategy { ISOLATED, REUSE }

/**
 * A second, self-contained real Scala 3 driver, used only to measure what happens when dotc's `ContextBase`
 * is allowed to outlive a single compilation.
 *
 * It deliberately shares nothing with [ScalaOracle] beyond the resolved classpath: that oracle is the entry
 * point for the whole acceptance suite, so this experiment builds its own classloader and its own driver
 * instances and is structurally unable to reach state any existing test depends on.
 *
 * The unit of reuse is the `ContextBase`, not the `Context`. `Driver.setup` opens with `rootCtx.fresh`
 * (Driver.scala:79), so every compile derives its own `Context` regardless; what survives is `Context.base`
 * and with it `base.definitions` — the entire symbol table. The seam that lets a caller supply that base is
 * `Driver.process(Array[String], Context)` (Driver.scala:205). The overload [ScalaOracle] calls instead does
 * `initCtx.fresh`, i.e. a brand-new `ContextBase` on every call.
 *
 * Two properties of [ContextStrategy.REUSE] a caller must plan around:
 *  - a shared `ContextBase` asserts it is only ever touched by its creating thread, so a reusing instance is
 *    thread-affine;
 *  - `ContextBase.settings` is a `val`, so every reused compile after the first reports `Option -d was
 *    updated` / `Option -classpath was updated`. That is inherent to the shared base, not a wiring defect,
 *    and it makes `-Werror` unusable under reuse.
 */
internal class ContextReuseOracle(private val strategy: ContextStrategy) : AutoCloseable {

    private val driverClass: Class<*> = loader.loadClass("dotty.tools.dotc.Driver")
    private val ctxClass: Class<*> = loader.loadClass($$"dotty.tools.dotc.core.Contexts$Context")
    private val contextBaseClass: Class<*> = loader.loadClass($$"dotty.tools.dotc.core.Contexts$ContextBase")
    private val reporterClass: Class<*> = loader.loadClass("dotty.tools.dotc.reporting.Reporter")
    private val consoleReporterClass: Class<*> = loader.loadClass("dotty.tools.dotc.reporting.ConsoleReporter")

    private val processMethod: Method = driverClass.getMethod("process", Array<String>::class.java, ctxClass)

    /** Held only for [ContextStrategy.REUSE]; both are recreated per compile under [ContextStrategy.ISOLATED]. */
    private var reusedBase: Any? = null
    private var reusedDriver: Any? = null
    private var closed = false

    /**
     * Compiles [sources] into [outDir], with [extraClasspath] appended to the oracle's own jars, through
     * this instance's [strategy]. Both strategies run the same code path and differ only in which
     * `ContextBase` reaches dotc.
     */
    fun compile(
        sources: Map<String, String>,
        outDir: Path,
        extraClasspath: List<Path> = [],
        options: List<String> = [],
    ): ScalaCompileResult {
        withClue({ "ContextReuseOracle($strategy) is closed" }) { closed.shouldBeFalse() }
        Files.createDirectories(outDir)
        val srcDir = Files.createTempDirectory("kettle-spike-src")
        val sourceFiles = sources.map { (name, text) ->
            val file = srcDir.resolve(name)
            Files.createDirectories(file.parent)
            Files.writeString(file, text)
            file.toAbsolutePath().toString()
        }
        val classpath = (ScalaOracle.classpathEntries + extraClasspath)
            .joinToString(File.pathSeparator) { it.toAbsolutePath().toString() }
        val args = (
            sourceFiles +
                listOf(
                    "-d",
                    outDir.toAbsolutePath().toString(),
                    "-classpath",
                    classpath,
                    "-color:never",
                ) + options
            ).toTypedArray()

        val captured = ByteArrayOutputStream()
        val originalContextLoader = Thread.currentThread().contextClassLoader
        val usedReporter: Any = try {
            PrintStream(captured, true, StandardCharsets.UTF_8).use { stream ->
                val writer = PrintWriter(stream, true)
                // Our own ConsoleReporter over an explicit PrintWriter: dotc's default reporter writes
                // through scala.Console, whose DynamicVariable has already snapshotted the real
                // System.out/err by the time any redirect here could take effect.
                val ourReporter = consoleReporterClass
                    .getDeclaredConstructor(
                        java.io.BufferedReader::class.java,
                        PrintWriter::class.java,
                        PrintWriter::class.java,
                    ).newInstance(defaultReader, writer, writer)
                Thread.currentThread().contextClassLoader = loader

                val base = contextBase()
                val initialCtx = contextBaseClass.getMethod("initialCtx").invoke(base)
                val freshCtx = ctxClass.getMethod("fresh").invoke(initialCtx)
                val setReporter = freshCtx.javaClass.methods.first {
                    it.name == "setReporter" && it.parameterCount == 1
                }
                // FreshContext.setReporter mutates and returns `this`; taking the return value when it is
                // non-null costs nothing and survives a signature change.
                val readyCtx = setReporter.invoke(freshCtx, ourReporter) ?: freshCtx
                withClue("dotc Driver.process(String[], Context) returned null") {
                    processMethod.invoke(driver(), args, readyCtx).shouldNotBeNull()
                }
            }
        } finally {
            Thread.currentThread().contextClassLoader = originalContextLoader
        }

        val hasErrors = reporterClass.getMethod("hasErrors").invoke(usedReporter) as Boolean
        val errorCount = reporterClass.getMethod("errorCount").invoke(usedReporter) as Int
        return ScalaCompileResult(
            success = !hasErrors,
            errorCount = errorCount,
            output = captured.toString(StandardCharsets.UTF_8),
            outDir = outDir,
        )
    }

    private fun contextBase(): Any = when (strategy) {
        ContextStrategy.ISOLATED -> newContextBase()
        ContextStrategy.REUSE -> reusedBase ?: newContextBase().also { reusedBase = it }
    }

    private fun driver(): Any = when (strategy) {
        ContextStrategy.ISOLATED -> newDriver()
        ContextStrategy.REUSE -> reusedDriver ?: newDriver().also { reusedDriver = it }
    }

    private fun newContextBase(): Any = contextBaseClass.getDeclaredConstructor().newInstance()

    private fun newDriver(): Any = driverClass.getDeclaredConstructor().newInstance()

    private val defaultReader: Any? by lazy {
        val module = loader
            .loadClass("dotty.tools.dotc.reporting.ConsoleReporter$")
            .getField("MODULE$")
            .get(null)
        module.javaClass.getMethod($$"$lessinit$greater$default$1").invoke(module)
    }

    /** Releases this instance's own dotc state. The shared [loader] is deliberately left open. */
    override fun close() {
        reusedBase = null
        reusedDriver = null
        closed = true
    }

    companion {
        /**
         * One loader per worker JVM, shared by every instance and never closed — exactly the lifetime
         * [ScalaOracle]'s own private loader has. Loading dotc a second time costs seconds, and a run of the
         * canary class builds a handful of oracles, so paying that per instance would dominate the very
         * timings this class exists to measure. Sharing it is safe: what is under test is the `ContextBase`
         * strategy, not dotc's class identity, and each instance still gets its own base.
         */
        private val loader: URLClassLoader by lazy {
            urlClassLoaderOf(ScalaOracle.classpathEntries, ClassLoader.getPlatformClassLoader())
        }
    }
}
