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
            "org.ow2.asm", "asm-", "kotlin-metadata", "kettle-metadata-frontend",
            "kettle-tasty-emitter", "kettle-mapper", "kettle-model", "tasty-core",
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
                MillPluginFixture.pluginDir(), isolation, listOf("show", "compileClasspath"),
                extraFlags = listOf("--no-daemon"), timeoutMinutes = 25, launcher = launcher,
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
                appendLine("descriptor denylist hits: ${if (descriptorHits.isEmpty()) "(none)" else descriptorHits.keys}")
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
            "TOOL_LEAK_DENYLIST/tasty-core entries leaked onto kettle-mill-plugin's own compileClasspath:\n$leakFindings\nfull classpath:\n${cp.joinToString("\n")}",
        )
        assertTrue(
            supportOnCp,
            "kettle-consumer-support is NOT on kettle-mill-plugin's own compileClasspath -- 0 denylist hits would be vacuous:\n${cp.joinToString("\n")}",
        )
        assertTrue(
            millLibsOnCp,
            "no mill-libs entry on kettle-mill-plugin's own compileClasspath -- the classpath may be empty/vacuous:\n${cp.joinToString("\n")}",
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

    /** Recursive listing of `<repo>/dev/kettle/` for failure messages. */
    private fun devKettleListing(repo: Path): String {
        val devKettle = repo.resolve("dev/kettle")
        if (!Files.isDirectory(devKettle)) return "(no dev/kettle dir under $repo)"
        return Files.walk(devKettle).use { s -> s.map { it.toString() }.sorted().toList().joinToString("\n") }
    }
}
