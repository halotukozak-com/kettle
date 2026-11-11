package dev.kettle.metadata

import dev.kettle.util.ZipFile
import io.kotest.assertions.withClue
import io.kotest.matchers.nulls.shouldNotBeNull
import java.nio.file.Path

/**
 * Test-scope fixture plumbing: paths to the core-surface (`kettle.core.*`) and toy (`kettle.sample.*`)
 * fixture jars, plus small `ZipFile`-backed readers over the core fixture. Mirrors `MetadataFixtures.kt`'s
 * `PINNED_TOY_JAR` pattern.
 */

/** The core-surface plain-kotlinc fixture jar (`kettle.core.*`), reachable as `-Dkettle.coreFixture.jar`
 * (`kettle-metadata-frontend/build.gradle.kts`). */
val coreFixtureJar: Path = Path.of(
    withClue("system property kettle.coreFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts") {
        System.getProperty("kettle.coreFixture.jar").shouldNotBeNull()
    },
)

/** The toy fixture jar (`kettle.sample.*`), reachable as `-Dkettle.toyFixture.jar`. */
val toyFixtureJar: Path = Path.of(
    withClue("system property kettle.toyFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts") {
        System.getProperty("kettle.toyFixture.jar").shouldNotBeNull()
    },
)

/** The data/enum/sealed fixture jar (`kettle.dataenum.*`), reachable as
 * `-Dkettle.dataEnumSealedFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`). */
val dataEnumSealedFixtureJar: Path = Path.of(
    withClue(
        "system property kettle.dataEnumSealedFixture.jar is not set — " +
            "see kettle-metadata-frontend/build.gradle.kts",
    ) {
        System.getProperty("kettle.dataEnumSealedFixture.jar").shouldNotBeNull()
    },
)

/** The nested-classifier fixture jar (`kettle.nested.*`), reachable as
 * `-Dkettle.nestedClassifierFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`). */
val nestedClassifierFixtureJar: Path = Path.of(
    withClue(
        "system property kettle.nestedClassifierFixture.jar is not set — " +
            "see kettle-metadata-frontend/build.gradle.kts",
    ) {
        System.getProperty("kettle.nestedClassifierFixture.jar").shouldNotBeNull()
    },
)

/** The v1.1 fidelity-reach fixture jar (`kettle.reach.*`), reachable as `-Dkettle.reachFixture.jar`
 * (`kettle-metadata-frontend/build.gradle.kts`). Carries `GRepo<T>`/`AppliedIntRepo` -- the real,
 * classpath-resolved generic-interface-override shape this file's own boxing-detection tests need. */
val reachFixtureJar: Path = Path.of(
    withClue("system property kettle.reachFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts") {
        System.getProperty("kettle.reachFixture.jar").shouldNotBeNull()
    },
)

/** The pinned `kotlin-stdlib` jar this test JVM is already running against, derived from a stdlib class's own
 * code source — no new Gradle wiring needed (used by [dev.kettle.metadata.ClasspathIndexTest]'s cross-jar
 * resolution test). */
val kotlinStdlibJar: Path = Path.of(
    Unit::class.java.protectionDomain.codeSource.location
        .toURI(),
)

/** Reads one entry's raw bytes out of [coreFixtureJar], e.g. `"kettle/core/Point.class"`. */
fun coreEntry(name: String): ByteArray =
    withClue({ "no entry '$name' in $coreFixtureJar" }) {
        ZipFile(coreFixtureJar.toFile()).getBytes(name).shouldNotBeNull()
    }

/** Every `.class` entry name in [coreFixtureJar]. */
fun coreEntryNames() = ZipFile(coreFixtureJar.toFile()).use { zip ->
    zip.classFiles().names
}

/** Reads one entry's raw bytes out of [dataEnumSealedFixtureJar], e.g. `"kettle/dataenum/Money.class"`. */
fun dataEnumEntry(name: String): ByteArray =
    withClue({ "no entry '$name' in $dataEnumSealedFixtureJar" }) {
        ZipFile(dataEnumSealedFixtureJar.toFile()).getBytes(name).shouldNotBeNull()
    }

/** The companion-surface fixture jar (`kettle.companion.*`), reachable as
 * `-Dkettle.companionFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`). */
val companionFixtureJar: Path = Path.of(
    withClue(
        "system property kettle.companionFixture.jar is not set — " +
            "see kettle-metadata-frontend/build.gradle.kts",
    ) {
        System.getProperty("kettle.companionFixture.jar").shouldNotBeNull()
    },
)
