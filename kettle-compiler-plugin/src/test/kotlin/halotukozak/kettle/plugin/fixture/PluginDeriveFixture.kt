package halotukozak.kettle.plugin.fixture

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.model.KettleFeatureOverrides
import halotukozak.kettle.model.KettleFeatureSettings
import halotukozak.kettle.model.KettleFeatures
import halotukozak.kettle.plugin.support.ArrowEmittedClasspath
import halotukozak.kettle.plugin.support.KettleEmittedClasspath
import halotukozak.kettle.plugin.support.KettleEmittedOutput
import halotukozak.kettle.plugin.support.compilePlainFixtureJar
import halotukozak.kettle.plugin.support.contextParametersFlagArgs
import halotukozak.kettle.testkit.ConsumerJarOracle
import halotukozak.kettle.testkit.FixtureDescription
import halotukozak.kettle.testkit.FixtureKnownGap
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.testkit.SetupProperties
import halotukozak.kettle.testkit.TastyMemberExistence
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldContain
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.comparables.shouldBeGreaterThan
import io.kotest.matchers.maps.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.util.Properties
import java.util.jar.JarEntry
import java.util.jar.JarOutputStream
import kotlin.io.path.extension
import kotlin.io.path.invariantSeparatorsPathString
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test fixture for deriving literal, inline Kotlin source through the real Kettle
 * compiler-plugin pipeline (IR-plugin mode) or the production [DerivedJarAssembler] metadata path
 * (derived-jar mode), compiling a real `.scala` consumer in the same folder against the result, and
 * comparing it against the folder's own `expected.check` -- the sibling of `ConsumerFixture`
 * (`kettle-testkit`) for the shape neither it nor `TastyDumpFixture` can express: the Kotlin SOURCE
 * itself, not a pre-built library jar, is what must be derived.
 */
enum class PluginDeriveMode {
    IR_PLUGIN,
    DERIVED_JAR;

    companion {
        fun parse(value: String) = when (value) {
            "new-plugin-derive" -> IR_PLUGIN

            "new-plugin-derive(derived-jar-mode)" -> DERIVED_JAR

            else -> fail(
                "$value's mode must be 'new-plugin-derive' or 'new-plugin-derive(derived-jar-mode)'",
            )
        }
    }
}

/** Why a `skipKotlinLines` gate exists, spelled in the skip message with the vocabulary of `docs/contributing/versions.md`. */
enum class PluginDeriveGateKind(val key: String, val wording: String) {
    /** The construct does not exist on the gated Kotlin line. */
    NOT_APPLICABLE("not-applicable", "not applicable (construct absent on this line)"),

    /** The construct exists, but Kettle does not reproduce the line's behaviour. */
    NOT_SUPPORTED("not-supported", "not supported (K1 behavioural)"),
    ;

    companion {
        fun parse(key: String): PluginDeriveGateKind? = entries.firstOrNull { it.key == key }
    }
}

internal fun gateSkipMessage(
    kind: PluginDeriveGateKind,
    gate: String,
    reason: String?
): String = "${kind.wording} on $gate: $reason"

enum class PluginDeriveExpect {
    /** Compiles and runs clean; the entry point's return value (via `toString()`) must equal `expected.check`'s content. */
    SUCCESS,

    /** Compiles and runs clean; what the entry point prints to standard output must equal `expected.check`'s content,
     *  so a consumer can be written with `println` instead of building one result string. The entry point's own
     *  return value is ignored. */
    OUTPUT,

    /** Compilation itself must fail (a plain `-Werror` diagnostic, not a compiler crash); `expected.check`'s
     *  content must appear as a substring of the compiler's diagnostic output. */
    COMPILE_ERROR,

    /** Compilation must throw (a real scalac internal-compiler-assertion crash); `expected.check`'s content
     *  must appear as a substring of `"<cause class>: <cause message>"`. */
    CRASH,

    /** Compiles clean, but invoking the entry point throws; `expected.check`'s content must appear as a
     *  substring of the thrown exception's own full cause chain, rendered as `"<class>: <message>"` entries
     *  joined by `" <- "`. Distinct from [CRASH], which is scalac itself throwing during compilation. */
    RUNTIME_ERROR,

    /** The consumer must compile (under its `scalaOptions`); nothing is executed, so no `entryPoint` and no
     *  `expected.check` exist for it. */
    COMPILE_SUCCESS;

    companion {
        fun parse(value: String) = when (value) {
            "success" -> SUCCESS
            "output" -> OUTPUT
            "compile-error" -> COMPILE_ERROR
            "crash" -> CRASH
            "runtime-error" -> RUNTIME_ERROR
            "compile-success" -> COMPILE_SUCCESS
            else -> fail("$value's expect must be success|output|compile-error|crash|runtime-error|compile-success")
        }
    }
}

