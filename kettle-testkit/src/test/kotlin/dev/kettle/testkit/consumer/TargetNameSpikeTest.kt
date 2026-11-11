@file:OptIn(ExperimentalStdlibApi::class)

package dev.kettle.testkit.consumer

import dev.kettle.testkit.ClassFileFacts
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.shouldHaveMethod
import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldExist
import io.kotest.matchers.or
import io.kotest.matchers.paths.shouldExist
import io.kotest.matchers.should
import io.kotest.matchers.string.containIgnoringCase
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import org.junit.jupiter.api.Timeout
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.TimeUnit

/**
 * Measures -- by real scalac compile, real classfile reading, and real JVM execution -- whether Scala 3's
 * own `@targetName` actually delivers a working JVM-name disambiguation mechanism for two same-source-named,
 * same-erasure repeated-parameter overloads, the direction named as a residual-gap follow-up
 * (`deferred-items.md`'s first entry). Writes zero production code.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class TargetNameSpikeTest {
    /** Owned by this class alone, so no dotc state from another test class's reads reaches these dumps. */
    private val tastySweep = DerivedTastyLoadSweep()

    @AfterAll
    fun closeTastySweep() {
        tastySweep.close()
    }

    private fun negativeControlSource(): String = """
        package kettle.spike

        object Lib {
          def pick(xs: String*): Int = xs.length
          def pick(xs: Integer*): Int = xs.length * 10
        }
        """.trimIndent()

    private fun stage1Source(): String = $$"""
        package kettle.spike

        import scala.annotation.targetName

        object Lib {
          @targetName("pick$vararg$String")
          def pick(xs: String*): Int = xs.length

          @targetName("pick$vararg$Integer")
          def pick(xs: Integer*): Int = xs.length * 10
        }
        """.trimIndent()

    private fun consumerSource(): String = """
        package kettle.spike.consumer

        object C {
          def go(): Int = kettle.spike.Lib.pick("a", "b") + kettle.spike.Lib.pick(Integer.valueOf(1))
        }
        """.trimIndent()

    /** Reused by both tests so the stage-1 `@targetName` source string is written exactly once. */
    private fun compileStage1(outDir: Path) = ScalaOracle.compile(
        sources = mapOf("Lib.scala" to stage1Source()),
        outDir = outDir,
        options = ["-Werror"],
    )

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `targetName disambiguates a same-erasure vararg overload across separate compilation and real JVM execution`(
        @TempDir tmp: Path,
    ) {
        val report = StringBuilder()
        var verdict = "@targetName WORKS across separate compilation"

        report.appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
        report.appendLine()

        // Arm 0 -- negative control: the mechanism must be load-bearing (no @targetName -> must fail).
        val arm0Dir = tmp.resolve("arm0")
        val arm0 = ScalaOracle.compile(mapOf("Lib.scala" to negativeControlSource()), arm0Dir)
        report.appendLine("=== ARM 0: negative control (no @targetName) ===")
        report.appendLine(negativeControlSource())
        report.appendLine("compile.success = ${arm0.success}, errorCount = ${arm0.errorCount}")
        report.appendLine(arm0.output)
        report.appendLine()
        if (arm0.success) {
            verdict =
                "premise wrong -- Arm 0 (two colliding vararg overloads, no @targetName) unexpectedly compiled cleanly"
        }

        // Arm 1 -- real JVM names: distinct @targetName values, -Werror.
        val stage1Dir = tmp.resolve("stage1")
        val arm1 = compileStage1(stage1Dir)
        val libFacadeFile = stage1Dir.resolve($$"kettle/spike/Lib$.class")
        val arm1Facts = ifOrNull(arm1.success && Files.exists(libFacadeFile)) { ClassFileFacts.read(libFacadeFile) }
        report.appendLine("=== ARM 1: real JVM names (stage1) ===")
        report.appendLine(stage1Source())
        report.appendLine("compile.success = ${arm1.success}, errorCount = ${arm1.errorCount}")
        report.appendLine(arm1.output)
        report.appendLine($$"Lib$.class exists: $${Files.exists(libFacadeFile)}")
        report.appendLine("measured member list: ${arm1Facts?.methodSignatures}")
        report.appendLine()
        if (verdict.startsWith("@targetName WORKS")) {
            val stringMember = arm1Facts?.methods?.firstOrNull { it.name == $$"pick$vararg$String" }
            val integerMember = arm1Facts?.methods?.firstOrNull { it.name == $$"pick$vararg$Integer" }
            val barePick = arm1Facts?.methods?.firstOrNull { it.name == "pick" }
            verdict = when {
                !arm1.success || arm1.errorCount != 0 -> {
                    "Arm 1 failed to compile with -Werror: ${arm1.output}"
                }

                arm1Facts == null -> {
                    $$"Arm 1: Lib$.class not found at $$libFacadeFile"
                }

                stringMember == null || stringMember.descriptor != "(Lscala/collection/immutable/Seq;)I" -> {
                    $$"Arm 1: pick$vararg$String missing or wrong descriptor -- measured: $$stringMember, full list: $${arm1Facts.methodSignatures}"
                }

                integerMember == null || integerMember.descriptor != "(Lscala/collection/immutable/Seq;)I" -> {
                    $$"Arm 1: pick$vararg$Integer missing or wrong descriptor -- measured: $$integerMember, full list: $${arm1Facts.methodSignatures}"
                }

                barePick != null -> {
                    "Arm 1: a bare 'pick' member unexpectedly exists -- measured: $barePick"
                }

                else -> {
                    verdict
                }
            }
        }

        // Arm 2 -- separate compilation: consumer sees the callee ONLY through stage1's .tasty/classfiles.
        val stage2Dir = tmp.resolve("stage2")
        val arm2 = ScalaOracle.compile(
            sources = mapOf("C.scala" to consumerSource()),
            outDir = stage2Dir,
            extraClasspath = [stage1Dir],
            options = ["-Werror"],
        )
        val arm2Refs = if (arm2.success) ClassFileFacts.referencesFrom(stage2Dir, "kettle/spike/") else []
        report.appendLine("=== ARM 2: separate compilation (stage2, extraClasspath = stage1 only) ===")
        report.appendLine(consumerSource())
        report.appendLine("compile.success = ${arm2.success}, errorCount = ${arm2.errorCount}")
        report.appendLine(arm2.output)
        report.appendLine("measured references (owner prefix kettle/spike/): $arm2Refs")
        report.appendLine()
        if (verdict.startsWith("@targetName WORKS")) {
            verdict = when {
                !arm2.success || arm2.errorCount != 0 -> {
                    "Arm 2 failed to compile with -Werror: ${arm2.output}"
                }

                arm2Refs.none { it.name == $$"pick$vararg$String" } -> {
                    $$"Arm 2: consumer does not reference pick$vararg$String -- refs were: $$arm2Refs"
                }

                arm2Refs.none { it.name == $$"pick$vararg$Integer" } -> {
                    $$"Arm 2: consumer does not reference pick$vararg$Integer -- refs were: $$arm2Refs"
                }

                arm2Refs.any { it.name == "pick" } -> {
                    "Arm 2: consumer unexpectedly references a bare 'pick' member -- refs were: $arm2Refs"
                }

                else -> {
                    verdict
                }
            }
        }

        // Arm 3 -- real JVM execution: only correct per-overload dispatch yields 12 (2 + 10).
        val arm3Outcome = runCatching {
            ScalaOracle.invokeObjectMethod([stage2Dir, stage1Dir], "kettle.spike.consumer.C", "go")
        }
        report.appendLine("=== ARM 3: real JVM execution ===")
        arm3Outcome.fold(
            onSuccess = { report.appendLine("returned: $it") },
            onFailure = { t ->
                report.appendLine("threw ${t::class.qualifiedName}: ${t.message}")
                report.appendLine(t.stackTraceToString())
            },
        )
        report.appendLine()
        if (verdict.startsWith("@targetName WORKS")) {
            val thrown = arm3Outcome.exceptionOrNull()
            val returned = arm3Outcome.getOrNull()
            verdict = when {
                thrown != null -> "Arm 3 threw ${thrown::class.qualifiedName}: ${thrown.message}"
                returned != 12 -> "Arm 3 returned $returned, expected 12 (only correct per-overload dispatch produces 12)"
                else -> verdict
            }
        }

        report.appendLine("VERDICT: $verdict")
        // Record BEFORE any assertion -- a red run must never destroy its own evidence.
        VarargEvidence.record("40-08-targetname-spike", report.toString())

        // ---- Hard assertions, in arm order. ----
        withClue(
            "expected Arm 0 (two colliding vararg overloads, no @targetName) to fail to compile -- " +
                "premise wrong if it succeeds:\n${arm0.output}",
        ) {
            arm0.success.shouldBeFalse()
        }
        withClue("expected Arm 0's failure to mention a double-definition/same-type-after-erasure collision:\n${arm0.output}") {
            arm0.output should (containIgnoringCase("erasure") or containIgnoringCase("double definition"))
        }

        withClue("expected Arm 1 (@targetName) to compile with -Werror:\n${arm1.output}") {
            arm1.success.shouldBeTrue()
        }
        assertEquals(0, arm1.errorCount)
        requireNotNull(arm1Facts) { $$"Lib$.class not found at $$libFacadeFile" }
        arm1Facts.shouldHaveMethod($$"pick$vararg$String", "(Lscala/collection/immutable/Seq;)I")
        arm1Facts.shouldHaveMethod($$"pick$vararg$Integer", "(Lscala/collection/immutable/Seq;)I")
        withClue($$"no bare 'pick' member may exist on Lib$: $${arm1Facts.methodSignatures}") {
            arm1Facts.methods.filter { it.name == "pick" }.shouldBeEmpty()
        }

        withClue("expected Arm 2 (separate compilation) to compile with -Werror:\n${arm2.output}") {
            arm2.success.shouldBeTrue()
        }
        assertEquals(0, arm2.errorCount)
        withClue($$"expected the consumer to reference pick$vararg$String: $$arm2Refs") {
            arm2Refs shouldExist { it.name == $$"pick$vararg$String" }
        }
        withClue($$"expected the consumer to reference pick$vararg$Integer: $$arm2Refs") {
            arm2Refs shouldExist { it.name == $$"pick$vararg$Integer" }
        }
        withClue("the consumer must not reference a bare 'pick' member: $arm2Refs") {
            arm2Refs.filter { it.name == "pick" }.shouldBeEmpty()
        }

        assertEquals(
            12,
            arm3Outcome.getOrThrow(),
            "expected correct per-overload dispatch (2 from String* + 10 from Integer*)",
        )
    }

    @Test
    @Timeout(value = 20, unit = TimeUnit.MINUTES)
    fun `the TASTY shape of a targetName annotation on a DEFDEF is captured verbatim`(
        @TempDir tmp: Path,
    ) {
        val stage1Dir = tmp.resolve("stage1")
        val arm1 = compileStage1(stage1Dir)
        require(arm1.success && arm1.errorCount == 0) { "stage1 compile failed:\n${arm1.output}" }

        val tastyFile = stage1Dir.resolve("kettle/spike/Lib.tasty")
        withClue("expected kettle/spike/Lib.tasty to exist under $stage1Dir") {
            tastyFile.shouldExist()
        }

        val printedOutcome = runCatching { tastySweep.readTasty(tastyFile) }
        val printed = printedOutcome.getOrElse { t ->
            "TastyPrinter invocation FAILED: ${t::class.qualifiedName}: ${t.message}\n${t.stackTraceToString()}"
        }

        val hasAnnotation = "ANNOTATION" in printed
        val hasTargetName = "targetName" in printed
        val hasStringConst = "STRINGconst" in printed
        val hasPickString = $$"pick$vararg$String" in printed

        val addressBackReferences = ["SHAREDtype", "TYPEREFsymbol", "TERMREFdirect"].filter { it in printed }

        val report = buildString {
            appendLine("Scala matrix leg: ${ScalaOracle.scalaVersion}")
            appendLine("stage1 dir: $stage1Dir")
            appendLine("tasty file: $tastyFile")
            appendLine("TastyPrinter reader: ${tastySweep.readerDescription}")
            appendLine()
            appendLine(printed)
            appendLine()
            appendLine("REFERENCE SHAPE FOR PLAN 40-09")
            appendLine(
                "Annotation node nesting (tag order, as printed): ANNOTATION -> annotation type -> APPLY -> " +
                    "constructor select -> STRINGconst",
            )
            appendLine(
                "Address back-reference sites present in the printed dump that Kettle must instead re-write " +
                    "by name (Scala3TreePickler invariant 1): $addressBackReferences",
            )
        }
        // Record BEFORE any assertion -- a red run must never destroy its own evidence.
        VarargEvidence.record("40-08-targetname-tasty-shape", report)

        withClue("TastyPrinter invocation failed:\n$printed") {
            printedOutcome.isSuccess.shouldBeTrue()
        }
        withClue("expected printed TASTY to contain ANNOTATION:\n$printed") {
            hasAnnotation.shouldBeTrue()
        }
        withClue("expected printed TASTY to contain targetName:\n$printed") {
            hasTargetName.shouldBeTrue()
        }
        withClue("expected printed TASTY to contain STRINGconst:\n$printed") {
            hasStringConst.shouldBeTrue()
        }
        withClue($$"expected printed TASTY to contain pick$vararg$String as a string constant:\n$$printed") {
            hasPickString.shouldBeTrue()
        }
    }
}
