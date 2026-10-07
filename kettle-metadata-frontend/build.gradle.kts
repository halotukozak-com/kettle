plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// Phase 19 / CSPIKE-01: SKELETON ONLY. This module carries no @Metadata -> KModule extraction logic yet
// (EXTRACT-01/02/03, Phase 20). It exists now so the v1.2 module topology and its purity guard are
// settled and enforced before any front-end code is written.
dependencies {
    implementation(project(":kettle-model"))
    implementation(project(":kettle-util"))
    implementation(libs.kotlin.metadata.jvm)
    implementation(libs.asm)
    // Phase 20 / EXTRACT-01..03: src/main needs ClassNode/AnnotationNode/InnerClassNode (the same recipe
    // MetadataFixtures.kt already used in test scope) — promoted from testImplementation.
    implementation(libs.asm.tree)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
}

tasks.test {
    useJUnitPlatform()
    // Class-level JUnit5 parallelism: different test classes run concurrently, methods within one class
    // stay on that class's own thread. kettle-gradle-plugin, kettle-testkit and kettle-compiler-plugin are
    // deliberately excluded and stay sequential.
    systemProperty("junit.jupiter.execution.parallel.enabled", "true")
    systemProperty("junit.jupiter.execution.parallel.mode.default", "same_thread")
    systemProperty("junit.jupiter.execution.parallel.mode.classes.default", "concurrent")
    systemProperty("junit.jupiter.execution.parallel.config.strategy", "dynamic")
}

// v1.2 cross-cutting rule: kettle-metadata-frontend reads compiled Kotlin STATICALLY. It must never
// resolve a Kotlin compiler, dotc, or any Scala artifact on any of its four classpaths. It MUST keep
// resolving kotlin-metadata-jvm, asm and kotlin-stdlib — those are its legitimate deps, so unlike
// kettle-model's denylist this one deliberately does NOT contain "asm" or "kotlin-metadata".
val forbiddenFrontendArtifacts =
    listOf(
        "kotlin-compiler",
        "kotlin-scripting",
        "scala3-",
        "scala-library",
        "scala-reflect",
        "tasty-",
        "dotty",
        "kctfork",
    )

val checkFrontendPurity =
    tasks.register("checkFrontendPurity") {
        group = "verification"
        description =
            "Fails if :kettle-metadata-frontend resolves any Kotlin-compiler, dotc or Scala artifact (v1.2 cross-cutting rule)."
        // A single FileCollection, not a List<Configuration>: a captured Configuration list stores into the
        // configuration cache without any reported problem and then fails to LOAD back out of it
        // ("Could not load the value of field `a` of `java.util.Arrays$ArrayList`", measured). The scan
        // below already flattened and de-duplicated the four classpaths, so the union is the same set.
        val classpaths =
            files(
                configurations.getByName("compileClasspath"),
                configurations.getByName("runtimeClasspath"),
                configurations.getByName("testCompileClasspath"),
                configurations.getByName("testRuntimeClasspath"),
            )
        inputs.files(classpaths).withPropertyName("frontendClasspaths")
        // Captured at configuration time for the same reason `classpaths` is: a script-level val read from
        // inside doLast drags the build-script object into the cached task state, which the configuration
        // cache cannot serialize.
        val forbidden = forbiddenFrontendArtifacts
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
                    "checkFrontendPurity violation: :kettle-metadata-frontend must have zero compiler/Scala " +
                        "dependencies, but resolved: $offenders",
                )
            }
        }
    }

tasks.named("check") {
    dependsOn(checkFrontendPurity)
}

