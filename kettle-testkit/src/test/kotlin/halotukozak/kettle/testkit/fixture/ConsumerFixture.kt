package halotukozak.kettle.testkit.fixture

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.DerivedJarResult
import halotukozak.kettle.testkit.FixtureDescription
import halotukozak.kettle.testkit.FixtureKnownGap
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.testkit.SetupProperties
import halotukozak.kettle.testkit.discoverFixtureDirs
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.ints.shouldBeGreaterThan
import io.kotest.matchers.maps.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test consumer fixture: a real library jar is derived through the production
 * [DerivedJarAssembler], a real `.scala` consumer file in the same folder is compiled against the derived
 * jar and (for [Expect.SUCCESS]/[Expect.OUTPUT]/[Expect.RUNTIME_ERROR]) executed on a real JVM, and the result is compared
 * against the folder's own `expected.check` file -- replacing the pattern of embedding Scala source as a
 * Kotlin triple-quoted string plus hand-written `assertEquals`/`println` calls per probe. This is the
 * preferred shape for every new real-library consumer-proof test, not only a migration of existing ones.
 */
enum class Expect {
    /** Compiles and runs clean; the entry point's return value (via `toString()`) must equal `expected.check`'s content. */
    SUCCESS,

    /** Compiles and runs clean; what the entry point prints to standard output must equal `expected.check`'s content.
     *  The consumer is then an ordinary program that prints its result, the way the landing page and README show it. */
    OUTPUT,

    /** Compilation itself must fail (a plain `-Werror` diagnostic, not a compiler crash); `expected.check`'s
     *  content must appear as a substring of the compiler's diagnostic output. */
    COMPILE_ERROR,

    /** Compilation must throw (a real scalac internal-compiler-assertion crash, escaping as
     *  `InvocationTargetException` wrapping an `AssertionError`); `expected.check`'s content must appear as
     *  a substring of `"<cause class>: <cause message>"`. */
    CRASH,

    /** Compiles clean, but invoking the entry point throws (e.g. a `NoClassDefFoundError` for a derived
     *  facade with no real backing `.class`) -- distinct from [CRASH], which is scalac itself throwing
     *  during compilation. `expected.check`'s content must appear as a substring of the thrown exception's
     *  own full cause chain, rendered as `"<class>: <message>"` entries joined by `" <- "`. */
    RUNTIME_ERROR,
    ;

    companion {
        /** The expectation spelled [text] in a `setup.properties` (case-insensitive), or null. */
        fun parse(text: String): Expect? = when (text.lowercase()) {
            "success" -> SUCCESS
            "output" -> OUTPUT
            "compile-error" -> COMPILE_ERROR
            "crash" -> CRASH
            "runtime-error" -> RUNTIME_ERROR
            else -> null
        }
    }
}

