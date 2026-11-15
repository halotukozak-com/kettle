package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.testing.shouldHaveEntryContainingAll
import halotukozak.kettle.plugin.testing.shouldHaveNoEntryContaining
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * A Kotlin `inline fun <reified T>` is refused with a located, categorised warning and excluded from
 * Kettle-emitted TASTY entirely — NOT silently mapped as an ordinary generic method.
 *
 * **Found, not assumed** (2026-08-29, root-causing `examples/feature-showcase`'s original "no direct TASTY
 * analog" framing): `UnsupportedConstruct.REIFIED_TYPE_PARAMETER` existed in the model but was NEVER
 * actually checked anywhere — `className<T>(): String = T::class.java.simpleName` compiled straight through
 * as an ordinary generic method, typechecked fine from a real Scala 3 consumer (`className[String]()`), and
 * THREW at runtime (`InvocationTargetException`) the moment it was actually called — a real, previously-
 * undocumented correctness defect (silently broken, not merely unimplemented). Root cause: reification is
 * achieved ENTIRELY by kotlinc inlining the function's SOURCE at every real call site, substituting the
 * concrete type argument directly; the function's own separately-compiled fallback method (kept for Java
 * interop/reflection) carries no parameter conveying that type info at all, so invoking it directly --
 * unavoidable for a Scala caller, which cannot inline Kotlin source -- has no correct behavior to fall back
 * to. `KTypeParam.isReified` (newly threaded through from `IrTypeParameter.isReified`) lets
 * `KotlinToScala3Mapper.mapFunction` refuse the WHOLE function up front, matching the already-established
 * "skip-with-warning" pattern (`UnsupportedFeatureSkipAcceptanceTest`) instead of exposing a runtime trap.
 */
class ReifiedTypeParameterAcceptanceTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            import kotlin.reflect.typeOf

            inline fun <reified T> isInstanceOfT(x: Any?): Boolean = x is T

            inline fun <reified T> classNameOfT(): String = typeOf<T>().toString()

            fun greet(name: String): String = "hello " + name
            """
    }

    private fun fixture(tmp: Path) = KettleEmittedClasspath.from(tmp, "Reified.kt" to FIXTURE_SOURCE.trimIndent())

    // KNOWN-GAP: a typeOf marker is refused; flips when reified functions needing a generic KType are supported
    @Test
    fun `a reified function whose body needs typeOf is refused with a located, categorised warning naming its category`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        // An is-check is rewritten into a ClassTag-taking variant and so is no longer refused.
        out.kettleWarnings shouldHaveNoEntryContaining "isInstanceOfT"
        out.kettleWarnings.shouldHaveEntryContainingAll("classNameOfT", "reified type parameter")
        // The ORDINARY declaration alongside them must NOT be refused -- one unrepresentable declaration
        // doesn't sacrifice the rest of the module.
        out.kettleWarnings shouldHaveNoEntryContaining "greet"
    }
}
