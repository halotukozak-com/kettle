# 170-01 Summary: Gradle POM metadata

Status: DONE, PR #223 open (non-draft), awaiting the user's merge.

- Commit 165470186 on `build/pom-metadata`, base 380414222; only `build.gradle.kts` changed (+49).
- A `moduleDescriptions` map (read with `getValue`) plus url/scm/licence vals; `publications.withType<MavenPublication>().configureEach { pom {} }` sets url, one Apache-2.0 licence, one developer (no email) and scm. name/description are set only on non-marker publications.
- Scratch check (not committed, per conventions section 4) against `publishToMavenLocal -Dmaven.repo.local=<temp>`: RED `poms=12 problems=80`, GREEN `poms=12 problems=0`. `ktlintCheck` green. Guard demo: removing a module's description fails configuration with "Key kettle-util is missing in the map".
- CI on #223: all jobs green (plugin on Kotlin 1.9-2.4, showcase, test-plugin, test-gradle-plugin, test-rest, build, detekt, lint); test-launchers skipped.
- Only lasting guard: the `getValue` failure for a module without a description. Group, licence and other fields are not guarded after merge.
- To confirm before the first release: url/scm point at the repo, which is private today; the ten description sentences are agent-written from docs/contributing/modules.md.
