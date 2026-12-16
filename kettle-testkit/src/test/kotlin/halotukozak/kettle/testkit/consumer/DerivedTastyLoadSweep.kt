package halotukozak.kettle.testkit.consumer

import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.util.urlClassLoaderOf
import io.kotest.assertions.withClue
import io.kotest.matchers.maps.shouldNotBeEmpty
import java.io.ByteArrayOutputStream
import java.io.PrintStream
import java.lang.reflect.InvocationTargetException
import java.lang.reflect.Method
import java.net.URLClassLoader
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path

/** One `.tasty` entry the REAL dotc TASTY reader could not load. `detail` never a bare boolean. */
internal data class TastyLoadFailure(
    val entry: String,
    val byteLength: Int,
    val detail: String,
)

/**
 * A whole-jar load sweep that feeds EVERY `.tasty` entry of a Kettle-derived jar,
 * one at a time, to the REAL dotc TASTY reader (`dotty.tools.dotc.core.tasty.TastyPrinter`), and returns
 * one [TastyLoadFailure] per entry that throws or whose reader output reports a broken/unreadable file.
 *
 * The reader is resolved reflectively inside a single [URLClassLoader] over [ScalaOracle.classpathEntries]
 * with the platform classloader as parent — the same isolation [ScalaOracle] itself uses, and for the same
 * reason (tasty-query drags a different scala3-library onto the test runtime classpath). This reader has
 * been confirmed to run successfully against a real Kettle-derived `.tasty` on Scala 3.8.4.
 *
 * If NO real dotc TASTY reader can be reached on the running matrix leg, [sweep] / [readerDescription]
 * throw `IllegalStateException` naming the Scala version and the reflection failure — a sweep that quietly
 * stops using a real reader is worse than a red one. Resolving a *different but real* dotc TASTY-reader
 * entry point on 3.3.8 is an EXPECTED, ACCEPTABLE adaptation, recorded in [readerDescription];
 * only genuine inability to reach ANY real dotc reader throws.
 *
 * Deliberately a class, one instance per consuming test class, closed when that class finishes. It must not
 * be hoisted back to an `object`: dotc does not reset its own JVM-static compiler state (interned names,
 * symbol and context caches) between reads, so a loader shared across test classes lets every `.tasty` file
 * any one class reads leak into what the next class observes.
 */
internal class DerivedTastyLoadSweep : AutoCloseable {
    private val readerLoader: URLClassLoader by lazy {
        urlClassLoaderOf(ScalaOracle.classpathEntries, ClassLoader.getPlatformClassLoader())
    }

    /** A resolved, real dotc TASTY reader: its human description + a call that returns the reader output. */
    private class Reader(val description: String, private val call: (Path) -> String) {
        fun read(file: Path): String = call(file)
    }

    private val reader: Reader by lazy { resolveReader() }

    /** The reflective entry point actually resolved on this matrix leg — quoted verbatim by the phase gate. */
    val readerDescription: String
        get() = reader.description

    /**
     * Runs the resolved real dotc TASTY reader over a single `.tasty` file, returning the printed output
     * verbatim. Lifted to internal (not private) so other consumer tests (e.g. `TargetNameSpikeTest`) reuse
     * this same reflective invocation mechanism rather than writing a second copy.
     */
    internal fun readTasty(file: Path): String = reader.read(file)

    /**
     * Feeds every `.tasty` entry of [jar] to the REAL dotc TASTY reader, one at a time, writing each into
     * `[tmp]/sweep/<entry>` first. Returns an empty list when every entry loads.
     *
     * A sweep over a jar with zero `.tasty` entries is itself a failure — it `require`s a non-empty entry
     * set so this bar can never go vacuously green.
     */
    fun sweep(jar: Path, tmp: Path): List<TastyLoadFailure> {
        val entries = DerivedTastyInspector.tastyEntries(jar)
        withClue({ "DerivedTastyLoadSweep over $jar found zero .tasty entries -- a vacuous sweep is a defect" }) {
            entries.shouldNotBeEmpty()
        }
        val sweepRoot = tmp.resolve("sweep")
        val failures = mutableListOf<TastyLoadFailure>()
        for ([entry, bytes] in entries) {
            val file = sweepRoot.resolve(entry)
            Files.createDirectories(file.parent)
            Files.write(file, bytes)

            val output: String
            try {
                output = reader.read(file)
            } catch (t: Throwable) {
                val cause = (t as? InvocationTargetException)?.cause ?: t
                failures += TastyLoadFailure(entry, bytes.size, "threw $cause")
                continue
            }
            val offendingLine = brokenReaderLine(output)
            if (offendingLine != null) {
                failures += TastyLoadFailure(entry, bytes.size, "reader output flagged: $offendingLine")
            }
        }
        return failures
    }

