package dev.kettle.testkit

import dev.kettle.util.ZipFile
import java.nio.file.Path

internal fun classBytes(jar: Path, entry: String): ByteArray =
    ZipFile(jar.toFile()).getBytes(entry) ?: error("no entry '$entry' in $jar")
