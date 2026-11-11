# Phase 150 Kotest 6.2.6 measurements (plan 150-01)

Method: a throwaway scratch test class in kettle-mapper's test source set (JUnit 5, Kotest assertions-core 6.2.6, Kotlin
flags of the module incl. `-Xcollection-literals` and `-Xreturn-value-checker=full`), run in a detached worktree cut from HEAD
e37ead50 with `./gradlew :kettle-mapper:test --tests 'scratch150.*' --no-daemon`; values read from the JUnit XML system-out.
The scratch source was deleted before commit. This file wins over 150-RULES.md where they disagree. Items that overturn
RULES are marked **OVERRIDES RULES**.

## 1. Array equality
`byteArrayOf`, `intArrayOf`, `Array<String>`, `Array<IntArray>`, `Array<Array<String>>`: equal arrays pass `shouldBe`
structurally. One-element difference fails. Messages: ByteArray/IntArray `expected:<[1, 3]> but was:<[1, 2]>`; Array<String>
`Element differ at index: [1]\nexpected:<["a", "c"]> but was:<["a", "b"]>`; nested `Element differ at index: [1]\nexpected:<[[1], [3]]> but was:<[[1], [2]]>`;
length difference `expected:<[1]> but was:<[1, 2]>`.
Rule impact: RULES stands (`assertArrayEquals(e, a)` becomes `a shouldBe e`).

## 2. shouldThrow
- Accepts a subclass (`shouldThrow<RuntimeException>` caught `IllegalStateException`, returned it).
- Unrelated type: `AssertionFailedError: Expected exception java.lang.IllegalStateException but a IOException was thrown instead.`
  and `cause` is the original IOException.
- Nothing thrown: `Expected exception java.lang.IllegalStateException but no exception was thrown.` (also when the lambda ends in a
  non-Unit expression).
- Returns the exception (`e.message` read). A lambda ending in `"x".toInt()` compiles (`() -> Any?`).
- Return-value checker: no `w:` line for a bare `shouldThrow<...> { }` statement, a bare `shouldBeInstanceOf<T>()` statement, a
  non-Unit lambda ending, or unused results of the other matchers (the only warning from the scratch file was an unrelated
  "Check for instance is always false"). Kotest matchers need no `@IgnorableReturnValue`.
