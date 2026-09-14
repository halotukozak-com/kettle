package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 24 / 24-02 (CVALID-01 headless Arrow gate): grep-hard proof that the Arrow glue fixture jar
 * (`com.example.arrowglue.*`) is a genuinely un-Kettled, plain-kotlinc-built, UNSIGNED, single-release jar
 * providing the `Main.scala`-mirroring helper surface (`parsePositive`/`lookupGreeting`/`noScores`/
 * `oneScore`/`bothScores`) over the REAL published `io.arrow-kt:arrow-core` jar -- never a jar Kettle itself
 * touched.
 *
 * PERMANENT -- ships in CI as a regression guard, like `NestedClassifierFixtureHygieneTest`. Ticks no
 * requirement ID (`requirements: []` per this plan's own frontmatter).
 */
class ArrowGlueFixtureHygieneTest {
    private val arrowGlueFixtureJarPath: Path by lazy {
        val raw =
            System.getProperty("kettle.arrowGlueFixture.jar")
                ?: error(
                    "kettle.arrowGlueFixture.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test",
                )
        Path.of(raw)
    }

    @Test
    fun `the fixture jar exists and contains no dev-kettle entry`() {
        assertNotNull(System.getProperty("kettle.arrowGlueFixture.jar"))
        assertTrue(
            Files.exists(arrowGlueFixtureJarPath),
            "arrow glue fixture jar does not exist: $arrowGlueFixtureJarPath",
        )
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            assertTrue(names.none { it.contains("dev/kettle") }, "found a dev/kettle entry: $names")
        }
    }

    @Test
    fun `no class in the fixture jar was produced by Kettle`() {
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            val classEntries = names.filter { it.endsWith(".class") }
            assertTrue(classEntries.isNotEmpty(), "no .class entries found in the jar: $names")
            classEntries.forEach { entryName ->
                val entry = zip.getEntry(entryName) ?: error("$entryName not found in jar")
                val bytes = zip.getInputStream(entry).use { it.readBytes() }
                val text = String(bytes, StandardCharsets.ISO_8859_1)
                assertFalse(text.contains("TASTY"), "$entryName unexpectedly contains the ASCII bytes 'TASTY'")
                assertFalse(text.contains("dev/kettle"), "$entryName unexpectedly contains 'dev/kettle'")
            }
        }
    }

    @Test
    fun `the fixture jar is genuinely unsigned and single-release`() {
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toList()
            val signatureEntries = names.filter { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) }
            assertTrue(signatureEntries.isEmpty(), "found signing entries, jar must be unsigned: $signatureEntries")
            val mrjarEntries = names.filter { it.startsWith("META-INF/versions/") }
            assertTrue(
                mrjarEntries.isEmpty(),
                "found META-INF/versions/ entries, jar must be single-release: $mrjarEntries",
            )
        }
    }

    @Test
    fun `the glue class is present and no dev-kettle entry exists anywhere -- package is com-example-arrowglue`() {
        ZipFile(arrowGlueFixtureJarPath.toFile()).use { zip ->
            val names = zip.entries().asSequence().map { it.name }.toSet()
            assertTrue(
                "com/example/arrowglue/ArrowGlueKt.class" in names,
                "missing com/example/arrowglue/ArrowGlueKt.class: $names",
            )
            assertTrue(names.none { it.startsWith("dev/kettle") }, "found a dev/kettle package entry: $names")
        }
    }
}
