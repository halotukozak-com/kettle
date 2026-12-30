package halotukozak.kettle.plugin.fixture

import halotukozak.kettle.plugin.support.contextParametersFlagArgs
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeFalse
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.string.shouldContain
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
    @IgnorableReturnValue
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
    fun `a setup without emit keys has no emit checks`(
        @TempDir dir: Path
    ) {
        PluginDeriveFixtureSpec.parse(setup(dir)).emitChecks shouldEqual EmitChecks.NONE
    }

    @Test
    fun `a version gate without a skipReason fails fast and with one parses`(
        @TempDir dir: Path
    ) {
        for (gate in ["skipKotlinLines=19", "minScalaVersion=3.4", "maxScalaVersion=3.9"]) {
            val kind = if (gate.startsWith("skipKotlinLines")) arrayOf("gateKind=not-applicable") else emptyArray()
            shouldThrow<IllegalStateException> {
                PluginDeriveFixtureSpec.parse(setup(dir, gate, *kind))
            }.message!! shouldContain "skipReason"
            shouldThrow<IllegalStateException> {
                PluginDeriveFixtureSpec.parse(setup(dir, gate, *kind, "skipReason=  "))
            }.message!! shouldContain "skipReason"
        }
        PluginDeriveFixtureSpec
            .parse(setup(dir, "skipKotlinLines=19", "skipReason=why", "gateKind=not-supported"))
            .skipReason shouldEqual "why"
        PluginDeriveFixtureSpec.parse(setup(dir)).skipReason.shouldBeNull()
    }

    @Test
    fun `a Kotlin line gate needs a known gateKind and a gateKind needs a Kotlin line gate`(
        @TempDir dir: Path
    ) {
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "skipKotlinLines=19", "skipReason=why"))
        }.message!! shouldContain "gateKind"
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "skipKotlinLines=19", "skipReason=why", "gateKind=bogus"))
        }.message!! shouldContain "gateKind"
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(
                setup(dir, "minScalaVersion=3.4", "skipReason=why", "gateKind=not-applicable"),
            )
        }.message!! shouldContain "gateKind"
        PluginDeriveFixtureSpec
            .parse(setup(dir, "skipKotlinLines=19", "skipReason=why", "gateKind=not-applicable"))
            .gateKind shouldEqual PluginDeriveGateKind.NOT_APPLICABLE
        PluginDeriveFixtureSpec
            .parse(setup(dir, "skipKotlinLines=19", "skipReason=why", "gateKind=not-supported"))
            .gateKind shouldEqual PluginDeriveGateKind.NOT_SUPPORTED
        PluginDeriveFixtureSpec.parse(setup(dir)).gateKind.shouldBeNull()
    }

    @Test
    fun `the skip message tells a not-applicable gate from a not-supported one`() {
        gateSkipMessage(PluginDeriveGateKind.NOT_APPLICABLE, "Kotlin line 19", "no context parameters") shouldEqual
            "not applicable (construct absent on this line) on Kotlin line 19: no context parameters"
        gateSkipMessage(PluginDeriveGateKind.NOT_SUPPORTED, "Kotlin line 19", "K1 merges differently") shouldEqual
            "not supported (K1 behavioural) on Kotlin line 19: K1 merges differently"
    }

    @Test
    fun `unknown emitChecks tokens, unknown keys and a scope without its check fail fast`(
        @TempDir dir: Path
    ) {
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-such-check"))
        }
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "noSuchKey=1"))
        }
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "runtimeBackingSkipScope=x/Y"))
        }
    }

    @Test
    fun `expected warnings cannot be combined with no-kettle-warnings`(
        @TempDir dir: Path
    ) {
        Files.writeString(dir.resolve("expected.warnings"), "Foo")
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-kettle-warnings"))
        }
    }

    @Test
    fun `no-kettle-warnings passes on a clean emit and fails on a warning`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-kettle-warnings")).emitChecks
        checks.violations(observation(warnings = [])).shouldBeEmpty()
        checks.violations(observation(warnings = ["Kettle: refused Foo.bar"])).shouldNotBeEmpty()
    }

    @Test
    fun `no-runtime-backing-skips honours its scope`(
        @TempDir dir: Path
    ) {
        val unscoped = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-runtime-backing-skips")).emitChecks
        unscoped.violations(observation(skips = [])).shouldBeEmpty()
        unscoped.violations(observation(skips = ["a/B skipped"])).shouldNotBeEmpty()

        val scoped = PluginDeriveFixtureSpec
            .parse(setup(dir, "emitChecks=no-runtime-backing-skips", "runtimeBackingSkipScope=a/B"))
            .emitChecks
        scoped.violations(observation(skips = ["a/Other skipped"])).shouldBeEmpty()
        scoped.violations(observation(skips = ["a/B skipped"])).shouldNotBeEmpty()
    }

    @Test
    fun `noWarningsMentioning flags only a warning that names the symbol`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "noWarningsMentioning=inList, unrelated")).emitChecks
        checks.violations(observation(warnings = ["Kettle: refused other"])).shouldBeEmpty()
        checks.violations(observation(warnings = ["Kettle: refused inList"])).shouldNotBeEmpty()
    }

    @Test
    fun `expectClassWithoutTasty needs the class present and the tasty absent`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "expectClassWithoutTasty=p.Anno")).emitChecks
        checks.violations(observation(files = ["p/Anno.class"])).shouldBeEmpty()
        checks.violations(observation(files = ["p/Anno.class", "p/Anno.tasty"])).shouldNotBeEmpty()
        checks.violations(observation(files = ["p/Other.class"])).shouldNotBeEmpty()
    }

    @Test
    fun `a check that needs an unobservable channel fails loudly instead of passing vacuously`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-kettle-warnings")).emitChecks
        shouldThrow<IllegalStateException> { checks.violations(observation(warnings = null)) }
    }

    @Test
    fun `expected warnings need exact count and one distinct match per paragraph`(
        @TempDir dir: Path
    ) {
        Files.writeString(dir.resolve("expected.warnings"), "Labeled\nLabeled.kt\n[default argument\n\nOther")
        val checks = PluginDeriveFixtureSpec.parse(setup(dir)).emitChecks
        val labeled = "Kettle: Labeled.kt: Labeled refused [default argument; tracked]"
        val other = "Kettle: Other.kt: Other refused"
        checks.violations(observation(warnings = [labeled, other])).shouldBeEmpty()
        checks.violations(observation(warnings = [labeled])).shouldNotBeEmpty()
        checks.violations(observation(warnings = [labeled, other, "Kettle: third"])).shouldNotBeEmpty()
        checks
            .violations(
                observation(warnings = [labeled, "Kettle: Labeled.kt: Labeled [default argument]"]),
            ).shouldNotBeEmpty()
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

                import kotlin.time.Duration
                import kotlin.time.Duration.Companion.seconds

                class Labeled(val tag: String) {
                    fun render(): String = tag
                }

                fun runIt(timeout: Duration = 10.seconds, block: () -> String): String = block()

                fun runIt(timeoutMillis: Long = 60_000L, block: () -> String): String = block()
                """.trimIndent(),
            )
            Files.writeString(
                dir.resolve("Run.scala"),
                """
                package kettle.consumer.checks

                object Run {
                  def run: String = new kettle.sample.Labeled("x").render()
                }
                """.trimIndent(),
            )
            Files.writeString(dir.resolve("expected.check"), "x")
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
        negative.passed.shouldBeFalse()

        val positiveDir = fixture("positive")
        Files.writeString(positiveDir.resolve("expected.warnings"), "runIt")
        val positive = PluginDeriveFixtureRunner.run(positiveDir, Files.createDirectories(tmp.resolve("positive-tmp")))
        positive.shouldHavePassed()
    }

    @IgnorableReturnValue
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
    fun `compile-success needs neither an entry point nor an expected check`(
        @TempDir dir: Path
    ) {
        val spec = PluginDeriveFixtureSpec.parse(rawSetup(dir, "expect=compile-success"))
        spec.expect shouldEqual PluginDeriveExpect.COMPILE_SUCCESS
        spec.entryPointFqn.shouldBeNull()
    }

    @Test
    fun `compile-success rejects an entry point and an expected check`(
        @TempDir dir: Path
    ) {
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "expect=compile-success"))
        }
        Files.writeString(dir.resolve("expected.check"), "x")
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(rawSetup(dir, "expect=compile-success"))
        }
    }

    @Test
    fun `the runner passes a compiling consumer under compile-success and fails a non-compiling one`(
        @TempDir tmp: Path
    ) {
        val positive = fixtureDir(tmp, "pos", okScala, "expect=compile-success", check = null)
        runFixture(positive, tmp).passed.shouldBeTrue()
        val broken = okScala.replace("new kettle.sample.Fx().v()", "new kettle.sample.Fx().missing()")
        val negative = fixtureDir(tmp, "neg", broken, "expect=compile-success", check = null)
        runFixture(negative, tmp).passed.shouldBeFalse()
    }

    private val printingScala = """
        package kettle.consumer.checks

        object Run {
          def run: Unit = {
            println("first " + new kettle.sample.Fx().v())
            println("second")
          }
        }
    """.trimIndent()

    @Test
    fun `output needs an entry point and an expected check`(
        @TempDir dir: Path
    ) {
        val spec = PluginDeriveFixtureSpec.parse(setup(dir, "expect=output"))
        spec.expect shouldEqual PluginDeriveExpect.OUTPUT
        spec.entryPointFqn shouldEqual "a.B"
        shouldThrow<AssertionError> { PluginDeriveFixtureSpec.parse(rawSetup(dir, "expect=output")) }
    }

    @Test
    fun `the runner compares what the entry point prints with the expected check`(
        @TempDir tmp: Path
    ) {
        val entry = "entryPoint=kettle.consumer.checks.Run.run"
        val positive = fixtureDir(tmp, "pos", printingScala, entry, "expect=output", check = "first ok\nsecond")
        runFixture(positive, tmp).passed.shouldBeTrue()
        val wrong = fixtureDir(tmp, "wrong", printingScala, entry, "expect=output", check = "first ok")
        val failure = runFixture(wrong, tmp)
        failure.passed.shouldBeFalse()
        failure.failureMessage shouldContain "actual output did not match expected.check"
    }

    @Test
    fun `the runner restores standard output after an entry point that prints`(
        @TempDir tmp: Path
    ) {
        val before = System.out
        val dir = fixtureDir(
            tmp,
            "restore",
            printingScala,
            "entryPoint=kettle.consumer.checks.Run.run",
            "expect=output",
            check = "first ok\nsecond",
        )
        runFixture(dir, tmp).passed.shouldBeTrue()
        (System.out === before).shouldBeTrue()
    }

    @Test
    fun `no-derived-skips passes on none, fails on a skip and throws without the channel`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec.parse(setup(dir, "emitChecks=no-derived-skips")).emitChecks
        checks.violations(observation(derivedSkips = [])).shouldBeEmpty()
        checks.violations(observation(derivedSkips = ["a/B: unsupported"])).shouldNotBeEmpty()
        shouldThrow<IllegalStateException> { checks.violations(observation(derivedSkips = null)) }
    }

    @Test
    fun `kotlincArgs expands the context-parameters token and jvmTarget is parsed`(
        @TempDir dir: Path
    ) {
        val spec = PluginDeriveFixtureSpec.parse(setup(dir, "kotlincArgs=-Xfoo @context-parameters", "jvmTarget=1.8"))
        spec.kotlincArgs shouldEqual ["-Xfoo"] + contextParametersFlagArgs()
        spec.jvmTarget shouldEqual "1.8"
        PluginDeriveFixtureSpec.parse(setup(dir)).kotlincArgs.shouldBeEmpty()
        PluginDeriveFixtureSpec.parse(setup(dir)).jvmTarget.shouldBeNull()
    }

    @Test
    fun `jvmTarget is rejected in derived-jar mode and kotlincArgs and jvmTarget in arrowCore mode`(
        @TempDir dir: Path
    ) {
        [
            ["mode=new-plugin-derive(derived-jar-mode)", "jvmTarget=17"],
            ["arrowCore=true", "jvmTarget=17"],
            ["arrowCore=true", "kotlincArgs=-Xfoo"],
        ].forAll { extra ->
            shouldThrow<IllegalStateException> { PluginDeriveFixtureSpec.parse(setup(dir, *extra.toTypedArray())) }
        }
    }

    @Test
    fun `kotlincArgs are accepted in derived-jar mode`(
        @TempDir dir: Path
    ) {
        val spec = PluginDeriveFixtureSpec.parse(
            setup(dir, "mode=new-plugin-derive(derived-jar-mode)", "kotlincArgs=-Xfoo"),
        )
        spec.kotlincArgs shouldEqual ["-Xfoo"]
    }

    @Test
    fun `the runner rejects kotlincArgs on a multi-file folder`(
        @TempDir tmp: Path
    ) {
        val dir = fixtureDir(tmp, "multi", okScala, "expect=compile-success", "jvmTarget=17", check = null)
        Files.writeString(dir.resolve("Other.kt"), "package kettle.sample\n\nclass Other")
        shouldThrow<IllegalStateException> { runFixture(dir, tmp) }
    }

    @Test
    fun `a fixture compiled for jvmTarget 1_8 still derives and runs`(
        @TempDir tmp: Path
    ) {
        val dir =
            fixtureDir(
                tmp,
                "jvm8",
                okScala,
                "expect=success",
                "entryPoint=kettle.consumer.checks.Run.run",
                "jvmTarget=1.8",
            )
        val result = runFixture(dir, tmp)
        result.shouldHavePassed()
    }

    @Test
    fun `consumer and invoke classpath tokens fail fast when unknown`(
        @TempDir dir: Path
    ) {
        shouldThrow<IllegalStateException> { PluginDeriveFixtureSpec.parse(setup(dir, "consumerClasspath=nope")) }
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "invokeClasspath=kettle-runtime"))
        }
        val spec = PluginDeriveFixtureSpec.parse(
            setup(
                dir,
                "consumerClasspath=kettle-runtime, kettle-runtime-derived-stdlib",
                "invokeClasspath=kotlin-reflect",
            ),
        )
        spec.consumerClasspath shouldEqual ["kettle-runtime", "kettle-runtime-derived-stdlib"]
        spec.invokeClasspath shouldEqual ["kotlin-reflect"]
    }

    @Test
    fun `consumerClasspath puts the kettle runtime in reach of the consumer`(
        @TempDir tmp: Path
    ) {
        val scala = """
            package kettle.consumer.checks

            object Run {
              def run: String = classOf[halotukozak.kettle.runtime.FutureContinuation[?]].getSimpleName
            }
        """.trimIndent()
        val withToken = fixtureDir(
            tmp,
            "cp-pos",
            scala,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            "consumerClasspath=kettle-runtime",
            check = "FutureContinuation",
        )
        val result = runFixture(withToken, tmp)
        result.shouldHavePassed()
        val without = fixtureDir(
            tmp,
            "cp-neg",
            scala,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            check = "FutureContinuation",
        )
        runFixture(without, tmp).passed.shouldBeFalse()
    }

    @Test
    fun `invokeClasspath kotlin-reflect makes kotlin-reflect loadable at run time only`(
        @TempDir tmp: Path
    ) {
        val scala = """
            package kettle.consumer.checks

            object Run {
              def run: String = Class.forName("kotlin.reflect.full.KClasses").getSimpleName
            }
        """.trimIndent()
        val withToken = fixtureDir(
            tmp,
            "ir-pos",
            scala,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            "invokeClasspath=kotlin-reflect",
            check = "KClasses",
        )
        val result = runFixture(withToken, tmp)
        result.shouldHavePassed()
        val without = fixtureDir(
            tmp,
            "ir-neg",
            scala,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            check = "KClasses",
        )
        runCatching { runFixture(without, tmp) }.map { !it.passed }.getOrDefault(true).shouldBeTrue()
    }

    @Test
    fun `expectFiles and expectNoFiles are exact over the observed list`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec
            .parse(
                setup(
                    dir,
                    "expectFiles=kettle/sample/Point.tasty, kettle/sample/Point.class",
                    "expectNoFiles=kettle/sample/Anno.tasty",
                ),
            ).emitChecks
        val good = ["kettle/sample/Point.class", "kettle/sample/Point.tasty"]
        checks.violations(observation(files = good)).shouldBeEmpty()
        checks.violations(observation(files = ["kettle/sample/Point.class"])).shouldNotBeEmpty()
        checks.violations(observation(files = good + "kettle/sample/Anno.tasty")).shouldNotBeEmpty()
        shouldThrow<IllegalStateException> { checks.violations(observation(files = null)) }
    }

    @Test
    fun `expectFiles on named Kotlin lines is only enforced by those lines`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec
            .parse(setup(dir, "expectFiles=kettle/sample/Point.class", "expectFilesOnKotlinLines=21, 22"))
            .emitChecks
        val observation = observation(files = ["kettle/sample/Other.class"])
        val previous = System.getProperty("kettle.kotlinLine")
        try {
            System.setProperty("kettle.kotlinLine", "21")
            checks.violations(observation).shouldNotBeEmpty()
            System.setProperty("kettle.kotlinLine", "24")
            checks.violations(observation).shouldBeEmpty()
            System.clearProperty("kettle.kotlinLine")
            checks.violations(observation).shouldBeEmpty()
        } finally {
            if (previous ==
                null
            ) {
                System.clearProperty("kettle.kotlinLine")
            } else {
                System.setProperty("kettle.kotlinLine", previous)
            }
        }
    }

    @Test
    fun `expectWarningCount enforces min, max and both bounds`(
        @TempDir dir: Path
    ) {
        fun checks(entry: String) = PluginDeriveFixtureSpec.parse(setup(dir, "expectWarningCount=$entry")).emitChecks

        fun warnings(n: Int) = List(n) { "Kettle: anonymous-class body is dropped #$it" } + "Kettle: other"

        val min = checks("2..=anonymous-class body is dropped")
        min.violations(observation(warnings = warnings(2))).shouldBeEmpty()
        min.violations(observation(warnings = warnings(1))).shouldNotBeEmpty()
        val max = checks("..1=anonymous-class body is dropped")
        max.violations(observation(warnings = warnings(1))).shouldBeEmpty()
        max.violations(observation(warnings = warnings(2))).shouldNotBeEmpty()
        val both = checks("1..2=anonymous-class body is dropped; 0..0=never mentioned")
        both.violations(observation(warnings = warnings(2))).shouldBeEmpty()
        both.violations(observation(warnings = warnings(3))).shouldNotBeEmpty()
        both.violations(observation(warnings = warnings(0))).shouldNotBeEmpty()
        shouldThrow<IllegalStateException> { both.violations(observation(warnings = null)) }
    }

    @Test
    fun `a malformed expectWarningCount entry fails fast`(
        @TempDir dir: Path
    ) {
        ["2=text", "a..b=text", "1..2", "3..1=text", "..="].forAll { bad ->
            shouldThrow<IllegalStateException> {
                PluginDeriveFixtureSpec.parse(setup(dir, "expectWarningCount=$bad"))
            }
        }
    }

    @Test
    fun `re-prefixed expected warning lines match as regular expressions`(
        @TempDir dir: Path
    ) {
        Files.writeString(dir.resolve("expected.warnings"), "re:Kettle: Foo\\.kt: bar\\d+ refused\nplain")
        val checks = PluginDeriveFixtureSpec.parse(setup(dir)).emitChecks
        checks.violations(observation(warnings = ["Kettle: Foo.kt: bar12 refused plain"])).shouldBeEmpty()
        checks.violations(observation(warnings = ["Kettle: Foo.kt: barX refused plain"])).shouldNotBeEmpty()
        checks.violations(observation(warnings = ["Kettle: Foo.kt: bar12 refused"])).shouldNotBeEmpty()
    }

    @Test
    fun `runtimeBackingSkipScope accepts a comma list and matches any scope`(
        @TempDir dir: Path
    ) {
        val checks = PluginDeriveFixtureSpec
            .parse(setup(dir, "emitChecks=no-runtime-backing-skips", "runtimeBackingSkipScope=a/B, c/D"))
            .emitChecks
        checks.violations(observation(skips = ["x/Other skipped"])).shouldBeEmpty()
        checks.violations(observation(skips = ["a/B skipped"])).shouldNotBeEmpty()
        checks.violations(observation(skips = ["c/D skipped"])).shouldNotBeEmpty()
    }

    @Test
    fun `expectConsumerOutputBlank passes a clean compile and fails one that prints a diagnostic`(
        @TempDir tmp: Path
    ) {
        val clean = fixtureDir(
            tmp,
            "blank-pos",
            okScala,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            "scalaOptions=",
            "expectConsumerOutputBlank=true",
        )
        val result = runFixture(clean, tmp)
        result.shouldHavePassed()
        val noisy = """
            package kettle.consumer.checks

            object Run {
              def run: String = { new java.lang.Integer(1); new kettle.sample.Fx().v() }
            }
        """.trimIndent()
        val dirty = fixtureDir(
            tmp,
            "blank-neg",
            noisy,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            "scalaOptions=-deprecation",
            "expectConsumerOutputBlank=true",
        )
        runFixture(dirty, tmp).passed.shouldBeFalse()
        val unchecked = fixtureDir(
            tmp,
            "blank-off",
            noisy,
            "expect=success",
            "entryPoint=kettle.consumer.checks.Run.run",
            "scalaOptions=-deprecation",
        )
        runFixture(unchecked, tmp).passed.shouldBeTrue()
    }

    @Test
    fun `derivedStdlibFirst needs the derived stdlib on the consumer classpath`(
        @TempDir dir: Path
    ) {
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "consumerClasspath=kettle-runtime", "derivedStdlibFirst=true"))
        }
        PluginDeriveFixtureSpec
            .parse(setup(dir, "consumerClasspath=kettle-runtime-derived-stdlib", "derivedStdlibFirst=true"))
            .derivedStdlibFirst
            .shouldBeTrue()
    }

    @Test
    fun `expectConsumerOutputBlank is rejected for expectations that do not compile cleanly`(
        @TempDir dir: Path
    ) {
        shouldThrow<IllegalStateException> {
            PluginDeriveFixtureSpec.parse(setup(dir, "expect=compile-error", "expectConsumerOutputBlank=true"))
        }
    }
}
