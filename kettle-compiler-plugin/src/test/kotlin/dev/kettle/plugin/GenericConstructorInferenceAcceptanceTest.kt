package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.testkit.ScalaOracle
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Row 27 (`.planning/FEATURE-PARITY.md`, found 2026-08-29 building `examples/feature-showcase`): Scala 3's
 * own type-argument INFERENCE against a Kettle-emitted GENERIC class's primary constructor — `new
 * Box(Circle(1.0))` (type argument omitted, meant to be INFERRED), and Scala 3's "Creator Applications"
 * bare-`Foo(args)`-without-`new` sugar (`Box(Circle(1.0))`) — used to fail to typecheck with
 * `Found: Circle, Required: Nothing & Box#T`, even though the EXPLICIT-type-argument form (`new
 * Box[Circle](Circle(1.0))`) always worked fine.
 *
 * **Root cause, measured and CORRECTED (11-02 spike, re-confirmed 16-01, fixed 16-02).** The original
 * hypothesis in this KDoc — that real scalac pickles a class's own primary constructor's type-parameter
 * clause as a `SHAREDtype` address back-reference to the SAME type-parameter symbol the enclosing class
 * declares, requiring genuine cross-`TEMPLATE`/`DEFDEF` address bookkeeping — was WRONG. `Row27GroundTruthTest`
 * (the permanent measurement pin) found real scalac instead writes the primary constructor **exactly like a
 * generic method**: a FRESH `TYPEPARAM` node inside the constructor's own `DEFDEF` (not a back-reference to
 * the class-level `TYPEPARAM`), and every reference to that parameter from a constructor value-parameter's
 * type is a `TYPEREFdirect` byte-address reference to that FRESH local `TYPEPARAM` — the SAME DEFDEF-local
 * `Picked`/`Patch`/`resolvePatches` machinery 08-06 already added for a method's own type parameter, not a
 * cross-scope mechanism at all:
 *
 * > Phase 16 (GENINFER-02) adds a SECOND narrow exception, structurally identical to 08-06's: a generic
 * > class's PRIMARY CONSTRUCTOR is pickled exactly like a generic method. It gets its own `patchScopeCounter`
 * > scope; each class type parameter is re-emitted in the constructor `DEFDEF` as a FRESH `TYPEPARAM` node
 * > (real scalac does the same — `Row27GroundTruthTest`), labelled at local offset 0; and every constructor
 * > value-parameter type that references one of those parameters is written `IDENTtpt(name) ->
 * > TYPEREFdirect(<address>)` via `selfAwareTpt`, not the owner-qualified by-name `Box#T` chain `identTpt`
 * > produced before. Reference and target are both inside the one `DEFDEF`, so this is still DEFDEF-local:
 * > `pickle()`'s single `resolvePatches()` call resolves it. A non-generic class emits byte-for-byte the same
 * > output as before.
 *
 * (`11-ROW-27-VERDICT.md` § Prototype; the identical paragraph is pasted into `Scala3TreePickler`'s own class
 * KDoc.) `Scala3TreePickler.primaryConstructor` was changed accordingly (16-02) — `constructorLevelTypeParam`
 * (plain, no label scope) + `identTpt` (owner-qualified by-name) were replaced by
 * `selfAwareConstructorLevelTypeParam` + `selfAwareTpt`, copying `defDef()`'s own generic-method idiom
 * verbatim. This test class now VERIFIES row 27 is fixed — it no longer pins broken behaviour. See
 * `Row27GroundTruthTest` (the measurement pin, native-scalac-only, unedited) and `11-ROW-27-VERDICT.md` (the
 * verdict document) for the full account.
 */
