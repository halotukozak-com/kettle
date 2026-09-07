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
     *  MEASURED (26-04 Task 3): `1.0.6` is a real Mill 1.x release (GitHub tag `1.0.6`, published
     *  2025-10-01; `com.lihaoyi:mill-dist:1.0.6` on Maven Central) and was bootstrapped and run for real
     *  by this spike -- the `mvnDeps`/`mvn"..."`/`Task{}`/`PathRef(Task.dest)` override idiom in
     *  [buildMill] compiled and ran unmodified against it. Homebrew's current stable is `1.1.8`; the
     *  1.x override API is stable across the line, so the exact patch is immaterial to Phase 28's scope. */
    const val MILL_1X_CANDIDATE: String = "1.0.6"
    const val MILL_0_12_INSTALLED: String = "0.12.5"

    /**
     * Writes `.mill-version` and either `build.mill` (1.x line, `millVersion` does not start with `"0."`)
     * or `build.sc` (0.12 line, `millVersion` starts with `"0."`). Any pre-existing `build.mill`/`build.sc`
     * from an earlier call on the same [projectDir] is deleted first (Mill 1.x otherwise warns "Multiple
     * root build files found ..." and picks the wrong one during a fall-back retry).
     *
     * FORCED CORRECTION (26-04 / Task 3, real Mill bootstrap error): the 1.x `.mill-version` is written
     * as `<millVersion>-jvm`, NOT bare `<millVersion>`. The Mill bootstrap script defaults to a GraalVM
     * *native-image* launcher whose macOS-amd64 build requires CPU features (AVX2/BMI/FMA/...) that
     * Rosetta 2 does not emulate -- this repo's Gradle test JVM is the x86_64 Homebrew JDK, so on an
     * Apple-Silicon machine the native launcher aborts with "The current machine does not support all of
     * the following CPU features that are required by the image: [CX8, CMOV, ... AVX2 ...]". The `-jvm`
     * suffix selects Mill's plain JVM distribution instead (same Mill, same API, runs on any JVM).
     */
    fun writeRunClasspathOverride(
        projectDir: Path,
        millVersion: String,
        scalaVersion: String,
        repos: List<Path>,
    ): Path {
        Files.deleteIfExists(projectDir.resolve("build.mill"))
        Files.deleteIfExists(projectDir.resolve("build.sc"))

        if (millVersion.startsWith("0.")) {
            write(projectDir.resolve(".mill-version"), "$millVersion\n")
            write(projectDir.resolve("build.sc"), buildSc(scalaVersion, repos))
        } else {
            write(projectDir.resolve(".mill-version"), "$millVersion-jvm\n")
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