class PluginDeriveFixtureSpec(
    val mode: PluginDeriveMode,
    val entryPointFqn: String?,
    val entryPointMethod: String?,
    val expect: PluginDeriveExpect,
    val scalaOptions: List<String>,
    /** When true, the derivation step is skipped entirely and [ArrowEmittedClasspath.output]'s
     *  JVM-lifetime-cached real arrow-core derivation is used instead -- re-deriving real arrow-core per
     *  fixture folder would make the slowest operation in the test suite scale per-folder. */
    val arrowCore: Boolean,
    val description: String,
    val emitChecks: EmitChecks,
    /** Extra kotlinc arguments for the fixture's own compilation (IR-plugin mode, one `.kt` file only). */
    val kotlincArgs: List<String> = [],
    /** `-jvm-target` for the fixture's own compilation (IR-plugin mode, one `.kt` file only). */
    val jvmTarget: String? = null,
    /** The global `kettle { features { } }` entries the fixture derives with; a feature nobody sets stays off. */
    val features: KettleFeatureOverrides = KettleFeatureOverrides(),
    /** The entries of a `kettle { library("...") { features { } } }` block for the fixture's one library. Only the
     *  derived-jar path has libraries: the compiler-plugin path derives the project's own code from the global entries. */
    val libraryFeatures: KettleFeatureOverrides = KettleFeatureOverrides(),
    /** Tokens naming jars added to the scalac compile classpath and the invoke classpath. */
    val consumerClasspath: List<String> = [],
    /** Tokens naming jars added to the invoke classpath only. */
    val invokeClasspath: List<String> = [],
    /** After a successful consumer compile the scalac output must be blank. */
    val expectConsumerOutputBlank: Boolean = false,
    /** Puts the `consumerClasspath` jars ahead of the real kotlin-stdlib on the scalac compile classpath. */
    val derivedStdlibFirst: Boolean = false,
    /** Subfolder of Scala sources compiled against the derived output first; the consumer then compiles against that library too. */
    val scalaLibrary: String? = null,
    /** Kotlin test lines (`19`..`24`, from `-Dkettle.kotlinLine`) on which the fixture is skipped, each with a ledger-style reason in the description or README. */
    val skipKotlinLines: List<String> = [],
    /** What a `skipKotlinLines` gate means (`not-applicable` or `not-supported`); required with it, absent otherwise. */
    val gateKind: PluginDeriveGateKind? = null,
    /** Oldest Scala 3 line (`major.minor`) the fixture applies to; on an older oracle it is not generated, because
     *  scalac itself lacks the behaviour the fixture exercises. */
    val minScalaVersion: String? = null,
    /** `<reason>; flips when <condition>` when this fixture pins non-target behaviour, else null. */
    val knownGapReason: String? = null,
    /** Newest Scala 3 line (`major.minor`) the fixture applies to; on a newer oracle it is not generated, because
     *  scalac itself dropped the limitation the fixture pins. */
    val maxScalaVersion: String? = null,
    /** Why the fixture is gated by `skipKotlinLines` / `minScalaVersion` / `maxScalaVersion`; required with any of them. */
    val skipReason: String? = null,
) {
    /**
     * The features this fixture derives with: on the jar path the one library's own entries over the global ones, on
     * the compiler-plugin path the global ones alone.
     */
    fun resolvedFeatures(): KettleFeatures = KettleFeatureSettings(features, mapOf(FIXTURE_LIBRARY to libraryFeatures))
        .resolve(FIXTURE_LIBRARY.takeIf { mode == PluginDeriveMode.DERIVED_JAR })

    companion {
        /** The `group:artifact` a fixture's `libraryFeatures` are keyed by. */
        private const val FIXTURE_LIBRARY = "kettle.fixture:library"

        private val KOTLIN_LINE_TOKENS = ["19", "20", "21", "22", "23", "24"]

        private val KNOWN_KEYS = [
            "mode", "expect", "entryPoint", "scalaOptions", "arrowCore", "description",
            "emitChecks", "runtimeBackingSkipScope", "noWarningsMentioning", "expectClassWithoutTasty",
            "kotlincArgs", "jvmTarget", "features", "libraryFeatures", "consumerClasspath", "invokeClasspath",
            "expectFiles", "expectFilesOnKotlinLines",
            "expectNoFiles", "expectWarningCount", "expectConsumerOutputBlank", "derivedStdlibFirst", "scalaLibrary",
            "skipKotlinLines",
            "minScalaVersion", "knownGapReason", "knownGapUpstreamReason", "maxScalaVersion", "skipReason", "gateKind",
        ]

        private const val CONTEXT_PARAMETERS_TOKEN = "@context-parameters"
        private const val SERIALIZATION_PLUGIN_TOKEN = "@serialization-plugin"
        private const val SERIALIZATION_PLUGIN_PROPERTY = "kettle.serializationPlugin.jar"
        internal val CONSUMER_CLASSPATH_TOKENS =
            ["kettle-runtime", "kettle-runtime-reflect", "kettle-runtime-derived-stdlib", "kotlinx-serialization"]
        internal val INVOKE_CLASSPATH_TOKENS = ["kotlin-reflect"]

        /** Parses a fixture folder's `setup.properties`. Required keys: `mode`
         *  (`new-plugin-derive`/`new-plugin-derive(derived-jar-mode)`), `expect`
         *  (`success`/`compile-error`/`crash`/`runtime-error`/`compile-success`, case-insensitive). `entryPoint`
         *  (`fully.qualified.Object.method` -- split at the LAST `.`) is required unless `expect` is
         *  `compile-error`/`crash`/`compile-success` (which must not have one). Optional: `scalaOptions` (space-separated, defaults to `-Werror`; a
         *  present-but-blank value parses to an empty list), `arrowCore` (`true`/`false`, defaults false).
         *  Also optional: `kotlincArgs` (space-separated; `@context-parameters` expands to the Test task's
         *  context-parameters flag), `jvmTarget`, `consumerClasspath` (`kettle-runtime`, `kettle-runtime-reflect`,
         *  `kettle-runtime-derived-stdlib`, `kotlinx-serialization`), `invokeClasspath` (`kotlin-reflect`) and `expectConsumerOutputBlank`.
         *  Also required: `description` (free text, one line). Optional emit-time checks: see [EmitChecks]. */
        fun parse(setupFile: Path): PluginDeriveFixtureSpec {
            val setup = SetupProperties(setupFile)
            val props = setup.properties

            val unknownKeys = props.stringPropertyNames() - KNOWN_KEYS.toSet()
            check(unknownKeys.isEmpty()) { "$setupFile has unknown key(s) $unknownKeys; known keys: $KNOWN_KEYS" }

            val mode = PluginDeriveMode.parse(setup.require("mode"))
            val expect = PluginDeriveExpect.parse(setup.require("expect").lowercase())

            val entryPoint = props.getProperty("entryPoint")?.trim()?.ifBlank { null }
            check(expect != PluginDeriveExpect.COMPILE_SUCCESS || entryPoint == null) {
                "$setupFile sets entryPoint but expect=compile-success executes nothing"
            }
            check(
                expect != PluginDeriveExpect.COMPILE_SUCCESS ||
                    !Files.exists(setupFile.resolveSibling("expected.check")),
            ) {
                "$setupFile has an expected.check but expect=compile-success compares nothing"
            }
            val [entryPointFqn, entryPointMethod] = if (entryPoint != null) {
                val lastDot = entryPoint.lastIndexOf('.')
                withClue("$setupFile's entryPoint '$entryPoint' must be 'fully.qualified.Object.method'") {
                    lastDot shouldBeGreaterThan 0
                }
                entryPoint.substring(0, lastDot) to entryPoint.substring(lastDot + 1)
            } else {
                withClue(
                    "$setupFile is missing required key 'entryPoint' (only optional when expect is compile-error/crash/compile-success)",
                ) {
                    ENTRY_POINT_OPTIONAL shouldContain expect
                }
                null to null
            }

            fun tokens(key: String, known: List<String>): List<String> {
                val values = props
                    .getProperty(key)
                    ?.split(',')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() } ?: []
                val unknown = values - known.toSet()
                check(unknown.isEmpty()) { "$setupFile's $key has unknown token(s) $unknown; known: $known" }
                return values
            }

            val arrowCore = props.getProperty("arrowCore")?.trim()?.toBoolean() ?: false
            val kotlincArgs = props
                .getProperty("kotlincArgs")
                ?.trim()
                ?.split(Regex("\\s+"))
                ?.filter { it.isNotBlank() }
                ?.flatMap {
                    when (it) {
                        CONTEXT_PARAMETERS_TOKEN -> contextParametersFlagArgs()
                        SERIALIZATION_PLUGIN_TOKEN -> ["-Xplugin=${System.getProperty(SERIALIZATION_PLUGIN_PROPERTY)}"]
                        else -> [it]
                    }
                } ?: []
            val jvmTarget = props.getProperty("jvmTarget")?.trim()?.ifBlank { null }
            check((kotlincArgs.isEmpty() && jvmTarget == null) || !arrowCore) {
                "$setupFile sets kotlincArgs/jvmTarget, which only apply to a freshly derived fixture"
            }
            check(jvmTarget == null || mode == PluginDeriveMode.IR_PLUGIN) {
                "$setupFile sets jvmTarget, which only applies to new-plugin-derive mode"
            }
            val expectBlank = props.getProperty("expectConsumerOutputBlank")?.trim()?.toBoolean() ?: false
            check(!expectBlank || expect in BLANK_CHECKABLE) {
                "$setupFile sets expectConsumerOutputBlank, which needs expect=success|output|compile-success|runtime-error"
            }

            val derivedStdlibFirst = props.getProperty("derivedStdlibFirst")?.trim()?.toBoolean() ?: false
            check(
                !derivedStdlibFirst ||
                    "kettle-runtime-derived-stdlib" in tokens("consumerClasspath", CONSUMER_CLASSPATH_TOKENS),
            ) {
                "$setupFile sets derivedStdlibFirst, which needs kettle-runtime-derived-stdlib on consumerClasspath"
            }

            val skipKotlinLines = tokens("skipKotlinLines", KOTLIN_LINE_TOKENS)
            val minScalaVersion = props
                .getProperty("minScalaVersion")
                ?.trim()
                ?.ifBlank { null }
                ?.also {
                    check(ScalaVersions.parse(it).major == 3) { "$setupFile's minScalaVersion must be a Scala 3 line" }
                }
            val maxScalaVersion = props
                .getProperty("maxScalaVersion")
                ?.trim()
                ?.ifBlank { null }
                ?.also {
                    check(ScalaVersions.parse(it).major == 3) { "$setupFile's maxScalaVersion must be a Scala 3 line" }
                }
            val skipReason = props.getProperty("skipReason")?.trim()?.ifBlank { null }
            check(
                skipReason != null || (skipKotlinLines.isEmpty() && minScalaVersion == null && maxScalaVersion == null),
            ) {
                "$setupFile sets skipKotlinLines, minScalaVersion or maxScalaVersion without a non-blank skipReason"
            }

            val gateKindKey = props.getProperty("gateKind")?.trim()?.ifBlank { null }
            val gateKind = gateKindKey?.let {
                PluginDeriveGateKind.parse(it)
                    ?: error(
                        "$setupFile's gateKind '$it' is unknown; known: ${PluginDeriveGateKind.entries.map { kind ->
                            kind.key
                        }}",
                    )
            }
            check((gateKind != null) == skipKotlinLines.isNotEmpty()) {
                "$setupFile must set gateKind (${PluginDeriveGateKind.entries.map { it.key }}) exactly when it sets skipKotlinLines"
            }

            return PluginDeriveFixtureSpec(
                mode = mode,
                entryPointFqn = entryPointFqn,
                entryPointMethod = entryPointMethod,
                expect = expect,
                scalaOptions = props
                    .getProperty("scalaOptions")
                    ?.trim()
                    ?.split(Regex("\\s+"))
                    ?.filter { it.isNotBlank() } ?: ["-Werror"],
                arrowCore = arrowCore,
                description = FixtureDescription.parse(props, setupFile),
                emitChecks = EmitChecks.parse(props, setupFile),
                kotlincArgs = kotlincArgs,
                jvmTarget = jvmTarget,
                features = KettleFeatureOverrides.parse(props.getProperty("features").orEmpty()),
                libraryFeatures = KettleFeatureOverrides.parse(props.getProperty("libraryFeatures").orEmpty()),
                consumerClasspath = tokens("consumerClasspath", CONSUMER_CLASSPATH_TOKENS),
                invokeClasspath = tokens("invokeClasspath", INVOKE_CLASSPATH_TOKENS),
                expectConsumerOutputBlank = expectBlank,
                derivedStdlibFirst = derivedStdlibFirst,
                scalaLibrary = props.getProperty("scalaLibrary")?.trim()?.ifBlank { null },
                skipKotlinLines = skipKotlinLines,
                gateKind = gateKind,
                minScalaVersion = minScalaVersion,
                knownGapReason = FixtureKnownGap.parse(props, setupFile),
                maxScalaVersion = maxScalaVersion,
                skipReason = skipReason,
            )
        }

        private val ENTRY_POINT_OPTIONAL =
            [PluginDeriveExpect.COMPILE_ERROR, PluginDeriveExpect.CRASH, PluginDeriveExpect.COMPILE_SUCCESS]
        private val BLANK_CHECKABLE =
            [
                PluginDeriveExpect.SUCCESS,
                PluginDeriveExpect.OUTPUT,
                PluginDeriveExpect.COMPILE_SUCCESS,
                PluginDeriveExpect.RUNTIME_ERROR,
            ]
    }
}

