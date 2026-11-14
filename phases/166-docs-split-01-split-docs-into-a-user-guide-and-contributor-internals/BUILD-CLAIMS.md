# Build-claim table

| claim | file | proof |
|---|---|---|
| plugin id `com.halotukozak.kettle` | docs/guide/usage.md | kettle-gradle-plugin/build.gradle.kts:27 |
| plugin id `com.halotukozak.kettle.consumer` | docs/guide/usage.md | kettle-gradle-plugin/build.gradle.kts:33 |
| `./gradlew jar`, `./gradlew compileScala` | docs/guide/usage.md | standard java/scala plugin tasks; not a Kettle-registered task |
| `./gradlew kettleDoctor` | docs/guide/troubleshooting.md | kettle-gradle-plugin/.../KettleConsumerGradlePlugin.kt:71 `tasks.register("kettleDoctor", ...)` |
| `sbt kettleDoctor` | docs/guide/troubleshooting.md | kettle-sbt-plugin/.../KettlePlugin.scala:32 (`taskKey`), :91 |
| `mill <module>.kettleDoctor` | docs/guide/troubleshooting.md | kettle-mill-plugin/.../KettleModule.scala:146 `def kettleDoctor(): Command[Unit]` |
| `addSbtPlugin("com.halotukozak" % "kettle-sbt-plugin" ...)` | usage.md, supported.md | kettle-sbt-plugin/build.sbt:12 (organization), :31 (name) |
| `kettle-mill-plugin_mill1_3` | usage.md | kettle-mill-plugin/build.mill:27 artifactName, :31 platformSuffix `_mill1` plus Scala suffix |
| `kettleCacheRoot`, `KETTLE_CACHE_DIR`, `-Dkettle.cache.dir`, default `~/.kettle/consumer-cache` | configuration.md, usage.md | KettlePlugin.scala:111-116; KettleModule.scala:44-49 |
| `kettleToolRepo`, `KETTLE_TOOL_REPO`, `-Dkettle.tool.repo`, empty disables | configuration.md, usage.md | KettlePlugin.scala:29,109-110; KettleModule.scala:37-40,63 |
| Gradle plugins have no cache/tool-repo setting | configuration.md | no match for those names under kettle-gradle-plugin/src/main |
| `Compile / run / fork := true` | usage.md | existing sbt text; not re-verified by a build file |
| `scala-cli export --power --sbt|--mill -o DIR SRC` | usage.md | ScalaCliExportSbtTest.kt:78, ScalaCliExportMillTest.kt:79 (corrected: `--power` added) |
| `doctor` "not attempted" | supported.md, feature-parity.md | contradicted by the three kettleDoctor registrations above; rows removed |
