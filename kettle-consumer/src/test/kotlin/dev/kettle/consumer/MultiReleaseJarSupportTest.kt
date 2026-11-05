package dev.kettle.consumer

import dev.kettle.emitter.classfile.CompanionClassWriter
import dev.kettle.emitter.classfile.KettleClassFileWriter
import dev.kettle.emitter.classfile.TastyAttributionPass
import dev.kettle.util.NES
import org.junit.jupiter.api.Assertions.assertArrayEquals
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Unit coverage for [MultiReleaseJarSupport.patchVersionedCopies] against hand-built work dirs, plus an
 * end-to-end assertion through the REAL [DerivedJarAssembler] over the `kettle.mrjar` toy multi-release
 * fixture -- both `kettle/mrjar/Coupon.class` and `META-INF/versions/9/kettle/mrjar/Coupon.class` must end
 * up carrying a TASTY attribute whose 16 UUID bytes are IDENTICAL, proven by reading real bytes with
 * `TastyAttributionPass`'s own detection logic.
 *
 * The no-versioned-entries no-op guarantee is covered separately by re-running `DerivedJarAssemblerTest`
 * / `DeterministicAssemblyTest` unmodified.
 */
class MultiReleaseJarSupportTest {
    // ---- helpers -------------------------------------------------------------------------------------

    /** A minimal but header-valid `.tasty` byte stream carrying [uuid] where `TastyAttributionPass.uuidOf`
     *  expects it: 4 magic bytes (skipped), four single-byte zero nats (major/minor/experimental/
     *  toolingLength), then the 16 UUID bytes. */
    private fun fakeTasty(uuid: ByteArray): ByteArray {
        require(uuid.size == 16)
        val header = byteArrayOf(
            0x5C,
            0xA1.toByte(),
            0xAB.toByte(),
            0x1F, // magic -- uuidOf only skips 4 bytes
            0x80.toByte(),
            0x80.toByte(),
            0x80.toByte(),
            0x80.toByte(), // major, minor, experimental, toolingLength = 0
        )
        return header + uuid
    }

    private fun hasTasty(bytes: ByteArray): Boolean = String(bytes, Charsets.ISO_8859_1).contains("TASTY")

    private fun write(path: Path, bytes: ByteArray) {
        Files.createDirectories(path.parent)
        Files.write(path, bytes)
    }

    /** Builds a work dir with a base `foo/Bar.class` + `foo/Bar.tasty` pair and a
     *  `META-INF/versions/9/foo/Bar.class` copy. Returns the versioned class path. */
    private fun standardWork(
        root: Path,
        uuid: ByteArray,
        withBaseTasty: Boolean = true,
    ): Path {
        write(root.resolve("foo/Bar.class"), KettleClassFileWriter.emptyClass(NES("foo/Bar")))
        if (withBaseTasty) write(root.resolve("foo/Bar.tasty"), fakeTasty(uuid))
        val versioned = root.resolve("META-INF/versions/9/foo/Bar.class")
        write(versioned, KettleClassFileWriter.emptyClass(NES("foo/Bar")))
        return versioned
    }

    private val uuidA = ByteArray(16) { (it + 1).toByte() }

    // ---- behaviour 1: base .tasty exists -> versioned copy patched with the SAME uuid ---------------

    @Test
    fun `a versioned copy is patched with the base tasty UUID`(
        @TempDir tmp: Path,
    ) {
        val versioned = standardWork(tmp, uuidA)

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        assertEquals(listOf(versioned), report.patched, "expected exactly the versioned copy patched")
        val patchedBytes = Files.readAllBytes(versioned)
        assertTrue(hasTasty(patchedBytes), "versioned copy must carry a TASTY attribute after patching")

        // The 16 UUID bytes must appear verbatim in the patched class.
        val uuidList = uuidA.toList()
        val found = (0..patchedBytes.size - uuidList.size).any { s ->
            patchedBytes.toList().subList(s, s + uuidList.size) == uuidList
        }
        assertTrue(found, "expected the base .tasty's 16 UUID bytes verbatim in the patched versioned copy")
    }

    // ---- behaviour 2: idempotency -----------------------------------------------------------------

    @Test
    fun `an already-attributed versioned copy is left byte-for-byte alone`(
        @TempDir tmp: Path,
    ) {
        val versioned = standardWork(tmp, uuidA)
        // Pre-attribute the versioned copy with a DIFFERENT uuid so a re-patch would be detectable.
        val otherUuid = ByteArray(16) { (100 + it).toByte() }
        Files.write(
            versioned,
            CompanionClassWriter.addTastyAttributes(
                KettleClassFileWriter.emptyClass(NES("foo/Bar")),
                otherUuid,
            ),
        )
        val before = Files.readAllBytes(versioned)

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        assertEquals(
            listOf(versioned),
            report.alreadyAttributed,
            "expected the versioned copy recorded as already-attributed",
        )
        assertTrue(report.patched.isEmpty(), "an already-attributed copy must never be re-patched")
        assertArrayEquals(
            before,
            Files.readAllBytes(versioned),
            "an already-attributed versioned copy must be byte-for-byte unchanged",
        )
    }

