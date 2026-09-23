// Phase 47 measurement harness -- SEQUENTIAL leg.
//
// Applied with `./gradlew -I <this file>`. Modifies no build script and no source file.
//
// The override MUST be registered from `gradle.projectsEvaluated {}`. A top-level
// `allprojects { tasks.withType<Test>().configureEach { ... } }` runs BEFORE each project's own
// `tasks.test { }` block, which then overwrites the property again -- the build still succeeds and the
// numbers still look plausible, but the "sequential baseline" is secretly a parallel run.
//
// Every leg that claims to be sequential is additionally validated with the XML invariant
// suite_sum <= span * 1.15 (see parse-xml.py) before its number is used.

val targets = setOf("kettle-model", "kettle-mapper", "kettle-metadata-frontend")

gradle.projectsEvaluated {
    gradle.rootProject.subprojects.filter { it.name in targets }.forEach { p ->
        p.tasks.withType(Test::class.java).configureEach {
            systemProperty("junit.jupiter.execution.parallel.enabled", "false")
            doFirst {
                println(
                    "PROBE ${p.name} launcher=" +
                        javaLauncher.orNull?.metadata?.installationPath?.asFile?.absolutePath
                )
            }
        }
    }
}
