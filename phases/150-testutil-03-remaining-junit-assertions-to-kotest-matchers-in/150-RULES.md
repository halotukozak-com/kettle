# Phase 150 shared rules (TESTUTIL-03)

Every Phase 150 plan reads this file first. It holds the scope definition, the hard constraints, the executor method, the
Kotest mapping table and the ledgers every plan must report. Precedence: `150-MEASUREMENTS.md` (written by plan 150-01)
overrides any statement here that it contradicts; this file overrides a plan's prose only where the plan is silent.

Census base: HEAD 18537e55 (plans were written at 671d312f; no test source changed in between). Tools live in
`.planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in/150-tools/` (`census.py`,
`scope-tests.py`, `dotted-infix.py`); the Phase 143 parity tool is
`.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py` (`snapshot` and `compare`, run with `python3 -I`).

## 1. Scope

A JUnit assertion call is a call to one of these names that the file imports from `org.junit.jupiter.api` (top-level
`Assertions.*`, the Kotlin extension forms `org.junit.jupiter.api.assertThrows` / `assertInstanceOf` / `assertNotNull`) or
qualifies as `Assertions.xxx(...)`: assertEquals, assertNotEquals, assertNull, assertNotNull, assertSame, assertNotSame,
assertArrayEquals, assertIterableEquals, assertLinesMatch, assertThrows, assertThrowsExactly, assertInstanceOf,
assertDoesNotThrow, assertAll, assertTimeout*, assertTrue, assertFalse, fail. Census at HEAD (by `census.py`): 269 files, 2872
calls (assertEquals 2371, assertNull 151, assertThrows 120 including the generic form, assertNotNull 86, assertInstanceOf 56,
assertArrayEquals 46, assertNotEquals 20, assertSame 19, fail 2, assertDoesNotThrow 1; assertTrue/assertFalse 0).

STAYS (never rewrite, never count as a gap):
- Annotations and runner utilities: `@Test`, `@TempDir`, `@BeforeAll`, `@BeforeEach`, `@TestInstance`, `@Timeout`, `@Order`,
  `@Nested`, `@ParameterizedTest`, `@EnabledIf*`, `Assumptions`, `DynamicTest`, `@TestFactory`.
- Repo helpers that merely start with `assert`: assertClassesEqual, assertRoundTrips, assertRoundTripsAgainst, private
  assertXxx functions, `assertSubstitutedClasspath` and similar. They are not JUnit. Their bodies are in scope only if they call a
  JUnit assertion.
- Member functions named `fail` (for example `fun fail(message: String)` on fixture result builders in
  PluginDeriveFixture, ScalaExecFixture, TastyDumpFixture, ConsumerFixture, the Sbt/Mill spike probes). A bare `fail(` counts
  only where the file imports `org.junit.jupiter.api.Assertions.fail` (or `.Assertions.*`).
- Every `.scala` file and Scala/Kotlin source held in a string literal that is compiled as input (Kotest-as-input fixtures such
  as KotestAssertionsCoreRealLibraryConsumerProofTest, KotestOkioSqldelightKotlinxIoCollisionTest,
  Community2AllEightCollisionTest keep their dotted `.shouldBe(` inside those strings).
- The repo helper `dev.kettle.util.assertThrows` (kettle-util testFixtures) keeps its name and signature; plan 150-21 changes its
  body to Kotest.

## 2. Hard constraints (copy into every executor's mind)

1. Never run `gsd-tools` write subcommands (state advance-plan, update-progress, record-session, record-metric, roadmap
   update-plan-progress, phase complete, milestone complete, commit). Read-only `gsd-sdk query` is fine. Never edit
   `.planning/ROADMAP.md`, `.planning/REQUIREMENTS.md`, `.planning/STATE.md`. Never push. Never post any GitHub comment.
