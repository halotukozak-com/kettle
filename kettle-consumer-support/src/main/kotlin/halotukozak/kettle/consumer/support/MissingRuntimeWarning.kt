package halotukozak.kettle.consumer.support

import halotukozak.kettle.util.ZipFile
import java.io.File

/**
 * A derived `suspend` declaration names a marker type from `kettle-runtime`. Without that artifact scalac fails on
 * any call whose overloads include such a declaration, with an error that does not name the artifact.
 */
public object MissingRuntimeWarning {
    private const val RUNTIME_MARKER_ENTRY = "halotukozak/kettle/runtime/CoroutineSuspended\$package.tasty"
    private const val MARKER_NAME = "CoroutineSuspended"

    /** The warning for a compile [classpath] that needs `kettle-runtime` and lacks it, or `null`. */
    @JvmStatic
    public fun of(classpath: List<File>, kettleVersion: String,): String? {
        val jars = classpath.filter { it.isFile && it.name.endsWith(".jar") }
        if (jars.any { jar -> ZipFile(jar).use { it.getEntry(RUNTIME_MARKER_ENTRY) != null } }) return null
        val needing = jars.filter(::namesMarker)
        if (needing.isEmpty()) return null
        return "Kettle: ${needing.joinToString { it.name }} declares suspend functions, but kettle-runtime is not " +
            "on the classpath. A call to one of them, or to an overload of the same name, does not compile. " +
            "Add com.halotukozak:kettle-runtime:$kettleVersion to your dependencies."
    }

    // Only jars built by kotlinc carry a .kotlin_module, so Scala libraries are never read.
    private fun namesMarker(jar: File): Boolean = ZipFile(jar).use { zip ->
        zip.files().any { it.name.endsWith(".kotlin_module") } &&
            zip.tastyFiles().any { MARKER_NAME in zip.getBytes(it).toString(Charsets.ISO_8859_1) }
    }
}
