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
  // NOT here: org.http4k:http4k-core, org.jetbrains.kotlinx:kotlinx-datetime-jvm, com.squareup.okhttp3:okhttp-jvm.
  // Three SEPARATE, real, measured Kettle engine gaps (not this example's bug) make all three impossible
  // to depend on today -- see README.md "What this found" for the full list (five distinct findings).
  // The REST server AND client below both use plain JDK APIs (com.sun.net.httpserver.HttpServer,
  // java.net.http.HttpClient) instead; date/time logic uses plain java.time.
)

// Forces a genuinely separate JVM for `run` -- rung-3 evidence, not a Kettle requirement, mirroring
// every other real-tool example/test in this repo (SbtPluginFixture.writeArrowConsumer and friends).
Compile / run / fork := true
Compile / mainClass := Some("kettle.consumer.showcase.Main")
