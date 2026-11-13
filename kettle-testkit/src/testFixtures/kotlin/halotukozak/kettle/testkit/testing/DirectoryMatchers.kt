package halotukozak.kettle.testkit.testing

import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import java.nio.file.Files
import java.nio.file.Path

private fun Path.regularFiles(): List<String> = if (!Files.exists(this)) {
    []
} else {
    Files.walk(this).use { paths ->
        paths.filter(Files::isRegularFile).map { relativize(it).toString() }.toList()
    }
}

/** The directory holds an entry at [relativePath]. A failure lists the regular files the directory does hold. */
fun containPath(relativePath: String): Matcher<Path> = Matcher { dir ->
    MatcherResult(
        Files.exists(dir.resolve(relativePath)),
        { "directory $dir should contain $relativePath but its files were: ${dir.regularFiles()}" },
        { "directory $dir should not contain $relativePath but it does" },
    )
}

/** Asserts the directory holds an entry at [relativePath]. */
@IgnorableReturnValue
infix fun Path.shouldContainPath(relativePath: String): Path = apply { this should containPath(relativePath) }
