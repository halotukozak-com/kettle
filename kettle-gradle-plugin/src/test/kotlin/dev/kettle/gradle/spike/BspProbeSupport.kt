package dev.kettle.gradle.spike

import java.io.File
import java.net.URI
import java.nio.charset.StandardCharsets
import java.nio.file.Path
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import java.util.zip.ZipFile

/** Whether a BSP-layer's reported classpath carries the ORIGINAL plain-Kotlin jar, the DERIVED
 *  (TASTY-carrying) jar, both, or neither. */
enum class SubstitutionVisibility { VISIBLE, NOT_VISIBLE, MIXED, ABSENT }

/**
 * Classifies [entries] (classpath-shaped strings -- `file:` URIs or plain paths) by whether the
 * ORIGINAL `kettle-dataenum-fixture-1.0.jar` or the DERIVED (TASTY-carrying) jar is present. The derived
 * jar is identified by CONTENT (its zip entries contain `kettle/dataenum/Money.class` and a `.tasty`
 * entry), never by its `<sha256>-<kettleVersion>-<scalaVersion>.jar` filename shape.
 */
fun classifyKettleSubstitution(entries: List<String>): SubstitutionVisibility {
    val paths = entries.asSequence().map(::normalizeClasspathEntry).toList()
    val original = paths.any { File(it).name == "kettle-dataenum-fixture-1.0.jar" }
    val derived = paths.any(::isDerivedJar)
    return when {
        derived && original -> SubstitutionVisibility.MIXED
        derived -> SubstitutionVisibility.VISIBLE
        original -> SubstitutionVisibility.NOT_VISIBLE
        else -> SubstitutionVisibility.ABSENT
    }
}

private fun normalizeClasspathEntry(entry: String): String =
    if (entry.startsWith("file:")) Path.of(URI(entry)).toString() else entry

private fun isDerivedJar(path: String): Boolean {
    val file = File(path)
    if (!file.isFile || !path.endsWith(".jar")) return false
    return ZipFile(file).use { zip ->
        val names = zip.stream().map { it.name }.toList()
        names.contains("kettle/dataenum/Money.class") && names.any { it.endsWith(".tasty") }
    }
}

/**
 * Every `file:`-URI or absolute path ending in `.jar` found in free text (sbt `show`/BSP JSON output),
 * de-duplicated, order preserved. No JSON library is on this test classpath -- lifting jar entries out of
 * free text by regex avoids adding one just to read a BSP response.
 */
fun jarUris(text: String): List<String> {
    val pattern = Regex("""(?:file:)?/[^\s",)\]]+\.jar""")
    return pattern
        .findAll(text)
        .map { it.value }
        .toList()
        .distinct()
}

/**
 * Speaks BSP JSON-RPC over a child process's stdin/stdout (LSP-style `Content-Length` framing). Used when
 * a build tool's own `show`/`inspect` surface cannot answer a BSP question directly and a real live BSP
 * session is the only way to observe what the tool's BSP server itself reports. `redirectErrorStream` is
 * deliberately `false` here (unlike every other launcher in this package) -- stderr text interleaved into
 * the framed stdout stream would corrupt `Content-Length` parsing, so stderr is drained on its own thread
 * instead.
 *
 * Every caller in this package drives the SAME session script over a [request]/[notify] sequence:
 * `build/initialize` -> `build/initialized` -> `workspace/buildTargets` -> `buildTarget/scalacOptions` for
 * the target under measurement, then [close]. The classpath this project's METALS-01 probes classify is
 * `buildTarget/scalacOptions`'s own `classpath` field on that final response.
 */
internal class BspStdioSession(builder: ProcessBuilder) : AutoCloseable {
    private val process = builder.redirectErrorStream(false).start()
    private val responses = LinkedBlockingQueue<String>()
    private val transcriptBuffer = StringBuilder()
    private val stderrBuffer = StringBuilder()

    val transcript: String @Synchronized get() = transcriptBuffer.toString()
    val stderr: String @Synchronized get() = stderrBuffer.toString()

    init {
        Thread(::pumpStdout, "bsp-stdio-stdout").apply {
            isDaemon = true
            start()
        }
        Thread(::pumpStderr, "bsp-stdio-stderr").apply {
            isDaemon = true
            start()
        }
    }

