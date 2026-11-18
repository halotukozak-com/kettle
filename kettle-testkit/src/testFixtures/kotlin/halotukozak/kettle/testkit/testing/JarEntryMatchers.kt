package halotukozak.kettle.testkit.testing

import halotukozak.kettle.util.JvmInternalName
import io.kotest.matchers.Matcher
import io.kotest.matchers.MatcherResult
import io.kotest.matchers.should
import java.nio.file.Path
import java.util.zip.ZipFile

/** The jar holds a `<internalName>.class` entry. */
fun containClassEntry(internalName: JvmInternalName): Matcher<Path> = Matcher { jar ->
    val present = ZipFile(jar.toFile()).use { it.getEntry("$internalName.class") != null }
    MatcherResult(
        present,
        { "jar $jar should contain the class entry $internalName.class but does not" },
        { "jar $jar should not contain the class entry $internalName.class but does" },
    )
}

/** Asserts the jar holds a `<internalName>.class` entry. */
@IgnorableReturnValue
infix fun Path.shouldContainClassEntry(internalName: JvmInternalName): Path =
    apply { this should containClassEntry(internalName) }
