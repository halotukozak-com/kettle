package halotukozak.kettle.plugin

import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.contextParametersFlagArgs
import io.kotest.matchers.collections.shouldBeEmpty
import org.intellij.lang.annotations.Language
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Proves the ordinary-function shape by real composition: a Kotlin (non-suspend) top-level
 * function returning/taking `kotlin.Result<T>` DIRECTLY goes through the full real pipeline (real kotlinc
 * -> Kettle plugin -> real scalac -> real JVM) and round-trips correctly on both return and parameter
 * positions, both success and failure bodies -- the new `DIRECT_BOX_BRIDGE` runtime backing genuinely
 * `box-impl`s the raw return / `unbox-impl`s the incoming argument, not merely typechecks.
 *
 * `kotlin.Result` has no INSTANCE-dispatchable `isSuccess`/`getOrThrow` (real kotlinc compiles those
 * `-impl`-suffixed and STATIC-only); its own instance-overridden `toString()` IS
 * real and dispatchable (`Success(42)`/`Failure(<exception>)`, ground-truth measured), so THAT is what a
 * genuine Scala consumer -- unaware of Kotlin's own synthetic instance-dispatch conventions -- can actually
 * call to inspect a returned `Result` instance.
 */
class ResultValueClassRuntimeRoundTripTest {
    companion {
        //language=kotlin
        const val FIXTURE_SOURCE = """
            package kettle.sample

            class BoomException(message: String) : RuntimeException(message)

            fun ordinaryResultOk(x: Int): Result<Int> = Result.success(x + 1)
            fun ordinaryResultFail(x: Int): Result<Int> = Result.failure(BoomException("ordinary failure"))
            fun ordinaryResultParam(r: Result<Int>): Boolean = r.isSuccess
        """

        //language=kotlin
        const val RECEIVER_FIXTURE_SOURCE = """
            package kettle.sample.receiver

            class Peeker { fun Result<Int>.peek(): String = "peek:" + getOrNull() }

            fun ok(x: Int): Result<Int> = Result.success(x)
            fun <A, B> Result<A>.flatMapR(transform: (A) -> Result<B>): Result<B> = fold({ transform(it) }, { Result.failure(it) })
            fun Result<Int>.describe(): String = "seen:" + getOrNull()
            fun ((Int) -> Int).asResult(seed: Int): Result<Int> = Result.success(this(seed))
        """

        //language=kotlin
        const val CONTEXT_RECEIVER_FIXTURE_SOURCE = """
            package kettle.sample.ctxreceiver

            class Tag(val label: String)

            fun ok(x: Int): Result<Int> = Result.success(x)
            context(tag: Tag) fun Result<Int>.tagged(): String = tag.label + ":" + getOrNull()
        """

        fun fixture(
            tmp: Path,
            @Language("kotlin") source: String = FIXTURE_SOURCE,
        ) = KettleEmittedClasspath.from(
            tmp,
            "OrdinaryResult.kt" to source.trimIndent(),
            extraArgs = contextParametersFlagArgs(),
        )

        /** [ordinaryResultOk]/[ordinaryResultFail]/[ordinaryResultParam]'s own ordinary same-named
         *  [halotukozak.kettle.emitter.classfile.RuntimeBackingSpec.Forwarder] attempt used to be built regardless
         *  of the bridge -- its own descriptor assumed the TASTY-declared `Lkotlin/Result;` shape, which
         *  real kotlinc's bare-`Object` direct-position host never has. `methodForwarders` now suppresses
         *  that duplicate attempt once a `DIRECT_BOX_BRIDGE` actually backs the same def, so this fixture
         *  produces zero diagnostics -- not merely the previously-tolerated, always-expected skip set. */
        fun assertNoSkips(skipped: List<String>) {
            skipped.shouldBeEmpty()
        }
    }

    @Test
    fun `zero diagnostics -- ordinaryResultOk-Fail-Param are never refused as VALUE_CLASS`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp)
        out.kettleWarnings.shouldBeEmpty()
        assertNoSkips(out.attribution.runtimeBacking.skipped)
    }

    @Test
    fun `Result receivers derive with zero skips and zero warnings`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, RECEIVER_FIXTURE_SOURCE)
        out.kettleWarnings.shouldBeEmpty()
        assertNoSkips(out.attribution.runtimeBacking.skipped)
    }

    @Test
    fun `Result context-parameter receivers derive with zero skips and zero warnings`(
        @TempDir tmp: Path,
    ) {
        val out = fixture(tmp, CONTEXT_RECEIVER_FIXTURE_SOURCE)
        // Empty kettleWarnings also proves no refusal fires for a context-parameter function sharing a
        // receiver -- the refusal gates run ahead of emission, so a warning would have appeared here.
        out.kettleWarnings.shouldBeEmpty()
        assertNoSkips(out.attribution.runtimeBacking.skipped)
    }
}
