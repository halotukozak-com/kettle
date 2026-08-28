import org.gradle.api.tasks.testing.logging.TestExceptionFormat

plugins {
    id("org.jetbrains.kotlin.jvm")
}

kotlin {
    jvmToolchain(21)
    compilerOptions {
        // CompilerPluginRegistrar/CommandLineProcessor/IrGenerationExtension are all marked
        // @ExperimentalCompilerApi by the Kotlin compiler itself; this module's whole purpose is to
        // implement them, so the opt-in is project-wide rather than repeated per file.
        freeCompilerArgs.add("-opt-in=org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
    }
}

// VERSCFG-02: the single Kotlin version knob (default kettleKotlinVersion in gradle.properties,
// -PkotlinVersion=<X> to override). Deliberately a hand-built coordinate string rather than a version-catalog
// alias: alias versions are baked in at TOML-parse time and cannot be overridden per invocation.
val kotlinVersion: String =
    (findProperty("kotlinVersion") as String?)
        ?: (findProperty("kettleKotlinVersion") as String?)
        ?: error("Neither -PkotlinVersion nor kettleKotlinVersion (gradle.properties) is set")

// INFRA-01 / EMIT-03: which Scala 3 version the acceptance oracle runs with. 03-07's acceptance tests in
// this module need ScalaOracle; wired now (mirrored verbatim from kettle-tasty-emitter) to avoid a second
// edit to this file in a later wave.
// VERSCFG-01: the default and both matrix legs live in gradle.properties
// (kettleScalaLatestVersion / kettleScalaLtsVersion); -PscalaTestVersion=<X> overrides per invocation.
val scalaTestVersion: String =
    (findProperty("scalaTestVersion") as String?)
        ?: (findProperty("kettleScalaLatestVersion") as String?)
        ?: error("Neither -PscalaTestVersion nor kettleScalaLatestVersion (gradle.properties) is set")

val scalaOracle =
    configurations.create("scalaOracle") {
        isCanBeConsumed = false
        isCanBeResolved = true
    }

dependencies {
    compileOnly("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // SPI only — must NOT leak transitively (INFRA-04)
    implementation(project(":kettle-model"))
    implementation(project(":kettle-mapper"))
    implementation(project(":kettle-tasty-emitter"))

    testImplementation("org.jetbrains.kotlin:kotlin-compiler:$kotlinVersion") // tests need the compiler on the runtime classpath
    testImplementation(libs.kctfork.core)
    testImplementation(libs.tasty.query) // TastyInspector's ClassSymbol return type is otherwise unresolvable
    testImplementation(libs.asm) // RuntimeContract's missingFrom() reflection fallback needs Type.getMethodDescriptor
    testImplementation(project(":kettle-testkit"))
    testImplementation(libs.junit.jupiter)
    testRuntimeOnly(libs.junit.platform.launcher)

    add("scalaOracle", "org.scala-lang:scala3-compiler_3:$scalaTestVersion")
    add("scalaOracle", "org.scala-lang:scala3-library_3:$scalaTestVersion")
}

tasks.test {
    useJUnitPlatform()
    maxHeapSize = "4g" // kctfork runs a full kotlinc in-process
    inputs.files(scalaOracle).withPropertyName("scalaOracleClasspath")
    jvmArgumentProviders.add(
        CommandLineArgumentProvider {
            listOf(
                "-Dkettle.scalaOracle.classpath=${scalaOracle.asPath}",
                "-Dkettle.scalaOracle.version=$scalaTestVersion",
            )
        },
    )
    testLogging {
        events("passed", "failed", "skipped")
        exceptionFormat = TestExceptionFormat.FULL
    }
}
