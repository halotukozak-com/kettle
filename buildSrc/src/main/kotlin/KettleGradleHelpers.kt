import org.gradle.api.GradleException
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.Configuration
import org.gradle.api.tasks.TaskProvider

/**
 * A resolvable, non-consumable, non-transitive configuration used to pull in exactly one external
 * jar (or a small fixed set of jars) by coordinate, without pulling in that jar's own transitive
 * dependencies. The caller still adds the actual dependency coordinate(s) via `dependencies { add(name, ...) }`.
 */
fun Project.detachedJarProbe(name: String): Configuration =
    configurations.create(name) {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

/**
 * Registers a task that fails the build if this module resolves any artifact whose filename contains
 * one of [forbidden]'s substrings, on any of its four standard classpaths (compile/runtime/test-compile/
 * test-runtime). Used to keep an architectural boundary (e.g. "no Kotlin compiler on this classpath")
 * enforced by a real, automated check rather than a comment.
 */
fun Project.registerPurityGate(
    taskName: String,
    moduleName: String,
    kind: String,
    forbidden: List<String>,
): TaskProvider<Task> =
    tasks.register(taskName) {
        group = "verification"
        description = "Fails if $moduleName resolves any $kind artifact."
        // A single FileCollection, not a List<Configuration>: a captured Configuration list stores into the
        // configuration cache without any reported problem and then fails to LOAD back out of it
        // ("Could not load the value of field `a` of `java.util.Arrays$ArrayList`", measured). The scan
        // below already flattened and de-duplicated the four classpaths, so the union is the same set.
        val classpaths =
            project.files(
                project.configurations.getByName("compileClasspath"),
                project.configurations.getByName("runtimeClasspath"),
                project.configurations.getByName("testCompileClasspath"),
                project.configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("${taskName}Classpaths")
        doLast {
            val offenders =
                classpaths.files
                    .asSequence()
                    .map { it.name }
                    .filter { fileName -> forbidden.any { fileName.contains(it) } }
                    .distinct()
                    .sorted()
                    .toList()
            if (offenders.isNotEmpty()) {
                throw GradleException(
                    "$taskName violation: $moduleName must have zero $kind dependencies, but resolved: $offenders",
                )
            }
        }
    }
