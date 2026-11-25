package halotukozak.kettle.emitter.fixture

import halotukozak.kettle.consumer.DerivedJarAssembler
import halotukozak.kettle.emitter.support.AstDecoder
import halotukozak.kettle.emitter.support.TastyDump
import halotukozak.kettle.testkit.FixtureDescription
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.ScalaVersions
import halotukozak.kettle.testkit.SetupProperties
import halotukozak.kettle.testkit.discoverFixtureDirs
import halotukozak.kettle.util.ZipFile
import io.kotest.assertions.fail
import io.kotest.assertions.withClue
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.maps.shouldHaveSize
import io.kotest.matchers.nulls.shouldNotBeNull
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test TASTY-structure fixture: a real `.tasty` entry -- either real dotc's OWN output from
 * compiling a real `.scala` file ([SourceKind.SCALA], the "ground truth" shape), or Kettle's OWN derived
 * output from a real, already Gradle-compiled plain-Kotlin fixture jar ([SourceKind.KOTLIN_DERIVED]) -- is
 * decoded via [AstDecoder] and rendered as an indented text dump ([AstDecoder.render]), then compared
 * EXACTLY against the folder's own `expected.check` golden file. Replaces hand-written structural
 * assertions (`node.child(TastyFormat.VALDEF())!!...hasFlag(...)` checks) with a plain golden-dump
 * diff -- the same discipline real dotc/scalac's own test suites use for AST-shape regression tests.
 */
enum class SourceKind {
    /** The folder's one `*.scala` file is compiled through [ScalaOracle.compile] (real dotc); `tastyEntry`
     *  is the `.tasty` file's path relative to the compiler's own `-d` output directory. */
    SCALA,

    /** `library`'s already Gradle-resolved plain-Kotlin fixture jar (a `kettle.<library>.jar` or
     *  `kettle.<library>.files` system property) is derived through the real production
     *  [DerivedJarAssembler]; `tastyEntry` is the derived jar's internal zip entry name. */
    KOTLIN_DERIVED,
}

class TastyDumpFixtureSpec(
    val sourceKind: SourceKind,
    /** For [SourceKind.SCALA]: the compiled `.tasty`'s path relative to its producing stage's compile
     *  output dir (e.g. `kettle/ref/Box.tasty`). For [SourceKind.KOTLIN_DERIVED]: the derived jar's zip
     *  entry name (e.g. `kettle/mutableobj/MutableObjectFixture.tasty`). */
    val tastyEntry: String,
    /** [SourceKind.SCALA] only, required when the folder has more than one `*.scala` file: the compile
     *  order, one filename per stage. Stage N compiles with every earlier stage's own output dir appended
     *  to the classpath (via `ScalaOracle.compile`'s `extraClasspath`), so a later stage can reference a
     *  name declared by an earlier one as a genuinely separate compilation unit -- the shape real-world
     *  cross-file/cross-package references need, which a single combined compile can't produce. [tastyEntry]
     *  is looked up across every stage's output dir, searching from the LAST stage backwards (the stage
     *  that references the others is normally the one whose tasty the fixture actually wants to render).
     *  Left `null` when the folder has exactly one `.scala` file: that file is its own one-stage order. */
    val sources: List<String>?,
    /** [SourceKind.KOTLIN_DERIVED] only: the library key resolving to either a single
     *  `kettle.<library>.jar` system property, or a `kettle.<library>.files` list (the first entry whose
     *  filename equals [mainJar] is the `plainJar`; every other entry is a classpath sibling). */
    val library: String?,
    /** [SourceKind.KOTLIN_DERIVED] only, when [library] resolves to a `.files` list rather than a single
     *  `.jar` property. */
    val mainJar: String?,
    /** Required free-text explanation of what this fixture proves -- the folder-fixture replacement for
     *  the KDoc a hand-written `@Test` method used to carry. Printed in diagnostics and the test's own
     *  display name; never parsed or matched against. */
    val description: String,
) {
    companion {
        /** Parses a fixture folder's `setup.properties`. Required: `sourceKind` (`scala`/`kotlin-derived`,
         *  case-insensitive), `tastyEntry`, `description` (free text). [SourceKind.KOTLIN_DERIVED]
         *  additionally requires `library` (plus `mainJar` when that library resolves to a `.files` list,
         *  not a single `.jar`). [SourceKind.SCALA] additionally requires `sources` (comma-separated
         *  compile order) when the folder has more than one `.scala` file. */
        fun parse(setupFile: Path): TastyDumpFixtureSpec {
            val setup = SetupProperties(setupFile)
            val props = setup.properties

            val kind = when (setup.require("sourceKind").lowercase()) {
                "scala" -> SourceKind.SCALA
                "kotlin-derived" -> SourceKind.KOTLIN_DERIVED
                else -> fail("$setupFile's sourceKind must be scala|kotlin-derived")
            }
            if (kind == SourceKind.KOTLIN_DERIVED) setup.require("library")

            return TastyDumpFixtureSpec(
                sourceKind = kind,
                tastyEntry = setup.require("tastyEntry"),
                sources = props
                    .getProperty("sources")
                    ?.trim()
                    ?.ifBlank { null }
                    ?.split(",")
                    ?.map { it.trim() }
                    ?.filter { it.isNotBlank() },
                library = props.getProperty("library")?.trim()?.ifBlank { null },
                mainJar = props.getProperty("mainJar")?.trim()?.ifBlank { null },
                description = FixtureDescription.parse(props, setupFile),
            )
        }
    }
}

