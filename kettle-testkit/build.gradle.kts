import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.time.Duration

plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
}

// INFRA-01: which Scala 3 version the acceptance oracle runs with.
// VERSCFG-01: the default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String =
    (findProperty("scalaTestVersion") as String?)
        ?: (findProperty("kettleScalaLatestVersion") as String?)
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

// Resolved independently of the test classpath so the oracle's Scala version is exactly
// scalaTestVersion and is not affected by the scala3-library tasty-query brings transitively.
val scalaOracle =
    configurations.create("scalaOracle") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

// The single pinned Kotlin version (gradle.properties), used to resolve a REAL kotlinc for the
// multiplatform actual-typealias fixture below -- never floated independently of that knob.
val kettlePinnedKotlinVersion: String =
    (findProperty("kettleKotlinVersion") as String?)
        ?: error("kettleKotlinVersion (gradle.properties) is not set")

// The two older real-kotlinc lines (gradle.properties) used by the version-skew fixture below -- never a
// hardcoded literal, mirroring kettlePinnedKotlinVersion's own pattern.
val kettleKotlinLine19Version: String =
    (findProperty("kettleKotlinLine19Version") as String?)
        ?: error("kettleKotlinLine19Version (gradle.properties) is not set")
val kettleKotlinLine20Version: String =
    (findProperty("kettleKotlinLine20Version") as String?)
        ?: error("kettleKotlinLine20Version (gradle.properties) is not set")

// Phase 19 / CSPIKE-01: the plain-kotlinc toy library the consumer-side spike points Kettle at. Its own
// source set so that "this build has no dev.kettle dependency" is grep-assertable in one place, and so
// it is compiled by the ordinary Kotlin Gradle Plugin — no Kettle compiler plugin is applied anywhere.
val toyFixture: SourceSet = sourceSets.create("toyFixture")

val toyFixtureJar =
    tasks.register<Jar>("toyFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc toy library (kettle.sample.*) the Phase 19 spike consumes."
        archiveClassifier.set("toy-fixture")
        from(toyFixture.output)
    }

