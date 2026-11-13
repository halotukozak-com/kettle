// Phase 47 measurement harness -- PARALLEL leg.
//
// Applied with `./gradlew -I <this file>`. Modifies no build script and no source file.
//
// This script deliberately sets NO system property of any kind. The parallel leg IS the committed
// configuration, exactly as it stands in the three modules' own `tasks.test { }` blocks. Overriding
// anything here would measure the init script instead of the repository.
//
// It carries only the same launcher PROBE as the sequential leg, so both legs are instrumented
// identically and any per-leg difference cannot be attributed to the instrumentation.

val targets = setOf("kettle-model", "kettle-mapper", "kettle-metadata-frontend")

gradle.projectsEvaluated {
    gradle.rootProject.subprojects.filter { it.name in targets }.forEach { p ->
        p.tasks.withType(Test::class.java).configureEach {
            doFirst {
                println(
                    "PROBE ${p.name} launcher=" +
                        javaLauncher.orNull?.metadata?.installationPath?.asFile?.absolutePath
                )
            }
        }
    }
}
