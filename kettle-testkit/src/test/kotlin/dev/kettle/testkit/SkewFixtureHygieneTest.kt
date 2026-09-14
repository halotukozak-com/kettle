package dev.kettle.testkit

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 24 / 24-04 (CVALID-02): grep-hard proof that the version-skew fixture (`kettle.skew.*`) is a
 * genuinely un-Kettled, plain-kotlinc jar — built TWICE — AND that the two builds carry GENUINELY DIFFERENT
 * `@Metadata` format versions: `mv` from the pinned KGP kotlinc 2.4.0 vs `mv` from a real
 * `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler` 1.9.25 `JavaExec`. This `mv`-differs assertion is the
 * "two genuinely different kotlinc majors" proof CVALID-02 rests on; both arrays are recorded verbatim.
 *
 * PERMANENT — ships in CI as a regression guard, like `DataEnumSealedFixtureHygieneTest`. Ticks no
 * requirement ID.
 */
class SkewFixtureHygieneTest {
    private val kt24JarPath: Path =
        Path.of(
            System.getProperty("kettle.skewFixture.kt24.jar")
                ?: error("kettle.skewFixture.kt24.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test"),
        )

    private val kt19JarPath: Path =
        Path.of(
            System.getProperty("kettle.skewFixture.kt19.jar")
                ?: error("kettle.skewFixture.kt19.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test"),
        )

    private fun entryNames(jar: Path): List<String> = ZipFile(jar.toFile()).use { zip ->
        zip.entries().asSequence().map { it.name }.toList()
    }

    private fun classBytes(jar: Path, entry: String): ByteArray = ZipFile(jar.toFile()).use { zip ->
        val e = zip.getEntry(entry) ?: error("no entry '$entry' in $jar")
        zip.getInputStream(e).use { it.readBytes() }
    }

    /** The `mv` array off `Pair2`'s `@kotlin.Metadata` annotation, read straight from the ASM node. */
    @Suppress("UNCHECKED_CAST")
    private fun metadataVersionOf(jar: Path): List<Int> {
        val node = ClassNode().also {
            ClassReader(classBytes(jar, "kettle/skew/Pair2.class")).accept(it, ClassReader.SKIP_CODE)
        }
        val ann: AnnotationNode =
            (node.visibleAnnotations ?: emptyList()).firstOrNull { it.desc == "Lkotlin/Metadata;" }
                ?: error("kettle/skew/Pair2.class in $jar carries no @kotlin.Metadata annotation")
        val values = ann.values ?: error("@Metadata on Pair2 has no values in $jar")
        for (i in 0 until values.size / 2) {
            if (values[i * 2] == "mv") return (values[i * 2 + 1] as List<Int>)
        }
        error("@Metadata on Pair2 in $jar has no 'mv' key")
    }

    @Test
    fun `both skew jars exist, carry kettle-skew-Pair2 and no dev-kettle entry`() {
        listOf("kt24" to kt24JarPath, "kt19" to kt19JarPath).forEach { (label, jar) ->
            assertTrue(Files.exists(jar), "$label skew fixture jar does not exist: $jar")
            val names = entryNames(jar)
            assertTrue("kettle/skew/Pair2.class" in names, "$label jar is missing kettle/skew/Pair2.class: $names")
            listOf(
                "kettle/skew/Season.class",
                "kettle/skew/Box.class",
                "kettle/skew/Node.class",
                "kettle/skew/Node\$A.class",
                "kettle/skew/Node\$B.class",
            ).forEach { assertTrue(it in names, "$label jar is missing $it: $names") }
            assertTrue(names.none { it.contains("dev/kettle") }, "$label jar has a dev/kettle entry: $names")
        }
    }

    @Test
    fun `no class in either skew jar was produced by Kettle`() {
        listOf("kt24" to kt24JarPath, "kt19" to kt19JarPath).forEach { (label, jar) ->
            ZipFile(jar.toFile()).use { zip ->
                zip.entries().asSequence().map { it.name }.filter { it.endsWith(".class") }.forEach { entryName ->
                    val entry = zip.getEntry(entryName) ?: error("$entryName not found in $label jar")
                    val text = String(zip.getInputStream(entry).use { it.readBytes() }, StandardCharsets.ISO_8859_1)
                    assertFalse(
                        text.contains("TASTY"),
                        "$label:$entryName unexpectedly contains the ASCII bytes 'TASTY'",
                    )
                    assertFalse(text.contains("dev/kettle"), "$label:$entryName unexpectedly contains 'dev/kettle'")
                }
            }
        }
    }

    @Test
    fun `both skew jars are genuinely unsigned and single-release`() {
        listOf("kt24" to kt24JarPath, "kt19" to kt19JarPath).forEach { (label, jar) ->
            val names = entryNames(jar)
            assertTrue(
                names.none { Regex("""^META-INF/.+\.(SF|RSA|DSA|EC)$""").matches(it) },
                "$label jar has signing entries, must be unsigned: $names",
            )
            assertTrue(
                names.none { it.startsWith("META-INF/versions/") },
                "$label jar has META-INF/versions/ entries, must be single-release: $names",
            )
        }
    }

    /**
     * The load-bearing CVALID-02 proof: the SAME `kettle/skew/Pair2` source compiled by two kotlinc majors
     * carries two GENUINELY DIFFERENT `@Metadata` format versions. Both arrays are printed verbatim for the
     * SUMMARY.
     */
    @Test
    fun `the two builds carry genuinely different @Metadata mv arrays`() {
        val kt24Mv = metadataVersionOf(kt24JarPath)
        val kt19Mv = metadataVersionOf(kt19JarPath)

        println("[SkewFixtureHygieneTest] MEASURED @Metadata mv on kettle/skew/Pair2:")
        println("  pinned KGP kotlinc 2.4.0  -> mv=$kt24Mv")
        println("  real K2JVMCompiler 1.9.25 -> mv=$kt19Mv")

        assertNotNull(kt24Mv)
        assertNotNull(kt19Mv)
        assertNotEquals(kt24Mv, kt19Mv, "expected the two kotlinc majors to stamp different @Metadata mv arrays")
        assertEquals(
            2,
            kt24Mv.first(),
            "expected the pinned kotlinc 2.4.0 build's mv to start with major 2, got $kt24Mv",
        )
        assertEquals(
            1,
            kt19Mv.first(),
            "expected the real kotlinc 1.9.25 build's mv to start with major 1, got $kt19Mv",
        )
        assertTrue(
            kt19Mv.size >= 2 && kt19Mv[1] == 9,
            "expected the real kotlinc 1.9.25 build's mv to be [1, 9, x], got $kt19Mv",
        )
        // Both must sit at or below the pinned reader ceiling [2,4,0] so readLenient reads them cleanly.
        assertTrue(
            kt24Mv.first() <= 2 && kt19Mv.first() <= 2,
            "both mv majors must be <= 2 (the [2,4,0] reader ceiling)",
        )
    }
}
