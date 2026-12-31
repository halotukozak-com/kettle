package halotukozak.kettle.emitter.coroutines

import java.nio.file.Path

/** One real compiler jar of every Kotlin line the transformer covers, with what that compiler needs beside it. */
internal object CoroutineCompilers {
    private val files: List<Path> = System
        .getProperty("kettle.coroutineCompilers")
        .split(java.io.File.pathSeparator)
        .map(Path::of)

    /** Compiler version (as in its jar name) to the class path that holds that compiler. */
    val byVersion: Map<String, List<Path>> = files
        .filter { it.fileName.toString().startsWith("kotlin-compiler-embeddable-") }
        .associate { jar ->
            val version = jar.fileName
                .toString()
                .removePrefix("kotlin-compiler-embeddable-")
                .removeSuffix(".jar")
            version to listOf(jar) + files.filter { it.fileName.toString().startsWith("trove4j") }
        }

    fun versions(): List<String> = byVersion.keys.toList()

    fun source(version: String): CoroutineTransformerSource = CoroutineTransformerSource(byVersion.getValue(version))
}
