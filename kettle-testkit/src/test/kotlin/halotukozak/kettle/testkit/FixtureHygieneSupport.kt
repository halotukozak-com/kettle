package halotukozak.kettle.testkit

import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Path

internal fun classBytes(jar: Path, entry: String): ByteArray =
    withClue("no entry '$entry' in $jar") { ZipFile(jar.toFile()).getBytes(entry).shouldNotBeNull() }
