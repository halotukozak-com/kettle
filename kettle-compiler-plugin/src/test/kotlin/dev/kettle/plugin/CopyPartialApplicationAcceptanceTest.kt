package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaCompileResult
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * DEFARG-01 (`.planning/REQUIREMENTS.md`): a Kettle-emitted data class's `copy()` is callable with a
 * PARTIAL argument list (`p.copy(name = "bob")`); every omitted field keeps the RECEIVER's CURRENT value.
 *
 * Rung-3 proof: real kotlinc 2.4.0 -> real Kettle plugin -> real scalac -> real JVM EXECUTION, on BOTH
 * matrix legs, under `-Werror`, dual-channel (`out.kettleWarnings.isEmpty()` AND
 * `out.attribution.runtimeBacking.skipped.isEmpty()`), every positive assertion routed through a real
 * `ScalaOracle.invokeObjectMethod`.
 *
 * LOCKED design (`.planning/phases/14-default-argument-values-full/14-DEFARG-VERDICT.md`): Kettle
 * synthesizes REAL, separate, reduced-arity `copy` overloads whose omitted arguments are read via
 * `ALOAD 0; GETFIELD this.<field>`. It deliberately does NOT reproduce Scala's own
 * `HASDEFAULT` / `DEFAULTGETTER` / `copy$default$N` mechanism, which would require `Scala3TreePickler`
 * name-table + modifier-flag work outside Phase 14's boundary.
 *
 * Documented limitation, asserted explicitly by test 6: where two candidate overloads erase to the same
 * JVM descriptor (`data class Point(val x: Int, val y: Int)` -- drop-x and drop-y both `(I)LPoint;`), the
 * mapper's deterministic first-seen-wins rule keeps only the trailing-suffix drop, so `Point(..).copy(x =
 * 10)` compiles but `Point(..).copy(y = 20)` does not.
 *
 * Do NOT weaken an assertion, drop `-Werror`, or replace `invokeObjectMethod` with a typecheck-only
 * assertion -- a red test here is a production finding to triage.
 */
class CopyPartialApplicationAcceptanceTest {
    private companion object {
        // A String-parameter Kotlin data class's real body carries a kotlinc-inserted
        // Intrinsics.checkNotNullParameter call -- the execution classpath needs kotlin-stdlib too, exactly
        // like DefaultArgumentAcceptanceTest's own idiom.
        val kotlinStdlibJar: Path by lazy {
            Paths.get(
                Class
                    .forName("kotlin.jvm.internal.Intrinsics")
                    .protectionDomain.codeSource.location
                    .toURI(),
            )
        }

        //language=kotlin
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            data class Person(val name: String, val age: Int)

            data class Point(val x: Int, val y: Int)

            data class Trio(val a: String, val b: Int, val c: Boolean)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Copies.kt" to FIXTURE_SOURCE.trimIndent())

    private fun compileConsumer(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        classesDir: Path,
    ): ScalaCompileResult {
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(classesDir, kotlinStdlibJar),
            options = listOf("-Werror"),
        )
    }

    private fun run(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
    ): Any? {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "expected no runtime-backing skips; got: ${out.attribution.runtimeBacking.skipped}",
        )

        val consumerOut = Files.createDirectories(tmp.resolve(name))
        val compiled =
            ScalaOracle.compile(
                mapOf("$name.scala" to source),
                consumerOut,
                extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
                options = listOf("-Werror"),
            )
        assertTrue(compiled.success, "consumer compilation against Kettle TASTY failed:\n" + compiled.output)
        return ScalaOracle.invokeObjectMethod(
            listOf(consumerOut, out.classesDir, kotlinStdlibJar),
            "kettle.consumer.copies.$name",
            "run",
        )
    }

    @Test
    fun `a trailing field can be omitted from copy and keeps its current value`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "CopyTrailing",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyTrailing:
                  def run: String =
                    val p = kettle.sample.Person("ann", 30)
                    val q = p.copy(name = "bob")
                    q.name + ":" + q.age
                """.trimIndent(),
            )
        // 30 can ONLY be the receiver's current `age` field: there is no class default, and a dummy would
        // give 0.
        assertEquals("bob:30", result, "expected copy(name = \"bob\") to keep age = 30; got: $result")
    }

    @Test
    fun `a LEADING field can be omitted when the fields have distinct JVM types`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "CopyLeading",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyLeading:
                  def run: String =
                    val p = kettle.sample.Person("ann", 30)
                    val q = p.copy(age = 31)
                    q.name + ":" + q.age
                """.trimIndent(),
            )
        // copy(Int) survived because it does not collide with copy(String) -- Person's fields differ in
        // JVM type.
        assertEquals("ann:31", result, "expected copy(age = 31) to keep name = \"ann\"; got: $result")
    }

    @Test
    fun `a zero-argument copy returns an equal value`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "CopyZeroArg",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyZeroArg:
                  def run: String =
                    val p = kettle.sample.Person("ann", 30)
                    val q = p.copy()
                    q.name + ":" + q.age + "|" + (p == q).toString
                """.trimIndent(),
            )
        assertEquals("ann:30|true", result, "expected copy() to reproduce an equal Person; got: $result")
    }

    @Test
    fun `the full-arity copy still works unchanged -- regression`(
        @TempDir tmp: Path,
    ) {
        val result =
            run(
                tmp,
                "CopyFullArity",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyFullArity:
                  def run: String =
                    val p = kettle.sample.Person("ann", 30)
                    val q = p.copy("cid", 9)
                    q.name + ":" + q.age
                """.trimIndent(),
            )
        assertEquals("cid:9", result, "expected the full-arity copy(\"cid\", 9) to be unchanged; got: $result")
    }

    @Test
    fun `a three-field data class supports every shipped omission shape`(
        @TempDir tmp: Path,
    ) {
        // The shipped candidate set for Trio(a, b, c) is: full-arity, every trailing-suffix drop
        // (supply [a,b], supply [a], supply []) and every SINGLE non-final-parameter drop (drop b ->
        // supply [a,c]; drop a -> supply [b,c]). A call omitting TWO parameters at once (e.g. bare
        // `copy(c = ...)`, which drops both a and b) is deliberately NOT in scope -- that needs real
        // Scala default-getters (v2+). So this test omits exactly one parameter per call.
        val result =
            run(
                tmp,
                "CopyTrio",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyTrio:
                  private def show(t: kettle.sample.Trio): String = t.a + "/" + t.b + "/" + t.c.toString
                  def run: String =
                    val t = kettle.sample.Trio("a", 1, true)
                    show(t.copy(a = "z")) + "," +
                      show(t.copy(b = 5, c = false)) + "," +
                      show(t.copy(a = "x", c = false))
                """.trimIndent(),
            )
        // copy(a = "z"): supply a -> a="z" b=1 c=true ; copy(b = 5, c = false): drop a -> a="a" b=5 c=false ;
        // copy(a = "x", c = false): drop b -> a="x" b=1 c=false.
        assertEquals(
            "z/1/true,a/5/false,x/1/false",
            result,
            "expected every shipped one-parameter-omission shape on Trio(\"a\", 1, true); got: $result",
        )
    }

    @Test
    fun `a same-JVM-type data class keeps the documented partial -- trailing works, leading does not`(
        @TempDir tmp: Path,
    ) {
        // Positive half: Point(x: Int, y: Int) -- drop-y (the trailing suffix) survives.
        val result =
            run(
                tmp,
                "CopyPointTrailing",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyPointTrailing:
                  def run: String =
                    val p = kettle.sample.Point(1, 2).copy(x = 10)
                    p.x.toString + ":" + p.y.toString
                """.trimIndent(),
            )
        assertEquals("10:2", result, "expected Point(1, 2).copy(x = 10) = (10, 2); got: $result")

        // Negative half, by DESIGN: drop-x and drop-y both erase to (I)Lkettle/sample/Point;, so the
        // mapper's first-seen-wins rule keeps only the trailing drop-y overload. `copy(y = 20)` has no
        // overload to bind to and must fail to compile. Do NOT "fix" this -- satisfying both needs real
        // Scala default-getters (v2+).
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        val leading =
            compileConsumer(
                tmp,
                "CopyPointLeading",
                //language=Scala
                """
                package kettle.consumer.copies

                object CopyPointLeading:
                  def run: String =
                    val p = kettle.sample.Point(1, 2).copy(y = 20)
                    p.x.toString + ":" + p.y.toString
                """.trimIndent(),
                out.classesDir,
            )
        assertFalse(
            leading.success,
            "Point(1, 2).copy(y = 20) MUST NOT compile -- drop-x/drop-y erase identically and the " +
                "first-seen-wins rule keeps only drop-y; scalac said:\n" + leading.output,
        )
    }

    @Test
    fun `no Kettle warning and no runtime-backing skip is produced for any of these fixtures`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        assertTrue(
            out.kettleWarnings.isEmpty(),
            "the silent collision rule must be genuinely silent; kettleWarnings: ${out.kettleWarnings}",
        )
        assertTrue(
            out.attribution.runtimeBacking.skipped.isEmpty(),
            "every synthesized copy overload must have real runtime backing; skipped: " +
                "${out.attribution.runtimeBacking.skipped}",
        )
    }
}
