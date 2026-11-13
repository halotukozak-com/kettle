package halotukozak.kettle.consumer

import io.kotest.assertions.throwables.shouldThrow
import io.kotest.matchers.string.shouldContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Path

/**
 * Direct, unit-level regression fixture for checkRuntimeBackingSidecarExpectation's own decision boundary
 * -- proof the guard still catches a genuine mapper/emission regression that silently drops expected
 * runtime backing, independent of a full real-jar derivation.
 */
class WholeJarSidecarGuardTest {
    @Test
    fun `throws when a sidecar was expected but none exists on disk`(
        @TempDir work: Path,
    ) {
        val thrown = shouldThrow<IllegalStateException> {
            checkRuntimeBackingSidecarExpectation(work, expectedSidecarCount = 1)
        }
        thrown.message.orEmpty() shouldContain "RuntimeBackingPass would silently no-op"
    }

    @Test
    fun `does not throw when zero sidecars were expected, even with none on disk`(
        @TempDir work: Path,
    ) {
        checkRuntimeBackingSidecarExpectation(work, expectedSidecarCount = 0)
    }
}
