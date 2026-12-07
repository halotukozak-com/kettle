// Kotlin 2.4.0 and Kettle 0.1.0-SNAPSHOT are this repo's actual pinned/published versions -- see
// ../../../gradle/libs.versions.toml (`kotlin = "2.4.0"`) and ../../../build.gradle.kts
// (`allprojects { version = "0.1.0-SNAPSHOT" }`).
plugins {
    kotlin("jvm") version "2.4.0"
    id("com.halotukozak.kettle") version "0.1.0-SNAPSHOT"
    `ivy-publish`
}

// Published under these coordinates so scala-consumer/Main.scala can depend on this jar with an ordinary
// `//> using dep "com.example.features:feature-showcase-kotlin-lib:0.1.0"` directive -- see the
// `publishing { }` block below for where/how.
group = "com.example.features"
version = "0.1.0"

// Real JVM 25 bytecode -- arrow-showcase/kotlin-lib/build.gradle.kts's own header comment explains why this
// matters for a `sealed class` hierarchy specifically: at 17+, kotlinc emits a real JVM
// `PermittedSubclasses` attribute the JVM verifier checks against Kettle's own synthesized facade classes.
// This showcase's own Shape hierarchy exercises exactly that path.
kotlin {
    jvmToolchain(25)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Built on JDK 25, emitting Java 17 bytecode: Kotlin and Java targets must agree.
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

// com.halotukozak:* are -SNAPSHOT, i.e. Gradle "changing modules" -- without this, a Gradle user home that has
// already resolved them once would keep serving a cached copy instead of picking up a freshly
// `publishAllPublicationsToKettleTestRepoRepository`-ed jar.
configurations.all {
    resolutionStrategy.cacheChangingModulesFor(0, "seconds")
}

// Publishes this jar to `~/.ivy2/local`, in the exact directory layout `sbt publishLocal` uses -- Coursier
// (the resolver scala-cli/Scala CLI directives use) already searches `ivy2Local` as one of its DEFAULT
// repositories, with no extra `//> using repository` directive needed.
publishing {
    publications {
        create<IvyPublication>("ivy") {
            from(components["java"])
        }
    }
    repositories {
        ivy {
            name = "ivyLocal"
            url = uri("${System.getProperty("user.home")}/.ivy2/local")
            patternLayout {
                artifact("[organisation]/[module]/[revision]/[type]s/[artifact](-[classifier]).[ext]")
                ivy("[organisation]/[module]/[revision]/ivys/ivy.xml")
            }
        }
    }
}