class ConsumerFixtureSpec(
    val library: String,
    /** Required only when [library] resolves to a `kettle.<library>.files` list rather than a single
     *  `kettle.<library>.jar` property -- picks which resolved file is the main jar to derive. */
    val mainJar: String?,
    /** When non-empty, [library] is derived first (stage 0), then each name here is derived in order as
     *  its own stage -- each stage's own derived jar plus its own siblings becoming extra classpath for
     *  the next. Every entry is always resolved via a singular `kettle.<name>.jar` property, since every
     *  observed later stage is a synthetic, hand-built glue fixture over an earlier stage's real jar (e.g.
     *  `arrowGlueFixture` over `arrowCore`). The last stage's derived jar becomes the actual compile/run
     *  target; every earlier stage's derived jar plus its siblings become extra runtime classpath. */
    val secondaryLibraries: List<String>,
    val entryPointFqn: String,
    val entryPointMethod: String,
    val expect: Expect,
    val scalaOptions: List<String>,
    /** Extra, already-Gradle-resolved system property names (e.g. `kettle.koinModuleFixture.jar`) whose
     *  resolved jar(s) are appended to both the compile classpath and the runtime classpath -- for a
     *  fixture whose consumer needs a classpath-only sibling beyond the derived library itself (a
     *  plain-kotlinc glue fixture jar, for example). */
    val extraJarProperties: List<String>,
    /** When true, [ConsumerJarOracle.kotlinStdlibJar] (located via a `java.class.path` scan, not a Gradle
     *  system property) is appended as an extra classpath sibling -- needed by a synthetic, hand-built
     *  "frozen evidence" fixture jar (resolved via a singular `kettle.<library>.jar` property), which,
     *  unlike a real third-party library's `kettle.<library>.files` list, never transitively bundles
     *  kotlin-stdlib on its own. */
    val includeKotlinStdlib: Boolean,
    /** Required free-text explanation of what this fixture proves -- the folder-fixture replacement for
     *  the KDoc a hand-written `@Test` method used to carry. Printed in diagnostics and the test's own
     *  display name; never parsed or matched against. */
    val description: String,
    /** `<reason>; flips when <condition>` when this fixture pins non-target behaviour, else null. */
    val knownGapReason: String?,
    /** From this Scala line on, [expect] and the check file change; null when one outcome holds everywhere. */
    val expectFromScala: ScalaExpectation?,
    /** The features every stage of the fixture derives with; a feature nobody sets stays off. */
    val features: KettleFeatures,
) {
    /** The expectation that holds on [scalaVersion]. */
    fun expectFor(scalaVersion: String): Expect =
        expectFromScala?.takeIf { it.appliesTo(scalaVersion) }?.expect ?: expect

    /** The file in the fixture folder holding the expected output or diagnostic on [scalaVersion]. */
    fun checkFileFor(scalaVersion: String): String =
        if (expectFromScala?.appliesTo(scalaVersion) == true) FROM_SCALA_CHECK_FILE else CHECK_FILE

    companion {
        /** Parses a fixture folder's `setup.properties`. Required keys: `library`, `entryPoint`
         *  (`fully.qualified.Object.method` -- split at the LAST `.`), `expect`
         *  (`success`/`compile-error`/`crash`/`runtime-error`, case-insensitive). `mainJar` is required only
         *  when `library` resolves to a `kettle.<library>.files` list rather than a single
         *  `kettle.<library>.jar` property. Optional: `scalaOptions` (space-separated, defaults to
         *  `-Werror`), `extraJarProperties` (comma-separated system property names), `includeKotlinStdlib`
         *  (`true`/`false`, defaults false), `secondaryLibraries` (chained multi-stage derive, see its
         *  own property KDoc), `expectFromScala` (`<major.minor>:<expect>`, the outcome from that Scala line
         *  on, with its own check in `$FROM_SCALA_CHECK_FILE`), `features` (`name=value` entries joined by
         *  commas). Also required: `description` (free text, one
         *  line). */
        fun parse(setupFile: Path): ConsumerFixtureSpec {
            val setup = SetupProperties(setupFile)
            val props = setup.properties

            val entryPoint = setup.require("entryPoint")
            val lastDot = entryPoint.lastIndexOf('.')
            withClue({ "$setupFile's entryPoint '$entryPoint' must be 'fully.qualified.Object.method'" }) {
                lastDot shouldBeGreaterThan 0
            }

            return ConsumerFixtureSpec(
                library = setup.require("library"),
                mainJar = props.getProperty("mainJar")?.trim()?.ifBlank { null },
                secondaryLibraries = props
                    .getProperty("secondaryLibraries")
                    ?.trim()
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty(),
                entryPointFqn = entryPoint.substring(0, lastDot),
                entryPointMethod = entryPoint.substring(lastDot + 1),
                extraJarProperties = props
                    .getProperty("extraJarProperties")
                    ?.trim()
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() }
                    .orEmpty(),
                includeKotlinStdlib = props.getProperty("includeKotlinStdlib")?.trim()?.toBoolean() ?: false,
                expect = Expect.parse(setup.require("expect"))
                    ?: fail("$setupFile's expect must be success|compile-error|crash|runtime-error"),
                scalaOptions = props
                    .getProperty("scalaOptions")
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    ?.filter { it.isNotBlank() } ?: ["-Werror"],
                description = FixtureDescription.parse(props, setupFile),
                knownGapReason = FixtureKnownGap.parse(props, setupFile),
                expectFromScala = ScalaExpectation.parse(props, setupFile),
                features = KettleFeatures.parse(props.getProperty("features").orEmpty()),
            )
        }
    }
}

