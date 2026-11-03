# Compatibility

A "Kotlin line" below means the version of `kotlinc` that compiled the Kotlin code Kettle reads
(consumer-side), or the compiler Kettle's own plugin runs inside while that code is being compiled
(author-side). Kettle's own build always uses one Kotlin version (`kettleKotlinVersion`), regardless of
which line it is testing against.

## Tested combinations

| Kotlin line | Kind | Scala 3 versions | Consumer-side (derive from a published jar) | Author-side compiler plugin |
|---|---|---|---|---|
| `1.9.25` | representative line (1.9.x) | `3.9.0` | tested: all seven fixture construct categories | tested in this repository via kctfork `0.4.1`: 514 tests run, 74 excluded (57 use language/stdlib features absent in 1.9, 17 depend on the K1 front end's different behaviour), 2 test files not compiled; not yet published, see below |
| `2.0.21` | representative line (2.0.x) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.6.0`: 528 run, 60 excluded (57 + 3), 2 files not compiled; not yet published |
| `2.5.0-Beta2` | current line (Kettle's own build version) | `3.9.0` | tested: all seven construct categories | tested via kctfork `0.14.0`: full suite (601), nothing excluded; published |

The Scala 3 LTS floor and latest version are the same release today, so every Kotlin line is tested against
that one Scala 3 version.

Every cell above is a real test run on every CI build, not a claim read off release notes.

## What "representative line" means

Each older Kotlin minor line is represented by one fixed patch release — the final patch of that minor line
(`1.9.25` for 1.9.x, `2.0.21` for 2.0.x). These are deliberately pinned historical test targets: they do not
move when Kotlin ships new releases. Listing a line here says nothing about whether JetBrains still supports
or patches it — Kettle makes no claim either way. Other patch releases of the same minor line are expected to
behave the same but are not tested. The current line moves forward with routine Kotlin upgrades, together
with its kctfork pairing.

## Not covered

- Kotlin `2.1.x`, `2.2.x`, `2.3.x` are not tested.
- The published `dev.kettle:kettle-compiler-plugin` artifact is built for the current Kotlin line only — the
  1.9 and 2.0 plugin builds are compiled and tested in this repository but not published, so an author-side
  build on Kotlin 1.9/2.0 does not get a matching plugin yet.
- The excluded compiler-plugin tests on older lines are listed with reasons in
  `kettle-compiler-plugin/kotlin-line-exclusions/kt19.txt` and `kt20.txt`.
- Scala 3 versions other than the ones in the table above are not tested.

## How CI runs the matrix

CI runs one `build` job per distinct Scala 3 version among `kettleScalaLtsVersion`/`kettleScalaLatestVersion`.
Each job runs:

```
./gradlew build :kettle-compiler-plugin:testKt19 :kettle-compiler-plugin:testKt20 --continue -PscalaTestVersion=<version>
```

`build` covers the consumer-side fixtures for all three Kotlin lines and the current-line plugin suite; the
two extra tasks cover the plugin suite on the older lines. So every Kotlin line meets every Scala 3 version
without a separate Kotlin job axis. Locally, `./gradlew :kettle-compiler-plugin:testAllKotlinLines` runs all
three plugin suites.

## Where the versions come from

`gradle.properties` is the single source of truth for every version in the table above — see
[`version-configuration.md`](version-configuration.md) for the full knob-by-knob breakdown. Update this table
when those values change.
