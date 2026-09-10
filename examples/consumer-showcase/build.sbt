ThisBuild / scalaVersion := "3.3.8" // the same LTS floor arrow-showcase/feature-showcase target
name := "kettle-consumer-showcase"
version := "0.1.0"

// Four real, independently-published Kotlin/Java-interop libraries, straight from Maven Central --
// NONE of them built, vendored, or touched by Kettle in any way. The ONE line in project/plugins.sbt
// (`addSbtPlugin("dev.kettle" % "kettle-sbt-plugin" % ...)`) is what substitutes Kettle-derived,
// TASTY-carrying jars for these on BOTH the Compile and Runtime classpaths -- see README.md for why each
// one was picked (and, just as importantly, why Ktor was NOT: it is built almost entirely on
// `suspend fun`, and Kotlin coroutines have zero representable Scala 3 shape -- a permanent, explicit
// Kettle scope decision, not a gap -- see docs/FEATURE_PARITY.md).
libraryDependencies ++= Seq(
  // Real published Arrow. sbt/Ivy has no Gradle variant selection, so the JVM artifact Gradle itself
  // variant-selects to is named directly -- the SAME coordinate SBT-04/MILL-03's own delivery tests use.
  "io.arrow-kt" % "arrow-core-jvm" % "2.2.3",
  // Arrow declares kotlin-stdlib as a runtime-only dependency, so it may be absent from the resolved
  // compile classpath on its own -- but Arrow's derived TASTY references kotlin.jvm.functions.FunctionN,
  // which scalac must see as a Java-interop class. KotlinJarClassifier passes this jar through
  // byte-unchanged, it does not derive it.
  "org.jetbrains.kotlin" % "kotlin-stdlib" % "2.4.0",
  // Phase 34 (v1.4): the three real libraries the four Phase 30-33 engine fixes make usable again --
  // data object (DATAOBJ-01/02, Phase 31), kotlinx-datetime multi-file-class merge (MULTIFILE-01/02,
  // Phase 33), ByteArray overloads + wrongly-abstract flags (BYTEARRAY-01/02 + ABSTRACT-01/02, Phase 32).
  // See README.md "What this found" for what's fixed vs still residual (the A1 family + Phase 33's two
  // new findings, both pre-existing and unrelated to these four fixes, routed to v1.5).
  "org.http4k" % "http4k-core" % "6.58.0.0",
  "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.8.0",
  "com.squareup.okhttp3" % "okhttp-jvm" % "5.5.0",
)

// Forces a genuinely separate JVM for `run` -- rung-3 evidence, not a Kettle requirement, mirroring
// every other real-tool example/test in this repo (SbtPluginFixture.writeArrowConsumer and friends).
Compile / run / fork := true
Compile / mainClass := Some("kettle.consumer.showcase.Main")
