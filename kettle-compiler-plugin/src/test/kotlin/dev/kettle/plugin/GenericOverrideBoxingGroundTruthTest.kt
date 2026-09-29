package dev.kettle.plugin

import dev.kettle.plugin.support.KettleCompilation
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * MEASUREMENT ONLY -- real kotlinc + real javap, no production code touched.
 *
 * Extends the already-measured return-position generic-interface-override boxing finding
 * (a concrete subclass implementing a generic interface bound to a primitive-backed type argument
 * never gets a raw primitive descriptor for the overriding member) to two genuinely unmeasured
 * shapes: a PARAMETER-position override, and an override position that is BOTH inherited-generic
 * AND nullable.
 */
class GenericOverrideBoxingGroundTruthTest {
    private fun javap(classesDir: Path, className: String): String {
        val javapBin = Path.of(System.getProperty("java.home"), "bin", "javap").toString()
        val process = ProcessBuilder(javapBin, "-p", "-s", "-c", "-classpath", classesDir.toString(), className)
            .redirectErrorStream(true)
            .start()
        val output = process.inputStream.bufferedReader().readText()
        val exit = process.waitFor()
        check(exit == 0) { "javap failed (exit $exit) for $className:\n$output" }
        return output
    }

    @Test
    fun `real kotlinc parameter-position and nullable-interaction generic-override boxing`(
        @TempDir tmp: Path,
    ) {
        val classesDir = Files.createDirectories(tmp.resolve("classes"))
        val result = KettleCompilation.compile(
            "GComparator.kt" to COMPARATOR_FIXTURE,
            "GBox.kt" to BOX_FIXTURE,
            workingDir = tmp.toFile(),
            outputDir = classesDir.toFile(),
        )
        check(result.success) { "reference compile failed:\n" + result.messages }

        val comparatorOutput = javap(classesDir, "kettle.sample.IntComparator")
        val boxOutput = javap(classesDir, "kettle.sample.IntBox")

        println("[GenericOverrideBoxingGroundTruthTest] javap -p -s -c kettle.sample.IntComparator\n$comparatorOutput")
        println("[GenericOverrideBoxingGroundTruthTest] javap -p -s -c kettle.sample.IntBox\n$boxOutput")

        // MEASURED: unlike the already-known return-position shape (AppliedIntRepo.of(), where NEITHER the
        // specialized nor the bridge method is raw-primitive-shaped), the specialized PARAMETER-position
        // override keeps its raw primitive descriptor `(II)I` -- real kotlinc's synthetic Object-erased
        // bridge does the unboxing itself (checkcast to Number, then Number.intValue()) before delegating to
        // the primitive-taking specialized method. Parameter position does NOT need the same boxing
        // treatment as return position.
        assertTrue(
            comparatorOutput.contains(PARAM_SPECIALIZED_DESCRIPTOR),
            "expected the specialized cmp override to keep descriptor $PARAM_SPECIALIZED_DESCRIPTOR; " +
                "real javap:\n$comparatorOutput",
        )
        assertTrue(
            comparatorOutput.contains(PARAM_BRIDGE_DESCRIPTOR),
            "expected the synthetic bridge to carry descriptor $PARAM_BRIDGE_DESCRIPTOR; real javap:\n$comparatorOutput",
        )
        assertTrue(
            comparatorOutput.contains("Number.intValue"),
            "expected the bridge to unbox via Number.intValue, proving the boxing/unboxing conversion lives " +
                "entirely in the bridge, never in the specialized method's own descriptor; real javap:\n$comparatorOutput",
        )

        // MEASURED: the nullable-interaction shape's specialized override is ALREADY boxed to Integer --
        // driven entirely by the EXISTING NULLABLE_PRIMITIVE_BOXES trigger (Int? boxes regardless of
        // override status), independent of any new override-aware trigger. The two triggers do not conflict
        // because, for this shape, the nullable trigger alone already produces the correct descriptor.
        assertTrue(
            boxOutput.contains(NULLABLE_OVERRIDE_SPECIALIZED_DESCRIPTOR),
            "expected the specialized getOrNull override to carry descriptor " +
                "$NULLABLE_OVERRIDE_SPECIALIZED_DESCRIPTOR; real javap:\n$boxOutput",
        )
        assertTrue(
            boxOutput.contains(NULLABLE_OVERRIDE_BRIDGE_DESCRIPTOR),
            "expected the synthetic bridge to carry descriptor $NULLABLE_OVERRIDE_BRIDGE_DESCRIPTOR; " +
                "real javap:\n$boxOutput",
        )
    }

    companion object {
        // MEASURED (2026-09-29): real kotlinc's specialized `IntComparator.cmp` override -- the PARAMETER
        // types stay raw `int`, not boxed `Integer`, unlike the already-known return-position shape.
        const val PARAM_SPECIALIZED_DESCRIPTOR: String = "public int cmp(int, int);\n    descriptor: (II)I"

        // MEASURED (2026-09-29): the synthetic Object-erased bridge kotlinc generates alongside it, which
        // does the unboxing itself before delegating to the specialized method above.
        const val PARAM_BRIDGE_DESCRIPTOR: String =
            "public int cmp(java.lang.Object, java.lang.Object);\n    descriptor: (Ljava/lang/Object;Ljava/lang/Object;)I"

        // MEASURED (2026-09-29): `IntBox.getOrNull`'s specialized override -- already `Integer`-shaped,
        // driven by the nullable return type alone (the EXISTING NULLABLE_PRIMITIVE_BOXES trigger), not by
        // any override-of-a-bare-type-parameter signal.
        const val NULLABLE_OVERRIDE_SPECIALIZED_DESCRIPTOR: String =
            "public java.lang.Integer getOrNull();\n    descriptor: ()Ljava/lang/Integer;"

        // MEASURED (2026-09-29): the synthetic Object-erased bridge alongside it.
        const val NULLABLE_OVERRIDE_BRIDGE_DESCRIPTOR: String =
            "public java.lang.Object getOrNull();\n    descriptor: ()Ljava/lang/Object;"

        //language=kotlin
        const val COMPARATOR_FIXTURE = """
            package kettle.sample

            interface GComparator<T> {
                fun cmp(a: T, b: T): Int
            }

            class IntComparator : GComparator<Int> {
                override fun cmp(a: Int, b: Int): Int = a - b
            }
            """

        //language=kotlin
        const val BOX_FIXTURE = """
            package kettle.sample

            interface GBox<T> {
                fun getOrNull(): T?
            }

            class IntBox(private val n: Int?) : GBox<Int> {
                override fun getOrNull(): Int? = n
            }
            """
    }
}
