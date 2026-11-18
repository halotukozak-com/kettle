package halotukozak.kettle.gradle

import halotukozak.kettle.gradle.support.KettleKmpSampleProject
import halotukozak.kettle.gradle.support.KettleKmpSampleProject.NonJvmTarget
import halotukozak.kettle.gradle.support.KmpGroundTruthSupport
import halotukozak.kettle.gradle.support.KmpGroundTruthSupport.compileKotlinTaskPaths
import halotukozak.kettle.gradle.support.KmpGroundTruthSupport.compilerArgs
import halotukozak.kettle.gradle.support.KmpGroundTruthSupport.multiplatformFlags
import halotukozak.kettle.gradle.support.KmpGroundTruthSupport.registeredAttributionTasks
import halotukozak.kettle.gradle.support.ciMirrorArgs
import halotukozak.kettle.gradle.testing.shouldHaveSucceeded
import halotukozak.kettle.testkit.ScalaOracle
import halotukozak.kettle.testkit.TastyInspector
import io.kotest.assertions.withClue
import io.kotest.inspectors.forAll
import io.kotest.matchers.booleans.shouldBeTrue
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.collections.shouldNotBeEmpty
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.equals.shouldEqual
import io.kotest.matchers.string.shouldContain
import io.kotest.matchers.string.shouldNotContain
import org.gradle.testkit.runner.BuildResult
import org.gradle.testkit.runner.GradleRunner
import org.gradle.testkit.runner.UnexpectedBuildFailure
import org.junit.jupiter.api.AfterAll
import org.junit.jupiter.api.BeforeAll
import org.junit.jupiter.api.Tag
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.TestInstance
import java.nio.file.Files
import java.nio.file.Path

private const val LOG_ARG = "-Pkotlin.internal.compiler.arguments.log.level=warning"
private const val JVM_ATTRIBUTION_TASK = ":kettleAttachTastyjvmMain"

