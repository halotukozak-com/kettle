package dev.kettle.gradle

import dev.kettle.gradle.support.KettleConsumerSampleProject
import org.gradle.testkit.runner.GradleRunner
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path

/**
 * ROADMAP success criterion 4's "substitution, not prepend" clause, as a dedicated negative control
 * independent of [ConsumerTransformAcceptanceTest]'s positive path — the permanent regression guard for
 * `23-RESEARCH.md` Pitfall 2 (`runtimeClasspath` silently un-substituted).
 *
 * Mirrors [ScalaConsumerDependencyTest]'s `.tasty`-removed negative-control discipline: the derived-jar
 * substitution seen in the acceptance test must be caused by the plugin's attribute request, not an
 * unconditional/always-on mechanism. Single leg — a mechanism check, not a per-leg TASTY-compat check
 * (the same scope-reduction precedent as `SealedRefusalTest`).
 */
class ConsumerTransformSubstitutionControlTest {
    @Test
    fun `reverting the plugin's runtimeClasspath attribute request reverts resolution to the original jar`(
        @TempDir projectDir: Path,
    ) {
        // Writes a build script that re-requests dev.kettle.derived = false on runtimeClasspath AFTER the
        // plugin's own apply() has already requested true (last write on the same Configuration wins).
        KettleConsumerSampleProject.write(projectDir, overrideRuntimeClasspathAttribute = true)

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir.toFile())
                .withArguments("kettleResolveRuntimeClasspath", "--stacktrace")
                .forwardOutput()
                .build()

        val resolved = KettleConsumerSampleProject.resolvedRuntimeClasspathDir(projectDir)
        val files = Files.list(resolved).use { it.sorted().toList() }

        val fixtureFiles =
            files.filter { it.fileName.toString().startsWith(KettleConsumerSampleProject.FIXTURE_NAME) }
        assertEquals(
            1,
            fixtureFiles.size,
            "expected exactly one resolved artifact for the fixture dependency, found: $files\n" + result.output,
        )
        val fixtureJar = fixtureFiles.single().fileName.toString()
        assertFalse(
            fixtureJar.endsWith("-kettle-derived.jar"),
            "the fixture dependency still resolved to '$fixtureJar' after the runtimeClasspath attribute " +
                "was reverted to dev.kettle.derived = false — the derived-jar substitution is therefore " +
                "NOT attribute-driven (a prepend or an unconditional substitution), which falsifies " +
                "ROADMAP criterion 4's 'substitution, not prepend' clause. All resolved files: $files",
        )
        assertEquals(
            "${KettleConsumerSampleProject.FIXTURE_NAME}-${KettleConsumerSampleProject.FIXTURE_VERSION}.jar",
            fixtureJar,
            "reverting the attribute request must revert resolution to the ORIGINAL, un-derived jar",
        )
    }
}