// The Phase 19 toy fixture jar, consumed as a FILE (a test input), never as a classpath entry — so it is
// outside checkFrontendPurity's four scanned classpaths by construction.
val toyFixture =
    configurations.create("toyFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 19 / CSPIKE-01 (Blocker B): the older-metadata twin of toyFixture (kettle-testkit's
// toyFixtureOldElements), same non-purity-scanned shape.
val toyFixtureOld =
    configurations.create("toyFixtureOld") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 20 / EXTRACT-01..03 + CPARITY-01: the core-surface fixture jar (kettle-testkit's consumable
// core-fixture configuration), same non-purity-scanned shape as toyFixture above.
val coreFixture =
    configurations.create("coreFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 21 / CPARITY-02/03: the data/enum/sealed fixture jar (kettle-testkit's consumable
// dataEnumSealedFixtureElements configuration), same non-purity-scanned shape as coreFixture above.
val dataEnumSealedFixture =
    configurations.create("dataEnumSealedFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 24 / 24-01: the nested-classifier fixture jar (kettle-testkit's consumable
// nestedClassifierFixtureElements configuration), same non-purity-scanned shape as coreFixture above.
val nestedClassifierFixture =
    configurations.create("nestedClassifierFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 24 / 24-05 (CPARITY-06): the v1.1 fidelity-reach fixture jar (kettle-testkit's consumable
// reachFixtureElements configuration), same non-purity-scanned shape as coreFixture above.
val reachFixture =
    configurations.create("reachFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 31 / 31-01 (DATAOBJ-01): the `data object` fixture jar (kettle-testkit's consumable
// dataObjectFixtureElements configuration), same non-purity-scanned shape as coreFixture above.
val dataObjectFixture =
    configurations.create("dataObjectFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 38 / COMPANION-01+02: the companion-surface fixture jar (kettle-testkit's consumable
// companionFixtureElements configuration), same non-purity-scanned shape as coreFixture above.
val companionFixture =
    configurations.create("companionFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Phase 71 / KMP-05: the real multiplatform-compiled actual-typealias fixture jar (kettle-testkit's
// consumable actualTypeAliasFixtureElements configuration), same non-purity-scanned shape as coreFixture
// above.
val actualTypeAliasFixture =
    configurations.create("actualTypeAliasFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

// Current published KMP-library -jvm jars, read as files to pre-flight metadata-version skew.
val kmpVersionSkewProbe =
    configurations.create("kmpVersionSkewProbe") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    add("toyFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "toyFixtureElements")))
    add("toyFixtureOld", project(mapOf("path" to ":kettle-testkit", "configuration" to "toyFixtureOldElements")))
    add("coreFixture", project(mapOf("path" to ":kettle-testkit", "configuration" to "coreFixtureElements")))
    add(
        "dataEnumSealedFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "dataEnumSealedFixtureElements")),
    )
    add(
        "nestedClassifierFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "nestedClassifierFixtureElements")),
    )
    add(
        "reachFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "reachFixtureElements")),
    )
    add(
        "dataObjectFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "dataObjectFixtureElements")),
    )
    add(
        "companionFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "companionFixtureElements")),
    )
    add(
        "actualTypeAliasFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "actualTypeAliasFixtureElements")),
    )
    add("kmpVersionSkewProbe", "org.jetbrains.kotlinx:atomicfu-jvm:0.33.0")
    add("kmpVersionSkewProbe", "org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0")
    add("kmpVersionSkewProbe", "io.ktor:ktor-client-core-jvm:3.6.0")
}

tasks.test {
    useJUnitPlatform()
    inputs.files(toyFixture).withPropertyName("toyFixtureJar")
    inputs.files(toyFixtureOld).withPropertyName("toyFixtureOldJar")
    inputs.files(coreFixture).withPropertyName("coreFixtureJar")
    inputs.files(dataEnumSealedFixture).withPropertyName("dataEnumSealedFixtureJar")
    inputs.files(nestedClassifierFixture).withPropertyName("nestedClassifierFixtureJar")
    inputs.files(reachFixture).withPropertyName("reachFixtureJar")
    inputs.files(dataObjectFixture).withPropertyName("dataObjectFixtureJar")
    inputs.files(companionFixture).withPropertyName("companionFixtureJar")
    inputs.files(actualTypeAliasFixture).withPropertyName("actualTypeAliasFixtureJar")
    inputs.files(kmpVersionSkewProbe).withPropertyName("kmpVersionSkewProbeJars")
    // Captured at configuration time as FileCollections: a CommandLineArgumentProvider is part of the task
    // state the configuration cache serializes, and reading script-level vals from inside it drags the
    // build-script object along (and a raw Configuration is itself unserializable). Every `.asPath` below
    // still resolves at execution time, exactly as before.
    val toyFixtureFiles = files(toyFixture)
    val toyFixtureOldFiles = files(toyFixtureOld)
    val coreFixtureFiles = files(coreFixture)
    val dataEnumSealedFixtureFiles = files(dataEnumSealedFixture)
    val nestedClassifierFixtureFiles = files(nestedClassifierFixture)
    val reachFixtureFiles = files(reachFixture)
    val dataObjectFixtureFiles = files(dataObjectFixture)
    val companionFixtureFiles = files(companionFixture)
    val actualTypeAliasFixtureFiles = files(actualTypeAliasFixture)
    val kmpVersionSkewProbeFiles = files(kmpVersionSkewProbe)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.toyFixture.jar=${toyFixtureFiles.asPath}",
                "-Dkettle.toyFixtureOld.jar=${toyFixtureOldFiles.asPath}",
                "-Dkettle.coreFixture.jar=${coreFixtureFiles.asPath}",
                "-Dkettle.dataEnumSealedFixture.jar=${dataEnumSealedFixtureFiles.asPath}",
                "-Dkettle.nestedClassifierFixture.jar=${nestedClassifierFixtureFiles.asPath}",
                "-Dkettle.reachFixture.jar=${reachFixtureFiles.asPath}",
                "-Dkettle.dataObjectFixture.jar=${dataObjectFixtureFiles.asPath}",
                "-Dkettle.companionFixture.jar=${companionFixtureFiles.asPath}",
                "-Dkettle.actualTypeAliasFixture.jar=${actualTypeAliasFixtureFiles.asPath}",
                "-Dkettle.kmpVersionSkewProbe.jars=${kmpVersionSkewProbeFiles.asPath}",
            )
        },
    )
}