/**
 * Real-Gradle dual-target ground truth: a `kotlin("multiplatform") { jvm(); <nonJvmTarget>() }` module, built
 * through the unmodified `com.halotukozak.kettle` plugin, proves (or locates a misfire in) `isApplicable`'s
 * `platformType == jvm` gate against the one shape no prior spike exercised -- a second, non-JVM target
 * sharing the same `commonMain` -- and records the real commonMain compile topology rather than assuming it.
 *
 * `js()` is always measured (deterministic, Maven-resolved klibs); `linuxX64()` is measured only when a
 * Kotlin/Native toolchain for this host and Kotlin version is already present, or when explicitly opted into
 * via `-PkmpNativeProbe=true` (which lets the Kotlin Gradle Plugin download it). `-PkmpNativeProbe=false` excludes
 * the `kotlin-native` tagged tests; otherwise an absent toolchain fails them.
 */
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class KettleKmpGroundTruthDualTargetTest {
    private val kotlinVersion: String = withClue(
        "kettle.kotlinVersion is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
    ) {
        System.getProperty("kettle.kotlinVersion").shouldNotBeNull()
    }
    private val nativeProbeMode: String = System.getProperty("kettle.kmpNativeProbe") ?: "auto"

    private val kotlinStdlibJar: Path by lazy {
        val raw = withClue(
            "kettle.kotlinStdlibProbe.jar is not set -- see tasks.test in kettle-gradle-plugin/build.gradle.kts",
        ) {
            System.getProperty("kettle.kotlinStdlibProbe.jar").shouldNotBeNull()
        }
        Path.of(raw.split(java.io.File.pathSeparator).first { it.isNotBlank() })
    }

    private lateinit var singleDir: Path
    private lateinit var singleResult: BuildResult

    private var jsDir: Path? = null
    private var jsResult: BuildResult? = null
    private var jsInvocation: String? = null
    private var jsTasksAllOutput: String? = null

    private var linuxX64Dir: Path? = null
    private var linuxX64Result: BuildResult? = null
    private var linuxX64Invocation: String? = null
    private var linuxX64TasksAllOutput: String? = null

    @BeforeAll
    fun buildSingleTargetReference() {
        singleDir = Files.createTempDirectory("kettle-kmp-dual-single")
        KettleKmpSampleProject.write(singleDir)
        singleResult = runner(singleDir, "assemble", "--stacktrace", LOG_ARG).build()
    }

    @AfterAll
    fun cleanup() {
        singleDir.toFile().deleteRecursively()
        jsDir?.toFile()?.deleteRecursively()
        linuxX64Dir?.toFile()?.deleteRecursively()
    }

    private fun runner(dir: Path, vararg args: String): GradleRunner =
        GradleRunner.create().withProjectDir(dir.toFile()).withArguments(*ciMirrorArgs, *args)

    // -- Kotlin/Native toolchain gate (DECISION 1) --------------------------------------------------------

    private fun hostTriple(): String {
        val osName = System.getProperty("os.name").lowercase()
        val arch = System.getProperty("os.arch").lowercase()
        val archPart = when (arch) {
            "aarch64", "arm64" -> "aarch64"
            "amd64", "x86_64" -> "x86_64"
            else -> arch
        }
        val osPart = when {
            "mac" in osName -> "macos"
            "linux" in osName -> "linux"
            else -> osName
        }
        return "$osPart-$archPart"
    }

    private fun nativeToolchainDir(): Path {
        val base = System.getenv("KONAN_DATA_DIR")?.let(Path::of)
            ?: Path.of(System.getProperty("user.home"), ".konan")
        return base.resolve("kotlin-native-prebuilt-${hostTriple()}-$kotlinVersion")
    }

    private fun requireNativeToolchain() {
        if (nativeProbeMode == "true") return
        val dir = nativeToolchainDir()
        withClue("NO-KOTLIN-NATIVE-TOOLCHAIN: $dir absent; run with -PkmpNativeProbe=true to let KGP download it") {
            Files.isDirectory(dir).shouldBeTrue()
        }
    }

    // -- Lazy, build-once-per-variant fixtures -------------------------------------------------------------

    @IgnorableReturnValue
    private fun ensureJsBuilt(): BuildResult {
        jsResult?.let { return it }
        val dir = Files.createTempDirectory("kettle-kmp-dual-js")
        jsDir = dir
        KettleKmpSampleProject.write(dir, NonJvmTarget.JS)
        val primaryArgs = ["assemble", "--stacktrace", LOG_ARG]
        val result = try {
            runner(dir, *primaryArgs.toTypedArray()).build()
        } catch (failure: UnexpectedBuildFailure) {
            val output = failure.buildResult.output
            val looksLikeNodeDownload = "kotlinNpmInstall" in output || "yarn" in output || "NodeJs" in output
            if (!looksLikeNodeDownload) throw failure
            val fallbackArgs = [
                "compileKotlinJvm", "compileKotlinJs", "jvmJar",
                JVM_ATTRIBUTION_TASK.removePrefix(
                    ":",
                ),
                "--stacktrace", LOG_ARG,
            ]
            jsInvocation = fallbackArgs.joinToString(" ")
            return runner(dir, *fallbackArgs.toTypedArray()).build().also { jsResult = it }
        }
        jsInvocation = primaryArgs.joinToString(" ")
        jsResult = result
        return result
    }

    private fun ensureJsTasksAll(): String {
        jsTasksAllOutput?.let { return it }
        ensureJsBuilt()
        val dir = jsDir.shouldNotBeNull()
        val output = runner(dir, "tasks", "--all", LOG_ARG).build().output
        jsTasksAllOutput = output
        return output
    }

    @IgnorableReturnValue
    private fun ensureLinuxX64Built(): BuildResult {
        linuxX64Result?.let { return it }
        requireNativeToolchain()
        val dir = Files.createTempDirectory("kettle-kmp-dual-linuxx64")
        linuxX64Dir = dir
        KettleKmpSampleProject.write(dir, NonJvmTarget.LINUX_X64)
        val args = ["assemble", "--stacktrace", LOG_ARG]
        val result = runner(dir, *args.toTypedArray()).build()
        linuxX64Invocation = args.joinToString(" ")
        linuxX64Result = result
        return result
    }

    @IgnorableReturnValue
    private fun ensureLinuxX64TasksAll(): String {
        linuxX64TasksAllOutput?.let { return it }
        ensureLinuxX64Built()
        val dir = linuxX64Dir.shouldNotBeNull()
        val output = runner(dir, "tasks", "--all", LOG_ARG).build().output
        linuxX64TasksAllOutput = output
        return output
    }

    private fun nonJvmCompileTask(result: BuildResult, suffix: String): String =
        withClue({ "no compile task ending with $suffix found among: ${compileKotlinTaskPaths(result)}" }) {
            compileKotlinTaskPaths(result).firstOrNull { it.endsWith(suffix) }.shouldNotBeNull()
        }

    // == js() -- always run ==================================================================================
    @Test
    fun `kettle attaches only to the jvm compilation of a jvm plus js module`() {
        val result = ensureJsBuilt()
        result shouldHaveSucceeded ":compileKotlinJvm"
        val nonJvmTask = nonJvmCompileTask(result, "Js")
        result shouldHaveSucceeded nonJvmTask

        val tasksAll = ensureJsTasksAll()
        val registered = registeredAttributionTasks(tasksAll)
        // Both the jvmMain AND jvmTest compilations are platformType == jvm, so Kettle correctly attaches to
        // BOTH -- real measurement showed this is two tasks, not the one originally assumed. What matters is
        // that every registered attribution task is a JVM one, never the non-JVM target.
        registered.shouldNotBeEmpty()
        registered.filter { "jvm" !in it.lowercase() }.shouldBeEmpty()

        val jvmArgs = compilerArgs(result, ":compileKotlinJvm")
        jvmArgs.shouldNotBeNull() shouldContain "kettle-compiler-plugin"

        compileKotlinTaskPaths(result).filter { it != ":compileKotlinJvm" }.forAll { task ->
            val args = compilerArgs(result, task)
            if (args != null) {
                args shouldNotContain "kettle-compiler-plugin"
            }
        }
    }

    @Test
    fun `the js compilation still compiles and carries no kettle output`() {
        val result = ensureJsBuilt()
        val nonJvmTask = nonJvmCompileTask(result, "Js")
        result shouldHaveSucceeded nonJvmTask

        val dir = jsDir.shouldNotBeNull()
        val outsideCount = tastyOutsideJvmDir(dir)
        outsideCount shouldEqual 0
    }

    @Test
    fun `adding a js target does not change the tasty kettle derives for the jvm compilation`() {
        ensureJsBuilt()
        val dir = jsDir.shouldNotBeNull()
        assertJvmOutputMatchesSingleTarget(dir)
    }

    @Test
    fun `record js measurements`() {
        recordMeasurements(
            "JS",
            ensureJsBuilt().let { jsDir.shouldNotBeNull() },
            ensureJsBuilt(),
            jsInvocation.shouldNotBeNull(),
            ensureJsTasksAll(),
            "Js",
        )
    }

    // == linuxX64() -- toolchain-gated ========================================================================
    @Test
    @Tag("kotlin-native")
    fun `kettle attaches only to the jvm compilation of a jvm plus linuxX64 module`() {
        val result = ensureLinuxX64Built()
        result shouldHaveSucceeded ":compileKotlinJvm"
        val nonJvmTask = nonJvmCompileTask(result, "LinuxX64")
        result shouldHaveSucceeded nonJvmTask

        val tasksAll = ensureLinuxX64TasksAll()
        val registered = registeredAttributionTasks(tasksAll)
        registered.shouldNotBeEmpty()
        registered.filter { "jvm" !in it.lowercase() }.shouldBeEmpty()

        val jvmArgs = compilerArgs(result, ":compileKotlinJvm")
        jvmArgs.shouldNotBeNull() shouldContain "kettle-compiler-plugin"

        compileKotlinTaskPaths(result).filter { it != ":compileKotlinJvm" }.forAll { task ->
            val args = compilerArgs(result, task)
            if (args != null) {
                args shouldNotContain "kettle-compiler-plugin"
            }
        }
    }

    @Test
    @Tag("kotlin-native")
    fun `the linuxX64 compilation still compiles and carries no kettle output`() {
        val result = ensureLinuxX64Built()
        val nonJvmTask = nonJvmCompileTask(result, "LinuxX64")
        result shouldHaveSucceeded nonJvmTask

        val dir = linuxX64Dir.shouldNotBeNull()
        val outsideCount = tastyOutsideJvmDir(dir)
        outsideCount shouldEqual 0
    }

    @Test
    @Tag("kotlin-native")
    fun `adding a linuxX64 target does not change the tasty kettle derives for the jvm compilation`() {
        ensureLinuxX64Built()
        val dir = linuxX64Dir.shouldNotBeNull()
        assertJvmOutputMatchesSingleTarget(dir)
    }

    @Test
    @Tag("kotlin-native")
    fun `record linuxX64 measurements`() {
        recordMeasurements(
            "LINUXX64",
            ensureLinuxX64Built().let { linuxX64Dir.shouldNotBeNull() },
            ensureLinuxX64Built(),
            linuxX64Invocation.shouldNotBeNull(),
            ensureLinuxX64TasksAll(),
            "LinuxX64",
        )
    }

    @Test
    fun `record environment measurements`() {
        val dir = nativeToolchainDir()
        println()
        println("DUAL-NATIVE-PROBE-MODE: $nativeProbeMode")
        println("DUAL-NATIVE-TOOLCHAIN-DIR: $dir (${if (Files.isDirectory(dir)) "present" else "absent"})")
    }

    // -- Shared assertions / measurement -----------------------------------------------------------------

    private fun assertJvmOutputMatchesSingleTarget(variantDir: Path) {
        val variantClassesDir = variantDir.resolve(KettleKmpSampleProject.KMP_JVM_CLASSES_DIR)
        val singleClassesDir = singleDir.resolve(KettleKmpSampleProject.KMP_JVM_CLASSES_DIR)

        val variantFiles = KettleKmpSampleProject
            .classesListing(
                variantClassesDir,
            ).filter { it.startsWith("com/example/") }
        val singleFiles = KettleKmpSampleProject
            .classesListing(
                singleClassesDir,
            ).filter { it.startsWith("com/example/") }
        withClue("tasty file sets differ.\nvariant: $variantFiles\nsingle: $singleFiles") {
            variantFiles.filter { it.endsWith(".tasty") } shouldEqual singleFiles.filter { it.endsWith(".tasty") }
        }

        val variantInspector = TastyInspector.open(
            listOf(variantClassesDir, kotlinStdlibJar) + ScalaOracle.classpathEntries,
        )
        val singleInspector = TastyInspector.open(
            listOf(singleClassesDir, kotlinStdlibJar) + ScalaOracle.classpathEntries,
        )
        for ([fqn, isModule] in KmpGroundTruthSupport.STRUCTURAL_COMPARISONS) {
            val [equal, detail] = KmpGroundTruthSupport.compareStructure(
                variantInspector,
                singleInspector,
                fqn,
                isModule,
            )
            withClue(detail) {
                equal.shouldBeTrue()
            }
        }
    }

    private fun tastyOutsideJvmDir(dir: Path): Int {
        val buildDir = dir.resolve("build")
        if (!Files.exists(buildDir)) return 0
        val jvmDir = dir.resolve(KettleKmpSampleProject.KMP_JVM_CLASSES_DIR).toAbsolutePath().normalize()
        return Files
            .walk(buildDir)
            .use { stream ->
                stream
                    .filter { Files.isRegularFile(it) && it.toString().endsWith(".tasty") }
                    .filter { !it.toAbsolutePath().normalize().startsWith(jvmDir) }
                    .count()
            }.toInt()
    }

    private fun recordMeasurements(
        label: String,
        variantDir: Path,
        result: BuildResult,
        invocation: String,
        tasksAllOutput: String,
        nonJvmSuffix: String,
    ) {
        val allCompileTasks = compileKotlinTaskPaths(result)
        val compileTasksWithOutcome = allCompileTasks.map { "$it=${result.task(it)?.outcome}" }

        val kettleAttached = allCompileTasks.filter { task ->
            val args = compilerArgs(result, task)
            args != null && "kettle-compiler-plugin" in args
        }
        val commonMainCompiles = allCompileTasks.filter { task ->
            val args = compilerArgs(result, task)
            args != null && "src/commonMain/kotlin/com/example/Api.kt" in args
        }
        val argsNotLogged = allCompileTasks.filter { compilerArgs(result, it) == null }
        val registered = registeredAttributionTasks(tasksAllOutput)
        val nonJvmTask = nonJvmCompileTask(result, nonJvmSuffix)
        val nonJvmOutcome = result.task(nonJvmTask)?.outcome

        val outsideCount = tastyOutsideJvmDir(variantDir)

        val variantClassesDir = variantDir.resolve(KettleKmpSampleProject.KMP_JVM_CLASSES_DIR)
        val singleClassesDir = singleDir.resolve(KettleKmpSampleProject.KMP_JVM_CLASSES_DIR)
        val variantTasty = KettleKmpSampleProject
            .classesListing(variantClassesDir)
            .filter { it.startsWith("com/example/") && it.endsWith(".tasty") }
        val singleTasty = KettleKmpSampleProject
            .classesListing(singleClassesDir)
            .filter { it.startsWith("com/example/") && it.endsWith(".tasty") }
        val tastySetEquals = variantTasty == singleTasty

        val variantInspector = TastyInspector.open(
            listOf(variantClassesDir, kotlinStdlibJar) + ScalaOracle.classpathEntries,
        )
        val singleInspector = TastyInspector.open(
            listOf(singleClassesDir, kotlinStdlibJar) + ScalaOracle.classpathEntries,
        )
        val structuralResults = KmpGroundTruthSupport.STRUCTURAL_COMPARISONS.map { (fqn, isModule) ->
            KmpGroundTruthSupport.compareStructure(variantInspector, singleInspector, fqn, isModule).first
        }

        val variantProjectDirString = variantDir.toRealPath().toString()
        val variantJvmArgs = compilerArgs(result, ":compileKotlinJvm").orEmpty()
        val variantFlags = multiplatformFlags(variantJvmArgs, variantProjectDirString)

        val singleProjectDirString = singleDir.toRealPath().toString()
        val singleJvmArgs = compilerArgs(singleResult, ":compileKotlinJvm").orEmpty()
        val singleFlags = multiplatformFlags(singleJvmArgs, singleProjectDirString)

        println()
        println("DUAL-$label-MEASURED: yes")
        println("DUAL-$label-INVOCATION: $invocation")
        println("DUAL-$label-COMPILE-TASKS: ${compileTasksWithOutcome.sorted().joinToString(",")}")
        println(
            "DUAL-$label-KETTLE-ATTACHED-COMPILES: ${
                if (kettleAttached.isEmpty()) {
                    "none"
                } else {
                    kettleAttached.sorted().joinToString(",")
                }
            }",
        )
        println(
            "DUAL-$label-COMMONMAIN-COMPILES: ${
                if (commonMainCompiles.isEmpty()) {
                    "none"
                } else {
                    commonMainCompiles.sorted().joinToString(",")
                }
            }",
        )
        println("DUAL-$label-COMMONMAIN-COMPILE-COUNT: ${commonMainCompiles.size}")
        println(
            "DUAL-$label-ARGS-NOT-LOGGED: ${
                if (argsNotLogged.isEmpty()) {
                    "none"
                } else {
                    argsNotLogged.sorted().joinToString(",")
                }
            }",
        )
        println("DUAL-$label-ATTRIBUTION-TASKS-REGISTERED: ${registered.joinToString(",")}")
        println("DUAL-$label-NONJVM-COMPILE-OUTCOME: $nonJvmOutcome")
        println("DUAL-$label-TASTY-OUTSIDE-JVM-DIR: $outsideCount")
        println("DUAL-$label-JVM-TASTY-SET-EQUALS-SINGLE-TARGET: $tastySetEquals")
        println(
            "DUAL-$label-JVM-STRUCTURE-EQUALS-SINGLE-TARGET: ${
                structuralResults.count { it }
            }/${structuralResults.size}",
        )
        println(
            "DUAL-$label-JVM-ARGS-MULTIPLATFORM-FLAGS: " +
                if (variantFlags.isEmpty()) "none" else variantFlags.joinToString(" | "),
        )
        println("DUAL-$label-JVM-FRAGMENT-FLAGS-EQUAL-SINGLE-TARGET: ${variantFlags == singleFlags}")
        // Not a DUAL- machine-readable key -- the evidence file's own "real compiler arguments" section needs
        // the full, redacted args line for every compile task of this variant, not just the jvm one.
        for (task in allCompileTasks) {
            val raw = compilerArgs(result, task)?.replace(variantProjectDirString, "<projectDir>") ?: "(not logged)"
            println("DUAL-$label-RAW-ARGS $task: $raw")
        }
    }
}