/** What a derivation produced, as far as emit-time checks can observe it; a `null` channel is not observable
 *  in that mode and any check that needs it fails loudly instead of passing vacuously. */
class EmitObservation(
    /** Kettle's own diagnostics (compiler messages containing `Kettle:`). */
    val kettleWarnings: List<String>?,
    /** Runtime-backing skip entries from the attribution pass. */
    val runtimeBackingSkips: List<String>,
    /** Relative paths of every emitted file, e.g. `p/Anno.class`. */
    val files: List<String>?,
    /** `DerivedJar.skipped` entries; `null` outside derived-jar mode. */
    val derivedSkips: List<String>? = null,
)

/** One `expectWarningCount` entry: the number of Kettle warnings containing [text] must lie in [min]..[max]. */
class WarningCount(
    val min: Int?,
    val max: Int?,
    val text: String
) {
    fun violation(warnings: List<String>): String? {
        val count = warnings.count { text in it }
        val low = min != null && count < min
        val high = max != null && count > max
        return if (low || high) {
            "expected ${min ?: ""}..${max ?: ""} Kettle warning(s) containing '$text'; got $count in: $warnings"
        } else {
            null
        }
    }

    companion {
        private val ENTRY = Regex("(\\d*)\\.\\.(\\d*)=(.+)")

        fun parse(entry: String, setupFile: Path): WarningCount {
            val match = checkNotNull(ENTRY.matchEntire(entry.trim())) {
                "$setupFile's expectWarningCount entry '$entry' must look like 'min..max=text' (either bound may be empty)"
            }
            val min = match.groupValues[1].toIntOrNull()
            val max = match.groupValues[2].toIntOrNull()
            check(min != null || max != null) { "$setupFile's expectWarningCount entry '$entry' has no bound" }
            check(min == null || max == null || min <= max) {
                "$setupFile's expectWarningCount entry '$entry' has min > max"
            }
            return WarningCount(min, max, match.groupValues[3].trim())
        }
    }
}

