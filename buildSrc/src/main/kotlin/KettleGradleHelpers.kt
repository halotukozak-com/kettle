import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.testing.Test
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.gradle.jvm.toolchain.JavaLauncher
import org.gradle.jvm.toolchain.JavaToolchainService
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.withType
import java.io.File

/**
 * A resolvable, non-consumable, non-transitive configuration used to pull in exactly one external
 * jar (or a small fixed set of jars) by coordinate, without pulling in that jar's own transitive
 * dependencies. The caller still adds the actual dependency coordinate(s) via `dependencies { add(name, ...) }`.
 */
fun Project.detachedJarProbe(name: String): Configuration = configurations.create(name) {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
}

/**
 * Resolves the real, published `:kettle-consumer` runtime jar (`ConsumerMain`'s home) for a [DeriveKettleJar]
 * task, without dragging `:kettle-consumer`'s own compileOnly/dependency surface along. NEVER added to
 * compileClasspath/runtimeClasspath/testCompileClasspath/testRuntimeClasspath; shared by `kettle-runtime`
 * and `kettle-coroutines-runtime`.
 */
fun Project.kettleConsumerTool(): Configuration {
    val configuration = configurations.create("kettleConsumerTool") {
        isCanBeConsumed = false
        isCanBeResolved = true
        attributes {
            attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
            attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
            attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
            attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
            attribute(
                TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                objects.named(TargetJvmEnvironment.STANDARD_JVM),
            )
        }
    }
    dependencies.add("kettleConsumerTool", dependencies.project(":kettle-consumer"))
    return configuration
}

/**
 * A resolvable, non-consumable configuration left fully transitive -- unlike [detachedJarProbe], this
 * pulls in a real published library's own dependency graph (its own `kotlin-stdlib`, its own transitive
 * libraries), not just one bare jar.
 */
fun Project.resolvableProbe(name: String): Configuration = configurations.create(name) {
    isCanBeResolved = true
    isCanBeConsumed = false
}

/**
 * Class-level JUnit5 parallelism for this module's `test` task: different test classes run concurrently,
 * methods within one class stay on that class's own thread. kettle-gradle-plugin, kettle-testkit and
 * kettle-compiler-plugin do not call this and stay sequential.
 */
fun Project.enableJUnit5ClassLevelParallelism() {
    tasks.named<Test>("test") {
        useJUnitPlatform()
        systemProperty("junit.jupiter.execution.parallel.enabled", "true")
        systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
        systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
        systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
    }
}

/**
 * The JDK 21 launcher for the Kotlin 1.9 and 2.0 compilers: they cannot parse a JDK 25 version string, so anything that
 * runs one of them in a JVM (the version-skew fixture builds, the per-line compiler-plugin tests) runs on 21.
 */
fun Project.jdk21Launcher(): Provider<JavaLauncher> =
    extensions.getByType<JavaToolchainService>().launcherFor { languageVersion.set(JavaLanguageVersion.of(21)) }

/** The JDK 25 launcher [DeriveKettleJar] runs `ConsumerMain` under. */
fun Project.jdk25Launcher(): Provider<JavaLauncher> =
    extensions.getByType<JavaToolchainService>().launcherFor { languageVersion.set(JavaLanguageVersion.of(25)) }

/**
 * Gives every `Test` task of this project its own `java.io.tmpdir` and empties it before the task runs and
 * after it passes.
 *
 * Many tests (and `Kotlin-Compilation`, which the compiler-plugin tests use) create temp directories and never
 * delete them. On a long-lived self-hosted runner that filled a 72 GB disk in three days: ~190k
 * `kettle-scala-src`, ~25k `Kotlin-Compilation*` and thousands of fixture directories. Redirecting the tmpdir
 * bounds all of them at once, without touching each call site.
 *
 * The directory stays short on purpose (`<tmp>/ktest-<hash>/<module>-<task>`, `kettle-` dropped from the module so
 * no path segment names the project, which the Mill and sbt purity tests reject in a consumer build): the sbt/Mill
 * spike tests open Unix
 * domain sockets under their temp directory, and those paths are limited to ~104 characters. The hash is of the
 * checkout path, so concurrent runners on one machine never wipe each other's directory. A failing task leaves its
 * files in place for inspection; the next run clears them.
 */
fun Project.isolateTestTempDir() {
    val base = File(
        System.getProperty("java.io.tmpdir"),
        "ktest-" + Integer.toHexString(rootProject.projectDir.absolutePath.hashCode()),
    )
    tasks.withType<Test>().configureEach {
        val tmpDir = File(base, "${project.name.removePrefix("kettle-")}-$name")
        systemProperty("java.io.tmpdir", tmpDir.absolutePath)
        doFirst {
            tmpDir.deleteRecursively()
            tmpDir.mkdirs()
        }
        doLast { tmpDir.deleteRecursively() }
    }
}

/**
 * Registers a task that fails the build if this module resolves any artifact whose filename contains
 * one of [forbidden]'s substrings, on any of its four standard classpaths (compile/runtime/test-compile/
 * test-runtime). Used to keep an architectural boundary (e.g. "no Kotlin compiler on this classpath")
 * enforced by a real, automated check rather than a comment.
 *
 * [forbidProjectDependencies], when true, also fails the build if any of those four configurations
 * declares a `project(...)` dependency -- for a module that must depend only on external libraries
 * (e.g. :kettle-runtime, which ships standalone and may not pull in another Kettle module).
 */
fun Project.registerPurityGate(
    taskName: String,
    moduleName: String,
    kind: String,
    forbidden: List<String>,
    forbidProjectDependencies: Boolean = false,
): TaskProvider<Task> = tasks.register(taskName) {
    group = "verification"
    description = "Fails if $moduleName resolves any $kind artifact."
    val classpathConfigurations = listOf(
        "compileClasspath",
        "runtimeClasspath",
        "testCompileClasspath",
        "testRuntimeClasspath",
    ).map { project.configurations.getByName(it) }
    // A single FileCollection, not a List<Configuration>: a captured Configuration list stores into the
    // configuration cache without any reported problem and then fails to LOAD back out of it
    // ("Could not load the value of field `a` of `java.util.Arrays$ArrayList`", measured). The scan
    // below already flattened and de-duplicated the four classpaths, so the union is the same set.
    val classpaths = project.files(classpathConfigurations)
    inputs.files(classpaths).withPropertyName("${taskName}Classpaths")
    val projectDependencies = if (forbidProjectDependencies) {
        classpathConfigurations
            .asSequence()
            .flatMap { it.allDependencies.withType<ProjectDependency>().asSequence() }
            .map { it.path }
            .distinct()
            .sorted()
            .toList()
    } else {
        emptyList()
    }
    doLast {
        val offenders = classpaths.files
            .asSequence()
            .map { it.name }
            .filter { fileName -> forbidden.any { it in fileName } }
            .distinct()
            .sorted()
            .toList()
        if (offenders.isNotEmpty() || projectDependencies.isNotEmpty()) {
            throw GradleException(
                "$taskName violation: $moduleName must have zero $kind dependencies, but resolved: $offenders" +
                    if (forbidProjectDependencies) "; project dependencies: $projectDependencies" else "",
            )
        }
    }
}

inline fun <reified T> Project.findTypedProperty(name: String): T? = findProperty(name) as? T
