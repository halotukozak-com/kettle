package dev.kettle.gradle.spike

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name

/**
 * Phase 27 / SBT-03, 27-RESEARCH Open Question 1 + Pitfall A -- the PRODUCTION-code analogue of
 * 26-SPIKE-VERDICT.md §1's FC-1.1/FC-1.2, now measured against a genuinely `sbt publish`'d-then-
 * `addSbtPlugin`'d artifact (every Phase 26 probe only ever wrote settings inline into a scratch
 * `build.sbt`). Both tests record verbatim CONFIRMED/REFUTED (resp. CLOSED/OPEN) evidence lines.
 */
class SbtPluginPurityTest {
    /** `kettle-consumer` but NOT `kettle-consumer-support` -- the support jar legitimately IS present. */
    private val kettleConsumerNotSupport = Regex("kettle-consumer(?!-support)")

    /** Descriptor tokens that must NEVER appear in the published plugin's own POM/ivy. */
    private val descriptorDenylist =
        listOf(
            "org.ow2.asm", "asm-", "kotlin-metadata", "kettle-metadata-frontend",
            "kettle-tasty-emitter", "kettle-mapper", "kettle-model", "tasty-core",
        )

    @Test
    fun `the published kettle-sbt-plugin carries kettle-consumer-support but never kettle-consumer or its tool transitives`(
        @TempDir temp: Path,
    ) {
        ExternalLauncher.assumeLauncherPresent(ExternalLauncher.SBT_LAUNCHER_PROPERTY)

        val repo = SbtPluginFixture.publishOnce()

        // 3. the published plugin jar exists at the cross-versioned coordinate
        val artifactDir = repo.resolve("dev/kettle/${SbtPluginFixture.NAME}${SbtPluginFixture.CROSS_SUFFIX}/${SbtPluginFixture.VERSION}")
        val jars =
            if (Files.isDirectory(artifactDir)) {
                Files.list(artifactDir).use { s -> s.filter { it.name.endsWith(".jar") }.toList() }
            } else {
                emptyList()
            }
        assertTrue(
            jars.isNotEmpty(),
            "no *.jar at the cross-versioned coordinate ${SbtPluginFixture.publishedCoordinate} " +
                "(expected under $artifactDir)\n--- recursive listing of ${repo.resolve("dev/kettle")} ---\n" +
                SbtPluginFixture.devKettleListing(repo),
        )

        // 4. the published descriptor: kettle-consumer-support yes, kettle-consumer / tool transitives no
        val descriptor = SbtPluginFixture.publishedPomOrIvy(repo)
        val descriptorKind = if (descriptor.name.endsWith(".pom")) "Maven-POM" else "Ivy-XML"
        val descriptorText = Files.readString(descriptor)

        assertTrue(
            descriptorText.contains("kettle-consumer-support"),
            "published $descriptorKind ($descriptor) does not declare kettle-consumer-support:\n$descriptorText",
        )
        val consumerLines =
            descriptorText.lines().withIndex()
                .filter { (_, l) -> kettleConsumerNotSupport.containsMatchIn(l) }
        assertEquals(
            0,
            consumerLines.size,
            "published $descriptorKind ($descriptor) references kettle-consumer (not -support) on line(s):\n" +
                consumerLines.joinToString("\n") { (i, l) -> "  ${i + 1}: ${l.trim()}" },
        )
        for (token in descriptorDenylist) {
            val hits =
                descriptorText.lines().withIndex().filter { (_, l) -> l.contains(token) }
            assertEquals(
                0,
                hits.size,
                "published $descriptorKind ($descriptor) contains forbidden token '$token' on line(s):\n" +
                    hits.joinToString("\n") { (i, l) -> "  ${i + 1}: ${l.trim()}" },
            )
        }

        // 5. the plugin's OWN Compile / dependencyClasspath -- 27-RESEARCH Open Question 1, measured
        val isolation = ExternalLauncher.isolationRoot(temp.resolve("isolation"))
        val exportResult =
            ExternalLauncher.runSbt(
                projectDir = SbtPluginFixture.pluginDir(),
                isolation = isolation,
                commands = listOf("export Compile / dependencyClasspath"),
                timeoutMinutes = 20,
            ).requireSuccess("sbt export Compile / dependencyClasspath of the real kettle-sbt-plugin module")
        val cp = extractClasspathLine(exportResult.output)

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
        val supportOnCp = cp.any { it.contains("kettle-consumer-support") }

        val confirmed = leakFindings.isEmpty() && supportOnCp && consumerLines.isEmpty()
        val verdict =
            if (confirmed) {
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
        assertTrue(
            leakFindings.isEmpty(),
            "TOOL_LEAK_DENYLIST entries leaked onto kettle-sbt-plugin's own Compile / dependencyClasspath:\n$leakFindings\nfull classpath:\n${cp.joinToString("\n")}",
        )
        assertTrue(
            supportOnCp,
            "kettle-consumer-support is NOT on kettle-sbt-plugin's own Compile / dependencyClasspath -- 0 denylist hits would be vacuous:\n${cp.joinToString("\n")}",
        )
    }
}
