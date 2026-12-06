plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    compilerOptions {
        // Experimental since Kotlin 2.4.0 (KEEP-0416) -- lets this module's own source use bracket-literal
        // [...] syntax for List/MutableList construction.
        freeCompilerArgs.add("-Xcollection-literals")
        freeCompilerArgs.add("-Xcompanion-blocks-and-extensions")
        // Experimental since Kotlin 2.3.0 -- warns on ignored results from must-use functions.
        // "full" marks every function in this module as must-use too, not only stdlib's own.
        freeCompilerArgs.add("-Xreturn-value-checker=full")
    }
    // PerUnitEmissionRobustnessTest drives kctfork's KotlinCompilation directly (bare
    // kotlinc, no Kettle plugin registrar); several of its properties (e.g. compilerPluginRegistrars)
    // are marked @ExperimentalCompilerApi by the Kotlin compiler itself. Only the test classpath carries the marker.
    target.compilations.named("test") {
        compileTaskProvider.configure {
            compilerOptions.optIn.add("org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
        }
    }
}

// Built on JDK 25, emitting Java 21 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(21) }

// kettle-consumer is the real, production home for the derived-jar assembler -- promoting the
// original throwaway `kettle-testkit/src/test/.../DerivedJarAssembler.kt` verbatim. It depends on
// kettle-metadata-frontend (unchanged) + kettle-mapper + kettle-tasty-emitter (both unchanged, reused
// as pure library dependencies) -- never on kettle-testkit, which would invert the dependency direction
// this module needs (kettle-testkit's OWN tests depend on kettle-consumer, not vice versa).
dependencies {
    implementation(project(":kettle-util"))
    implementation(project(":kettle-metadata-frontend"))
    implementation(project(":kettle-mapper"))
    implementation(project(":kettle-tasty-emitter"))
    // Per-unit emission runs on a bounded Dispatchers.Default view (DerivedJarAssembler).
    implementation(libs.kotlinx.coroutines.core.jvm)

    testImplementation(libs.junit.jupiter)
    testImplementation(libs.kotest.assertions.core)
    testImplementation(testFixtures(project(":kettle-util")))
    testImplementation(testFixtures(project(":kettle-consumer-support")))
    testImplementation(libs.kctfork.core)
    // PerUnitEmissionRobustnessTest forges one compiled unit's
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

// The data/enum/sealed fixture jar (kettle-testkit's consumable dataEnumSealedFixtureElements
// configuration), the SAME non-purity-scanned fixture-jar-as-FILE shape kettle-metadata-frontend
// already uses. No cycle: kettle-testkit's own TEST code depends on kettle-consumer, exactly the
// arrangement kettle-metadata-frontend and kettle-testkit already have.
val dataEnumSealedFixture = detachedJarProbe("dataEnumSealedFixture")

dependencies {
    add(
        "dataEnumSealedFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "dataEnumSealedFixtureElements")),
    )
}

// A SECOND resolvable/non-consumable/non-transitive configuration, mirroring dataEnumSealedFixture
// above, pointing at kettle-testkit's extContextFixtureElements. Added ALONGSIDE the existing
// dataEnumSealedFixture configuration, never replacing it.
val extContextFixture = detachedJarProbe("extContextFixture")

dependencies {
    add(
        "extContextFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "extContextFixtureElements")),
    )
}

// A THIRD resolvable/non-consumable/non-transitive configuration, mirroring the two above, pointing
// at kettle-testkit's signedFixtureSignedElements (the real jarsigner-produced signed jar). Added
// ALONGSIDE the existing configurations, never replacing them.
val signedFixture = detachedJarProbe("signedFixture")

dependencies {
    add(
        "signedFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "signedFixtureSignedElements")),
    )
}

// A FOURTH resolvable/non-consumable/non-transitive configuration, mirroring the three above,
// pointing at kettle-testkit's mrjarFixtureElements (the toy multi-release jar). Added ALONGSIDE the
// existing configurations, never replacing them.
val mrjarFixture = detachedJarProbe("mrjarFixture")

dependencies {
    add(
        "mrjarFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "mrjarFixtureElements")),
    )
}

// A FIFTH resolvable/non-consumable/non-transitive configuration, mirroring the four above,
// pointing at kettle-testkit's plainOnlyFixtureElements (the genuinely all-plain fixture). Added
// ALONGSIDE the existing configurations, never replacing them.
val plainOnlyFixture = detachedJarProbe("plainOnlyFixture")

dependencies {
    add(
        "plainOnlyFixture",
        project(mapOf("path" to ":kettle-testkit", "configuration" to "plainOnlyFixtureElements")),
    )
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "4g" // kctfork runs a full kotlinc in-process
    inputs.files(dataEnumSealedFixture).withPropertyName("dataEnumSealedFixtureJar")
    inputs.files(extContextFixture).withPropertyName("extContextFixtureJar")
    inputs.files(signedFixture).withPropertyName("signedFixtureSignedJar")
    inputs.files(mrjarFixture).withPropertyName("mrjarFixtureMultiReleaseJar")
    inputs.files(plainOnlyFixture).withPropertyName("plainOnlyFixtureJar")
    // Captured at configuration time as FileCollections: a CommandLineArgumentProvider is part of the task
    // state the configuration cache serializes, and reading script-level vals from inside it drags the
    // build-script object along (and a raw Configuration is itself unserializable). Every `.asPath` below
    // still resolves at execution time, exactly as before.
    val dataEnumSealedFixtureFiles = files(dataEnumSealedFixture)
    val extContextFixtureFiles = files(extContextFixture)
    val signedFixtureFiles = files(signedFixture)
    val mrjarFixtureFiles = files(mrjarFixture)
    val plainOnlyFixtureFiles = files(plainOnlyFixture)
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.dataEnumSealedFixture.jar=${dataEnumSealedFixtureFiles.asPath}",
                "-Dkettle.extContextFixture.jar=${extContextFixtureFiles.asPath}",
                "-Dkettle.signedFixture.signedJar.jar=${signedFixtureFiles.asPath}",
                "-Dkettle.mrjarFixture.jar=${mrjarFixtureFiles.asPath}",
                "-Dkettle.plainOnlyFixture.jar=${plainOnlyFixtureFiles.asPath}",
            )
        },
    )
}

