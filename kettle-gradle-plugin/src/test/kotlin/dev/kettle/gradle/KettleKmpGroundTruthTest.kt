package dev.kettle.gradle

import dev.kettle.gradle.support.KettleKmpSampleProject
import dev.kettle.testkit.ScalaOracle
import dev.kettle.testkit.TastyInspector
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.TaskOutcome
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.io.File
import java.nio.file.Files
import java.nio.file.Path

/**
 * Real-Gradle differential ground truth for a `kotlin("multiplatform") { jvm() }` module: every `actual`
 * declaration must derive exactly as its plain `kotlin("jvm")` twin would, and the `expect`-only commonMain
 * file must leave no trace in the JVM output. Builds both projects ONCE per class — one Gradle build each,
 * not per test.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KettleKmpGroundTruthTest {
    private lateinit var kmpDir: Path
    private lateinit var controlDir: Path
    private lateinit var kmpResult: BuildResult
    private lateinit var controlResult: BuildResult

    private val kotlinStdlibJar: Path by lazy {
        val raw = requireNotNull(System.getProperty("kettle.kotlinStdlibProbe.jar")) {
            "kettle.kotlinStdlibProbe.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts"
        }
        Path.of(raw.split(File.pathSeparator).first { it.isNotBlank() })
    }

    @BeforeAll
    fun buildBothProjects() {
        kmpDir = Files.createTempDirectory("kettle-kmp")
        controlDir = Files.createTempDirectory("kettle-kmp-control")
        KettleKmpSampleProject.write(kmpDir)
        KettleKmpSampleProject.writePlainJvmControl(controlDir)
        kmpResult = runner(kmpDir).build()
        controlResult = runner(controlDir).build()
    }

    @AfterAll
    fun cleanup() {
        kmpDir.toFile().deleteRecursively()
        controlDir.toFile().deleteRecursively()
    }

    // Deliberately no plugin-classpath injection (isolates Kettle's classloader from the Kotlin Gradle
    // Plugin's own SPI types) and no output forwarding (would flood the JUnit XML system-out the evidence
    // file is extracted from).
    private fun runner(dir: Path): GradleRunner = GradleRunner
        .create()
        .withProjectDir(dir.toFile())
        .withArguments("build", "--stacktrace", "-Pkotlin.internal.compiler.arguments.log.level=warning")

    // The real logged line carries no task-path prefix of its own (just "w: Kotlin compiler args: ..."),
    // so the task is identified by its surrounding "> Task :taskPath" console section instead.
    private fun compilerArgs(result: BuildResult, taskPath: String): String? {
        val marker = "Kotlin compiler args: "
        val lines = result.output.lines()
        val sectionStart = lines.indexOfFirst { it.trim() == "> Task $taskPath" }
        if (sectionStart < 0) return null
        for (i in (sectionStart + 1) until lines.size) {
            val line = lines[i]
            if (line.trim().startsWith("> Task ")) break
            if (marker in line) return line.substringAfter(marker)
        }
        return null
    }

    private fun kmpClassesDir(): Path = kmpDir.resolve(KettleKmpSampleProject.KMP_JVM_CLASSES_DIR)

    private fun controlClassesDir(): Path = controlDir.resolve(KettleKmpSampleProject.PLAIN_CLASSES_DIR)

    private fun attributionTaskPath(result: BuildResult): String =
        result.tasks.map { it.path }.firstOrNull { "kettleAttachTasty" in it }
            ?: error("no kettleAttachTasty* task ran -- tasks: ${result.tasks.map { it.path }}\n${result.output}")

    @Test
    fun `a real multiplatform jvm compile runs with the kettle compiler plugin attached`() {
        assertEquals(TaskOutcome.SUCCESS, kmpResult.task(":compileKotlinJvm")?.outcome, kmpResult.output)
        val attribution = attributionTaskPath(kmpResult)
        assertEquals(TaskOutcome.SUCCESS, kmpResult.task(attribution)?.outcome, kmpResult.output)

        val args = compilerArgs(kmpResult, ":compileKotlinJvm")
        assertTrue(args != null && "kettle-compiler-plugin" in args, "compiler args: $args\n" + kmpResult.output)
        assertTrue(
            args != null && "src/commonMain/kotlin/com/example/Api.kt" in args,
            "compiler args did not include the commonMain source file: $args",
        )
    }

    @Test
    fun `the expect-only common file produces no jvm output while plain common code does`() {
        val produced = KettleKmpSampleProject.classesListing(kmpClassesDir())
        assertTrue(
            produced.none { it.startsWith("com/example/ApiKt") || it.startsWith("com/example/Api\$package") },
            "the expect-only Api.kt leaked into JVM output: $produced",
        )
        assertTrue("com/example/Common\$package.tasty" in produced, "produced: $produced")
        assertTrue("com/example/Greeter.tasty" in produced, "produced: $produced")
        assertTrue("com/example/Formatter.tasty" in produced, "produced: $produced")
        assertTrue("com/example/Registry.tasty" in produced, "produced: $produced")
        assertTrue("com/example/ApiJvm\$package.tasty" in produced, "produced: $produced")
        // MyAnno.class exists (kotlinc always emits it) but MyAnno.tasty never does: IrModuleExtractor.kt
        // deliberately refuses ClassKind.ANNOTATION_CLASS, pre-existing on BOTH sides -- not a KMP finding.
        assertTrue("com/example/MyAnno.class" in produced, "produced: $produced")
    }

    @Test
    fun `kmp and plain jvm builds derive the same tasty and class file sets`() {
        val kmpFiles = KettleKmpSampleProject.classesListing(kmpClassesDir()).filter { it.startsWith("com/example/") }
        val controlFiles = KettleKmpSampleProject
            .classesListing(
                controlClassesDir(),
            ).filter { it.startsWith("com/example/") }
        assertEquals(
            controlFiles.filter { it.endsWith(".tasty") },
            kmpFiles.filter { it.endsWith(".tasty") },
            "tasty file sets differ.\nkmp: $kmpFiles\ncontrol: $controlFiles",
        )
        assertEquals(
            controlFiles.filter { it.endsWith(".class") },
            kmpFiles.filter { it.endsWith(".class") },
            "class file sets differ.\nkmp: $kmpFiles\ncontrol: $controlFiles",
        )
    }

    @Test
    fun `every actual declaration derives the same tasty structure as its plain jvm twin`() {
        val kmpInspector = TastyInspector.open(listOf(kmpClassesDir(), kotlinStdlibJar) + ScalaOracle.classpathEntries)
        val controlInspector = TastyInspector.open(
            listOf(controlClassesDir(), kotlinStdlibJar) + ScalaOracle.classpathEntries,
        )

        for ((fqn, isModule) in STRUCTURAL_COMPARISONS) {
            val (equal, detail) = compareStructure(kmpInspector, controlInspector, fqn, isModule)
            assertTrue(equal, detail)
        }

        val apiJvmPackage = kmpInspector.moduleClass("com.example.ApiJvm\$package")
        val names = kmpInspector.declaredNames(apiJvmPackage)
        assertTrue(
            names.containsAll(["AliasTarget", "platformName", "CONSTANT"]),
            "ApiJvm\$package declared names were: $names",
        )
    }

    @Test
    fun `kmp and plain jvm builds report the same kettle diagnostics`() {
        assertEquals(kettleDiagnostics(controlResult), kettleDiagnostics(kmpResult))
    }

    @Test
    fun `record measurements`() {
        val kmpFiles = KettleKmpSampleProject.classesListing(kmpClassesDir()).filter { it.startsWith("com/example/") }
        val controlFiles = KettleKmpSampleProject
            .classesListing(
                controlClassesDir(),
            ).filter { it.startsWith("com/example/") }
        val kmpTasty = kmpFiles.filter { it.endsWith(".tasty") }.sorted()
        val controlTasty = controlFiles.filter { it.endsWith(".tasty") }.sorted()
        val kmpClassFiles = kmpFiles.filter { it.endsWith(".class") }.sorted()
        val controlClassFiles = controlFiles.filter { it.endsWith(".class") }.sorted()

        val attribution = attributionTaskPath(kmpResult)
        val args = compilerArgs(kmpResult, ":compileKotlinJvm").orEmpty()
        // kotlinc logs the symlink-resolved path (/private/var/... on macOS), not Files.createTempDirectory's
        // own /var/... return value -- redact the real path, not the pre-resolution one.
        val projectDirString = kmpDir.toRealPath().toString()
        val multiplatformFlags = args
            .split(" ")
            .filter {
                it.startsWith("-Xmulti-platform") || it.startsWith("-Xfragments") ||
                    it.startsWith("-Xfragment-refines") || it.startsWith("-Xfragment-sources") ||
                    it.startsWith("-Xcommon-sources")
            }.map { it.replace(projectDirString, "<projectDir>") }
        val allCompileTasks = kmpResult.tasks
            .map { it.path }
            .filter { path -> path.substringAfterLast(':').let { it.startsWith("compile") && "Kotlin" in it } }
            .sorted()

        val kmpInspector = TastyInspector.open(listOf(kmpClassesDir(), kotlinStdlibJar) + ScalaOracle.classpathEntries)
        val controlInspector = TastyInspector.open(
            listOf(controlClassesDir(), kotlinStdlibJar) + ScalaOracle.classpathEntries,
        )
        val structuralResults = STRUCTURAL_COMPARISONS.map { (fqn, isModule) ->
            compareStructure(kmpInspector, controlInspector, fqn, isModule).first
        }

        val commonTastyPaths = kmpTasty.toSet().intersect(controlTasty.toSet())
        var byteIdenticalCount = 0
        for (relative in commonTastyPaths) {
            val kmpBytes = Files.readAllBytes(kmpClassesDir().resolve(relative))
            val controlBytes = Files.readAllBytes(controlClassesDir().resolve(relative))
            if (kmpBytes.contentEquals(controlBytes)) byteIdenticalCount++
        }

        val expectOnlyArtifacts = kmpFiles.filter {
            it.startsWith("com/example/ApiKt") || it.startsWith("com/example/Api\$package")
        }

        // Leading blank line: this is the first stdout write in the class, otherwise it lands glued to
        // the JUnit XML's own "<system-out><![CDATA[" opening tag, breaking a line-anchored grep for it.
        println()
        // Not one of the 19 KMP- measurement keys -- the full raw line, kept for the evidence file's own
        // "real compiler arguments" section (redacted the same way as the filtered flags above).
        println("RAW-COMPILE-ARGS: ${args.replace(projectDirString, "<projectDir>")}")
        println("KMP-JVM-COMPILE-TASK: :compileKotlinJvm")
        println("KMP-JVM-COMPILE-OUTCOME: ${kmpResult.task(":compileKotlinJvm")?.outcome}")
        println("KMP-ATTRIBUTION-TASK: $attribution")
        println("KMP-ATTRIBUTION-OUTCOME: ${kmpResult.task(attribution)?.outcome}")
        println("KMP-JVM-CLASSES-DIR: ${KettleKmpSampleProject.KMP_JVM_CLASSES_DIR}")
        println("KMP-ALL-COMPILE-TASKS: ${allCompileTasks.joinToString(",")}")
        println("KMP-JVM-ARGS-HAS-KETTLE-PLUGIN: ${"kettle-compiler-plugin" in args}")
        println("KMP-JVM-ARGS-HAS-COMMONMAIN-SOURCE: ${"src/commonMain/kotlin/com/example/Api.kt" in args}")
        println(
            "KMP-JVM-ARGS-MULTIPLATFORM-FLAGS: " +
                if (multiplatformFlags.isEmpty()) "none" else multiplatformFlags.joinToString(" | "),
        )
        println("KMP-TASTY-FILES: ${kmpTasty.joinToString(",")}")
        println("KMP-CONTROL-TASTY-FILES-IDENTICAL: ${kmpTasty == controlTasty}")
        println("KMP-CONTROL-CLASS-FILES-IDENTICAL: ${kmpClassFiles == controlClassFiles}")
        println("KMP-TASTY-BYTE-IDENTICAL-COUNT: $byteIdenticalCount/${commonTastyPaths.size}")
        println("KMP-STRUCTURAL-DECLS-COMPARED: ${structuralResults.size}")
        println("KMP-STRUCTURAL-DECLS-EQUAL: ${structuralResults.count { it }}")
        println(
            "KMP-EXPECT-ONLY-ARTIFACTS: ${
                if (expectOnlyArtifacts.isEmpty()) {
                    "none"
                } else {
                    expectOnlyArtifacts
                        .joinToString(
                            ",",
                        )
                }
            }",
        )
        println("KMP-POSITIVE-CONTROL-COMMON-PACKAGE-TASTY: ${"com/example/Common\$package.tasty" in kmpFiles}")
        println("KMP-KETTLE-DIAGNOSTICS-KMP: ${kettleDiagnostics(kmpResult).size}")
        println("KMP-KETTLE-DIAGNOSTICS-CONTROL: ${kettleDiagnostics(controlResult).size}")
    }

    private fun kettleDiagnostics(result: BuildResult): List<String> = result.output.lines().filter {
        "Kettle:" in
            it &&
            "Kettle: attributed" !in it
    }

    private fun compareStructure(
        kmp: TastyInspector,
        control: TastyInspector,
        fqn: String,
        isModule: Boolean,
    ): Pair<Boolean, String> {
        val kmpCls = if (isModule) kmp.moduleClass(fqn) else kmp.topLevelClass(fqn)
        val controlCls = if (isModule) control.moduleClass(fqn) else control.topLevelClass(fqn)

        val kmpNames = kmp.declaredNames(kmpCls)
        val controlNames = control.declaredNames(controlCls)
        if (kmpNames != controlNames) {
            return false to "$fqn (module=$isModule) declared names differ: kmp=$kmpNames control=$controlNames"
        }
        val kmpParents = kmp.parentNames(kmpCls)
        val controlParents = control.parentNames(controlCls)
        if (kmpParents != controlParents) {
            return false to "$fqn (module=$isModule) parent names differ: kmp=$kmpParents control=$controlParents"
        }
        for (name in controlNames.distinct()) {
            val kmpSigned = kmp.signedNamesOf(kmpCls, name)
            val controlSigned = control.signedNamesOf(controlCls, name)
            if (kmpSigned != controlSigned) {
                return false to
                    "$fqn.$name (module=$isModule) signed names differ: kmp=$kmpSigned control=$controlSigned"
            }
        }
        return true to "$fqn (module=$isModule) structurally equal"
    }

    companion {
        val STRUCTURAL_COMPARISONS: List<Pair<String, Boolean>> = [
            "com.example.Greeter" to false,
            "com.example.Greeter" to true,
            "com.example.Formatter" to false,
            "com.example.MyAnno" to false,
            "com.example.Registry" to true,
            "com.example.ApiJvm\$package" to true,
            "com.example.Common\$package" to true,
        ]
    }
}
