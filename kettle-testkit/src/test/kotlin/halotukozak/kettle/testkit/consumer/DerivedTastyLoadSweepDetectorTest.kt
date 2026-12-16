package halotukozak.kettle.testkit.consumer

import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import org.junit.jupiter.api.Test

class DerivedTastyLoadSweepDetectorTest {
    @Test
    fun `member names containing Exception are not flagged`() {
        val dump = """
            Names:
              25: thrownException
              33: cancellationExceptionMessage
              34: java.lang.IllegalStateException
        """.trimIndent()
        DerivedTastyLoadSweep.brokenReaderLine(dump).shouldBeNull()
    }

    @Test
    fun `a thrown exception line is flagged`() {
        val dump = "Names:\n  1: foo\njava.lang.IllegalStateException: boom\n\tat dotty.Foo.bar(Foo.scala:1)"
        DerivedTastyLoadSweep.brokenReaderLine(dump) shouldEqual "java.lang.IllegalStateException: boom"
    }

    @Test
    fun `a stack frame or reader marker is flagged`() {
        DerivedTastyLoadSweep.brokenReaderLine("x\nat dotty.Foo.bar(Foo.scala:1)") shouldEqual
            "at dotty.Foo.bar(Foo.scala:1)"
        DerivedTastyLoadSweep.brokenReaderLine("file is broken, see below") shouldEqual "file is broken, see below"
    }
}
