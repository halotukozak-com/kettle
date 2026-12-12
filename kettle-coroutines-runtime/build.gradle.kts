import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    scala
    id("org.jetbrains.kotlin.jvm")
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

val runtimeScalaVersion: String = findTypedProperty<String>("scalaTestVersion")
    ?: findTypedProperty<String>("kettleScalaLtsVersion")
    ?: error("Neither -PscalaTestVersion nor kettleScalaLtsVersion (gradle.properties) is set")

scala {
    scalaVersion = runtimeScalaVersion
}

val kotlinVersion: String = findTypedProperty<String>("kotlinVersion")
    ?: findTypedProperty<String>("kettleKotlinVersion")
    ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// kotlin-stdlib is compileOnly, not implementation: at RUNTIME this module relies solely on
// kettle-runtime's own derived-stdlib artifact (published as an extra runtimeElements file, see
// kettle-runtime/build.gradle.kts) for kotlin-stdlib classes. Having BOTH that derived jar AND a
// separately-resolved plain kotlin-stdlib jar on the same runtime classpath non-deterministically shadows
// this module's own compiled bytecode -- confirmed, measured as a real ClassCastException. The transitive
// kotlin-stdlib kotlinx-coroutines-core itself depends on must be excluded for the same reason.
dependencies {
    implementation(project(":kettle-runtime"))
    implementation(libs.kotlinx.coroutines.core.jvm) {
        exclude(group = "org.jetbrains.kotlin", module = "kotlin-stdlib")
    }
    compileOnly("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")
    // Only the Kotlin test fixture needs the stdlib at compile time; at runtime the derived stdlib from
    // kettle-runtime stays the sole copy.
    testCompileOnly("org.jetbrains.kotlin:kotlin-stdlib:$kotlinVersion")

    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(project(":kettle-testkit"))
}

// Mirrors kettle-testkit's own scalaOracle configuration, pinned to this module's own active leg --
// FlowReifiedNegativeControlTest reuses ScalaOracle directly rather than re-implementing its compiler
// isolation.
val scalaOracle = resolvableProbe("scalaOracle")

dependencies {
    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$runtimeScalaVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$runtimeScalaVersion")
}

val kettleConsumerTool = kettleConsumerTool()

val deriveCoroutinesJar = tasks.register("deriveCoroutinesJar", DeriveKettleJar::class) {
    group = "kettle"
    description = "Derives TASTy for the whole real kotlinx-coroutines-core-jvm jar"

    sourceJar.from(
        configurations.named("runtimeClasspath").map { cp ->
            val matches = cp.filter { it.name.startsWith("kotlinx-coroutines-core-jvm-") }
            check(matches.files.size == 1) {
                "Kettle: expected exactly one kotlinx-coroutines-core-jvm jar on runtimeClasspath, found ${matches.files}"
            }
            matches
        },
    )
    toolClasspath.from(kettleConsumerTool)
    classpathRoots.from(
        configurations.named("runtimeClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlinx-coroutines-core-jvm-") || it.name.startsWith("kotlin-stdlib-") }
        },
    )
    launcher.set(jdk25Launcher())
    derivedJar.set(layout.buildDirectory.file("kettle-derived/kotlinx-coroutines-core-jvm-derived.jar"))
    report.set(layout.buildDirectory.file("kettle-derived/derivation-report.txt"))
}

// Derived jar first, so scalac/the JVM see the fully-derived kotlinx-coroutines-core-jvm (every type's real
// TASTY, including declaration-site variance) before the plain, undecorated coroutines jar.
val derivedCoroutinesJar = files(deriveCoroutinesJar.flatMap { it.derivedJar })

sourceSets.named("main") {
    compileClasspath = derivedCoroutinesJar + compileClasspath
    runtimeClasspath = derivedCoroutinesJar + runtimeClasspath
}
sourceSets.named("test") {
    compileClasspath = derivedCoroutinesJar + compileClasspath
    runtimeClasspath = derivedCoroutinesJar + runtimeClasspath
}

