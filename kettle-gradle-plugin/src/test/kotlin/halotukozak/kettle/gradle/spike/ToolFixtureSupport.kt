package halotukozak.kettle.gradle.spike

import halotukozak.kettle.gradle.support.KettleConsumerSampleProject
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/** `build/` -- the parent of `kettle.testRepo` (`build/kettle-test-repo`). */
internal fun kettleBuildDir(): Path = Path
    .of(
        withClue("kettle.testRepo is not set") {
            System.getProperty("kettle.testRepo").shouldNotBeNull()
        },
    ).parent

/**
 * Publishes the plain-kotlinc `com.example:arrow-glue-fixture:1.0` jar (the same one
 * [halotukozak.kettle.gradle.ArrowTransformAcceptanceTest] consumes on the Gradle side) into [repoRoot] as a
 * local Maven-format repo.
 */
internal fun publishArrowGlueFixture(repoRoot: Path): Path {
    val glueJar = Path.of(
        withClue("kettle.arrowGlueFixture.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts") {
            System.getProperty("kettle.arrowGlueFixture.jar").shouldNotBeNull()
        }.substringBefore(File.pathSeparatorChar),
    )
    return LocalMavenRepoFixture.publishJar(
        repoRoot = repoRoot,
        group = KettleConsumerSampleProject.FIXTURE_GROUP,
        artifact = KettleConsumerSampleProject.ARROW_GLUE_NAME,
        version = KettleConsumerSampleProject.ARROW_GLUE_VERSION,
        jar = glueJar,
    )
}

/** Recursive listing of `<repo>/com/halotukozak/` for failure messages. */
internal fun listDevKettle(repo: Path): String {
    val devKettle = repo.resolve("com/halotukozak")
    if (!Files.isDirectory(devKettle)) return "(no com/halotukozak dir under $repo)"
    return Files.walk(devKettle).use { s ->
        s
            .map { it.toString() }
            .sorted()
            .toList()
            .joinToString("\n")
    }
}

internal fun listCacheJars(cacheDir: Path): List<Path> {
    if (!Files.isDirectory(cacheDir)) return []
    return Files.list(cacheDir).use { it.toList() }.filter { it.fileName.toString().endsWith(".jar") }
}

internal fun deleteTree(dir: Path) {
    if (!Files.exists(dir)) return
    Files.walk(dir).use { stream -> stream.sorted(Comparator.reverseOrder()).forEach { Files.delete(it) } }
}

/** Walks [root] (typically the isolated `csr` COURSIER_CACHE dir) for a regular file whose name contains [needle]. */
internal fun findArtifactUnder(root: Path, needle: String): Path? {
    if (!Files.exists(root)) return null
    return Files.walk(root).use { stream ->
        stream.filter { Files.isRegularFile(it) && needle in it.fileName.toString() }.findFirst().orElse(null)
    }
}
