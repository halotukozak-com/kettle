---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 21
subsystem: testing
tags: [kotest, junit, kettle-util, kettle-consumer, kettle-consumer-support]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 21: kettle-consumer-support, kettle-consumer i kettle-util na matchery Kotest, helper assertThrows na shouldThrow

Wszystkie wywolania asercji JUnit w 2 + 9 + 3 plikach testowych trzech modulow oraz w helperze `dev.kettle.util.assertThrows`
(testFixtures) to teraz Kotest; przebieg ograniczony do klas planu jest identyczny przed i po w trzech modulach, a
`kettle-util` testFixtures nie wystawia juz JUnit.

## What changed

- Pliki: kettle-consumer-support (`DerivedJarCacheTest`, `KettleDoctorReportTest`), kettle-consumer (`ConsumerMainTest`,
  `DerivedJarAssemblerTest`, `DeterministicAssemblyTest`, `MultiReleaseJarSupportTest`, `PerUnitEmissionRobustnessTest`,
  `PermittedSubclassesDisagreementTest`, `SealedRefusalTest`, `SignedJarHygieneTest`, `WholeJarSidecarGuardTest`), kettle-util
  (`AssertThrowsTest`, `ClassLoadingTest`, `FreshNamesTest`, `AssertThrows.kt`, `build.gradle.kts`).
- Ksztalty: `assertEquals(e, a)` na `a shouldBe e`; `assertEquals(n, c.size)` na `c shouldHaveSize n` (Doctor 2, PerUnit,
  Permitted 2, Sealed 3, Deterministic - tablica bajtow); `assertNull`/`assertNotNull` na `shouldBeNull()`/`shouldNotBeNull()` z
  powiazaniem wartosci zamiast `!!` (DerivedJarCacheTest, 2 miejsca, zniknely 2 `!!`); `assertNotEquals` na `shouldNotBe`;
  `assertArrayEquals(before, actual)` na `actual shouldBe before` (2); `assertSame` na `shouldBeSameInstanceAs` (4);
  `assertThrows` na `shouldThrow` (ConsumerMainTest, WholeJarSidecarGuardTest, zwrocony wyjatek zachowany).
- Wiadomosci (150-RULES sekcja 8 po zaostrzeniu): dodane przeze mnie `withClue` byly 28, po przycieciu przed commitem
  **usunietych 20, zachowanych 8**. Zachowane niosa zrzut lub przyczyne: `one header + one row per entry, was:\n$rendered`
  (KettleDoctorReportTest), `what a build cache would key on` (DeterministicAssemblyTest), `got: ${result.skipped}`
  (PerUnitEmissionRobustnessTest), `got: ${mapped.unsupported}` x2 (PermittedSubclassesDisagreementTest), `got:
  ${result.diagnostics}` / `${mapped.unsupported}` / `${result.mapperUnsupported}` (SealedRefusalTest, 3). Istniejace wczesniej
  `withClue` w tych plikach nietkniete.
- `AssertThrows.kt`: nazwa, sygnatura (`reified T : Throwable`, `noinline executable: () -> Any`), `@IgnorableReturnValue` i KDoc
  bez zmian; cialo to `shouldThrow<T> { val _ = executable() }`. `kettle-util/build.gradle.kts`: `testFixturesApi(libs.junit.jupiter)`
  zastapione `testFixturesApi(libs.kotest.assertions.core)` wraz z komentarzem; `testImplementation(libs.junit.jupiter)` zostaje.
  `UtilTestFixturesConsumptionTest` (jedyny wywolujacy spoza kettle-util) bez zmian, kompiluje sie i przechodzi.
- `AssertThrowsTest`: piec metod o niezmienionych nazwach. Wewnetrzne wywolania testowanego helpera zostaja `assertThrows<...>`;
  zewnetrzne przechwycenie bledu w dwoch przypadkach negatywnych to teraz `shouldThrow<AssertionFailedError>` (niezalezne od
  helpera).

### Scripted rewrite disclosure

Skrypty w scratchpadzie (poza repo), zamiany tekstowe z asercja dokladnie jednego trafienia na wzorzec (`rep.apply`), plus dwie
petle regex: `assertEquals(DoctorDecision.X, entry.decision)` / `DoctorCacheStatus` w KettleDoctorReportTest (12 trafien,
operandy odwrocone) i `assertEquals(NES("outer..."), expr)` w FreshNamesTest (5). Caly diff przeczytany linia po linii po
uruchomieniu; potem kompilacja bez `e:` i parytet.

## Helper contract

| Przypadek | JUnit (przed) | Kotest `shouldThrow` (po) |
|---|---|---|
| nic nie rzucono | `AssertionFailedError`, tekst zawiera `nothing was thrown` | `AssertionFailedError`, `Expected exception java.lang.IllegalStateException but no exception was thrown.` |
| inny typ | `AssertionFailedError`, `cause` = rzucony wyjatek | `AssertionFailedError`, `cause` = rzucony wyjatek (pomiar 150-01) |
| podtyp | zwraca wyjatek | zwraca wyjatek |

Jedyna zmiana kontraktu: przypiety tekst w `fails when nothing is thrown` zmieniony z `nothing was thrown` na `no exception was
thrown` (aktualizacja przypietego tekstu zgodnie z planem i 150-MEASUREMENTS, bez oslabienia: nadal sprawdzany typ bledu i
fragment komunikatu). Przypadek "inny typ" nadal sprawdza `cause` instancja w instancje.

## Evidence

- Oba worktree odciete od master 3cfef2ee9a44d8587466c15ac954fd7036007f02; master przesunal sie tylko o commity dokumentacyjne
  (`git diff --stat 3cfef2ee HEAD` po sciezkach planu jest pusty), pliki planu czyste w glownym drzewie.