// kettle-consumer is the HEADLESS derived-jar pipeline. It must never gain an org.gradle-owned
// dependency -- the moment it does, a pipeline bug and a delivery (Gradle plugin) bug stop being
// separable failure domains. This mirrors :kettle-model's checkModelPurity and
// :kettle-metadata-frontend's checkFrontendPurity: the same four-classpath artifact-filename scan, with a
// denylist keyed on org.gradle's own artifact naming instead of the Kotlin-compiler / Scala one.
//
// The first three substrings are CONFIRMED (measured) to match the real Gradle 9.6.1 API
// artifact filenames on :kettle-gradle-plugin's own resolved testCompileClasspath
// (gradle-api-9.6.1.jar, gradle-test-kit-9.6.1.jar, gradle-installation-beacon-9.6.1.jar) -- so this is a
// gate that genuinely can fire, not a guess that never matches anything. The last two are defensive
// entries for the "consumer depends on a published org.gradle:* module" shape (gradle-core-api-*.jar,
// gradle-base-services-*.jar) which does not occur on this project today.
val forbiddenConsumerArtifacts = listOf(
    "gradle-api-",
    "gradle-test-kit-",
    "gradle-installation-beacon-",
    "gradle-core-api-",
    "gradle-base-services-",
)

val checkConsumerPurity = registerPurityGate(
    taskName = "checkConsumerPurity",
    moduleName = ":kettle-consumer",
    kind = "org.gradle",
    forbidden = forbiddenConsumerArtifacts,
)

tasks.named("check") {
    dependsOn(checkConsumerPurity)
}