class ConsumerFixtureResult(
    val passed: Boolean,
    /** Human-readable failure explanation, empty when [passed]. */
    val failureMessage: String,
    /** Full diagnostic transcript (compiler output, derive report, etc.) -- always printed by the caller,
     *  pass or fail, so a red run never destroys its own evidence. */
    val diagnostics: String,
)

private const val KETTLE_RUNTIME_CLASSPATH = "kettle.runtime.files"

private fun kettleRuntimeClasspath(): List<Path> {
    val runtimeJar = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.FutureContinuation")
            .protectionDomain.codeSource.location
            .toURI(),
    )
    val derivedStdlibJar = System
        .getProperty("java.class.path")
        .split(File.pathSeparator)
        .map(Path::of)
        .single { it.name == "kotlin-stdlib-derived.jar" }
    val runtimeReflectJar = Path.of(
        Class
            .forName("halotukozak.kettle.runtime.reflect.KTypeOf\$package")
            .protectionDomain.codeSource.location
            .toURI(),
    )
    return [runtimeJar, derivedStdlibJar, runtimeReflectJar]
}

private const val CHECK_FILE = "expected.check"
private const val FROM_SCALA_CHECK_FILE = "expected.from-scala.check"

/** The outcome a fixture expects from Scala line [from] on, e.g. `3.10:success`. */
data class ScalaExpectation(val from: ScalaVersions.Version, val expect: Expect) {
    fun appliesTo(scalaVersion: String): Boolean = ScalaVersions.atLeast(scalaVersion, from.major, from.minor)

    companion {
        fun parse(props: java.util.Properties, setupFile: Path): ScalaExpectation? {
            val raw = props.getProperty("expectFromScala")?.trim() ?: return null
            val match = Regex("""^(\d+)\.(\d+):(success|output|compile-error|crash|runtime-error)$""").matchEntire(raw)
            checkNotNull(match) { "$setupFile's expectFromScala must read '<major>.<minor>:<expect>', got '$raw'" }
            val [major, minor, expect] = match.destructured
            val from = ScalaVersions.Version(major.toInt(), minor.toInt())
            return ScalaExpectation(from, checkNotNull(Expect.parse(expect)))
        }
    }
}

object ConsumerFixtureRunner {
    /**
     * Runs the fixture folder at [dir] (must contain exactly one `setup.properties`, one or more
     * `*.scala` files, and one `expected.check`) and returns the outcome. Never throws for an expected
     * [Expect.CRASH]/[Expect.RUNTIME_ERROR] fixture -- the throw itself is part of the expected, asserted
     * outcome.
     */
    fun run(dir: Path, tmp: Path): ConsumerFixtureResult {
        val spec = ConsumerFixtureSpec.parse(dir.resolve("setup.properties"))
        val scalaVersion = ScalaOracle.scalaVersion
        val expect = spec.expectFor(scalaVersion)
        val expectedCheck = dir.resolve(spec.checkFileFor(scalaVersion)).readText().trim()
        val scalaSources = Files.list(dir).use { stream ->
            stream
                .filter { it.extension == "scala" }
                .toList()
                .associate { it.name to it.readText() }
        }
        withClue({ "$dir has no .scala source files" }) { scalaSources.shouldNotBeEmpty() }

        val diagnostics = StringBuilder()

        fun log(line: String) {
            diagnostics.appendLine(line)
        }
        log("[${dir.name}] description: ${spec.description}")

        val singleJarProperty = "kettle.${spec.library}.jar"
        val filesProperty = "kettle.${spec.library}.files"
        val [libJar, files] = System.getProperty(singleJarProperty)?.let { Path.of(it) to emptyList<Path>() }
            ?: run {
                val filesValue = withClue({
                    "neither $singleJarProperty nor $filesProperty is set -- run via Gradle: " +
                        "./gradlew :kettle-testkit:test"
                }) {
                    System.getProperty(filesProperty).shouldNotBeNull()
                }
                val resolvedFiles = filesValue.split(File.pathSeparator).filter { it.isNotBlank() }.map(Path::of)
                val mainJar = withClue({
                    "$filesProperty resolves to a file list; setup.properties needs 'mainJar' too"
                }) {
                    spec.mainJar.shouldNotBeNull()
                }
                val jar = withClue({
                    "expected exactly one '$mainJar' among $filesProperty's resolved files: $resolvedFiles"
                }) {
                    resolvedFiles.singleOrNull { it.name == mainJar }.shouldNotBeNull()
                }
                jar to resolvedFiles
            }
        val extraJars = spec.extraJarProperties.flatMap { propName ->
            if (propName == KETTLE_RUNTIME_CLASSPATH) return@flatMap kettleRuntimeClasspath()
            val value = withClue({ "$propName is not set -- the test task must inject it" }) {
                System.getProperty(propName).shouldNotBeNull()
            }
            value.split(File.pathSeparator).filter { it.isNotBlank() }.map(Path::of)
        } + (if (spec.includeKotlinStdlib) listOf(ConsumerJarOracle.kotlinStdlibJar) else emptyList())
        val siblings = files.filterNot { it == libJar } + extraJars

        val isChained = spec.secondaryLibraries.isNotEmpty()
        val derived = DerivedJarAssembler.assemble(
            plainJar = libJar,
            classpath = siblings,
            workRoot = tmp.resolve(if (isChained) "stage0-work" else "work"),
            outJar = tmp.resolve(if (isChained) "stage0-derived.jar" else "derived.jar"),
            features = spec.features,
        )
        log("[${dir.name}] derived jar: ${derived.jar}")
        log("[${dir.name}] skipped (${derived.skipped.size}): ${derived.skipped}")
        log(
            "[${dir.name}] mapperUnsupported (${derived.mapperUnsupported.size}): ${
                derived.mapperUnsupported.map { it.render() }
            }",
        )

