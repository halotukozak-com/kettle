package halotukozak.kettle.consumer

import halotukozak.kettle.consumer.support.testing.shouldCarryTastyAttribute
import halotukozak.kettle.consumer.support.testing.shouldContainTastyUuid
import halotukozak.kettle.consumer.support.testing.shouldNotCarryTastyAttribute
import halotukozak.kettle.emitter.classfile.CompanionClassWriter
import halotukozak.kettle.emitter.classfile.KettleClassFileWriter
import halotukozak.kettle.emitter.classfile.TastyAttributionPass
import halotukozak.kettle.util.JvmInternalName
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.string.shouldContain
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
        uuid shouldHaveSize 16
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
        write(root.resolve("foo/Bar.class"), KettleClassFileWriter.emptyClass(JvmInternalName("foo/Bar")))
        if (withBaseTasty) write(root.resolve("foo/Bar.tasty"), fakeTasty(uuid))
        val versioned = root.resolve("META-INF/versions/9/foo/Bar.class")
        write(versioned, KettleClassFileWriter.emptyClass(JvmInternalName("foo/Bar")))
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

        report.patched shouldEqual listOf(versioned)
        val patchedBytes = Files.readAllBytes(versioned)
        patchedBytes.shouldCarryTastyAttribute()

        // The 16 UUID bytes must appear verbatim in the patched class.
        patchedBytes shouldContainTastyUuid uuidA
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
                KettleClassFileWriter.emptyClass(JvmInternalName("foo/Bar")),
                otherUuid,
            ),
        )
        val before = Files.readAllBytes(versioned)

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        report.alreadyAttributed shouldEqual listOf(versioned)
        report.patched.shouldBeEmpty()
        Files.readAllBytes(versioned).toList() shouldEqual before.toList()
    }

    // ---- behaviour 3: no base .tasty -> versioned copy left alone ---------------------------------

    @Test
    fun `a versioned copy with no base tasty is left byte-for-byte alone`(
        @TempDir tmp: Path,
    ) {
        val versioned = standardWork(tmp, uuidA, withBaseTasty = false)
        val before = Files.readAllBytes(versioned)

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        report.patched.shouldBeEmpty()
        report.skippedNoBaseTasty shouldEqual listOf(versioned)
        Files.readAllBytes(versioned).toList() shouldEqual before.toList()
        Files.readAllBytes(versioned).shouldNotCarryTastyAttribute()
    }

    // ---- behaviour 4: no META-INF/versions -> pure no-op -----------------------------------------

    @Test
    fun `a work dir with no versioned entries is a pure no-op`(
        @TempDir tmp: Path,
    ) {
        write(tmp.resolve("foo/Bar.class"), KettleClassFileWriter.emptyClass(JvmInternalName("foo/Bar")))
        write(tmp.resolve("foo/Bar.tasty"), fakeTasty(uuidA))

        val report = MultiReleaseJarSupport.patchVersionedCopies(tmp)

        report.total shouldEqual 0
    }

    // ---- behaviour 5: end-to-end through the REAL assembler over the toy MRJAR fixture ------------

    private val mrjarFixtureJar: Path = Path.of(
        withClue("kettle.mrjarFixture.jar is not set -- the test task must inject the MRJAR fixture jar") {
            System.getProperty("kettle.mrjarFixture.jar").shouldNotBeNull()
        },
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
        d.frontEndDiagnostics.shouldBeEmpty()
        d.skipped.shouldBeEmpty()

        val work = tmp.resolve("derived-work")
        val baseClass = work.resolve("kettle/mrjar/Coupon.class")
        val versionedClass = work.resolve("META-INF/versions/9/kettle/mrjar/Coupon.class")
        val baseTasty = work.resolve("kettle/mrjar/Coupon.tasty")

        baseTasty.shouldExist()
        Files.readAllBytes(baseClass).shouldCarryTastyAttribute()
        Files.readAllBytes(versionedClass).shouldCarryTastyAttribute()

        val wantUuid = TastyAttributionPass.uuidOf(Files.readAllBytes(baseTasty))
        Files.readAllBytes(baseClass) shouldContainTastyUuid wantUuid
        Files.readAllBytes(versionedClass) shouldContainTastyUuid wantUuid

        d.multiReleaseVersionedCopies.patched.shouldExist {
            it.endsWith("META-INF/versions/9/kettle/mrjar/Coupon.class")
        }
        println("[MultiReleaseJarSupportTest] base Coupon.tasty UUID bytes    = ${wantUuid.toList()}")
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
        ZipFile(d.jar.toFile()).use { zip ->
            val names = zip.names
            names shouldContain "kettle/mrjar/Coupon.class"
            names shouldContain "META-INF/versions/9/kettle/mrjar/Coupon.class"
            val manifest = zip.getBytes("META-INF/MANIFEST.MF").shouldNotBeNull().toString(Charsets.UTF_8)
            manifest shouldContain Regex("""(?im)^Multi-Release:\s*true\s*$""")
        }
    }
}
