package halotukozak.kettle.util

import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry

@JvmInline
value class ZipFile(private val underlying: java.util.zip.ZipFile) :
    AutoCloseable,
    Closeable by underlying {
    constructor(file: File) : this(java.util.zip.ZipFile(file))

    fun all(): ZipEntries = ZipEntries(underlying.entries().asSequence())

    fun getInputStream(entry: ZipEntry): InputStream = underlying.getInputStream(entry)

    fun getEntry(name: String): ZipEntry? = underlying.getEntry(name)

    fun getBytes(name: String): ByteArray? =
        underlying.getEntry(name)?.let { entry -> underlying.getInputStream(entry).use { it.readBytes() } }

    fun getBytes(entry: ZipEntry): ByteArray? = getBytes(entry.name)

    operator fun get(name: String): ZipEntry? = getEntry(name)

    fun classFiles(): ZipEntries = ZipEntries(files().filter { it.name.endsWith(".class") })

    fun tastyFiles(): ZipEntries = ZipEntries(files().filter { it.name.endsWith(".tasty") })

    fun directories(): ZipEntries = ZipEntries(all().filter { it.isDirectory })

    // we assume files are not directories
    fun files(): ZipEntries = ZipEntries(all().filter { !it.isDirectory })

    val names: Set<String> get() = all().map { it.name }.toSet()

    @JvmInline
    value class ZipEntries(private val underlying: Sequence<ZipEntry>) : Sequence<ZipEntry> by underlying {
        val names: Set<String> get() = underlying.map { it.name }.toSet()
    }
}
