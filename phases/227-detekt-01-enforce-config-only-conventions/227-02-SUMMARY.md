# 227-02 summary

detekt 2.0.0-alpha.6 (plugin `dev.detekt`) is wired into the build and CI as its own `detekt` job on the primary-version leg: https://github.com/halotukozak-com/kettle/pull/193 (not merged). At the time of writing detekt, lint and build were green and the test suites were still running.

- Rules: `!!`, ZipFile import and constructor, `shouldBe`/`shouldNotBe` imports, planning-identifier and plan-number comments, KNOWN-GAP comments, `requireNotNull`.
- 94 baseline IDs: 63 ForbiddenComment (20 KNOWN-GAP, 43 plan numbers), 25 UnsafeCallOnNullableType, 6 ForbiddenMethodCall (ZipFile), 3 ForbiddenImport (ZipFile). No `requireNotNull` entries.
- `requireNotNull`: 23 analysed sites each carry `@Suppress("ForbiddenMethodCall")` with a justification; suppress budget 19 -> 42. 17 of the 23 use one generic reason and are candidates for typing the model instead; two reasons (`RuntimeBackingSpecBuildersNested`, `Scala3TypePickler`) were written without evidence in the code and need review.
- The 4 remaining `shouldBe` imports were migrated to `shouldEqual`.
- `detektRedPathCheck` proves on every CI run that the rules still fire.
- One crash exclude: `RuntimeBackingSpecCodecParse.kt` (on both the analysis and the baseline task).

Open: edit the build-hygiene skill and `.planning/CONVENTIONS.md` (enforced versus review-only list) from the main checkout; DETEKT-01 stays pending until 227-03 and the PR merge.