tasks.named<ScalaCompile>("compileScala") {
    dependsOn(deriveCoroutinesJar)
}

tasks.named<ScalaCompile>("compileTestScala") {
    dependsOn(deriveCoroutinesJar)
    // Kotlin test fixtures (src/test/kotlin) are compiled first and put on the Scala test classpath.
    dependsOn(tasks.named("compileTestKotlin"))
    classpath += files(tasks.named("compileTestKotlin").map { it.outputs.files })
}

tasks.test {
    useJUnitPlatform()
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
    // Gradle's Test task enables -ea by default, which auto-enables kotlinx.coroutines' debug agent -- it
    // renames the running thread to append "@coroutine#N" for the duration of a coroutine body, which
    // breaks a same-thread identity assertion (Dispatchers.Unconfined) that has nothing to do with debugging.
    systemProperty("kotlinx.coroutines.debug", "off")
    dependsOn(deriveCoroutinesJar)
    val derivedJarFile = deriveCoroutinesJar.flatMap { it.derivedJar }
    val reportFile = deriveCoroutinesJar.flatMap { it.report }
    val plainJarFiles = files(
        configurations.named("runtimeClasspath").map { cp ->
            cp.filter { it.name.startsWith("kotlinx-coroutines-core-jvm-") }
        },
    )
    inputs.file(derivedJarFile).withPropertyName("kettleCoroutinesDerivedJar")
    inputs.file(reportFile).withPropertyName("kettleCoroutinesDerivationReport")
    inputs.files(plainJarFiles).withPropertyName("kettleCoroutinesPlainJar")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.coroutines.derivedJar=${derivedJarFile.get().asFile.absolutePath}",
                "-Dkettle.coroutines.derivationReport=${reportFile.get().asFile.absolutePath}",
                "-Dkettle.coroutines.plainJar=${plainJarFiles.singleFile.absolutePath}",
            )
        },
    )
    val scalaOracleFiles = files(scalaOracle)
    val scalaOracleVersion = runtimeScalaVersion
    // The MAIN source set's own runtime classpath (derived coroutines jar + kotlinx-coroutines-core-jvm +
    // kotlin-stdlib) -- NOT the test runtime classpath. The test runtime classpath transitively carries
    // kettle-testkit's own tasty-query dependency, which drags a DIFFERENT scala3-library version (3.8.3)
    // onto the classpath; combined with ScalaOracle's own isolated scala3-library jar for this leg, dotc
    // fails with "package scala contains object and package with same name: caps" (measured on the 3.3.8
    // leg). The probed Probe.scala snippet only ever needs kotlinx.coroutines.flow.Flow/FlowKt, which the
    // main runtime classpath alone already provides.
    val mainRuntimeClasspathFiles = sourceSets.main.get().runtimeClasspath
    // The test COMPILE classpath in the RAW view (plain kotlin-stdlib, where kotlin.Unit is a class), for
    // oracle probes about classfile-read signatures. The scala libraries and the testkit's tasty-query are
    // dropped for the same dotc-isolation reason as above.
    val rawViewClasspathFiles = sourceSets.test.get().compileClasspath.filter { f ->
        listOf("scala3-library", "scala-library", "tasty-query", "kettle-testkit").none { f.name.startsWith(it) }
    }
    inputs.files(scalaOracleFiles).withPropertyName("kettleScalaOracleClasspath")
    inputs.files(rawViewClasspathFiles).withPropertyName("kettleRawViewClasspath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracleFiles.asPath}",
                "-Dkettle.scalaOracle.version=$scalaOracleVersion",
                "-Dkettle.coroutines.testClasspath=${mainRuntimeClasspathFiles.asPath}",
                "-Dkettle.coroutines.rawViewClasspath=${rawViewClasspathFiles.asPath}",
            )
        },
    )
}
