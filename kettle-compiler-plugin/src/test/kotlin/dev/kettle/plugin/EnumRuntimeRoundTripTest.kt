package dev.kettle.plugin

import dev.kettle.plugin.support.KettleEmittedClasspath
import dev.kettle.plugin.support.RuntimeContract
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * The third and final rung of evidence: a real Scala 3 consumer of a Kettle-emitted enum,
 * compiled by REAL `scalac` (not merely typechecked, per `SimpleEnumAcceptanceTest`; not merely
 * reflectively probed, per `EnumRuntimeBackingTest`) EXECUTES on a real JVM -- construction via
 * `Color.RED`, `Color.values`, `Color.valueOf`, `Color.fromOrdinal`, `.ordinal`, and an exhaustive
 * `match` all return correct values, with the `match` compiled `-Werror` to prove real exhaustiveness
 * checking (not merely that it happens to compile).
 *
 * Mirrors [DataClassRuntimeRoundTripTest]'s structure exactly, for `Color`.
 */
class EnumRuntimeRoundTripTest {
    companion {
        private fun colorOutput(tmp: Path) = KettleEmittedClasspath.from(tmp, RuntimeContract.COLOR_SOURCE)
    }

    @Test
    fun `RuntimeContract missingFrom is empty for the Color-owned contract after this round trip`(
        @TempDir tmp: Path,
    ) {
        val out = colorOutput(tmp)

        val missing = RuntimeContract
            .missingFrom(out.classesDir)
            .filter { it.ownerInternalName.startsWith("kettle/sample/Color") }

        withClue("Color-owned members still missing after real-scalac execution") { missing.shouldBeEmpty() }
    }
}