2. Run Gradle ONLY inside your own detached worktree under the session scratchpad (the directory named in your environment as the
   scratchpad; never `/tmp`), never in `/Users/bartlomiejkozak/IdeaProjects/kettle`. At most 3 executors run per wave.
3. Foreign dirty files in the main tree are OFF-LIMITS (never edit, stage, stash, restore, or commit): PluginDeriveFixture.kt,
   PluginDeriveFixtureFactoryTest.kt (kettle-compiler-plugin fixture), NestedClassRouting.kt (mapper), KotlinDecls.kt and
   Scala3Tree.kt (model), MinimalClassDef.kt and QualifiedRef.kt (tasty-emitter), NonEmptyString.kt and QualifiedNameTest.kt
   (util), and the staged deletion of kettle-util `QualifiedName.kt`, plus untracked `.planning/phases/149-*` content. Snapshot
   `git status --short` before starting and again before committing; every line that is not yours is foreign. Test files in the
   census that overlap the foreign set: `kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt` (4 assertEquals,
   foreign-dirty) is NOT in any batch; it is deferred explicitly and picked up by plan 150-22 if clean by then.
   PluginDeriveFixture.kt and PluginDeriveFixtureFactoryTest.kt contain no JUnit assertion call at HEAD. Worktrees are cut from
   `master` HEAD, so they never contain the foreign edits; read production signatures from your worktree, not the main tree.
4. Commit only with the temp-index recipe in section 4. Literal pathspecs only. Never `git commit -- $VAR`, never
   `git add -A`/`git add .`, never `--amend`. Verify with `git show --stat --format=%h HEAD` that only your paths appear.
5. Every commit message ends with the trailer `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
6. No emojis. Cut comment volume; never cite GSD phase, plan or requirement IDs in code comments; Kettle idiom rules apply (no
   `!!` where `shouldNotBeNull()` yields the value, no clever constructs, for+if over filter/forEach chains).
7. Never weaken a test: each rewrite asserts exactly what the original asserted. Never delete, rename or reorder a test method,
   never change an `@Test` annotation. Per-testcase outcome (PASS/FAIL/ERROR/SKIP) must be identical before and after.
8. Do not run full module suites (CI does that after the orchestrator pushes). Use the class-scoped runs in section 3.

## 3. Executor method

Setup (once per plan; `NN` is the plan number; `SCR` is your session scratchpad directory):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
git status --short > $SCR/150-NN-main-status-before.txt
git worktree add --detach $SCR/wt-150-NN-after master
git worktree add --detach $SCR/wt-150-NN-before master
P=.planning/phases/150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
TOOLS=/Users/bartlomiejkozak/IdeaProjects/kettle/$P/150-tools
COUNTS=/Users/bartlomiejkozak/IdeaProjects/kettle/.planning/phases/143-testutil-02-kotest-matchers/143-tools/test-counts.py
BL=$SCR/wt-150-NN-after/$P/150-baselines
mkdir -p $BL
```

`-before` stays untouched at HEAD and produces the baseline; `-after` receives the edits. Both are cut from the same commit
(record `git rev-parse HEAD` in the SUMMARY).

Class-scoped parity run (the module test task is `test`; replace `<module>`):

```
cd $SCR/wt-150-NN-before
FILTERS=$(python3 -I $TOOLS/scope-tests.py <module> <the plan's listed files, space separated>)
eval ./gradlew :<module>:cleanTest :<module>:test $FILTERS --console=plain --continue --no-daemon --rerun-tasks
python3 -I $COUNTS snapshot $SCR/wt-150-NN-before/<module> $BL/<module>-150-NN.before
```

