# Phase 144 measured Kotest 6.2.6 behaviour (plan 144-01)

Measured in a throwaway scratch test class in kettle-mapper (Kotlin 2.4.x, `-Xreturn-value-checker=full`, JUnit 5), cut from master
98bf80f3, never committed. Raw output is `MEASURE key=value` lines from the JUnit XML. All failure types are
`org.opentest4j.AssertionFailedError` (a subclass of `AssertionError`, therefore an `Error`, not an `Exception`). This file
overrides `144-RULES.md` where they disagree.

## 1. shouldNotBeNull return value and failure

`String?`, a generic `T?`, a Java platform type (`System.getProperty`) and a map lookup (`m[k].shouldNotBeNull() + 1`) all return the
non-null value with the static type `T`. Failure: `AssertionFailedError`, message `Expected value to not be null, but was null.`
Import `io.kotest.matchers.nulls.shouldNotBeNull`.
Rule impact: 144-RULES 5.1 stands.

## 2. Contract smart cast after a bare `x.shouldNotBeNull()` statement

Measured by compiling `x.length` after the statement (Neg probe, compiler messages):

| Receiver | Smart cast after bare statement |
|----------|----------------------------------|
| local `val` | yes |
| function parameter | yes |
| local `var` (not assigned after the statement) | yes (also compiled when the var was written inside a lambda before the check) |
| final `val` property of the same class or another same-module class | yes |
| Java getter (platform type) | yes (platform type needs no cast) |
| outer `val` read inside a lambda, check inside the same lambda | yes |
| mutable property (`var`), own or on another object | NO ("mutable property that could be mutated concurrently") |
| `open val` or `val` with a custom getter | NO ("open or custom getter") |
| expression such as `m["k"]`, `f()` | NO (not a stable value; use the returned value) |
| check inside a lambda (`forEach { x.shouldNotBeNull() }`), use outside | NO (unsafe call) |
| check inside a `withClue { ... }` block, use outside the block | NO (unsafe call) |
| `val` checked BEFORE a `withClue { ... }` block, used inside it | yes |
| `a.shouldBeInstanceOf<String>()` statement, then `a.length` | yes (same contract on shouldBeInstanceOf) |

Rule impact: 144-RULES 5.1 row "requireNotNull(x) as a statement" is WIDENED: the statement form `x.shouldNotBeNull()` is allowed
for a local `val`, a parameter, a local `var` that is not reassigned afterwards, and a final same-module `val` property. For
anything else, and whenever the check sits inside a lambda or `withClue` block and the value is used outside, bind the result
(`val y = x.shouldNotBeNull()`). Pitfall 6.1 ("never for a var") is therefore conservative; the compile gate decides, not this table
alone. Pitfalls 6.2 stands.

## 3. withClue

- Returns the block value: `val y: Int = withClue("clue-msg") { 5.takeIf { it > 0 }.shouldNotBeNull() }` gives 5.
- Failure message: the clue on the first line, then the matcher message: `clue-msg\nExpected value to not be null, but was null.`;
  nested clues stack: `outer\ninner\nExpected value to not be null, but was null.`
- Lazy overload exists: `withClue({ "lazy" }) { ... }`. The message lambda was evaluated 0 times on success and 1 time on failure
  (`lazy-msg 1\nExpected value ...`). The `String` overload evaluates its argument at the call, so use the lazy form whenever the
  message is not a plain literal.
- Warnings: `withClue("stmt") { "x".shouldNotBeNull() }` and `withClue("stmt2") { 1 shouldBe 1 }` as bare statements, and bare matcher
  statements (`shouldBe`, `shouldHaveSize`, `shouldContain`, `shouldBeEmpty`, ...) raised NO `w:` line under
  `-Xreturn-value-checker=full`. No `@IgnorableReturnValue` fallback is needed for Kotest calls (it is still needed for
  Kettle-written helpers that return a value).
- A `val` smart cast established before the block survives inside it (compiled).
Rule impact: 144-RULES 5.1, 5.2 and section 8 stand; the "unused return value" fallback in pitfall 7 is not needed for withClue.

