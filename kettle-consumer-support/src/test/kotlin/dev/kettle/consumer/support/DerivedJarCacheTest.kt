package dev.kettle.consumer.support

import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import io.kotest.matchers.shouldNotBe
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files

/**
 * Real-filesystem round-trip coverage of [DerivedJarCache]. Every test runs against a genuine JUnit
 * `@TempDir` directory as the cache root -- a real directory on disk, never a test double. Tests 3/4/5
 * each prove one of the three key axes (`scalaVersion`, `kettleVersion`, `jarContentHash`) genuinely
 * participates in the hit/miss decision.
 */
class DerivedJarCacheTest {
    private val kettleVersion = "0.1.0"
    private val scalaVersion = "3.3.8"
    private val hash = "a".repeat(64)

    // --- 1: the basic round-trip -------------------------------------------------------------------

    @Test
    fun `store then lookup returns the same path with identical bytes`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        val bytes = "derived jar payload -- round-trip".toByteArray()

        val stored = cache.store(hash, kettleVersion, scalaVersion, bytes)
        val found = cache.lookup(hash, kettleVersion, scalaVersion)

        val hit = found.shouldNotBeNull()
        hit.absolutePath shouldBe stored.absolutePath
        hit.readBytes() shouldBe bytes
    }

    // --- 2: miss before any store -------------------------------------------------------------------

    @Test
    fun `lookup is a miss before any store`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.lookup("deadbeef", kettleVersion, scalaVersion).shouldBeNull()
    }

    // --- 3: scalaVersion axis participates --------------------------------------------------------

    @Test
    fun `a different scalaVersion is a miss`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.store(hash, kettleVersion, "3.3.8", "payload".toByteArray())
        cache.lookup(hash, kettleVersion, "3.8.4").shouldBeNull()
    }

    // --- 4: kettleVersion axis participates -----------------------------------------------------

    @Test
    fun `a different kettleVersion is a miss`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.store(hash, "0.1.0", scalaVersion, "payload".toByteArray())
        cache.lookup(hash, "0.2.0", scalaVersion).shouldBeNull()
    }

    // --- 5: jarContentHash axis participates --------------------------------------------------

    @Test
    fun `a different jarContentHash is a miss`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.store("a".repeat(64), kettleVersion, scalaVersion, "payload".toByteArray())
        cache.lookup("b".repeat(64), kettleVersion, scalaVersion).shouldBeNull()
    }

    // --- 6: idempotent store, no temp files left behind -----------------------------------------

    @Test
    fun `store is idempotent for the same key`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        val first = "first write".toByteArray()
        val second = "second write -- different length and content".toByteArray()

        cache.store(hash, kettleVersion, scalaVersion, first)
        cache.store(hash, kettleVersion, scalaVersion, second)

        val found = cache.lookup(hash, kettleVersion, scalaVersion)
        val hit = found.shouldNotBeNull()
        withClue("the second write must win") {
            hit.readBytes() shouldBe second
        }

        val jarCount = Files.list(cacheRoot.toPath()).use { stream ->
            stream.filter { it.fileName.toString().endsWith(".jar") }.count()
        }
        jarCount shouldBe 1L

        val tmpCount = Files.list(cacheRoot.toPath()).use { stream ->
            stream.filter { it.fileName.toString().endsWith(".tmp") }.count()
        }
        tmpCount shouldBe 0L
    }

    // --- 7: contentHash is a stable 64-char lowercase hex ------------------------------------

    @Test
    fun `contentHash is a stable 64-char lowercase hex of the file bytes`(
        @TempDir cacheRoot: File,
    ) {
        val a = File(cacheRoot, "a.jar").apply { writeBytes("identical payload".toByteArray()) }
        val b = File(cacheRoot, "b.jar").apply { writeBytes("identical payload".toByteArray()) }
        val flipped = File(cacheRoot, "c.jar").apply { writeBytes("identical payloae".toByteArray()) }

        val hashA = DerivedJarCache.contentHash(a)
        DerivedJarCache.contentHash(b) shouldBe hashA
        hashA shouldMatch Regex("[0-9a-f]{64}")
        DerivedJarCache.contentHash(flipped) shouldNotBe hashA
    }

    // --- 8: default cache root is not a build-tool location -----------------------------------

    @Test
    fun `defaultCacheRoot is under user home and not a Gradle location`() {
        val root = DerivedJarCache.defaultCacheRoot()
        root.absolutePath shouldBe File(System.getProperty("user.home"), ".kettle/consumer-cache").absolutePath
    }
}
