package dev.kettle.gradle.spike

import java.nio.file.Files
import java.nio.file.Path

/**
 * Phase 26 / TSPIKE-01 (Wave 0): templates the Mill scratch-project override idiom for BOTH the installed
 * 0.12 line and a bootstrapped 1.x line -- 26-04 owns making one of them actually run and recording the
 * exact working form; this plan only writes the templates and compiles the Kotlin.
 */
object MillScratchProject {
    /** 26-RESEARCH § "Pattern 4": the installed launcher is 0.12.5; the spike DECIDES and RECORDS which
     *  line Phase 28 targets. `.mill-version` pins whichever line a probe run chose.
     *  PLACEHOLDER, not a measured value -- 26-RESEARCH.md cites Mill 1.x's head as "1.1.x"/"1.1.8" but
     *  never "1.0.6"; 26-04 Task 3 MUST query Context7/WebSearch for the actual current 1.x release
     *  before bootstrapping and correct this constant (and its build.mill API) to match, recording
     *  the real version used in evidence -- never silently trust this literal. */
    const val MILL_1X_CANDIDATE: String = "1.0.6"
    const val MILL_0_12_INSTALLED: String = "0.12.5"

    /**
     * Writes `.mill-version` containing [millVersion], and either `build.mill` (1.x line, `millVersion`
     * does not start with `"0."`) or `build.sc` (0.12 line, `millVersion` starts with `"0."`).
     */
    fun writeRunClasspathOverride(
        projectDir: Path,
        millVersion: String,
        scalaVersion: String,
        repos: List<Path>,
    ): Path {
        write(projectDir.resolve(".mill-version"), "$millVersion\n")

        if (millVersion.startsWith("0.")) {
            write(projectDir.resolve("build.sc"), buildSc(scalaVersion, repos))
        } else {
            write(projectDir.resolve("build.mill"), buildMill(scalaVersion, repos))
        }

        return projectDir
    }

    /** 1.x `build.mill` -- Source: Context7 /websites/mill-build_mill running-jvm-code.html / module-config.html. */
    private fun buildMill(
        scalaVersion: String,
        repos: List<Path>,
    ): String {
        val repoLines = repos.joinToString(", ") { """coursier.maven.MavenRepository("${it.toUri()}")""" }
        return """
            package build
            import mill._
            import mill.scalalib._

            object probe extends ScalaModule {
              def scalaVersion = "$scalaVersion"
              def repositoriesTask = Task.Anon {
                super.repositoriesTask() ++ Seq($repoLines)
              }
              def mvnDeps = Seq(mvn"com.example:foo:1.0")

              // PITFALLS #7: the override MUST return PathRefs pointing into Task.dest, or Mill's cache silently
              // drops the derived file. This identity-copy stands in for the real classify -> ConsumerMain map.
              override def runClasspath: T[Seq[PathRef]] = Task {
                val dest = Task.dest
                super.runClasspath().map { pr =>
                  if (pr.path.last.startsWith("foo-1.0")) {
                    val copied = dest / pr.path.last
                    os.copy.over(pr.path, copied)
                    PathRef(copied)
                  } else pr
                }
              }
            }
            """.trimIndent() + "\n"
    }

    /** 0.12 `build.sc` -- the delta table in 26-RESEARCH § "Pattern 4": `ivyDeps`/`ivy"..."`/`Agg[PathRef]`/`T{}`/`T.dest`. */
    private fun buildSc(
        scalaVersion: String,
        repos: List<Path>,
    ): String {
        val repoLines = repos.joinToString(", ") { """coursier.maven.MavenRepository("${it.toUri()}")""" }
        return """
            import mill._
            import mill.scalalib._

            object probe extends ScalaModule {
              def scalaVersion = "$scalaVersion"
              def repositoriesTask = T.task {
                super.repositoriesTask() ++ Seq($repoLines)
              }
              def ivyDeps = Agg(ivy"com.example:foo:1.0")

              override def runClasspath: T[Agg[PathRef]] = T {
                val dest = T.dest
                super.runClasspath().map { pr =>
                  if (pr.path.last.startsWith("foo-1.0")) {
                    val copied = dest / pr.path.last
                    os.copy.over(pr.path, copied)
                    PathRef(copied)
                  } else pr
                }
              }
            }
            """.trimIndent() + "\n"
    }

    private fun write(
        file: Path,
        content: String,
    ) {
        Files.createDirectories(file.parent)
        Files.writeString(file, content)
    }
}
