package dev.kettle.testkit

import dev.kettle.metadata.METADATA_DESC
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.objectweb.asm.ClassReader
import org.objectweb.asm.tree.AnnotationNode
import org.objectweb.asm.tree.ClassNode
import org.objectweb.asm.tree.MethodNode
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Grep-hard proof that the version-skew fixture (`kettle.skew.*`) is a genuinely un-Kettled, plain-kotlinc
 * jar -- built once per Kotlin-matrix line by genuinely different kotlinc builds (the pinned kotlinc, via
 * the ordinary Kotlin Gradle Plugin build, plus real `org.jetbrains.kotlin.cli.jvm.K2JVMCompiler`
 * `JavaExec` invocations for the older lines) -- and that every build carries a pairwise-different
 * `@Metadata` format version. Every jar also carries one curated fixture per construct category: data
 * class, enum, generics, sealed hierarchy, suspend fn, value class, and KMP expect/actual. Ships in CI as a
 * regression guard.
 */
class SkewFixtureHygieneTest {
    private val kt24JarPath: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt24.jar")
            ?: error("kettle.skewFixture.kt24.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    private val kt21JarPath: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt21.jar")
            ?: error("kettle.skewFixture.kt21.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    private val kt20JarPath: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt20.jar")
            ?: error("kettle.skewFixture.kt20.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    private val kt19JarPath: Path = Path.of(
        System.getProperty("kettle.skewFixture.kt19.jar")
            ?: error("kettle.skewFixture.kt19.jar is not set — run via Gradle: ./gradlew :kettle-testkit:test"),
    )

    private val allJars: List<Pair<String, Path>> = [
        "kt24" to kt24JarPath,
        "kt21" to kt21JarPath,
        "kt20" to kt20JarPath,
        "kt19" to kt19JarPath,
    ]

    /** Category -> the class entries that prove it. Every category must be present in every jar. */
    private val constructCategories: Map<String, List<String>> = linkedMapOf(
        "data class" to ["kettle/skew/Pair2.class"],
        "enum" to ["kettle/skew/Season.class"],
        "generics" to ["kettle/skew/Box.class"],
        "sealed hierarchy" to ["kettle/skew/Node.class", $$"kettle/skew/Node$A.class", $$"kettle/skew/Node$B.class"],
        "suspend fn" to ["kettle/skew/SkewSuspendKt.class"],
        "value class" to ["kettle/skew/Meters.class", "kettle/skew/SkewValueKt.class"],
        "KMP expect/actual" to ["kettle/skew/Tally.class", "kettle/skew/SkewActualKt.class"],
    )

    private fun entryNames(jar: Path): List<String> = ZipFile(jar.toFile()).use { zip ->
        zip
            .entries()
            .asSequence()
            .map { it.name }
            .toList()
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
        val ann: AnnotationNode = node.visibleAnnotations.orEmpty().firstOrNull { it.desc == METADATA_DESC }
            ?: error("kettle/skew/Pair2.class in $jar carries no @kotlin.Metadata annotation")
        val values = ann.values ?: error("@Metadata on Pair2 has no values in $jar")
        for (i in 0 until values.size / 2) {
            if (values[i * 2] == "mv") return (values[i * 2 + 1] as List<Int>)
        }
        error("@Metadata on Pair2 in $jar has no 'mv' key")
    }

    @Test
    fun `every skew jar exists, carries kettle-skew-Pair2 and no dev-kettle entry`() {
        allJars.forEach { (label, jar) ->
            assertTrue(Files.exists(jar), "$label skew fixture jar does not exist: $jar")
            val names = entryNames(jar)
            assertTrue("kettle/skew/Pair2.class" in names, "$label jar is missing kettle/skew/Pair2.class: $names")
            assertTrue(names.none { it.contains("dev/kettle") }, "$label jar has a dev/kettle entry: $names")
        }
    }