class GenericConstructorInferenceAcceptanceTest {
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
        const val FIXTURE_SOURCE =
            """
            package kettle.sample

            class Box<out T>(val value: T)

            class Circle(val radius: Double)

            class Pair<A, B>(val a: A, val b: B)

            class Tag(val name: String)
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "GenericCtor.kt" to FIXTURE_SOURCE.trimIndent())

    private fun compile(
        tmp: Path,
        name: String,
        @Language("Scala") source: String,
        werror: Boolean = true,
    ): dev.kettle.testkit.ScalaCompileResult {
        val out = fixture(tmp)
        assertTrue(out.kettleWarnings.isEmpty(), "expected no Kettle warnings; got: ${out.kettleWarnings}")
        val consumerOut = Files.createDirectories(tmp.resolve(name))
        return ScalaOracle.compile(
            mapOf("$name.scala" to source),
            consumerOut,
            extraClasspath = listOf(out.classesDir, kotlinStdlibJar),
            options = if (werror) listOf("-Werror") else emptyList(),
        )
    }

    @Test
    fun `an explicit type argument always works -- regression control, and every other test's own workaround`(
        @TempDir tmp: Path,
    ) {
        val compiled =
            compile(
                tmp,
                "ExplicitTypeArg",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Box, Circle}

                object ExplicitTypeArg:
                  def run: Double =
                    val b: Box[Circle] = new Box[Circle](new Circle(1.0))
                    b.value.radius
                """.trimIndent(),
            )
        assertTrue(compiled.success, "explicit type argument should always typecheck:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, fixture(tmp).classesDir, kotlinStdlibJar),
                "kettle.consumer.genericctor.ExplicitTypeArg",
                "run",
            )
        assertEquals(1.0, result, "expected b.value.radius = 1.0; got: $result")
    }

    @Test
    fun `an inferred type argument via new resolves T (row 27 fixed)`(
        @TempDir tmp: Path,
    ) {
        val compiled =
            compile(
                tmp,
                "InferredWithNew",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Box, Circle}

                object InferredWithNew:
                  def run: Double =
                    val b = new Box(new Circle(1.0))
                    b.value.radius
                """.trimIndent(),
            )
        assertTrue(compiled.success, "new Box(Circle(1.0)) should infer T = Circle:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, fixture(tmp).classesDir, kotlinStdlibJar),
                "kettle.consumer.genericctor.InferredWithNew",
                "run",
            )
        assertEquals(1.0, result, "expected b.value.radius = 1.0; got: $result")
    }

    @Test
    fun `bare construction with no new also resolves T (Creator Applications, row 27 fixed)`(
        @TempDir tmp: Path,
    ) {
        val compiled =
            compile(
                tmp,
                "BareConstruction",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Box, Circle}

                object BareConstruction:
                  def run: Double =
                    val b = kettle.sample.Box(new Circle(1.0))
                    b.value.radius
                """.trimIndent(),
            )
        assertTrue(compiled.success, "bare Box(Circle(1.0)) should infer T = Circle:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, fixture(tmp).classesDir, kotlinStdlibJar),
                "kettle.consumer.genericctor.BareConstruction",
                "run",
            )
        assertEquals(1.0, result, "expected b.value.radius = 1.0; got: $result")
    }

    /**
     * Multi-type-parameter inference is proven to WORK end to end (`Pair(x, y)` infers BOTH `A` and `B`),
     * but no PARTIAL-inference machinery is built — `Pair<String, ?>` (only one type argument supplied,
     * the other left to be inferred) is out of scope; see `16-CONTEXT.md`.
     */
    @Test
    fun `a two-type-parameter generic class infers both type arguments`(
        @TempDir tmp: Path,
    ) {
        val compiled =
            compile(
                tmp,
                "PairInference",
                //language=Scala
                """
                package kettle.consumer.genericctor
                import kettle.sample.{Pair, Tag, Circle}

                object PairInference:
                  def run: String =
                    val p = kettle.sample.Pair(new Tag("k"), new Circle(2.0))
                    p.a.name + ":" + p.b.radius
                """.trimIndent(),
            )
        assertTrue(compiled.success, "Pair(x, y) should infer both A and B:\n" + compiled.output)
        val result =
            ScalaOracle.invokeObjectMethod(
                listOf(compiled.outDir, fixture(tmp).classesDir, kotlinStdlibJar),
                "kettle.consumer.genericctor.PairInference",
                "run",
            )
        assertEquals("k:2.0", result, "expected p.a.name + \":\" + p.b.radius = k:2.0; got: $result")
    }
}
