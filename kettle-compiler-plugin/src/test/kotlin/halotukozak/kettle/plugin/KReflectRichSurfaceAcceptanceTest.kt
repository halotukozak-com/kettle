package halotukozak.kettle.plugin

import io.kotest.assertions.withClue
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.string.shouldStartWith
import org.junit.jupiter.api.Test
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * The rich kotlin-reflect surface works only when the consumer supplies kotlin-reflect.jar; the lightweight
 * surface works either way. The consumer runs live in the `kreflectrich-*` fixture folders; what stays here
 * are the classpath preconditions that make the absent leg trustworthy.
 */
class KReflectRichSurfaceAcceptanceTest {
    @Test
    fun `the injected kotlin-reflect jar is a real kotlin-reflect file`() {
        val kotlinReflectJar = Path.of(
            withClue(
                "kettle.kotlinReflect.jar is not set -- the test task must inject the resolved kotlin-reflect jar",
            ) {
                System.getProperty("kettle.kotlinReflect.jar").shouldNotBeNull()
            },
        )
        withClue("expected a real kotlin-reflect jar at $kotlinReflectJar") {
            Files.isRegularFile(kotlinReflectJar).shouldBeTrue()
        }
        kotlinReflectJar.fileName.toString() shouldStartWith "kotlin-reflect-"
    }

    @Test
    fun `the scalaOracle classpath carries no kotlin-reflect jar of its own`() {
        val scalaOracleClasspath = System
            .getProperty("kettle.scalaOracle.classpath")
            .shouldNotBeNull()
            .split(File.pathSeparator)
        val offendingEntries = scalaOracleClasspath.filter {
            Path
                .of(it)
                .fileName
                .toString()
                .startsWith("kotlin-reflect")
        }
        withClue(
            "the scalaOracle classpath must carry no kotlin-reflect jar of its own, so the absent leg stays " +
                "trustworthy",
        ) {
            offendingEntries.shouldBeEmpty()
        }
    }
}
