// Points at the SAME build-local Maven repo `run.sh` step 1 publishes Kettle's own modules into
// (`build/kettle-test-repo`, `<repo-root>/build/kettle-test-repo`) -- resolved relative to the CURRENT
// WORKING DIRECTORY sbt is launched from, which `run.sh` always sets to this directory
// (`examples/consumer-showcase/`) before invoking `sbt`, exactly two levels above the repo root.
// Overridable for a checkout laid out differently: `sbt -Dkettle.repo.dir=/abs/path run`.
resolvers +=
  "kettle-test-repo".at(file(sys.props.getOrElse("kettle.repo.dir", "../../build/kettle-test-repo")).toURI.toString)

// The ONE line this whole example is about: a bare `addSbtPlugin` substitutes Kettle-derived
// (TASTY-carrying) jars for the real, unmodified, already-published Kotlin libraries `build.sbt` below
// depends on -- on BOTH the Compile and Runtime classpaths, with no other Kettle line anywhere in this
// project. See `kettle-sbt-plugin/src/main/scala/halotukozak/kettle/sbt/KettlePlugin.scala` for the mechanism
// (trigger = allRequirements; its own `kettleToolRepo` default already points at the SAME
// `build/kettle-test-repo`, baked in at the plugin's own publish time, so nothing further needs wiring
// here for the plugin's own `com.halotukozak:kettle-consumer` tool dependency).
addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "0.1.0-SNAPSHOT")