Start the before run first, in the background, as soon as the worktree exists (it does not depend on your edits), run
`scope-tests.py` from the after worktree (same output) and run the after side only when all edits compile. After side:
same command in `wt-150-NN-after`, snapshot to `$BL/<module>-150-NN.after`, then
`python3 -I $COUNTS compare $BL/<module>-150-NN.before $BL/<module>-150-NN.after` must exit 0 (use
`--allow-added-class <FQCN>` only for classes the plan itself adds). `scope-tests.py` prints one `--tests` filter per class
(trailing `*` selects nested classes) and, for listed support or fixture files without test annotations, the test classes of the
module that mention them. A filter that matches no class is harmless as long as at least one filter matches. Slow modules
(kettle-gradle-plugin takes ~20 min for its whole suite): run before and after concurrently in the background and poll with
`ls` on the results directory, never `sleep`-loop in the foreground.

Compile hygiene: take a pre-edit log in the before worktree
(`./gradlew :<module>:compileTestKotlin --console=plain --rerun 2>&1 | tee $SCR/150-NN-compile-before.log`) and a post-edit log
in the after worktree. The `e:` count must be 0 after; the multiset of `w:` lines (normalise the worktree path and
line/column) must not gain any line. `-Xreturn-value-checker=full` is on in every Kettle module: Kotest matchers are ignorable;
a Kettle-written helper that returns a value needs `@IgnorableReturnValue` (skill kettle-return-value-checker-warnings).
Compile after every 3-5 edited files and fix before continuing.

## 4. Commit recipe (temp index, literal paths)

The main tree index holds a foreign staged deletion, so never `git commit` from it. After all verification passed in the after
worktree, and after confirming that every one of your paths is clean in the main tree
(`git status --short -- <path> <path> ...` prints nothing; a path that prints is foreign-dirty: leave that file unmigrated,
record it under "Deferred: foreign-dirty", and drop it from the commit):

```
cd /Users/bartlomiejkozak/IdeaProjects/kettle
OLD=$(git rev-parse HEAD)
export GIT_INDEX_FILE=$SCR/150-NN.index
git read-tree $OLD
for F in <path1> <path2> <path3>; do      # paths typed out literally, no variable lists, no globs
  BLOB=$(git hash-object -w -- $SCR/wt-150-NN-after/$F)
  git update-index --add --cacheinfo 100644,$BLOB,$F
done
TREE=$(git write-tree)
NEW=$(git commit-tree $TREE -p $OLD -m "<type>(150-NN): <summary>" -m "Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>")
unset GIT_INDEX_FILE
git update-ref -m "150-NN" refs/heads/master $NEW $OLD
git restore --source=HEAD --staged --worktree -- <path1> <path2> <path3>
git show --stat --format=%h HEAD
git status --short > $SCR/150-NN-main-status-after.txt
```

`update-ref` with `$OLD` is a compare-and-swap: if it fails because another plan committed meanwhile, rerun the whole block from
`OLD=` (a fresh `read-tree` of the new HEAD; blobs are reused). The SUMMARY file is part of the same commit (write it before
hashing). The `restore` line puts your files into the main working tree and index without touching any other path. Compare the
two status snapshots: the only difference may be your own paths vanishing from "modified" (they were clean) and nothing else. Then
`git worktree remove --force` both worktrees.

## 5. Mapping table (JUnit to Kotest)

Imports: `io.kotest.matchers.shouldBe`, `io.kotest.matchers.shouldNotBe`, `io.kotest.matchers.nulls.shouldBeNull` /
`shouldNotBeNull`, `io.kotest.matchers.types.shouldBeInstanceOf` / `shouldBeSameInstanceAs` / `shouldNotBeSameInstanceAs`,
`io.kotest.matchers.collections.shouldHaveSize` / `shouldBeEmpty`, `io.kotest.assertions.throwables.shouldThrow` /
`shouldNotThrowAny`, `io.kotest.assertions.withClue`, `io.kotest.assertions.fail`. Keep each file's existing import ordering
convention, delete every JUnit assertion import the file no longer uses, keep the imports of annotations and `Assumptions`.

