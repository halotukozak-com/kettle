package halotukozak.kettle.emitter.classfile

import java.nio.file.Files
import java.nio.file.Path

/**
 * The class files [RuntimeBackingPass] reads and rewrites during one run. [diskReads] and [diskWrites]
 * count how often a class file actually went to or came from disk.
 */
internal class ClassFileStore {
    var diskReads = 0
        private set
    var diskWrites = 0
        private set

    fun exists(path: Path): Boolean = Files.exists(path)

    fun read(path: Path): ByteArray {
        diskReads++
        return Files.readAllBytes(path)
    }

    fun write(path: Path, bytes: ByteArray) {
        diskWrites++
        Files.write(path, bytes)
    }

    /** Persists everything written so far; nothing is held back yet, so there is nothing to do. */
    fun flush() = Unit
}
