ThisBuild / scalaVersion := "3.3.8" // the same LTS floor arrow-showcase/feature-showcase target
ThisBuild / scalacOptions ++= Seq("-feature", "-deprecation", "-unchecked", "-Werror")
name := "kettle-consumer-showcase"
version := "0.1.0"

// Four real, independently-published Kotlin/Java-interop libraries, straight from Maven Central --
// NONE of them built, vendored, or touched by Kettle in any way. The ONE line in project/plugins.sbt
// (`addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % ...)`) is what substitutes Kettle-derived,
// TASTY-carrying jars for these on BOTH the Compile and Runtime classpaths -- see README.md for why each
// one was picked (and, just as importantly, why Ktor is NOT: `suspend fun`/`kotlinx-coroutines` are fully
// supported -- see ../coroutines-showcase/ -- but Ktor itself is built on Kotlin
// Multiplatform `expect`/`actual`, a separate, still-permanent out-of-scope boundary).
libraryDependencies ++= Seq(
  // Real published Arrow. sbt/Ivy has no Gradle variant selection, so the JVM artifact Gradle itself
  // variant-selects to is named directly -- the same coordinate the sbt and Mill delivery tests use.
  "io.arrow-kt" % "arrow-core-jvm" % "2.2.3",
  // Arrow declares kotlin-stdlib as a runtime-only dependency, so it may be absent from the resolved
  // compile classpath on its own -- but Arrow's derived TASTY references kotlin.jvm.functions.FunctionN,
  // which scalac must see as a Java-interop class. KotlinJarClassifier passes this jar through
  // byte-unchanged, it does not derive it.
  "org.jetbrains.kotlin" % "kotlin-stdlib" % "2.4.0",
  // Three real libraries exercising: data object, kotlinx-datetime multi-file-class merge, and
  // ByteArray overloads + wrongly-abstract flags.
  // See README.md "What this found" for what's fixed vs still residual (the A1 family plus two
  // further pre-existing findings, unrelated to these fixes).
  "org.http4k" % "http4k-core" % "6.58.0.0",
  "org.jetbrains.kotlinx" % "kotlinx-datetime-jvm" % "0.8.0",
  // Real, measured Kettle engine finding: `okio.ByteString` implements `Comparable<ByteString>` --
  // an applied-type INTERFACE in a class's own PARENT position, the SAME pre-existing A1 tag-confusion
  // family (`scala.MatchError: 162`/`APPLIEDtpt`) as `okhttp3.Handshake` and
  // `org.http4k.routing.Wildcard`. Because okio-jvm carries real Kotlin metadata, Kettle's sbt
  // classpath override derives it unconditionally alongside okhttp-jvm -- and merely RESOLVING (never
  // calling a member of) ANY overload of the real, backed `okhttp3.RequestBody` companion's `create(...)`
  // cluster forces dotc to complete every candidate overload's parameter types, including the
  // `(MediaType, ByteString)` one, crashing on the Kettle-derived `okio/ByteString.tasty`.
  // `RequestBodyConsumerProofTest`'s own isolated harness never hits this: it derives ONLY okhttp-jvm,
  // keeping okio-jvm as the real, unmodified sibling jar on its probe classpath. Excluded here from
  // okhttp-jvm's own managed resolution below and re-added as a real, UNMANAGED jar (see `OkioReal`) --
  // Kettle's classpath override only rewrites managed classpaths, never `unmanagedJars` -- reproducing that
  // same real-okio shape. Real, measured, new; tracked alongside the already-known
  // `okhttp3.MediaType` A1 manifestation (see README.md "What this found").
  ("com.squareup.okhttp3" % "okhttp-jvm" % "5.5.0").exclude("com.squareup.okio", "okio-jvm"),
)

// A hidden Ivy configuration that resolves the REAL, unmodified `okio-jvm` jar WITHOUT it ever appearing on
// `externalDependencyClasspath`/`managedClasspath` -- the two classpaths `KettleClasspathOverride.substitute`
// rewrites. Merged back into `unmanagedJars` below, which Kettle's override never touches, so this jar stays
// byte-identical to what Maven Central published (see the `okio-jvm` exclude comment above for why).
val OkioReal = config("okioReal").hide

ivyConfigurations += OkioReal

libraryDependencies += "com.squareup.okio" % "okio-jvm" % "3.18.1" % OkioReal

Compile / unmanagedJars ++= ShowcaseClasspath.classpath(
  update.value.select(configurationFilter(OkioReal.name)).filter(_.getName.startsWith("okio-jvm")),
  fileConverter.value,
)

Runtime / unmanagedJars ++= ShowcaseClasspath.classpath(
  update.value.select(configurationFilter(OkioReal.name)).filter(_.getName.startsWith("okio-jvm")),
  fileConverter.value,
)

// Forces a genuinely separate JVM for `run` -- rung-3 evidence, not a Kettle requirement, mirroring
// every other real-tool example/test in this repo (SbtPluginFixture.writeArrowConsumer and friends).
Compile / run / fork := true
Compile / mainClass := Some("kettle.consumer.showcase.Main")
