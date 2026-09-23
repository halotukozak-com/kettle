// Phase 47 measurement harness -- ONE-CLASS CONTROL.
//
// Applied with `./gradlew -I <this file>`. Modifies no build script and no source file.
//
// Prices the FIXED cost of a Test task: the JVM is still forked, the full JUnit Platform still runs its
// discovery pass over the whole test classpath, and the result XML is still written -- but only one small
// test class per module actually executes. What remains after subtracting this from the full sequential
// total is the part any parallelism setting could ever compress.
//
// The class named per module is the CHEAPEST one in that module's sequential XML, so the residual test
// work is as close to zero as a real class allows. Gradle fails a Test task whose filter matches nothing,
// so a stale class name cannot pass silently.
//
// JUnit parallelism is disabled here, matching the sequential leg this control is subtracted from.
//
// Registered from `gradle.projectsEvaluated {}` for the same reason as 47-seq.init.gradle.kts: a top-level
// `allprojects { }` block runs BEFORE each project's own `tasks.test { }` and would be overwritten by it.

val oneClass = mapOf(
    "kettle-model" to "dev.kettle.model.intermediate.KTypeRefTest",
    "kettle-mapper" to "dev.kettle.mapper.JvmAbiFactMappingTest",
    "kettle-metadata-frontend" to "dev.kettle.metadata.MetadataReaderTest",
)

gradle.projectsEvaluated {
    gradle.rootProject.subprojects.filter { it.name in oneClass.keys }.forEach { p ->
        p.tasks.withType(Test::class.java).configureEach {
            systemProperty("junit.jupiter.execution.parallel.enabled", "false")
            filter { includeTestsMatching(oneClass.getValue(p.name)) }
            doFirst {
                println(
                    "PROBE ${p.name} launcher=" +
                        javaLauncher.orNull?.metadata?.installationPath?.asFile?.absolutePath
                )
            }
        }
    }
}
