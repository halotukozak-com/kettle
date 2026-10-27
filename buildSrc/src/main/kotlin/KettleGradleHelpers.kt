import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.ProjectDependency
import org.gradle.api.tasks.TaskProvider
import org.gradle.kotlin.dsl.withType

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
 * A resolvable, non-consumable configuration left fully transitive -- unlike [detachedJarProbe], this
 * pulls in a real published library's own dependency graph (its own `kotlin-stdlib`, its own transitive
 * libraries), not just one bare jar.
 */
fun Project.resolvableProbe(name: String): Configuration = configurations.create(name) {
    isCanBeResolved = true
    isCanBeConsumed = false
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
    val classpathConfigurations =
        listOf("compileClasspath", "runtimeClasspath", "testCompileClasspath", "testRuntimeClasspath")
            .map { project.configurations.getByName(it) }
    // A single FileCollection, not a List<Configuration>: a captured Configuration list stores into the
    // configuration cache without any reported problem and then fails to LOAD back out of it
    // ("Could not load the value of field `a` of `java.util.Arrays$ArrayList`", measured). The scan
    // below already flattened and de-duplicated the four classpaths, so the union is the same set.
    val classpaths = project.files(classpathConfigurations)
    inputs.files(classpaths).withPropertyName("${taskName}Classpaths")
    val projectDependencies =
        if (forbidProjectDependencies) {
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
        val offenders =
            classpaths.files
                .asSequence()
                .map { it.name }
                .filter { fileName -> forbidden.any { fileName.contains(it) } }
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
