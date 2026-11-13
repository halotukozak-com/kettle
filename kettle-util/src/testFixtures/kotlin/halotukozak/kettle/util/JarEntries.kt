package halotukozak.kettle.util

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Path

/** Reads one entry's raw bytes out of a jar at [jar], e.g. `"kettle/sample/Point.class"`. */
fun classBytesFromJar(jar: Path, entry: String): ByteArray =
    withClue({ "no entry '$entry' in $jar" }) { ZipFile(jar.toFile()).getBytes(entry).shouldNotBeNull() }