/**
 * The opt-in, per-fixture emit-time checks a `setup.properties` can declare (plus an optional
 * `expected.warnings` sibling file), restoring the assertions on the derivation step itself that a
 * hand-written acceptance test made right after emitting and before compiling any consumer.
 */
data class EmitChecks(
    val noKettleWarnings: Boolean,
    val noRuntimeBackingSkips: Boolean,
    /** When set, [noRuntimeBackingSkips] only considers skip entries containing this text. */
    val runtimeBackingSkipScope: String?,
    /** No Kettle warning may contain any of these texts. */
    val noWarningsMentioning: List<String>,
    /** Fully-qualified class names whose `.class` must be emitted and whose `.tasty` must not. */
    val classesWithoutTasty: List<String>,
    /** One entry per expected Kettle warning; every text in an entry must appear in exactly one distinct warning. */
    val expectedWarnings: List<List<String>>,
    /** The derived-jar assembler must have skipped nothing. */
    val noDerivedSkips: Boolean = false,
    /** Relative emitted paths that must be present. */
    val expectFiles: List<String> = [],
    /** Relative emitted paths that must be absent. */
    val expectNoFiles: List<String> = [],
    /** When not empty, [expectFiles] is only enforced by the per-line test task of one of these Kotlin lines. */
    val expectFilesOnKotlinLines: List<String> = [],
    val warningCounts: List<WarningCount> = [],
) {
    fun violations(observation: EmitObservation): List<String> {
        val found = mutableListOf<String>()
        val needsWarnings = noKettleWarnings || noWarningsMentioning.isNotEmpty() || expectedWarnings.isNotEmpty() ||
            warningCounts.isNotEmpty()
        val warnings = if (needsWarnings) {
            checkNotNull(observation.kettleWarnings) { "this fixture's mode does not expose Kettle warnings" }
        } else {
            []
        }
        if (noKettleWarnings && warnings.isNotEmpty()) {
            found += "expected no Kettle warnings; got: $warnings"
        }
        if (noRuntimeBackingSkips) {
            val scopes = runtimeBackingSkipScope?.split(',')?.map { it.trim() }?.filter { it.isNotEmpty() } ?: []
            val skips = observation.runtimeBackingSkips.filter { skip -> scopes.isEmpty() || scopes.any { it in skip } }
            if (skips.isNotEmpty()) found += "expected no runtime-backing skips; got: $skips"
        }
        if (noDerivedSkips) {
            val skipped =
                checkNotNull(observation.derivedSkips) { "this fixture's mode does not expose derived-jar skips" }
            if (skipped.isNotEmpty()) found += "expected no derived-jar skips; got: $skipped"
        }
        if (expectFiles.isNotEmpty() || expectNoFiles.isNotEmpty()) {
            val files = checkNotNull(observation.files) { "this fixture's mode does not expose emitted files" }
            val line = System.getProperty("kettle.kotlinLine")
            val enforced = expectFilesOnKotlinLines.isEmpty() || line in expectFilesOnKotlinLines
            if (enforced) {
                for (path in expectFiles) {
                    if (path !in
                        files
                    ) {
                        found += "expected $path to be emitted; got: $files"
                    }
                }
            }
            for (path in expectNoFiles) if (path in files) found += "expected $path not to be emitted; got: $files"
        }
        for (count in warningCounts) count.violation(warnings)?.let { found += it }
        for (text in noWarningsMentioning) {
            val mentioning = warnings.filter { text in it }
            if (mentioning.isNotEmpty()) found += "'$text' must not be mentioned by a Kettle warning; got: $mentioning"
        }
        if (classesWithoutTasty.isNotEmpty()) {
            val files = checkNotNull(observation.files) { "this fixture's mode does not expose emitted files" }
            for (fqn in classesWithoutTasty) {
                val path = fqn.replace('.', '/')
                if ("$path.class" !in files) found += "expected $path.class to be emitted; got: $files"
                if ("$path.tasty" in files) found += "expected no $path.tasty; got: $files"
            }
        }
        if (expectedWarnings.isNotEmpty()) {
            if (warnings.size != expectedWarnings.size) {
                found += "expected exactly ${expectedWarnings.size} Kettle warning(s); got ${warnings.size}: $warnings"
            }
            val matchedIndices = mutableSetOf<Int>()
            for (expected in expectedWarnings) {
                val matches =
                    warnings.indices.filter { index -> expected.all { line -> lineMatches(line, warnings[index]) } }
                if (matches.size == 1) {
                    matchedIndices += matches.single()
                } else {
                    found +=
                        "expected exactly one Kettle warning containing all of $expected; ${matches.size} matched in: $warnings"
                }
            }
            if (matchedIndices.size != expectedWarnings.size &&
                found.none { "exactly one Kettle warning containing" in it }
            ) {
                found += "two expected-warning entries matched the same Kettle warning: $warnings"
            }
        }
        return found
    }

    companion {
        val NONE = EmitChecks(
            noKettleWarnings = false,
            noRuntimeBackingSkips = false,
            runtimeBackingSkipScope = null,
            noWarningsMentioning = [],
            classesWithoutTasty = [],
            expectedWarnings = [],
        )

        private const val REGEX_PREFIX = "re:"
        private val CHECK_TOKENS = ["no-kettle-warnings", "no-runtime-backing-skips", "no-derived-skips"]

        /** A line starting with `re:` is a regular expression searched (find semantics) in the warning; any
         *  other line is a plain substring. */
        private fun lineMatches(line: String, warning: String): Boolean = if (line.startsWith(REGEX_PREFIX)) {
            Regex(line.removePrefix(REGEX_PREFIX)).containsMatchIn(warning)
        } else {
            line in
                warning
        }

        /** Parses the optional emit keys of [props] (read from [setupFile]) and the sibling `expected.warnings`
         *  file, if present (blank-line separated paragraphs, one per expected warning, one required text per
         *  line). Unknown `emitChecks` tokens fail fast. */
        fun parse(props: Properties, setupFile: Path): EmitChecks {
            fun list(key: String): List<String> = props
                .getProperty(key)
                ?.split(',')
                ?.map { it.trim() }
                ?.filter { it.isNotEmpty() } ?: []

            val tokens = list("emitChecks")
            val unknown = tokens - CHECK_TOKENS.toSet()
            check(unknown.isEmpty()) { "$setupFile's emitChecks has unknown token(s) $unknown; known: $CHECK_TOKENS" }
            val scope = props.getProperty("runtimeBackingSkipScope")?.trim()?.ifBlank { null }
            check(scope == null || "no-runtime-backing-skips" in tokens) {
                "$setupFile sets runtimeBackingSkipScope without emitChecks=no-runtime-backing-skips"
            }
            val warningsFile = setupFile.resolveSibling("expected.warnings")
            val expectedWarnings = if (Files.exists(warningsFile)) {
                warningsFile
                    .readText()
                    .split(Regex("\\R\\s*\\R"))
                    .map { paragraph -> paragraph.lines().map { it.trim() }.filter { it.isNotEmpty() } }
                    .filter { it.isNotEmpty() }
            } else {
                []
            }
            check(expectedWarnings.isEmpty() || "no-kettle-warnings" !in tokens) {
                "$setupFile combines emitChecks=no-kettle-warnings with an expected.warnings file"
            }
            expectedWarnings
                .flatten()
                .filter { it.startsWith(REGEX_PREFIX) }
                .forEach { val _ = Regex(it.removePrefix(REGEX_PREFIX)) }
            return EmitChecks(
                noKettleWarnings = "no-kettle-warnings" in tokens,
                noRuntimeBackingSkips = "no-runtime-backing-skips" in tokens,
                runtimeBackingSkipScope = scope,
                noWarningsMentioning = list("noWarningsMentioning"),
                classesWithoutTasty = list("expectClassWithoutTasty"),
                expectedWarnings = expectedWarnings,
                noDerivedSkips = "no-derived-skips" in tokens,
                expectFiles = list("expectFiles"),
                expectNoFiles = list("expectNoFiles"),
                expectFilesOnKotlinLines = list("expectFilesOnKotlinLines"),
                warningCounts = props
                    .getProperty("expectWarningCount")
                    ?.split(';')
                    ?.map { it.trim() }
                    ?.filter { it.isNotEmpty() }
                    ?.map { WarningCount.parse(it, setupFile) } ?: [],
            )
        }
    }
}

