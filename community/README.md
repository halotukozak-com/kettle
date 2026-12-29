# Community build

Real Kotlin libraries, built from source with Kettle's Gradle plugin applied. A library passes when

- its build succeeds,
- Kettle prints nothing about a declaration it could not derive (every such message starts with `Kettle:` or, as a compiler warning, `w: Kettle:`, apart from the
  one `Kettle: attributed ...` summary line) other than the messages listed in `known-diagnostics.txt` (`<message text after "Kettle: ">|#<issue>`); an entry that Kettle no longer reports fails the library, so the PR that fixes a diagnostic deletes its entry, and
- every member the derived TASTy declares has a matching class file member (`TastyMemberExistence`, see
  `docs/contributing/tasty-member-check.md`), apart from the ones listed in `known-missing-members.txt` (`<member>|#<issue>`), and
- the Scala consumer in `Use.scala` compiles with `-Werror` and runs against the derived jar.

A library goes on the list once it passes. Whatever stops a library from passing is fixed in Kettle, not hidden here.
The library is built at its newest release, not at a pinned commit, so a failure after a new release is a finding: either Kettle
meets something new, or the library changed its build and `prepare.sh` needs the matching edit.

```bash
./gradlew :kettle-model:publishAllPublicationsToKettleTestRepoRepository  # and the other publishing modules, see community.yml
community/run.sh arrow-core
```

## Adding a library

Create `community/<name>/` with

| File | Content |
|---|---|
| `library.properties` | `repository`, `releaseTagPattern` (a regular expression; the library is built at the newest tag it matches), `project` and `projectDir` of the module, optionally `gradleJdk` (a JDK the library's Gradle build must run on instead of the newest one; the runner offers it as `JAVA_HOME_<n>_X64`), optionally `jarTask` (default `jvmJar`; a plain Kotlin/JVM module has `jar`), `kotlinVersion` (the Kotlin version the library's own build uses; Kettle's compiler plugin runs on it unchanged), `consumerJars` (globs of the jars the consumer links against), optionally `consumerDependencies` (Maven coordinates of the library's own dependencies the consumer needs besides the stdlib) and `consumerKettleRuntime=true` (the consumer also links Kettle's runtime jar, which derived suspend functions mention) |
| `prepare.sh` | edits the throwaway checkout so Kettle's plugin is applied and resolved from the local repository; one comment per edit saying why |
| `Use.scala` | a short Scala program that calls the library for real and exits non-zero when anything is wrong |

The library is built with the Kotlin version Kettle itself is built for (`kettleKotlinVersion` in `gradle.properties`), because the
published compiler plugin matches only that line.

`prepare.sh` must also keep the build from publishing anything: a library's build that uploads a Build Scan or any report sends the
runner's host name, user name and paths to a third party.

## Known limits

- Only the JVM target of a multiplatform library is built.
- The derived TASTy is checked by compiling and running a consumer, not by type-checking every tree: the parent-constructor
  calls Kettle writes into a subclass of a generic or sealed class are placeholders that `scalac` never reads.