val toyFixtureElements =
    configurations.create("toyFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(toyFixtureElements.name, toyFixtureJar)

// Phase 19 / CSPIKE-01 (Blocker B): the same toy sources stamped with an OLDER @Metadata version, so the
// version-skew matrix has a real backward-compat point rather than only a synthetic patch. The Kotlin
// COMPILER is unchanged (kettleKotlinVersion stays the single knob, VERSCFG-02) — only the metadata
// version it stamps is lowered.
val toyFixtureOld: SourceSet =
    sourceSets.create("toyFixtureOld") {
        kotlin.setSrcDirs(listOf("src/toyFixture/kotlin"))
    }

tasks.named<org.jetbrains.kotlin.gradle.tasks.KotlinCompile>("compileToyFixtureOldKotlin") {
    compilerOptions.freeCompilerArgs.add("-Xmetadata-version=2.0.0")
}

val toyFixtureOldJar =
    tasks.register<Jar>("toyFixtureOldJar") {
        group = "build"
        description = "The toy library stamped with an older @Metadata version (Blocker B skew matrix)."
        archiveClassifier.set("toy-fixture-old")
        from(toyFixtureOld.output)
    }

val toyFixtureOldElements =
    configurations.create("toyFixtureOldElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(toyFixtureOldElements.name, toyFixtureOldJar)

// Phase 20 / EXTRACT-01..03 + CPARITY-01: the CORE-SURFACE fixture. A second, PARALLEL plain-kotlinc
// library (package kettle.core, deliberately distinct from Phase 19's kettle.sample so both jars can sit
// on one classpath). Phase 19's toyFixture/toyFixtureOld are frozen evidence and are NOT edited.
val coreFixture: SourceSet = sourceSets.create("coreFixture")

val coreFixtureJar =
    tasks.register<Jar>("coreFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc core-surface fixture (kettle.core.*) Phase 20 consumes."
        archiveClassifier.set("core-fixture")
        from(coreFixture.output)
    }

val coreFixtureElements =
    configurations.create("coreFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(coreFixtureElements.name, coreFixtureJar)

// Phase 21 / CPARITY-02/03: the DATA/ENUM/SEALED fixture. A third, PARALLEL plain-kotlinc library
// (package kettle.dataenum, deliberately distinct from Phase 19's kettle.sample and Phase 20's
// kettle.core so all three fixture jars can coexist on one classpath). Phase 19/20's toyFixture/
// toyFixtureOld/coreFixture are frozen evidence and are NOT edited.
val dataEnumSealedFixture: SourceSet = sourceSets.create("dataEnumSealedFixture")

val dataEnumSealedFixtureJar =
    tasks.register<Jar>("dataEnumSealedFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc data/enum/sealed fixture (kettle.dataenum.*) Phase 21 consumes."
        archiveClassifier.set("data-enum-sealed-fixture")
        from(dataEnumSealedFixture.output)
    }

val dataEnumSealedFixtureElements =
    configurations.create("dataEnumSealedFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(dataEnumSealedFixtureElements.name, dataEnumSealedFixtureJar)

// Phase 22 / CPARITY-04: the EXTENSION-FUNCTION / CONTEXT-PARAMETER fixture. A fourth, PARALLEL
// plain-kotlinc library (package kettle.extctx, deliberately distinct from every prior fixture's package
// so all four fixture jars can coexist on one classpath). Phase 19/20/21's toyFixture/toyFixtureOld/
// coreFixture/dataEnumSealedFixture are frozen evidence and are NOT edited.
val extContextFixture: SourceSet = sourceSets.create("extContextFixture")

val extContextFixtureJar =
    tasks.register<Jar>("extContextFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc extension-function/context-parameter fixture (kettle.extctx.*) " +
                "Phase 22 consumes."
        archiveClassifier.set("ext-context-fixture")
        from(extContextFixture.output)
    }

val extContextFixtureElements =
    configurations.create("extContextFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(extContextFixtureElements.name, extContextFixtureJar)

// Phase 22 / DJAR-04 (signed-jar half): a fifth, PARALLEL plain-kotlinc library (package kettle.signed,
// distinct from every prior fixture package). Two artifacts are produced from it:
//  * signedFixtureJar         -- the ordinary UNSIGNED base jar (mirrors every other fixture's Jar task).
//  * signedFixtureSignedJar   -- a byte-authentic SIGNED copy, produced by the JDK's own keytool +
//                               jarsigner (never a hand-constructed .SF/.RSA -- 22-RESEARCH.md "Don't
//                               Hand-Roll"). This is the DJAR-04 fixture the assembler's new
//                               signature-stripping / manifest-regeneration logic runs against.
val signedFixture: SourceSet = sourceSets.create("signedFixture")

val signedFixtureJar =
    tasks.register<Jar>("signedFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc signed-jar fixture (kettle.signed.*) -- UNSIGNED base."
        archiveClassifier.set("signed-fixture")
        from(signedFixture.output)
    }

val signedFixtureElements =
    configurations.create("signedFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(signedFixtureElements.name, signedFixtureJar)

val jdkBin = "${System.getProperty("java.home")}/bin"
val signingKeystore = layout.buildDirectory.file("signing/kettle-test.jks")
val signedFixtureSignedJarFile = layout.buildDirectory.file("fixtures/signed-fixture-signed.jar")

// A throwaway self-signed keystore -- all values supplied as flags, zero interactive prompts. Regenerated
// from scratch each run (keytool -genkeypair fails if the alias already exists), never committed.
val generateSigningKeystore =
    tasks.register<Exec>("generateSigningKeystore") {
        group = "build"
        description = "Generates a throwaway self-signed RSA keystore for the DJAR-04 signed-jar fixture."
        val ks = signingKeystore.get().asFile
        outputs.file(ks)
        doFirst {
            ks.parentFile.mkdirs()
            ks.delete()
        }
        executable = "$jdkBin/keytool"
        args(
            "-genkeypair",
            "-alias", "kettle-test",
            "-keyalg", "RSA",
            "-keysize", "2048",
            "-validity", "3650",
            "-storepass", "kettletest",
            "-keypass", "kettletest",
            "-dname", "CN=Kettle Test, OU=Test, O=Test, L=Test, ST=Test, C=US",
            "-keystore", ks.absolutePath,
        )
    }

// Copies signedFixtureJar's output to a separate file and runs the REAL jarsigner against the COPY --
// the unsigned Jar task's own output file is never signed in place.
val signedFixtureSignedJar =
    tasks.register<Exec>("signedFixtureSignedJar") {
        group = "build"
        description = "Produces a byte-authentic self-signed copy of signedFixtureJar via the JDK's jarsigner."
        dependsOn(signedFixtureJar, generateSigningKeystore)
        val srcJar = signedFixtureJar.flatMap { it.archiveFile }
        inputs.file(srcJar)
        inputs.file(signingKeystore)
        val outFile = signedFixtureSignedJarFile.get().asFile
        // Captured at configuration time: reading the script-level `signingKeystore` from inside doFirst
        // drags the build-script object into the cached task state, which the configuration cache cannot
        // serialize. Same shape generateSigningKeystore above already uses for its own `ks`.
        val keystoreFile = signingKeystore.get().asFile
        outputs.file(outFile)
        executable = "$jdkBin/jarsigner"
        doFirst {
            outFile.parentFile.mkdirs()
            srcJar.get().asFile.copyTo(outFile, overwrite = true)
            setArgs(
                listOf(
                    "-keystore", keystoreFile.absolutePath,
                    "-storepass", "kettletest",
                    outFile.absolutePath,
                    "kettle-test",
                ),
            )
        }
    }

val signedFixtureSignedElements =
    configurations.create("signedFixtureSignedElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(signedFixtureSignedElements.name, signedFixtureSignedJarFile) {
    builtBy(signedFixtureSignedJar)
}

// Phase 22 / DJAR-04 (multi-release-jar half): a sixth, PARALLEL plain-kotlinc library (package
// kettle.mrjar, distinct from every prior fixture package). Two artifacts are produced from it:
//  * mrjarFixtureJar               -- the ordinary single-release base jar (mirrors every other fixture).
//  * mrjarFixtureMultiReleaseJar   -- the ACTUAL toy MRJAR (JEP 238): every base entry PLUS a
//                                    byte-for-byte, API-identical copy of kettle/mrjar/Coupon.class under
//                                    META-INF/versions/9/, and a manifest carrying `Multi-Release: true`.
//                                    This is the DJAR-04 fixture the assembler's new
//                                    MultiReleaseJarSupport.patchVersionedCopies logic runs against.
val mrjarFixture: SourceSet = sourceSets.create("mrjarFixture")

val mrjarFixtureJar =
    tasks.register<Jar>("mrjarFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc MRJAR fixture (kettle.mrjar.*) -- single-release base."
        archiveClassifier.set("mrjar-fixture")
        from(mrjarFixture.output)
    }

val mrjarFixtureMultiReleaseJar =
    tasks.register<Jar>("mrjarFixtureMultiReleaseJar") {
        group = "build"
        description =
            "Builds the toy MULTI-RELEASE jar (DJAR-04): every mrjarFixtureJar entry plus a byte-for-byte " +
                "API-identical copy of kettle/mrjar/Coupon.class under META-INF/versions/9/, Multi-Release: true."
        dependsOn(mrjarFixtureJar)
        archiveClassifier.set("mrjar-fixture-mr")
        manifest {
            attributes("Manifest-Version" to "1.0", "Multi-Release" to "true")
        }
        val baseJar = mrjarFixtureJar.flatMap { it.archiveFile }
        // Every base entry except the stub manifest the base Jar task wrote (this task writes its own).
        from(zipTree(baseJar)) {
            exclude("META-INF/MANIFEST.MF")
        }
        // The API-identical versioned copy: the SAME compiled Coupon.class bytes, at the versions/9 path.
        from(zipTree(baseJar)) {
            include("kettle/mrjar/Coupon.class")
            into("META-INF/versions/9")
        }
    }

val mrjarFixtureElements =
    configurations.create("mrjarFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(mrjarFixtureElements.name, mrjarFixtureMultiReleaseJar)

// Phase 24 / 24-01: the NESTED-CLASSIFIER fixture (kettle.nested.*, distinct from every prior fixture
// package). A nested sealed-subclass hierarchy (the Arrow Either/Ior shape), a nested class used as a
// declared supertype, and a monomorphic typealias to a nested type -- the three shapes that route through
// MetadataTypeMapper.classifierRef's dot-vs-`$` resolve call site (24-RESEARCH.md §5). Phase 19-23's fixture
// source sets are frozen evidence and are NOT edited.
val nestedClassifierFixture: SourceSet = sourceSets.create("nestedClassifierFixture")

val nestedClassifierFixtureJar =
    tasks.register<Jar>("nestedClassifierFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc nested-classifier fixture (kettle.nested.*) Phase 24 consumes."
        archiveClassifier.set("nested-classifier-fixture")
        from(nestedClassifierFixture.output)
    }

val nestedClassifierFixtureElements =
    configurations.create("nestedClassifierFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(nestedClassifierFixtureElements.name, nestedClassifierFixtureJar)

// Phase 24 / 24-02 (CVALID-01 headless Arrow gate): a resolvable, non-consumable configuration exposing
// the REAL published io.arrow-kt:arrow-core:2.2.3 jar (Gradle variant-selects arrow-core-jvm) plus its
// three sibling jars (arrow-atomic-jvm, arrow-annotations-jvm, arrow-exception-utils-jvm) and
// kotlin-stdlib (matching kettleKotlinVersion) as a resolved file list to :kettle-testkit:test -- nothing in this phase builds
// Arrow, this is a pure Maven-Central resolve (24-RESEARCH.md "Code Examples" > "Resolving the real Arrow
// jar into a test").
val arrowCoreProbe =
    configurations.create("arrowCoreProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }

// Phase 24 / 24-02: the arrowGlueFixture source set. A seventh, PARALLEL plain-kotlinc library (package
// com.example.arrowglue, distinct from every prior fixture package) providing the Main.scala-mirroring
// helper surface (parsePositive/lookupGreeting/noScores/oneScore/bothScores) over the REAL published Arrow
// jar -- the "consumed as a dependency" glue library, itself run through the derived-jar pipeline in
// ArrowConsumerProofTest. Phase 19-24-01's fixture source sets are frozen evidence and are NOT edited.
val arrowGlueFixture: SourceSet = sourceSets.create("arrowGlueFixture")

val arrowGlueFixtureJar =
    tasks.register<Jar>("arrowGlueFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc Arrow glue fixture (com.example.arrowglue.*) Phase 24 consumes."
        archiveClassifier.set("arrow-glue-fixture")
        from(arrowGlueFixture.output)
    }

val arrowGlueFixtureElements =
    configurations.create("arrowGlueFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(arrowGlueFixtureElements.name, arrowGlueFixtureJar)

// Phase 57 / 57-03 (DELIVER-02): the ZINC-BUMP fixture. Two PARALLEL plain-kotlinc source sets, same
// package (kettle.zincbump), built into two SEPARATE jars -- V1 and V2 differ in exactly one class
// (Greeting), letting the Zinc recompile-set probe publish them as com.example:kettle-zincbump-fixture:1.0
// and :1.1.
val zincBumpFixtureV1: SourceSet = sourceSets.create("zincBumpFixtureV1")

val zincBumpFixtureV1Jar =
    tasks.register<Jar>("zincBumpFixtureV1Jar") {
        group = "build"
        description = "Packages the zinc-bump fixture (kettle.zincbump.*), version 1 (before the bump)."
        archiveClassifier.set("zinc-bump-fixture-v1")
        from(zincBumpFixtureV1.output)
    }

val zincBumpFixtureV1Elements =
    configurations.create("zincBumpFixtureV1Elements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(zincBumpFixtureV1Elements.name, zincBumpFixtureV1Jar)

val zincBumpFixtureV2: SourceSet = sourceSets.create("zincBumpFixtureV2")

val zincBumpFixtureV2Jar =
    tasks.register<Jar>("zincBumpFixtureV2Jar") {
        group = "build"
        description = "Packages the zinc-bump fixture (kettle.zincbump.*), version 2 (after the bump)."
        archiveClassifier.set("zinc-bump-fixture-v2")
        from(zincBumpFixtureV2.output)
    }

val zincBumpFixtureV2Elements =
    configurations.create("zincBumpFixtureV2Elements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(zincBumpFixtureV2Elements.name, zincBumpFixtureV2Jar)

// A REAL kotlinc (kettlePinnedKotlinVersion), invoked in genuine multiplatform mode -- shared by the
// pinned-line version-skew build below and the actual-typealias multiplatform fixtures further down.
val kotlinPinnedCompiler =
    configurations.create("kotlinPinnedCompiler") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
val kotlinPinnedStdlib =
    configurations.create("kotlinPinnedStdlib") {
        isCanBeResolved = true
        isCanBeConsumed = false
        isTransitive = false
    }

// The version-skew fixture: a small, PARALLEL plain-kotlinc library (package kettle.skew, distinct from
// every prior fixture package). ONE pair of source trees (JVM + common), compiled to a jar by every
// Kotlin-matrix line's real kotlinc, out-of-process via JavaExec + K2JVMCompiler in -Xmulti-platform mode:
//  * skewFixtureKt24Jar -- the pinned line (kettleKotlinVersion), using kotlinPinnedCompiler/Stdlib.
//  * skewFixtureKt20Jar -- the kettleKotlinLine20Version line.
//  * skewFixtureKt19Jar -- the kettleKotlinLine19Version line.
// All three share the exact same sources and CLI shape; only the compiler/stdlib coordinates (and the
// derived -language-version/-api-version for the two older lines) differ. Every mv sits at or below the
// pinned reader ceiling, so readLenient reads all of them cleanly.

// Registers one real-kotlinc version-skew build: a JavaExec task invoking K2JVMCompiler directly against
// the shared common+platform skewFixture sources in multiplatform mode, and the resulting Jar + outgoing
// configuration. `label` names the tasks/configurations (e.g. "Kt19" -> skewFixtureKt19Classes); only
// locals captured here (never a script-level val or `project`) may be read from inside `doFirst`, or the
// configuration cache fails to serialize the task. `languageVersion` is null for the pinned line (compiler
// default, exactly what the old KGP build used) and the derived major.minor for the two older lines.
fun registerRealKotlincSkewBuild(
    label: String,
    compiler: Configuration,
    stdlib: Configuration,
    kotlinVersion: String,
    languageVersion: String?,
): TaskProvider<Jar> {
    val outDir = layout.buildDirectory.dir("skew-${label.lowercase()}/classes")
    val commonDir = file("src/skewFixture/common")
    val platformDir = file("src/skewFixture/kotlin")
    val stdlibFiles = files(stdlib)

    val classesTask =
        tasks.register<JavaExec>("skewFixture${label}Classes") {
            group = "build"
            description =
                "Compiles the kettle.skew.* sources with a REAL kotlinc $kotlinVersion (org.jetbrains.kotlin.cli." +
                    "jvm.K2JVMCompiler via JavaExec, -Xmulti-platform) -- one real-kotlinc line of the " +
                    "version-skew fixture."
            inputs.dir(commonDir).withPropertyName("skewCommonSources")
            inputs.dir(platformDir).withPropertyName("skewPlatformSources")
            inputs.files(compiler).withPropertyName("${label}Compiler")
            inputs.files(stdlib).withPropertyName("${label}Stdlib")
            outputs.dir(outDir).withPropertyName("skew${label}Classes")

            classpath(compiler)
            mainClass.set("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
            // An explicit, reasonable ceiling -- a hung second-kotlinc JavaExec must fail, not stall the build.
            timeout.set(Duration.ofSeconds(180))
            doFirst {
                val dir = outDir.get().asFile
                dir.deleteRecursively()
                dir.mkdirs()
                // Explicit FILE paths, not directories: -Xcommon-sources matches a source file by its exact
                // given path, and a directory argument re-expands to a canonicalized path that does not match.
                val commonFiles = commonDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
                val platformFiles = platformDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
                val languageVersionArgs = if (languageVersion != null) {
                    listOf("-language-version", languageVersion, "-api-version", languageVersion)
                } else {
                    emptyList()
                }
                setArgs(
                    listOf(
                        "-d", dir.absolutePath,
                        "-no-stdlib",
                        "-classpath", stdlibFiles.asPath,
                        "-jvm-target", "1.8",
                    ) + languageVersionArgs + listOf(
                        "-Xmulti-platform",
                        "-Xexpect-actual-classes",
                        "-Xcommon-sources=" + commonFiles.joinToString(",") { it.absolutePath },
                    ) + commonFiles.map { it.absolutePath } + platformFiles.map { it.absolutePath },
                )
            }
        }

    val jarTask =
        tasks.register<Jar>("skewFixture${label}Jar") {
            group = "build"
            description = "Packages the kettle.skew.* classes compiled by the REAL kotlinc $kotlinVersion."
            dependsOn(classesTask)
            archiveClassifier.set("skew-fixture-${label.lowercase()}")
            from(outDir)
        }

    val elements =
        configurations.create("skewFixture${label}Elements") {
            isCanBeConsumed = true
            isCanBeResolved = false
        }
    artifacts.add(elements.name, jarTask)

    return jarTask
}

// The REAL older-line kotlinc binaries and their matching stdlibs -- resolved from Maven Central, never
// built. The `Compiler` configuration carries K2JVMCompiler + everything it needs to run; the `Stdlib`
// configuration is the single matching-line stdlib jar fed to `-classpath` alongside `-no-stdlib`.
val kotlin19Compiler =
    configurations.create("kotlin19Compiler") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
val kotlin19Stdlib =
    configurations.create("kotlin19Stdlib") {
        isCanBeResolved = true
        isCanBeConsumed = false
        isTransitive = false
    }
val kotlin20Compiler =
    configurations.create("kotlin20Compiler") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
val kotlin20Stdlib =
    configurations.create("kotlin20Stdlib") {
        isCanBeResolved = true
        isCanBeConsumed = false
        isTransitive = false
    }

val skewFixtureKt24Jar =
    registerRealKotlincSkewBuild(
        "Kt24", kotlinPinnedCompiler, kotlinPinnedStdlib, kettlePinnedKotlinVersion,
        languageVersion = null,
    )
val skewFixtureKt19Jar =
    registerRealKotlincSkewBuild(
        "Kt19", kotlin19Compiler, kotlin19Stdlib, kettleKotlinLine19Version,
        languageVersion = kettleKotlinLine19Version.split('.').take(2).joinToString("."),
    )
val skewFixtureKt20Jar =
    registerRealKotlincSkewBuild(
        "Kt20", kotlin20Compiler, kotlin20Stdlib, kettleKotlinLine20Version,
        languageVersion = kettleKotlinLine20Version.split('.').take(2).joinToString("."),
    )

// Phase 24 / 24-05 (CPARITY-06, the XS-S v1.1 fidelity-reach batch): a ninth, PARALLEL plain-kotlinc
// library (package kettle.reach, distinct from every prior fixture package). Carries the XS-S v1.1
// fidelity surface -- nullable types / nullable-primitive boxing, monomorphic typealias (incl.
// alias-to-nested-type), interface delegation, class-member operators, delegated & mutable properties,
// companion factory methods, and default arguments -- as one plain jar layered onto the consumer path by
// FidelityReachProofTest (rung-3, both legs) + FidelityReachDifferentialTest (IR-oracle equivalence).
// Phase 19-24-04's fixture source sets are frozen evidence and are NOT edited.
val reachFixture: SourceSet = sourceSets.create("reachFixture")

val reachFixtureJar =
    tasks.register<Jar>("reachFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc v1.1 fidelity-reach fixture (kettle.reach.*) Phase 24-05 consumes."
        archiveClassifier.set("reach-fixture")
        from(reachFixture.output)
    }

val reachFixtureElements =
    configurations.create("reachFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(reachFixtureElements.name, reachFixtureJar)

// Phase 30 / 30-01 (CORRUPT-01): an ELEVENTH, PARALLEL plain-kotlinc fixture (package kettle.corrupt,
// distinct from every prior fixture package) carrying the MINIMAL synthetic reproduction of
// 30-RESEARCH.md's root-caused shape: an abstract class with NO companion object and NO sibling
// top-level declaration in the same file, so its pickled PACKAGE node ends on the class TYPEDEF's own
// ABSTRACT modifier byte, which then becomes the literal last byte of the whole .tasty file (the exact
// condition dotc's TreeUnpickler.readModifiers ABSTRACT-case one-byte lookahead reads past).
// Phases 19-24's fixture source sets are frozen evidence and are NOT edited.
val corruptFixture: SourceSet = sourceSets.create("corruptFixture")

val corruptFixtureJar =
    tasks.register<Jar>("corruptFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc ABSTRACT-tag-terminated fixture (kettle.corrupt.*) Phase 30 consumes."
        archiveClassifier.set("corrupt-fixture")
        from(corruptFixture.output)
    }

val corruptFixtureElements =
    configurations.create("corruptFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(corruptFixtureElements.name, corruptFixtureJar)

// Phase 31 / 31-01 (DATAOBJ-01): a TWELFTH, PARALLEL plain-kotlinc fixture (package kettle.dataobj,
// distinct from every prior fixture package) carrying the three real `data object` shapes 31-RESEARCH.md
// measured: a bare `data object`, a `sealed interface` with a TOP-LEVEL-SIBLING `data object` case, and a
// `sealed class` with `data object` cases nested in the class body (http4k's own BodyMode shape).
// Phases 19-24's and Phase 30's fixture source sets are frozen evidence and are NOT edited.
val dataObjectFixture: SourceSet = sourceSets.create("dataObjectFixture")

val dataObjectFixtureJar =
    tasks.register<Jar>("dataObjectFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc `data object` fixture (kettle.dataobj.*) Phase 31 consumes."
        archiveClassifier.set("data-object-fixture")
        from(dataObjectFixture.output)
    }

val dataObjectFixtureElements =
    configurations.create("dataObjectFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(dataObjectFixtureElements.name, dataObjectFixtureJar)

// Phase 38 / COMPANION-01+02: the companion-surface fixture (`kettle.companion.*`) — a @JvmField-hoisted
// companion constant and an @JvmName("create")-renamed `operator fun invoke`, each with its own
// non-diverging negative control. Same non-purity-scanned, plain-kotlinc shape as every fixture above.
val companionFixture: SourceSet = sourceSets.create("companionFixture")

val companionFixtureJar =
    tasks.register<Jar>("companionFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc companion-surface fixture (kettle.companion.*) Phase 38 consumes."
        archiveClassifier.set("companion-fixture")
        from(companionFixture.output)
    }

val companionFixtureElements =
    configurations.create("companionFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(companionFixtureElements.name, companionFixtureJar)

// Phase 39 / DEFAULTBRIDGE-01: the default-parameter-bridge fixture (`kettle.defaultbridge.*`) -- a real,
// kotlinc-compiled extension function with a trailing default parameter typed as an
// architecturally-unobtainable phantom marker (mirrors kotlinx-datetime's own `OverloadMarker` shape),
// plus a non-diverging non-extension negative control. Same non-purity-scanned, plain-kotlinc shape as
// every fixture above.
val defaultBridgeFixture: SourceSet = sourceSets.create("defaultBridgeFixture")

val defaultBridgeFixtureJar =
    tasks.register<Jar>("defaultBridgeFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc default-parameter-bridge fixture (kettle.defaultbridge.*) Phase 39 consumes."
        archiveClassifier.set("default-bridge-fixture")
        from(defaultBridgeFixture.output)
    }

val defaultBridgeFixtureElements =
    configurations.create("defaultBridgeFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(defaultBridgeFixtureElements.name, defaultBridgeFixtureJar)

// Phase 40 / VARARG-01: the generic-array vararg fixture (`kettle.vararg.*`) -- a real, kotlinc-compiled
// top-level ACC_VARARGS function over a concrete element type, one over a parametrized element type, a
// non-vararg Array<String> negative control, an array-free negative control, and a non-last vararg that
// must stay refused. Same non-purity-scanned, plain-kotlinc shape as every fixture above.
val varargFixture: SourceSet = sourceSets.create("varargFixture")

val varargFixtureJar =
    tasks.register<Jar>("varargFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc generic-array vararg fixture (kettle.vararg.*) Phase 40 consumes."
        archiveClassifier.set("vararg-fixture")
        from(varargFixture.output)
    }

val varargFixtureElements =
    configurations.create("varargFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(varargFixtureElements.name, varargFixtureJar)

// kotlinPinnedCompiler/kotlinPinnedStdlib are declared above the skew section now (the pinned-line skew jar
// also needs them, for its own real multiplatform kotlinc invocation).
val actualTypeAliasFixtureCommonDir = file("src/actualTypeAliasFixture/common")
val actualTypeAliasFixtureJvmDir = file("src/actualTypeAliasFixture/jvm")
val actualTypeAliasFixtureClassesDir = layout.buildDirectory.dir("actual-typealias/classes")

val actualTypeAliasFixtureClasses =
    tasks.register<JavaExec>("actualTypeAliasFixtureClasses") {
        group = "build"
        description =
            "Compiles the kettle.aliasfix.* sources with a REAL kotlinc in -Xmulti-platform mode " +
                "(actual typealias AtomicRef<T> = AtomicReference<T>)."
        val commonDir = actualTypeAliasFixtureCommonDir
        val jvmDir = actualTypeAliasFixtureJvmDir
        inputs.dir(commonDir).withPropertyName("actualTypeAliasFixtureCommonSources")
        inputs.dir(jvmDir).withPropertyName("actualTypeAliasFixtureJvmSources")
        inputs.files(kotlinPinnedCompiler).withPropertyName("kotlinPinnedCompiler")
        inputs.files(kotlinPinnedStdlib).withPropertyName("kotlinPinnedStdlib")
        val outDir = actualTypeAliasFixtureClassesDir
        val pinnedStdlib = files(kotlinPinnedStdlib)
        outputs.dir(outDir).withPropertyName("actualTypeAliasFixtureClasses")

        classpath(kotlinPinnedCompiler)
        mainClass.set("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
        timeout.set(Duration.ofSeconds(180))
        doFirst {
            val dir = outDir.get().asFile
            dir.deleteRecursively()
            dir.mkdirs()
            // Explicit FILE paths, not directories: -Xcommon-sources matches a source file by its exact
            // given path, and a directory argument re-expands to a canonicalized path that does not match.
            val commonFiles = commonDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            val jvmFiles = jvmDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            setArgs(
                listOf(
                    "-d", dir.absolutePath,
                    "-no-stdlib",
                    "-classpath", pinnedStdlib.asPath,
                    "-Xmulti-platform",
                    "-Xexpect-actual-classes",
                    "-Xcommon-sources=" + commonFiles.joinToString(",") { it.absolutePath },
                ) + commonFiles.map { it.absolutePath } + jvmFiles.map { it.absolutePath },
            )
        }
    }

val actualTypeAliasFixtureJar =
    tasks.register<Jar>("actualTypeAliasFixtureJar") {
        group = "build"
        description = "Packages the real multiplatform-compiled actual-typealias fixture (kettle.aliasfix.*)."
        dependsOn(actualTypeAliasFixtureClasses)
        archiveClassifier.set("actual-typealias-fixture")
        from(actualTypeAliasFixtureClassesDir)
    }

val actualTypeAliasFixtureElements =
    configurations.create("actualTypeAliasFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(actualTypeAliasFixtureElements.name, actualTypeAliasFixtureJar)

// A SECOND, PARALLEL real-multiplatform-kotlinc fixture (package kettle.monoalias, distinct from
// kettle.aliasfix above) carrying a MONOMORPHIC actual typealias on each of two expansion kinds: a JDK
// platform class (Lock = ReentrantLock) and a Kotlin-authored class in the same module (Clock = FixedClock).
// Reuses the kotlinPinnedCompiler/kotlinPinnedStdlib configurations declared above.
val actualMonoAliasFixtureCommonDir = file("src/actualMonoAliasFixture/common")
val actualMonoAliasFixtureJvmDir = file("src/actualMonoAliasFixture/jvm")
val actualMonoAliasFixtureClassesDir = layout.buildDirectory.dir("actual-mono-alias/classes")

val actualMonoAliasFixtureClasses =
    tasks.register<JavaExec>("actualMonoAliasFixtureClasses") {
        group = "build"
        description =
            "Compiles the kettle.monoalias.* sources with a real kotlinc in -Xmulti-platform mode " +
                "(monomorphic actual typealiases)."
        val commonDir = actualMonoAliasFixtureCommonDir
        val jvmDir = actualMonoAliasFixtureJvmDir
        inputs.dir(commonDir).withPropertyName("actualMonoAliasFixtureCommonSources")
        inputs.dir(jvmDir).withPropertyName("actualMonoAliasFixtureJvmSources")
        inputs.files(kotlinPinnedCompiler).withPropertyName("kotlinPinnedCompiler")
        inputs.files(kotlinPinnedStdlib).withPropertyName("kotlinPinnedStdlib")
        val outDir = actualMonoAliasFixtureClassesDir
        val pinnedStdlib = files(kotlinPinnedStdlib)
        outputs.dir(outDir).withPropertyName("actualMonoAliasFixtureClasses")

        classpath(kotlinPinnedCompiler)
        mainClass.set("org.jetbrains.kotlin.cli.jvm.K2JVMCompiler")
        timeout.set(Duration.ofSeconds(180))
        doFirst {
            val dir = outDir.get().asFile
            dir.deleteRecursively()
            dir.mkdirs()
            // Explicit FILE paths, not directories: -Xcommon-sources matches a source file by its exact
            // given path, and a directory argument re-expands to a canonicalized path that does not match.
            val commonFiles = commonDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            val jvmFiles = jvmDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
            setArgs(
                listOf(
                    "-d", dir.absolutePath,
                    "-no-stdlib",
                    "-classpath", pinnedStdlib.asPath,
                    "-Xmulti-platform",
                    "-Xexpect-actual-classes",
                    "-Xcommon-sources=" + commonFiles.joinToString(",") { it.absolutePath },
                ) + commonFiles.map { it.absolutePath } + jvmFiles.map { it.absolutePath },
            )
        }
    }

val actualMonoAliasFixtureJar =
    tasks.register<Jar>("actualMonoAliasFixtureJar") {
        group = "build"
        description = "Packages the real multiplatform-compiled monomorphic actual-typealias fixture (kettle.monoalias.*)."
        dependsOn(actualMonoAliasFixtureClasses)
        archiveClassifier.set("actual-mono-alias-fixture")
        from(actualMonoAliasFixtureClassesDir)
    }

// Phase 32 / 32-01 (BYTEARRAY-01, ABSTRACT-01): a THIRTEENTH, PARALLEL plain-kotlinc fixture (package
// kettle.requestbody, distinct from every prior fixture package) carrying BOTH of this phase's bugs'
// real triggering shapes: an overloaded String/ByteArray/IntArray `create(...)` cluster mirroring
// okhttp3.RequestBody.Companion's own 15-overload shape, a method-per-primitive-array-type cluster
// (32-RESEARCH.md Pitfall 3 -- all EIGHT types, not just ByteArray), and an abstract/open/final/property
// cluster mirroring okhttp3.RequestBody's own measured javap shape.
// Phases 19-24's, Phase 30's and Phase 31's fixture source sets are frozen evidence and are NOT edited.
val requestBodyFixture: SourceSet = sourceSets.create("requestBodyFixture")

val requestBodyFixtureJar =
    tasks.register<Jar>("requestBodyFixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc RequestBody-shaped fixture (kettle.requestbody.*) Phase 32 consumes."
        archiveClassifier.set("request-body-fixture")
        from(requestBodyFixture.output)
    }

val requestBodyFixtureElements =
    configurations.create("requestBodyFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(requestBodyFixtureElements.name, requestBodyFixtureJar)

// Phase 33 / 33-02 (MULTIFILE-01): a FOURTEENTH, PARALLEL plain-kotlinc fixture (package kettle.multifile,
// distinct from every prior fixture package) carrying this phase's real triggering shape: a two-part
// @JvmMultifileClass facade (@file:JvmName("Merged")) whose two parts declare the SAME top-level simple
// name `render`. Phases 19-24's, 30's, 31's and 32's fixture source sets are frozen evidence and are NOT
// edited -- in particular coreFixture's UtilsA.kt/UtilsB.kt, whose member names are disjoint and therefore
// do NOT reproduce the collision (33-RESEARCH.md Pitfall 2 / Open Question 3).
val multifileFixture: SourceSet = sourceSets.create("multifileFixture")

val multifileFixtureJar =
    tasks.register<Jar>("multifileFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc colliding multifile-facade fixture (kettle.multifile.*) Phase 33 consumes."
        archiveClassifier.set("multifile-fixture")
        from(multifileFixture.output)
    }

val multifileFixtureElements =
    configurations.create("multifileFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(multifileFixtureElements.name, multifileFixtureJar)

// Phase 34.1 / 34.1-01 (A1FIX-01): a FIFTEENTH, PARALLEL plain-kotlinc fixture (package kettle.a1,
// distinct from every prior fixture package) carrying BOTH triggering shapes of the "A1 tag-confusion
// family" (scala.MatchError: 162, APPLIEDtpt confused with APPLIEDtype/161). Phases 19-33's own fixture
// source sets are frozen evidence and are NOT edited -- in particular multifileFixture's own MergeA.kt/
// MergeB.kt pair stays byte-unchanged.
val a1Fixture: SourceSet = sourceSets.create("a1Fixture")

val a1FixtureJar =
    tasks.register<Jar>("a1FixtureJar") {
        group = "build"
        description = "Packages the plain-kotlinc A1 tag-confusion fixture (kettle.a1.*) Phase 34.1 consumes."
        archiveClassifier.set("a1-fixture")
        from(a1Fixture.output)
    }

val a1FixtureElements =
    configurations.create("a1FixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(a1FixtureElements.name, a1FixtureJar)

// Phase 31 / 31-01 (DATAOBJ-02): a resolvable, non-consumable configuration exposing the REAL published
// org.http4k:http4k-core:6.58.0.0 plus kotlin-stdlib (http4k-core's ONLY compile-scope POM dependency;
// dev.forkhandles:result4k/values4k are `provided`, NOT transitive -- 31-RESEARCH.md § Standard Stack).
// Nothing in this project builds http4k; this is a pure Maven-Central resolve. 6.58.0.0 is the exact
// version DATAOBJ-02 names; do NOT float it.
val http4kProbe =
    configurations.create("http4kProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }

// Phase 30 / 30-01 (CORRUPT-02): a resolvable, non-consumable configuration exposing the REAL published
// com.squareup.okhttp3:okhttp-jvm:5.5.0 jar plus its real transitive com.squareup.okio:okio-jvm and
// kotlin-stdlib, as a resolved file list to :kettle-testkit:test -- nothing in this project builds
// OkHttp, this is a pure Maven-Central resolve. Version 5.5.0 is the exact version 30-RESEARCH.md
// reproduced the crash against; do NOT float it.
val okhttpProbe =
    configurations.create("okhttpProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }

// Phase 33 / 33-01 (MULTIFILE-01/02): a resolvable, non-consumable configuration exposing the REAL
// published org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0 plus kotlin-stdlib (MEASURED: its POM's
// ONLY <dependency> is org.jetbrains.kotlin:kotlin-stdlib, compile scope -- no kotlinx-serialization).
// Nothing in this project builds kotlinx-datetime; this is a pure Maven-Central resolve. 0.8.0 is the
// exact version 33-RESEARCH.md reproduced the "Toplevel definition" collision against; do NOT float it.
val kotlinxDatetimeProbe =
    configurations.create("kotlinxDatetimeProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }

// Resolvable, non-consumable configurations exposing the REAL published
// org.jetbrains.kotlinx:atomicfu-jvm:0.33.0, org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0
// and io.ktor:ktor-client-core-jvm:3.6.0 jars plus kotlin-stdlib. Nothing in this project builds any of
// these; pure Maven-Central resolves, mirroring kotlinxDatetimeProbe exactly. These are the exact pinned
// versions each real library's own expect/actual surface was measured against -- do NOT float them.
val atomicfuProbe =
    configurations.create("atomicfuProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
val kotlinxSerializationCoreProbe =
    configurations.create("kotlinxSerializationCoreProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }
val ktorClientCoreProbe =
    configurations.create("ktorClientCoreProbe") {
        isCanBeResolved = true
        isCanBeConsumed = false
    }

dependencies {
    implementation(project(":kettle-model"))
    implementation(libs.tasty.query)
    implementation(libs.asm)

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    // Phase 21 / DataEnumSealedFixtureHygieneTest: ClassNode-level InnerClasses/SourceFile reads
    // (same asm-tree recipe kettle-metadata-frontend/src/main already uses).
    testImplementation(libs.asm.tree)
    // Phase 22 / ContextReceiverTypesMeasurementTest: reads the real compiled @Metadata off the
    // extContextFixture jar directly (kotlin-metadata-jvm, already the project's pinned reader elsewhere).
    testImplementation(libs.kotlin.metadata.jvm)

    // Phase 19 / CSPIKE-01 (TEST SCOPE ONLY): the throwaway derived-jar assembler composes the shipped
    // mapper + emitter + TastyAttributionPass. kettle-testkit's MAIN source set deliberately still
    // depends on neither — ConsumerJarOracle stays decoupled from whatever produced the derived jar.
    testImplementation(project(":kettle-mapper"))
    testImplementation(project(":kettle-tasty-emitter"))
    // Phase 30 / 30-01: dotty.tools.tasty.TastyReader/TastyFormat for DerivedTastyInspector's section
    // framing reads. kettle-tasty-emitter declares tasty-core `implementation`, so it is NOT visible
    // transitively -- declare it directly rather than weakening that module's own encapsulation.
    testImplementation(libs.tasty.core)

    // Phase 20 rung-3 proof (plan 20-06): drives the REAL front-end from kettle-testkit/src/test.
    testImplementation(project(":kettle-metadata-frontend"))

    // Phase 21 rung-3 proof (plan 21-04): drives the REAL production derived-jar assembler (21-03),
    // never a hand-built stand-in. No cycle: kettle-consumer/src/main never depends on kettle-testkit.
    testImplementation(project(":kettle-consumer"))

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    // The toy fixture is a plain Kotlin library: stdlib and nothing else. NO dev.kettle here, ever.
    "toyFixtureImplementation"(kotlin("stdlib"))
    "toyFixtureOldImplementation"(kotlin("stdlib"))
    "coreFixtureImplementation"(kotlin("stdlib"))
    "dataEnumSealedFixtureImplementation"(kotlin("stdlib"))
    "extContextFixtureImplementation"(kotlin("stdlib"))
    "signedFixtureImplementation"(kotlin("stdlib"))
    "mrjarFixtureImplementation"(kotlin("stdlib"))
    "nestedClassifierFixtureImplementation"(kotlin("stdlib"))
    "reachFixtureImplementation"(kotlin("stdlib"))
    "corruptFixtureImplementation"(kotlin("stdlib"))
    "dataObjectFixtureImplementation"(kotlin("stdlib"))
    "companionFixtureImplementation"(kotlin("stdlib"))
    "defaultBridgeFixtureImplementation"(kotlin("stdlib"))
    "varargFixtureImplementation"(kotlin("stdlib"))
    "requestBodyFixtureImplementation"(kotlin("stdlib"))
    "multifileFixtureImplementation"(kotlin("stdlib"))
    "a1FixtureImplementation"(kotlin("stdlib"))

    // The REAL older-line kotlinc binaries + their matching stdlibs (gradle.properties), resolved from
    // Maven Central, never built. K2JVMCompiler lives inside kotlin-compiler-embeddable; the Stdlib
    // configuration is the single matching-line stdlib jar fed to `-classpath` under `-no-stdlib`.
    "kotlin19Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine19Version")
    "kotlin19Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine19Version")
    "kotlin20Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine20Version")
    "kotlin20Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine20Version")

    // The pinned kotlinc ($kettlePinnedKotlinVersion) + matching stdlib, resolved from Maven Central,
    // for the real multiplatform actual-typealias fixture above.
    "kotlinPinnedCompiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettlePinnedKotlinVersion")
    "kotlinPinnedStdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettlePinnedKotlinVersion")

    // Phase 24 / 24-02: the REAL published Arrow jar, resolved (never built) for the headless Arrow gate.
    "arrowCoreProbe"("io.arrow-kt:arrow-core:2.2.3")
    // Phase 30 / 30-01: the REAL published OkHttp jar, resolved (never built) for CORRUPT-02's gate.
    "okhttpProbe"("com.squareup.okhttp3:okhttp-jvm:5.5.0")
    "okhttpProbe"(kotlin("stdlib"))
    // Phase 31 / 31-01: the REAL published http4k-core jar, resolved (never built) for DATAOBJ-02's gate.
    "http4kProbe"("org.http4k:http4k-core:6.58.0.0")
    "http4kProbe"(kotlin("stdlib"))
    // Phase 33 / 33-01: the REAL published kotlinx-datetime-jvm jar, resolved (never built), for
    // MULTIFILE-02's gate.
    "kotlinxDatetimeProbe"("org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0")
    "kotlinxDatetimeProbe"(kotlin("stdlib"))
    // The REAL published atomicfu/kotlinx-serialization-core/ktor-client-core jars, resolved (never
    // built), for a real-library consumer-path sweep.
    "atomicfuProbe"("org.jetbrains.kotlinx:atomicfu-jvm:0.33.0")
    "atomicfuProbe"(kotlin("stdlib"))
    "kotlinxSerializationCoreProbe"("org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0")
    "kotlinxSerializationCoreProbe"(kotlin("stdlib"))
    "ktorClientCoreProbe"("io.ktor:ktor-client-core-jvm:3.6.0")
    "ktorClientCoreProbe"(kotlin("stdlib"))
    // The glue fixture is a plain Kotlin library over real Arrow: stdlib + arrow-core, NO dev.kettle here.
    "arrowGlueFixtureImplementation"("io.arrow-kt:arrow-core:2.2.3")
    "arrowGlueFixtureImplementation"(kotlin("stdlib"))
    "zincBumpFixtureV1Implementation"(kotlin("stdlib"))
    "zincBumpFixtureV2Implementation"(kotlin("stdlib"))
}

tasks.test {
    useJUnitPlatform()
    // Context-reuse spike switch. Defaults keep the committed suite green and cheap: per-compile
    // ContextBase isolation (what ScalaOracle already does) and no benchmark. `providers.gradleProperty`
    // rather than `findProperty` so the value is a configuration-cache-safe value source.
    val contextReuseMode = providers.gradleProperty("kettleContextReuseMode").getOrElse("isolated")
    val contextReuseBench = providers.gradleProperty("kettleContextReuseBench").getOrElse("false")
    val contextReuseOut = layout.buildDirectory
        .file("reports/context-reuse/bench-$scalaTestVersion.txt")
        .get().asFile.absolutePath
    systemProperty("kettle.spike.contextReuse.mode", contextReuseMode)
    systemProperty("kettle.spike.contextReuse.bench", contextReuseBench)
    systemProperty("kettle.spike.contextReuse.out", contextReuseOut)
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    inputs.files(toyFixtureJar).withPropertyName("toyFixtureJar")
    inputs.files(coreFixtureJar).withPropertyName("coreFixtureJar")
    inputs.files(dataEnumSealedFixtureJar).withPropertyName("dataEnumSealedFixtureJar")
    inputs.files(extContextFixtureJar).withPropertyName("extContextFixtureJar")
    inputs.files(signedFixtureJar).withPropertyName("signedFixtureJar")
    inputs.files(signedFixtureSignedJar).withPropertyName("signedFixtureSignedJar")
    inputs.files(mrjarFixtureMultiReleaseJar).withPropertyName("mrjarFixtureMultiReleaseJar")
    inputs.files(nestedClassifierFixtureJar).withPropertyName("nestedClassifierFixtureJar")
    inputs.files(arrowCoreProbe).withPropertyName("arrowCoreProbeFiles")
    inputs.files(arrowGlueFixtureJar).withPropertyName("arrowGlueFixtureJar")
    inputs.files(skewFixtureKt24Jar).withPropertyName("skewFixtureKt24Jar")
    inputs.files(skewFixtureKt20Jar).withPropertyName("skewFixtureKt20Jar")
    inputs.files(skewFixtureKt19Jar).withPropertyName("skewFixtureKt19Jar")
    inputs.files(reachFixtureJar).withPropertyName("reachFixtureJar")
    inputs.files(corruptFixtureJar).withPropertyName("corruptFixtureJar")
    inputs.files(okhttpProbe).withPropertyName("okhttpProbeFiles")
    inputs.files(dataObjectFixtureJar).withPropertyName("dataObjectFixtureJar")
    inputs.files(companionFixtureJar).withPropertyName("companionFixtureJar")
    inputs.files(defaultBridgeFixtureJar).withPropertyName("defaultBridgeFixtureJar")
    inputs.files(varargFixtureJar).withPropertyName("varargFixtureJar")
    inputs.files(http4kProbe).withPropertyName("http4kProbeFiles")
    inputs.files(requestBodyFixtureJar).withPropertyName("requestBodyFixtureJar")
    inputs.files(kotlinxDatetimeProbe).withPropertyName("kotlinxDatetimeProbeFiles")
    inputs.files(multifileFixtureJar).withPropertyName("multifileFixtureJar")
    inputs.files(a1FixtureJar).withPropertyName("a1FixtureJar")
    inputs.files(actualTypeAliasFixtureJar).withPropertyName("actualTypeAliasFixtureJar")
    inputs.files(actualMonoAliasFixtureJar).withPropertyName("actualMonoAliasFixtureJar")
    inputs.files(atomicfuProbe).withPropertyName("atomicfuProbeFiles")
    inputs.files(kotlinxSerializationCoreProbe).withPropertyName("kotlinxSerializationCoreProbeFiles")
    inputs.files(ktorClientCoreProbe).withPropertyName("ktorClientCoreProbeFiles")
    // Everything the argument provider below needs, captured at configuration time. A
    // CommandLineArgumentProvider is part of the task state the configuration cache serializes: reading a
    // script-level val from inside it drags the build-script object along, and dereferencing `rootProject`
    // from inside it captures the live Project. Both were measured on this exact lambda (45-03-cc-problems
    // entries 8 and 9). Laziness is preserved where it mattered -- each fixture jar stays a
    // Provider<RegularFile> and each probe classpath stays a FileCollection, so nothing resolves here; only
    // the evidence directories, which are fixed paths, are flattened to Strings.
    val scalaOracleFiles = files(scalaOracle)
    val scalaOracleVersion = scalaTestVersion
    val toyFixtureJarFile = toyFixtureJar.flatMap { it.archiveFile }
    val coreFixtureJarFile = coreFixtureJar.flatMap { it.archiveFile }
    val dataEnumSealedFixtureJarFile = dataEnumSealedFixtureJar.flatMap { it.archiveFile }
    val extContextFixtureJarFile = extContextFixtureJar.flatMap { it.archiveFile }
    val signedFixtureJarFile = signedFixtureJar.flatMap { it.archiveFile }
    val signedFixtureSignedJarPath = signedFixtureSignedJarFile
    val mrjarFixtureMultiReleaseJarFile = mrjarFixtureMultiReleaseJar.flatMap { it.archiveFile }
    val nestedClassifierFixtureJarFile = nestedClassifierFixtureJar.flatMap { it.archiveFile }
    val arrowCoreProbeFiles = files(arrowCoreProbe)
    val arrowGlueFixtureJarFile = arrowGlueFixtureJar.flatMap { it.archiveFile }
    val skewFixtureKt24JarFile = skewFixtureKt24Jar.flatMap { it.archiveFile }
    val skewFixtureKt20JarFile = skewFixtureKt20Jar.flatMap { it.archiveFile }
    val skewFixtureKt19JarFile = skewFixtureKt19Jar.flatMap { it.archiveFile }
    val reachFixtureJarFile = reachFixtureJar.flatMap { it.archiveFile }
    val corruptFixtureJarFile = corruptFixtureJar.flatMap { it.archiveFile }
    val okhttpProbeFiles = files(okhttpProbe)
    val dataObjectFixtureJarFile = dataObjectFixtureJar.flatMap { it.archiveFile }
    val http4kProbeFiles = files(http4kProbe)
    val requestBodyFixtureJarFile = requestBodyFixtureJar.flatMap { it.archiveFile }
    val kotlinxDatetimeProbeFiles = files(kotlinxDatetimeProbe)
    val multifileFixtureJarFile = multifileFixtureJar.flatMap { it.archiveFile }
    val a1FixtureJarFile = a1FixtureJar.flatMap { it.archiveFile }
    val companionFixtureJarFile = companionFixtureJar.flatMap { it.archiveFile }
    val defaultBridgeFixtureJarFile = defaultBridgeFixtureJar.flatMap { it.archiveFile }
    val varargFixtureJarFile = varargFixtureJar.flatMap { it.archiveFile }
    val actualTypeAliasFixtureJarFile = actualTypeAliasFixtureJar.flatMap { it.archiveFile }
    val actualMonoAliasFixtureJarFile = actualMonoAliasFixtureJar.flatMap { it.archiveFile }
    val atomicfuProbeFiles = files(atomicfuProbe)
    val kotlinxSerializationCoreProbeFiles = files(kotlinxSerializationCoreProbe)
    val ktorClientCoreProbeFiles = files(ktorClientCoreProbe)
    val evidenceRoot = rootProject.layout.projectDirectory
    val corruptEvidencePath =
        evidenceRoot.dir(".planning/phases/30-corrupted-classfile-root-cause-fix/evidence").asFile.absolutePath
    val dataObjectEvidencePath =
        evidenceRoot.dir(".planning/phases/31-data-object-derivation/evidence").asFile.absolutePath
    val requestBodyEvidencePath =
        evidenceRoot.dir(".planning/phases/32-requestbody-fidelity-bytearray-abstract/evidence").asFile.absolutePath
    val multifileEvidencePath =
        evidenceRoot.dir(".planning/phases/33-multifile-class-facade-merging/evidence").asFile.absolutePath
    val a1EvidencePath =
        evidenceRoot.dir(".planning/phases/34.1-a1-tag-confusion-family-fix/evidence").asFile.absolutePath
    val companionEvidencePath =
        evidenceRoot.dir(".planning/phases/38-companion-surface-backing/evidence").asFile.absolutePath
    val defaultBridgeEvidencePath =
        evidenceRoot.dir(".planning/phases/39-default-parameter-bridge-exposure/evidence").asFile.absolutePath
    val varargEvidencePath =
        evidenceRoot.dir(".planning/phases/40-generic-array-vararg-support/evidence").asFile.absolutePath
    val queryFacadeEvidencePath =
        evidenceRoot.dir(".planning/phases/40.1-query-facade-supertype-fix/evidence").asFile.absolutePath
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.toyFixture.jar=${toyFixtureJarFile.get().asFile.absolutePath}",
                "-Dkettle.coreFixture.jar=${coreFixtureJarFile.get().asFile.absolutePath}",
                "-Dkettle.dataEnumSealedFixture.jar=" +
                    dataEnumSealedFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.extContextFixture.jar=" +
                    extContextFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.signedFixture.jar=" +
                    signedFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.signedFixture.signedJar.jar=" +
                    signedFixtureSignedJarPath.get().asFile.absolutePath,
                "-Dkettle.mrjarFixture.jar=" +
                    mrjarFixtureMultiReleaseJarFile.get().asFile.absolutePath,
                "-Dkettle.nestedClassifierFixture.jar=" +
                    nestedClassifierFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.arrowCore.files=${arrowCoreProbeFiles.asPath}",
                "-Dkettle.arrowGlueFixture.jar=" +
                    arrowGlueFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt24.jar=" +
                    skewFixtureKt24JarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt20.jar=" +
                    skewFixtureKt20JarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt19.jar=" +
                    skewFixtureKt19JarFile.get().asFile.absolutePath,
                "-Dkettle.reachFixture.jar=" +
                    reachFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.corruptFixture.jar=" +
                    corruptFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.okhttpJvm.files=${okhttpProbeFiles.asPath}",
                "-Dkettle.corruptEvidence.dir=$corruptEvidencePath",
                "-Dkettle.dataObjectFixture.jar=" +
                    dataObjectFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.http4kJvm.files=${http4kProbeFiles.asPath}",
                "-Dkettle.dataObjectEvidence.dir=$dataObjectEvidencePath",
                "-Dkettle.requestBodyFixture.jar=" +
                    requestBodyFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.requestBodyEvidence.dir=$requestBodyEvidencePath",
                "-Dkettle.kotlinxDatetimeJvm.files=${kotlinxDatetimeProbeFiles.asPath}",
                "-Dkettle.multifileEvidence.dir=$multifileEvidencePath",
                "-Dkettle.multifileFixture.jar=" +
                    multifileFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.a1Fixture.jar=" +
                    a1FixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.a1Evidence.dir=$a1EvidencePath",
                "-Dkettle.companionFixture.jar=" +
                    companionFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.companionEvidence.dir=$companionEvidencePath",
                "-Dkettle.defaultBridgeFixture.jar=" +
                    defaultBridgeFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.defaultBridgeEvidence.dir=$defaultBridgeEvidencePath",
                "-Dkettle.varargFixture.jar=" +
                    varargFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.varargEvidence.dir=$varargEvidencePath",
                "-Dkettle.actualTypeAliasFixture.jar=" +
                    actualTypeAliasFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.queryFacadeEvidence.dir=$queryFacadeEvidencePath",
                "-Dkettle.actualMonoAliasFixture.jar=" +
                    actualMonoAliasFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.atomicfuJvm.files=${atomicfuProbeFiles.asPath}",
                "-Dkettle.kotlinxSerializationCoreJvm.files=${kotlinxSerializationCoreProbeFiles.asPath}",
                "-Dkettle.ktorClientCoreJvm.files=${ktorClientCoreProbeFiles.asPath}",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