Compile baseline noted for batch plans: kettle-mapper at 98bf80f3 already emits two `w:` lines
(`SuspendMappingTest.kt:452:9` and `:480:9`, "Unused return value of 'pairNamed'"); the warning multiset gate compares before and
after, so they are not a gap.

## 4. shouldBeInstanceOf and shouldNotBeInstanceOf

`x.shouldBeInstanceOf<String>()` returns the cast value and smart-casts `x` (section 2). On null: `Expecting actual not to be null`.
On a wrong type: `5 is of type kotlin.Int but expected kotlin.String\nexpected:kotlin.reflect.KClass<kotlin.String> but was:kotlin.Int<5>`.
`(x is T).shouldBeFalse()` works. `n.shouldNotBeInstanceOf<String>()` on a null `n` FAILS (`Expecting actual not to be null`); on a
non-null value of another type it passes.
Rule impact: 144-RULES 5.3 rows for `x is T` and `x !is T` stand.

## 5. Emptiness, size, null and boolean matchers (import paths that compiled)

| Matcher | Receivers that compiled | Package |
|---------|-------------------------|---------|
| `shouldBeEmpty()`, `shouldNotBeEmpty()` | `List`, `Set`, `Array` | `io.kotest.matchers.collections` |
| same | `Map` | `io.kotest.matchers.maps` |
| same | `Sequence` | `io.kotest.matchers.sequences` |
| same | `String` | `io.kotest.matchers.string` |
| `shouldHaveSize` (infix) | `List`, `Set`, `Array` | `io.kotest.matchers.collections` |
| same | `Map` | `io.kotest.matchers.maps` |
| same | `Sequence` | `io.kotest.matchers.sequences` |
| `shouldHaveSize` on `String` | does NOT exist; use `shouldHaveLength` (infix) | `io.kotest.matchers.string` |
| `shouldBeNull()` | any | `io.kotest.matchers.nulls` |
| `shouldBeTrue()`, `shouldBeFalse()` | `Boolean` | `io.kotest.matchers.booleans` |

Importing `shouldBeEmpty` from `collections` and `string` side by side compiled without aliases (resolution by receiver type);
the scratch used aliases for `maps`, `sequences`, `paths` and `file` only to keep names apart. Failure messages:
`List should be empty but has 2 elements, first being: 1`; `Collection should have size 3 but has size 2. Values: [1, 2]\nexpected:<3> but was:<2>`;
`List should not be empty`; `Expected value to be null, but was a.`; `false should equal true`.
Rule impact: 144-RULES section 5 import list gains `io.kotest.matchers.maps.*`, `io.kotest.matchers.sequences.*` and
`io.kotest.matchers.string.shouldHaveLength` / `shouldBeEmpty` / `shouldNotBeEmpty`; a String size check is `shouldHaveLength`.

## 6. Infix-ness

Used in infix position and compiled: `shouldBe`, `shouldNotBe`, `shouldContain` (List and String), `shouldStartWith`, `shouldEndWith`,
`shouldBeGreaterThan`, `shouldBeGreaterThanOrEqualTo`, `shouldBeLessThan`, `shouldBeLessThanOrEqualTo`, `shouldHaveSize` (List, Set,
Array, Map, Sequence), `shouldHaveLength`. Imports: `io.kotest.matchers.shouldBe`/`shouldNotBe`, `io.kotest.matchers.collections.shouldContain`
(and `io.kotest.matchers.string.shouldContain`, both imported together compiled), `io.kotest.matchers.string.shouldStartWith`/`shouldEndWith`,
`io.kotest.matchers.comparables.shouldBeGreaterThan` / `shouldBeGreaterThanOrEqualTo` / `shouldBeLessThan` / `shouldBeLessThanOrEqualTo`.
Failure messages: `expected:<2> but was:<1>`; `1 should not equal 1`; `Collection should contain element 5 based on object equality; but the collection is [1]`;
`"abc" should include substring "z"\nexpected:<z> but was:<abc>`; `"abc" should start with "z" (diverged at index 0)`; `1 should be > 2`.
Rule impact: 144-RULES 5.3 stands (all comparison matchers are infix).

## 7. Path and File matchers

