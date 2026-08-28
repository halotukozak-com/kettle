// Kotlin 2.4.0 and Kettle 0.1.0-SNAPSHOT are this repo's actual pinned/published versions — see
// ../../../gradle/libs.versions.toml (`kotlin = "2.4.0"`) and ../../../build.gradle.kts
// (`allprojects { version = "0.1.0-SNAPSHOT" }`).
plugins {
    kotlin("jvm") version "2.4.0"
    id("dev.kettle") version "0.1.0-SNAPSHOT"
    `ivy-publish`
}

// Published under these coordinates so scala-consumer/Main.scala can depend on this jar with an ordinary
// `//> using dep "com.example.showcase:arrow-showcase-kotlin-lib:0.1.0"` directive instead of a `--jar`
// flag threaded through run.sh — see the `publishing { }` block below for where/how.
group = "com.example.showcase"
version = "0.1.0"

// Targets real JVM 21 bytecode -- deliberately, not the path of least resistance: at -jvm-target 17+,
// kotlinc emits a real JVM `PermittedSubclasses` attribute for its own `sealed class` declarations
// (honoring JEP 409), listing only the REAL Kotlin subclass names. Kettle's MODULE_FACADE mechanism (the
// `None$`/`Some$`-style Scala-facing singleton classes a Kotlin `object` needs) used to be absent from
// that list, so the JVM's own class-loading verifier rejected them outright
// (`IncompatibleClassChangeError: class arrow.core.None$ cannot inherit from sealed class arrow.core.Option`)
// -- this example is what found and root-caused that gap, tracked and FIXED as FIDELITY-12 in
// .planning/REQUIREMENTS.md (`ClassFileEditor.addPermittedSubclass` now patches the real parent's own
// attribute). Targeting 21 here, rather than pinning back to 11 the way this file once did, is exactly the
// proof that the fix is real, not just tested in isolation.
kotlin {
    jvmToolchain(21)
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

// dev.kettle:* are -SNAPSHOT, i.e. Gradle "changing modules" — without this, a Gradle user home that has
// already resolved them once would keep serving a cached copy instead of picking up a freshly
// `publishAllPublicationsToKettleTestRepoRepository`-ed jar. Mirrors KettleSampleProject.kt.
configurations.all {
    resolutionStrategy.cacheChangingModulesFor(0, "seconds")
}

// Publishes this jar to `~/.ivy2/local`, in the exact directory layout `sbt publishLocal` uses
// ([organisation]/[module]/[revision]/...) -- Coursier (the resolver scala-cli/Scala CLI directives use)
// already searches `ivy2Local` as one of its DEFAULT repositories, with no extra `//> using repository`
// directive needed. This is what lets Main.scala depend on this module with a plain
// `//> using dep "com.example.showcase:arrow-showcase-kotlin-lib:0.1.0"` line, the same "just works" story
// a real Scala consumer of an sbt-published local library gets.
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

// --- Real vendored Arrow source needs two experimental kotlinc flags -----------------------------------
//
// src/main/kotlin/arrow/ is a byte-identical copy of the pinned, proven-compilable Arrow subset vendored at
// kettle-compiler-plugin/src/test/resources/arrow/ (see ARROW-PIN.md there, and this module's own
// ATTRIBUTION.md). That tree is real Arrow Kotlin Multiplatform source — commonMain merged with
// androidAndJvmMain — and genuinely needs the same two flags
// kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilation.kt's `compileFiles`
// passes to kctfork, reproduced here for a real Gradle/kotlinc invocation instead of an in-process one:
//
//  - `-Xreturn-value-checker=check`: Either.kt uses the Kotlin 2.4 `@IgnorableReturnValue` annotation, whose
//    mere presence is itself a compile error while the checker is disabled (kotlinc's default).
//  - `-Xmulti-platform` + `-Xcommon-sources=<paths>`: this tree contains real `expect`/`actual` pairs
//    (Atomic, AtomicInt, NonFatal, RaiseCancellationException/NoTrace). Every vendored file EXCEPT the
//    handful of JVM `actual`-only files (matched by the same regex `KettleCompilation` uses) is, by upstream
//    provenance, a commonMain file, so it's listed in `-Xcommon-sources`; the `actual` files — plus this
//    module's own non-Arrow showcase sources — are left off the list and compile as the "platform"
//    fragment, mirroring Arrow's real commonMain/androidAndJvmMain split.
val actualDeclaration =
    Regex(
        """(?m)^\s*(public\s+|internal\s+|private\s+|protected\s+)?actual\s+""" +
            """(class|fun|object|interface|val|var|typealias|constructor|sealed)\b""",
    )
val arrowSourceRoot = layout.projectDirectory.dir("src/main/kotlin/arrow").asFile
val arrowCommonSources =
    arrowSourceRoot
        .walkTopDown()
        .filter { it.isFile && it.extension == "kt" }
        .filterNot { actualDeclaration.containsMatchIn(it.readText()) }
        .map { it.absolutePath }
        .toList()

kotlin {
    compilerOptions {
        freeCompilerArgs.add("-Xreturn-value-checker=check")
        if (arrowCommonSources.isNotEmpty()) {
            freeCompilerArgs.add("-Xmulti-platform")
            freeCompilerArgs.add("-Xcommon-sources=" + arrowCommonSources.joinToString(","))
        }
    }
}
