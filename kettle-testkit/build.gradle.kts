import org.gradle.api.artifacts.result.ResolvedComponentResult
import org.gradle.api.artifacts.result.ResolvedDependencyResult
import org.gradle.api.artifacts.result.UnresolvedDependencyResult
import org.gradle.api.tasks.testing.logging.TestExceptionFormat
import java.time.Duration

plugins {
    id("org.jetbrains.kotlin.jvm")
    `java-test-fixtures`
}

kotlin {
    jvmToolchain(25)
    compilerOptions.jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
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

// Built on JDK 25, emitting Java 17 bytecode.
tasks.withType<JavaCompile>().configureEach { options.release.set(17) }

// Which Scala 3 version the acceptance oracle runs with. The default and both matrix legs live in
// gradle.properties (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides
// per invocation.
val scalaTestVersion: String =
    findTypedProperty<String>("scalaTestVersion")
        ?: findTypedProperty<String>("kettleScalaLatestVersion")
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

// Resolved independently of the test classpath so the oracle's Scala version is exactly
// scalaTestVersion and is not affected by the scala3-library tasty-query brings transitively.
val scalaOracle = resolvableProbe("scalaOracle")

// The one Arrow release (gradle.properties) every io.arrow-kt probe and fixture resolves, so no module
// is measured at a different release than another; -PkettleArrowRelease=<X> overrides per invocation.
val kettleArrowRelease: String =
    findTypedProperty<String>("kettleArrowRelease")
        ?: error("kettleArrowRelease (gradle.properties) is not set")

// The releases of the pre-existing real-library proofs (arrowCoreProbe, the glue fixture, arrowFxCoroutinesProbe).
val kettleArrowCoreProofRelease: String =
    findTypedProperty<String>("kettleArrowCoreProofRelease")
        ?: error("kettleArrowCoreProofRelease (gradle.properties) is not set")
val kettleArrowFxProofRelease: String =
    findTypedProperty<String>("kettleArrowFxProofRelease")
        ?: error("kettleArrowFxProofRelease (gradle.properties) is not set")

// One resolvable probe per candidate line of arrow-census-modules.txt (the published jar, its transitive
// jars and kotlin-stdlib). The file is a configuration-cache input through providers.fileContents.
val arrowCensusModules: List<Pair<String, String>> =
    providers
        .fileContents(layout.projectDirectory.file("arrow-census-modules.txt"))
        .asText
        .get()
        .lineSequence()
        .map { it.trim().split(' ') }
        .filter { it.size == 3 && (it[2] == "candidate" || it[2] == "pending-decision" || it[2].startsWith("informational")) }
        .map { (artifact, packaging) -> artifact to packaging }
        .toList()

val arrowCensusProbes: Map<String, Configuration> =
    arrowCensusModules.associate { (artifact, _) -> artifact to resolvableProbe("arrowCensusProbe-$artifact") }

// A module whose class path does not resolve must reach the wiring test as a named failure instead of
// breaking the configuration cache or every other module: the files are a lenient view, and the
// resolution failures are reported next to them.
val arrowCensusFiles: Map<String, FileCollection> =
    arrowCensusProbes.mapValues { (_, probe) -> probe.incoming.artifactView { isLenient = true }.files }

val arrowCensusUnresolved: Map<String, Provider<String>> =
    arrowCensusProbes.mapValues { (_, probe) ->
        probe.incoming.resolutionResult.rootComponent.map { root ->
            val seen = mutableSetOf<ResolvedComponentResult>()
            val pending = ArrayDeque(listOf(root))
            val failures = mutableListOf<String>()
            while (pending.isNotEmpty()) {
                val component = pending.removeFirst()
                if (!seen.add(component)) continue
                for (dependency in component.dependencies) {
                    when (dependency) {
                        is UnresolvedDependencyResult ->
                            failures += "${dependency.attempted}: ${dependency.failure.message?.lineSequence()?.first()}"
                        is ResolvedDependencyResult -> pending.addLast(dependency.selected)
                    }
                }
            }
            failures.joinToString(" | ")
        }
    }

// The single pinned Kotlin version (gradle.properties), used to resolve a REAL kotlinc for the
// multiplatform actual-typealias fixture below -- never floated independently of that knob.
val kettlePinnedKotlinVersion: String =
    findTypedProperty<String>("kettleKotlinVersion")
        ?: error("kettleKotlinVersion (gradle.properties) is not set")

// The older real-kotlinc lines (gradle.properties) used by the version-skew fixture below -- never a
// hardcoded literal, mirroring kettlePinnedKotlinVersion's own pattern.
val kettleKotlinLine19Version: String =
    findTypedProperty<String>("kettleKotlinLine19Version")
        ?: error("kettleKotlinLine19Version (gradle.properties) is not set")
val kettleKotlinLine20Version: String =
    findTypedProperty<String>("kettleKotlinLine20Version")
        ?: error("kettleKotlinLine20Version (gradle.properties) is not set")
val kettleKotlinLine22Version: String =
    findTypedProperty<String>("kettleKotlinLine22Version")
        ?: error("kettleKotlinLine22Version (gradle.properties) is not set")
val kettleKotlinLine23Version: String =
    findTypedProperty<String>("kettleKotlinLine23Version")
        ?: error("kettleKotlinLine23Version (gradle.properties) is not set")
val kettleKotlinLine24Version: String =
    findTypedProperty<String>("kettleKotlinLine24Version")
        ?: error("kettleKotlinLine24Version (gradle.properties) is not set")
val kettleKotlinLine21Version: String =
    findTypedProperty<String>("kettleKotlinLine21Version")
        ?: error("kettleKotlinLine21Version (gradle.properties) is not set")

// Libraries a published module needs at run time but its POM does not declare (the host supplies them):
// without them the probe would count a missing class path entry as a Kettle gap.
val arrowCensusExtraDependencies: Map<String, List<String>> =
    mapOf(
        "arrow-core-retrofit" to listOf("com.squareup.retrofit2:retrofit:3.0.0"),
        "arrow-optics-compiler-plugin" to listOf("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine24Version"),
    )

// The plain-kotlinc toy library the consumer-side spike points Kettle at. Its own
// source set so that "this build has no com.halotukozak dependency" is grep-assertable in one place, and so
// it is compiled by the ordinary Kotlin Gradle Plugin — no Kettle compiler plugin is applied anywhere.
val toyFixture: SourceSet = sourceSets.create("toyFixture")

val toyFixtureJar = tasks.register<Jar>("toyFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc toy library (kettle.sample.*) the consumer-side spike consumes."
    archiveClassifier.set("toy-fixture")
    from(toyFixture.output)
}

val toyFixtureElements = configurations.create("toyFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(toyFixtureElements.name, toyFixtureJar)

// The same toy sources stamped with an OLDER @Metadata version, so the version-skew matrix has a real
// backward-compat point rather than only a synthetic patch. The Kotlin COMPILER is unchanged
// (kettleKotlinVersion stays the single knob) — only the metadata version it stamps is lowered.
val toyFixtureOld: SourceSet = sourceSets.create("toyFixtureOld") {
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

val toyFixtureOldElements = configurations.create("toyFixtureOldElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(toyFixtureOldElements.name, toyFixtureOldJar)

// The CORE-SURFACE fixture. A second, PARALLEL plain-kotlinc
// library (package kettle.core, deliberately distinct from toyFixture's kettle.sample so both jars can sit
// on one classpath). toyFixture/toyFixtureOld are frozen evidence and are NOT edited.
val coreFixture: SourceSet = sourceSets.create("coreFixture")

val coreFixtureJar = tasks.register<Jar>("coreFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc core-surface fixture (kettle.core.*)."
    archiveClassifier.set("core-fixture")
    from(coreFixture.output)
}

val coreFixtureElements = configurations.create("coreFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(coreFixtureElements.name, coreFixtureJar)

// The DATA/ENUM/SEALED fixture. A third, PARALLEL plain-kotlinc library
// (package kettle.dataenum, deliberately distinct from toyFixture's kettle.sample and coreFixture's
// kettle.core so all three fixture jars can coexist on one classpath). toyFixture/
// toyFixtureOld/coreFixture are frozen evidence and are NOT edited.
val dataEnumSealedFixture: SourceSet = sourceSets.create("dataEnumSealedFixture")

val dataEnumSealedFixtureJar = tasks.register<Jar>("dataEnumSealedFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc data/enum/sealed fixture (kettle.dataenum.*)."
    archiveClassifier.set("data-enum-sealed-fixture")
    from(dataEnumSealedFixture.output)
}

val dataEnumSealedFixtureElements = configurations.create("dataEnumSealedFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(dataEnumSealedFixtureElements.name, dataEnumSealedFixtureJar)

// The EXTENSION-FUNCTION / CONTEXT-PARAMETER fixture. A fourth, PARALLEL
// plain-kotlinc library (package kettle.extctx, deliberately distinct from every prior fixture's package
// so all four fixture jars can coexist on one classpath). toyFixture/toyFixtureOld/
// coreFixture/dataEnumSealedFixture are frozen evidence and are NOT edited.
val extContextFixture: SourceSet = sourceSets.create("extContextFixture")

val extContextFixtureJar = tasks.register<Jar>("extContextFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc extension-function/context-parameter fixture (kettle.extctx.*)."
    archiveClassifier.set("ext-context-fixture")
    from(extContextFixture.output)
}

val extContextFixtureElements = configurations.create("extContextFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(extContextFixtureElements.name, extContextFixtureJar)

// A fifth, PARALLEL plain-kotlinc library (package kettle.signed,
// distinct from every prior fixture package). Two artifacts are produced from it:
//  * signedFixtureJar         -- the ordinary UNSIGNED base jar (mirrors every other fixture's Jar task).
//  * signedFixtureSignedJar   -- a byte-authentic SIGNED copy, produced by the JDK's own keytool +
//                               jarsigner (never a hand-constructed .SF/.RSA). This is the fixture the
//                               assembler's signature-stripping / manifest-regeneration logic runs against.
val signedFixture: SourceSet = sourceSets.create("signedFixture")

val signedFixtureJar = tasks.register<Jar>("signedFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc signed-jar fixture (kettle.signed.*) -- UNSIGNED base."
    archiveClassifier.set("signed-fixture")
    from(signedFixture.output)
}

val signedFixtureElements = configurations.create("signedFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(signedFixtureElements.name, signedFixtureJar)

val jdkBin = "${System.getProperty("java.home")}/bin"
val signingKeystore = layout.buildDirectory.file("signing/kettle-test.jks")
val signedFixtureSignedJarFile = layout.buildDirectory.file("fixtures/signed-fixture-signed.jar")

// A throwaway self-signed keystore -- all values supplied as flags, zero interactive prompts. Regenerated
// from scratch each run (keytool -genkeypair fails if the alias already exists), never committed.
val generateSigningKeystore = tasks.register<Exec>("generateSigningKeystore") {
    group = "build"
    description = "Generates a throwaway self-signed RSA keystore for the signed-jar fixture."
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
val signedFixtureSignedJar = tasks.register<Exec>("signedFixtureSignedJar") {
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

val signedFixtureSignedElements = configurations.create("signedFixtureSignedElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(signedFixtureSignedElements.name, signedFixtureSignedJarFile) {
    builtBy(signedFixtureSignedJar)
}

// A sixth, PARALLEL plain-kotlinc library (package
// kettle.mrjar, distinct from every prior fixture package). Two artifacts are produced from it:
//  * mrjarFixtureJar               -- the ordinary single-release base jar (mirrors every other fixture).
//  * mrjarFixtureMultiReleaseJar   -- the ACTUAL toy MRJAR (JEP 238): every base entry PLUS a
//                                    byte-for-byte, API-identical copy of kettle/mrjar/Coupon.class under
//                                    META-INF/versions/9/, and a manifest carrying `Multi-Release: true`.
//                                    This is the fixture the assembler's
//                                    MultiReleaseJarSupport.patchVersionedCopies logic runs against.
val mrjarFixture: SourceSet = sourceSets.create("mrjarFixture")

val mrjarFixtureJar = tasks.register<Jar>("mrjarFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc MRJAR fixture (kettle.mrjar.*) -- single-release base."
    archiveClassifier.set("mrjar-fixture")
    from(mrjarFixture.output)
}

val mrjarFixtureMultiReleaseJar = tasks.register<Jar>("mrjarFixtureMultiReleaseJar") {
    group = "build"
    description =
        "Builds the toy MULTI-RELEASE jar: every mrjarFixtureJar entry plus a byte-for-byte " +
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

val mrjarFixtureElements = configurations.create("mrjarFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(mrjarFixtureElements.name, mrjarFixtureMultiReleaseJar)

// The NESTED-CLASSIFIER fixture (kettle.nested.*, distinct from every prior fixture
// package). A nested sealed-subclass hierarchy (the Arrow Either/Ior shape), a nested class used as a
// declared supertype, and a monomorphic typealias to a nested type -- the three shapes that route through
// MetadataTypeMapper.classifierRef's dot-vs-`$` resolve call site. Every prior fixture's
// source sets are frozen evidence and are NOT edited.
val nestedClassifierFixture: SourceSet = sourceSets.create("nestedClassifierFixture")

val nestedClassifierFixtureJar = tasks.register<Jar>("nestedClassifierFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc nested-classifier fixture (kettle.nested.*)."
    archiveClassifier.set("nested-classifier-fixture")
    from(nestedClassifierFixture.output)
}

val nestedClassifierFixtureElements = configurations.create("nestedClassifierFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(nestedClassifierFixtureElements.name, nestedClassifierFixtureJar)

// A resolvable, non-consumable configuration exposing
// the REAL published io.arrow-kt:arrow-core jar at kettleArrowCoreProofRelease (Gradle variant-selects arrow-core-jvm) plus its
// three sibling jars (arrow-atomic-jvm, arrow-annotations-jvm, arrow-exception-utils-jvm) and
// kotlin-stdlib (matching kettleKotlinVersion) as a resolved file list to :kettle-testkit:test -- this
// never builds Arrow, it is a pure Maven-Central resolve.
val arrowCoreProbe = resolvableProbe("arrowCoreProbe")

// The arrowGlueFixture source set. A seventh, PARALLEL plain-kotlinc library (package
// com.example.arrowglue, distinct from every prior fixture package) providing the Main.scala-mirroring
// helper surface (parsePositive/lookupGreeting/noScores/oneScore/bothScores) over the REAL published Arrow
// jar -- the "consumed as a dependency" glue library, itself run through the derived-jar pipeline in
// ArrowConsumerProofTest. Every prior fixture's source sets are frozen evidence and are NOT edited.
val arrowGlueFixture: SourceSet = sourceSets.create("arrowGlueFixture")

val arrowGlueFixtureJar = tasks.register<Jar>("arrowGlueFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc Arrow glue fixture (com.example.arrowglue.*)."
    archiveClassifier.set("arrow-glue-fixture")
    from(arrowGlueFixture.output)
}

val arrowGlueFixtureElements = configurations.create("arrowGlueFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(arrowGlueFixtureElements.name, arrowGlueFixtureJar)

// Plain-kotlinc glue fixture for koin-core: builds a real Module via the real, reified `single<T>{}`
// registration DSL (`kettle.koinglue.*`) -- never derived, never Kettle. koin-core's own registration
// surface has no non-reified public twin, so something has to build at least one real binding without
// going through Scala's call into those reified members.
val koinModuleFixture: SourceSet = sourceSets.create("koinModuleFixture")

val koinModuleFixtureJar = tasks.register<Jar>("koinModuleFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc koin-core glue fixture (kettle.koinglue.*)."
    archiveClassifier.set("koin-module-fixture")
    from(koinModuleFixture.output)
}

val koinModuleFixtureElements = configurations.create("koinModuleFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(koinModuleFixtureElements.name, koinModuleFixtureJar)

// The ktorGlueFixture source set. A plain-kotlinc library (package kettle.ktorglue) building a real,
// in-process Ktor routing application over the real published ktor-server-core-jvm + ktor-server-test-host-jvm
// jars -- never derived, never Kettle. testApplication/the route handler body are both suspend, nested two
// levels deep, a shape Kettle's single-suspend-call bridge has never been exercised at -- this glue proves
// the full real routing/response pipeline executes without needing that nesting on the Scala side.
val ktorGlueFixture: SourceSet = sourceSets.create("ktorGlueFixture")

val ktorGlueFixtureJar = tasks.register<Jar>("ktorGlueFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc Ktor glue fixture (kettle.ktorglue.*)."
    archiveClassifier.set("ktor-glue-fixture")
    from(ktorGlueFixture.output)
}

val ktorGlueFixtureElements = configurations.create("ktorGlueFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(ktorGlueFixtureElements.name, ktorGlueFixtureJar)

// The ZINC-BUMP fixture. Two PARALLEL plain-kotlinc source sets, same
// package (kettle.zincbump), built into two SEPARATE jars -- V1 and V2 differ in exactly one class
// (Greeting), letting the Zinc recompile-set probe publish them as com.example:kettle-zincbump-fixture:1.0
// and :1.1.
val zincBumpFixtureV1: SourceSet = sourceSets.create("zincBumpFixtureV1")

val zincBumpFixtureV1Jar = tasks.register<Jar>("zincBumpFixtureV1Jar") {
    group = "build"
    description = "Packages the zinc-bump fixture (kettle.zincbump.*), version 1 (before the bump)."
    archiveClassifier.set("zinc-bump-fixture-v1")
    from(zincBumpFixtureV1.output)
}

val zincBumpFixtureV1Elements = configurations.create("zincBumpFixtureV1Elements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(zincBumpFixtureV1Elements.name, zincBumpFixtureV1Jar)

val zincBumpFixtureV2: SourceSet = sourceSets.create("zincBumpFixtureV2")

val zincBumpFixtureV2Jar = tasks.register<Jar>("zincBumpFixtureV2Jar") {
    group = "build"
    description = "Packages the zinc-bump fixture (kettle.zincbump.*), version 2 (after the bump)."
    archiveClassifier.set("zinc-bump-fixture-v2")
    from(zincBumpFixtureV2.output)
}

val zincBumpFixtureV2Elements = configurations.create("zincBumpFixtureV2Elements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(zincBumpFixtureV2Elements.name, zincBumpFixtureV2Jar)

// A REAL kotlinc (kettlePinnedKotlinVersion), invoked in genuine multiplatform mode -- shared by the
// pinned-line version-skew build below and the actual-typealias multiplatform fixtures further down.
val kotlinPinnedCompiler = resolvableProbe("kotlinPinnedCompiler")
val kotlinPinnedStdlib = detachedJarProbe("kotlinPinnedStdlib")

// The version-skew fixture: a small, PARALLEL plain-kotlinc library (package kettle.skew, distinct from
// every prior fixture package). ONE pair of source trees (JVM + common), compiled to a jar by every
// Kotlin-matrix line's real kotlinc, out-of-process via JavaExec + K2JVMCompiler in -Xmulti-platform mode:
//  * skewFixtureKt25Jar -- the pinned line (kettleKotlinVersion), using kotlinPinnedCompiler/Stdlib.
//  * skewFixtureKt24Jar, skewFixtureKt23Jar, skewFixtureKt22Jar -- the kettleKotlinLine24/23/22Version lines.
//  * skewFixtureKt21Jar -- the kettleKotlinLine21Version line.
//  * skewFixtureKt20Jar -- the kettleKotlinLine20Version line.
//  * skewFixtureKt19Jar -- the kettleKotlinLine19Version line.
// Every line shares the exact same sources and CLI shape; only the compiler/stdlib coordinates (and the
// derived -language-version/-api-version for the older lines) differ. Every mv sits at or below the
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
    runsOnJdk21: Boolean = false,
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
            // The Kotlin 1.9 and 2.0 compilers cannot parse a JDK 25 version string.
            if (runsOnJdk21) javaLauncher.set(jdk21Launcher())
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
val kotlin19Compiler = resolvableProbe("kotlin19Compiler")
val kotlin19Stdlib = detachedJarProbe("kotlin19Stdlib")
val kotlin20Compiler = resolvableProbe("kotlin20Compiler")
val kotlin20Stdlib = detachedJarProbe("kotlin20Stdlib")
val kotlin21Compiler = resolvableProbe("kotlin21Compiler")
val kotlin21Stdlib = detachedJarProbe("kotlin21Stdlib")

val kotlin22Compiler = resolvableProbe("kotlin22Compiler")
val kotlin22Stdlib = detachedJarProbe("kotlin22Stdlib")
val kotlin23Compiler = resolvableProbe("kotlin23Compiler")
val kotlin23Stdlib = detachedJarProbe("kotlin23Stdlib")
val kotlin24Compiler = resolvableProbe("kotlin24Compiler")
val kotlin24Stdlib = detachedJarProbe("kotlin24Stdlib")

val skewFixtureKt25Jar = registerRealKotlincSkewBuild(
    "Kt25", kotlinPinnedCompiler, kotlinPinnedStdlib, kettlePinnedKotlinVersion,
    languageVersion = null,
)
val skewFixtureKt19Jar = registerRealKotlincSkewBuild(
    "Kt19", kotlin19Compiler, kotlin19Stdlib, kettleKotlinLine19Version,
    languageVersion = kettleKotlinLine19Version.split('.').take(2).joinToString("."),
    runsOnJdk21 = true,
)
val skewFixtureKt20Jar = registerRealKotlincSkewBuild(
    "Kt20", kotlin20Compiler, kotlin20Stdlib, kettleKotlinLine20Version,
    languageVersion = kettleKotlinLine20Version.split('.').take(2).joinToString("."),
    runsOnJdk21 = true,
)
val skewFixtureKt22Jar = registerRealKotlincSkewBuild(
    "Kt22", kotlin22Compiler, kotlin22Stdlib, kettleKotlinLine22Version,
    languageVersion = kettleKotlinLine22Version.split('.').take(2).joinToString("."),
)
val skewFixtureKt23Jar = registerRealKotlincSkewBuild(
    "Kt23", kotlin23Compiler, kotlin23Stdlib, kettleKotlinLine23Version,
    languageVersion = kettleKotlinLine23Version.split('.').take(2).joinToString("."),
)
val skewFixtureKt24Jar = registerRealKotlincSkewBuild(
    "Kt24", kotlin24Compiler, kotlin24Stdlib, kettleKotlinLine24Version,
    languageVersion = kettleKotlinLine24Version.split('.').take(2).joinToString("."),
)
val skewFixtureKt21Jar = registerRealKotlincSkewBuild(
    "Kt21", kotlin21Compiler, kotlin21Stdlib, kettleKotlinLine21Version,
    languageVersion = kettleKotlinLine21Version.split('.').take(2).joinToString("."),
)

// A ninth, PARALLEL plain-kotlinc
// library (package kettle.reach, distinct from every prior fixture package). Carries a fidelity
// surface -- nullable types / nullable-primitive boxing, monomorphic typealias (incl.
// alias-to-nested-type), interface delegation, class-member operators, delegated & mutable properties,
// companion factory methods, and default arguments -- as one plain jar layered onto the consumer path by
// FidelityReachProofTest (rung-3, both legs) + FidelityReachDifferentialTest (IR-oracle equivalence).
// Every prior fixture's source sets are frozen evidence and are NOT edited.
val reachFixture: SourceSet = sourceSets.create("reachFixture")

val reachFixtureJar = tasks.register<Jar>("reachFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc fidelity-reach fixture (kettle.reach.*)."
    archiveClassifier.set("reach-fixture")
    from(reachFixture.output)
}

val reachFixtureElements = configurations.create("reachFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(reachFixtureElements.name, reachFixtureJar)

// An ELEVENTH, PARALLEL plain-kotlinc fixture (package kettle.corrupt,
// distinct from every prior fixture package) carrying the MINIMAL synthetic reproduction of
// the root-caused shape: an abstract class with NO companion object and NO sibling
// top-level declaration in the same file, so its pickled PACKAGE node ends on the class TYPEDEF's own
// ABSTRACT modifier byte, which then becomes the literal last byte of the whole .tasty file (the exact
// condition dotc's TreeUnpickler.readModifiers ABSTRACT-case one-byte lookahead reads past).
// Every prior fixture's source sets are frozen evidence and are NOT edited.
val corruptFixture: SourceSet = sourceSets.create("corruptFixture")

val corruptFixtureJar = tasks.register<Jar>("corruptFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc ABSTRACT-tag-terminated fixture (kettle.corrupt.*)."
    archiveClassifier.set("corrupt-fixture")
    from(corruptFixture.output)
}

val corruptFixtureElements = configurations.create("corruptFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(corruptFixtureElements.name, corruptFixtureJar)

// A TWELFTH, PARALLEL plain-kotlinc fixture (package kettle.dataobj,
// distinct from every prior fixture package) carrying the three real `data object` shapes that were
// measured: a bare `data object`, a `sealed interface` with a TOP-LEVEL-SIBLING `data object` case, and a
// `sealed class` with `data object` cases nested in the class body (http4k's own BodyMode shape).
// Every prior fixture's source sets are frozen evidence and are NOT edited.
val dataObjectFixture: SourceSet = sourceSets.create("dataObjectFixture")

val dataObjectFixtureJar = tasks.register<Jar>("dataObjectFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc `data object` fixture (kettle.dataobj.*)."
    archiveClassifier.set("data-object-fixture")
    from(dataObjectFixture.output)
}

val dataObjectFixtureElements = configurations.create("dataObjectFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(dataObjectFixtureElements.name, dataObjectFixtureJar)

// A plain-kotlinc fixture (`kettle.capturedsuspend`): a `suspend inline` function with a reified type parameter
// that reads the type back from the generic superclass of an object expression, the shape a coroutine-based
// serialization or injection library has.
val capturedSuspendFixture: SourceSet = sourceSets.create("capturedSuspendFixture")

val capturedSuspendFixtureJar = tasks.register<Jar>("capturedSuspendFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc captured-superclass suspend fixture (kettle.capturedsuspend.*)."
    archiveClassifier.set("captured-suspend-fixture")
    from(capturedSuspendFixture.output)
}

val capturedSuspendFixtureElements = configurations.create("capturedSuspendFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(capturedSuspendFixtureElements.name, capturedSuspendFixtureJar)

// The companion-surface fixture (`kettle.companion.*`) — a @JvmField-hoisted
// companion constant and an @JvmName("create")-renamed `operator fun invoke`, each with its own
// non-diverging negative control. Same non-purity-scanned, plain-kotlinc shape as every fixture above.
val companionFixture: SourceSet = sourceSets.create("companionFixture")

val companionFixtureJar = tasks.register<Jar>("companionFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc companion-surface fixture (kettle.companion.*)."
    archiveClassifier.set("companion-fixture")
    from(companionFixture.output)
}

val companionFixtureElements = configurations.create("companionFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(companionFixtureElements.name, companionFixtureJar)

// The default-parameter-bridge fixture (`kettle.defaultbridge.*`) -- a real,
// kotlinc-compiled extension function with a trailing default parameter typed as an
// architecturally-unobtainable phantom marker (mirrors kotlinx-datetime's own `OverloadMarker` shape),
// plus a non-diverging non-extension negative control. Same non-purity-scanned, plain-kotlinc shape as
// every fixture above.
val defaultBridgeFixture: SourceSet = sourceSets.create("defaultBridgeFixture")

val defaultBridgeFixtureJar = tasks.register<Jar>("defaultBridgeFixtureJar") {
    group = "build"
    description =
        "Packages the plain-kotlinc default-parameter-bridge fixture (kettle.defaultbridge.*)."
    archiveClassifier.set("default-bridge-fixture")
    from(defaultBridgeFixture.output)
}

val defaultBridgeFixtureElements = configurations.create("defaultBridgeFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(defaultBridgeFixtureElements.name, defaultBridgeFixtureJar)

// The generic-array vararg fixture (`kettle.vararg.*`) -- a real, kotlinc-compiled
// top-level ACC_VARARGS function over a concrete element type, one over a parametrized element type, a
// non-vararg Array<String> negative control, an array-free negative control, and a non-last vararg that
// must stay refused. Same non-purity-scanned, plain-kotlinc shape as every fixture above.
val varargFixture: SourceSet = sourceSets.create("varargFixture")

val varargFixtureJar = tasks.register<Jar>("varargFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc generic-array vararg fixture (kettle.vararg.*)."
    archiveClassifier.set("vararg-fixture")
    from(varargFixture.output)
}

val varargFixtureElements = configurations.create("varargFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(varargFixtureElements.name, varargFixtureJar)

// Plain-kotlinc target types for the JSON/reflection real-library consumer proofs (`kettle.reflectivetarget.*`):
// a sealed hierarchy for polymorphic serialization and two data classes whose defaulted constructor
// parameter a reflective constructor must honour. Never derived; only placed on the consumer classpath.
val reflectiveTargetFixture: SourceSet = sourceSets.create("reflectiveTargetFixture")

val reflectiveTargetFixtureJar = tasks.register<Jar>("reflectiveTargetFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc reflective-target fixture (kettle.reflectivetarget.*)."
    archiveClassifier.set("reflective-target-fixture")
    from(reflectiveTargetFixture.output)
}

val reflectiveTargetFixtureElements = configurations.create("reflectiveTargetFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(reflectiveTargetFixtureElements.name, reflectiveTargetFixtureJar)

// The genuinely all-plain fixture (`kettle.plainonly.*`): one class, a public zero-arg
// constructor, one ordinary method, zero constructor properties, zero companion, zero enum entries --
// shaped like moshi-kotlin's own two real classes, so the mapper+emitter legitimately produce zero
// RuntimeBackingSpec sidecars for the whole jar. Same non-purity-scanned, plain-kotlinc shape as every
// fixture above.
val plainOnlyFixture: SourceSet = sourceSets.create("plainOnlyFixture")

val plainOnlyFixtureJar = tasks.register<Jar>("plainOnlyFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc all-plain fixture (kettle.plainonly.*)."
    archiveClassifier.set("plain-only-fixture")
    from(plainOnlyFixture.output)
}

val plainOnlyFixtureElements = configurations.create("plainOnlyFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(plainOnlyFixtureElements.name, plainOnlyFixtureJar)

// kotlinPinnedCompiler/kotlinPinnedStdlib are declared above the skew section now (the pinned-line skew jar
// also needs them, for its own real multiplatform kotlinc invocation).
val actualTypeAliasFixtureCommonDir = file("src/actualTypeAliasFixture/common")
val actualTypeAliasFixtureJvmDir = file("src/actualTypeAliasFixture/jvm")
val actualTypeAliasFixtureClassesDir = layout.buildDirectory.dir("actual-typealias/classes")

val actualTypeAliasFixtureClasses = tasks.register<JavaExec>("actualTypeAliasFixtureClasses") {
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

val actualTypeAliasFixtureJar = tasks.register<Jar>("actualTypeAliasFixtureJar") {
    group = "build"
    description = "Packages the real multiplatform-compiled actual-typealias fixture (kettle.aliasfix.*)."
    dependsOn(actualTypeAliasFixtureClasses)
    archiveClassifier.set("actual-typealias-fixture")
    from(actualTypeAliasFixtureClassesDir)
}

val actualTypeAliasFixtureElements = configurations.create("actualTypeAliasFixtureElements") {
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

val actualMonoAliasFixtureClasses = tasks.register<JavaExec>("actualMonoAliasFixtureClasses") {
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

val actualMonoAliasFixtureJar = tasks.register<Jar>("actualMonoAliasFixtureJar") {
    group = "build"
    description =
        "Packages the real multiplatform-compiled monomorphic actual-typealias fixture (kettle.monoalias.*)."
    dependsOn(actualMonoAliasFixtureClasses)
    archiveClassifier.set("actual-mono-alias-fixture")
    from(actualMonoAliasFixtureClassesDir)
}

// A THIRTEENTH, PARALLEL plain-kotlinc fixture (package
// kettle.requestbody, distinct from every prior fixture package) carrying real triggering shapes: an
// overloaded String/ByteArray/IntArray `create(...)` cluster mirroring
// okhttp3.RequestBody.Companion's own 15-overload shape, a method-per-primitive-array-type cluster
// (all EIGHT types, not just ByteArray), and an abstract/open/final/property
// cluster mirroring okhttp3.RequestBody's own measured javap shape.
// Every prior fixture's source sets are frozen evidence and are NOT edited.
val requestBodyFixture: SourceSet = sourceSets.create("requestBodyFixture")

val requestBodyFixtureJar = tasks.register<Jar>("requestBodyFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc RequestBody-shaped fixture (kettle.requestbody.*)."
    archiveClassifier.set("request-body-fixture")
    from(requestBodyFixture.output)
}

val requestBodyFixtureElements = configurations.create("requestBodyFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(requestBodyFixtureElements.name, requestBodyFixtureJar)

// A FOURTEENTH, PARALLEL plain-kotlinc fixture (package kettle.multifile,
// distinct from every prior fixture package) carrying a real triggering shape: a two-part
// @JvmMultifileClass facade (@file:JvmName("Merged")) whose two parts declare the SAME top-level simple
// name `render`. Every prior fixture's source sets are frozen evidence and are NOT
// edited -- in particular coreFixture's UtilsA.kt/UtilsB.kt, whose member names are disjoint and therefore
// do NOT reproduce the collision.
val multifileFixture: SourceSet = sourceSets.create("multifileFixture")

val multifileFixtureJar =
    tasks.register<Jar>("multifileFixtureJar") {
        group = "build"
        description =
            "Packages the plain-kotlinc colliding multifile-facade fixture (kettle.multifile.*)."
        archiveClassifier.set("multifile-fixture")
        from(multifileFixture.output)
    }

val multifileFixtureElements =
    configurations.create("multifileFixtureElements") {
        isCanBeConsumed = true
        isCanBeResolved = false
    }
artifacts.add(multifileFixtureElements.name, multifileFixtureJar)

// A plain-kotlinc fixture (package kettle.namesplit) whose top-level properties share their names with
// top-level functions declared in a second file of the same package.
val nameSplitFixture: SourceSet = sourceSets.create("nameSplitFixture")

val nameSplitFixtureJar = tasks.register<Jar>("nameSplitFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc property/function name-split fixture (kettle.namesplit.*)."
    archiveClassifier.set("name-split-fixture")
    from(nameSplitFixture.output)
}

// A plain-kotlinc fixture (package kettle.trailingblock) whose functions end in a defaulted block after
// defaulted leading parameters, the shape Kotlin calls with a trailing lambda alone.
val trailingBlockFixture: SourceSet = sourceSets.create("trailingBlockFixture")

val trailingBlockFixtureJar = tasks.register<Jar>("trailingBlockFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc trailing-block default fixture (kettle.trailingblock.*)."
    archiveClassifier.set("trailing-block-fixture")
    from(trailingBlockFixture.output)
}

// Plain-kotlinc fixture (package kettle.annot) carrying Kotlin annotation classes of every shape that
// matters: marker, defaulted parameters, an enum-array parameter and a KClass parameter.
val annotationFixture: SourceSet = sourceSets.create("annotationFixture")

val annotationFixtureJar = tasks.register<Jar>("annotationFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc annotation-class fixture (kettle.annot.*)."
    archiveClassifier.set("annotation-fixture")
    from(annotationFixture.output)
}

// A FIFTEENTH, PARALLEL plain-kotlinc fixture (package kettle.a1,
// distinct from every prior fixture package) carrying BOTH triggering shapes of the "A1 tag-confusion
// family" (scala.MatchError: 162, APPLIEDtpt confused with APPLIEDtype/161). Every prior fixture's own
// source sets are frozen evidence and are NOT edited -- in particular multifileFixture's own MergeA.kt/
// MergeB.kt pair stays byte-unchanged.
val a1Fixture: SourceSet = sourceSets.create("a1Fixture")

val a1FixtureJar = tasks.register<Jar>("a1FixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc A1 tag-confusion fixture (kettle.a1.*)."
    archiveClassifier.set("a1-fixture")
    from(a1Fixture.output)
}

val a1FixtureElements = configurations.create("a1FixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(a1FixtureElements.name, a1FixtureJar)

// A plain-kotlinc fixture (package kettle.surface) covering one member of each public-surface kind
// (generic class, object, interface with a default method, enum, property, top-level and extension
// functions, overloads) for the whole-surface scalac helper.
val surfaceFixture: SourceSet = sourceSets.create("surfaceFixture")

val surfaceFixtureJar = tasks.register<Jar>("surfaceFixtureJar") {
    group = "build"
    description = "Packages the plain-kotlinc public-surface fixture (kettle.surface.*)."
    archiveClassifier.set("surface-fixture")
    from(surfaceFixture.output)
}

val surfaceFixtureElements = configurations.create("surfaceFixtureElements") {
    isCanBeConsumed = true
    isCanBeResolved = false
}
artifacts.add(surfaceFixtureElements.name, surfaceFixtureJar)

// A resolvable, non-consumable configuration exposing the REAL published
// org.http4k:http4k-core:6.58.0.0 plus kotlin-stdlib (http4k-core's ONLY compile-scope POM dependency;
// dev.forkhandles:result4k/values4k are `provided`, NOT transitive).
// Nothing in this project builds http4k; this is a pure Maven-Central resolve. 6.58.0.0 is the exact
// version the real bug reproduction needs; do NOT float it.
val http4kProbe = resolvableProbe("http4kProbe")

// A resolvable, non-consumable configuration exposing the REAL published
// com.squareup.okhttp3:okhttp-jvm:5.5.0 jar plus its real transitive com.squareup.okio:okio-jvm and
// kotlin-stdlib, as a resolved file list to :kettle-testkit:test -- nothing in this project builds
// OkHttp, this is a pure Maven-Central resolve. Version 5.5.0 is the exact version the real crash was
// reproduced against; do NOT float it.
val okhttpProbe = resolvableProbe("okhttpProbe")

// The REAL published org.http4k:http4k-format-jackson:6.58.0.0 and its compile-scope closure
// (http4k-format-core, http4k-realtime-core, http4k-core, jackson-module-kotlin, jackson-databind).
// Pure Maven-Central resolve; do NOT float the version.
val http4kFormatJacksonProbe = resolvableProbe("http4kFormatJacksonProbe")

// A resolvable, non-consumable configuration exposing the REAL
// published org.jetbrains.kotlinx:kotlinx-datetime-jvm:0.8.0 plus kotlin-stdlib (MEASURED: its POM's
// ONLY <dependency> is org.jetbrains.kotlin:kotlin-stdlib, compile scope -- no kotlinx-serialization).
// Nothing in this project builds kotlinx-datetime; this is a pure Maven-Central resolve. 0.8.0 is the
// exact version the "Toplevel definition" collision was reproduced against; do NOT float it.
val kotlinxDatetimeProbe = resolvableProbe("kotlinxDatetimeProbe")

// Resolvable, non-consumable configurations exposing the REAL published
// org.jetbrains.kotlinx:atomicfu-jvm:0.33.0, org.jetbrains.kotlinx:kotlinx-serialization-core-jvm:1.11.0
// and io.ktor:ktor-client-core-jvm:3.6.0 jars plus kotlin-stdlib. Nothing in this project builds any of
// these; pure Maven-Central resolves, mirroring kotlinxDatetimeProbe exactly. These are the exact pinned
// versions each real library's own expect/actual surface was measured against -- do NOT float them.
val atomicfuProbe = resolvableProbe("atomicfuProbe")
val kotlinxSerializationCoreProbe = resolvableProbe("kotlinxSerializationCoreProbe")
val ktorClientCoreProbe = resolvableProbe("ktorClientCoreProbe")

// Real published Kotlin/JVM libraries for the real-library consumer sweep, resolved (never built) from
// Maven Central. Exact pins; do NOT float them.
val kotlinxSerializationJsonProbe = resolvableProbe("kotlinxSerializationJsonProbe")
val jacksonModuleKotlinProbe = resolvableProbe("jacksonModuleKotlinProbe")
val moshiKotlinProbe = resolvableProbe("moshiKotlinProbe")
val exposedCoreProbe = resolvableProbe("exposedCoreProbe")
val kotlinxCollectionsImmutableProbe = resolvableProbe("kotlinxCollectionsImmutableProbe")
val kotlinLoggingProbe = resolvableProbe("kotlinLoggingProbe")
val kotlinxHtmlProbe = resolvableProbe("kotlinxHtmlProbe")
val koinCoreProbe = resolvableProbe("koinCoreProbe")
val kotlinxCoroutinesCoreProbe = resolvableProbe("kotlinxCoroutinesCoreProbe")

// More real published Kotlin/JVM libraries for the real-library consumer sweep, resolved (never built) from
// Maven Central. Exact pins; do NOT float them. ktorServerTestHostProbe is not a sweep candidate: it is the
// in-memory Ktor engine the Ktor smoke test runs on, classpath only.
val ktorServerCoreProbe = resolvableProbe("ktorServerCoreProbe")
val ktorServerTestHostProbe = resolvableProbe("ktorServerTestHostProbe")
val kotestAssertionsCoreProbe = resolvableProbe("kotestAssertionsCoreProbe")
val mockkProbe = resolvableProbe("mockkProbe")
val okioProbe = resolvableProbe("okioProbe")
val sqldelightRuntimeProbe = resolvableProbe("sqldelightRuntimeProbe")
val arrowFxCoroutinesProbe = resolvableProbe("arrowFxCoroutinesProbe")
val kotlinxIoCoreProbe = resolvableProbe("kotlinxIoCoreProbe")
val cliktProbe = resolvableProbe("cliktProbe")
val kotlinResultProbe = resolvableProbe("kotlinResultProbe")
val kotlinCsvProbe = resolvableProbe("kotlinCsvProbe")
val ktomlCoreProbe = resolvableProbe("ktomlCoreProbe")
val kamlProbe = resolvableProbe("kamlProbe")
val kotlinRetryProbe = resolvableProbe("kotlinRetryProbe")
val mockitoKotlinProbe = resolvableProbe("mockitoKotlinProbe")
val mordantCoreProbe = resolvableProbe("mordantCoreProbe")
val kotlinpoetProbe = resolvableProbe("kotlinpoetProbe")
val kodeinDiProbe = resolvableProbe("kodeinDiProbe")
val assertkProbe = resolvableProbe("assertkProbe")
val striktCoreProbe = resolvableProbe("striktCoreProbe")
val turbineProbe = resolvableProbe("turbineProbe")
val ktorHttpProbe = resolvableProbe("ktorHttpProbe")
val kotestPropertyProbe = resolvableProbe("kotestPropertyProbe")
val ktormCoreProbe = resolvableProbe("ktormCoreProbe")
val wireRuntimeProbe = resolvableProbe("wireRuntimeProbe")
val kotlinInjectRuntimeProbe = resolvableProbe("kotlinInjectRuntimeProbe")
val multiplatformSettingsProbe = resolvableProbe("multiplatformSettingsProbe")
val kermitProbe = resolvableProbe("kermitProbe")
val kotlinxSerializationCborProbe = resolvableProbe("kotlinxSerializationCborProbe")
val benasherUuidProbe = resolvableProbe("benasherUuidProbe")

dependencies {
    implementation(project(":kettle-model"))
    api(project(":kettle-util"))
    implementation(libs.tasty.query)
    implementation(libs.asm)
    api(libs.kotest.assertions.core)
    testFixturesApi(libs.kotest.assertions.core)
    testFixturesApi(libs.asm.tree)

    testImplementation(libs.junit.jupiter)
    testImplementation(testFixtures(project(":kettle-util")))
    testRuntimeOnly(libs.junit.platform.launcher)
    // The derivation of a reified suspend function runs kotlinc's coroutine transformer from the compiler already
    // loaded in the process; the product never bundles it.
    testRuntimeOnly("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettlePinnedKotlinVersion")
    // DataEnumSealedFixtureHygieneTest: ClassNode-level InnerClasses/SourceFile reads
    // (same asm-tree recipe kettle-metadata-frontend/src/main already uses).
    testImplementation(libs.asm.tree)
    // ContextReceiverTypesMeasurementTest: reads the real compiled @Metadata off the
    // extContextFixture jar directly (kotlin-metadata-jvm, already the project's pinned reader elsewhere).
    testImplementation(libs.kotlin.metadata.jvm)

    // TEST SCOPE ONLY: the throwaway derived-jar assembler composes the shipped
    // mapper + emitter + TastyAttributionPass. kettle-testkit's MAIN source set deliberately still
    // depends on neither — ConsumerJarOracle stays decoupled from whatever produced the derived jar.
    testImplementation(project(":kettle-mapper"))
    testImplementation(project(":kettle-tasty-emitter"))
    // dotty.tools.tasty.TastyReader/TastyFormat for DerivedTastyInspector's section
    // framing reads. kettle-tasty-emitter declares tasty-core `implementation`, so it is NOT visible
    // transitively -- declare it directly rather than weakening that module's own encapsulation.
    testImplementation(libs.tasty.core)

    // Drives the REAL front-end from kettle-testkit/src/test.
    testImplementation(project(":kettle-metadata-frontend"))

    // Drives the REAL production derived-jar assembler,
    // never a hand-built stand-in. No cycle: kettle-consumer/src/main never depends on kettle-testkit.
    testImplementation(project(":kettle-consumer"))

    // ArrowConsumerProofTest's real context-parameter raise call: the facade package object carrying
    // `raise` also carries an unrelated suspend sibling (`bind`), whose pickled signature references
    // kettle-runtime's own CoroutineSuspended marker type -- scalac needs it on the classpath to resolve
    // the package object at all, even though the test never calls the suspend member itself. No cycle:
    // kettle-runtime/src/main never depends on kettle-testkit.
    testImplementation(project(":kettle-runtime"))

    // A derived signature that takes `KTypeOf` (a reified function whose body asks for `typeOf`) names this
    // module's opaque type, so every consumer of such a library needs it on the compile classpath.
    testImplementation(project(":kettle-runtime-reflect"))

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")

    // The toy fixture is a plain Kotlin library: stdlib and nothing else. NO com.halotukozak here, ever.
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
    "capturedSuspendFixtureImplementation"(kotlin("stdlib"))
    "companionFixtureImplementation"(kotlin("stdlib"))
    "defaultBridgeFixtureImplementation"(kotlin("stdlib"))
    "varargFixtureImplementation"(kotlin("stdlib"))
    "requestBodyFixtureImplementation"(kotlin("stdlib"))
    "multifileFixtureImplementation"(kotlin("stdlib"))
    "nameSplitFixtureImplementation"(kotlin("stdlib"))
    "trailingBlockFixtureImplementation"(kotlin("stdlib"))
    "annotationFixtureImplementation"(kotlin("stdlib"))
    "a1FixtureImplementation"(kotlin("stdlib"))
    "surfaceFixtureImplementation"(kotlin("stdlib"))
    "reflectiveTargetFixtureImplementation"(kotlin("stdlib"))
    "plainOnlyFixtureImplementation"(kotlin("stdlib"))

    // The REAL older-line kotlinc binaries + their matching stdlibs (gradle.properties), resolved from
    // Maven Central, never built. K2JVMCompiler lives inside kotlin-compiler-embeddable; the Stdlib
    // configuration is the single matching-line stdlib jar fed to `-classpath` under `-no-stdlib`.
    "kotlin19Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine19Version")
    "kotlin19Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine19Version")
    "kotlin20Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine20Version")
    "kotlin20Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine20Version")
    "kotlin21Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine21Version")
    "kotlin21Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine21Version")
    "kotlin22Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine22Version")
    "kotlin22Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine22Version")
    "kotlin23Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine23Version")
    "kotlin23Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine23Version")
    "kotlin24Compiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettleKotlinLine24Version")
    "kotlin24Stdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettleKotlinLine24Version")

    // The pinned kotlinc ($kettlePinnedKotlinVersion) + matching stdlib, resolved from Maven Central,
    // for the real multiplatform actual-typealias fixture above.
    "kotlinPinnedCompiler"("org.jetbrains.kotlin:kotlin-compiler-embeddable:$kettlePinnedKotlinVersion")
    "kotlinPinnedStdlib"("org.jetbrains.kotlin:kotlin-stdlib:$kettlePinnedKotlinVersion")

    // The REAL published Arrow jar, resolved (never built) for the headless Arrow gate.
    "arrowCoreProbe"("io.arrow-kt:arrow-core:$kettleArrowCoreProofRelease")
    // The REAL published OkHttp jar, resolved (never built) for the corrupted-classfile gate.
    "okhttpProbe"("com.squareup.okhttp3:okhttp-jvm:5.5.0")
    "okhttpProbe"(kotlin("stdlib"))
    // The REAL published http4k-core jar, resolved (never built) for the `data object` gate.
    "http4kProbe"("org.http4k:http4k-core:6.58.0.0")
    "http4kProbe"(kotlin("stdlib"))
    "http4kFormatJacksonProbe"("org.http4k:http4k-format-jackson:6.58.0.0")
    "http4kFormatJacksonProbe"(kotlin("stdlib"))
    // The REAL published kotlinx-datetime-jvm jar, resolved (never built), for
    // the multi-file-class-facade gate.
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
    // The REAL published libraries for the real-library consumer sweep, resolved (never built).
    "kotlinxSerializationJsonProbe"("org.jetbrains.kotlinx:kotlinx-serialization-json-jvm:1.11.0")
    "kotlinxSerializationJsonProbe"(kotlin("stdlib"))
    "jacksonModuleKotlinProbe"("com.fasterxml.jackson.module:jackson-module-kotlin:2.22.4")
    "jacksonModuleKotlinProbe"(kotlin("stdlib"))
    "moshiKotlinProbe"("com.squareup.moshi:moshi-kotlin:1.15.2")
    "moshiKotlinProbe"(kotlin("stdlib"))
    "exposedCoreProbe"("org.jetbrains.exposed:exposed-core:1.6.0")
    "exposedCoreProbe"(kotlin("stdlib"))
    "kotlinxCollectionsImmutableProbe"("org.jetbrains.kotlinx:kotlinx-collections-immutable-jvm:0.5.2")
    "kotlinxCollectionsImmutableProbe"(kotlin("stdlib"))
    "kotlinLoggingProbe"("io.github.oshai:kotlin-logging-jvm:8.0.4")
    "kotlinLoggingProbe"(kotlin("stdlib"))
    "kotlinxHtmlProbe"("org.jetbrains.kotlinx:kotlinx-html-jvm:0.12.0")
    "kotlinxHtmlProbe"(kotlin("stdlib"))
    "koinCoreProbe"("io.insert-koin:koin-core-jvm:4.2.2")
    "koinCoreProbe"(kotlin("stdlib"))
    "kotlinxCoroutinesCoreProbe"("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0")
    "kotlinxCoroutinesCoreProbe"(kotlin("stdlib"))
    "ktorServerCoreProbe"("io.ktor:ktor-server-core-jvm:3.6.1")
    "ktorServerCoreProbe"(kotlin("stdlib"))
    "ktorServerTestHostProbe"("io.ktor:ktor-server-test-host-jvm:3.6.1")
    "ktorServerTestHostProbe"(kotlin("stdlib"))
    "kotestAssertionsCoreProbe"("io.kotest:kotest-assertions-core-jvm:6.2.6")
    "kotestAssertionsCoreProbe"(kotlin("stdlib"))
    "mockkProbe"("io.mockk:mockk-jvm:1.14.11")
    "mockkProbe"(kotlin("stdlib"))
    "okioProbe"("com.squareup.okio:okio-jvm:3.18.2")
    "okioProbe"(kotlin("stdlib"))
    "sqldelightRuntimeProbe"("app.cash.sqldelight:runtime-jvm:2.4.1")
    "sqldelightRuntimeProbe"(kotlin("stdlib"))
    "arrowFxCoroutinesProbe"("io.arrow-kt:arrow-fx-coroutines-jvm:$kettleArrowFxProofRelease")
    "arrowFxCoroutinesProbe"(kotlin("stdlib"))
    "kotlinxIoCoreProbe"("org.jetbrains.kotlinx:kotlinx-io-core-jvm:0.9.2")
    "kotlinxIoCoreProbe"(kotlin("stdlib"))
    "cliktProbe"("com.github.ajalt.clikt:clikt-jvm:5.1.0")
    "cliktProbe"(kotlin("stdlib"))
    "kotlinResultProbe"("com.michael-bull.kotlin-result:kotlin-result-jvm:2.3.1")
    "kotlinResultProbe"(kotlin("stdlib"))
    "kotlinCsvProbe"("com.jsoizo:kotlin-csv-jvm:2.1.0")
    "kotlinCsvProbe"(kotlin("stdlib"))
    "ktomlCoreProbe"("com.akuleshov7:ktoml-core-jvm:0.7.1")
    "ktomlCoreProbe"(kotlin("stdlib"))
    "kamlProbe"("com.charleskorn.kaml:kaml-jvm:0.104.0")
    "kamlProbe"(kotlin("stdlib"))
    "kotlinRetryProbe"("com.michael-bull.kotlin-retry:kotlin-retry-jvm:2.0.2")
    "kotlinRetryProbe"(kotlin("stdlib"))
    "mockitoKotlinProbe"("org.mockito.kotlin:mockito-kotlin:6.4.0")
    "mockitoKotlinProbe"(kotlin("stdlib"))
    "mordantCoreProbe"("com.github.ajalt.mordant:mordant-core-jvm:3.1.1")
    "mordantCoreProbe"(kotlin("stdlib"))
    "kotlinpoetProbe"("com.squareup:kotlinpoet-jvm:2.4.0")
    "kotlinpoetProbe"(kotlin("stdlib"))
    "kodeinDiProbe"("org.kodein.di:kodein-di-jvm:7.33.0")
    "kodeinDiProbe"(kotlin("stdlib"))
    "assertkProbe"("com.willowtreeapps.assertk:assertk-jvm:0.28.1")
    "assertkProbe"(kotlin("stdlib"))
    "striktCoreProbe"("io.strikt:strikt-core:0.35.1")
    "striktCoreProbe"(kotlin("stdlib"))
    "turbineProbe"("app.cash.turbine:turbine-jvm:1.2.1")
    "turbineProbe"(kotlin("stdlib"))
    "ktorHttpProbe"("io.ktor:ktor-http-jvm:3.6.2")
    "ktorHttpProbe"(kotlin("stdlib"))
    "kotestPropertyProbe"("io.kotest:kotest-property-jvm:6.2.7")
    "kotestPropertyProbe"(kotlin("stdlib"))
    "ktormCoreProbe"("org.ktorm:ktorm-core:4.2.1")
    "ktormCoreProbe"(kotlin("stdlib"))
    "wireRuntimeProbe"("com.squareup.wire:wire-runtime-jvm:7.2.2")
    "wireRuntimeProbe"(kotlin("stdlib"))
    "kotlinInjectRuntimeProbe"("me.tatarka.inject:kotlin-inject-runtime-jvm:0.9.0")
    "kotlinInjectRuntimeProbe"(kotlin("stdlib"))
    "multiplatformSettingsProbe"("com.russhwolf:multiplatform-settings-jvm:1.3.0")
    "multiplatformSettingsProbe"(kotlin("stdlib"))
    "kermitProbe"("co.touchlab:kermit-jvm:2.2.1")
    "kermitProbe"(kotlin("stdlib"))
    "kotlinxSerializationCborProbe"("org.jetbrains.kotlinx:kotlinx-serialization-cbor-jvm:1.11.0")
    "kotlinxSerializationCborProbe"(kotlin("stdlib"))
    "benasherUuidProbe"("com.benasher44:uuid-jvm:0.8.4")
    "benasherUuidProbe"(kotlin("stdlib"))
    arrowCensusModules.forEach { (artifact, packaging) ->
        val coordinate =
            if (packaging == "kmp") "io.arrow-kt:$artifact-jvm:$kettleArrowRelease" else "io.arrow-kt:$artifact:$kettleArrowRelease"
        add(arrowCensusProbes.getValue(artifact).name, coordinate)
        add(arrowCensusProbes.getValue(artifact).name, kotlin("stdlib"))
        arrowCensusExtraDependencies[artifact].orEmpty().forEach { extra ->
            add(arrowCensusProbes.getValue(artifact).name, extra)
        }
    }
    // The glue fixture is a plain Kotlin library over real Arrow: stdlib + arrow-core, NO com.halotukozak here.
    "arrowGlueFixtureImplementation"("io.arrow-kt:arrow-core:$kettleArrowCoreProofRelease")
    "arrowGlueFixtureImplementation"(kotlin("stdlib"))
    "koinModuleFixtureImplementation"("io.insert-koin:koin-core-jvm:4.2.2")
    "koinModuleFixtureImplementation"(kotlin("stdlib"))
    // The Ktor glue fixture is a plain Kotlin library over real Ktor: stdlib + the real server/test-host
    // jars + coroutines-core, NO com.halotukozak here.
    "ktorGlueFixtureImplementation"("io.ktor:ktor-server-core-jvm:3.6.1")
    "ktorGlueFixtureImplementation"("io.ktor:ktor-server-test-host-jvm:3.6.1")
    "ktorGlueFixtureImplementation"("io.ktor:ktor-server-resources-jvm:3.6.1")
    "ktorGlueFixtureImplementation"("org.jetbrains.kotlinx:kotlinx-coroutines-core-jvm:1.11.0")
    "ktorGlueFixtureImplementation"(kotlin("stdlib"))
    "zincBumpFixtureV1Implementation"(kotlin("stdlib"))
    "zincBumpFixtureV2Implementation"(kotlin("stdlib"))
}

// Test fixtures stay a build-internal source set: kettle-testkit's artifact carries no test variant.
val javaComponent = components["java"] as AdhocComponentWithVariants
javaComponent.withVariantsFromConfiguration(configurations["testFixturesApiElements"]) { skip() }
javaComponent.withVariantsFromConfiguration(configurations["testFixturesRuntimeElements"]) { skip() }

tasks.test {
    useJUnitPlatform()
    // Deriving and walking the whole kotlin-stdlib (TastyMemberExistenceTest) needs more than the 512m default.
    maxHeapSize = "3g"
    // The real mockk jar attaches a ByteBuddy agent that appends to the bootstrap classpath, after which
    // the JVM prints a CDS "Sharing is only supported for boot loader classes" warning per attach.
    jvmArgs("-Xshare:off")
    // Context-reuse spike switch. Defaults keep the committed suite green and cheap: per-compile
    // ContextBase isolation (what ScalaOracle already does). `providers.gradleProperty`
    // rather than `findProperty` so the value is a configuration-cache-safe value source.
    val contextReuseMode = providers.gradleProperty("kettleContextReuseMode").getOrElse("isolated")
    systemProperty("kettle.spike.contextReuse.mode", contextReuseMode)
    // Narrows the consumer fixture factory to folders whose name contains this text.
    val fixtureFilter = findTypedProperty<String>("kettle.fixtureFilter")
    fixtureFilter?.let { systemProperty("kettle.fixtureFilter", it) }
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
    inputs.files(koinModuleFixtureJar).withPropertyName("koinModuleFixtureJar")
    inputs.files(ktorGlueFixtureJar).withPropertyName("ktorGlueFixtureJar")
    inputs.files(skewFixtureKt25Jar).withPropertyName("skewFixtureKt25Jar")
    inputs.files(skewFixtureKt24Jar).withPropertyName("skewFixtureKt24Jar")
    inputs.files(skewFixtureKt23Jar).withPropertyName("skewFixtureKt23Jar")
    inputs.files(skewFixtureKt22Jar).withPropertyName("skewFixtureKt22Jar")
    inputs.files(skewFixtureKt21Jar).withPropertyName("skewFixtureKt21Jar")
    inputs.files(skewFixtureKt20Jar).withPropertyName("skewFixtureKt20Jar")
    inputs.files(skewFixtureKt19Jar).withPropertyName("skewFixtureKt19Jar")
    inputs.files(reachFixtureJar).withPropertyName("reachFixtureJar")
    inputs.files(corruptFixtureJar).withPropertyName("corruptFixtureJar")
    inputs.files(okhttpProbe).withPropertyName("okhttpProbeFiles")
    inputs.files(dataObjectFixtureJar).withPropertyName("dataObjectFixtureJar")
    inputs.files(capturedSuspendFixtureJar).withPropertyName("capturedSuspendFixtureJar")
    inputs.files(companionFixtureJar).withPropertyName("companionFixtureJar")
    inputs.files(defaultBridgeFixtureJar).withPropertyName("defaultBridgeFixtureJar")
    inputs.files(varargFixtureJar).withPropertyName("varargFixtureJar")
    inputs.files(reflectiveTargetFixtureJar).withPropertyName("reflectiveTargetFixtureJar")
    inputs.files(plainOnlyFixtureJar).withPropertyName("plainOnlyFixtureJar")
    inputs.files(http4kProbe).withPropertyName("http4kProbeFiles")
    inputs.files(http4kFormatJacksonProbe).withPropertyName("http4kFormatJacksonProbeFiles")
    inputs.files(requestBodyFixtureJar).withPropertyName("requestBodyFixtureJar")
    inputs.files(kotlinxDatetimeProbe).withPropertyName("kotlinxDatetimeProbeFiles")
    inputs.files(multifileFixtureJar).withPropertyName("multifileFixtureJar")
    inputs.files(nameSplitFixtureJar).withPropertyName("nameSplitFixtureJar")
    inputs.files(trailingBlockFixtureJar).withPropertyName("trailingBlockFixtureJar")
    inputs.files(annotationFixtureJar).withPropertyName("annotationFixtureJar")
    inputs.files(a1FixtureJar).withPropertyName("a1FixtureJar")
    inputs.files(surfaceFixtureJar).withPropertyName("surfaceFixtureJar")
    inputs.files(actualTypeAliasFixtureJar).withPropertyName("actualTypeAliasFixtureJar")
    inputs.files(actualMonoAliasFixtureJar).withPropertyName("actualMonoAliasFixtureJar")
    inputs.files(atomicfuProbe).withPropertyName("atomicfuProbeFiles")
    inputs.files(kotlinxSerializationCoreProbe).withPropertyName("kotlinxSerializationCoreProbeFiles")
    inputs.files(ktorClientCoreProbe).withPropertyName("ktorClientCoreProbeFiles")
    inputs.files(kotlinxSerializationJsonProbe).withPropertyName("kotlinxSerializationJsonProbeFiles")
    inputs.files(jacksonModuleKotlinProbe).withPropertyName("jacksonModuleKotlinProbeFiles")
    inputs.files(moshiKotlinProbe).withPropertyName("moshiKotlinProbeFiles")
    inputs.files(exposedCoreProbe).withPropertyName("exposedCoreProbeFiles")
    inputs.files(kotlinxCollectionsImmutableProbe).withPropertyName("kotlinxCollectionsImmutableProbeFiles")
    inputs.files(kotlinLoggingProbe).withPropertyName("kotlinLoggingProbeFiles")
    inputs.files(kotlinxHtmlProbe).withPropertyName("kotlinxHtmlProbeFiles")
    inputs.files(koinCoreProbe).withPropertyName("koinCoreProbeFiles")
    inputs.files(kotlinxCoroutinesCoreProbe).withPropertyName("kotlinxCoroutinesCoreProbeFiles")
    inputs.files(ktorServerCoreProbe).withPropertyName("ktorServerCoreProbeFiles")
    inputs.files(ktorServerTestHostProbe).withPropertyName("ktorServerTestHostProbeFiles")
    inputs.files(kotestAssertionsCoreProbe).withPropertyName("kotestAssertionsCoreProbeFiles")
    inputs.files(mockkProbe).withPropertyName("mockkProbeFiles")
    inputs.files(okioProbe).withPropertyName("okioProbeFiles")
    inputs.files(sqldelightRuntimeProbe).withPropertyName("sqldelightRuntimeProbeFiles")
    inputs.files(arrowFxCoroutinesProbe).withPropertyName("arrowFxCoroutinesProbeFiles")
    arrowCensusFiles.forEach { (artifact, files) ->
        inputs.files(files).withPropertyName("arrowCensusProbeFiles-$artifact")
    }
    inputs.files(kotlinxIoCoreProbe).withPropertyName("kotlinxIoCoreProbeFiles")
    inputs.files(cliktProbe).withPropertyName("cliktProbeFiles")
    inputs.files(kotlinResultProbe).withPropertyName("kotlinResultProbeFiles")
    inputs.files(kotlinCsvProbe).withPropertyName("kotlinCsvProbeFiles")
    inputs.files(ktomlCoreProbe).withPropertyName("ktomlCoreProbeFiles")
    inputs.files(kamlProbe).withPropertyName("kamlProbeFiles")
    inputs.files(kotlinRetryProbe).withPropertyName("kotlinRetryProbeFiles")
    inputs.files(mockitoKotlinProbe).withPropertyName("mockitoKotlinProbeFiles")
    inputs.files(mordantCoreProbe).withPropertyName("mordantCoreProbeFiles")
    inputs.files(kotlinpoetProbe).withPropertyName("kotlinpoetProbeFiles")
    inputs.files(kodeinDiProbe).withPropertyName("kodeinDiProbeFiles")
    inputs.files(assertkProbe).withPropertyName("assertkProbeFiles")
    inputs.files(striktCoreProbe).withPropertyName("striktCoreProbeFiles")
    inputs.files(turbineProbe).withPropertyName("turbineProbeFiles")
    inputs.files(ktorHttpProbe).withPropertyName("ktorHttpProbeFiles")
    inputs.files(kotestPropertyProbe).withPropertyName("kotestPropertyProbeFiles")
    inputs.files(ktormCoreProbe).withPropertyName("ktormCoreProbeFiles")
    inputs.files(wireRuntimeProbe).withPropertyName("wireRuntimeProbeFiles")
    inputs.files(kotlinInjectRuntimeProbe).withPropertyName("kotlinInjectRuntimeProbeFiles")
    inputs.files(multiplatformSettingsProbe).withPropertyName("multiplatformSettingsProbeFiles")
    inputs.files(kermitProbe).withPropertyName("kermitProbeFiles")
    inputs.files(kotlinxSerializationCborProbe).withPropertyName("kotlinxSerializationCborProbeFiles")
    inputs.files(benasherUuidProbe).withPropertyName("benasherUuidProbeFiles")
    // Everything the argument provider below needs, captured at configuration time. A
    // CommandLineArgumentProvider is part of the task state the configuration cache serializes: reading a
    // script-level val from inside it drags the build-script object along, and dereferencing `rootProject`
    // from inside it captures the live Project. Both were measured directly on this exact lambda.
    // Laziness is preserved where it mattered -- each fixture jar stays a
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
    val koinModuleFixtureJarFile = koinModuleFixtureJar.flatMap { it.archiveFile }
    val ktorGlueFixtureJarFile = ktorGlueFixtureJar.flatMap { it.archiveFile }
    val skewFixtureKt25JarFile = skewFixtureKt25Jar.flatMap { it.archiveFile }
    val skewFixtureKt24JarFile = skewFixtureKt24Jar.flatMap { it.archiveFile }
    val skewFixtureKt23JarFile = skewFixtureKt23Jar.flatMap { it.archiveFile }
    val skewFixtureKt22JarFile = skewFixtureKt22Jar.flatMap { it.archiveFile }
    val skewFixtureKt21JarFile = skewFixtureKt21Jar.flatMap { it.archiveFile }
    val skewFixtureKt20JarFile = skewFixtureKt20Jar.flatMap { it.archiveFile }
    val skewFixtureKt19JarFile = skewFixtureKt19Jar.flatMap { it.archiveFile }
    val reachFixtureJarFile = reachFixtureJar.flatMap { it.archiveFile }
    val corruptFixtureJarFile = corruptFixtureJar.flatMap { it.archiveFile }
    val okhttpProbeFiles = files(okhttpProbe)
    val dataObjectFixtureJarFile = dataObjectFixtureJar.flatMap { it.archiveFile }
    val capturedSuspendFixtureJarFile = capturedSuspendFixtureJar.flatMap { it.archiveFile }
    val http4kProbeFiles = files(http4kProbe)
    val http4kFormatJacksonProbeFiles = files(http4kFormatJacksonProbe)
    val requestBodyFixtureJarFile = requestBodyFixtureJar.flatMap { it.archiveFile }
    val kotlinxDatetimeProbeFiles = files(kotlinxDatetimeProbe)
    val multifileFixtureJarFile = multifileFixtureJar.flatMap { it.archiveFile }
    val nameSplitFixtureJarFile = nameSplitFixtureJar.flatMap { it.archiveFile }
    val trailingBlockFixtureJarFile = trailingBlockFixtureJar.flatMap { it.archiveFile }
    val annotationFixtureJarFile = annotationFixtureJar.flatMap { it.archiveFile }
    val a1FixtureJarFile = a1FixtureJar.flatMap { it.archiveFile }
    val surfaceFixtureJarFile = surfaceFixtureJar.flatMap { it.archiveFile }
    val companionFixtureJarFile = companionFixtureJar.flatMap { it.archiveFile }
    val defaultBridgeFixtureJarFile = defaultBridgeFixtureJar.flatMap { it.archiveFile }
    val varargFixtureJarFile = varargFixtureJar.flatMap { it.archiveFile }
    val reflectiveTargetFixtureJarFile = reflectiveTargetFixtureJar.flatMap { it.archiveFile }
    val plainOnlyFixtureJarFile = plainOnlyFixtureJar.flatMap { it.archiveFile }
    val actualTypeAliasFixtureJarFile = actualTypeAliasFixtureJar.flatMap { it.archiveFile }
    val actualMonoAliasFixtureJarFile = actualMonoAliasFixtureJar.flatMap { it.archiveFile }
    val atomicfuProbeFiles = files(atomicfuProbe)
    val kotlinxSerializationCoreProbeFiles = files(kotlinxSerializationCoreProbe)
    val ktorClientCoreProbeFiles = files(ktorClientCoreProbe)
    val kotlinxSerializationJsonProbeFiles = files(kotlinxSerializationJsonProbe)
    val jacksonModuleKotlinProbeFiles = files(jacksonModuleKotlinProbe)
    val moshiKotlinProbeFiles = files(moshiKotlinProbe)
    val exposedCoreProbeFiles = files(exposedCoreProbe)
    val kotlinxCollectionsImmutableProbeFiles = files(kotlinxCollectionsImmutableProbe)
    val kotlinLoggingProbeFiles = files(kotlinLoggingProbe)
    val kotlinxHtmlProbeFiles = files(kotlinxHtmlProbe)
    val koinCoreProbeFiles = files(koinCoreProbe)
    val kotlinxCoroutinesCoreProbeFiles = files(kotlinxCoroutinesCoreProbe)
    val ktorServerCoreProbeFiles = files(ktorServerCoreProbe)
    val ktorServerTestHostProbeFiles = files(ktorServerTestHostProbe)
    val kotestAssertionsCoreProbeFiles = files(kotestAssertionsCoreProbe)
    val mockkProbeFiles = files(mockkProbe)
    val okioProbeFiles = files(okioProbe)
    val sqldelightRuntimeProbeFiles = files(sqldelightRuntimeProbe)
    val arrowFxCoroutinesProbeFiles = files(arrowFxCoroutinesProbe)
    val arrowCensusProbeFiles = arrowCensusFiles.toMap()
    val arrowCensusProbeUnresolved = arrowCensusUnresolved.toMap()
    val arrowCensusRelease = kettleArrowRelease
    val arrowRatchetFile = layout.projectDirectory.file("src/test/resources/arrow-surface-ratchet.txt").asFile.absolutePath
    val arrowRatchetEnabled = providers.gradleProperty("kettle.arrowRatchet").getOrElse("false")
    val arrowCensusFile = layout.projectDirectory.file("arrow-census-modules.txt").asFile.absolutePath
    val kotlinxIoCoreProbeFiles = files(kotlinxIoCoreProbe)
    val cliktProbeFiles = files(cliktProbe)
    val kotlinResultProbeFiles = files(kotlinResultProbe)
    val kotlinCsvProbeFiles = files(kotlinCsvProbe)
    val ktomlCoreProbeFiles = files(ktomlCoreProbe)
    val kamlProbeFiles = files(kamlProbe)
    val kotlinRetryProbeFiles = files(kotlinRetryProbe)
    val mockitoKotlinProbeFiles = files(mockitoKotlinProbe)
    val mordantCoreProbeFiles = files(mordantCoreProbe)
    val kotlinpoetProbeFiles = files(kotlinpoetProbe)
    val kodeinDiProbeFiles = files(kodeinDiProbe)
    val assertkProbeFiles = files(assertkProbe)
    val striktCoreProbeFiles = files(striktCoreProbe)
    val turbineProbeFiles = files(turbineProbe)
    val ktorHttpProbeFiles = files(ktorHttpProbe)
    val kotestPropertyProbeFiles = files(kotestPropertyProbe)
    val ktormCoreProbeFiles = files(ktormCoreProbe)
    val wireRuntimeProbeFiles = files(wireRuntimeProbe)
    val kotlinInjectRuntimeProbeFiles = files(kotlinInjectRuntimeProbe)
    val multiplatformSettingsProbeFiles = files(multiplatformSettingsProbe)
    val kermitProbeFiles = files(kermitProbe)
    val kotlinxSerializationCborProbeFiles = files(kotlinxSerializationCborProbe)
    val benasherUuidProbeFiles = files(benasherUuidProbe)
    val evidenceRoot = layout.buildDirectory.get()
    val corruptEvidencePath =
        evidenceRoot.dir("evidence/30-corrupted-classfile-root-cause-fix").asFile.absolutePath
    val dataObjectEvidencePath =
        evidenceRoot.dir("evidence/31-data-object-derivation").asFile.absolutePath
    val requestBodyEvidencePath =
        evidenceRoot.dir("evidence/32-requestbody-fidelity-bytearray-abstract").asFile.absolutePath
    val multifileEvidencePath =
        evidenceRoot.dir("evidence/33-multifile-class-facade-merging").asFile.absolutePath
    val a1EvidencePath =
        evidenceRoot.dir("evidence/34.1-a1-tag-confusion-family-fix").asFile.absolutePath
    val companionEvidencePath =
        evidenceRoot.dir("evidence/38-companion-surface-backing").asFile.absolutePath
    val defaultBridgeEvidencePath =
        evidenceRoot.dir("evidence/39-default-parameter-bridge-exposure").asFile.absolutePath
    val varargEvidencePath =
        evidenceRoot.dir("evidence/40-generic-array-vararg-support").asFile.absolutePath
    val queryFacadeEvidencePath =
        evidenceRoot.dir("evidence/40.1-query-facade-supertype-fix").asFile.absolutePath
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
                "-Dkettle.koinModuleFixture.jar=" +
                    koinModuleFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt25.jar=" +
                    skewFixtureKt25JarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt24.jar=" +
                    skewFixtureKt24JarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt23.jar=" +
                    skewFixtureKt23JarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt22.jar=" +
                    skewFixtureKt22JarFile.get().asFile.absolutePath,
                "-Dkettle.skewFixture.kt21.jar=" +
                    skewFixtureKt21JarFile.get().asFile.absolutePath,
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
                "-Dkettle.capturedSuspendFixture.jar=" +
                    capturedSuspendFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.http4kJvm.files=${http4kProbeFiles.asPath}",
                "-Dkettle.http4kFormatJackson.files=${http4kFormatJacksonProbeFiles.asPath}",
                "-Dkettle.dataObjectEvidence.dir=$dataObjectEvidencePath",
                "-Dkettle.requestBodyFixture.jar=" +
                    requestBodyFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.requestBodyEvidence.dir=$requestBodyEvidencePath",
                "-Dkettle.kotlinxDatetimeJvm.files=${kotlinxDatetimeProbeFiles.asPath}",
                "-Dkettle.multifileEvidence.dir=$multifileEvidencePath",
                "-Dkettle.multifileFixture.jar=" +
                    multifileFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.nameSplitFixture.jar=" +
                    nameSplitFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.trailingBlockFixture.jar=" +
                    trailingBlockFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.annotationFixture.jar=" +
                    annotationFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.a1Fixture.jar=" +
                    a1FixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.a1Evidence.dir=$a1EvidencePath",
                "-Dkettle.surfaceFixture.jar=" +
                    surfaceFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.companionFixture.jar=" +
                    companionFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.companionEvidence.dir=$companionEvidencePath",
                "-Dkettle.defaultBridgeFixture.jar=" +
                    defaultBridgeFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.defaultBridgeEvidence.dir=$defaultBridgeEvidencePath",
                "-Dkettle.varargFixture.jar=" +
                    varargFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.reflectiveTargetFixture.jar=" +
                    reflectiveTargetFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.plainOnlyFixture.jar=" +
                    plainOnlyFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.varargEvidence.dir=$varargEvidencePath",
                "-Dkettle.actualTypeAliasFixture.jar=" +
                    actualTypeAliasFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.queryFacadeEvidence.dir=$queryFacadeEvidencePath",
                "-Dkettle.actualMonoAliasFixture.jar=" +
                    actualMonoAliasFixtureJarFile.get().asFile.absolutePath,
                "-Dkettle.atomicfuJvm.files=${atomicfuProbeFiles.asPath}",
                "-Dkettle.kotlinxSerializationCoreJvm.files=${kotlinxSerializationCoreProbeFiles.asPath}",
                "-Dkettle.ktorClientCoreJvm.files=${ktorClientCoreProbeFiles.asPath}",
                "-Dkettle.kotlinxSerializationJsonJvm.files=${kotlinxSerializationJsonProbeFiles.asPath}",
                "-Dkettle.jacksonModuleKotlinJvm.files=${jacksonModuleKotlinProbeFiles.asPath}",
                "-Dkettle.moshiKotlinJvm.files=${moshiKotlinProbeFiles.asPath}",
                "-Dkettle.exposedCoreJvm.files=${exposedCoreProbeFiles.asPath}",
                "-Dkettle.kotlinxCollectionsImmutableJvm.files=" +
                    kotlinxCollectionsImmutableProbeFiles.asPath,
                "-Dkettle.kotlinLoggingJvm.files=${kotlinLoggingProbeFiles.asPath}",
                "-Dkettle.kotlinxHtmlJvm.files=${kotlinxHtmlProbeFiles.asPath}",
                "-Dkettle.koinCoreJvm.files=${koinCoreProbeFiles.asPath}",
                "-Dkettle.kotlinxCoroutinesCoreJvm.files=${kotlinxCoroutinesCoreProbeFiles.asPath}",
                "-Dkettle.ktorServerCoreJvm.files=${ktorServerCoreProbeFiles.asPath}",
                "-Dkettle.ktorServerTestHostJvm.files=${ktorServerTestHostProbeFiles.asPath}",
                "-Dkettle.kotestAssertionsCoreJvm.files=${kotestAssertionsCoreProbeFiles.asPath}",
                "-Dkettle.mockkJvm.files=${mockkProbeFiles.asPath}",
                "-Dkettle.okioJvm.files=${okioProbeFiles.asPath}",
                "-Dkettle.sqldelightRuntimeJvm.files=${sqldelightRuntimeProbeFiles.asPath}",
                "-Dkettle.arrowFxCoroutinesJvm.files=${arrowFxCoroutinesProbeFiles.asPath}",
                "-Dkettle.arrowCensus.release=$arrowCensusRelease",
                "-Dkettle.arrowRatchet=$arrowRatchetEnabled",
                "-Dkettle.arrowRatchet.file=$arrowRatchetFile",
                "-Dkettle.arrowCensus.file=$arrowCensusFile",
                "-Dkettle.arrowCensus.modules=${arrowCensusProbeFiles.keys.joinToString(",")}",
            ) + arrowCensusProbeFiles.map { (artifact, probeFiles) ->
                "-Dkettle.arrowCensus.$artifact.files=${probeFiles.asPath}"
            } + arrowCensusProbeUnresolved.map { (artifact, unresolved) ->
                "-Dkettle.arrowCensus.$artifact.unresolved=${unresolved.get()}"
            } + listOf(
                "-Dkettle.kotlinxIoCoreJvm.files=${kotlinxIoCoreProbeFiles.asPath}",
                "-Dkettle.cliktJvm.files=${cliktProbeFiles.asPath}",
                "-Dkettle.kotlinResultJvm.files=${kotlinResultProbeFiles.asPath}",
                "-Dkettle.kotlinCsvJvm.files=${kotlinCsvProbeFiles.asPath}",
                "-Dkettle.ktomlCoreJvm.files=${ktomlCoreProbeFiles.asPath}",
                "-Dkettle.kamlJvm.files=${kamlProbeFiles.asPath}",
                "-Dkettle.kotlinRetryJvm.files=${kotlinRetryProbeFiles.asPath}",
                "-Dkettle.mockitoKotlinJvm.files=${mockitoKotlinProbeFiles.asPath}",
                "-Dkettle.mordantCoreJvm.files=${mordantCoreProbeFiles.asPath}",
                "-Dkettle.kotlinpoetJvm.files=${kotlinpoetProbeFiles.asPath}",
                "-Dkettle.kodeinDiJvm.files=${kodeinDiProbeFiles.asPath}",
                "-Dkettle.assertkJvm.files=${assertkProbeFiles.asPath}",
                "-Dkettle.striktCoreJvm.files=${striktCoreProbeFiles.asPath}",
                "-Dkettle.turbineJvm.files=${turbineProbeFiles.asPath}",
                "-Dkettle.ktorHttpJvm.files=${ktorHttpProbeFiles.asPath}",
                "-Dkettle.kotestPropertyJvm.files=${kotestPropertyProbeFiles.asPath}",
                "-Dkettle.ktormCoreJvm.files=${ktormCoreProbeFiles.asPath}",
                "-Dkettle.wireRuntimeJvm.files=${wireRuntimeProbeFiles.asPath}",
                "-Dkettle.kotlinInjectRuntimeJvm.files=${kotlinInjectRuntimeProbeFiles.asPath}",
                "-Dkettle.multiplatformSettingsJvm.files=${multiplatformSettingsProbeFiles.asPath}",
                "-Dkettle.kermitJvm.files=${kermitProbeFiles.asPath}",
                "-Dkettle.kotlinxSerializationCborJvm.files=${kotlinxSerializationCborProbeFiles.asPath}",
                "-Dkettle.benasherUuidJvm.files=${benasherUuidProbeFiles.asPath}",
                "-Dkettle.ktorGlueFixture.jar=" +
                    ktorGlueFixtureJarFile.get().asFile.absolutePath,
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}

// `./gradlew :kettle-testkit:checkTastyMembers -Pjar=<derived jar> -PknownGaps=<file> -Pclasspath=<jar>:<jar>`: the
// static member check over one derived jar (see docs/contributing/tasty-member-check.md); the community build runs it.
tasks.register<JavaExec>("checkTastyMembers") {
    group = "verification"
    description = "Fails when a derived jar's TASTy declares a member that no class file provides."
    classpath(sourceSets.main.get().runtimeClasspath, configurations.testRuntimeClasspath)
    mainClass.set("halotukozak.kettle.testkit.TastyMemberExistenceMainKt")
    val derivedJar = providers.gradleProperty("jar").orNull
    val knownGaps = providers.gradleProperty("knownGaps").orElse("-").get()
    val entries = providers.gradleProperty("classpath").orElse("").get().split(File.pathSeparator).filter { it.isNotBlank() }
    if (derivedJar != null) args(listOf(derivedJar, knownGaps) + entries)
}
