package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assumptions
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * Phase 28 / MILL-01, 28-RESEARCH Open Questions 2 and 3 -- the PRODUCTION-code analogue of
 * `SbtPluginPurityTest`, now measured against a genuinely Mill-`publish`'d-then-header-imported artifact.
 * Both tests record verbatim CONFIRMED/REFUTED (resp. CLOSED/OPEN) evidence lines.
 */
class MillPluginPurityTest {
    /** `kettle-consumer` but NOT `kettle-consumer-support` -- the support jar legitimately IS present. */
    private val kettleConsumerNotSupport = Regex("kettle-consumer(?!-support)")

    /** Descriptor/classpath tokens that must NEVER appear on the published plugin's own POM/classpath. */
    private val descriptorDenylist =
        listOf(
            "org.ow2.asm",
            "asm-",
            "kotlin-metadata",
            "kettle-metadata-frontend",
            "kettle-tasty-emitter",
            "kettle-mapper",
            "kettle-model",
            "tasty-core",
        )

    @Test
    fun `the published kettle-mill-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives`(
        @TempDir temp: Path,
    ) {
        val launcher =
            runCatching { MillPluginFixture.millLauncher() }
                .getOrElse { e ->
                    Assumptions.assumeTrue(false, "mill-dist 1.0.6 bootstrap is offline-blocked: ${e.message}")
                    error("unreachable")
                }

        val publish = MillPluginFixture.publishOnce()

        // 3. the published jar exists at the measured coordinate.
        val artifactDir = publish.repo.resolve("dev/kettle/${publish.artifactName}/${MillPluginFixture.VERSION}")
        val jars =
            if (Files.isDirectory(artifactDir)) {
                Files.list(artifactDir).use { s -> s.filter { it.name.endsWith(".jar") }.toList() }
            } else {
                emptyList()
            }
        assertTrue(
            jars.isNotEmpty(),
            "no *.jar at the measured coordinate ${publish.coordinate} (expected under $artifactDir)\n" +
                "--- recursive listing of ${publish.repo.resolve("dev/kettle")} ---\n" +
                devKettleListing(publish.repo),
        )

        // 4. the published POM: kettle-consumer-support yes, kettle-consumer / tool transitives no.
        val pom = artifactDir.resolve("${publish.artifactName}-${MillPluginFixture.VERSION}.pom")
        val pomText = Files.readString(pom)

        val supportPresent = pomText.contains("kettle-consumer-support")
        val consumerLines =
            pomText.lines().withIndex().filter { (_, l) -> kettleConsumerNotSupport.containsMatchIn(l) }
        val descriptorHits =
            descriptorDenylist.associateWith { token ->
                pomText.lines().withIndex().filter { (_, l) -> l.contains(token) }
            }.filterValues { it.isNotEmpty() }

        // 5. the plugin's OWN compileClasspath -- 28-RESEARCH Open Question 3, measured.
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val cpResult =
            ExternalLauncher.runMill(
                MillPluginFixture.pluginDir(),
                isolation,
                listOf("show", "compileClasspath"),
                extraFlags = listOf("--no-daemon"),
                timeoutMinutes = 25,
                launcher = launcher,
            ).requireSuccess("mill show compileClasspath of the real kettle-mill-plugin module")
        val cp = MillPluginFixture.showJsonEntries(cpResult.output)

        val leakFindings = StringBuilder()
        for (denied in TOOL_LEAK_DENYLIST) {
            val hits =
                if (denied == "kettle-consumer") {
                    cp.filter { kettleConsumerNotSupport.containsMatchIn(it) }
                } else {
                    cp.filter { it.contains(denied) }
                }
            if (hits.isNotEmpty()) leakFindings.appendLine("$denied -> $hits")
        }
        val tastyCoreHits = cp.filter { it.contains("tasty-core") }
        if (tastyCoreHits.isNotEmpty()) leakFindings.appendLine("tasty-core -> $tastyCoreHits")
        val supportOnCp = cp.any { it.contains("kettle-consumer-support") }
        val millLibsOnCp = cp.any { it.contains("mill-libs") || it.contains("mill-") }

        val confirmed =
            leakFindings.isEmpty() && descriptorHits.isEmpty() && consumerLines.isEmpty() &&
                supportPresent && supportOnCp && millLibsOnCp
        val verdict =
            if (confirmed) {
                "28-RESEARCH Open Question 3 (plugin's own classpath safe by construction): CONFIRMED"
            } else {
                "28-RESEARCH Open Question 3 (plugin's own classpath safe by construction): REFUTED"
            }

        ExternalLauncher.recordMillEvidence(
            "28-01-plugin-own-classpath.txt",
            buildString {
                appendLine("Mill version: ${MillPluginFixture.MILL_VERSION}")
                appendLine("launcher used: $launcher")
                appendLine("measured artifactName: ${publish.artifactName}")
                appendLine("measured coordinate: ${publish.coordinate}")
                appendLine("publish rung: ${publish.rung}")
                appendLine()
                appendLine("--- published POM ---")
                appendLine(pomText.trimEnd())
                appendLine()
                appendLine("--- kettle-mill-plugin's own compileClasspath (${cp.size} entries) ---")
                cp.forEach { appendLine(it) }
                appendLine()
                appendLine("kettle-consumer-support present in POM: $supportPresent")
                appendLine("kettle-consumer-support present on compileClasspath: $supportOnCp")
                appendLine("mill-libs present on compileClasspath (non-vacuity): $millLibsOnCp")
                appendLine(
                    "descriptor denylist hits: ${if (descriptorHits.isEmpty()) "(none)" else descriptorHits.keys}",
                )
                appendLine("kettle-consumer (not -support) references in POM: ${consumerLines.size}")
                appendLine("TOOL_LEAK_DENYLIST + tasty-core hits on compileClasspath:")
                appendLine(if (leakFindings.isEmpty()) "(none)" else leakFindings.toString().trimEnd())
                appendLine()
                appendLine(verdict)
            },
        )

        // Assertions AFTER the evidence write, so a REFUTED measurement is still recorded verbatim.
        assertTrue(supportPresent, "published POM ($pom) does not declare kettle-consumer-support:\n$pomText")
        assertEquals(
            0,
            consumerLines.size,
            "published POM ($pom) references kettle-consumer (not -support) on line(s):\n" +
                consumerLines.joinToString("\n") { (i, l) -> "  ${i + 1}: ${l.trim()}" },
        )
        for ((token, hits) in descriptorHits) {
            assertTrue(
                hits.isEmpty(),
                "published POM ($pom) contains forbidden token '$token' on line(s):\n" +
                    hits.joinToString("\n") { (i, l) -> "  ${i + 1}: ${l.trim()}" },
            )
        }
        assertTrue(
            leakFindings.isEmpty(),
            "TOOL_LEAK_DENYLIST/tasty-core entries leaked onto kettle-mill-plugin's own compileClasspath:\n$leakFindings\nfull classpath:\n${cp.joinToString(
                "\n",
            )}",
        )
        assertTrue(
            supportOnCp,
            "kettle-consumer-support is NOT on kettle-mill-plugin's own compileClasspath -- 0 denylist hits would be vacuous:\n${cp.joinToString(
                "\n",
            )}",
        )
        assertTrue(
            millLibsOnCp,
            "no mill-libs entry on kettle-mill-plugin's own compileClasspath -- the classpath may be empty/vacuous:\n${cp.joinToString(
                "\n",
            )}",
        )

        ExternalLauncher.recordMillEvidence(
            "28-01-publish-path.txt",
            buildString {
                appendLine("winning rung: ${publish.rung}")
                appendLine("measured artifactName: ${publish.artifactName}")
                appendLine("measured coordinate: ${publish.coordinate}")
                appendLine("repo root: ${publish.repo}")
                appendLine()
                appendLine("--- recursive listing of ${publish.repo.resolve("dev/kettle")} ---")
                appendLine(devKettleListing(publish.repo))
                appendLine()
                appendLine("--- every attempted rung's command and full output ---")
                appendLine(publish.log.trimEnd())
                appendLine()
                appendLine("28-RESEARCH Open Question 2 (publish path for kettle-mill-plugin): ${publish.rung}")
            },
        )
    }

    /** Kettle-*plugin*-specific tokens MILL-01 bars from a consumer's own build.mill beyond the mixin itself. */
    private val kettlePluginSettingTokens =
        listOf("kettletoolrepo", "kettlecacheroot", "kettle-tool-repo", "kettle-consumer\"", "kettle-mill-plugin\"")

    @Test
    fun `a bare KettleModule consumer resolves the isolated kettle tool classpath with no other Kettle setting in its build mill`(
        @TempDir temp: Path,
    ) {
        val launcher =
            runCatching { MillPluginFixture.millLauncher() }
                .getOrElse { e ->
                    Assumptions.assumeTrue(false, "mill-dist 1.0.6 bootstrap is offline-blocked: ${e.message}")
                    error("unreachable")
                }

        val publish = MillPluginFixture.publishOnce()

        val fixtureRepo = Files.createDirectories(temp.resolve("fixture-repo"))
        publishFixture(fixtureRepo)

        val projectDir = Files.createDirectories(temp.resolve("consumer"))
        val scalaVersion = requireNotNull(System.getProperty("kettle.scalaOracle.version"))
        val kotlinVersion = requireNotNull(System.getProperty("kettle.kotlinVersion"))

        // Deliberately NO Kettle-specific SETTING here beyond the mixin -- that is the point of the test.
        // The `//| repositories` header line (written by MillPluginFixture.writeConsumer) exists ONLY
        // because the plugin is published to a local file:// repo for testing -- the direct analogue of
        // SbtPluginFixture's `resolvers +=` line in project/plugins.sbt -- and would be unnecessary against
        // a real public repository.
        val moduleBody =
            """
            object probe extends ScalaModule, KettleModule {
              def scalaVersion = "$scalaVersion"
              override def repositories = super.repositories() ++ Seq("${fixtureRepo.toUri()}")
              def mvnDeps = Seq(
                mvn"com.example:kettle-dataenum-fixture:1.0",
                mvn"org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion",
              )
            }
            """.trimIndent()

        MillPluginFixture.writeConsumer(
            projectDir = projectDir,
            pluginRepo = publish.repo,
            publishedCoordinate = publish.coordinate,
            scalaVersion = scalaVersion,
            moduleBody = moduleBody,
        )

        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val cacheDir = temp.resolve("kettle-cache")
        val showResult =
            ExternalLauncher.runMill(
                projectDir,
                isolation,
                listOf("show", "probe.kettleToolClasspath"),
                extraFlags = listOf("--no-daemon"),
                timeoutMinutes = 25,
                launcher = launcher,
                extraEnv = mapOf("KETTLE_CACHE_DIR" to cacheDir.toString()),
            )

        val buildMillOnDisk = Files.readString(projectDir.resolve("build.mill"))
        val overrideInEffect =
            (System.getenv("KETTLE_TOOL_REPO") ?: System.getProperty("kettle.tool.repo"))?.let { "yes ($it)" } ?: "no"

        val toolCpOutput = showResult.output
        val hasAsm = toolCpOutput.contains("asm")
        val hasKotlinMetadata = toolCpOutput.contains("kotlin-metadata")
        val hasKettleConsumer = kettleConsumerNotSupport.containsMatchIn(toolCpOutput)

        val mill01 =
            if (showResult.succeeded && hasAsm && hasKotlinMetadata && hasKettleConsumer) {
                "MILL-01 bare header-import + mixin resolves the isolated tool classpath: CLOSED"
            } else {
                "MILL-01 bare header-import + mixin resolves the isolated tool classpath: OPEN"
            }

        ExternalLauncher.recordMillEvidence(
            "28-01-header-import.txt",
            buildString {
                appendLine("Mill version: ${MillPluginFixture.MILL_VERSION}")
                appendLine("injected tool-repo URL (published plugin repo): ${publish.repo.toUri()}")
                appendLine("KETTLE_TOOL_REPO / kettle.tool.repo override in effect: $overrideInEffect")
                appendLine("KETTLE_CACHE_DIR (per-run, env only -- not a build setting): $cacheDir")
                appendLine("`show probe.kettleToolClasspath` succeeded: ${showResult.succeeded}")
                appendLine(
                    "output lists asm: $hasAsm ; kotlin-metadata: $hasKotlinMetadata ; kettle-consumer: $hasKettleConsumer",
                )
                appendLine()
                appendLine("--- consumer build.mill (verbatim, off disk) ---")
                appendLine(buildMillOnDisk.trimEnd())
                appendLine()
                appendLine("--- mill show probe.kettleToolClasspath output ---")
                appendLine(toolCpOutput.trimEnd())
                appendLine()
                appendLine(mill01)
            },
        )

        // Assertions AFTER the evidence write.
        showResult.requireSuccess("mill show probe.kettleToolClasspath from a bare KettleModule consumer")
        assertTrue(
            hasAsm,
            "show probe.kettleToolClasspath did not list asm -- the isolated scope did not resolve:\n$toolCpOutput",
        )
        assertTrue(
            hasKotlinMetadata,
            "show probe.kettleToolClasspath did not list kotlin-metadata -- the isolated scope did not resolve:\n$toolCpOutput",
        )
        assertTrue(
            hasKettleConsumer,
            "show probe.kettleToolClasspath did not list kettle-consumer -- the isolated scope did not resolve:\n$toolCpOutput",
        )

        // MILL-01: the consumer's own build.mill carries EXACTLY the four expected Kettle tokens and no
        // others.
        val mvnDepsLines = buildMillOnDisk.lines().filter { Regex("^//\\| mvnDeps:").containsMatchIn(it) }
        val repositoriesLines = buildMillOnDisk.lines().filter { Regex("^//\\| repositories:").containsMatchIn(it) }
        val importLines = buildMillOnDisk.lines().filter { Regex("^import dev\\.kettle\\.mill\\.").containsMatchIn(it) }
        assertEquals(1, mvnDepsLines.size, "build.mill must have exactly one '//| mvnDeps:' line:\n$buildMillOnDisk")
        assertEquals(
            1,
            repositoriesLines.size,
            "build.mill must have exactly one '//| repositories:' line:\n$buildMillOnDisk",
        )
        assertEquals(
            1,
            importLines.size,
            "build.mill must have exactly one 'import dev.kettle.mill.' line:\n$buildMillOnDisk",
        )

        val expectedKettleLines = (mvnDepsLines + repositoriesLines + importLines).toSet()
        val kettleModuleTokenLines =
            buildMillOnDisk.lines().withIndex().filter { (_, l) ->
                l.contains("KettleModule") && l !in expectedKettleLines
            }
        assertEquals(
            1,
            kettleModuleTokenLines.size,
            "expected exactly ONE 'KettleModule' occurrence outside the four header/import lines (the mixin " +
                "itself), found ${kettleModuleTokenLines.size}:\n" +
                kettleModuleTokenLines.joinToString("\n") { (i, l) -> "  ${i + 1}: ${l.trim()}" } +
                "\nfull file:\n$buildMillOnDisk",
        )

        // The fixture coordinate `kettle-dataenum-fixture` is a plain Kotlin library, not a Kettle setting
        // -- excluded deliberately, the exact same carve-out `SbtToolClasspathIsolationProbeTest`'s sister
        // assertion makes for sbt's `addSbtPlugin` consumer.
        val fixtureCoordinateLine = """    mvn"com.example:kettle-dataenum-fixture:1.0",""".trim()
        val kettleLines =
            buildMillOnDisk.lines().withIndex().filter { (_, l) -> l.lowercase().contains("kettle") }
        val allowedLines = expectedKettleLines + kettleModuleTokenLines.map { it.value }
        val offenders =
            kettleLines.filter { (_, l) -> l !in allowedLines && l.trim() != fixtureCoordinateLine }
        assertEquals(
            0,
            offenders.size,
            "consumer build.mill has a case-insensitive 'kettle' line beyond the four expected header/" +
                "import/mixin lines and the plain-Kotlin fixture coordinate:\n" +
                offenders.joinToString("\n") { (i, l) -> "  ${i + 1}: ${l.trim()}" } +
                "\nfull file:\n$buildMillOnDisk",
        )
        for (token in kettlePluginSettingTokens) {
            assertTrue(
                !buildMillOnDisk.lowercase().contains(token.lowercase()),
                "consumer build.mill contains a Kettle-plugin-specific token '$token' -- MILL-01 bar violated:\n$buildMillOnDisk",
            )
        }
    }

    /** Recursive listing of `<repo>/dev/kettle/` for failure messages. */
    private fun devKettleListing(repo: Path): String {
        val devKettle = repo.resolve("dev/kettle")
        if (!Files.isDirectory(devKettle)) return "(no dev/kettle dir under $repo)"
        return Files.walk(devKettle).use { s -> s.map { it.toString() }.sorted().toList().joinToString("\n") }
    }
}