class PluginDeriveFixtureResult(
    val passed: Boolean,
    /** Human-readable failure explanation, empty when [passed]. */
    val failureMessage: String,
    /** Full diagnostic transcript (compiler output, derivation report, etc.) -- always printed by the
     *  caller, pass or fail, so a red run never destroys its own evidence. */
    val diagnostics: String,
)

object PluginDeriveFixtureRunner {
    /**
     * Derives `dir`'s literal Kotlin source per `spec` and returns the single classpath entry (a
     * `classesDir` for [PluginDeriveMode.IR_PLUGIN]/`arrowCore`, a jar for [PluginDeriveMode.DERIVED_JAR]) a
     * real `scalac` can consume.
     */
    private class Derivation(val classpathEntry: Path, val observation: EmitObservation)

    private fun KettleEmittedOutput.observe() =
        EmitObservation(kettleWarnings, attribution.runtimeBacking.skipped, files)

    private fun consumerJars(tokens: List<String>): List<Path> = tokens.flatMap { token ->
        when (token) {
            "kettle-runtime" -> listOf(
                Paths.get(
                    Class
                        .forName("halotukozak.kettle.runtime.FutureContinuation")
                        .protectionDomain.codeSource.location
                        .toURI(),
                ),
            )

            "kettle-runtime-reflect" -> listOf(
                Paths.get(
                    Class
                        .forName("halotukozak.kettle.runtime.reflect.KTypeOf\$package")
                        .protectionDomain.codeSource.location
                        .toURI(),
                ),
            )

            "kettle-runtime-derived-stdlib" -> pathsOfProperty("kettle.runtime.derivedStdlibJar")

            "kotlin-reflect" -> pathsOfProperty("kettle.kotlinReflect.jar")

            "kotlinx-serialization" -> listOf(
                "kotlinx.serialization.KSerializer",
                "kotlinx.serialization.json.Json",
            ).map {
                Paths.get(
                    Class
                        .forName(it)
                        .protectionDomain.codeSource.location
                        .toURI(),
                )
            }

            else -> error("unknown classpath token '$token'")
        }
    }

