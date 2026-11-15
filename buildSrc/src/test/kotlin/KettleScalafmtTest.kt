import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KettleScalafmtTest {
    @Test
    fun `reads the pinned version from the config`() {
        val conf = "version = \"3.11.5\"\nrunner.dialect = scala3\n"
        assertEquals("3.11.5", scalafmtVersion(conf))
    }

    @Test
    fun `a config without a version is rejected`() {
        assertFailsWith<IllegalArgumentException> { scalafmtVersion("runner.dialect = scala3\n") }
    }

    @Test
    fun `hand-written sources are formatted`() {
        assertTrue(isScalafmtSource("kettle-runtime/src/main/scala/halotukozak/kettle/runtime/suspend.scala"))
        assertTrue(isScalafmtSource("kettle-runtime/src/test/scala/halotukozak/kettle/runtime/ToSuspendTest.scala"))
        assertTrue(isScalafmtSource("kettle-sbt-plugin/src/main/scala/halotukozak/kettle/sbt/KettlePlugin.scala"))
        assertTrue(isScalafmtSource("examples/feature-showcase/scala-consumer/Main.scala"))
    }

    @Test
    fun `fixtures and expected outputs are not formatted`() {
        assertFalse(isScalafmtSource("kettle-compiler-plugin/src/test/resources/cases/a/expected/Foo.scala"))
        assertFalse(isScalafmtSource("kettle-testkit/src/test/resources/Foo.scala"))
    }

    @Test
    fun `planning notes and build output are not formatted`() {
        assertFalse(isScalafmtSource(".planning/phases/x/Sample.scala"))
        assertFalse(isScalafmtSource("kettle-runtime/build/generated/Foo.scala"))
        assertFalse(isScalafmtSource("examples/feature-showcase/scala-consumer/target/Foo.scala"))
        assertFalse(isScalafmtSource("examples/feature-showcase/scala-consumer/out/Foo.scala"))
        assertFalse(isScalafmtSource(".claude/worktrees/a/kettle-runtime/src/main/scala/Foo.scala"))
    }

    @Test
    fun `only scala files are selected`() {
        assertFalse(isScalafmtSource("kettle-runtime/src/main/kotlin/Foo.kt"))
        assertFalse(isScalafmtSource("kettle-runtime/src/main/scala/Foo.sbt"))
    }
}
