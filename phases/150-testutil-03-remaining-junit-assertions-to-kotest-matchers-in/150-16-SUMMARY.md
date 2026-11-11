---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 16
subsystem: testing
tags: [kotest, junit, kettle-testkit]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 16: partia kettle-testkit (40 plikow) na matchery Kotest

Wszystkie 101 wywolan asercji JUnit w 40 plikach testowych kettle-testkit to teraz matchery Kotest; przebieg ograniczony do klas
(40 klas, 175 testow, 0 porazek/bledow/pominiec) jest identyczny przed i po (`compare` exit 0).

## What changed

- 40 plikow z zamrozonej listy (pod `kettle-testkit/src/test/kotlin/dev/kettle/testkit/`, w tym `consumer/`), zadnego nie pominieto.
- Mapowanie: `assertEquals(e, a)` na `a shouldBe e`; `assertNotEquals` na `shouldNotBe` (1); `assertNotNull(x)` na `x.shouldNotBeNull()` (14);
  `assertArrayEquals` na `shouldBe` (1, `ByteArray`); `assertThrows<T>` na `shouldThrow<T>` (2, `ScalaVersionsTest` z zachowanym
  `val exception`, `TastyQueryReadBackTest`); `assertEquals(n, x.size)` na `x shouldHaveSize n` (2: `typeParameters`,
  `setOf(...)` w `SkewFixtureHygieneTest`).
- Asercje z komunikatem (67 miejsc) to `withClue(msg) { ... }` z komunikatem przepisanym bez zmian (wielowierszowe
  komunikaty tez, w formie `withClue(\n    msg,\n) {`). Zadnego komunikatu nie pominieto, nawet gdy powtarza wartosci.
- Importy: dodane Kotest tam, gdzie potrzebne (w kolejnosci ASCII), usuniete importy asercji JUnit, w tym juz nieuzywany
  `Assertions.assertTrue` w `SkewFixtureHygieneTest`; adnotacje, `@TempDir`, `@Timeout`, `BeforeAll` zostaly.
- Ciagi zrodlowe fixture (Scala/Kotlin kompilowane jako wejscie) nietkniete; finder dotted-infix wskazuje tylko
  `Community2AllEightCollisionTest.kt:216-217`, czyli `.shouldBe(`/`.shouldContain(` wewnatrz takiego ciagu.

### Scripted rewrite disclosure

- Skrypt `mig16.py` (scratchpad, niezatwierdzony). Ksztalty: instrukcja konczaca linie `assertEquals/assertNotEquals/assertArrayEquals(e, a[, msg])`
  na `a shouldBe/shouldNotBe e` lub `withClue(msg) { ... }` (zbalansowany parser argumentow ze stringami i szablonami `${}`, w tym
  `$$"..."`), oraz `assertNotNull(x)` na `x.shouldNotBeNull()`; nawiasowanie operandu tylko przy infiksie najwyzszego poziomu
  (w tej partii nigdy nie zadzialalo); zawijanie do 120 kolumn; edycja importow. Operandy kopiowane doslownie.
- Dowod: caly diff (~800 linii) przeczytany; kompilacja 0 `e:`; rownowazny przebieg testow. Reczne edycje: dwa `assertThrows`,
  dwie zamiany `.size shouldBe n` na `shouldHaveSize` (+ import), usuniecie importu `assertThrows`.
- Przebieg operacyjny: pierwsza lista plikow (z wyciecia `<files>` planu) gubila `AllLibrariesCollisionTest.kt` (skleony z tagiem) i
  zostala poprawiona do listy z frontmatter przed jakimkolwiek przebiegiem; skrypt `before` uzyl `mapfile` (brak w bash 3 macOS),
  przez co jeden niezamierzony przebieg bez filtrow trafil do worktree `before`; zabilem go i powtorzylem przebieg `before` od zera.
  Zatwierdzone snapshoty pochodza z czystych przebiegow.

## Evidence

- Oba worktree odciete od master 57cae697 (`git rev-parse HEAD`). Master przesunal sie do 87d2b0a6 (plan 150-15, kettle-compiler-plugin);
  `git diff 57cae697 HEAD -- kettle-testkit` jest puste, a zadna z 40 sciezek nie jest brudna w glownym drzewie, wiec wynik
  odpowiada HEAD plus te zmiany.
- Przebieg zakresowy (`scope-tests.py`, 40 klas, `--rerun-tasks --no-daemon`), `BUILD SUCCESSFUL` w obu logach:

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 175 | 0 | 0 | 0 |
| after | 175 | 0 | 0 | 0 |

  Sumy z XML (`build/test-results/test`, 40 plikow w obu) tez 175/0/0/0. `test-counts.py compare` exit 0, dozwolone dodania 0.
