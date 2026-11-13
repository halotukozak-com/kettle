// Points at the SAME build-local Maven repo `run.sh` step 1 publishes Kettle's own modules into
// (`build/kettle-test-repo`), resolved relative to the current working directory, exactly two levels above
// the repo root -- mirrors ../consumer-showcase/project/plugins.sbt verbatim.
resolvers +=
  "kettle-test-repo".at(file(sys.props.getOrElse("kettle.repo.dir", "../../build/kettle-test-repo")).toURI.toString)

addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" % "0.1.0-SNAPSHOT")
