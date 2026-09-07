package dev.kettle.consumer.support

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files

/**
 * Real-filesystem round-trip coverage of [DerivedJarCache] -- the falsifiable SHARE-02 bar. Every test
 * runs against a genuine JUnit `@TempDir` directory as the cache root -- a real directory on disk, never
 * a test double. Tests 3/4/5 each prove one of the three key axes (`scalaVersion`, `kettleVersion`,
 * `jarContentHash`) genuinely participates in the hit/miss decision.
 */
class DerivedJarCacheTest {
    private val kettleVersion = "0.1.0"
    private val scalaVersion = "3.3.8"
    private val hash = "a".repeat(64)

    // --- 1: the SHARE-02 round-trip -------------------------------------------------------------------

    @Test
    fun `store then lookup returns the same path with identical bytes`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        val bytes = "derived jar payload -- round-trip".toByteArray()

        val stored = cache.store(hash, kettleVersion, scalaVersion, bytes)
        val found = cache.lookup(hash, kettleVersion, scalaVersion)

        assertNotNull(found, "lookup must hit after a store for the same key")
        assertEquals(stored.absolutePath, found!!.absolutePath, "lookup path must equal the store path")
        assertTrue(found.readBytes().contentEquals(bytes), "cached bytes must be byte-for-byte identical")
    }

    // --- 2: miss before any store -------------------------------------------------------------------

    @Test
    fun `lookup is a miss before any store`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        assertNull(cache.lookup("deadbeef", kettleVersion, scalaVersion))
    }

    // --- 3: scalaVersion axis participates --------------------------------------------------------

    @Test
    fun `a different scalaVersion is a miss`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.store(hash, kettleVersion, "3.3.8", "payload".toByteArray())
        assertNull(cache.lookup(hash, kettleVersion, "3.8.4"))
    }

    // --- 4: kettleVersion axis participates -----------------------------------------------------

    @Test
    fun `a different kettleVersion is a miss`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.store(hash, "0.1.0", scalaVersion, "payload".toByteArray())
        assertNull(cache.lookup(hash, "0.2.0", scalaVersion))
    }

    // --- 5: jarContentHash axis participates --------------------------------------------------

    @Test
    fun `a different jarContentHash is a miss`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        cache.store("a".repeat(64), kettleVersion, scalaVersion, "payload".toByteArray())
        assertNull(cache.lookup("b".repeat(64), kettleVersion, scalaVersion))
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
        assertNotNull(found)
        assertTrue(found!!.readBytes().contentEquals(second), "the second write must win")

        val jarCount =
            Files.list(cacheRoot.toPath()).use { stream ->
                stream.filter { it.fileName.toString().endsWith(".jar") }.count()
            }
        assertEquals(1L, jarCount, "exactly one .jar entry for a single key")

        val tmpCount =
            Files.list(cacheRoot.toPath()).use { stream ->
                stream.filter { it.fileName.toString().endsWith(".tmp") }.count()
            }
        assertEquals(0L, tmpCount, "no .tmp file left behind by an atomic write")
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
        assertEquals(hashA, DerivedJarCache.contentHash(b), "identical bytes -> identical hash")
        assertTrue(hashA.matches(Regex("[0-9a-f]{64}")), "hash must be 64 lowercase hex chars, was: $hashA")
        assertNotEquals(hashA, DerivedJarCache.contentHash(flipped), "one flipped byte -> different hash")
    }

    // --- 8: default cache root is not a build-tool location -----------------------------------

    @Test
    fun `defaultCacheRoot is under user home and not a Gradle location`() {
        val root = DerivedJarCache.defaultCacheRoot()
        assertEquals(File(System.getProperty("user.home"), ".kettle/consumer-cache").absolutePath, root.absolutePath)
    }
}
