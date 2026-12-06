plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    compilerOptions {
        // Experimental since Kotlin 2.4.0 (KEEP-0416) -- lets this module's own source use
        // bracket-literal [...] syntax for List/MutableList construction.
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        // Experimental since Kotlin 2.3.0 -- warns on ignored results from must-use functions.
        // "full" marks every function in this module as must-use too, not only stdlib's own.
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
}

// Built on JDK 25, emitting Java 21 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

// SKELETON ONLY at the time this module was created. This module carries no @Metadata -> KModule
// extraction logic yet. It exists now so the module topology and its purity guard are settled and
// enforced before any front-end code is written.
dependencies {
    implementation(project(":kettle-model"))
    implementation(project(":kettle-util"))
    implementation(libs.kotlin.metadata.jvm)
    implementation(libs.asm)
    // src/main needs ClassNode/AnnotationNode/InnerClassNode (the same recipe MetadataFixtures.kt
    // already used in test scope) — promoted from testImplementation.
    implementation(libs.asm.tree)

    testImplementation(libs.junit.jupiter)
    testImplementation(testFixtures(project(":kettle-util")))
    testImplementation(libs.kotest.assertions.core)
    testImplementation(testFixtures(project(":kettle-model")))
    testRuntimeOnly(libs.junit.platform.launcher)

    testFixturesApi(libs.kotest.assertions.core)
    testFixturesApi(project(":kettle-model"))
}

// Test fixtures stay a build-internal source set: kettle-metadata-frontend's published artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

enableJUnit5ClassLevelParallelism()

// Cross-cutting rule: kettle-metadata-frontend reads compiled Kotlin STATICALLY. It must never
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

val checkFrontendPurity = registerPurityGate(
    taskName = "checkFrontendPurity",
    moduleName = ":kettle-metadata-frontend",
    kind = "compiler/Scala",
    forbidden = forbiddenFrontendArtifacts,
)

tasks.named("check") {
    dependsOn(checkFrontendPurity)
}

// The toy fixture jar, consumed as a FILE (a test input), never as a classpath entry — so it is
// outside checkFrontendPurity's four scanned classpaths by construction.
val toyFixture = detachedJarProbe("toyFixture")

// The older-metadata twin of toyFixture (kettle-testkit's toyFixtureOldElements), same
// non-purity-scanned shape.
val toyFixtureOld = detachedJarProbe("toyFixtureOld")

// The core-surface fixture jar (kettle-testkit's consumable core-fixture configuration), same
// non-purity-scanned shape as toyFixture above.
val coreFixture = detachedJarProbe("coreFixture")

// The data/enum/sealed fixture jar (kettle-testkit's consumable dataEnumSealedFixtureElements
// configuration), same non-purity-scanned shape as coreFixture above.
val dataEnumSealedFixture = detachedJarProbe("dataEnumSealedFixture")

// The nested-classifier fixture jar (kettle-testkit's consumable nestedClassifierFixtureElements
// configuration), same non-purity-scanned shape as coreFixture above.
val nestedClassifierFixture = detachedJarProbe("nestedClassifierFixture")

// The fidelity-reach fixture jar (kettle-testkit's consumable reachFixtureElements configuration),
// same non-purity-scanned shape as coreFixture above.
val reachFixture = detachedJarProbe("reachFixture")

// The `data object` fixture jar (kettle-testkit's consumable dataObjectFixtureElements
// configuration), same non-purity-scanned shape as coreFixture above.
val dataObjectFixture = detachedJarProbe("dataObjectFixture")

// The companion-surface fixture jar (kettle-testkit's consumable companionFixtureElements
// configuration), same non-purity-scanned shape as coreFixture above.
val companionFixture = detachedJarProbe("companionFixture")

// The real multiplatform-compiled actual-typealias fixture jar (kettle-testkit's consumable
// actualTypeAliasFixtureElements configuration), same non-purity-scanned shape as coreFixture above.
val actualTypeAliasFixture = detachedJarProbe("actualTypeAliasFixture")

// Current published KMP-library -jvm jars, read as files to pre-flight metadata-version skew.
val kmpVersionSkewProbe = detachedJarProbe("kmpVersionSkewProbe")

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

// A plain-kotlinc fixture compiled by this module itself (kettle.overridefixture.*): fresh abstract
// properties next to inherited-and-still-abstract ones, overriding Kotlin, Java and stdlib supertypes. Its
// classpaths are not among the four checkFrontendPurity scans, and the jar is read as a FILE in tests.
val overrideFixture: SourceSet = sourceSets.create("overrideFixture")

dependencies {
    "overrideFixtureImplementation"(kotlin("stdlib"))
}

val overrideFixtureJar =
    tasks.register<Jar>("overrideFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc property-override fixture (kettle.overridefixture.*)."
        archiveClassifier.set("override-fixture")
        from(overrideFixture.output)
    }

