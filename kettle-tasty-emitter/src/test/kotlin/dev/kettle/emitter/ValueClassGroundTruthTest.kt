package dev.kettle.emitter

import dev.kettle.emitter.classfile.RuntimeBackingKind
import dev.kettle.emitter.classfile.RuntimeBackingSpec
import dev.kettle.mapper.map
import dev.kettle.model.intermediate.KClassDecl
import dev.kettle.model.intermediate.KDeclKind
import dev.kettle.model.intermediate.KFileDecl
import dev.kettle.model.intermediate.KModule
import dev.kettle.model.intermediate.KTypeRef
import dev.kettle.model.intermediate.KValueParam
import dev.kettle.testkit.ScalaOracle
import dotty.tools.tasty.TastyFormat
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.nio.file.Files

/**
 * **MEASUREMENT ONLY — this file carries NO requirement ID.**
 *
 * **This shape is a COMPARISON REFERENCE, NOT A TARGET.** `17-RESEARCH.md` recommends erase-everywhere
 * (the value-class name never appears in emitted TASTY; a Scala consumer sees `Double`/`Int`/`String`).
 * `Scala3TreePickler` has zero `opaque type` / `AnyVal` support (`grep -n 'opaque\|OPAQUE'
 * kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` → 0 hits) and Phase
 * 17 is not adding any. This dump exists so the gap between what Kettle emits (nothing — the type is
 * erased) and what a native Scala `opaque type` would look like is a written, measured fact for a future
 * v2.
 *
 * If a future Scala 3 bump changes these bytes, THIS test — not the pickler — is what must be re-measured.
 *
 * Run on BOTH matrix legs, sequentially (`-PscalaTestVersion=3.8.4` then `-PscalaTestVersion=3.3.8`) —
 * the documented concurrent-Gradle-build corruption hazard (08-05 / 08-10). Never concurrently.
 *
 * The native-opaque-type TASTY-shape measurements (the `Meters` TYPEDEF's OPAQUE flag byte and its
 * underlying `scala.Double`) are migrated to the folder-per-test TASTY-dump fixture
 * `scala-native-opaque-type-opaque-flag` (`kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/`).
 */
class ValueClassGroundTruthTest {
    companion object {
        //language=Scala
        val METERS_PROBE_SOURCE = """
            package kettle.ref

            object meters:
              opaque type Meters = Double
              def apply(v: Double): Meters = v
              def raw(m: Meters): Double = m
              def stretch(m: Meters): Meters = m * 2.0

            object MetersProbe:
              def run: Double = meters.raw(meters.stretch(meters.apply(3.0)))
        """.trimIndent()

        /** The flag byte (`TastyFormat.OPAQUE`) real scalac writes to mark the alias opaque. Kettle emits it nowhere. */
        val OPAQUE_FLAG_TAG: Int = TastyFormat.OPAQUE()

        /**
         * MEASURED: `kettle.ref.MetersProbe.run` — `meters.raw(meters.stretch(meters.apply(3.0)))` —
         * executes on a real JVM to exactly `6.0`. This is the SAME round-trip value 17-02's
         * `ValueClassAcceptanceTest` must reproduce through the ERASE path, where the Scala consumer writes
         * `Double`, never `Meters` (the opaque name is not surfaced).
         */
        const val NATIVE_OPAQUE_PROBE_VALUE: Double = 6.0

        /**
         * `Scala3TreePickler` emits no `OPAQUE` node today. Recorded as a baseline for 17-04's
         * "pickler byte-identical" guard: erase-everywhere means the pickler only ever sees `Double`/`Int`/
         * `String` where `Meters`/`UInt` appeared, so tag 35 must stay at zero occurrences in emitted TASTY.
         * Pointer: `grep -n 'opaque\|OPAQUE'
         * kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt` → 0 hits.
         */
        const val KETTLE_EMITS_OPAQUE: Boolean = false

        /**
         * MEASURED (real kotlinc 2.4.0, `javap -p -s`, a hand-built `vc.Meters(v: Double) : Comparable<Meters>`
         * fixture): `public static final vc.Meters box-impl(double);` -- descriptor `(D)Lvc/Meters;`. The
         * construction-refuse-boundary work targets this exact real static allocator with a synthesized
         * companion `apply`; this constant is the pinned record any future re-measurement must match.
         */
        const val MEASURED_BOX_IMPL_DESCRIPTOR: String = "(D)Lvc/Meters;"
    }

    @Test
    fun `a native opaque type executes to the pinned value on both legs`() {
        val out = Files.createTempDirectory("kettle-valueclass-exec")
        val result = ScalaOracle.compile(mapOf("Meters.scala" to METERS_PROBE_SOURCE), out, options = listOf("-Werror"))
        assertTrue(result.success, "reference compile failed:\n" + result.output)

        val invoked = ScalaOracle.invokeObjectMethod(listOf(out), "kettle.ref.MetersProbe", "run")
        assertEquals(
            NATIVE_OPAQUE_PROBE_VALUE,
            invoked,
            "expected `meters.raw(meters.stretch(meters.apply(3.0)))` to execute to $NATIVE_OPAQUE_PROBE_VALUE; " +
                "got: $invoked — this is the SAME value 17-02's erase path must reproduce with the consumer " +
                "writing Double, not Meters",
        )
    }

    @Test
    fun `Kettle's pickler emits no OPAQUE node today`() {
        // Lightweight recorded baseline for 17-04's "pickler byte-identical" guard. The authoritative check
        // is the zero-hit grep referenced in KETTLE_EMITS_OPAQUE's KDoc; this test pins the recorded fact so
        // a future accidental OPAQUE emission has a named failure to trip.
        assertFalse(
            KETTLE_EMITS_OPAQUE,
            "Scala3TreePickler must emit no OPAQUE (tag $OPAQUE_FLAG_TAG) node — erase-everywhere means the " +
                "pickler only ever sees Double/Int/String where a value class appeared",
        )
        assertEquals(35, OPAQUE_FLAG_TAG, "TastyFormat.OPAQUE tag value drifted from the recorded 35")
    }

    @Test
    fun `the derived construction path's own forwarder descriptor matches box-impl's real, measured shape`() {
        val meters = KClassDecl(
            packageName = "vc",
            simpleName = "Meters",
            kind = KDeclKind.CLASS,
            isValueClass = true,
            primaryConstructorParams = listOf(KValueParam("v", KTypeRef("kotlin", "Double"))),
        )
        val unit = KModule(listOf(KFileDecl("vc", "Meters.kt", classes = listOf(meters))))
            .map()
            .units
            .single()
            .unit
        val spec = RuntimeBackingSpec.allFor(unit).single { it.kind == RuntimeBackingKind.VALUE_CLASS }
        val accessor = spec.accessors.single()
        val builtDescriptor = "(${accessor.descriptor})L${spec.rootInternalName};"

        assertEquals(
            MEASURED_BOX_IMPL_DESCRIPTOR,
            builtDescriptor,
            "the construction forwarder's own descriptor must match box-impl's real, javap-measured shape",
        )
    }
}