    @Test
    fun `every jar carries one curated fixture per construct category`() {
        allJars.forEach { (label, jar) ->
            val names = entryNames(jar)
            constructCategories.forEach { (category, entries) ->
                entries.forEach { entry ->
                    assertTrue(
                        entry in names,
                        "$label jar is missing '$category' entry $entry: $names",
                    )
                }
            }
        }
    }

    /** ASM method descriptors survive `SKIP_CODE`, so this does not need a full class parse. */
    @Test
    fun `the suspend fn is compiled as a real suspend function by every kotlinc line`() {
        allJars.forEach { (label, jar) ->
            val node = ClassNode().also {
                ClassReader(classBytes(jar, "kettle/skew/SkewSuspendKt.class")).accept(it, ClassReader.SKIP_CODE)
            }
            val method: MethodNode = node.methods.orEmpty().firstOrNull { it.name == "answerLater" }
                ?: error(
                    "$label jar's SkewSuspendKt.class has no method 'answerLater': ${
                        node.methods.orEmpty().map {
                            it.name
                        }
                    }",
                )
            assertTrue(
                method.desc.endsWith("Lkotlin/coroutines/Continuation;)Ljava/lang/Object;"),
                "$label jar's answerLater descriptor must end with the Continuation-param suspend shape, got ${method.desc}",
            )
        }
    }

    @Test
    fun `no class in any skew jar was produced by Kettle`() {
        allJars.forEach { (label, jar) ->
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
    fun `every skew jar is genuinely unsigned and single-release`() {
        allJars.forEach { (label, jar) ->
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
     * The same `kettle/skew/Pair2` source compiled by every kotlinc line carries a pairwise-different
     * `@Metadata` format version.
     */
    @Test
    fun `every kotlinc line's build carries a pairwise-different @Metadata mv array`() {
        val kt24Mv = metadataVersionOf(kt24JarPath)
        val kt21Mv = metadataVersionOf(kt21JarPath)
        val kt20Mv = metadataVersionOf(kt20JarPath)
        val kt19Mv = metadataVersionOf(kt19JarPath)

        println("[SkewFixtureHygieneTest] MEASURED @Metadata mv on kettle/skew/Pair2:")
        println("  pinned kotlinc              -> mv=$kt24Mv")
        println("  real K2JVMCompiler 2.1.x    -> mv=$kt21Mv")
        println("  real K2JVMCompiler 2.0.x    -> mv=$kt20Mv")
        println("  real K2JVMCompiler 1.9.x    -> mv=$kt19Mv")

        assertNotNull(kt24Mv)
        assertNotNull(kt21Mv)
        assertNotNull(kt20Mv)
        assertNotNull(kt19Mv)
        assertEquals(
            2,
            kt24Mv.first(),
            "expected the pinned kotlinc build's mv to start with major 2, got $kt24Mv",
        )
        assertEquals(
            listOf(2, 1, 0),
            kt21Mv,
            "expected the real kotlinc 2.1.x build's mv to be [2, 1, 0], got $kt21Mv",
        )
        assertEquals(
            listOf(2, 0, 0),
            kt20Mv,
            "expected the real kotlinc 2.0.x build's mv to be [2, 0, 0], got $kt20Mv",
        )
        assertEquals(
            listOf(1, 9, 0),
            kt19Mv,
            "expected the real kotlinc 1.9.x build's mv to be [1, 9, 0], got $kt19Mv",
        )
        assertEquals(
            4,
            setOf(kt24Mv, kt21Mv, kt20Mv, kt19Mv).size,
            "expected all four mv arrays to be pairwise different: kt24=$kt24Mv kt21=$kt21Mv kt20=$kt20Mv kt19=$kt19Mv",
        )
        // Every mv must sit at or below the pinned reader ceiling so readLenient reads them cleanly.
        assertTrue(
            kt24Mv.first() <= 2 && kt21Mv.first() <= 2 && kt20Mv.first() <= 2 && kt19Mv.first() <= 2,
            "every mv major must be <= 2 (the pinned reader ceiling)",
        )
    }
}
