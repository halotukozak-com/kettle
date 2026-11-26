---
phase: 195-publish-01-release-version-and-artifacts
plan: 02
subsystem: release
tags: [publishing, sources-jar, javadoc-jar, gradle]
---

# 195-02 Summary: sources and javadoc jars

PR #324 (merged 2026-11-26) makes every publishable module (11, including `kettle-runtime-reflect`) publish jar, `-sources.jar`, `-javadoc.jar`, POM and module metadata; the plugin marker publication is unchanged.

- Root `build.gradle.kts` adds `withSourcesJar()` and `withJavadocJar()` in the publishable-module block. `kettle-gradle-plugin` wires the generated version resource as a source dir instead of a `processResources` dependency, because the new `sourcesJar` failed on the implicit task dependency.
- Javadoc jar: plain (near empty) javadoc jar now, accepted by Maven Central; Dokka deferred to the docs milestone v0.31 (dashboard decision `javadoc-jar-dokka`, answer a). Applied uniformly to all modules.
- Deviation: `check_publication.py` was NOT added to the repo. Per dashboard decision `publish-checker-local` (answer a) the artifact-set checker stays local in the scratchpad until something (the release workflow in 196) calls it. It was red before the change and green after against a `publishToMavenLocal` into a temp repo. Success criterion "enforced by a test and a checker" is therefore met only locally; 196 must add the check to the release workflow.
- Checked: configuration cache stored and reused; ktlint, detekt, scalafmt and `kettle-gradle-plugin` tests green; full PR CI green (16 checks) after one rerun of a runner-shutdown job.