tasks.test {
    inputs.files(overrideFixtureJar).withPropertyName("overrideFixtureJar")
    val overrideFixtureJarFile = overrideFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf("-Dkettle.overrideFixture.jar=${overrideFixtureJarFile.get().asFile.absolutePath}")
        },
    )
}

// A plain-kotlinc fixture compiled by this module itself (kettle.collectionsupertype.*): interfaces
// extending List<E>/Set<E> with zero/one local member -- a regression fixture generalizing the
// unresolved-supertype-classifier fix beyond kotlinx-collections-immutable's own exercised
// MutableList/Collection/Map classifiers. Its classpaths are not among the four checkFrontendPurity scans,
// and the jar is read as a FILE in tests.
val collectionSupertypeFixture: SourceSet = sourceSets.create("collectionSupertypeFixture")

dependencies {
    "collectionSupertypeFixtureImplementation"(kotlin("stdlib"))
}

val collectionSupertypeFixtureJar =
    tasks.register<Jar>("collectionSupertypeFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc collection-supertype fixture (kettle.collectionsupertype.*)."
        archiveClassifier.set("collection-supertype-fixture")
        from(collectionSupertypeFixture.output)
    }

tasks.test {
    inputs.files(collectionSupertypeFixtureJar).withPropertyName("collectionSupertypeFixtureJar")
    val collectionSupertypeFixtureJarFile = collectionSupertypeFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.collectionSupertypeFixture.jar=" +
                    "${collectionSupertypeFixtureJarFile.get().asFile.absolutePath}",
            )
        },
    )
}

// A plain-kotlinc fixture compiled by this module itself (kettle.staticonly.*): objects/companions whose
// own members compile @JvmStatic-static-only, with zero instance-dispatchable twin at any arity -- a
// regression fixture generalizing the static-only-object runtime-backing fix beyond koin-core's own
// exercised KoinJavaComponent shape. Its classpaths are not among the four checkFrontendPurity scans, and
// the jar is read as a FILE in tests.
val staticOnlyObjectFixture: SourceSet = sourceSets.create("staticOnlyObjectFixture")

dependencies {
    "staticOnlyObjectFixtureImplementation"(kotlin("stdlib"))
}

val staticOnlyObjectFixtureJar =
    tasks.register<Jar>("staticOnlyObjectFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc static-only-object fixture (kettle.staticonly.*)."
        archiveClassifier.set("static-only-object-fixture")
        from(staticOnlyObjectFixture.output)
    }

tasks.test {
    inputs.files(staticOnlyObjectFixtureJar).withPropertyName("staticOnlyObjectFixtureJar")
    val staticOnlyObjectFixtureJarFile = staticOnlyObjectFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.staticOnlyObjectFixture.jar=" +
                    "${staticOnlyObjectFixtureJarFile.get().asFile.absolutePath}",
            )
        },
    )
}

// Two plain-kotlinc fixtures compiled by this module itself (kettle.objecttype.lib.* and
// kettle.objecttype.user.*): the library declares Kotlin objects, the user jar is compiled against it and
// mentions them as parameter, receiver, return and member types. Reading the user jar with and without the
// library on the classpath proves that an object defined in ANOTHER jar is recognised as an object. Both jars
// are read as FILES in tests.
val objectTypeLibFixture: SourceSet = sourceSets.create("objectTypeLibFixture")
val objectTypeUserFixture: SourceSet = sourceSets.create("objectTypeUserFixture")

dependencies {
    "objectTypeLibFixtureImplementation"(kotlin("stdlib"))
    "objectTypeUserFixtureImplementation"(kotlin("stdlib"))
    "objectTypeUserFixtureImplementation"(objectTypeLibFixture.output)
}

val objectTypeLibFixtureJar =
    tasks.register<Jar>("objectTypeLibFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc object library fixture (kettle.objecttype.lib.*)."
        archiveClassifier.set("object-type-lib-fixture")
        from(objectTypeLibFixture.output)
    }

val objectTypeUserFixtureJar =
    tasks.register<Jar>("objectTypeUserFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc object user fixture (kettle.objecttype.user.*)."
        archiveClassifier.set("object-type-user-fixture")
        from(objectTypeUserFixture.output)
    }

tasks.test {
    inputs.files(objectTypeLibFixtureJar).withPropertyName("objectTypeLibFixtureJar")
    inputs.files(objectTypeUserFixtureJar).withPropertyName("objectTypeUserFixtureJar")
    val objectTypeLibFixtureJarFile = objectTypeLibFixtureJar.flatMap { it.archiveFile }
    val objectTypeUserFixtureJarFile = objectTypeUserFixtureJar.flatMap { it.archiveFile }
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.objectTypeLibFixture.jar=${objectTypeLibFixtureJarFile.get().asFile.absolutePath}",
                "-Dkettle.objectTypeUserFixture.jar=${objectTypeUserFixtureJarFile.get().asFile.absolutePath}",
            )
        },
    )
}