    private fun resolveReader(): Reader {
        val attempts = mutableListOf<String>()

        // Primary: dotty.tools.dotc.core.tasty.TastyPrinter -- static `main(String[])` forwarder.
        // Confirmed to run successfully on Scala 3.8.4.
        runCatching {
            val cls = readerLoader.loadClass("dotty.tools.dotc.core.tasty.TastyPrinter")
            val main = cls.getMethod("main", Array<String>::class.java)
            return Reader(
                "dotty.tools.dotc.core.tasty.TastyPrinter.main(String[]) [static forwarder] " +
                    "on scala ${ScalaOracle.scalaVersion}",
            ) { file -> invokeCapturing(main, null, file) }
        }.onFailure { attempts += "TastyPrinter.main(String[]) static: $it" }

        // Accepted adaptation: the same reader via its Scala module object.
        runCatching {
            val moduleClass = readerLoader.loadClass("dotty.tools.dotc.core.tasty.TastyPrinter$")
            val module = moduleClass.getField("MODULE$").get(null)
            val main = moduleClass.getMethod("main", Array<String>::class.java)
            return Reader(
                "dotty.tools.dotc.core.tasty.TastyPrinter$.main(String[]) [module object] " +
                    "on scala ${ScalaOracle.scalaVersion}",
            ) { file -> invokeCapturing(main, module, file) }
        }.onFailure { attempts += $$"TastyPrinter$.main(String[]) module: $$it" }

        throw IllegalStateException(
            "DerivedTastyLoadSweep could not resolve ANY real dotc TASTY reader on Scala " +
                "${ScalaOracle.scalaVersion}. Attempts:\n${attempts.joinToString("\n")}",
        )
    }

    /**
     * Invokes [method] (a dotc reader `main(String[])`) on [receiver] with a single `.tasty` file path,
     * capturing everything the reader writes to `System.out`/`System.err` into a [ByteArrayOutputStream]
     * for the duration of the call (restored in a `finally`) rather than dumping it to the build log.
     */
    private fun invokeCapturing(
        method: Method,
        receiver: Any?,
        file: Path,
    ): String {
        val captured = ByteArrayOutputStream()
        val stream = PrintStream(captured, true, StandardCharsets.UTF_8)
        val oldOut = System.out
        val oldErr = System.err
        System.setOut(stream)
        System.setErr(stream)
        try {
            method.invoke(receiver, arrayOf(file.toAbsolutePath().toString()))
        } finally {
            System.setOut(oldOut)
            System.setErr(oldErr)
            stream.flush()
        }
        return captured.toString(StandardCharsets.UTF_8)
    }

    /** Releases the reflective dotc classloader this instance owns, and the dotc state reachable through it. */
    override fun close() {
        readerLoader.close()
    }

    companion object {
        private val brokenMarkers = [
            "is broken",
            "MatchError",
            "UnpicklingError",
            "TASTy signature has wrong version",
        ]

        /** A line that is a qualified exception or error class (`java.lang.X: msg`), a `Caused by:`, or a stack frame. */
        private val exceptionLine =
            Regex(
                """^(?:Caused by: |Exception in thread "[^"]*" )?(?:[\w$]+\.)+[\w$]*(?:Exception|Error)\b.*|^at [\w.$<>]+\(.*|^Caused by: .*""",
            )

        /**
         * The first line of the reader's [output] that reports a broken or unreadable file, or null when it printed a
         * clean dump. A bare "Exception" substring does not count: the dump lists every name in the file, and members
         * such as `thrownException` are legitimate names.
         */
        internal fun brokenReaderLine(output: String): String? = output
            .lineSequence()
            .map(String::trim)
            .firstOrNull { line -> exceptionLine.matches(line) || brokenMarkers.any { it in line } }
    }
}
