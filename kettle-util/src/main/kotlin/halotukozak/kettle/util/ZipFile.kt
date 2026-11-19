package halotukozak.kettle.util

import java.io.Closeable
import java.io.File
import java.io.InputStream
import java.util.zip.ZipEntry

@JvmInline
public value class ZipFile(private val underlying: java.util.zip.ZipFile) :
    AutoCloseable,
    Closeable by underlying {
    public constructor(file: File) : this(java.util.zip.ZipFile(file))

    public fun all(): ZipEntries = ZipEntries(underlying.entries().asSequence())

    public fun getInputStream(entry: ZipEntry): InputStream = underlying.getInputStream(entry)

    public fun getEntry(name: String): ZipEntry? = underlying.getEntry(name)

    public fun getBytes(entry: ZipEntry): ByteArray = getInputStream(entry).use { it.readBytes() }

    public fun getBytes(name: String): ByteArray? = getEntry(name)?.let(::getBytes)

    public operator fun get(name: String): ZipEntry? = getEntry(name)

    public fun classFiles(): ZipEntries = ZipEntries(files().filter { it.name.endsWith(".class") })

    public fun tastyFiles(): ZipEntries = ZipEntries(files().filter { it.name.endsWith(".tasty") })

    internal fun directories(): ZipEntries = ZipEntries(all().filter { it.isDirectory })

    // we assume files are not directories
    public fun files(): ZipEntries = ZipEntries(all().filter { !it.isDirectory })

    public val names: Set<String> get() = all().map { it.name }.toSet()

    @JvmInline
    public value class ZipEntries(private val underlying: Sequence<ZipEntry>) : Sequence<ZipEntry> by underlying {
        public val names: Set<String> get() = underlying.map { it.name }.toSet()
    }
}
