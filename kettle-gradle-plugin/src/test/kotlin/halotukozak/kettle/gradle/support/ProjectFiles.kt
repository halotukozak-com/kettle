package halotukozak.kettle.gradle.support

import java.nio.file.Files
import java.nio.file.Path

internal fun writeFile(file: Path, content: String) {
    Files.createDirectories(file.parent)
    Files.writeString(file, content)
}
