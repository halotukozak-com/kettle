package dev.kettle.metadata

import java.nio.file.Path
import java.util.zip.ZipFile

/**
 * Phase 20 test-scope fixture plumbing: paths to the core-surface (`kettle.core.*`) and toy (`kettle.sample.*`)
 * fixture jars, plus small `ZipFile`-backed readers over the core fixture. Mirrors `MetadataFixtures.kt`'s
 * (Phase 19) `PINNED_TOY_JAR` pattern.
 */

/** The Phase-20 core-surface plain-kotlinc fixture jar (`kettle.core.*`), reachable as `-Dkettle.coreFixture.jar`
 * (`kettle-metadata-frontend/build.gradle.kts`, wired in plan 20-01). */
val coreFixtureJar: Path =
    Path.of(
        System.getProperty("kettle.coreFixture.jar")
            ?: error("system property kettle.coreFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts"),
    )

/** The Phase-19 toy fixture jar (`kettle.sample.*`), reachable as `-Dkettle.toyFixture.jar`. */
val toyFixtureJar: Path =
    Path.of(
        System.getProperty("kettle.toyFixture.jar")
            ?: error("system property kettle.toyFixture.jar is not set — see kettle-metadata-frontend/build.gradle.kts"),
    )

/** The Phase-21 data/enum/sealed fixture jar (`kettle.dataenum.*`), reachable as
 * `-Dkettle.dataEnumSealedFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`, wired in plan 21-01). */
val dataEnumSealedFixtureJar: Path =
    Path.of(
        System.getProperty("kettle.dataEnumSealedFixture.jar")
            ?: error(
                "system property kettle.dataEnumSealedFixture.jar is not set — " +
                    "see kettle-metadata-frontend/build.gradle.kts",
            ),
    )

/** The Phase-24 nested-classifier fixture jar (`kettle.nested.*`), reachable as
 * `-Dkettle.nestedClassifierFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`, wired in plan 24-01). */
val nestedClassifierFixtureJar: Path =
    Path.of(
        System.getProperty("kettle.nestedClassifierFixture.jar")
            ?: error(
                "system property kettle.nestedClassifierFixture.jar is not set — " +
                    "see kettle-metadata-frontend/build.gradle.kts",
            ),
    )

/** The pinned `kotlin-stdlib` jar this test JVM is already running against, derived from a stdlib class's own
 * code source — no new Gradle wiring needed (used by [dev.kettle.metadata.ClasspathIndexTest]'s cross-jar
 * resolution test). */
val kotlinStdlibJar: Path = Path.of(Unit::class.java.protectionDomain.codeSource.location.toURI())

/** Reads one entry's raw bytes out of [coreFixtureJar], e.g. `"kettle/core/Point.class"`. */
fun coreEntry(name: String): ByteArray =
    ZipFile(coreFixtureJar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: error("no entry '$name' in $coreFixtureJar")
        zip.getInputStream(entry).use { it.readBytes() }
    }

/** Every `.class` entry name in [coreFixtureJar]. */
fun coreEntryNames(): List<String> =
    ZipFile(coreFixtureJar.toFile()).use { zip ->
        zip.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".class") }.map { it.name }.toList()
    }

/** Reads one entry's raw bytes out of [dataEnumSealedFixtureJar], e.g. `"kettle/dataenum/Money.class"`. */
fun dataEnumEntry(name: String): ByteArray =
    ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: error("no entry '$name' in $dataEnumSealedFixtureJar")
        zip.getInputStream(entry).use { it.readBytes() }
    }

/** Every `.class` entry name in [dataEnumSealedFixtureJar]. */
fun dataEnumEntryNames(): List<String> =
    ZipFile(dataEnumSealedFixtureJar.toFile()).use { zip ->
        zip.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".class") }.map { it.name }.toList()
    }

/** The Phase-38 companion-surface fixture jar (`kettle.companion.*`), reachable as
 * `-Dkettle.companionFixture.jar` (`kettle-metadata-frontend/build.gradle.kts`, wired in plan 38-01). */
val companionFixtureJar: Path =
    Path.of(
        System.getProperty("kettle.companionFixture.jar")
            ?: error(
                "system property kettle.companionFixture.jar is not set — " +
                    "see kettle-metadata-frontend/build.gradle.kts",
            ),
    )

/** Reads one entry's raw bytes out of [companionFixtureJar], e.g. `"kettle/companion/Signal.class"`. */
fun companionEntry(name: String): ByteArray =
    ZipFile(companionFixtureJar.toFile()).use { zip ->
        val entry = zip.getEntry(name) ?: error("no entry '$name' in $companionFixtureJar")
        zip.getInputStream(entry).use { it.readBytes() }
    }