| JUnit | Kotest |
|-------|--------|
| `assertEquals(expected, actual)` | `actual shouldBe expected` (argument order flips) |
| `assertEquals(expected, actual, "msg")` | `withClue("msg") { actual shouldBe expected }` (section 8) |
| `assertEquals(n, c.size)` with c a Collection/Array/Map | `c shouldHaveSize n`; n == 0: `c.shouldBeEmpty()` |
| `assertEquals(true/false, e)` | `e.shouldBeTrue()` / `e.shouldBeFalse()` |
| `assertNotEquals(unexpected, actual)` | `actual shouldNotBe unexpected` (section 7: same static type required) |
| `assertNull(x)` | `x.shouldBeNull()` |
| `assertNotNull(x)` | `x.shouldNotBeNull()`; when the original used `x!!`/the return value later, bind `val y = x.shouldNotBeNull()` and use `y` |
| `assertSame(e, a)` / `assertNotSame` | `a shouldBeSameInstanceAs e` / `a shouldNotBeSameInstanceAs e` |
| `assertArrayEquals(e, a)` | `a shouldBe e` (Kotest compares arrays structurally, see MEASUREMENTS) |
| `assertThrows<T> { b }` / `assertThrows(T::class.java) { b }` | `shouldThrow<T> { b }`; keep the returned exception whenever the original used it |
| `assertInstanceOf<T>(x)` / `assertInstanceOf(T::class.java, x)` | `x.shouldBeInstanceOf<T>()` (returns the smart-cast value; bind it when the original did) |
| `assertDoesNotThrow { b }` | `shouldNotThrowAny { b }` (returns the block value) |
| `fail("msg")` reachable only on a wrong path | `fail("msg")` from `io.kotest.assertions.fail` (returns Nothing), or restructure so the wrong path is impossible; never delete the reason text |
| `assertTrue/assertFalse(cond)` (none expected) | the Phase 143 mapping in `143-RESEARCH.md` |

Kotest 6.2.6 facts verified against the jar sources: `Path.shouldNotExist()` exists (`io.kotest.matchers.paths`; 16 call sites
already compile with it), so the earlier remark that it is missing is wrong; use `shouldNotExist()` and fall back to
`shouldNot exist()` only if a compile says otherwise. `infix fun <T> T.shouldBe(expected: T?)` and
`infix fun <T> T.shouldNotBe(expected: Any?)`: `T` is inferred to a common supertype, so a mismatch of static types still
compiles (section 7). `shouldThrow<T>` accepts subclasses of `T` like JUnit's `assertThrows` (never switch to
`shouldThrowExactly`). `shouldNotBeInstanceOf<T>()` FAILS on null; where the original was
`assertFalse(x is T)` write `(x is T).shouldBeFalse()`.

## 6. Infix and formatting rules

1. A matcher taking exactly one argument is written infix: `actual shouldBe expected`, `xs shouldHaveSize n`,
   `s shouldContain "lit"`, `a shouldBeSameInstanceAs b`, `xs shouldContainKey k`. Dot form only for zero-argument matchers
   (`x.shouldBeNull()`, `xs.shouldBeEmpty()`, `x.shouldBeInstanceOf<T>()`), vararg matchers with two or more values
   (`xs.shouldContainAll(a, b)`), and two-argument calls (`facts.shouldHaveMethod(name, descriptor)`). If a compile says the
   matcher is not declared infix, use the dot form and list the site in the SUMMARY "Non-infix matchers" ledger.
2. Precedence: a named infix call binds tighter than `?:`, `==`, `&&`, `in`, `is` and looser than `+`, `-`, `*`, `..`. Parenthesise
   a side that contains `?:`, `to`, another infix call, a comparison, `is`, `in`, `as`, `!!` chains with trailing lambdas, or a
   lambda argument that makes the line ambiguous: `(a ?: b) shouldBe c`, `m shouldBe (k to v)`. Never leave `x shouldBe a to b`
   (it parses as `(x shouldBe a) to b`).
