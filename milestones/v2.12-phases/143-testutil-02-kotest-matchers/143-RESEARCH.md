# Phase 143: TESTUTIL-02 -- Kotest Matchers Instead of assertTrue/assertFalse - Research

**Researched:** 2026-11-09 (detached worktree off master b9d60fe1; every claim marked MEASURED was run, not recalled)
**Domain:** test-assertion migration, `io.kotest:kotest-assertions-core:6.2.6` under JUnit 5
**User decision (2026-11-09):** use the Kotest dependency; fall back to hand-rolled matchers only if Kotest proves incompatible. **It did not prove incompatible -- no fallback needed.**

## Summary

Kotest 6.2.6 works as a plain assertion library (no Kotest runner) under kettleKotlinVersion 2.5.0-Beta2 with
`-Xreturn-value-checker=full`. Only one thing is a real risk: on `kettle-compiler-plugin` and `kettle-consumer` the
Kotest transitive graph UPGRADES kotlinx-coroutines-core 1.8.0 -> 1.10.2 and kotlin-reflect 1.6.10 -> 2.2.21 on the
TEST runtime classpath (measured). A compile-plugin test subset still passed with it (see check 3), so it is a
"verify per module", not a blocker.

## The three required checks (MEASURED, wt-143-probe, detached off master)

### Check 1 -- compiles and runs under 2.5.0-Beta2: PASS
- `testImplementation(libs.kotest.assertions.core)` in `kettle-util`; probe test `KotestProbeTest` (36 matcher
  shapes: shouldBe/shouldNotBe, shouldContain (collection + string), shouldStartWith/EndWith, shouldMatch,
  shouldBeEmpty/NotEmpty (collection + string), shouldBeBlank, shouldHaveSize, shouldContainAll,
  shouldContainExactlyInAnyOrder, shouldContainKey, shouldBeTrue/False, shouldBeNull/NotBeNull,
  shouldBeInstanceOf/shouldNotBeInstanceOf, forAll/forNone/forAtLeastOne/forExactly, withClue, asClue, shouldExist)
  compiled and `:kettle-util:test --tests '*KotestProbeTest*'` -> 1 test, 0 failures. Under
  `-Xreturn-value-checker=full`.
- Same dependency in `kettle-compiler-plugin` (the heaviest module, kctfork + kotlin-compiler): probe test +
  `KettleTastyPipelineTest` -> 12/12 pass.
- Hazard found: `ArrowEitherAcceptanceTest` fails 2/7 in `kettle-compiler-plugin` **with AND without Kotest**
  (Scala source `def run: String =     val l: ...` E018 syntax error, a pre-existing master defect unrelated to this
  phase). Executors must record per-module baseline fail counts BEFORE editing, so parity compares like with like.
- The catalog entry is a new `kotestAssertions = "6.2.6"` / `kotest-assertions-core = { module =
  "io.kotest:kotest-assertions-core", version.ref = "kotestAssertions" }`, separate from `kettle-testkit`'s
  `kotestAssertionsCoreProbe` (derivation probe, hard-coded `kotest-assertions-core-jvm:6.2.6` in its build file;
  must not change).
