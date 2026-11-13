# 148-06 evidence

Mode: B for 17 residual findings only (tree otherwise clean). ktlint 1.8.0.

Before the baseline: `ktlint: 17 violations in 3 files` (BUILD FAILED), 1251 files checked, 190 unparseable excluded:
- RegistrarCompat.kt in compatPluginIdDirect and compatPluginIdOverride: standard:filename, 1 each
- kettle-compiler-plugin/src/testFixtures/.../LookupMatchers.kt: 15 (function-literal, argument-list-wrapping, max-line-length)

Defect found: `ktlintBaseline` wrote ktlint's baseline once per file chunk, and ktlint only writes a baseline that does not exist yet, so only the first chunk's entries survived (2 of 17). Fixed in KettleKtlint.kt by writing one baseline per chunk and merging; the baseline now has 17 entries (filename 2, LookupMatchers 15).

After: `./gradlew ktlintCheck` -> `ktlint: checked 1251 files, excluded 190 unparseable files`, BUILD SUCCESSFUL.
- run 1: `Configuration cache entry stored.`; run 2: `Reusing configuration cache.`, `:ktlintCheck UP-TO-DATE`, `Configuration cache entry reused.`; no problem lines.
- root project has no `clean`; after deleting build/reports/ktlint: `:ktlintCheck FROM-CACHE`.

YAML: python3 yaml.safe_load parses ci.yml; `python3 .github/scripts/test_scala_legs.py` 39 tests OK; version-literal grep over ci.yml prints nothing.

Not proven locally: the real lint job on a runner, cold setup-gradle cache, the `if` expression on a runner (reasoned: the lint matrix iterates primary-versions, so the guard compares against primary-versions[0]; scala3-versions[0] is the 3.3.9 floor, which is not a lint leg, so the plan's expression would never have run the step).
