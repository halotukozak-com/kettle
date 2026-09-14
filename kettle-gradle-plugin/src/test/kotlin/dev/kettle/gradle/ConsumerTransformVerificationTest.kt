package dev.kettle.gradle

import dev.kettle.gradle.support.KettleConsumerSampleProject
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.io.TempDir
import java.nio.file.Files
import java.nio.file.Path
import java.security.MessageDigest

/**
 * Turns 23-RESEARCH.md's Q5 measurement ("Dependency-verification interaction") into a permanent,
 * automated regression guard.
 *
 * The measured finding: Gradle's dependency verification checksums the artifacts **as downloaded from a
 * repository**; an artifact transform runs strictly AFTER that download+verify step, on a build-local,
 * non-repository-origin output file, which is never itself subject to a verification-metadata entry.
 *
 * This test writes a `gradle/verification-metadata.xml` into the [KettleConsumerSampleProject] build that
 * carries exactly ONE pinned checksum — the SHA-256 of the ORIGINAL, un-transformed
 * `kettle-dataenum-fixture-1.0.jar` — and trusts every other coordinate. It then runs a real nested
 * `compileScala` (which only succeeds if the Kettle transform produced the TASTY-carrying derived jar).
 *
 * The regression guard: the build must SUCCEED. The `com.example` group is deliberately NOT trusted, so
 * if a future Gradle version starts subjecting the transform's own output
 * (`kettle-dataenum-fixture-1.0-kettle-derived.jar`, still `com.example`) to verification, this build
 * would fail with "not in verification-metadata.xml" and this test turns red instead of the behavior
 * silently regressing.
 *
 * Runs on whichever single Scala 3 leg `-PscalaTestVersion` selects; never run two nested `GradleRunner`
 * builds concurrently.
 */
class ConsumerTransformVerificationTest {
    @Test
    fun `a consumer build with dependency verification enabled is unaffected by the transform-derived jar`(
        @TempDir projectDir: Path,
    ) {
        KettleConsumerSampleProject.write(projectDir)

        val originalFixtureJar = projectDir.resolve(
            "libs/${KettleConsumerSampleProject.FIXTURE_NAME}-${KettleConsumerSampleProject.FIXTURE_VERSION}.jar",
        )
        val sha256 =
            MessageDigest.getInstance("SHA-256")
                .digest(Files.readAllBytes(originalFixtureJar))
                .joinToString("") { "%02x".format(it) }

        // verify-metadata=true / verify-signatures=false, a single <trust> rule for every group EXCEPT
        // com.example (the fixture's group — and, crucially, the derived jar's group too), and exactly ONE
        // pinned checksum: the ORIGINAL fixture jar. No entry for anything *-kettle-derived* — its absence
        // is the point being proven.
        val verificationMetadata =
            """
            <?xml version="1.0" encoding="UTF-8"?>
            <verification-metadata xmlns="https://schema.gradle.org/dependency-verification" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance" xsi:schemaLocation="https://schema.gradle.org/dependency-verification https://schema.gradle.org/dependency-verification/dependency-verification-1.3.xsd">
               <configuration>
                  <verify-metadata>true</verify-metadata>
                  <verify-signatures>false</verify-signatures>
                  <trusted-artifacts>
                     <trust group="(?!com[.]example).*" regex="true" reason="pin only the original fixture jar; trust every other coordinate"/>
                  </trusted-artifacts>
               </configuration>
               <components>
                  <component group="${KettleConsumerSampleProject.FIXTURE_GROUP}" name="${KettleConsumerSampleProject.FIXTURE_NAME}" version="${KettleConsumerSampleProject.FIXTURE_VERSION}">
                     <artifact name="${KettleConsumerSampleProject.FIXTURE_NAME}-${KettleConsumerSampleProject.FIXTURE_VERSION}.jar">
                        <sha256 value="$sha256" origin="computed by ConsumerTransformVerificationTest over the original fixture jar bytes"/>
                     </artifact>
                  </component>
               </components>
            </verification-metadata>
            """.trimIndent() + "\n"

        val metadataFile = projectDir.resolve("gradle/verification-metadata.xml")
        Files.createDirectories(metadataFile.parent)
        Files.writeString(metadataFile, verificationMetadata)

        assertFalse(
            verificationMetadata.contains("kettle-derived"),
            "the generated verification-metadata.xml must carry NO entry for the transform-derived jar — " +
                "its absence is the invariant being proven",
        )

        val result =
            GradleRunner
                .create()
                .withProjectDir(projectDir.toFile())
                .withArguments("compileScala", "--stacktrace")
                .forwardOutput()
                .build()

        assertEquals(
            TaskOutcome.SUCCESS,
            result.task(":compileScala")?.outcome,
            "compileScala did not succeed with dependency verification enabled — a verification entry for " +
                "the Kettle-transformed artifact should NOT be required (23-RESEARCH.md Q5)\n" + result.output,
        )
    }
}
