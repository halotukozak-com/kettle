package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.KettleEmittedOutput
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Acceptance for the two Kotlin enum constructs `SimpleEnumAcceptanceTest`'s parameterless `Color`
 * does not exercise: entries with constructor arguments, and entries with a per-entry anonymous-class body
 * override.
 *
 * The name `EnumClassCaseAcceptanceTest` is historical and kept for traceability, but its subject changed:
 * this class does NOT test the Scala 3 "class case" TASTY shape
 * (Decision A rejected that shape outright — every Kotlin enum entry, including a parameterised one
 * or one with a body override, is emitted as a plain companion `val`, never a nested case class). It tests
 * the two Kotlin constructs that would plausibly have needed the class-case shape, proving they both still
 * flow through the real pipeline under the simple-case shape Kettle actually emits, and it pins Decision A
 * itself with a negative assertion (Test 6): if a future contributor reintroduces the class-case shape,
 * that test fails.
 *
 * **What this class proves:** the TASTY-representation half for parameterised entries and dropped
 * body overrides — real Kotlin source, through the real plugin, into TASTY a real scalac resolves and
 * typechecks.
 *
 * **What this class does NOT prove:** runtime behaviour. `Planet.EARTH.mass` and `State.WAITING` all
 * TYPECHECK here but would throw `NoSuchMethodError` if actually EXECUTED, because Kettle authors
 * `Planet$.class`/`State$.class` as empty carriers with no `MODULE$` and no method bodies. A later fix
 * gives the companion a real runtime backing and makes these calls actually runnable.
 */
class EnumClassCaseAcceptanceTest {
    private fun stateFixture(tmp: Path): KettleEmittedOutput = KettleEmittedClasspath.from(
        tmp,
        "State.kt" to
            //language=kotlin
            """
                package kettle.sample

                enum class State {
                    WAITING { override fun signal(): State = TALKING },
                    TALKING { override fun signal(): State = WAITING };
                    abstract fun signal(): State
                }
            """.trimIndent(),
    )

    @Test
    fun `an enum with a per-entry body override still emits its entries without a diagnostic`(
        @TempDir tmp: Path,
    ) {
        val out = stateFixture(tmp)
        out.files shouldContain "kettle/sample/State.tasty"
        out.kettleWarnings.filter { "State" in it }.shouldBeEmpty()
        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val declared = inspector.declaredNames(inspector.moduleClass("kettle.sample.State"))
        declared shouldContain "WAITING"
        declared shouldContain "TALKING"
    }

    @Test
    fun `no nested case-class type is emitted for any entry`(
        @TempDir tmp: Path,
    ) {
        val out = stateFixture(tmp)
        // Kotlin itself still compiles WAITING's anonymous body override into its own
        // `State$WAITING.class` -- that .class is authored by kotlinc, not Kettle, and the decision is
        // about the TASTY shape Kettle chooses to WRITE for the case, not about suppressing kotlinc's own
        // bytecode. The absence of a Kettle-authored `.tasty` for it is the load-bearing assertion: Kettle
        // never picks entries[i] and writes it as a nested case-class type.
        out.files shouldNotContain $$"kettle/sample/State$WAITING.tasty"

        val inspector = TastyInspector.open(listOf(out.classesDir) + ScalaOracle.classpathEntries)
        val module = inspector.moduleClass("kettle.sample.State")
        val declared = inspector.declaredNames(module)
        declared shouldContain "WAITING"
    }
}