- API names that DO NOT exist in 6.2.6 (the previous planner's guesses): `shouldNotExist`, `shouldForAll`
  (`io.kotest.matchers.collections`). `shouldExist { }` does exist. Inspectors (`forAll`, `forNone`,
  `forAtLeastOne`, `forExactly`, `forOne`) take a lambda that must ASSERT (throw), not return Boolean.

### Check 2 -- ignored-return warnings under `-Xreturn-value-checker=full`: NONE for dropped matchers
- Forced recompile of the probe: exactly one `w:` -- `Unused return value of 'length'` on a line the probe wrote
  itself (`casted.length`). No warning for dropped results of `shouldNotBeNull()`, `shouldBeInstanceOf<T>()`,
  `shouldNotBeInstanceOf`, `shouldBeNull`, `shouldContain`, `shouldBe`, `shouldStartWith`, `forAll { }` etc.
  Kotest marks them ignorable. No `@IgnorableReturnValue`/`_ =` workaround needed. (Still follow
  `kettle-return-value-checker-warnings` if a Kettle-written helper returns a value.)
- Smart-cast effects (compiled, MEASURED): `n.shouldNotBeNull()` smart-casts `n: String?` to `String` afterwards
  (`n.length` compiled); `any.shouldBeInstanceOf<String>()` smart-casts `any: Any` to `String` (`any.length`
  compiled). So `assertTrue(x != null); x.foo` and `assertTrue(x is T); x.foo` map 1:1, and the value-returning
  form (`val t = x.shouldBeInstanceOf<T>()`) replaces `assertIs`.

### Check 3 -- transitive dependencies / coroutines: kotlinx-coroutines IS pulled, versions shift on 2 modules
`kotest-assertions-core:6.2.6` -> kotest-assertions-shared -> kotest-common -> kotlinx-coroutines-core 1.10.2 +
kotlinx-coroutines-test 1.10.2 (+ jdk8), kotlin-reflect 2.2.21, opentest4j 1.3.0; kotlin-stdlib 2.2.21 is
conflict-resolved UP to 2.5.0-Beta2. Resolved `testRuntimeClasspath` with kotest added to every module (init
script diff, MEASURED; baseline = no kotest):

| Module | coroutines before -> after | kotlin-reflect before -> after | Verdict |
|---|---|---|---|
| kettle-coroutines-runtime | 1.11.0 -> **1.11.0** (jdk8/test also align to 1.11.0) | none -> 2.2.21 | pin intact |
| kettle-compiler-plugin | 1.8.0 -> **1.10.2** | 1.6.10 -> **2.2.21** | CHANGED; kotlin-compiler-embeddable 2.4.20 present; 12-test subset passed after the change |
| kettle-consumer | 1.8.0 -> **1.10.2** | 1.6.10 -> **2.2.21** | CHANGED; same classpath family as compiler-plugin |
| kettle-util, -model, -mapper, -metadata-frontend, -tasty-emitter, -gradle-plugin, -testkit, -runtime, -consumer-support | none -> 1.10.2 | none -> 2.2.21 | additive only (newly present, nothing to conflict with) |

Consequences: (a) the kettle-coroutines-runtime 1.11.0 pin is NOT altered (Gradle takes the higher version);
(b) any module that today has no coroutines on its TEST classpath gains 1.10.2 + kotlin-reflect 2.2.21 as test-only
deps; (c) for `kettle-compiler-plugin`/`kettle-consumer` the executor's gate is the module's FULL test run with
before/after parity -- if a kctfork/compiler test regresses, add a scoped
`constraints { testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.8.0") { because(...) } }`
or `exclude(group="org.jetbrains.kotlin", module="kotlin-reflect")` on the kotest dependency in THAT module only
and record why; (d) `kettle-runtime`/`kettle-coroutines-runtime` tests are Scala (see "Out-of-scope sites").
Do NOT add `kotest-assertions-core` to `kettle-util` `testFixturesApi` unless a testFixtures helper needs it
(that would leak it to every consumer of the fixtures).

## Power Assert
- `kettle-util/build.gradle.kts` uses `powerAssert { functions = setOf("kotlin.assert","kotlin.require",
  "kotlin.check"); includedSourceSets = setOf("test","testFixtures") }`. `includedSourceSets` is deprecated in
  favour of `compilationFilter` (the pilot plan must apply the replacement and prove the
  `PowerAssertWiringTest` still passes; look up the exact property shape via Context7 / the plugin's
  `PowerAssertGradleExtension` before writing, do not guess).
- Decision for the plan: **do not extend Power Assert repo-wide in this phase.** Kotest matchers cover every
  mapped shape; Power Assert is only the fallback for residual arbitrary boolean conditions and is kept in
  `kettle-util` only. Any residual `assertTrue(<arbitrary boolean>)` site elsewhere is either rewritten to a
  matcher, or kept with a recorded reason in the closing ledger. Extending the plugin to 8 more modules is a
  separate decision the user has not made.

## Context7-verified Kotest API (kotest/kotest docs)
- Custom matcher: `fun haveX(..) = Matcher<T> { v -> MatcherResult(passed, { "failure msg" }, { "negated msg" }) }`
  (or `MatcherResultBuilder.create(passed).withValues(expected=..., actual=...).withFailureMessage{}.
  withNegatedFailureMessage{}.build()`), exposed as `infix fun T.shouldHaveX(..) = apply { this should haveX(..) }`
  and `shouldNotHaveX` with `shouldNot`. Compose with `and`/`or`, adapt with `contramap`.
- Inspectors: `import io.kotest.inspectors.*`; infix `forAll`/`forNone`/`forOne`/`forAtLeastOne`(`forAny`)/
  `forSome`, plus `forAtLeast(n)`/`forAtMost(n)`/`forExactly(n)`; failure message lists passing and failing
  elements.
- `withClue("ctx") { ... }` and `value.asClue { }` prefix failures with context.

## Measurement (2026-11-09 re-measure of REQUIREMENTS.md figures; counts are approximate, shapes overlap)
Files / assertTrue / assertFalse / calls whose condition starts on the next line, per module:

| Module | files | assertTrue | assertFalse | multi-line |
|---|---|---|---|---|
| kettle-compiler-plugin | 110 | 967 | 144 | 506 |
| kettle-testkit | 84 | 610 | 81 | 433 |
| kettle-tasty-emitter | 65 | 506 | 125 | 149 |
| kettle-mapper | 35 | 598 | 54 | 114 |
| kettle-gradle-plugin | 34 | 188 | 14 | 132 |
| kettle-metadata-frontend | 20 | 88 | 30 | 47 |
| kettle-consumer | 10 | 79 | 20 | 33 |
| kettle-model | 7 | 81 | 42 | 2 |
| kettle-util | 7 | 18 | 0 | 1 |
| kettle-consumer-support | 3 | 11 | 10 | 5 |
| kettle-runtime / kettle-coroutines-runtime (Scala `.scala` tests) | 9 | 37 | -- | -- |

Totals ~3609 Kotlin calls in 370 files (matches the requirement's figure) + 37 Scala calls. About 2,860 of the Kotlin
calls carry a custom message argument (WITH_MSG) -- the message-handling rule below matters more than any single
shape. `hasMethod/hasField` appear in compiler-plugin 27, tasty-emitter 19, testkit 37.

## Mechanical mapping table (per shape)
`T` = `assertTrue`, `F` = `assertFalse`. Imports: collection matchers `io.kotest.matchers.collections.*`, string
`io.kotest.matchers.string.*`, `io.kotest.matchers.shouldBe`, `...nulls.*`, `...types.*`, `io.kotest.inspectors.*`.
**Name-clash warning:** `shouldContain`, `shouldBeEmpty`, `shouldNotBeEmpty` exist in BOTH `collections` and
`string` packages; import each explicitly and let the receiver type pick. Check the receiver type at EACH site.

| Shape | Rewrite | Notes / ambiguity |
|---|---|---|
| T(c.isEmpty()) | `c.shouldBeEmpty()` | collection, Map, String, Sequence/Iterable all have one; report prints contents |
| F(c.isEmpty()) / T(c.isNotEmpty()) | `c.shouldNotBeEmpty()` | |
| T(c.isBlank()) / F(..) | `s.shouldBeBlank()` / `s.shouldNotBeBlank()` | |
| T(x in coll) | `coll shouldContain x` | receiver is a Collection/Set/Map keys/Array -> collection matcher |
| T(sub in str) | `str shouldContain sub` | receiver is a String -> string matcher. **`in` is textually identical for both: executor must read the receiver's type.** `x in str` with a Char also works with string matcher |
| F(x in ..) / T(x !in ..) | `shouldNotContain` | same receiver rule; `T(a !in b)` is the negated form |
| T(coll.contains(x)) / str.contains | same as `in` | `Regex` argument: `str shouldContain regex`? NO -- use `str shouldMatch regex` only if a FULL match is intended; `containsMatchIn` -> `str shouldContain Regex(..)` is the string-package overload; verify each |
| T(it.any { p }) | `xs.shouldExist { p }` (boolean lambda) or `xs.forAtLeastOne { <assertion> }` | `shouldExist` takes a Boolean lambda and exists in 6.2.6 -> use it for pure predicates |
| T(it.none { p }) / F(it.any { p }) | `xs.forNone { <assertion> }`; if the lambda is a pure Boolean predicate with no natural assertion, keep as `xs.none { p }.shouldBeTrue()` is NOT preferred -- use `xs.filter { p }.shouldBeEmpty()` so the failure prints the offending elements | `shouldNotExist` does NOT exist in 6.2.6 (measured). `forNone`/`forAll` lambdas must ASSERT: rewrite `forNone { it.startsWith("x") }` as `forNone { it shouldStartWith "x" }` |
| T(it.all { p }) | `xs.forAll { <assertion> }` or `xs.filterNot { p }.shouldBeEmpty()` | no `shouldForAll` in 6.2.6 |
| T(a == b) / F(a == b) | `a shouldBe b` / `a shouldNotBe b` | put the ACTUAL on the left; the original arg order may be either -- read the code. Mind numeric type: `shouldBe` is `Any?`-typed, `1L shouldBe 1` FAILS (Long vs Int) where `assertTrue(x == 1)` passed |
| T(x != null) / F(x == null) | `x.shouldNotBeNull()` | **smart-casts x** (measured) -- no later `!!` needed, and existing `!!` after it become redundant warnings; leave them unless the compiler warns |
| T(x == null) / F(x != null) | `x.shouldBeNull()` | |
| T(x is T) | `x.shouldBeInstanceOf<T>()` | **smart-casts** (measured). `shouldBeInstanceOf` is the SUBTYPE check like `is`; `shouldBeTypeOf` is EXACT class -- not interchangeable |
| F(x is T) / T(x !is T) | `x.shouldNotBeInstanceOf<T>()` | |
| T(s.startsWith(p)) / endsWith | `s shouldStartWith p` / `s shouldEndWith p` ; F -> `shouldNotStartWith`/`shouldNotEndWith` | |
| T(regex.matches(s)) / `s.matches(r)` | `s shouldMatch r` | full-match semantics, same as `matches` |
| T(c.size == n) | `c shouldHaveSize n` | |
| T(list == other) ignoring order | `shouldContainExactlyInAnyOrder` | replaces `assertSameElementsAs` |
| T(set.containsAll(x)) | `set shouldContainAll x` | |
| T(a && b) / T(a || b) | split into two statements, one matcher each; `||` has no direct matcher: keep as `(a || b).shouldBeTrue()` with a recorded reason, or `withClue` | arbitrary boolean residue: prefer Power Assert `assert(cond)` ONLY inside kettle-util; elsewhere `cond.shouldBeTrue()` with clue + ledger entry |
| T(report.skipped.isEmpty()) etc. (derivation-report "not refused/not skipped", ~65 sites) | custom matcher, see below | |
| T(facts.hasMethod(n,d)) / hasField (~83 sites) | custom matcher `facts shouldHaveMethod (name to desc)` / `shouldHaveField` | see below |

### Custom-message sites (~2,860)
Rule: if the new matcher already prints the actual value(s) (shouldBe, shouldContain, shouldBeEmpty, forNone, ...), DROP
the hand-written message **only when the message merely restated the values**. If the message carries
information the matcher cannot (WHY something must hold, which fixture/phase, a multi-step scenario), wrap in
`withClue("<message text>") { ... }` and keep the text verbatim. Never leave a message that interpolates values the
matcher now prints. Drop `"expected X but got Y"`-style messages unconditionally.

### Kettle-specific matchers (Kotest `Matcher<T>` sharing Kotest's failure style)
- **Where:** `kettle-testkit/src/main/kotlin/dev/kettle/testkit/` (testkit main already depends on
  `kotlin("test")`; add `api(libs.kotest.assertions.core)` there so every testkit consumer -- compiler-plugin,
  tasty-emitter, gradle-plugin, coroutines-runtime, which all `testImplementation(project(":kettle-testkit"))` --
  sees the matcher types). Non-testkit consumers (`kettle-consumer`, `kettle-metadata-frontend`, `kettle-mapper`,
  `kettle-model`) cannot depend on testkit and get Kotest via their own catalog line.
- **Fate of the untracked draft** `ClassFactsAssertions.kt` + `ClassFactsAssertionsTest.kt` in the MAIN tree
  (zero callers, uses `assertTrue` itself -- measured): REPLACE (not commit) by a Kotest-`Matcher` version
  `haveMethod(name, descriptor)`/`haveField(name, descriptor)` + `infix ClassFacts.shouldHaveMethod/Field`,
  failure message `"<class> should declare method m(d); declared methods were: [...]"`. The plan creating it
  must NOT stage or delete the user's untracked draft files in the main tree; it writes the new files in its own
  worktree and lists the draft files as superseded for the user.
- Derivation-report matchers (`skipped`/`refused` empty): check `DerivationReport`/`DerivedModule` shapes in
  `kettle-testkit` before naming; ~65 `X.skipped.isEmpty()` / `skippedMembers.isEmpty()` sites collapse to
  `shouldBeEmpty()` already (collection matcher prints the entries), so a custom matcher is only warranted if the
  report type is not a Collection; the planner must verify, not assume.
- Replaced helpers to delete: `kettle-util/src/testFixtures/.../AssertIs.kt`, `AssertContains.kt`,
  `AssertSameElementsAs.kt` and their `AssertIsTest`/`AssertContainsTest`/`AssertSameElementsAsTest`
  (callers move to `shouldBeInstanceOf`/`shouldContain`/`shouldContainExactlyInAnyOrder`). `AssertThrows.kt`
  (staged deletion by a foreign sweep) is NOT this phase's to touch.

## Out-of-scope / kept sites (must be recorded in the closing ledger)
- 37 calls in 9 `.scala` test files (`kettle-runtime/src/test/scala/...`, `kettle-coroutines-runtime/src/test/scala/...`)
  use JUnit `Assertions.*` from Scala 3; Kotest's Kotlin extension infix matchers are not idiomatic from Scala.
  Closing grep must scope to `--include='*.kt'` and list these 9 files as a kept-with-reason group. (Any
  `.md` mention such as `kettle-tasty-emitter/src/test/resources/tastyDumpFixtures/README.md` is documentation.)
- Genuinely arbitrary-boolean residue (`||` chains, multi-clause compound predicates with no matcher) --
  recorded per site.

## Sequencing (verified against phase artifacts)
- Phase 138 plans' files_modified touch `kettle-compiler-plugin` (61 entries) and `kettle-testkit` (2). Phases
  139/140 (compiler-plugin/testkit test rewrites) are not yet planned. Phase 141 is Complete. Phase 142
  (DEDUP-11) is planned only to CONTEXT level: its duplicate groups are mostly `kettle-mapper` (`fileWith` x13),
  plus `kettle-consumer`/`kettle-testkit` (`writeJarDeterministically`), `kettle-tasty-emitter`.
- Early wave (no open phase touches them, so far as artifacts show): **kettle-util** (pilot + catalog entry +
  Power Assert fix + delete hand-rolled helpers), then **kettle-model**, **kettle-metadata-frontend**,
  **kettle-consumer-support**. **kettle-mapper**, **kettle-consumer**, **kettle-tasty-emitter** are
  Phase-142-adjacent -> late wave (after 142), **kettle-compiler-plugin**, **kettle-testkit**,
  **kettle-gradle-plugin** after Phases 139/140 (and 142). Closing plan last.
- Gradle executes only inside each executor's own detached worktree; never in the main tree.
- Pilot gating: wave-2 modules must not start until the pilot proves the 3 checks above in a committed state.

## Executor method (mandatory)
1397 conditions span multiple lines and `in` is ambiguous (collection vs string), so executors do **manual per-site
edits**. A scripted rewrite (sed/perl) is allowed ONLY for a shape proven unambiguous on that module AND proven by
a before/after test-count parity run (same tests/skipped/failures). Per module: record baseline counts
(`build/test-results/**/*.xml` totals) BEFORE, run the module's full test task AFTER, compare.

## Validation Architecture
- Quick check per edited file group: `./gradlew :<module>:compileTestKotlin` in the executor's own worktree (zero
  `e:`; no new `w:` Unused-return-value warnings).
- Per-module gate: `./gradlew :<module>:test` -> tests/skipped/failures identical to the pre-edit baseline in the
  same worktree (sum from `TEST-*.xml`). Pre-existing failures (e.g. ArrowEitherAcceptanceTest 2/7) are recorded
  in the baseline, not fixed here.
- Closing: `grep -rnE 'assert(True|False)\(' --include='*.kt' .` (excluding `.planning`, `build`) -> every hit is in
  the kept-sites ledger with a reason; per-module before/after counts table; classpath check
  `./gradlew :kettle-coroutines-runtime:dependencies --configuration testRuntimeClasspath | grep coroutines-core`
  still resolves 1.11.0.

## Open items for the planner
1. Exact `compilationFilter` syntax for Power Assert (not verified here; pilot task must verify by compiling).
2. Whether `DerivationReport`/skipped collections need a custom matcher (probably not).
3. Whether `kettle-gradle-plugin` tests (TestKit-driven, Gradle subprocess) are affected by Kotest on the test
   classpath -- parity run required.
4. Phase 139/140/142 final `files_modified` lists may overlap late-wave modules; the late-wave plans must be
   re-checked against them at execute time.
