# 165-03 summary

README.md rewritten reader-first: 196 to 107 lines, six `##` sections in plan order. PR #135 (branch `docs/readme-rewrite`, one commit,
README.md only). Executed by a subagent; the orchestrator verified the PR scope. Not merged.

Checks (no Gradle or test suites run):
- Version table equals the "Tested combinations" table in `docs/COMPATIBILITY.md` (9 rows, identical).
- Unbacked version literals: none (checked against `gradle.properties`, `libs.versions.toml`, `COMPATIBILITY.md`, `kettle-sbt-plugin/build.sbt`).
- Link checker: ok, 20 links.
- Example command equals `EXAMPLE-RUN.md`; the output block is a verbatim 15-line substring of `EXAMPLE-RUN.txt` (it avoids the two identity-hash lines; the README says so).
- Coordinates (group, version, two Gradle plugin ids, sbt organization) found in the build files.
- Grep guards: no phase or requirement identifiers, no "published to" or "is public" claims. License stated as Apache-2.0.

Where facts moved: modules table and tiers to `docs/contributing/modules.md`; pins, properties, build commands to
`docs/contributing/version-configuration.md`; CI to `docs/contributing/ci.md`; TASTy target to `docs/contributing/tasty-version-target.md`;
Arrow validation and consumer capabilities to `docs/COMPATIBILITY.md`; status and feature list to `docs/guide/feature-parity.md`;
intro and pipeline to `docs/guide/overview.md`.

Deviations: README-FACTS grep keys not re-run; the Gradle task named in the README comes from `run.sh` and was not run;
no final publishing coordinates exist, so the README says nothing is available from a package repository.