3. Line breaks: the infix function name must stay on the first line; the right operand may wrap:
   `actual shouldBe\n    expected`. Keep lines within 120 columns as the file already does. A multi-line `assertEquals(` call becomes
   one statement; keep the original operand text verbatim.
4. A safe-call dotted matcher (`args?.shouldNotContain("x")`) passes on null; preserve that: `if (args != null) { args shouldNotContain "x" }`.

## 7. Type-safety ledger (shouldBe is effectively untyped)

`assertEquals(1, longValue)` compiled via numeric overload resolution; `longValue shouldBe 1` compiles but fails at runtime
(`Long != Int`). `assertNotEquals` is the dangerous direction: `intValue shouldNotBe longValue` passes vacuously (JUnit's
`assertNotEquals(long, long)` compared numerically). For EVERY rewritten `assertEquals`/`assertNotEquals` read the static types
of both operands and record in the SUMMARY "Type ledger" every site where they differ in any way:
- numeric widths (Int/Long/Short/Byte/Char/Float/Double): write the literal in the actual's type (`1L`, `'c'`, `1.0`);
- `NonEmptyString`/`Name`/`NonEmptyList` vs `String`/`List` (compare like with like; `.toString()` on the actual is the usual
  original form and stays);
- nullable vs non-null, boxed vs primitive, `List` vs `Array`/`Sequence`, `Set` vs `List`;
- an expected typed `Any`.
`assertNotEquals` sites must have identical static types on both sides or get an explicit conversion first. The parity run
catches false failures; the ledger exists for the cases it cannot catch (a vacuous `shouldNotBe`). A SUMMARY with an empty ledger
must say "no mismatched-type site found" and name how many `assertEquals`/`assertNotEquals` sites it checked.

## 8. Messages

Default: no `withClue`. Kotest's failure text already shows both values and the source line, so a message is dropped when it
restates the assertion or the compared values (`"X must be Y"` over `x shouldBe y`, `"must flag foo"` over
`foo.shouldBeTrue()`), when the property or matcher name already says it, and when it only names a case that a descriptive
test name or a named matcher covers.

Keep `withClue("...") { ... }` (lazy `{ "..." }` becomes `withClue({ "..." }) { ... }`) only when the text adds something the
assertion cannot show:
- a reason or cause (why the value is expected);
- a compiler output dump, a rendered artifact or a measured value;
- the loop or table element under test (`withClue(case.name)` inside `forEach`/`for`), where the failing iteration is otherwise
  unidentifiable.

Before trimming messages in a file, look for assertion blocks or `withClue` messages that repeat at three or more sites: they become a named matcher (section 10) in the module's testFixtures, and the message is dropped. A SUMMARY lists new matchers (name, signature, site count).
Never keep a message only because the old JUnit call had one. Wrap only the one assertion. Inside `withClue` a smart cast from
an earlier null check is lost: bind a local val first. A SUMMARY states how many messages were dropped and how many kept.

## 9. Shapes that need an explicit decision

- Float/Double with a delta (`assertEquals(e, a, delta)`): none expected; if one appears, `a shouldBe (e plusOrMinus delta)`
  (`io.kotest.matchers.doubles.plusOrMinus`, confirm in MEASUREMENTS) and name the site in the SUMMARY.
- `assertThrows` whose lambda ends in a non-Unit expression compiles with `shouldThrow<T> { expr }` (block type `() -> Any?`).
- `assertThrows` followed by message checks: keep the exception (`val e = shouldThrow<T> { ... }`) and rewrite the check as
  `e.message shouldBe ...` (or `shouldContain` where the original was a `contains`/`assertTrue`).
- A collection literal `[a, b]` as the expected operand of `shouldBe` relies on the receiver's type fixing `T`; if a compile error
  appears use `listOf(a, b)` in that position only.
- `assertAll`, `assertLinesMatch`, `assertIterableEquals`, `assertTimeout*`: none at HEAD; if a plan finds one, stop and report
  rather than invent a mapping.

