package dev.kettle.consumer.support

import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.security.MessageDigest

/**
 * A keyed, content-hash-addressed on-disk cache of Kettle-derived jars, shared by every consumer-side
 * delivery layer that lacks a native equivalent (sbt 1.x, scala-cli). The Gradle delivery layer keeps
 * using Gradle's own `@CacheableTransform` cache and does NOT use this (SHARE-03).
 *
 * Cache identity is the triple `(jarContentHash, kettleVersion, scalaVersion)` -- byte-for-byte the same
 * axes Gradle's transform already keys on (input artifact content hash + the two `@Input` params), so a
 * cross-tool cache-hit-rate comparison stays meaningful. `jarContentHash` is the SHA-256 of the ORIGINAL
 * (un-derived) jar's full bytes.
 *
 * @param cacheRoot the directory this cache owns. Caller-supplied and caller-overridable -- never a
 *   build-tool-specific location. [defaultCacheRoot] is a convenience default, not a requirement.
 */
class DerivedJarCache(private val cacheRoot: File) {
    /** Path a derived jar for [jarContentHash]/[kettleVersion]/[scalaVersion] would live at (hit or miss). */
    private fun entryFile(
        jarContentHash: String,
        kettleVersion: String,
        scalaVersion: String,
    ): File = File(cacheRoot, "$jarContentHash-$kettleVersion-$scalaVersion.jar")

    /** The cached derived jar for this key, or `null` on a miss. Never returns a partially-written file. */
    fun lookup(
        jarContentHash: String,
        kettleVersion: String,
        scalaVersion: String,
    ): File? {
        val f = entryFile(jarContentHash, kettleVersion, scalaVersion)
        return if (f.isFile) f else null
    }

    /**
     * Store [derivedJarBytes] under this key and return the stored file. Idempotent: storing the same key
     * twice is fine (the second write atomically replaces the first with identical content). The write is
     * temp-file-then-atomic-rename so a crash mid-write never leaves a file [lookup] would treat as a hit.
     */
    fun store(
        jarContentHash: String,
        kettleVersion: String,
        scalaVersion: String,
        derivedJarBytes: ByteArray,
    ): File {
        Files.createDirectories(cacheRoot.toPath())
        val target = entryFile(jarContentHash, kettleVersion, scalaVersion)
        val tmp = Files.createTempFile(cacheRoot.toPath(), ".kettle-derived-", ".jar.tmp")
        try {
            Files.write(tmp, derivedJarBytes)
            Files.move(tmp, target.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (e: Throwable) {
            Files.deleteIfExists(tmp)
            throw e
        }
        return target
    }

    companion object {
        /** SHA-256 hex digest of [jar]'s full bytes -- the `jarContentHash` component of a cache key. */
        fun contentHash(jar: File): String {
            val digest = MessageDigest.getInstance("SHA-256")
            jar.inputStream().use { input ->
                val buf = ByteArray(8192)
                while (true) {
                    val read = input.read(buf)
                    if (read < 0) break
                    digest.update(buf, 0, read)
                }
            }
            return digest.digest().joinToString("") { "%02x".format(it) }
        }

        /** Convenience default cache root: `<user.home>/.kettle/consumer-cache`. Callers may override. */
        fun defaultCacheRoot(): File = File(System.getProperty("user.home"), ".kettle/consumer-cache")
    }
}
