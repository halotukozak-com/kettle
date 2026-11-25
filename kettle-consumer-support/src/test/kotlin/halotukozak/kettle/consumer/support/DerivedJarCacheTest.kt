package halotukozak.kettle.consumer.support

import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.equals.shouldNotEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldMatch
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.io.File
import java.nio.file.Files
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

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
        hit.absolutePath shouldEqual stored.absolutePath
        hit.readBytes().toList() shouldEqual bytes.toList()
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
        hit.readBytes().toList() shouldEqual second.toList()

        val jarCount = Files.list(cacheRoot.toPath()).use { stream ->
            stream.filter { it.fileName.toString().endsWith(".jar") }.count()
        }
        jarCount shouldEqual 1L

        val tmpCount = Files.list(cacheRoot.toPath()).use { stream ->
            stream.filter { it.fileName.toString().endsWith(".tmp") }.count()
        }
        tmpCount shouldEqual 0L
    }

    // --- 6b: concurrent same-key stores on a cold cache ----------------------------------------

    @Test
    fun `concurrent stores of one key never expose a partial jar and leave no temp files`(
        @TempDir cacheRoot: File,
    ) {
        val cache = DerivedJarCache(cacheRoot)
        val payload = ByteArray(2_000_000) { (it % 251).toByte() }
        val writers = 8
        val readers = 4
        val start = CountDownLatch(1)
        val writersDone = AtomicBoolean(false)
        val pool = Executors.newFixedThreadPool(writers + readers)
        try {
            val storeFutures = List(writers) {
                pool.submit {
                    start.await()
                    cache.store(hash, kettleVersion, scalaVersion, payload)
                }
            }
            val partialReads = List(readers) {
                pool.submit<Int> {
                    start.await()
                    var partial = 0
                    while (!writersDone.get()) {
                        val seen = cache.lookup(hash, kettleVersion, scalaVersion)
                        if (seen != null && !seen.readBytes().contentEquals(payload)) partial++
                    }
                    partial
                }
            }
            start.countDown()
            storeFutures.forEach { it.get(60, TimeUnit.SECONDS) }
            writersDone.set(true)
            partialReads.sumOf { it.get(60, TimeUnit.SECONDS) } shouldEqual 0
        } finally {
            pool.shutdownNow()
        }

        val finalHit = cache.lookup(hash, kettleVersion, scalaVersion).shouldNotBeNull()
        finalHit.readBytes().toList() shouldEqual payload.toList()
        val leftovers = Files.list(cacheRoot.toPath()).use { stream ->
            stream.filter { it.fileName.toString().startsWith(".kettle-derived-") }.count()
        }
        leftovers shouldEqual 0L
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
        DerivedJarCache.contentHash(b) shouldEqual hashA
        hashA shouldMatch Regex("[0-9a-f]{64}")
        DerivedJarCache.contentHash(flipped) shouldNotEqual hashA
    }

    @Test
    fun `contentHash matches known SHA-256 vectors for empty, all-byte-values and multi-buffer input`(
        @TempDir cacheRoot: File,
    ) {
        fun hashOf(bytes: ByteArray) = DerivedJarCache.contentHash(File(cacheRoot, "x.jar").apply { writeBytes(bytes) })

        hashOf(ByteArray(0)) shouldEqual "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"
        hashOf(ByteArray(256) { it.toByte() }) shouldEqual
            "40aff2e9d2d8922e47afd4648e6967497158785fbd1da870e7110266bf944880"
        hashOf(ByteArray(20_000) { (it % 251).toByte() }) shouldEqual
            "93a6015a3874a774dd59fdd5db19414b301525381eb5ddcc265cdcc68bb9d350"
    }

    // --- 8: default cache root is not a build-tool location -----------------------------------

    @Test
    fun `defaultCacheRoot is under user home and not a Gradle location`() {
        val root = DerivedJarCache.defaultCacheRoot()
        root.absolutePath shouldEqual File(System.getProperty("user.home"), ".kettle/consumer-cache").absolutePath
    }
}
