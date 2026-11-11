---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 20
subsystem: testing
tags: [kotest, matchers, kettle-gradle-plugin, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 28 plikow testowych kettle-gradle-plugin bez wywolan asercji JUnit
key-files:
  modified:
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/ (13 plikow z zamrozonej listy)
    - kettle-gradle-plugin/src/test/kotlin/dev/kettle/gradle/spike/ (15 plikow z zamrozonej listy)
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 20: partia kettle-gradle-plugin (28 plikow) Summary

Wszystkie 104 wywolania asercji JUnit (assertEquals 93, assertNotEquals 4, assertArrayEquals 3, assertNotNull 2, assertThrows 1,
assertNull 1) w 28 plikach kettle-gradle-plugin to teraz matchery Kotest. Parytet klasowy (compare exit 0) jest w wiekszosci
prozny: 42 z 60 przypadkow ppada po obu stronach przez HTTP 429 z Maven Central (patrz Evidence).

## What changed

- 28 plikow z zamrozonej listy, zaden nie pominiety, zaden nie byl brudny w glownym drzewie. Importy JUnit asercji usuniete,
  adnotacje, `Assumptions` zostaly.
- Mapowanie: `assertEquals(e, a)` na `a shouldBe e`; `assertEquals(n, c.size)` na `c shouldHaveSize n`; `assertNotEquals` na
  `shouldNotBe`; `assertArrayEquals(e, a)` na `a shouldBe e` (3); `assertNotNull(x, msg)` na `val y = withClue(msg) {
  x.shouldNotBeNull() }` z uzyciem `y` zamiast `x!!` (2, KettleGradlePluginTest); `assertThrows<Throwable>` na `shouldThrow<Throwable>` (1);
  `assertNull(x, msg)` na `x.shouldBeNull()` (1); `assertEquals(emptyList(), x)` na `x.shouldBeEmpty()` (1).
- Komunikaty (RULES sekcja 8, zaostrzona): skrypt opakowal 94 komunikaty w `withClue`; **usunieto 6**, **zachowano 88**.
  Usuniete (parafrazy asercji): dwa "found a .tasty file outside the jvm classes dir..." w KettleKmpGroundTruthDualTargetTest,
  dwa w ConsumerToolClasspathResolverTest ("phantom classpath", "expected exactly one kettle-consumer-*.jar"), jeden w
  SpikeHarnessSmokeTest, jeden "cold run" w ShadowMavenRepoProbeTest. Zachowane kategorie: zrzut wyniku Gradle
  (`result.output` itp., ok. 40), zrzut pliku/classpath/listy (`$files`, `$cp`, `$buildMillOnDisk`, `$pluginsSbtOnDisk`),
  element petli (`[$targetName]`, `[$scopeName]`, `$denied`, `$entry`), powod (np. "reverting the attribute request must
  revert resolution...", "byte-divergent", "per-compilation wiring", "drifted from KettlePluginCoordinates").

### Scripted rewrite disclosure

- `mig20.py` (pochodna `mig17.py`), jeden ksztalt: instrukcja na poczatku linii `assertEquals/assertNotEquals(e, a[, msg])`,
  2-3 argumenty; odwrocenie operandow, nawiasowanie, zawijanie, opakowanie komunikatu w `withClue`. `imp17.py` poprawil importy,
  `fix20.py` zamienil `x.size shouldBe n` na `shouldHaveSize` i skleil `) shouldBe\n "literal"`. Osiem miejsc innych ksztaltow
  (assertArrayEquals, assertNotNull, assertThrows, assertNull) i kilka poprawek (`headers shouldHaveSize 2`,
  `tastyCoreHits shouldHaveSize 0`, `missing.shouldBeEmpty()`) recznie.
- Dowod: caly diff (`-U1`) przeczytany przed kompilacja; kompilacja bez `e:`; brak nieuzywanych importow Kotest (sprawdzone
  skryptem); parytet klasowy (ograniczony, patrz nizej).

## Evidence

- Oba worktree odciete od master 1a13821e. Master poszedl dalej (docs, 62bd74b2 plan 150-21); `git diff --stat 1a13821e HEAD`
  na 28 plikach planu: 0 zmian.
- Zakres: 34 filtry `--tests` z `scope-tests.py` (33 klasy), `cleanTest test --continue --no-daemon --rerun-tasks`,
  before i after rownolegle.

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 60 | 42 | 0 | 3 |
| after | 60 | 42 | 0 | 3 |

  `test-counts.py compare` exit 0 (dozwolone dodania 0). BUILD FAILED po obu stronach (14m35s / 11m45s), jak oczekiwano.
- **Parytet czesciowo prozny.** Wszystkie 25 plikow XML z awariami zawieraja `Received status code 429 from server: Too Many
  Requests` (repo.maven.apache.org); zadnego `AssertionFailedError` w wynikach. Identyczny zestaw 42 awarii przed i po, wiec
  rozstrzygajace sa tylko testy, ktore faktycznie wykonaly asercje. Klasy z przypadkami PASS po obu stronach (15):
  KettleGradlePluginTest (5), StdlibPassThroughTest (5), spike.ConsumerToolClasspathResolverTest (1), spike.ShadowMavenRepoProbeTest (1),
  spike.SpikeHarnessSmokeTest (3). SKIP po obu stronach (3): MillPluginArrowValidationTest (1), MillPluginPurityTest (2).
  Pozostale klasy (ArrowTransform*, ConsumerTransform*, KettleDoctor*, KettleGradlePluginFunctionalTest, KettleKmpGroundTruth*,
  ScalaConsumerDependencyTest, wiekszosc spike/) nie dotarly do swoich asercji: ich przepisanie zweryfikowano wylacznie kompilacja.
- Kompilacja `:kettle-gradle-plugin:compileTestKotlin --rerun` (after): `e:` 0, BUILD SUCCESSFUL; multizbior `w:` (bez
  sciezek i numerow linii) po: 46 linii, zadnej nowej wzgledem "before" (47, log z przebiegu testow).
- Baselines: `150-baselines/kettle-gradle-plugin-150-20.{before,after}.{totals,cases}`.
- `~/.kettle/consumer-cache`: `git grep -nE 'DerivedJarCache|defaultCacheRoot' -- kettle-gradle-plugin` trafia tylko w komentarze
  testow spike (MillPluginCacheNoOpTest, SbtPluginCacheNoOpTest), ktore nie naleza do tego planu; zadna klasa planu nie
  odwoluje sie do wspoldzielonego cache. Przebiegi before i after dzialaly rownoczesnie; nie badalem, czy wspoldzielony
  `~/.kettle/consumer-cache` mogl wplynac na wynik (przy 429 wiekszosc testow i tak nie dochodzi do derywacji).

## Residual grep

`git grep` wzorca z weryfikacji planu (bez komentarzy) po 28 plikach: 0 trafien. Pozostale `assert*` to helpery repo
(assertReportBlocks, assertNoDerivation, assertHeaders, assertRowsMatchPattern, assertMillArrowClasspath, assertArrowClasspath,
assertSubstitutedClasspath, assertJvmOutputMatchesSingleTarget), nie JUnit.

## Type ledger

97 miejsc `assertEquals`/`assertNotEquals` sprawdzonych (93 + 4). Miejsca z roznymi typami statycznymi (zadne nie jest prozne;
`shouldBe` jest numerycznie luzny, MEASUREMENTS 5):
- `TaskOutcome?` (`result.task(..)?.outcome`) vs `TaskOutcome` (okolo 45 miejsc): nullable vs non-null, `shouldBe` porownuje
  wartosc.
- `executed` (`Any?`) vs `8` w ConsumerTransformAcceptanceTest i vs `String` w ArrowTransformAcceptanceTest.
- `List<String>` vs `emptyList<Path>()` zastapione `shouldBeEmpty()`.
`assertNotEquals` (4): enum vs enum (3, `SubstitutionVisibility`) i String vs String (1, SHA-256), identyczne typy po obu stronach.

## Non-infix matchers

Brak. Wszystkie matchery jednoargumentowe sa infiksowe; `shouldBeNull()`, `shouldBeEmpty()`, `shouldNotBeNull()` dotted (zero argumentow).

## Kept sites, Deferred: foreign-dirty

Brak. Zadna z 28 sciezek nie byla brudna w glownym drzewie; cztery brudne pliki uzytkownika (IrModuleExtractor.kt,
ContextParameterIrProbeTest.kt, ExtensionReceiverIrProbeTest.kt, Scala3ShapeGroundTruthTest.kt) nietkniete.

## Deviations

Brak zmian poza planem. Parytet prozny dla 25 klas z powodu 429 (jak w 150-03).

## Unverified

- Runtime ponad 20 klas (patrz Evidence), w tym piec recznie przepisanych miejsc: assertArrayEquals w
  KettleGradlePluginFunctionalTest (testy tej klasy padaja na 429), `shouldThrow` w ConsumerToolClasspathResolverTest
  (klasa: 1 PASS, 3 FAIL po obu stronach; nie sprawdzilem, ktory przypadek to ten test), `shouldBeNull` w SpikeHarnessSmokeTest (PASS), `shouldNotBeNull` w KettleGradlePluginTest (PASS).
- Renderowany tekst nieudanego `withClue`; inspekcje IDE; przebieg pelnego modulu.