        // Chained derive: each name in secondaryLibraries is derived in turn, with the previous stage's
        // derived jar plus its own siblings becoming extra classpath for the next (always a singular-jar
        // synthetic glue fixture). The last stage's derived jar becomes the actual compile/run target;
        // every earlier stage's derived jar plus its siblings become extra runtime classpath.
        class Stage(
            val jar: Path,
            val skipped: List<String>,
            val siblings: List<Path>,
        )

        var stage = Stage(derived.jar, derived.skipped, siblings)
        spec.secondaryLibraries.forEachIndexed { index, secondaryLibrary ->
            val stageNum = index + 1
            val isLast = stageNum == spec.secondaryLibraries.size
            val secondaryJarProperty = "kettle.$secondaryLibrary.jar"
            val secondaryJar = Path.of(
                withClue({ "$secondaryJarProperty is not set -- the test task must inject it" }) {
                    System.getProperty(secondaryJarProperty).shouldNotBeNull()
                },
            )
            val stageSiblings = listOf(stage.jar) + stage.siblings
            val next = DerivedJarAssembler.assemble(
                plainJar = secondaryJar,
                classpath = stageSiblings,
                workRoot = tmp.resolve("stage$stageNum-work"),
                outJar = tmp.resolve(if (isLast) "derived.jar" else "stage$stageNum-derived.jar"),
                features = spec.features,
            )
            log("[${dir.name}] stage$stageNum ($secondaryLibrary) derived jar: ${next.jar}")
            log("[${dir.name}] stage$stageNum skipped (${next.skipped.size}): ${next.skipped}")
            log(
                "[${dir.name}] stage$stageNum mapperUnsupported (${next.mapperUnsupported.size}): " +
                    next.mapperUnsupported.map { it.render() }.toString(),
            )
            stage = Stage(next.jar, next.skipped, stageSiblings)
        }
        val [finalDerivedJar, finalSkipped, finalSiblings] = Triple(stage.jar, stage.skipped, stage.siblings)

        val derivedResult = DerivedJarResult(finalDerivedJar, finalSkipped, extraRuntimeJars = finalSiblings)
        val outDir = tmp.resolve("out")

        fun fail(message: String) = ConsumerFixtureResult(false, message, diagnostics.toString())

        fun pass() = ConsumerFixtureResult(true, "", diagnostics.toString())

