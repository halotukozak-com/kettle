package halotukozak.kettle.metadata

import halotukozak.kettle.util.sha256
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import org.junit.jupiter.api.Test
import java.nio.file.Path

/**
 * The extraction result of real fixture jars is pinned by hash, so a change to how the extractor walks the
 * class entries cannot change the module or the diagnostics it produces.
 */
class ModuleExtractionScansTest {
    private fun render(result: MetadataExtractionResult): String = buildString {
        appendLine(result.module)
        for (d in result.diagnostics) appendLine("diagnostic ${d.subject} | ${d.reason} | ${d.location}")
    }

    private fun digestOf(target: Path): String =
        sha256(render(MetadataModuleExtractor.extractFrom(target, [kotlinStdlibJar])).toByteArray())

    @Test
    fun `extraction of the fixture jars is unchanged`() {
        val actual = mapOf(
            "core" to coreFixtureJar,
            "toy" to toyFixtureJar,
            "dataEnumSealed" to dataEnumSealedFixtureJar,
            "nested" to nestedClassifierFixtureJar,
            "reach" to reachFixtureJar,
        ).mapValues { (_, jar) -> digestOf(jar) }
        withClue(actual.toString()) { actual shouldEqual PINNED }
    }

    private companion object {
        val PINNED: Map<String, String> = mapOf(
            "core" to
                "710bc90afd75569f45c2cb0f7197a1821e3fbe4a28739f2e8ef945bf3919b814",
            "toy" to
                "711f82391dd3b93aec6199ba348a9471a708934f96ee238314e0efe306a50f83",
            "dataEnumSealed" to
                "45e15c2c562f6ebf7e007190a4a4932c7030fbc4dcc2fa12cc0e328d21cb7846",
            "nested" to
                "48c29f96e7e1bafe329d94a5ece37c8a54cf5cd97ed2bc3bc8e810c7a08e4426",
            "reach" to
                "e3c6c47de543427cf8943b511788119b7fd7bf3d35b4999aab2511123d6aef7d",
        )
    }
}
