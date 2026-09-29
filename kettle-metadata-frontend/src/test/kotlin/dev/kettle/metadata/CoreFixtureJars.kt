package dev.kettle.metadata

import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Test-scope fixture plumbing: paths to the core-surface (`kettle.core.*`) and toy (`kettle.sample.*`)
 * fixture jars, plus small `ZipFile`-backed readers over the core fixture. Mirrors `MetadataFixtures.kt`'s
 * `PINNED_TOY_JAR` pattern.
 */

/** The core-surface plain-kotlinc fixture jar (`kettle.core.*`), reachable as `-Dkettle.coreFixture.jar`
 * (`kettle-metadata-frontend/build.gradle.kts`). */
val coreFixtureJar: Path = Path.of(
    System.getProperty("kettle.coreFixture.jar")
        ?: error(
            "system property kettle.coreFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts",
        ),
)

/** The toy fixture jar (`kettle.sample.*`), reachable as `-Dkettle.toyFixture.jar`. */
val toyFixtureJar: Path = Path.of(
    System.getProperty("kettle.toyFixture.jar")
        ?: error(
            "system property kettle.toyFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts",
        ),
)

/** The data/enum/sealed fixture jar (`kettle.dataenum.*`), reachable as
 * `-Dkettle.dataEnumSealedFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`). */
val dataEnumSealedFixtureJar: Path = Path.of(
    System.getProperty("kettle.dataEnumSealedFixture.jar")
        ?: error(
            "system property kettle.dataEnumSealedFixture.jar is not set — " +
                "see kettle-metadata-frontend/build.gradle.kts",
        ),
)

/** The nested-classifier fixture jar (`kettle.nested.*`), reachable as
 * `-Dkettle.nestedClassifierFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`). */
val nestedClassifierFixtureJar: Path = Path.of(
    System.getProperty("kettle.nestedClassifierFixture.jar")
        ?: error(
            "system property kettle.nestedClassifierFixture.jar is not set — " +
                "see kettle-metadata-frontend/build.gradle.kts",
        ),
)

/** The v1.1 fidelity-reach fixture jar (`kettle.reach.*`), reachable as `-Dkettle.reachFixture.jar`
 * (`kettle-metadata-frontend/build.gradle.kts`). Carries `GRepo<T>`/`AppliedIntRepo` -- the real,
 * classpath-resolved generic-interface-override shape this file's own boxing-detection tests need. */
val reachFixtureJar: Path = Path.of(
    System.getProperty("kettle.reachFixture.jar")
        ?: error(
            "system property kettle.reachFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts",
        ),
)

/** The pinned `kotlin-stdlib` jar this test JVM is already running against, derived from a stdlib class's own
 * code source — no new Gradle wiring needed (used by [dev.kettle.metadata.ClasspathIndexTest]'s cross-jar
 * resolution test). */
val kotlinStdlibJar: Path = Path.of(
    Unit::class.java.protectionDomain.codeSource.location
        .toURI(),
)

/** Reads one entry's raw bytes out of [coreFixtureJar], e.g. `"kettle/core/Point.class"`. */
fun coreEntry(name: String): ByteArray = ZipFile(coreFixtureJar.toFile()).use { zip ->
    val entry = zip.getEntry(name) ?: error("no entry '$name' in $coreFixtureJar")
    zip.getInputStream(entry).use { it.readBytes() }
}

/** Every `.class` entry name in [coreFixtureJar]. */
fun coreEntryNames(): List<String> = ZipFile(coreFixtureJar.toFile()).use { zip ->
    zip
        .entries()
        .asSequence()
        .filter { !it.isDirectory && it.name.endsWith(".class") }
        .map { it.name }
        .toList()
}

/** Reads one entry's raw bytes out of [dataEnumSealedFixtureJar], e.g. `"kettle/dataenum/Money.class"`. */
fun dataEnumEntry(name: String): ByteArray = ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
    val entry = zip.getEntry(name) ?: error("no entry '$name' in $dataEnumSealedFixtureJar")
    zip.getInputStream(entry).use { it.readBytes() }
}

/** Every `.class` entry name in [dataEnumSealedFixtureJar]. */
fun dataEnumEntryNames(): List<String> = ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
    zip
        .entries()
        .asSequence()
        .filter { !it.isDirectory && it.name.endsWith(".class") }
        .map { it.name }
        .toList()
}

/** The companion-surface fixture jar (`kettle.companion.*`), reachable as
 * `-Dkettle.companionFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`). */
val companionFixtureJar: Path = Path.of(
    System.getProperty("kettle.companionFixture.jar")
        ?: error(
            "system property kettle.companionFixture.jar is not set — " +
                "see kettle-metadata-frontend/build.gradle.kts",
        ),
)

/** Reads one entry's raw bytes out of [companionFixtureJar], e.g. `"kettle/companion/Signal.class"`. */
fun companionEntry(name: String): ByteArray = ZipFile(companionFixtureJar.toFile()).use { zip ->
    val entry = zip.getEntry(name) ?: error("no entry '$name' in $companionFixtureJar")
    zip.getInputStream(entry).use { it.readBytes() }
}