        return when (expect) {
            Expect.SUCCESS, Expect.OUTPUT -> {
                val compileResult = ConsumerJarOracle.compileAgainst(
                    scalaSources,
                    outDir,
                    listOf(finalDerivedJar) + finalSiblings,
                    spec.scalaOptions,
                )
                log("[${dir.name}] compile success=${compileResult.success}")
                log("[${dir.name}] compile output:\n${compileResult.output}")
                if (!compileResult.success) {
                    return fail("expected compilation to succeed but it failed:\n${compileResult.output}")
                }
                // A pretty-printed top-level render carries a real trailing newline from the library's own
                // writer, not from anything Kettle derives; trim it the same way expected.check's own file
                // content is already trimmed on read, so an exact-value probe compares like for like.
                val actual = if (expect == Expect.OUTPUT) {
                    ConsumerJarOracle
                        .runCapturingStdout(derivedResult, outDir, spec.entryPointFqn, spec.entryPointMethod)
                } else {
                    ConsumerJarOracle.run(derivedResult, outDir, spec.entryPointFqn, spec.entryPointMethod).toString()
                }.trim()
                log("[${dir.name}] actual: $actual")
                log("[${dir.name}] expected: $expectedCheck")
                if (actual != expectedCheck) {
                    fail("actual output did not match expected.check.\nexpected: $expectedCheck\nactual:   $actual")
                } else {
                    pass()
                }
            }

            Expect.COMPILE_ERROR -> {
                val compileResult = ConsumerJarOracle.compileAgainst(
                    scalaSources,
                    outDir,
                    listOf(finalDerivedJar) + finalSiblings,
                    spec.scalaOptions,
                )
                log("[${dir.name}] compile success=${compileResult.success}")
                log("[${dir.name}] compile output:\n${compileResult.output}")
                if (compileResult.success) {
                    return fail("expected compilation to fail (a plain -Werror diagnostic) but it succeeded")
                }
                if (expectedCheck !in compileResult.output) {
                    fail(
                        "compiler diagnostic output did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual output:\n${compileResult.output}",
                    )
                } else {
                    pass()
                }
            }

            Expect.CRASH -> {
                val thrown = runCatching {
                    ConsumerJarOracle.compileAgainst(
                        scalaSources,
                        outDir,
                        listOf(finalDerivedJar) + finalSiblings,
                        spec.scalaOptions,
                    )
                }.exceptionOrNull()
                    ?: return fail(
                        "expected compilation to throw (a real scalac internal-compiler-assertion crash) but it returned normally",
                    )
                val cause = thrown.cause ?: thrown
                val actual = "${cause.javaClass.name}: ${cause.message}"
                log("[${dir.name}] thrown: ${thrown.javaClass.name}: ${thrown.message}")
                log("[${dir.name}] cause: $actual")
                if (expectedCheck !in actual) {
                    fail(
                        "crash cause text did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual cause: $actual",
                    )
                } else {
                    pass()
                }
            }

            Expect.RUNTIME_ERROR -> {
                val compileResult = ConsumerJarOracle.compileAgainst(
                    scalaSources,
                    outDir,
                    listOf(finalDerivedJar) + finalSiblings,
                    spec.scalaOptions,
                )
                log("[${dir.name}] compile success=${compileResult.success}")
                log("[${dir.name}] compile output:\n${compileResult.output}")
                if (!compileResult.success) {
                    return fail("expected compilation to succeed but it failed:\n${compileResult.output}")
                }
                val thrown = runCatching {
                    ConsumerJarOracle.run(derivedResult, outDir, spec.entryPointFqn, spec.entryPointMethod)
                }.exceptionOrNull()
                    ?: return fail("expected real JVM execution to throw but it returned normally")
                val chainText = generateSequence(thrown) { it.cause }
                    .joinToString(" <- ") { "${it.javaClass.name}: ${it.message}" }
                log("[${dir.name}] cause chain: $chainText")
                if (expectedCheck !in chainText) {
                    fail(
                        "thrown exception's cause chain did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual chain: $chainText",
                    )
                } else {
                    pass()
                }
            }
        }
    }

    fun discover(root: Path): List<Path> = discoverFixtureDirs(root)
}
