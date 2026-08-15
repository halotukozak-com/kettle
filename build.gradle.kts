import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create

plugins {
    alias(libs.plugins.kotlin.jvm) apply false
}

allprojects {
    group = "dev.kettle"
    version = "0.1.0-SNAPSHOT"
}

// TYPE-01: kettle-gradle-plugin's functional test (03-10) runs a REAL Gradle build in a temp directory.
// That build resolves the Kettle compiler plugin exactly the way any consumer would — by Maven coordinate,
// off a repository — because the Kotlin Gradle Plugin puts SubpluginArtifact coordinates on a
// kotlinCompilerPluginClasspath configuration and resolves them (ARCHITECTURE.md Anti-Pattern 3 forbids the
// project dependency that would otherwise short-circuit this). Nothing is published remotely yet, so these
// four modules publish into a build-local file repository the fixture project points at.
//
// The -SNAPSHOT suffix is load-bearing here: it makes every dev.kettle coordinate a Gradle "changing
// module", which is what lets the fixture's resolutionStrategy.cacheChangingModulesFor(0, "seconds") pick
// up a freshly republished jar instead of one cached from an earlier run of this same test.
val kettleTestRepoDir = layout.buildDirectory.dir("kettle-test-repo")

val publishableModules = setOf(
    "kettle-model",
    "kettle-mapper",
    "kettle-tasty-emitter",
    "kettle-compiler-plugin",
    // 03-10: withPluginClasspath() injection makes KGP's own KotlinCompilerPluginSupportPlugin invisible to
    // the injected dev.kettle plugin classloader (NoClassDefFoundError, since kotlin-gradle-plugin-api is
    // compileOnly on kettle-gradle-plugin). The fully published route — resolving id("dev.kettle") by
    // Maven coordinate the same way a real consumer would — sidesteps that isolation entirely.
    "kettle-gradle-plugin",
)

// kettle-gradle-plugin also applies java-gradle-plugin, which — once maven-publish is present — generates
// its own "pluginMaven" publication and the dev.kettle marker publication automatically. Creating a second
// "maven" publication at the same coordinate would be a hard error (two publications, one GAV). Checked by
// name, not `plugins.hasPlugin("java-gradle-plugin")`: within the `plugins { }` block both
// `kotlin("jvm")` and `java-gradle-plugin` apply in the same pass, and `plugins.withId("org.jetbrains.kotlin.jvm")`
// fires synchronously as soon as the Kotlin plugin line is processed — before java-gradle-plugin (the next
// line) has been applied — so `hasPlugin` would see it as absent every time.
val pluginMarkerModules = setOf("kettle-gradle-plugin")

subprojects {
    if (name in publishableModules) {
        // withId, not a bare apply: components["java"] does not exist until the Kotlin JVM plugin has been
        // applied by the subproject's own build file, which happens after this block is evaluated.
        plugins.withId("org.jetbrains.kotlin.jvm") {
            apply(plugin = "maven-publish")
            extensions.configure<PublishingExtension> {
                if (name !in pluginMarkerModules) {
                    publications.create<MavenPublication>("maven") {
                        from(components.getByName("java"))
                    }
                }
                repositories.maven {
                    name = "kettleTestRepo"
                    setUrl(kettleTestRepoDir.get().asFile.toURI())
                }
            }
        }
    }
}