    private fun pathsOfProperty(name: String): List<Path> {
        val value = withClue("system property '$name' is not set") {
            System.getProperty(name)?.ifBlank { null }.shouldNotBeNull()
        }
        return value.split(java.io.File.pathSeparator).filter { it.isNotBlank() }.map(Paths::get)
    }

    private fun deriveFor(
        dir: Path,
        spec: PluginDeriveFixtureSpec,
        tmp: Path
    ): Derivation {
        if (spec.arrowCore) {
            val output = ArrowEmittedClasspath.output
            return Derivation(output.classesDir, output.observe())
        }
        val ktFiles = Files.list(dir).use { stream ->
            stream.filter { it.extension == "kt" }.sorted(compareBy { it.name }).toList()
        }
        withClue("$dir has no .kt source files") { ktFiles.shouldNotBeEmpty() }
        return when (spec.mode) {
            PluginDeriveMode.IR_PLUGIN -> {
                val out = if (ktFiles.size == 1) {
                    val only = ktFiles.single()
                    KettleEmittedClasspath.from(
                        tmp,
                        only.name to only.readText(),
                        jvmTarget = spec.jvmTarget,
                        extraArgs = spec.kotlincArgs,
                        features = spec.resolvedFeatures(),
                    )
                } else {
                    check(spec.kotlincArgs.isEmpty() && spec.jvmTarget == null) {
                        "$dir: kotlincArgs/jvmTarget need a single .kt file, found ${ktFiles.map { it.name }}"
                    }
                    val written = ktFiles.map { file ->
                        val dest = tmp.resolve(file.name)
                        Files.writeString(dest, file.readText())
                        dest
                    }
                    KettleEmittedClasspath.fromFiles(tmp, written, spec.resolvedFeatures())
                }
                Derivation(out.classesDir, out.observe())
            }

            PluginDeriveMode.DERIVED_JAR -> {
                val plainJar = compilePlainFixtureJar(
                    tmp,
                    ktFiles.map { it.name to it.readText() },
                    extraArgs = spec.kotlincArgs,
                )
                val derived = DerivedJarAssembler.assemble(
                    plainJar = plainJar,
                    classpath = [ConsumerJarOracle.kotlinStdlibJar],
                    workRoot = tmp.resolve("derive"),
                    outJar = tmp.resolve("derived.jar"),
                    features = spec.resolvedFeatures(),
                )
                Derivation(
                    derived.jar,
                    EmitObservation(null, derived.report.runtimeBacking.skipped, null, derived.skipped),
                )
            }
        }
    }

