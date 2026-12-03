package halotukozak.kettle.gradle.spike

import io.kotest.assertions.withClue
import io.kotest.matchers.collections.shouldBeEmpty
import org.junit.jupiter.api.Disabled
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import java.nio.file.Files
import java.nio.file.Path
import kotlin.io.path.name
import kotlin.io.path.nameWithoutExtension

/**
 * The suites that shell out to a real sbt, Mill or scala-cli are tagged `external-launcher` instead of
 * disabled: a plain test run skips them and stays fast, while a run with `-PexternalLaunchers=true`
 * executes them and fails loudly when a launcher is missing. A `@Disabled` left behind would skip a suite
 * everywhere, and a stray tag would hide an ordinary test from pull requests, so both are guarded here.
 */
class ExternalLauncherTagGuardTest {
    private val launcherDependentClasses: List<String> =
        [
            "KettleDoctorCrossToolTest",
            "MillClasspathOverrideProbeTest",
            "SbtBspExportProbeTest",
            "SbtHostileNeighborProbeTest",
            "SbtMajorVersionSplitProbeTest",
            "SbtPlugin2xDoctorTest",
            "SbtPluginArrowSecondModuleValidationTest",
            "SbtPluginArrowValidationTest",
            "SbtPluginCacheNoOpTest",
            "SbtPluginHostileNeighborTest",
            "SbtPluginPurityTest",
            "SbtPluginSubstitutionTest",
            "SbtToolClasspathIsolationProbeTest",
            "SbtZincRecompileSetProbeTest",
            "ScalaCliDerivedJarProbeTest",
            "ScalaCliExportMillTest",
            "ScalaCliExportSbtTest",
            "ShadowMavenRepoProbeTest",
            "SpikeHarnessSmokeTest",
        ]

    private val spikeTestClasses: List<Class<*>> by lazy {
        val packageName = ExternalLauncherTagGuardTest::class.java.packageName
        val classesRoot = Path.of(
            ExternalLauncherTagGuardTest::class.java.protectionDomain.codeSource.location
                .toURI(),
        )
        val packageDir = classesRoot.resolve(packageName.replace('.', '/'))
        Files.list(packageDir).use { entries ->
            entries
                .filter { it.name.endsWith("Test.class") }
                .map { Class.forName("$packageName.${it.nameWithoutExtension}", false, javaClass.classLoader) }
                .toList()
        }
    }

    private fun Class<*>.hasExternalLauncherTag(): Boolean =
        getAnnotationsByType(Tag::class.java).any { it.value == EXTERNAL_LAUNCHER_TAG }

    @Test
    fun `no spike test class is disabled`() {
        val disabled = spikeTestClasses.filter { it.isAnnotationPresent(Disabled::class.java) }.map { it.simpleName }
        withClue("classes still carrying @Disabled: $disabled") { disabled.shouldBeEmpty() }
    }

    @Test
    fun `every launcher-dependent class carries the external-launcher tag`() {
        val byName = spikeTestClasses.associateBy { it.simpleName }
        val untagged = launcherDependentClasses.filter { byName[it]?.hasExternalLauncherTag() != true }
        withClue("classes missing @Tag(\"$EXTERNAL_LAUNCHER_TAG\"): $untagged") { untagged.shouldBeEmpty() }
    }

    @Test
    fun `no other spike class carries the external-launcher tag`() {
        val stray =
            spikeTestClasses
                .filter { it.simpleName !in launcherDependentClasses && it.hasExternalLauncherTag() }
                .map { it.simpleName }
        withClue("classes tagged without needing a launcher: $stray") { stray.shouldBeEmpty() }
    }

    private companion object {
        const val EXTERNAL_LAUNCHER_TAG = "external-launcher"
    }
}
