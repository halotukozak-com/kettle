# 169-02 summary: clean-clone build and third-party licence report (report only)

Clean clone of origin/main c47e428ce into a temp dir with an empty Gradle home. Evidence: 169-AUDIT.md sections 5 and 6, findings F-09..F-14. Nothing in the repository changed; temp clone deleted.

- Build: `./gradlew --no-daemon --no-build-cache --no-configuration-cache assemble` BUILD SUCCESSFUL in 2m 8s (33 tasks executed). JDK 21.0.11 (Homebrew), no foojay download.
- Tests: not run locally (owner decision, dashboard 169-02-clean-clone-tests). Reference: green main CI run 44624177340 (sha 195be5be7). The clone is 116 commits after the section 1-4 audited commit and a descendant of 195be5be7.
- Licences: 630 coordinates / 404 artifacts from the clean Gradle home POMs. Apache-2.0 334, BSD-2 25, MIT 13, EPL-2.0 8, BSD-3 13 (incl. jline), Apache/LGPL dual 2, MPL-2.0 1, LGPL-2.1 1, unknown 7 (plugin markers, foojay-resolver, oss-parent). Published runtime classpath: 11 artifacts, all Apache-2.0 or BSD-3-Clause.
- Flagged (all build/test scope, none shipped): LGPL-2.1 trove4j, jna (dual with Apache-2.0); MPL-2.0 kctfork; EPL-2.0 JUnit.
- Verdict: compatible with Apache-2.0. Caveats: Maven Central answered HTTP 429, so 28 test-scope graph nodes were looked up by POM through a public proxy and their transitives are unverified; sbt/Mill transitive closure not enumerated; published jars carry no LICENSE/NOTICE file.
- Deviations: tests skipped per owner decision; licence lookups for rate-limited nodes done via a public Maven proxy (read-only POM fetch).
