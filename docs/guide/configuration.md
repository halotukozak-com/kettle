# Configuration

The settings an adopter can change. Most builds need none of them: both Gradle plugins and the sbt and Mill
integrations work with their defaults. The per-tool setup is in [`usage.md`](usage.md).

## Settings

These apply to the consumer-side sbt plugin and the Mill module. The Gradle plugins have no equivalent: the
author-side plugin has no configuration block, and the consumer-side plugin keeps derived jars in Gradle's own
transform cache.

| Name | What it controls | Default | Where it applies |
|---|---|---|---|
| `kettleCacheRoot` setting, `KETTLE_CACHE_DIR` environment variable, `-Dkettle.cache.dir` system property | the directory of the on-disk `DerivedJarCache` that holds derived jars | `<user.home>/.kettle/consumer-cache` | sbt (`kettleCacheRoot` setting), Mill (`kettleCacheRoot` on the module) |
| `kettleToolRepo` setting, `KETTLE_TOOL_REPO` environment variable, `-Dkettle.tool.repo` system property | the repository URL the `kettle-consumer` tool artifact resolves from; an empty value adds no repository | a default built into the plugin (`KettleBuildInfo.defaultToolRepo`) | sbt (`kettleToolRepo` setting), Mill (`kettleToolRepo` on the module) |

The value comes from the environment variable if it is set, otherwise from the system property, otherwise from the
default.

## Versions

The Kotlin and Scala 3 versions are your own: Kettle reads the Kotlin jars on your classpath and the Scala 3
version your build already uses. Which combinations are tested is in [`../COMPATIBILITY.md`](../COMPATIBILITY.md).

## Forked `run` on sbt

For `run` to see the derived jars on sbt, it has to run in a forked JVM: set `Compile / run / fork := true`.
This is described in [`usage.md`](usage.md).