    // ---- behaviour 3: no base .tasty -> versioned copy left alone ---------------------------------

    @Test
    fun `a versioned copy with no base tasty is left byte-for-byte alone`(
        @TempDir tmp: Path,
    ) {
        val versioned = standardWork(tmp, uuidA, withBaseTasty = false)
        val before = Files.readAllBytes(versioned)

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        assertTrue(report.patched.isEmpty(), "no base .tasty -> nothing patched")
        assertEquals(
            listOf(versioned),
            report.skippedNoBaseTasty,
            "expected the versioned copy recorded as skipped (no base .tasty)",
        )
        assertArrayEquals(
            before,
            Files.readAllBytes(versioned),
            "a versioned copy with no base .tasty must be untouched",
        )
        assertFalse(hasTasty(Files.readAllBytes(versioned)), "must not have added a TASTY attribute")
    }

    // ---- behaviour 4: no META-INF/versions -> pure no-op -----------------------------------------

    @Test
    fun `a work dir with no versioned entries is a pure no-op`(
        @TempDir tmp: Path,
    ) {
        write(tmp.resolve("foo/Bar.class"), KettleClassFileWriter.emptyClass(NES("foo/Bar")))
        write(tmp.resolve("foo/Bar.tasty"), fakeTasty(uuidA))

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        assertEquals(0, report.total, "expected an empty report for a jar with no META-INF/versions/ entries")
    }

    // ---- behaviour 5: end-to-end through the REAL assembler over the toy MRJAR fixture ------------

    private val mrjarFixtureJar: Path = Path.of(
        System.getProperty("kettle.mrjarFixture.jar")
            ?: error("kettle.mrjarFixture.jar is not set -- the test task must inject the MRJAR fixture jar"),
    )
    private val kotlinStdlibJar: Path = Path.of(
        Unit::class.java.protectionDomain.codeSource.location
            .toURI(),
    )

    @Test
    fun `assembling the toy MRJAR fixture leaves base and versioned Coupon carrying the SAME TASTY UUID`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = mrjarFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("mrjar-derived.jar"),
        )
        assertTrue(d.frontEndDiagnostics.isEmpty(), "front-end diagnostics: ${d.frontEndDiagnostics}")
        assertTrue(d.skipped.isEmpty(), "runtime-backing skips: ${d.skipped}")

        val work = tmp.resolve("derived-work")
        val baseClass = work.resolve("kettle/mrjar/Coupon.class")
        val versionedClass = work.resolve("META-INF/versions/9/kettle/mrjar/Coupon.class")
        val baseTasty = work.resolve("kettle/mrjar/Coupon.tasty")

        assertTrue(Files.exists(baseTasty), "expected an emitted base Coupon.tasty in the work dir")
        assertTrue(hasTasty(Files.readAllBytes(baseClass)), "base Coupon.class must carry a TASTY attribute")
        assertTrue(hasTasty(Files.readAllBytes(versionedClass)), "versioned Coupon.class must carry a TASTY attribute")

        val wantUuid = TastyAttributionPass.uuidOf(Files.readAllBytes(baseTasty)).toList()
        for ((label, bytes) in [
            "base" to Files.readAllBytes(baseClass),
            "versioned" to Files.readAllBytes(versionedClass),
        ]) {
            val found = (0..bytes.size - 16).any { s -> bytes.toList().subList(s, s + 16) == wantUuid }
            assertTrue(found, "expected the base .tasty's 16 UUID bytes verbatim in the $label Coupon.class")
        }

        assertTrue(
            d.multiReleaseVersionedCopies.patched.any { it.endsWith("META-INF/versions/9/kettle/mrjar/Coupon.class") },
            "expected the versioned Coupon.class recorded as patched, got: ${d.multiReleaseVersionedCopies}",
        )
        println("[MultiReleaseJarSupportTest] base Coupon.tasty UUID bytes    = $wantUuid")
        println("[MultiReleaseJarSupportTest] multiReleaseVersionedCopies     = ${d.multiReleaseVersionedCopies}")
    }

    @Test
    fun `the re-jarred MRJAR output keeps Multi-Release true and both class entries`(
        @TempDir tmp: Path,
    ) {
        val d = DerivedJarAssembler.assemble(
            plainJar = mrjarFixtureJar,
            classpath = [kotlinStdlibJar],
            workRoot = tmp,
            outJar = tmp.resolve("mrjar-derived.jar"),
        )
        java.util.zip.ZipFile(d.jar.toFile()).use { zip ->
            val names = zip
                .entries()
                .asSequence()
                .map { it.name }
                .toSet()
            assertTrue("kettle/mrjar/Coupon.class" in names, "missing base class entry: $names")
            assertTrue(
                "META-INF/versions/9/kettle/mrjar/Coupon.class" in names,
                "missing versioned class entry: $names",
            )
            val manifest = zip
                .getInputStream(
                    zip.getEntry("META-INF/MANIFEST.MF"),
                ).use { String(it.readBytes(), Charsets.UTF_8) }
            assertTrue(
                Regex("""(?im)^Multi-Release:\s*true\s*$""").containsMatchIn(manifest),
                "expected Multi-Release: true to survive assembly:\n$manifest",
            )
        }
    }
}
