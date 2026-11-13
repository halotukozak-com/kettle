// kettle-runtime is built (and published) against a single, fixed Scala version -- kettleScalaLtsVersion,
// which is now 3.9.0 (collapsed with kettleScalaLatestVersion by this session's LTS bump; see
// gradle.properties). Pinning a different scalaVersion here would make Ivy's conflict resolution pick
// kettle-runtime's transitive scala3-library_3:3.9.0 over this project's own pinned scala-library, while
// sbt still invokes the older compiler -- a real TASTy major/minor mismatch, not a hypothetical one.
ThisBuild / scalaVersion := "3.9.0"

ThisBuild / scalacOptions ++= Seq("-feature", "-deprecation", "-unchecked", "-Werror")
name := "kettle-coroutines-showcase"
version := "0.1.0"

// Resolves kettle-runtime (../consumer-showcase/project/plugins.sbt already points kettle-sbt-plugin's own
// addSbtPlugin resolver at the same repo; this one is for THIS project's own libraryDependencies).
resolvers +=
  "kettle-test-repo".at(file(sys.props.getOrElse("kettle.repo.dir", "../../build/kettle-test-repo")).toURI.toString)

// TEMP (this dev environment only, Maven Central was 429-rate-limited this session): Google's read-only
// mirror of the same artifacts. Remove once confirmed unnecessary on a normal network.
resolvers += "google-maven-mirror".at("https://maven-central.storage-download.googleapis.com/maven2/")

libraryDependencies ++= Seq(
  // Real, published, straight from Maven Central -- substituted with Kettle-derived TASTY-carrying jars by
  // the one addSbtPlugin line in project/plugins.sbt, exactly like ../consumer-showcase's Arrow/http4k/etc.
  // kotlin-stdlib excluded transitively -- see the plain-kotlin-stdlib dependency below for why.
  ("org.jetbrains.kotlinx" % "kotlinx-coroutines-core-jvm" % "1.8.0")
    .exclude("org.jetbrains.kotlin", "kotlin-stdlib"),
  // "provided" (compile-time only, never on the runtime classpath): kettle-runtime's own compiled bytecode
  // (below) was built against a Kettle-DERIVED kotlin-stdlib (Scala-object-shaped singletons, e.g.
  // `kotlin.coroutines.EmptyCoroutineContext`'s MODULE$ pattern -- see kettle-runtime/build.gradle.kts's
  // `deriveStdlibJar`/`derivedStdlibJar` and its own comment on the published `derived-stdlib` classifier
  // artifact). A Gradle project-dependency on kettle-runtime gets that classifier artifact automatically via
  // variant-aware resolution; a plain Maven/sbt coordinate dependency does not, so it must be requested
  // explicitly (next line) -- and the plain jar must be KEPT OFF the runtime classpath, or having both the
  // derived and plain shapes of the same classes present non-deterministically shadows one another
  // (kettle-coroutines-runtime/build.gradle.kts measured this as a real ClassCastException). "provided"
  // still satisfies Main.scala's own compile-time references to raw `kotlin.*` types (e.g. `kotlin.Unit.INSTANCE`).
  "org.jetbrains.kotlin" % "kotlin-stdlib" % "2.4.0" % "provided",
  // kettle-runtime is pure hand-written Scala, never derived -- every derived suspend-function signature's
  // return type references halotukozak.kettle.runtime.CoroutineSuspended, so this is a genuine compile+runtime
  // dependency, not something kettle-sbt-plugin substitutes.
  "com.halotukozak" % "kettle-runtime" % "0.1.0-SNAPSHOT",
  // The derived-stdlib classifier artifact itself -- see the "provided" comment above. Runtime-only: it
  // must NOT reach the Compile classpath, or scalac resolves `kotlin.Unit` et al. against ITS
  // Scala-object-shaped view instead of the plain, class-shaped view kotlinx-coroutines-core-jvm's own
  // derivation (and this file's plain Kotlin-interop code, e.g. `kotlin.Unit.INSTANCE`) was built against.
  ("com.halotukozak" % "kettle-runtime" % "0.1.0-SNAPSHOT" % Runtime).classifier("derived-stdlib"),
)

Compile / run / fork := true
Compile / mainClass := Some("kettle.coroutines.showcase.Main")