    /** The members of [dir]'s own list of known gaps, each line `<member>|#<issue>`. */
    private fun knownMissingMembers(dir: Path): Set<String> {
        val file = dir.resolve(KNOWN_MISSING_FILE)
        if (!Files.exists(file)) return []
        return file
            .readText()
            .lines()
            .filter { it.isNotBlank() && !it.startsWith("#") }
            .map { line ->
                val [member, issue] = line.split('|', limit = 2)
                check(issue.startsWith("#")) { "$file: '$line' names no issue" }
                member
            }.toSet()
    }

    private const val KNOWN_MISSING_FILE = "known-missing-members.txt"

    // The member check costs seconds per fixture, so it runs as its own job that stops after the check instead of
    // inside the full fixture run.
    private val MEMBER_CHECK_ONLY: Boolean = System.getProperty("kettle.fixtureMemberCheck") == "true"

    /** Each miss is a member a Scala caller compiles against and then fails on with `NoSuchMethodError`. */
    internal fun missingMembers(
        derived: Path,
        consumer: List<Path>,
        tmp: Path
    ): List<String> {
        val jar = if (Files.isDirectory(derived)) jarOf(derived, tmp.resolve("derived-members.jar")) else derived
        // The derived stdlib goes before the real one: tasty-query cannot read the generic signatures of some real
        // stdlib classes, such as kotlin.Result.
        val stdlib = pathsOfProperty("kettle.runtime.derivedStdlibJar").plusElement(ConsumerJarOracle.kotlinStdlibJar)
        val classpath = (consumer + stdlib).distinct() + ScalaOracle.classpathEntries
        return TastyMemberExistence
            .check(jar, classpath)
            .misses
            .map { it.id }
            .distinct()
    }

    private fun jarOf(dir: Path, jar: Path): Path {
        JarOutputStream(Files.newOutputStream(jar)).use { out ->
            Files.walk(dir).use { paths ->
                for (file in paths.filter { Files.isRegularFile(it) }) {
                    out.putNextEntry(JarEntry(dir.relativize(file).invariantSeparatorsPathString))
                    Files.copy(file, out)
                    out.closeEntry()
                }
            }
        }
        return jar
    }

    /** Compiles the library stage; the failure message, or null when it compiled. */
    private fun compileScalaLibrary(
        libraryDir: Path,
        out: Path,
        classpath: List<Path>,
        spec: PluginDeriveFixtureSpec,
    ): String? {
        val sources = Files.list(libraryDir).use { stream ->
            stream.filter { it.extension == "scala" }.toList().associate { it.name to it.readText() }
        }
        withClue("$libraryDir has no .scala source files") { sources.shouldNotBeEmpty() }
        val compiled = ScalaOracle.compile(sources, out, classpath, spec.scalaOptions)
        return if (compiled.success) null else "the Scala library stage failed to compile:\n${compiled.output}"
    }

