import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class KettleKtlintTest {
    @Test
    fun `a file ktlint cannot parse is reported as a violation naming the file`() {
        val run = KtlintRun(
            stdout = "kettle-core/src/main/kotlin/Broken.kt:3:1: Not a valid Kotlin file (expecting an element)\n",
            stderr = "",
            crashed = false,
        )
        assertEquals(1, run.violations.size)
        assertTrue("kettle-core/src/main/kotlin/Broken.kt" in run.violations.single())
    }

    @Test
    fun `ordinary findings are violations too`() {
        val run = KtlintRun(
            stdout = "kettle-core/src/main/kotlin/A.kt:1:1: Unexpected blank line(s) (standard:no-blank-line)\n",
            stderr = "",
            crashed = false,
        )
        assertEquals(1, run.violations.size)
    }
}