    private fun pumpStdout() {
        val input = process.inputStream
        while (true) {
            val contentLength = readHeaders(input) ?: return
            val body = readExactly(input, contentLength) ?: return
            responses.put(body)
            appendTranscript("<-- $body\n")
        }
    }

    /** Reads header lines up to the blank line terminator, returning `Content-Length`'s value, or `null`
     *  once the stream is exhausted (the process exited). */
    private fun readHeaders(input: java.io.InputStream): Int? {
        var contentLength: Int? = null
        while (true) {
            val line = readLine(input) ?: return null
            if (line.isEmpty()) return contentLength
            val match = Regex("""Content-Length:\s*(\d+)""").find(line)
            if (match != null) contentLength = match.groupValues[1].toInt()
        }
    }

    private fun readLine(input: java.io.InputStream): String? {
        val bytes = java.io.ByteArrayOutputStream()
        while (true) {
            val b = input.read()
            if (b == -1) return if (bytes.size() == 0) null else bytes.toString(Charsets.US_ASCII.name())
            if (b == '\n'.code) {
                val text = bytes.toString(Charsets.US_ASCII.name())
                return text.removeSuffix("\r")
            }
            bytes.write(b)
        }
    }

    private fun readExactly(input: java.io.InputStream, length: Int): String? {
        val buffer = ByteArray(length)
        var read = 0
        while (read < length) {
            val n = input.read(buffer, read, length - read)
            if (n == -1) return null
            read += n
        }
        return String(buffer, StandardCharsets.UTF_8)
    }

    private fun pumpStderr() {
        val reader = process.errorStream.bufferedReader()
        reader.lineSequence().forEach { line -> synchronized(stderrBuffer) { stderrBuffer.appendLine(line) } }
    }

    @Synchronized
    private fun appendTranscript(text: String) {
        transcriptBuffer.append(text)
    }

    private fun send(body: String) {
        val bytes = body.toByteArray(StandardCharsets.UTF_8)
        val frame = "Content-Length: ${bytes.size}\r\n\r\n"
        process.outputStream.write(frame.toByteArray(StandardCharsets.US_ASCII))
        process.outputStream.write(bytes)
        process.outputStream.flush()
        appendTranscript("--> $body\n")
    }

    /** Sends a request and blocks until a body whose `"id"` matches [id] and carries `"result"` or
     *  `"error"` arrives; unrelated notifications (`build/logMessage`, `build/taskStart`, ...) are drained
     *  and skipped. Throws (with the full [transcript]) if nothing matches within [timeoutMinutes]. */
    fun request(
        id: Int,
        method: String,
        paramsJson: String,
        timeoutMinutes: Long = 10,
    ): String {
        send("""{"jsonrpc":"2.0","id":$id,"method":"$method","params":$paramsJson}""")
        val idPattern = Regex(""""id"\s*:\s*$id\s*[,}]""")
        val deadline = System.nanoTime() + TimeUnit.MINUTES.toNanos(timeoutMinutes)
        while (System.nanoTime() < deadline) {
            val remaining = deadline - System.nanoTime()
            val body = responses.poll(remaining, TimeUnit.NANOSECONDS) ?: break
            if (idPattern.containsMatchIn(body) && (body.contains("\"result\"") || body.contains("\"error\""))) {
                return body
            }
        }
        error(
            "no response to $method (id=$id) within ${timeoutMinutes}m -- transcript:\n$transcript\n--- stderr ---\n$stderr",
        )
    }

    fun notify(method: String, paramsJson: String) {
        send("""{"jsonrpc":"2.0","method":"$method","params":$paramsJson}""")
    }

    /** Best-effort clean shutdown (`build/shutdown` + `build/exit`), then force-kills the process AND every
     *  descendant so a BSP server subprocess never outlives the test. */
    override fun close() {
        try {
            request(9999, "build/shutdown", "null", timeoutMinutes = 2)
            notify("build/exit", "null")
        } catch (_: Exception) {
            // best-effort -- the forced destroy below is the real guarantee.
        }
        process.waitFor(30, TimeUnit.SECONDS)
        process.descendants().forEach { it.destroyForcibly() }
        process.destroyForcibly()
    }
}
