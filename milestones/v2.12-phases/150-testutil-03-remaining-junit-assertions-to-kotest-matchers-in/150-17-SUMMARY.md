---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 17
subsystem: testing
tags: [kotest, matchers, kettle-testkit, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 32 plikow testowych kettle-testkit (consumer/ i spike/) bez wywolan asercji JUnit
key-files:
  modified:
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/ (31 plikow z zamrozonej listy planu)
    - kettle-testkit/src/test/kotlin/dev/kettle/testkit/spike/ContextReuseCanaryTest.kt
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 17: partia kettle-testkit (32 pliki) Summary

Wszystkie 120 wywolan asercji JUnit (assertEquals 119, assertNotEquals 1) w 32 zaplanowanych plikach kettle-testkit to teraz
matchery Kotest; przebieg ograniczony do klas planu jest identyczny przed i po (115 testow, 0 failures/errors, 1 skipped,
`compare` exit 0).

## What changed

- 32 plikow z zamrozonej listy, zaden nie pominiety. Importy `Assertions.assertEquals`/`assertNotEquals` usuniete, importy Kotest
  wstawione w kolejnosci alfabetycznej; adnotacje (`@Test`, `@TempDir`, `@Timeout`, `@AfterAll`, `@ParameterizedTest`) zostaly.
- Mapowanie: `assertEquals(e, a)` na `a shouldBe e`; `assertEquals(e, a, "msg")` na `withClue("msg") { a shouldBe e }`
  (99 miejsc, komunikaty zachowane doslownie, takze wieloliniowe konkatenacje); `assertEquals(n, c.size)` na `c shouldHaveSize n`
  (12 miejsc: facades, parts, renderOwners, files, creates, bytesTakingCreates, createDefaults, tooNewDiagnostics,
  confirmedRefusals, jvmZeroArgCopy, htmlDefaultCollisions); `assertEquals(emptyList<Any>(), x)` na `x.shouldBeEmpty()` (1,
  TooNewMetadataVersionAssemblyTest); `assertNotEquals(circle, square, msg)` na `withClue(msg) { square shouldNotBe circle }` (1).
- Jedna asercja z koncowa lambda-wiadomoscia (`assertEquals(2, htmlDefaultCollisions.size) { "..." }` w
  KotlinxHtmlRealLibraryConsumerProofTest) przepisana recznie na `withClue("...") { htmlDefaultCollisions shouldHaveSize 2 }`.
- Osiem miejsc, w ktorych aktualna wartosc to wielolinijkowe wywolanie `ConsumerJarOracle.run(...)`, ma postac
  `withClue(...) { ConsumerJarOracle.run(...) shouldBe "wartosc" }` (operand wywolania bez zmian).
- Trzy linie, ktore po przesunieciu o jedno wciecie przekroczyly 120 kolumn, zawiniete recznie (dwa komunikaty jako `"..." +`,
  jeden operand po `shouldBe`).
- Zrodla fixture (Scala/Kotlin w literalach tekstowych, np. kotest-as-input) nietkniete; wyszukiwarka dotted-infix w tych plikach
  wskazuje wylacznie takie literaly (KotestAssertionsCoreRealLibraryConsumerProofTest, KotestOkioSqldelightKotlinxIoCollisionTest).

### Scripted rewrite disclosure

- Narzedzie scratch `mig17.py` (poza repo; pochodna `mig15.py` z planu 150-15), jeden ksztalt: instrukcja na poczatku linii
  `assertEquals(e, a[, msg])` / `assertNotEquals(u, a[, msg])` o 2 lub 3 argumentach, z parserem rozpoznajacym literaly
  (w tym `${...}` i raw stringi `$$"..."`), odwroceniem operandow, nawiasowaniem operandu z infiksem/`?:`/`==`, zawijaniem
  `a shouldBe\n e` powyzej 120 kolumn i opakowaniem komunikatu w `withClue`. Wywolania z koncowa lambda pomijane (1 miejsce,
  recznie). Drugi skrypt (`imp17.py`) poprawil importy; trzeci (`fix17.py`) zamienil `x.size shouldBe n` na `x shouldHaveSize n`
  i skleil `) shouldBe\n "literal"`.
- Dowod: caly diff (1273 linie, `-U1`) przeczytany linia po linii przed kompilacja; wykryte i poprawione recznie: `shouldBe` na
  `.size` zamiast `shouldHaveSize` (11), zbedne nawiasy wokol konkatenacji literalow (JsonReflectiveLibrariesCollisionTest),
  brzydkie zawiniecie `) shouldBe\n "..."` (8), linie ponad 120 kolumn (3). Potem kompilacja bez `e:` i przebieg parytetu.

## Evidence

- Oba worktree odciete od master 87d2b0a6 (`git rev-parse HEAD`). W trakcie pracy master przesunal sie do 363ea3c9 (plan
  150-16: kettle-testkit, inne pliki); `git diff --name-only 87d2b0a6 HEAD` nie zawiera zadnego z 32 plikow tego planu, wiec wynik
  rowna sie HEAD plus zmiany planu.
- Zakres przebiegu: 34 filtry `--tests` z `scope-tests.py` (32 klasy planu plus `ClassFacts*` i `DatetimeClassFacts*`, klasy
  pomocnicze wskazane przez plik wsparcia), `cleanTest test --continue --no-daemon --rerun-tasks`, before i after rownolegle:

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 115 | 0 | 0 | 1 |
| after | 115 | 0 | 0 | 1 |

  `test-counts.py compare` exit 0, dozwolone dodania 0. Werdykt z linii BUILD (SUCCESSFUL po obu stronach, 6m38s i 6m16s) i z
  XML-owych snapshotow. Jedyny skipped to `ContextReuseCanaryTest` (`@EnabledIfSystemProperty`), taki sam przed i po.
- Kompilacja `:kettle-testkit:compileTestKotlin --rerun`: `e:` 0 po. Po stronie "before" log kompilacji pochodzi z przebiegu testow
  (zawiera tez kompilacje innych modulow: 8 linii `w:`), po stronie "after" z osobnej kompilacji samego modulu (7 linii `w:`);
  znormalizowany multizbior (bez sciezek worktree i numerow linii) po nie zyskal zadnej linii (jedyna roznica: ostrzezenie
  o `ExperimentalCompilerApi` obecne tylko w logu "before").
- Baselines: `150-baselines/kettle-testkit-150-17.{before,after}.{totals,cases}`.
- `~/.kettle/consumer-cache`: w moich modulach (`kettle-testkit`, `kettle-consumer`, `buildSrc`) `git grep` po
  `DerivedJarCache|defaultCacheRoot|consumer-cache` nie znajduje definicji w zrodlach produkcyjnych (trafienia sa tylko w testach);
  nie badalem tego dalej. Przebiegi before i after szly rownolegle w osobnych worktree i obie byly zielone z identycznym
  zestawem wynikow, wiec ewentualne wspoldzielenie cache nie zmienilo werdyktu; nie weryfikowalem jednak, czy nie maskuje
  rozbieznosci (obie strony mogly czytac te same wpisy).

## Residual grep

`git grep` (wzorzec z weryfikacji planu, komentarze pominiete) po 32 plikach: 0 trafien. Dotted-infix: tylko literaly Scala w
fixture (wyzej).

## Type ledger

120 miejsc `assertEquals`/`assertNotEquals` sprawdzonych (119 + 1). Miejsca z roznymi typami statycznymi, wszystkie przechodza
w przebiegu parytetu, zadne nie jest prozne:
- `Any?` actual vs `String`/`Int` expected: wynik `ConsumerJarOracle.run(...)` / `value` / `jvmValue` / `outcome?.getOrNull()` /
  `getOrThrow()` vs literaly (okolo 55 miejsc); numeryczna luznosc `shouldBe` (MEASUREMENTS 5) sprawia, ze `Any?`
  z `Integer` vs `Int` przechodzi tak jak wczesniej.
- `String?` actual vs `String` expected: `sortedOfHost?.descriptor`, `maxOfAllHost?.descriptor`, `totalLengthHost?.descriptor`,
  `rootCause?.javaClass?.name`.
- `Any?` vs `Any?`: `ValueClassConsumerProofTest` (`value shouldBe expected`), `VersionSkewConsumerProofTest`
  (`value shouldBe expectedRun`, `Any?` vs `String`).
- `Set<String>` vs `Set<String>`, `List<String>`/`List<Int>` vs `List<...>` bez niedopasowania (m.in. `ldtParts` vs
  `partClassNames.toSet()`, `queryResultEntries.map { it.construct }` vs kolekcyjny literal `[...]` zgodny z `T` odbiornika).
- `NES` vs `NES` wszedzie, gdzie porownywane sa nazwy (`merged.fileName`, `jvmFacadeInternalName`, `jvmOwnerInternalName`);
  `.toString()` zostaje na actual tam, gdzie oryginal porownywal z `String`.
- `assertNotEquals(circle, square)`: oba operandy `Any?` (wyniki `ConsumerJarOracle.run`), ten sam typ statyczny, nie prozne.
Nie znaleziono niedopasowania `NonEmptyString` vs `String`, `Set` vs `List`, `Char` vs `Int` ani szerokosci liczbowych.

## Non-infix matchers

Brak. Dot-form tylko dla zerowo-argumentowego `shouldBeEmpty()`.

## Matchers used from the catalogue

Zaden matcher domenowy (ClassFacts z 150-06) nie pasuje do ksztaltu asercji w tych plikach: porownywane sa wyniki wykonania JVM,
deskryptory jako `String`, nazwy NES i rozmiary. Brak blokow dekomponujacych ClassFacts do zastapienia.

## Kept sites

Brak.

## Deferred: foreign-dirty

Zaden z 32 plikow nie byl brudny w glownym drzewie (przy starcie ani przy commicie). Brudne obce pliki, nietkniete:
`kettle-compiler-plugin/.../ir/IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`,
`kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt`.

## Deviations

- Plan liczy 120 wywolan; zgodnie. Dodatkowo, poza literalnym mapowaniem: `assertEquals(emptyList<Any>(), x)` jako
  `x.shouldBeEmpty()` i `.size` jako `shouldHaveSize` (RULES sekcja 5).

## Unverified

- Inspekcje IDE.
- Wyglad komunikatow porazek nowych `withClue`/`shouldHaveSize` (nic nie zostalo celowo oblane).
- Pelny przebieg modulu kettle-testkit (uruchomiono klasy planu; reszta w CI).
- Wspoldzielony `~/.kettle/consumer-cache` miedzy worktree'ami: nie zbadano, czy zrodlo produkcyjne go uzywa (grep bez trafien).
- Inspektory Kotest nie zostaly uzyte.
