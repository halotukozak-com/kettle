plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// Phase 21 / DJAR-01: kettle-consumer is the real, production home for the derived-jar assembler --
// promoting Phase 19/20's throwaway `kettle-testkit/src/test/.../DerivedJarAssembler.kt` verbatim.
// It depends on kettle-metadata-frontend (Phase 20, unchanged) + kettle-mapper + kettle-tasty-emitter
// (both unchanged, reused as pure library dependencies) -- never on kettle-testkit, which would invert the
// dependency direction 21-04 needs (kettle-testkit's OWN tests depend on kettle-consumer, not vice versa).
dependencies {
    implementation(project(":kettle-metadata-frontend"))
    implementation(project(":kettle-mapper"))
    implementation(project(":kettle-tasty-emitter"))

    testImplementation(libs.junit.jupiter)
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

tasks.test {
    useJUnitPlatform()
    inputs.files(dataEnumSealedFixture).withPropertyName("dataEnumSealedFixtureJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.dataEnumSealedFixture.jar=${dataEnumSealedFixture.asPath}",
            )
        },
    )
}