- Kompilacja `:kettle-testkit:compileTestKotlin --rerun`: `e:` 0 przed i po; `w:` 7 przed, 5 po (znormalizowany multizbior: po jest
  podzbiorem; zniknely 2 ostrzezenia `Unused return value of 'parse'` w `ScalaVersionsTest` i `'topLevelClass'` w
  `TastyQueryReadBackTest`, oba z lambd `assertThrows`). Zadne ostrzezenie nie przybylo.
- Baseline: `150-baselines/kettle-testkit-150-16.{before,after}.{totals,cases}`.

## Residual grep

`git grep` (wzorzec z weryfikacji planu, komentarze pominiete) po 40 plikach: 0 trafien.

## Type ledger

85 miejsc (`assertEquals` 83, `assertNotEquals` 1, `assertArrayEquals` 1) sprawdzonych; rozne typy statyczne operandow:
- `Int` oczekiwane vs wynik z innego zrodla: `astsLastByte(tasty) shouldBe 0x09`, `lastByte shouldBe 0x80`,
  `frames.last().byteLength shouldBe 0`, `appliedTypeCount shouldBe 2`, `appliedTptCount shouldBe 0`, `result.errorCount shouldBe 0`,
  `value shouldBe 4/5/7/44/3` (wartosci z oracle): przeszly w przebiegu; wg MEASUREMENTS sekcja 5 liczbowe niedopasowanie nie jest
  zagrozeniem dla `shouldBe`.
- Nullable po stronie aktualnej, nie-null oczekiwana: `plainOutcome?.getOrThrow()`, `reducedOutcome?.getOrThrow()`,
  `outcome?.getOrNull()`, `abbreviatedType?.classifier` (6): przeszly.
- `Result.getOrThrow()` (`Any?`) vs `Int`/`String` w `CompanionFixtureTest` (5): przeszly.
- `emptySet<NonEmptyString>()` vs `actualEnclosingBoundRefusals` (Set tego samego typu).
- Jedyny `assertNotEquals` (`resolvedHash shouldNotBe derivedHash`): obie strony typu hash (ten sam typ statyczny), nie jest pusty.
Brak: niedopasowania `NonEmptyString`/`String`, `Set`/`List`/`Array` ani `Char` vs `Int`.

## Non-infix matchers

Brak. Jedyne formy z kropka to bezargumentowe `shouldNotBeNull()`.

## Matchers used from the catalogue

Brak: w tych plikach nie ma bloku pasujacego do matchera ClassFacts (150-06); zrodlem asercji sa pola typu `facts.superName`
(2 miejsca w `ClassFileFactsTest`, 1 w `Http4kConsumerProofTest`), dla ktorych katalog nie ma pojedynczego pasujacego matchera
bez oslabienia/zmiany asercji.

## Kept sites

Brak.

## Shared cache

Zrodla `kettle-testkit` nie odwoluja sie do `DerivedJarCache`, `defaultCacheRoot` ani `consumer-cache` (grep po `kettle-testkit/src`
i `build.gradle.kts`: 0). Trafienia repo leza w `kettle-consumer-support` i `kettle-gradle-plugin` (spike). Przebiegi nie dotykaly
`~/.kettle/consumer-cache` przez kod tego modulu; nie badano, czy robi to tranzytywnie zaleznosc runtime.

## Deferred: foreign-dirty

Brak. Zadna z 40 sciezek nie byla brudna w glownym drzewie na starcie ani przy commicie. Brudne cudze pliki (nietkniete):
`IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `Scala3ShapeGroundTruthTest.kt`.

## Deviations

- Plan podaje 101 wywolan; rozbicie: assertEquals 83, assertNotEquals 1, assertArrayEquals 1, assertNotNull 14, assertThrows 2 (razem 101).
- `assertNotNull(kt24Mv)` itd. w `SkewFixtureHygieneTest` dotyczy wartosci typu `List<Int>` (nie-null), wiec zostalo `shouldNotBeNull()` na
  nie-null wartosci (wierne oryginalowi, bez ostrzezen kompilatora).

## Unverified

- Inspekcje IDE.
- Render komunikatow porazki nowych `withClue`/matcherow (nic nie wywolano do porazki).
- Przebieg calego modulu kettle-testkit (tylko 40 klas; reszta w CI).
- Ewentualne tranzytywne uzycie `~/.kettle/consumer-cache` przez zaleznosci runtime.
