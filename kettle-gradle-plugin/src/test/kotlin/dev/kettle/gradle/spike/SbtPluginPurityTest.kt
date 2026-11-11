package dev.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldHaveSize
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.shouldBe
import io.kotest.matchers.string.shouldBeEmpty
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * The PRODUCTION-code analogue of the earlier inline-settings spike, now measured against a genuinely
 * `sbt publish`'d-then-`addSbtPlugin`'d artifact (earlier probes only ever wrote settings inline into a
 * scratch `build.sbt`). Both tests record verbatim CONFIRMED/REFUTED (resp. CLOSED/OPEN) evidence lines.
 */
class SbtPluginPurityTest {
    /** `kettle-consumer` but NOT `kettle-consumer-support` -- the support jar legitimately IS present. */
    private val kettleConsumerNotSupport = Regex("kettle-consumer(?!-support)")

    /** Descriptor tokens that must NEVER appear in the published plugin's own POM/ivy. */
    private val descriptorDenylist = [
        "org.ow2.asm",
        "asm-",
        "kotlin-metadata",
        "kettle-metadata-frontend",
        "kettle-tasty-emitter",
        "kettle-mapper",
        "kettle-model",
        "tasty-core",
    ]

    @Test
    fun `the published kettle-sbt-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val repo = SbtPluginFixture.publishOnce()

        // 3. the published plugin jar exists at the cross-versioned coordinate
        val artifactDir = repo.resolve(
            "dev/kettle/${SbtPluginFixture.NAME}${SbtPluginFixture.CROSS_SUFFIX}/${SbtPluginFixture.VERSION}",
        )
        val jars = if (Files.isDirectory(artifactDir)) {
            Files.list(artifactDir).use { s -> s.filter { it.name.endsWith(".jar") }.toList() }
        } else {
            []
        }
        withClue(
            "no *.jar at the cross-versioned coordinate ${SbtPluginFixture.publishedCoordinate} " +
                "(expected under $artifactDir)\n--- recursive listing of ${repo.resolve("dev/kettle")} ---\n" +
                SbtPluginFixture.devKettleListing(repo),
        ) {
            jars.shouldNotBeEmpty()
        }

        // 4. the published descriptor: kettle-consumer-support yes, kettle-consumer / tool transitives no
        val descriptor = SbtPluginFixture.publishedPomOrIvy(repo)
        val descriptorKind = if (descriptor.name.endsWith(".pom")) "Maven-POM" else "Ivy-XML"
        val descriptorText = Files.readString(descriptor)

        withClue("published $descriptorKind ($descriptor) does not declare kettle-consumer-support") {
            descriptorText shouldContain "kettle-consumer-support"
        }
        val consumerLines = descriptorText
            .lines()
            .withIndex()
            .filter { (val value) -> kettleConsumerNotSupport.containsMatchIn(value) }
        withClue(
            "published $descriptorKind ($descriptor) references kettle-consumer (not -support) on line(s):\n" +
                consumerLines.joinToString("\n") { (index, value) -> "  ${index + 1}: ${value.trim()}" },
        ) {
            consumerLines shouldHaveSize 0
        }
        for (token in descriptorDenylist) {
            val hits = descriptorText.lines().withIndex().filter { (val value) -> token in value }
            withClue(
                "published $descriptorKind ($descriptor) contains forbidden token '$token' on line(s):\n" +
                    hits.joinToString("\n") { (index, value) -> "  ${index + 1}: ${value.trim()}" },
            ) {
                hits shouldHaveSize 0
            }
        }

        // 5. the plugin's OWN Compile / dependencyClasspath, measured
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val exportResult = ExternalLauncher
            .runSbt(
                projectDir = SbtPluginFixture.pluginDir(),
                isolation = isolation,
                commands = ["export Compile / dependencyClasspath"],
                timeoutMinutes = 20,
            ).requireSuccess("sbt export Compile / dependencyClasspath of the real kettle-sbt-plugin module")
        val cp = extractClasspathLine(exportResult.output)

        val leakFindings = StringBuilder()
        for (denied in TOOL_LEAK_DENYLIST) {
            val hits = if (denied == "kettle-consumer") {
                cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
            } else {
                cp.filter { denied in it }
            }
            if (hits.isNotEmpty()) leakFindings.appendLine("$denied -> $hits")
        }
        val supportOnCp = cp.any { "kettle-consumer-support" in it }

        val confirmed = leakFindings.isEmpty() && supportOnCp && consumerLines.isEmpty()
        val verdict = if (confirmed) {
            "27-RESEARCH Open Question 1 (plugin's own classpath safe by construction): CONFIRMED"
        } else {
            "27-RESEARCH Open Question 1 (plugin's own classpath safe by construction): REFUTED"
        }

        ExternalLauncher.recordDeliveryEvidence(
            "27-01-plugin-own-classpath.txt",
            buildString {
                appendLine("sbt version: ${SbtPluginFixture.SBT_1X}")
                appendLine("published coordinate: ${SbtPluginFixture.publishedCoordinate}")
                appendLine("published jar(s): ${jars.joinToString(", ") { it.name }}")
                appendLine("descriptor kind: $descriptorKind")
                appendLine("descriptor path: $descriptor")
                appendLine()
                appendLine("--- published descriptor ($descriptorKind) ---")
                appendLine(descriptorText.trimEnd())
                appendLine()
                appendLine("--- kettle-sbt-plugin's own Compile / dependencyClasspath (${cp.size} entries) ---")
                cp.forEach { appendLine(it) }
                appendLine()
                appendLine("kettle-consumer-support present on the plugin's own classpath: $supportOnCp")
                appendLine("TOOL_LEAK_DENYLIST hits on the plugin's own classpath:")
                appendLine(if (leakFindings.isEmpty()) "(none)" else leakFindings.toString().trimEnd())
                appendLine("kettle-consumer (not -support) references in the descriptor: ${consumerLines.size}")
                appendLine()
                appendLine(verdict)
            },
        )

        // Assertions AFTER the evidence write, so a REFUTED measurement is still recorded verbatim.
        withClue(
            "TOOL_LEAK_DENYLIST entries leaked onto kettle-sbt-plugin's own Compile / dependencyClasspath; full classpath:\n${
                cp.joinToString("\n")
            }",
        ) {
            leakFindings.toString().shouldBeEmpty()
        }
        withClue(
            "kettle-consumer-support is NOT on kettle-sbt-plugin's own Compile / dependencyClasspath -- 0 denylist hits would be vacuous:\n${
                cp.joinToString("\n")
            }",
        ) {
            supportOnCp.shouldBeTrue()
        }
    }

    /** Kettle-*plugin*-specific tokens barred from a consumer's own build.sbt (the fixture coordinate
     *  `kettle-dataenum-fixture` is a plain Kotlin library, not a Kettle setting -- excluded deliberately). */
    private val kettlePluginSettingTokens = [
        "kettletool",
        "kettlecache",
        "kettleplugin",
        "kettle-tool",
        "kettle-consumer",
        "kettle-sbt-plugin",
        "addsbtplugin",
    ]

    @Test
    fun `a bare addSbtPlugin consumer resolves the hidden kettle-tool config with no Kettle setting in its own build sbt`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val repo = SbtPluginFixture.publishOnce()

        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo"))
        publishFixture(fixtureRepo)

        val projectDir = Files.createDirectories(temp.resolve("consumer"))
        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))

        val buildSbtBody = """
            ThisBuild / scalaVersion := "$scalaVersion"
            name := "sbt-plugin-resolver-probe"
            resolvers += "fixture-repo" at "${fixtureRepo.toUri()}"
            libraryDependencies += "com.example" % "kettle-dataenum-fixture" % "1.0"
            libraryDependencies += "org.jetbrains.kotlin" % "kotlin-stdlib" % "$kotlinVersion"
        """.trimIndent()

        SbtPluginFixture.writeConsumer(
            projectDir = projectDir,
            pluginRepo = repo,
            scalaVersion = scalaVersion,
            buildSbtBody = buildSbtBody,
        )

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val cacheDir = temp.resolve("kettle-cache")
        val showResult = ExternalLauncher.runSbt(
            projectDir = projectDir,
            isolation = isolation,
            commands = ["show kettleToolRepo", "show kettleToolClasspath"],
            timeoutMinutes = 20,
            extraEnv = mapOf("KETTLE_CACHE_DIR" to cacheDir.toString()),
        )

        val buildSbtOnDisk = Files.readString(projectDir.resolve("build.sbt"))
        val pluginsSbtOnDisk = Files.readString(projectDir.resolve("project/plugins.sbt"))

        // The URL KettlePlugin.projectSettings' `resolvers ++=` actually injected, read straight out of
        // `show kettleToolRepo` (an sbt `[info] file:/...` line) rather than reconstructed.
        val injectedResolver = showResult.output
            .lines()
            .map { it.substringAfter("[info]").trim() }
            .firstOrNull { it.startsWith("file:") || it.startsWith("http") }
            ?: "(not printed -- see full output below)"
        val overrideInEffect =
            (System.getenv("KETTLE_TOOL_REPO") ?: System.getProperty("kettle.tool.repo"))?.let { "yes ($it)" } ?: "no"

        val resolved = showResult.succeeded
        val toolCpOutput = showResult.output
        val hasAsm = "asm" in toolCpOutput
        val hasKotlinMetadata = "kotlin-metadata" in toolCpOutput

        val pitfallA = if (resolved && hasAsm && hasKotlinMetadata) {
            "27-RESEARCH Pitfall A (bare addSbtPlugin resolves the tool config): CLOSED"
        } else {
            "27-RESEARCH Pitfall A (bare addSbtPlugin resolves the tool config): OPEN"
        }

        ExternalLauncher.recordDeliveryEvidence(
            "27-01-resolver-injection.txt",
            buildString {
                appendLine("sbt version: ${SbtPluginFixture.SBT_1X}")
                appendLine(
                    "plugin coordinate added: ${SbtPluginFixture.ORG} % ${SbtPluginFixture.NAME} % ${SbtPluginFixture.VERSION} (cross-resolved as ${SbtPluginFixture.NAME}${SbtPluginFixture.CROSS_SUFFIX})",
                )
                appendLine("injected tool resolver URL (KettlePlugin.projectSettings resolvers ++=): $injectedResolver")
                appendLine("KETTLE_TOOL_REPO / kettle.tool.repo override in effect: $overrideInEffect")
                appendLine("KETTLE_CACHE_DIR (per-run, env only -- not a build setting): $cacheDir")
                appendLine("`show kettleToolClasspath` succeeded: $resolved")
                appendLine("output lists asm: $hasAsm ; output lists kotlin-metadata: $hasKotlinMetadata")
                appendLine()
                appendLine("--- consumer build.sbt (verbatim, off disk) ---")
                appendLine(buildSbtOnDisk.trimEnd())
                appendLine()
                appendLine("--- consumer project/plugins.sbt (verbatim, off disk) ---")
                appendLine(pluginsSbtOnDisk.trimEnd())
                appendLine()
                appendLine("--- `sbt show kettleToolClasspath` output ---")
                appendLine(toolCpOutput.trimEnd())
                appendLine()
                appendLine(pitfallA)
            },
        )

        // Assertions AFTER the evidence write.
        showResult.requireSuccess("sbt show kettleToolClasspath from a bare addSbtPlugin consumer")
        withClue("`show kettleToolClasspath` did not list asm -- the hidden scope did not resolve:\n$toolCpOutput") {
            hasAsm.shouldBeTrue()
        }
        withClue(
            "`show kettleToolClasspath` did not list kotlin-metadata -- the hidden scope did not resolve:\n$toolCpOutput",
        ) {
            hasKotlinMetadata.shouldBeTrue()
        }

        // The consumer's own build.sbt has NO Kettle-plugin-specific setting. The only
        // case-insensitive "kettle" line is the plain-Kotlin fixture coordinate kettle-dataenum-fixture.
        val kettleLines = buildSbtOnDisk.lines().withIndex().filter { (_, l) -> "kettle" in l.lowercase() }
        withClue(
            "consumer build.sbt has a 'kettle' line other than the plain-Kotlin fixture coordinate:\n$buildSbtOnDisk",
        ) {
            kettleLines.map { (_, l) -> l.trim() } shouldBe
                listOf("""libraryDependencies += "com.example" % "kettle-dataenum-fixture" % "1.0"""")
        }
        for (token in kettlePluginSettingTokens) {
            withClue("consumer build.sbt contains a Kettle-plugin-specific token '$token' -- SBT-01 bar violated") {
                buildSbtOnDisk.lowercase() shouldNotContain token
            }
        }

        val addSbtPluginLines = pluginsSbtOnDisk.lines().filter { Regex("^addSbtPlugin\\(").containsMatchIn(it) }
        val resolverLines = pluginsSbtOnDisk.lines().filter { Regex("^resolvers \\+=").containsMatchIn(it) }
        withClue("project/plugins.sbt must have exactly one addSbtPlugin( line:\n$pluginsSbtOnDisk") {
            addSbtPluginLines shouldHaveSize 1
        }
        withClue("project/plugins.sbt must have exactly one 'resolvers +=' line:\n$pluginsSbtOnDisk") {
            resolverLines shouldHaveSize 1
        }
    }
}