## 10. Domain matchers

Plans 150-02, 150-04, 150-05 and 150-06 add matchers; the batch plans must use them wherever a hand-written assertion block
matches a matcher's shape (instead of `shouldBe` on the decomposed parts). Locations (import them explicitly):
- `dev.kettle.model.testing` in `kettle-model/src/testFixtures` (UnsupportedFeature refusals, Scala3 tree, KModule shapes),
  visible to kettle-model's own tests and, via `testImplementation(testFixtures(project(":kettle-model")))`, to kettle-mapper,
  kettle-metadata-frontend, kettle-tasty-emitter and kettle-compiler-plugin tests.
- `dev.kettle.testkit` (`ClassFactsMatchers.kt`, extended by plan 150-06): ClassFacts shapes.
- `dev.kettle.emitter.support` in `kettle-tasty-emitter/src/test` (RuntimeBackingSpec shapes) and
  `dev.kettle.metadata.support` in `kettle-metadata-frontend/src/test` (MetadataDiagnostic shapes).
Each matcher plan lists its matcher names and exact signatures in its SUMMARY ("Matcher catalogue"); a batch executor reads the
catalogue of the plans it depends on before editing. Using a matcher must not weaken the original assertion: where a matcher
asserts fewer facts than the block it replaces, keep the remaining facts as `shouldBe` lines.

## 11. SUMMARY format (hand-written, committed with the plan)

