plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        // ROBUST-01: PerUnitEmissionRobustnessTest drives kctfork's KotlinCompilation directly (bare
        // kotlinc, no Kettle plugin registrar); several of its properties (e.g. compilerPluginRegistrars)
        // are marked @ExperimentalCompilerApi by the Kotlin compiler itself, exactly the same opt-in
        // kettle-compiler-plugin/build.gradle.kts already carries for the same reason.
        freeCompilerArgs.add("-opt-in=org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
    }
}

// Phase 21 / DJAR-01: kettle-consumer is the real, production home for the derived-jar assembler --
// promoting Phase 19/20's throwaway `kettle-testkit/src/test/.../DerivedJarAssembler.kt` verbatim.
// It depends on kettle-metadata-frontend (Phase 20, unchanged) + kettle-mapper + kettle-tasty-emitter
// (both unchanged, reused as pure library dependencies) -- never on kettle-testkit, which would invert the
// dependency direction 21-04 needs (kettle-testkit's OWN tests depend on kettle-consumer, not vice versa).
dependencies {
    implementation(project(":kettle-util"))
    implementation(project(":kettle-metadata-frontend"))
    implementation(project(":kettle-mapper"))
    implementation(project(":kettle-tasty-emitter"))

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kctfork.core)
    // ROBUST-01 (36-01 Task 2 re-scope): PerUnitEmissionRobustnessTest forges one compiled unit's
    // @kotlin.Metadata annotation (via kotlin-metadata-jvm's KmClass read/mutate/write round trip, over an
    // ASM-read/rewritten AnnotationNode) to inject a synthetic, dangling type-parameter-id bound -- a
    // deliberately malformed but structurally valid TEST fixture, not a hook into any src/main file. Both
    // are already `implementation`-scoped transitive deps of :kettle-metadata-frontend (its own
    // build.gradle.kts) but that scope does not leak to a consumer's compile classpath, hence test-scoped
    // here too.
    testImplementation(libs.kotlin.metadata.jvm)
    testImplementation(libs.asm)
    testImplementation(libs.asm.tree)
    testRuntimeOnly(libs.junit.platform.launcher)
}

// Phase 21 / CPARITY-02/03: the data/enum/sealed fixture jar (kettle-testkit's consumable
// dataEnumSealedFixtureElements configuration), the SAME non-purity-scanned fixture-jar-as-FILE shape
// kettle-metadata-frontend already uses. No cycle: kettle-testkit's own TEST code depends on
// kettle-consumer only from 21-04 onward, exactly the arrangement kettle-metadata-frontend and
// kettle-testkit already have since Phase 20.
val dataEnumSealedFixture =
    configurations.create("dataEnumSealedFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    add(
        "dataEnumSealedFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "dataEnumSealedFixtureElements")),
    )
}

// Phase 22 / CPARITY-04: a SECOND resolvable/non-consumable/non-transitive configuration, mirroring
// dataEnumSealedFixture above, pointing at kettle-testkit's new extContextFixtureElements. Added
// ALONGSIDE the existing dataEnumSealedFixture configuration, never replacing it.
val extContextFixture =
    configurations.create("extContextFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    add(
        "extContextFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "extContextFixtureElements")),
    )
}

// Phase 22 / DJAR-04: a THIRD resolvable/non-consumable/non-transitive configuration, mirroring the two
// above, pointing at kettle-testkit's new signedFixtureSignedElements (the real jarsigner-produced signed
// jar). Added ALONGSIDE the existing configurations, never replacing them.
val signedFixture =
    configurations.create("signedFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    add(
        "signedFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "signedFixtureSignedElements")),
    )
}

// Phase 22 / DJAR-04 (MRJAR half): a FOURTH resolvable/non-consumable/non-transitive configuration,
// mirroring the three above, pointing at kettle-testkit's new mrjarFixtureElements (the toy multi-release
// jar). Added ALONGSIDE the existing configurations, never replacing them.
val mrjarFixture =
    configurations.create("mrjarFixture") {
        isCanBeConsumed = false
        isCanBeResolved = true
        isTransitive = false
    }

dependencies {
    add(
        "mrjarFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "mrjarFixtureElements")),
    )
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "4g" // kctfork runs a full kotlinc in-process
    inputs.files(dataEnumSealedFixture).withPropertyName("dataEnumSealedFixtureJar")
    inputs.files(extContextFixture).withPropertyName("extContextFixtureJar")
    inputs.files(signedFixture).withPropertyName("signedFixtureSignedJar")
    inputs.files(mrjarFixture).withPropertyName("mrjarFixtureMultiReleaseJar")
    // Captured at configuration time as FileCollections: a CommandLineArgumentProvider is part of the task
    // state the configuration cache serializes, and reading script-level vals from inside it drags the
    // build-script object along (and a raw Configuration is itself unserializable). Every `.asPath` below
    // still resolves at execution time, exactly as before.
    val dataEnumSealedFixtureFiles = files(dataEnumSealedFixture)
    val extContextFixtureFiles = files(extContextFixture)
    val signedFixtureFiles = files(signedFixture)
    val mrjarFixtureFiles = files(mrjarFixture)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.dataEnumSealedFixture.jar=${dataEnumSealedFixtureFiles.asPath}",
                "-Dkettle.extContextFixture.jar=${extContextFixtureFiles.asPath}",
                "-Dkettle.signedFixture.signedJar.jar=${signedFixtureFiles.asPath}",
                "-Dkettle.mrjarFixture.jar=${mrjarFixtureFiles.asPath}",
            )
        },
    )
}

// Phase 23 / DELIVER-03: kettle-consumer is the HEADLESS derived-jar pipeline. It must never gain an
// org.gradle-owned dependency -- the moment it does, a pipeline bug and a delivery (Gradle plugin) bug
// stop being separable failure domains. This mirrors :kettle-model's checkModelPurity and
// :kettle-metadata-frontend's checkFrontendPurity: the same four-classpath artifact-filename scan, with a
// denylist keyed on org.gradle's own artifact naming instead of the Kotlin-compiler / Scala one.
//
// The first three substrings are CONFIRMED (measured 2026-09-06) to match the real Gradle 9.6.1 API
// artifact filenames on :kettle-gradle-plugin's own resolved testCompileClasspath
// (gradle-api-9.6.1.jar, gradle-test-kit-9.6.1.jar, gradle-installation-beacon-9.6.1.jar) -- so this is a
// gate that genuinely can fire, not a guess that never matches anything. The last two are defensive
// entries for the "consumer depends on a published org.gradle:* module" shape (gradle-core-api-*.jar,
// gradle-base-services-*.jar) which does not occur on this project today.
val forbiddenConsumerArtifacts =
    listOf(
        "gradle-api-",
        "gradle-test-kit-",
        "gradle-installation-beacon-",
        "gradle-core-api-",
        "gradle-base-services-",
    )

val checkConsumerPurity =
    tasks.register("checkConsumerPurity") {
        group = "verification"
        description = "Fails if :kettle-consumer resolves any org.gradle-owned artifact (DELIVER-03)."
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
        inputs.files(classpaths).withPropertyName("consumerClasspaths")
        // Captured at configuration time for the same reason `classpaths` is: a script-level val read from
        // inside doLast drags the build-script object into the cached task state, which the configuration
        // cache cannot serialize.
        val forbidden = forbiddenConsumerArtifacts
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
                    "DELIVER-03 violation: :kettle-consumer must have zero org.gradle dependencies, but resolved: $offenders",
                )
            }
        }
    }

tasks.named("check") {
    dependsOn(checkConsumerPurity)
}