- Zakres (`scope-tests.py`, `--rerun-tasks --no-daemon --continue`; kettle-consumer rozszerzony o `UtilTestFixturesConsumptionTest`;
  kettle-util wybral takze `PowerAssertWiringTest`, bo wspomina zmieniony plik):

| modul | tests przed | tests po | failures/errors/skipped |
|---|---|---|---|
| kettle-consumer-support | 17 | 17 | 0/0/0 po obu stronach |
| kettle-consumer | 45 | 45 | 0/0/0 po obu stronach |
| kettle-util | 15 | 15 | 0/0/0 po obu stronach |

  `test-counts.py compare` exit 0 dla wszystkich trzech (dozwolone dodania 0); BUILD SUCCESSFUL po obu stronach i we wszystkich
  szesciu przebiegach (werdykt z linii BUILD i XML-owych snapshotow).
- Wspolny `~/.kettle/consumer-cache`: przed kazdym z szesciu przebiegow (3 moduly x before/after) katalog byl usuwany
  (`rm -rf`), a przebiegi before i after szly SEKWENCYJNIE (najpierw trzy before, potem trzy after), nigdy rownolegle. Kompilacje
  w worktree "after" w trakcie przebiegow before nie dotykaja cache.
- Kompilacja `compileTestKotlin` kettle-util, kettle-consumer-support, kettle-consumer (+ `compileTestFixturesKotlin`) z
  `--rerun-tasks` po obu stronach: `e:` 0 przed i po; `w:` 7 przed, 7 po, identyczny wielozbior po normalizacji sciezek i numerow
  linii. Dodatkowo `compileTestKotlin` kettle-metadata-frontend, kettle-tasty-emitter, kettle-testkit (konsumenci
  `testFixtures(project(":kettle-util"))`): BUILD SUCCESSFUL, `e:` 0, nic nie potrzebowalo JUnit przez dawne `testFixturesApi`.
- Baselines: `150-baselines/{kettle-consumer-support,kettle-consumer,kettle-util}-150-21.{before,after}.{totals,cases}`.

## Residual grep

Wzorzec z weryfikacji planu po 14 plikach `.kt` planu (komentarze pominiete): trafienia wylacznie na wywolania repo helpera
`assertThrows` (inna nazwa wlasna, nie JUnit): `AssertThrowsTest` linie 15, 20, 28, 37, 44, 46 (testowany helper; w tym
dwa wewnetrzne w lambdach `shouldThrow`) oraz deklaracja w `AssertThrows.kt:11`. Poza planem `git grep` po trzech `src` (wzorzec `org.junit.jupiter.api.(Assertions|assert)|Assertions.`) daje 3 trafienia:
`QualifiedNameTest.kt` (import assertEquals, plan 150-22) oraz `DeepRecursiveTest.kt` (importy `assertFalse` i `assertTrue`; plik
nie jest w zadnym planie i nie wystepowal w spisie - do decyzji orkiestratora, najlepiej 150-22). W 14 plikach planu: 0. Dotted-infix finder: brak trafien w plikach planu (wypisuje tylko deklaracje w
plikach spoza planu).

## Type ledger

53 miejsca `assertEquals`/`assertNotEquals` sprawdzone (52 + 1). Zadne nie jest proznym `shouldNotBe`. Miejsca o roznych typach
statycznych: `jarCount`/`tmpCount` (`Long`) vs `1L`/`0L` (literaly w typie actual); `getValue(...)` (`String!`) vs `String`;
`loader.urLs.toList()` (`List<URL>`) vs literal kolekcji (`T` ustala odbiornik); `ByteArray` vs `ByteArray` (porownanie
strukturalne wg pomiaru); `FileTime` vs `FileTime`; `NES` vs `NES` w FreshNamesTest i `OUTER_BASE_NAME` (obustronnie `NES`);
`output.count { }` (`Int`) vs `result.skipped.size` (`Int`). Jedyny `assertNotEquals` (hash `String` vs `String`) ma identyczne
typy. Nie znaleziono niedopasowania `NonEmptyString` vs `String`, `Set` vs `List`, `Char` vs `Int`.

## Non-infix matchers

Brak. Dot-form tylko dla `shouldBeNull()`, `shouldNotBeNull()`.

## Matchers used from the catalogue

Brak (kettle-consumer nie ma okablowania fixture modelu; uzyto zwyklych matcherow).

## Kept sites

Brak miejsc pominietych. Wiadomosci zachowane: 8 (patrz What changed).

## Deferred: foreign-dirty

`kettle-util/src/test/kotlin/dev/kettle/util/QualifiedNameTest.kt` nie byl w planie; w glownym drzewie na starcie ani przy commicie
nie byl juz brudny (status czysty), ale pozostaje poza zakresem 150-21 i trafia do 150-22. Brudne obce pliki nietkniete:
`IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `Scala3ShapeGroundTruthTest.kt`.

## Deviations

- Zewnetrzne przechwycenia w `AssertThrowsTest` zmienione z helpera na `shouldThrow` (patrz wyzej); decyzja zgodna z celem planu.
- Przyciecie `withClue` po zaostrzeniu sekcji 8 w trakcie wykonania (20 usunietych).

## Unverified

- Inspekcje IDE.
- Render komunikatow porazek (nic celowo nie oblano), w tym nowego tekstu helpera poza pinowaniem w `AssertThrowsTest`.
- Pelne przebiegi modulow (tylko klasy planu; reszta w CI); testy modulow kettle-metadata-frontend, kettle-tasty-emitter i
  kettle-testkit tylko skompilowane, nie uruchomione.
- Tranzytywne uzycie `~/.kettle/consumer-cache` przez zaleznosci runtime poza oczyszczaniem przed przebiegami.