class TastyDumpFixtureResult(
    val passed: Boolean,
    val failureMessage: String,
    val diagnostics: String,
)

object TastyDumpFixtureRunner {
    /** Real dotc's own `scala.annotation.internal.SourceFile` annotation embeds the compiled source's
     *  FULL ABSOLUTE PATH as a `STRINGconst` -- for [SourceKind.SCALA], [ScalaOracle.compile] writes to a
     *  fresh `Files.createTempDirectory(...)` every run, so that path is volatile and would make an exact
     *  golden-dump comparison flaky across machines/runs. Collapses any `name="<anything>/<basename>"`
     *  ending in a source-file extension down to just `name="<basename>"`. */
    private fun normalizeSourcePaths(dump: String): String =
        Regex("""name="[^"]*/([\w.$-]+\.(?:scala|kt))"""").replace(dump) { """name="${it.groupValues[1]}"""" }

    /** Scala 3.10 no longer pickles the `SourceFile` annotation, which shifts every enclosing node's `len`,
     *  the name-table indexes and the address operands (`SHARED*`, `*REFdirect`, `*REFsymbol`) the decoder
     *  renders as names. So that one golden serves every leg, a 3.10+ oracle dump and its golden are compared with
     *  that annotation subtree removed, all `len=` dropped, no name on address-operand nodes and the
     *  `scala.annotation.internal` prefix, which the next annotation now writes in full instead of sharing, read as shared. */
    private fun normalizeForOracleLeg(dump: String): String {
        val lines = dump.lines()
        val kept = mutableListOf<String>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index]
            val indent = line.length - line.trimStart().length
            if (line.trimStart().startsWith("ANNOTATION(")) {
                val subtreeEnd = (index + 1 until lines.size)
                    .firstOrNull { lines[it].length - lines[it].trimStart().length <= indent } ?: lines.size
                val subtree = lines.subList(index, subtreeEnd)
                if (subtree.any { SOURCE_FILE_CONSTRUCTOR in it }) {
                    index = subtreeEnd
                    continue
                }
            }
            kept.add(line)
            index++
        }
        return kept.joinToString("\n") { line ->
            line
                .replace("""TERMREFpkg(64) name="scala.annotation.internal"""", "SHAREDtype(61)")
                .replace(LENGTH_ATTRIBUTE, "")
                .replace(ADDRESS_OPERAND_NAME, "$1")
        }
    }

    private val LENGTH_ATTRIBUTE = Regex(""" len=\d+""")
    private val ADDRESS_OPERAND_NAME =
        Regex("""^(\s*(?:SHARED(?:type|term)|(?:TERM|TYPE)REF(?:direct|symbol))\(\d+\)) name=".*"$""")
    private const val SOURCE_FILE_CONSTRUCTOR = "scala.annotation.internal.SourceFile]"

    private fun normalizesOracleLeg(spec: TastyDumpFixtureSpec): Boolean =
        spec.sourceKind == SourceKind.SCALA && ScalaVersions.atLeast(ScalaOracle.scalaVersion, 3, 10)

    /** The golden for [dir]: a `scala` fixture records what the oracle scalac itself pickles, which differs
     *  across Scala 3 minor lines, so `expected.scala-<major>.<minor>.check` takes precedence over
     *  `expected.check` when the oracle runs that line. */
    private fun expectedCheckFile(dir: Path, spec: TastyDumpFixtureSpec): Path {
        if (spec.sourceKind == SourceKind.SCALA) {
            val [major, minor] = ScalaVersions.parse(ScalaOracle.scalaVersion)
            val lineSpecific = dir.resolve("expected.scala-$major.$minor.check")
            if (lineSpecific.exists()) return lineSpecific
        }
        return dir.resolve("expected.check")
    }

    /** Runs the fixture folder at [dir] (one `setup.properties`, for [SourceKind.SCALA] exactly one
     *  `*.scala` file, and one `expected.check`) and returns the outcome. */
    fun run(dir: Path, tmp: Path): TastyDumpFixtureResult {
        val spec = TastyDumpFixtureSpec.parse(dir.resolve("setup.properties"))
        val expectedFile = expectedCheckFile(dir, spec)
        val expectedCheck = expectedFile.readText().trim()

        val diagnostics = StringBuilder()

        fun log(line: String) {
            diagnostics.appendLine(line)
        }

        fun fail(message: String) = TastyDumpFixtureResult(false, message, diagnostics.toString())

        fun pass() = TastyDumpFixtureResult(true, "", diagnostics.toString())
        log("[${dir.name}] description: ${spec.description}")

        val tastyBytes = when (spec.sourceKind) {
            SourceKind.SCALA -> {
                val scalaSources = Files.list(dir).use { stream ->
                    stream.filter { it.extension == "scala" }.toList().associateBy { it.name }
                }
                val order = spec.sources ?: run {
                    withClue(
                        "$dir has ${scalaSources.size} .scala files (${scalaSources.keys}); add " +
                            "'sources=A.scala,B.scala' " +
                            "to setup.properties to fix their compile order",
                    ) {
                        scalaSources shouldHaveSize 1
                    }
                    scalaSources.keys.toList()
                }
                withClue("$dir's setup.properties 'sources' doesn't match its actual .scala files") {
                    order.toSet() shouldEqual scalaSources.keys
                }

                val stageOutDirs = mutableListOf<Path>()
                for ([stage, name] in order.withIndex()) {
                    val file = scalaSources.getValue(name)
                    val outDir = tmp.resolve("out$stage")
                    val result = ScalaOracle.compile(
                        mapOf(name to file.readText()),
                        outDir,
                        extraClasspath = stageOutDirs.toList(),
                    )
                    log("[${dir.name}] compile stage $stage ($name) success=${result.success}")
                    log("[${dir.name}] compile stage $stage ($name) output:\n${result.output}")
                    if (!result.success) {
                        return fail("expected stage $stage ($name) to compile but it failed:\n${result.output}")
                    }
                    stageOutDirs.add(outDir)
                }
                val tastyPath = stageOutDirs
                    .asReversed()
                    .firstOrNull { Files.exists(it.resolve(spec.tastyEntry)) }
                    ?.resolve(spec.tastyEntry)
                    ?: return fail(
                        "expected one of the ${stageOutDirs.size} compiled stage(s) to contain ${spec.tastyEntry}; " +
                            "stage output dirs: $stageOutDirs",
                    )
                Files.readAllBytes(tastyPath)
            }

            SourceKind.KOTLIN_DERIVED -> {
                val library = spec.library.shouldNotBeNull()
                val singleJarProperty = "kettle.$library.jar"
                val filesProperty = "kettle.$library.files"
                val plainJar = System.getProperty(singleJarProperty)?.let(Path::of)
                    ?: run {
                        val files = withClue(
                            "neither $singleJarProperty nor $filesProperty is set -- run via Gradle: " +
                                "./gradlew :kettle-tasty-emitter:test",
                        ) {
                            System.getProperty(filesProperty).shouldNotBeNull()
                        }.split(File.pathSeparator).filter { it.isNotBlank() }.map(Path::of)
                        val mainJar = withClue(
                            "$filesProperty resolves to a file list; setup.properties needs 'mainJar' too",
                        ) {
                            spec.mainJar.shouldNotBeNull()
                        }
                        withClue("expected exactly one '$mainJar' among $filesProperty's resolved files: $files") {
                            files.singleOrNull { it.name == mainJar }.shouldNotBeNull()
                        }
                    }
                val siblings = (System.getProperty(filesProperty) ?: "")
                    .split(File.pathSeparator)
                    .filter { it.isNotBlank() }
                    .map(Path::of)
                    .filterNot { it == plainJar }

                val derived = DerivedJarAssembler.assemble(
                    plainJar = plainJar,
                    classpath = siblings,
                    workRoot = tmp.resolve("work"),
                    outJar = tmp.resolve("derived.jar"),
                )
                log("[${dir.name}] derived jar: ${derived.jar}")
                log("[${dir.name}] skipped (${derived.skipped.size}): ${derived.skipped}")

                val entries = ZipFile(derived.jar.toFile()).use { zip ->
                    zip
                        .tastyFiles()
                        .associate { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
                }
                entries[spec.tastyEntry]
                    ?: return fail(
                        "expected derived jar to contain tasty entry '${spec.tastyEntry}'; actual entries: ${entries.keys.sorted()}",
                    )
            }
        }

        val layout = TastyDump.parse(tastyBytes)
        val astsSection = layout.section("ASTs")
            ?: return fail("'${spec.tastyEntry}' has no ASTs section; sections present: ${layout.sectionNames}")
        val actual = normalizeSourcePaths(AstDecoder.render(astsSection.bytes, layout.names).trim())
        log("[${dir.name}] actual dump:\n$actual")
        log("[${dir.name}] expected dump:\n$expectedCheck")

        val normalize: (String) -> String = if (normalizesOracleLeg(spec)) ::normalizeForOracleLeg else { it -> it }
        return if (normalize(actual) != normalize(expectedCheck)) {
            fail(
                "rendered AST dump did not match ${expectedFile.name} exactly.\n--- expected ---\n$expectedCheck\n" +
                    "--- actual ---\n$actual",
            )
        } else {
            pass()
        }
    }

    fun discover(root: Path): List<Path> = discoverFixtureDirs(root)
}