Sections, in this order: What changed (files, shapes rewritten, scripted-rewrite disclosure with the shapes and the evidence that
proves them: compile plus parity); Evidence (commit hash both worktrees were cut from, a before/after totals table
tests/failures/errors/skipped for the scoped run, `compare` exit code, compile `e:`/`w:` counts before and after); Residual grep
(`git grep` of the plan's files for JUnit assertion calls, must be 0 or listed); Type ledger (section 7); Non-infix matchers;
Matchers used from the catalogue (name, site count); Kept sites (none expected); Deferred: foreign-dirty; Deviations; Unverified
(say what was not run: IDE inspections, a failing-assertion render of new `withClue`/matcher text, full-module runs).

## 12. Inspectors and boolean assertions (added 2026-11-12, from reading kotest-assertions-core 6.2.6 sources)

### 12.1 Inspectors (`io.kotest.inspectors`)
- Every inspector runs the block for EVERY element (no stop at the first failure) and reports all of them: `N elements passed but expected M`, then `The following elements passed:` / `failed:` with `[index] element => assertion message` (10 each by default, `-Dkotest.assertions.output.max=N`). That is why `xs.forAll { ... }` beats `assertTrue(xs.all { ... })`, which only says `false`.
- Mapping: `all { p }` -> `forAll { ... }`; `any { p }` -> `forAny { ... }`; `none { p }` / `filter { p }.shouldBeEmpty()` -> `forNone { ... }`; `count { p } == 1` -> `forOne { ... }`; `count { p } == n` -> `forExactly(n) { ... }`; `single { p }` followed by assertions on it -> `val x = xs.forSingle { ... }` (returns the element, no `!!`); `filter { p }.map { ... }` where `p` is an assertion -> `filterMatching { ... }.map { ... }`. Maps: `forAllKeys`, `forAllValues`, `forAnyKey`, `forAnyValue`, `forKeysExactly(n)`, `forValuesAtLeast(n)` and the entry forms `forAll`/`forAny`.
- `forSome` means "at least one AND not all" (`All elements passed but expected < N`). It is NOT `any`; use `forAny` or `forAtLeastOne` for "exists".
- Empty receivers: `forAll` and `forNone` pass vacuously on an empty collection; `forAny`, `forAtLeast(1)`, `forOne` and `forSingle` fail (`forSingle` says `... but it was empty`). When the old test relied on non-emptiness, add `shouldNotBeEmpty()` before `forAll`/`forNone`.
- The block holds assertions only. A thrown exception of any type (including an NPE from test logic) is swallowed as that element's failure, and the block runs with collection mode `InspectorHard`, so do not nest `assertSoftly` inside it.
- `Sequence`, `Array` and `CharSequence` are converted with `toList()` first; a `Sequence` is consumed.
- The infix aliases `shouldForAll`/`shouldForAny`/`shouldForNone`... exist; use the plain `forAll { }` form, one style repo-wide.
- Not yet measured: whether `-Xreturn-value-checker=full` warns on an ignored inspector result, and the rendered failure text. The first batch that uses an inspector measures both in a scratch test and records it in its SUMMARY (if it warns, decide in that batch between binding the result and the `should...` alias, and record the choice here).

### 12.2 Boolean assertions
- `shouldBeTrue()` / `shouldBeFalse()` stay for values that really are a flag (`result.success`). `x should beTrue()` is not introduced: same message, longer, and a second style next to 846 existing `shouldBeTrue()`/`shouldBeFalse()` sites.
- A predicate result on a domain object (`isX()`, `hasY()`, `contains`-style helpers) that recurs at three or more sites becomes a named matcher with a failure message (section 10); a one-off predicate with a Kotest matcher available (`startsWith`, `contains`, `isEmpty`) uses that matcher.

### 12.3 Loops that only assert (added 2026-11-12, user decision: "zamienić na matchery porównujące kolekcje albo na Inspectors")
- A `for (x in xs) { <assertion on x> }` or `xs.forEach { <assertion on x> }` in a test is replaced, not kept with a `withClue` naming the element:
  - Membership of a fixed list: `for (it in expected) { names shouldContain it }` -> `names shouldContainAll expected` (`shouldContainExactlyInAnyOrder` / `shouldContainExactly` when the old test also pinned size or order; `shouldNotContainAnyOf` for the negative form).
  - The same assertion on each element -> `xs.forAll { ... }` (section 12.1); "at least one" -> `forAny`/`forAtLeastOne`; "exactly n" -> `forExactly(n)`. The inspector reports every failing element with its index, so a loop `withClue` that only names the element is dropped (it falls in none of the three keep categories of section 8).
  - Element-to-expectation pairs -> compare `xs.map { ... }` against the expected list, or `shouldContainExactly` on a map/list of pairs, not a loop over a table.
- Keep a loop only when the body arranges state or runs a side effect per element (compiles, writes, loads) and the assertion is a by-product; then the element identity clue stays in the "loop element identity" category.
- A loop whose elements must be asserted differently (branching on the element) stays; record it in the SUMMARY ledger as `loop-kept` with the reason.
- Parity: the loop replacement must not weaken the test. A loop over an empty collection used to pass vacuously and `forAll` still does; when the old test depended on non-emptiness add `shouldNotBeEmpty()` (12.1). The per-file `should*` token count check of section 3 is replaced for these sites by listing each converted loop (file:line, old shape, new matcher) in the SUMMARY.
- Scope measured 2026-11-12 over `src/test`, `src/testFixtures`, `src/testKtNN`: 238 `for (` loops and 327 `forEach` calls, about 95 of the `for` loops asserting directly in the body. Each module plan (150-23..33) converts the qualifying loops in its own files in the same pass as the `withClue` pruning; the 14 files that already import `io.kotest.inspectors` are the style reference.
- Plans 150-14..21, 150-23, 150-24, 150-26, 150-27, 150-29 and 150-32 were completed before this section existed; plan 150-35 (wave 14, before the closing plan 150-22) converts the qualifying loops in their files (52 files, 66 `for` and 34 `forEach` candidates measured at HEAD 02323813 with `150-tools/loops.py`). Plans 150-25, 150-31 and 150-33 convert the loops in their own files and are excluded from 150-35; 150-28 and 150-30 already did.
