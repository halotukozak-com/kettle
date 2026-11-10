package dev.kettle.plugin.fixture

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * Unit coverage of the opt-in emit-time checks a fixture folder can declare in `setup.properties` (plus an
 * optional `expected.warnings` file): parsing, fail-fast on unknown input, the pure violation logic with a
 * positive and a negative control per check, and one end-to-end negative control proving a warning-emitting
 * fixture really FAILS `no-kettle-warnings` through the real runner.
 */
class PluginDeriveEmitChecksTest {
    private fun setup(dir: Path, vararg extraLines: String): Path {
        val file = dir.resolve("setup.properties")
        Files.writeString(
            file,
            (
                [
                    "description=d",
                    "mode=new-plugin-derive",
                    "entryPoint=a.B.run",
                    "expect=success",
                ] + extraLines
                ).joinToString("\n"),
        )
        return file
    }

    private fun observation(
        warnings: List<String>? = [],
        skips: List<String> = [],
        files: List<String>? = [],
    ) = EmitObservation(warnings, skips, files)

    @Test
    fun `a setup without emit keys has no emit checks`(@TempDir dir: Path) {
        assertEquals(EmitChecks.NONE, PluginDeriveFixtureSpec.parse(setup(dir)).emitChecks)
    }

    @Test
    fun `unknown emitChecks tokens, unknown keys and a scope without its check fail fast`(@TempDir dir: Path) {
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-such-check"))
        }
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(setup(dir, "noSuchKey=1"))
        }
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(setup(dir, "runtimeBackingSkipScope=x/Y"))
        }
    }

    @Test
    fun `expected warnings cannot be combined with no-kettle-warnings`(@TempDir dir: Path) {
        Files.writeString(dir.resolve("expected.warnings"), "Foo")
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-kettle-warnings"))
        }
    }

    @Test
    fun `no-kettle-warnings passes on a clean emit and fails on a warning`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-kettle-warnings")).emitChecks
        assertTrue(checks.violations(observation(warnings = [])).isEmpty())
        assertFalse(checks.violations(observation(warnings = ["Kettle: refused Foo.bar"])).isEmpty())
    }

    @Test
    fun `no-runtime-backing-skips honours its scope`(@TempDir dir: Path) {
        val unscoped = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-runtime-backing-skips")).emitChecks
        assertTrue(unscoped.violations(observation(skips = [])).isEmpty())
        assertFalse(unscoped.violations(observation(skips = ["a/B skipped"])).isEmpty())

        val scoped = PluginDeriveFixtureSpec
            .parse(setup(dir, "emitChecks=no-runtime-backing-skips", "runtimeBackingSkipScope=a/B"))
            .emitChecks
        assertTrue(scoped.violations(observation(skips = ["a/Other skipped"])).isEmpty())
        assertFalse(scoped.violations(observation(skips = ["a/B skipped"])).isEmpty())
    }

    @Test
    fun `noWarningsMentioning flags only a warning that names the symbol`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "noWarningsMentioning=inList, unrelated")).emitChecks
        assertTrue(checks.violations(observation(warnings = ["Kettle: refused other"])).isEmpty())
        assertFalse(checks.violations(observation(warnings = ["Kettle: refused inList"])).isEmpty())
    }

    @Test
    fun `expectClassWithoutTasty needs the class present and the tasty absent`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "expectClassWithoutTasty=p.Anno")).emitChecks
        assertTrue(checks.violations(observation(files = ["p/Anno.class"])).isEmpty())
        assertFalse(checks.violations(observation(files = ["p/Anno.class", "p/Anno.tasty"])).isEmpty())
        assertFalse(checks.violations(observation(files = ["p/Other.class"])).isEmpty())
    }

    @Test
    fun `a check that needs an unobservable channel fails loudly instead of passing vacuously`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-kettle-warnings")).emitChecks
        assertThrows(IllegalStateException::class.java) { checks.violations(observation(warnings = null)) }
    }

    @Test
    fun `expected warnings need exact count and one distinct match per paragraph`(@TempDir dir: Path) {
        Files.writeString(dir.resolve("expected.warnings"), "Labeled\nLabeled.kt\n[default argument\n\nOther")
        val checks = PluginDeriveFixtureSpec.parse(setup(dir)).emitChecks
        val labeled = "Kettle: Labeled.kt: Labeled refused [default argument; tracked]"
        val other = "Kettle: Other.kt: Other refused"
        assertTrue(checks.violations(observation(warnings = [labeled, other])).isEmpty())
        assertFalse(checks.violations(observation(warnings = [labeled])).isEmpty())
        assertFalse(checks.violations(observation(warnings = [labeled, other, "Kettle: third"])).isEmpty())
        assertFalse(checks.violations(observation(warnings = [labeled, "Kettle: Labeled.kt: Labeled [default argument]"])).isEmpty())
    }

    @Test
    fun `the runner fails a warning-emitting fixture under no-kettle-warnings and passes it under expected warnings`(
        @TempDir tmp: Path,
    ) {
        fun fixture(name: String, vararg extra: String): Path {
            val dir = Files.createDirectories(tmp.resolve(name))
            Files.writeString(
                dir.resolve("Labeled.kt"),
                """
                package kettle.sample

                class Labeled(val tag: String, val count: Int) {
                    constructor(tag: String, count: Int = 7, extra: Boolean) : this(tag, if (extra) count + 1 else count)

                    fun render(): String = tag + ":" + count
                }
                """.trimIndent(),
            )
            Files.writeString(
                dir.resolve("Run.scala"),
                """
                package kettle.consumer.checks

                object Run {
                  def run: String = new kettle.sample.Labeled("x", 2).render()
                }
                """.trimIndent(),
            )
            Files.writeString(dir.resolve("expected.check"), "x:2")
            setup(dir, *extra)
            Files.writeString(
                dir.resolve("setup.properties"),
                Files.readString(dir.resolve("setup.properties")).replace("a.B.run", "kettle.consumer.checks.Run.run"),
            )
            return dir
        }

        val negative = PluginDeriveFixtureRunner.run(
            fixture("negative", "emitChecks=no-kettle-warnings"),
            Files.createDirectories(tmp.resolve("negative-tmp")),
        )
        assertFalse(negative.passed, "a fixture that emits a Kettle warning must fail no-kettle-warnings")

        val positiveDir = fixture("positive")
        Files.writeString(positiveDir.resolve("expected.warnings"), "Labeled")
        val positive = PluginDeriveFixtureRunner.run(positiveDir, Files.createDirectories(tmp.resolve("positive-tmp")))
        assertTrue(positive.passed, positive.failureMessage)
    }
}
