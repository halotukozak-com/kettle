// Phase 47 measurement harness -- MARGINAL FORK COST INSTRUMENT (`forkEvery = 1`).
//
// Applied with `./gradlew -I <this file>`. Modifies no build script and no source file.
//
// This is an INSTRUMENT, never a candidate configuration. Forking one JVM per test class is measured at a
// large multiple of the normal cost (47-RESEARCH.md recorded ~13x on the auto-detected JVM); it is run
// exactly once, to divide the extra wall clock by the extra forks and obtain the price of one test JVM.
// Nothing in this phase proposes committing it.
//
// The full suite runs (no filter), with JUnit parallelism disabled so the result is comparable with the
// sequential leg. Registered from `gradle.projectsEvaluated {}` for the same reason as the other scripts.

val targets = setOf("kettle-model", "kettle-mapper", "kettle-metadata-frontend")

gradle.projectsEvaluated {
    gradle.rootProject.subprojects.filter { it.name in targets }.forEach { p ->
        p.tasks.withType(Test::class.java).configureEach {
            systemProperty("junit.jupiter.execution.parallel.enabled", "false")
            forkEvery = 1L
            doFirst {
                println(
                    "PROBE ${p.name} launcher=" +
                        javaLauncher.orNull?.metadata?.installationPath?.asFile?.absolutePath
                )
            }
        }
    }
}
