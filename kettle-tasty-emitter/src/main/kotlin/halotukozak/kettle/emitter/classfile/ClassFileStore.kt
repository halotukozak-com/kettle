package halotukozak.kettle.emitter.classfile

import java.nio.file.Files
import java.nio.file.Path

/**
 * The class files [RuntimeBackingPass] reads and rewrites during one run, held in memory so that each file
 * is read from disk at most once and written to disk at most once. A [read] returns whatever was last
 * [write]n or read for that path, so a spec always sees the bytes the specs before it produced; [flush]
 * persists everything written. [diskReads] and [diskWrites] count the actual disk accesses.
 */
internal class ClassFileStore {
    private val bytesByPath = mutableMapOf<Path, ByteArray>()
    private val dirtyPaths = mutableSetOf<Path>()

    var diskReads = 0
        private set
    var diskWrites = 0
        private set

    fun exists(path: Path): Boolean = path.normalize() in bytesByPath || Files.exists(path)

    fun read(path: Path): ByteArray = bytesByPath.getOrPut(path.normalize()) {
        diskReads++
        Files.readAllBytes(path)
    }

    fun write(path: Path, bytes: ByteArray) {
        bytesByPath[path.normalize()] = bytes
        dirtyPaths.add(path.normalize())
    }

    /** Writes every class file changed since the last flush to disk, creating missing directories. */
    fun flush() {
        for (path in dirtyPaths) {
            Files.createDirectories(path.parent)
            Files.write(path, bytesByPath.getValue(path))
            diskWrites++
        }
        dirtyPaths.clear()
    }
}
