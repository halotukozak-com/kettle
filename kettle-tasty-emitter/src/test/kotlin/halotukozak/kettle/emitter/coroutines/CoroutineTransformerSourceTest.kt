package halotukozak.kettle.emitter.coroutines

import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import org.junit.jupiter.params.ParameterizedTest
import org.junit.jupiter.params.provider.MethodSource
import java.nio.file.Path
import java.util.jar.Attributes
import java.util.jar.JarOutputStream
import java.util.jar.Manifest
import kotlin.io.path.outputStream

class CoroutineTransformerSourceTest {
    @TempDir
    lateinit var directory: Path

    private fun jarOf(
        name: String,
        title: String,
        version: String
    ): Path {
        val manifest = Manifest().apply {
            mainAttributes[Attributes.Name.MANIFEST_VERSION] = "1.0"
            mainAttributes[Attributes.Name("Implementation-Title")] = title
            mainAttributes[Attributes.Name("Implementation-Version")] = version
        }
        val jar = directory.resolve(name)
        JarOutputStream(jar.outputStream(), manifest).close()
        return jar
    }

    private fun unavailableReason(source: CoroutineTransformerSource): String =
        when (val availability = source.transformer()) {
            is CoroutineTransformerSource.Availability.Unavailable -> availability.reason
            is CoroutineTransformerSource.Availability.Available -> error("the transformer is available")
        }

    @Test
    fun `a class path without the compiler names the artifact that is missing`() {
        val source = CoroutineTransformerSource([directory.resolve("kotlin-stdlib-2.1.21.jar")]) { null }

        unavailableReason(source) shouldEqual CoroutineTransformerSource.MISSING_JAR
        CoroutineTransformerSource.MISSING_JAR shouldContain "kotlin-compiler-embeddable"
    }

    @Test
    fun `a compiler of a line the adapter does not cover is refused with its version`() {
        for (version in ["1.8.22", "2.6.0", "3.0.0"]) {
            val jar =
                jarOf("kotlin-compiler-embeddable-$version.jar", "kotlin-compiler-embeddable", "$version-release-1")

            val reason = unavailableReason(CoroutineTransformerSource([jar]) { null })

            reason shouldContain "1.9 to 2.0, 2.1 to 2.3, 2.4 to 2.5"
            reason shouldContain version.substringBeforeLast('.')
        }
    }

    @Test
    fun `a jar named like the compiler but titled otherwise is not taken for it`() {
        val jar = jarOf("kotlin-compiler-runner-2.1.21.jar", "kotlin-compiler-runner", "2.1.21")

        unavailableReason(CoroutineTransformerSource([jar]) { null }) shouldEqual CoroutineTransformerSource.MISSING_JAR
    }

    @ParameterizedTest
    @MethodSource("versions")
    fun `the real compiler of every covered line opens`(version: String) {
        CoroutineCompilers.source(version).use { source ->
            (source.transformer() is CoroutineTransformerSource.Availability.Available) shouldEqual true
        }
    }

    @Test
    fun `the 1_9 compiler without trove4j is refused with the missing jar named`() {
        val jar = CoroutineCompilers.byVersion.getValue("1.9.25").first()

        CoroutineTransformerSource([jar]) { null }.use { source ->
            unavailableReason(source) shouldContain "trove4j"
        }
    }

    @Test
    fun `the compiler loaded in the process is used when the class path holds none`() {
        val jar = CoroutineCompilers.byVersion.getValue("2.1.21").first()

        CoroutineTransformerSource([]) { jar }.use { source ->
            (source.transformer() is CoroutineTransformerSource.Availability.Available) shouldEqual true
        }
    }

    companion {
        fun versions(): List<String> = CoroutineCompilers.versions()
    }
}