`shouldExist`, `shouldNotExist`, `shouldBeADirectory`, `shouldBeAFile` all exist in BOTH `io.kotest.matchers.paths` (receiver `Path`) and
`io.kotest.matchers.file` (receiver `File`) and compiled on a temp directory and file. Failures: `Path <p> should exist`,
`File <p> should be a directory` (both packages). Receiver type picks the package; a `Path` call needs the `paths` import.
Rule impact: 144-RULES section 5 stands.

## 8. fail, error and shadowing

`io.kotest.assertions.fail("fail-msg")` throws `AssertionFailedError` with exactly the message `fail-msg` and has type `Nothing`:
`when ("a") { "a" -> "x"; else -> fail("m") }` typed as `String`, and `merged.merge("k", 2) { _, _ -> fail("merge-fail") }` compiled and
threw `merge-fail`. `error("error-msg")` throws `IllegalStateException`. A class with member `fun fail(message: String): Unit`
calling `fail("m")` called the MEMBER (the Kotest import lost); `io.kotest.assertions.fail("qualified")` inside the same class
reached Kotest and threw. The fixture result builders (`PluginDeriveFixtureSpec.Companion.fail`, `ScalaExecFixture`, `TastyDumpFixture`,
`ConsumerFixture`, five Mill/Sbt probe tests) all declare such a member `fail`.
Rule impact: 144-RULES 5.4 and pitfall 12 stand; fully qualify inside those classes.

## 9. Expression shapes

Compiled and ran as the rules write them: `x.shouldNotBeNull() shouldBe "xx"`; `h.inner?.s.shouldNotBeNull().length`;
`(a ?: b).shouldNotBeNull()`; `val prop: String = withClue("prop-init") { (a ?: b).shouldNotBeNull() }`; an `object` property
initialiser `withClue("object-init") { System.getProperty("user.dir").shouldNotBeNull() }`; a default argument
`p: String = withClue("default-arg") { ... }`; `x?.let { it.length }.shouldNotBeNull()`.
Rule impact: 144-RULES 5.1 and 5.2 stand.

## 10. shouldBe is NOT strictly typed in the way 144-RULES assumes

Measured: `val l: Long = 1L; l shouldBe 1` PASSES (Int literal against Long), `l shouldBe 1L` passes, and `l shouldNotBe 1` FAILS
with `1 should not equal 1L` (numbers are compared numerically). `listOf(1) shouldBe arrayOf(1)` PASSES (List against Array).
`NonEmptyString` (`NES("abc")`) `shouldBe "abc"` FAILS with `expected:<abc> but was:<abc>`; `nes shouldBe NES("abc")` and
`nes.toString() shouldBe "abc"` pass.
Rule impact: 144-RULES 6.5 ("`longValue shouldBe 1` fails at runtime") and the numeric-width item of section 7 are WRONG for Long
versus Int: there is no mismatch to ledger. The type ledger still applies to value-wrapper types (`NonEmptyString`, `Name`,
`NonEmptyList`, `Set` versus `List`, nullable versus non-null): `shouldBe` fails on them, and by the same equality logic a
`shouldNotBe` against a differently-typed wrapper passes vacuously (inferred from the `shouldBe` failure, not run).

## 11. Failure type: AssertionError is an Error

`AssertionFailedError is Exception` = false, `is Error` = true. `runCatching { 1 shouldBe 2 }` catches it (isFailure true);
`catch (e: Exception)` does NOT (the `Error` branch ran); `shouldThrow<IllegalStateException> { 1 shouldBe 2 }` and
`shouldThrow<Exception> { 1 shouldBe 2 }` do NOT catch it (the AssertionFailedError propagates and fails the test);
`shouldThrow<Throwable> { 1 shouldBe 2 }` does. `shouldThrow<IllegalStateException> { check(false) }` succeeds;
`shouldThrow<AssertionError> { check(false) }` fails with an AssertionFailedError.
Rule impact: the EXCEPTION-TYPE rule stands exactly as written; `catch (e: Exception)` and `shouldThrow<Exception>` wrappers are
type-sensitive, `runCatching`, `catch (Throwable)` and `shouldThrow<Throwable>` wrappers are not.