- **Wording differs from the repo helper**: the helper (kettle-util AssertThrows.kt, pinned by AssertThrowsTest) reports
  "nothing was thrown" (JUnit's text); Kotest says "no exception was thrown". The "different type" case keeps the thrown exception
  as `cause`, so `assertSame(boom, failure.cause)` still holds.
Rule impact: RULES stands for call sites. **Plan 150-21 changes**: if the helper body becomes `shouldThrow<T> { executable() }`,
`AssertThrowsTest."fails when nothing is thrown"` (`failure.message shouldContain "nothing was thrown"`) breaks; adapt that
expectation to "no exception was thrown" in the same plan (a pinned-text update, not a weakened test), or keep the helper's
own message. Also the helper currently returns T for `() -> Any`; `shouldThrow` takes `() -> Any?`, so a wrapper keeps working.

## 3. Instance checks
`x.shouldBeInstanceOf<String>()` returns the value smart-cast (`s.length` compiled and ran). Failures: null
`Expecting actual not to be null`; wrong type `5 is of type kotlin.Int but expected kotlin.String\nexpected:kotlin.reflect.KClass<kotlin.String> but was:kotlin.Int<5>`.
`(x is Int).shouldBeFalse()` compiles. `shouldNotBeInstanceOf<String>()` on null FAILS (`Expecting actual not to be null`); on a
wrong type it passes.
Rule impact: RULES stands.

## 4. Path matchers
`Path.shouldNotExist()` and `Path.shouldExist()` (`io.kotest.matchers.paths`) compile and behave. Messages: `Path <p> should exist`,
`Path <p> should not exist`.
Rule impact: RULES stands.

## 5. Numeric and cross-type equality **OVERRIDES RULES (section 7 premise)**
`shouldBe` is numerically lenient. With runtime (non-literal) values, all of these PASS: `Long shouldBe Int`, `Int shouldBe Long`,
`Double shouldBe Int`, `Short shouldBe Int`, `Byte shouldBe Int`, `Float shouldBe Double`, `Long shouldBe 1` (literal),
`List<Int> shouldBe List<Long>`, `List shouldBe Array`, `Array shouldBe List`, `Set shouldBe List`, `List shouldBe Set`,
`String? shouldBe String`, `Any shouldBe String`.
`shouldNotBe` is NOT vacuous across numeric types: `Int shouldNotBe Long`, `Long shouldNotBe Int`, `Double shouldNotBe Int`,
`List<Int> shouldNotBe List<Long>`, `Long shouldNotBe 1` and `Int shouldNotBe 1L` all FAIL (`1L should not equal 1`).
Still strict: `Char shouldBe 99` fails (`expected:kotlin.Int<99> but was:kotlin.Char<'c'>`); `CharSequence(StringBuilder) shouldBe String`
fails (`expected:kotlin.String<a> but was:java.lang.StringBuilder<a>`); `NonEmptyString shouldBe String` fails
(`expected:<abc> but was:<abc>`, reads like equal text) and `String shouldBe NonEmptyString` fails likewise; `NonEmptyString
shouldNotBe String` PASSES vacuously.
Consequences: the "longValue shouldBe 1 fails at runtime" warning in RULES section 7 is wrong for Kotest 6.2.6 (it passes; literal
widening is not needed for correctness, though writing the literal in the actual's type is still the cleaner form). The
dangerous direction is different: (a) `shouldBe` across List/Set/Array is weaker than JUnit (JUnit `assertEquals(list, set)` fails,
Kotest passes), and (b) `NonEmptyString`/`Name`/`NonEmptyList` vs plain `String`/`List`: `shouldBe` fails loudly, `shouldNotBe`
passes vacuously. A mismatched pair of numeric types is no longer a runtime hazard in either direction.
Rule impact: keep the type ledger, but its priority sites are (1) `assertNotEquals` where one side is `NonEmptyString`/`Name`
and the other `String`, (2) `assertEquals(set, list)` / `(list, set)` shapes that originally asserted failure-safety by type,
(3) `Char` vs `Int`. Numeric-width mismatches only need recording, not rewriting.

## 6. fail and shouldNotThrowAny
`io.kotest.assertions.fail("boom")` compiles and throws `AssertionFailedError: boom`. `shouldNotThrowAny { 5 }` returns 5; when the
block throws: `No exception expected, but a IllegalStateException was thrown with message: "inside".`
Rule impact: RULES stands (`fail` is `io.kotest.assertions.fail`).

## 7. Same instance, sizes
`shouldBeSameInstanceAs` / `shouldNotBeSameInstanceAs` work (failure: `x should be the same reference as x`, which prints equal
text; consider `withClue` when two equal strings are compared). `shouldHaveSize`/`shouldBeEmpty`: List, Set, Array via
`io.kotest.matchers.collections`; **Map needs `io.kotest.matchers.maps.shouldHaveSize` / `shouldBeEmpty`** (the collections import
does not apply to Map); **Sequence has no `shouldHaveSize`/`shouldBeEmpty` in assertions-core 6.2.6** (compile error; no sequences
package in the jar), so convert with `.toList()` first. Size failure: `Collection should have size 1 but has size 2. Values: [1, 2]\nexpected:<1> but was:<2>`.
Rule impact: RULES section 5 imports gain `io.kotest.matchers.maps.shouldHaveSize`/`shouldBeEmpty` for Map receivers; Sequence receivers
need `.toList()`.

## 8. Infix check
Written as infix calls and compiled without error: `shouldBe`, `shouldNotBe`, `shouldContain` (List and String), `shouldNotContain`
(List and String), `shouldHaveSize`, `shouldNotHaveSize`, `shouldBeSameInstanceAs`, `shouldNotBeSameInstanceAs`, `shouldBeIn`,
`shouldContainKey`, `shouldNotContainKey`, `shouldStartWith`, `shouldNotStartWith`, `shouldEndWith`, `shouldMatch` (String and
Regex), `shouldBeGreaterThan`, `shouldBeGreaterThanOrEqualTo`, `shouldBeLessThan` (comparables), `shouldExist { }` with a lambda,
`shouldHaveAtLeastSize`, `shouldHaveAtMostSize`, `shouldContainIgnoringCase`, `shouldContainAll listOf(...)`,
`shouldBeInstanceOf String::class` (the KClass form is infix). Every matcher tried compiles in infix form; none needs the dot form.
Rule impact: RULES section 6 stands; the "Non-infix matchers" ledger is expected to be empty for these.

## 9. Collection literal as expected operand
`actual shouldBe [1, 2]` with `actual: List<Int>` compiles in kettle-mapper (`-Xcollection-literals`) and passes.
Rule impact: RULES stands (no `listOf` fallback needed for this shape; modules without the flag are unmeasured and keep `listOf`).

## 10. withClue
`withClue("m") { ... }` and the lazy `withClue({ "lazy" }) { ... }` compile. Failure text prefixes the clue:
`why\nexpected:<2> but was:<1>`, `lazy why\nexpected:<2> but was:<1>`. A smart cast from a prior `x != null` check inside the block
compiled and worked here (the check was in a plain `if` with a `val` local; RULES' advice to bind a local first is still the safe
form for `var`/property receivers).
Rule impact: RULES stands; the "smart cast lost" warning is conservative.

## 11. Delta assertions
Not needed: 0 three-argument numeric `assertEquals` (see 150-helpers.md section 4).
Rule impact: none.

## 12. kettle-util testFixtures dependency
`kettle-util/build.gradle.kts`: `testFixturesApi(libs.junit.jupiter)` carries the comment "The helper is inline, so its JUnit
calls compile into each consumer's own bytecode". Consumers (kettle-consumer, kettle-metadata-frontend, kettle-tasty-emitter,
kettle-testkit) all already have a kotest dependency in their build file; kettle-util itself has
`testImplementation(libs.kotest.assertions.core)` but NOT on testFixtures. Because the helper is `inline`, a `shouldThrow` body
needs Kotest on the testFixtures compile classpath (`testFixturesApi(libs.kotest.assertions.core)` or `testFixturesImplementation`
plus runtime visibility in consumers, which have it). The only user of the helper outside kettle-util is kettle-consumer's
UtilTestFixturesConsumptionTest.
Rule impact: **Plan 150-21 gains a build change**: add Kotest to kettle-util testFixtures; JUnit `testFixturesApi` can stay only if
another testFixtures file needs it (AssertThrows.kt is the only testFixtures source), otherwise it can go once the body is Kotest
(still keep `testImplementation` for the module's own annotations).
