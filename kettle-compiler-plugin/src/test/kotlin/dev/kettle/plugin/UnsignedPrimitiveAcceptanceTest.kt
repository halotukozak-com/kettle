package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * VALCLASS-02 (`.planning/FEATURE-PARITY.md`, `17-VALUE-CLASS-VERDICT.md` — `valclass-02 route: rides-01`):
 * Kotlin's unsigned primitives `UInt` / `ULong` / `UByte` / `UShort` are themselves stdlib `@JvmInline
 * value class`es over `Int` / `Long` / `Byte` / `Short`, and 17-01 measured (`UINT_IR_MATCHES_SOURCE_VC`)
 * that their IR exposes the SAME single-primitive-underlying shape a source value class does. So they ride
 * VALCLASS-01's table-stakes mechanism (17-02) with NO unsigned-specific code path: at a direct
 * non-nullable parameter/return position the value class is ERASED to its signed underlying in emitted
 * TASTY and a runtime-backing forwarder resolves kotlinc's real `-<hash>` name-mangled host method by
 * scanning the compiled host `.class`.
 *
 * **This proves the raw round-trip value only, NOT unsigned-correct arithmetic.** A Scala consumer calls
 * the erased `(Int, Int) => Int` (etc.) surface and gets back exactly the bits kotlinc's own unsigned
 * operation produced — `addU(2, 3)` asserts `5`, which says nothing about how unsigned overflow or
 * comparison would behave. Unsigned SEMANTICS remain out of scope (`17-VALUE-CLASS-VERDICT.md` § "Still
 * refused either way").
 *
 * Fast leg only (`-PscalaTestVersion=3.8.4`), per STATE.md § "v1.1 Phases 14-17"; both legs are Phase 18.
 */
class UnsignedPrimitiveAcceptanceTest {
    private companion object {
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val UNSIGNED_FIXTURE =
            """
            package kettle.sample

            fun addU(a: UInt, b: UInt): UInt = a + b
            fun wideU(a: ULong, b: ULong): ULong = a + b
            fun byteU(a: UByte): UByte = a
            fun shortU(a: UShort): UShort = a
            """
    }

    private fun roundTrip(
        tmp: Path,
        consumerPackage: String,
        consumerBody: String,
    ): Any? {
        val out = KettleEmittedClasspath.from(tmp, "Unsigned.kt" to UNSIGNED_FIXTURE.trimIndent())
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "no unsigned-primitive declaration should be refused (valclass-02 rides valclass-01); got:\n${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "the unsigned-primitive forwarder must resolve kotlinc's real mangled host method, not skip; " +
                "got:\n${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve("consumer"))
        val compiled =
            ScalaOracle.compile(
                mapOf(
                    "Consumer.scala" to
                        """
                        package $consumerPackage

                        object Consumer:
                        $consumerBody
                        """.trimIndent(),
                ),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "the erased unsigned round-trip must compile under -Werror:\n" + compiled.output)

        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "$consumerPackage.Consumer",
            "run",
        )
    }

    @Test
    fun `a UInt param-and-return round-trips through the erased Int surface and executes`(
        @TempDir tmp: Path,
    ) {
        // RAW round-trip: addU(2, 3) == 5 -- the exact bits kotlinc's UInt.plus produced, NOT a claim about
        // unsigned arithmetic semantics.
        val result = roundTrip(tmp, "kettle.consumer.u17int", "  def run: Int = kettle.sample.addU(2, 3)")
        assertEquals(5, result)
    }

    @Test
    fun `a ULong param-and-return round-trips through the erased Long surface and executes`(
        @TempDir tmp: Path,
    ) {
        // RAW round-trip, not unsigned-correct arithmetic.
        val result = roundTrip(tmp, "kettle.consumer.u17long", "  def run: Long = kettle.sample.wideU(2L, 3L)")
        assertEquals(5L, result)
    }

    @Test
    fun `a UByte param-and-return round-trips through the erased Byte surface and executes`(
        @TempDir tmp: Path,
    ) {
        // RAW round-trip, not unsigned-correct arithmetic. byteU is identity, so this proves the UByte -> Byte
        // erasure carries the value through both the parameter and the return position.
        val result = roundTrip(tmp, "kettle.consumer.u17byte", "  def run: Int = kettle.sample.byteU(7.toByte).toInt")
        assertEquals(7, result)
    }

    @Test
    fun `a UShort param-and-return round-trips through the erased Short surface and executes`(
        @TempDir tmp: Path,
    ) {
        // RAW round-trip, not unsigned-correct arithmetic.
        val result =
            roundTrip(tmp, "kettle.consumer.u17short", "  def run: Int = kettle.sample.shortU(9.toShort).toInt")
        assertEquals(9, result)
    }
}
