package dev.kettle.util

import java.nio.file.Path

/** Reads one entry's raw bytes out of a jar at [jar], e.g. `"kettle/sample/Point.class"`. */
fun classBytesFromJar(jar: Path, entry: String): ByteArray =
    ZipFile(jar.toFile()).getBytes(entry) ?: error("no entry '$entry' in $jar")
