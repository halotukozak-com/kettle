package dev.kettle.emitter.fixture

import dev.kettle.consumer.DerivedJarAssembler
import dev.kettle.emitter.support.AstDecoder
import dev.kettle.emitter.support.TastyDump
import dev.kettle.testkit.FixtureDescription
import dev.kettle.testkit.ScalaOracle
import java.io.File
import java.nio.file.Files
import java.nio.file.Path
import java.util.Properties
import java.util.zip.ZipFile
import kotlin.io.path.extension
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * One folder-per-test TASTY-structure fixture: a real `.tasty` entry -- either real dotc's OWN output from
 * compiling a real `.scala` file ([SourceKind.SCALA], the "ground truth" shape), or Kettle's OWN derived
 * output from a real, already Gradle-compiled plain-Kotlin fixture jar ([SourceKind.KOTLIN_DERIVED]) -- is
 * decoded via [AstDecoder] and rendered as an indented text dump ([AstDecoder.render]), then compared
 * EXACTLY against the folder's own `expected.check` golden file. Replaces hand-written structural
 * assertions (`node.child(TastyFormat.VALDEF())!!...assertTrue(hasFlag(...))`) with a plain golden-dump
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

data class TastyDumpFixtureSpec(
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
    companion object {
        /** Parses a fixture folder's `setup.properties`. Required: `sourceKind` (`scala`/`kotlin-derived`,
         *  case-insensitive), `tastyEntry`, `description` (free text). [SourceKind.KOTLIN_DERIVED]
         *  additionally requires `library` (plus `mainJar` when that library resolves to a `.files` list,
         *  not a single `.jar`). [SourceKind.SCALA] additionally requires `sources` (comma-separated
         *  compile order) when the folder has more than one `.scala` file. */
        fun parse(setupFile: Path): TastyDumpFixtureSpec {
            val props = Properties()
            Files.newBufferedReader(setupFile).use(props::load)

            fun require(key: String): String = props.getProperty(key)?.trim()?.ifBlank { null }
                ?: error("$setupFile is missing required key '$key'")

            val kind = when (require("sourceKind").lowercase()) {
                "scala" -> SourceKind.SCALA
                "kotlin-derived" -> SourceKind.KOTLIN_DERIVED
                else -> error("$setupFile's sourceKind must be scala|kotlin-derived")
            }
            if (kind == SourceKind.KOTLIN_DERIVED) require("library")

            return TastyDumpFixtureSpec(
                sourceKind = kind,
                tastyEntry = require("tastyEntry"),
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

data class TastyDumpFixtureResult(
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

    private fun tastyEntries(jar: Path): Map<String, ByteArray> = ZipFile(jar.toFile()).use { zip ->
        zip
            .entries()
            .asSequence()
            .filter { !it.isDirectory && it.name.endsWith(".tasty") }
            .associate { entry -> entry.name to zip.getInputStream(entry).use { it.readBytes() } }
    }

    /** Runs the fixture folder at [dir] (one `setup.properties`, for [SourceKind.SCALA] exactly one
     *  `*.scala` file, and one `expected.check`) and returns the outcome. */
    fun run(dir: Path, tmp: Path): TastyDumpFixtureResult {
        val spec = TastyDumpFixtureSpec.parse(dir.resolve("setup.properties"))
        val expectedCheck = dir.resolve("expected.check").readText().trim()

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
                    check(scalaSources.size == 1) {
                        "$dir has ${scalaSources.size} .scala files (${scalaSources.keys}); add 'sources=A.scala,B.scala' " +
                            "to setup.properties to fix their compile order"
                    }
                    scalaSources.keys.toList()
                }
                check(order.toSet() == scalaSources.keys) {
                    "$dir's setup.properties 'sources' ($order) doesn't match its actual .scala files (${scalaSources.keys})"
                }

                val stageOutDirs = mutableListOf<Path>()
                for ((stage, name) in order.withIndex()) {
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
                val library = spec.library!!
                val singleJarProperty = "kettle.$library.jar"
                val filesProperty = "kettle.$library.files"
                val plainJar = System.getProperty(singleJarProperty)?.let(Path::of)
                    ?: run {
                        val files = (
                            System.getProperty(filesProperty)
                                ?: error(
                                    "neither $singleJarProperty nor $filesProperty is set -- run via Gradle: " +
                                        "./gradlew :kettle-tasty-emitter:test",
                                )
                        ).split(File.pathSeparator).filter { it.isNotBlank() }.map(Path::of)
                        val mainJar = spec.mainJar
                            ?: error("$filesProperty resolves to a file list; setup.properties needs 'mainJar' too")
                        files.singleOrNull { it.name == mainJar }
                            ?: error("expected exactly one '$mainJar' among $filesProperty's resolved files: $files")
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

                val entries = tastyEntries(derived.jar)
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

        return if (actual != expectedCheck) {
            fail(
                "rendered AST dump did not match expected.check exactly.\n--- expected ---\n$expectedCheck\n" +
                    "--- actual ---\n$actual",
            )
        } else {
            pass()
        }
    }

    /** Lists every fixture subdirectory directly under [root] (one level, each containing its own
     *  `setup.properties`), sorted by name for stable test-report ordering. */
    fun discover(root: Path): List<Path> {
        if (!Files.isDirectory(root)) return []
        return Files.list(root).use { stream ->
            stream
                .filter { Files.isDirectory(it) && Files.exists(it.resolve("setup.properties")) }
                .sorted(compareBy { it.name })
                .toList()
        }
    }
}