    /**
     * Runs the fixture folder at [dir] (must contain exactly one `setup.properties`, one or more `*.kt`
     * files -- unless `arrowCore=true` -- one or more `*.scala` files, and one `expected.check`) and
     * returns the outcome. Never throws for an expected [PluginDeriveExpect.CRASH]/[PluginDeriveExpect.RUNTIME_ERROR]
     * fixture -- the throw itself is part of the expected, asserted outcome.
     */
    fun run(dir: Path, tmp: Path): PluginDeriveFixtureResult {
        val spec = PluginDeriveFixtureSpec.parse(dir.resolve("setup.properties"))
        val checkFile = dir.resolve("expected.check")
        val expectedCheck = if (spec.expect == PluginDeriveExpect.COMPILE_SUCCESS) "" else checkFile.readText().trim()
        val scalaSources = Files.list(dir).use { stream ->
            stream.filter { it.extension == "scala" }.toList().associate { it.name to it.readText() }
        }
        withClue("$dir has no .scala source files") { scalaSources.shouldNotBeEmpty() }

        val diagnostics = StringBuilder()

        fun log(line: String) {
            diagnostics.appendLine(line)
        }
        log("[${dir.name}] description: ${spec.description}")

        val derivation = deriveFor(dir, spec, tmp)
        val derivedMain = derivation.classpathEntry
        log("[${dir.name}] derived classpath entry: $derivedMain")
        val emitViolations = spec.emitChecks.violations(derivation.observation)
        // Every pilot site needs real kotlin-stdlib on the classpath -- dotc forces full completion of a
        // referenced Kotlin stdlib type even without a direct call. The real stdlib comes before the consumer jars,
        // so a real kotlin.* classfile wins over a derived one of the same name; `derivedStdlibFirst` flips that
        // for a fixture whose consumer reaches the members of a derived stdlib class.
        val consumer = consumerJars(spec.consumerClasspath)
        val classpath = if (spec.derivedStdlibFirst) {
            (listOf(derivedMain) + consumer).plusElement(ConsumerJarOracle.kotlinStdlibJar)
        } else {
            listOf(derivedMain, ConsumerJarOracle.kotlinStdlibJar) + consumer
        }
        val libraryOut = tmp.resolve("library-out")
        val libraryFailure = spec.scalaLibrary?.let { library ->
            compileScalaLibrary(dir.resolve(library), libraryOut, classpath, spec)
        }
        if (libraryFailure != null) return PluginDeriveFixtureResult(false, libraryFailure, diagnostics.toString())
        val libraryEntries = listOfNotNull(libraryOut.takeIf { spec.scalaLibrary != null })
        val compileClasspath = classpath + libraryEntries
        val invokeClasspath = compileClasspath + consumerJars(spec.invokeClasspath)
        val outDir = tmp.resolve("out")

        fun fail(message: String) = PluginDeriveFixtureResult(false, message, diagnostics.toString())

        fun pass() = PluginDeriveFixtureResult(true, "", diagnostics.toString())

        if (!spec.arrowCore && MEMBER_CHECK_ONLY) {
            val missing = missingMembers(derivedMain, consumer, tmp)
            val known = knownMissingMembers(dir)
            val unknown = missing - known
            if (unknown.isNotEmpty()) {
                return fail("the TASTy declares members that no class file provides:\n" + unknown.joinToString("\n"))
            }
            val fixed = known - missing.toSet()
            if (fixed.isNotEmpty()) {
                return fail(
                    "delete from $KNOWN_MISSING_FILE, a class file provides these now:\n" + fixed.joinToString("\n"),
                )
            }
        }
        if (MEMBER_CHECK_ONLY) return pass()

        if (emitViolations.isNotEmpty()) {
            return fail("emit-time checks failed:\n" + emitViolations.joinToString("\n"))
        }

        fun blankViolation(output: String): String? = if (spec.expectConsumerOutputBlank &&
            output.isNotBlank()
        ) {
            "expected a blank consumer compile output but got:\n$output"
        } else {
            null
        }

        return when (spec.expect) {
            PluginDeriveExpect.COMPILE_SUCCESS -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, compileClasspath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (!compiled.success) {
                    fail("expected compilation to succeed but it failed:\n${compiled.output}")
                } else {
                    blankViolation(compiled.output)?.let(::fail) ?: pass()
                }
            }

            PluginDeriveExpect.SUCCESS, PluginDeriveExpect.OUTPUT -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, compileClasspath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (!compiled.success) {
                    return fail("expected compilation to succeed but it failed:\n${compiled.output}")
                }
                blankViolation(compiled.output)?.let { return fail(it) }
                val entryClasspath = [outDir] + invokeClasspath
                val entryFqn = spec.entryPointFqn.shouldNotBeNull()
                val entryMethod = spec.entryPointMethod.shouldNotBeNull()
                val actual = if (spec.expect == PluginDeriveExpect.OUTPUT) {
                    ScalaOracle.invokeObjectMethodCapturingStdout(entryClasspath, entryFqn, entryMethod)
                } else {
                    ScalaOracle.invokeObjectMethod(entryClasspath, entryFqn, entryMethod).toString()
                }.trim()
                log("[${dir.name}] actual: $actual")
                log("[${dir.name}] expected: $expectedCheck")
                if (actual != expectedCheck) {
                    fail("actual output did not match expected.check.\nexpected: $expectedCheck\nactual:   $actual")
                } else {
                    pass()
                }
            }

            PluginDeriveExpect.COMPILE_ERROR -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, compileClasspath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (compiled.success) {
                    return fail("expected compilation to fail (a plain diagnostic) but it succeeded")
                }
                if (expectedCheck !in compiled.output) {
                    fail(
                        "compiler diagnostic output did not contain expected.check's text.\n" +
                            "expected substring: $expectedCheck\nactual output:\n${compiled.output}",
                    )
                } else {
                    pass()
                }
            }

            PluginDeriveExpect.CRASH -> {
                val thrown = runCatching {
                    ScalaOracle.compile(scalaSources, outDir, compileClasspath, spec.scalaOptions)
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

            PluginDeriveExpect.RUNTIME_ERROR -> {
                val compiled = ScalaOracle.compile(scalaSources, outDir, compileClasspath, spec.scalaOptions)
                log("[${dir.name}] compile success=${compiled.success}")
                log("[${dir.name}] compile output:\n${compiled.output}")
                if (!compiled.success) {
                    return fail("expected compilation to succeed but it failed:\n${compiled.output}")
                }
                blankViolation(compiled.output)?.let { return fail(it) }
                val thrown = runCatching {
                    ScalaOracle.invokeObjectMethod(
                        [outDir] + invokeClasspath,
                        spec.entryPointFqn.shouldNotBeNull(),
                        spec.entryPointMethod.shouldNotBeNull(),
                    )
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
}
