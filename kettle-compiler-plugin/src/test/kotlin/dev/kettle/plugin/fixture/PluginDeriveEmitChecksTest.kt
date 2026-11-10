package dev.kettle.plugin.fixture

import dev.kettle.plugin.support.contextParametersFlagArgs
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
        derivedSkips: List<String>? = null,
    ) = EmitObservation(warnings, skips, files, derivedSkips)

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

    private fun rawSetup(dir: Path, vararg lines: String): Path {
        val file = dir.resolve("setup.properties")
        Files.writeString(file, (["description=d", "mode=new-plugin-derive"] + lines).joinToString("\n"))
        return file
    }

    private fun fixtureDir(
        root: Path,
        name: String,
        scala: String,
        vararg setupLines: String,
        check: String? = "ok",
        kotlin: String = "package kettle.sample\n\nclass Fx { fun v(): String = \"ok\" }",
    ): Path {
        val dir = Files.createDirectories(root.resolve(name))
        Files.writeString(dir.resolve("Fx.kt"), kotlin)
        Files.writeString(dir.resolve("Run.scala"), scala)
        if (check != null) Files.writeString(dir.resolve("expected.check"), check)
        rawSetup(dir, *setupLines)
        return dir
    }

    private fun runFixture(dir: Path, tmp: Path) =
        PluginDeriveFixtureRunner.run(dir, Files.createDirectories(tmp.resolve("${dir.fileName}-tmp")))

    private val okScala = """
        package kettle.consumer.checks

        object Run {
          def run: String = new kettle.sample.Fx().v()
        }
    """.trimIndent()

    @Test
    fun `compile-success needs neither an entry point nor an expected check`(@TempDir dir: Path) {
        val spec = PluginDeriveFixtureSpec.parse(rawSetup(dir, "expect=compile-success"))
        assertEquals(PluginDeriveExpect.COMPILE_SUCCESS, spec.expect)
        assertEquals(null, spec.entryPointFqn)
    }

    @Test
    fun `compile-success rejects an entry point and an expected check`(@TempDir dir: Path) {
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(setup(dir, "expect=compile-success"))
        }
        Files.writeString(dir.resolve("expected.check"), "x")
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(rawSetup(dir, "expect=compile-success"))
        }
    }

    @Test
    fun `the runner passes a compiling consumer under compile-success and fails a non-compiling one`(@TempDir tmp: Path) {
        val positive = fixtureDir(tmp, "pos", okScala, "expect=compile-success", check = null)
        assertTrue(runFixture(positive, tmp).passed)
        val broken = okScala.replace("new kettle.sample.Fx().v()", "new kettle.sample.Fx().missing()")
        val negative = fixtureDir(tmp, "neg", broken, "expect=compile-success", check = null)
        assertFalse(runFixture(negative, tmp).passed)
    }

    @Test
    fun `no-derived-skips passes on none, fails on a skip and throws without the channel`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-derived-skips")).emitChecks
        assertTrue(checks.violations(observation(derivedSkips = [])).isEmpty())
        assertFalse(checks.violations(observation(derivedSkips = ["a/B: unsupported"])).isEmpty())
        assertThrows(IllegalStateException::class.java) { checks.violations(observation(derivedSkips = null)) }
    }

    @Test
    fun `kotlincArgs expands the context-parameters token and jvmTarget is parsed`(@TempDir dir: Path) {
        val spec = PluginDeriveFixtureSpec.parse(setup(dir, "kotlincArgs=-Xfoo @context-parameters", "jvmTarget=1.8"))
        assertEquals(["-Xfoo"] + contextParametersFlagArgs(), spec.kotlincArgs)
        assertEquals("1.8", spec.jvmTarget)
        assertEquals(emptyList<String>(), PluginDeriveFixtureSpec.parse(setup(dir)).kotlincArgs)
        assertEquals(null, PluginDeriveFixtureSpec.parse(setup(dir)).jvmTarget)
    }

    @Test
    fun `kotlincArgs and jvmTarget are rejected in derived-jar and arrowCore modes`(@TempDir dir: Path) {
        for (extra in [
            ["mode=new-plugin-derive(derived-jar-mode)", "jvmTarget=17"],
            ["mode=new-plugin-derive(derived-jar-mode)", "kotlincArgs=-Xfoo"],
            ["arrowCore=true", "jvmTarget=17"],
        ]) {
            assertThrows(IllegalStateException::class.java) { PluginDeriveFixtureSpec.parse(setup(dir, *extra.toTypedArray())) }
        }
    }

    @Test
    fun `the runner rejects kotlincArgs on a multi-file folder`(@TempDir tmp: Path) {
        val dir = fixtureDir(tmp, "multi", okScala, "expect=compile-success", "jvmTarget=17", check = null)
        Files.writeString(dir.resolve("Other.kt"), "package kettle.sample\n\nclass Other")
        assertThrows(IllegalStateException::class.java) { runFixture(dir, tmp) }
    }

    @Test
    fun `a fixture compiled for jvmTarget 1_8 still derives and runs`(@TempDir tmp: Path) {
        val dir = fixtureDir(tmp, "jvm8", okScala, "expect=success", "entryPoint=kettle.consumer.checks.Run.run", "jvmTarget=1.8")
        val result = runFixture(dir, tmp)
        assertTrue(result.passed, result.failureMessage)
    }

    @Test
    fun `consumer and invoke classpath tokens fail fast when unknown`(@TempDir dir: Path) {
        assertThrows(IllegalStateException::class.java) { PluginDeriveFixtureSpec.parse(setup(dir, "consumerClasspath=nope")) }
        assertThrows(IllegalStateException::class.java) { PluginDeriveFixtureSpec.parse(setup(dir, "invokeClasspath=kettle-runtime")) }
        val spec = PluginDeriveFixtureSpec.parse(
            setup(dir, "consumerClasspath=kettle-runtime, kettle-runtime-derived-stdlib", "invokeClasspath=kotlin-reflect"),
        )
        assertEquals(["kettle-runtime", "kettle-runtime-derived-stdlib"], spec.consumerClasspath)
        assertEquals(["kotlin-reflect"], spec.invokeClasspath)
    }

    @Test
    fun `consumerClasspath puts the kettle runtime in reach of the consumer`(@TempDir tmp: Path) {
        val scala = """
            package kettle.consumer.checks

            object Run {
              def run: String = classOf[dev.kettle.runtime.FutureContinuation[?]].getSimpleName
            }
        """.trimIndent()
        val withToken = fixtureDir(
            tmp, "cp-pos", scala, "expect=success", "entryPoint=kettle.consumer.checks.Run.run",
            "consumerClasspath=kettle-runtime", check = "FutureContinuation",
        )
        val result = runFixture(withToken, tmp)
        assertTrue(result.passed, result.failureMessage)
        val without = fixtureDir(
            tmp, "cp-neg", scala, "expect=success", "entryPoint=kettle.consumer.checks.Run.run", check = "FutureContinuation",
        )
        assertFalse(runFixture(without, tmp).passed)
    }

    @Test
    fun `invokeClasspath kotlin-reflect makes kotlin-reflect loadable at run time only`(@TempDir tmp: Path) {
        val scala = """
            package kettle.consumer.checks

            object Run {
              def run: String = Class.forName("kotlin.reflect.full.KClasses").getSimpleName
            }
        """.trimIndent()
        val withToken = fixtureDir(
            tmp, "ir-pos", scala, "expect=success", "entryPoint=kettle.consumer.checks.Run.run",
            "invokeClasspath=kotlin-reflect", check = "KClasses",
        )
        val result = runFixture(withToken, tmp)
        assertTrue(result.passed, result.failureMessage)
        val without = fixtureDir(
            tmp, "ir-neg", scala, "expect=success", "entryPoint=kettle.consumer.checks.Run.run", check = "KClasses",
        )
        assertTrue(runCatching { runFixture(without, tmp) }.map { !it.passed }.getOrDefault(true))
    }

    @Test
    fun `expectFiles and expectNoFiles are exact over the observed list`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec
            .parse(setup(dir, "expectFiles=kettle/sample/Point.tasty, kettle/sample/Point.class", "expectNoFiles=kettle/sample/Anno.tasty"))
            .emitChecks
        val good = ["kettle/sample/Point.class", "kettle/sample/Point.tasty"]
        assertTrue(checks.violations(observation(files = good)).isEmpty())
        assertFalse(checks.violations(observation(files = ["kettle/sample/Point.class"])).isEmpty())
        assertFalse(checks.violations(observation(files = good + "kettle/sample/Anno.tasty")).isEmpty())
        assertThrows(IllegalStateException::class.java) { checks.violations(observation(files = null)) }
    }

    @Test
    fun `expectWarningCount enforces min, max and both bounds`(@TempDir dir: Path) {
        fun checks(entry: String) = PluginDeriveFixtureSpec.parse(setup(dir, "expectWarningCount=$entry")).emitChecks
        fun warnings(n: Int) = List(n) { "Kettle: anonymous-class body is dropped #$it" } + "Kettle: other"

        val min = checks("2..=anonymous-class body is dropped")
        assertTrue(min.violations(observation(warnings = warnings(2))).isEmpty())
        assertFalse(min.violations(observation(warnings = warnings(1))).isEmpty())
        val max = checks("..1=anonymous-class body is dropped")
        assertTrue(max.violations(observation(warnings = warnings(1))).isEmpty())
        assertFalse(max.violations(observation(warnings = warnings(2))).isEmpty())
        val both = checks("1..2=anonymous-class body is dropped; 0..0=never mentioned")
        assertTrue(both.violations(observation(warnings = warnings(2))).isEmpty())
        assertFalse(both.violations(observation(warnings = warnings(3))).isEmpty())
        assertFalse(both.violations(observation(warnings = warnings(0))).isEmpty())
        assertThrows(IllegalStateException::class.java) { both.violations(observation(warnings = null)) }
    }

    @Test
    fun `a malformed expectWarningCount entry fails fast`(@TempDir dir: Path) {
        for (bad in ["2=text", "a..b=text", "1..2", "3..1=text", "..="]) {
            assertThrows(IllegalStateException::class.java) {
                PluginDeriveFixtureSpec.parse(setup(dir, "expectWarningCount=$bad"))
            }
        }
    }

    @Test
    fun `re-prefixed expected warning lines match as regular expressions`(@TempDir dir: Path) {
        Files.writeString(dir.resolve("expected.warnings"), "re:Kettle: Foo\\.kt: bar\\d+ refused\nplain")
        val checks = PluginDeriveFixtureSpec.parse(setup(dir)).emitChecks
        assertTrue(checks.violations(observation(warnings = ["Kettle: Foo.kt: bar12 refused plain"])).isEmpty())
        assertFalse(checks.violations(observation(warnings = ["Kettle: Foo.kt: barX refused plain"])).isEmpty())
        assertFalse(checks.violations(observation(warnings = ["Kettle: Foo.kt: bar12 refused"])).isEmpty())
    }

    @Test
    fun `runtimeBackingSkipScope accepts a comma list and matches any scope`(@TempDir dir: Path) {
        val checks = PluginDeriveFixtureSpec
            .parse(setup(dir, "emitChecks=no-runtime-backing-skips", "runtimeBackingSkipScope=a/B, c/D"))
            .emitChecks
        assertTrue(checks.violations(observation(skips = ["x/Other skipped"])).isEmpty())
        assertFalse(checks.violations(observation(skips = ["a/B skipped"])).isEmpty())
        assertFalse(checks.violations(observation(skips = ["c/D skipped"])).isEmpty())
    }

    @Test
    fun `expectConsumerOutputBlank passes a clean compile and fails one that prints a diagnostic`(@TempDir tmp: Path) {
        val clean = fixtureDir(
            tmp, "blank-pos", okScala, "expect=success", "entryPoint=kettle.consumer.checks.Run.run",
            "scalaOptions=", "expectConsumerOutputBlank=true",
        )
        val result = runFixture(clean, tmp)
        assertTrue(result.passed, result.failureMessage)
        val noisy = """
            package kettle.consumer.checks

            object Run {
              def run: String = { new java.lang.Integer(1); new kettle.sample.Fx().v() }
            }
        """.trimIndent()
        val dirty = fixtureDir(
            tmp, "blank-neg", noisy, "expect=success", "entryPoint=kettle.consumer.checks.Run.run",
            "scalaOptions=-deprecation", "expectConsumerOutputBlank=true",
        )
        assertFalse(runFixture(dirty, tmp).passed)
        val unchecked = fixtureDir(
            tmp, "blank-off", noisy, "expect=success", "entryPoint=kettle.consumer.checks.Run.run", "scalaOptions=-deprecation",
        )
        assertTrue(runFixture(unchecked, tmp).passed)
    }

    @Test
    fun `expectConsumerOutputBlank is rejected for expectations that do not compile cleanly`(@TempDir dir: Path) {
        assertThrows(IllegalStateException::class.java) {
            PluginDeriveFixtureSpec.parse(setup(dir, "expect=compile-error", "expectConsumerOutputBlank=true"))
        }
    }
}
