---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 15
subsystem: testing
tags: [kotest, matchers, kettle-compiler-plugin, junit-removal]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 18 plikow testowych kettle-compiler-plugin bez wywolan asercji JUnit
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/KettleTastyPipelineTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NestedClassifierDifferentialTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/NothingErasureAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/PluginRegistrarTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/RuntimeContractGroundTruthTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendAbiGroundTruthTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendDetectionDifferentialTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/SuspendOverloadRuntimeRoundTripTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/TypeAliasExtractionTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/UnsupportedFeatureSkipAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMangledMemberAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ValueClassMemberBridgeAcceptanceTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/VarargIrProbeTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/fixture/PluginDeriveEmitChecksTest.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/DifferentialSupport.kt
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KModuleNormalizer.kt
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 15: partia kettle-compiler-plugin (18 plikow) Summary

Wszystkie 159 wywolan asercji JUnit (assertEquals 126, assertNotEquals 4, assertNull 5, assertNotNull 3, assertSame 2,
assertThrows 19) w 18 zaplanowanych plikach kettle-compiler-plugin to teraz matchery Kotest; przebieg ograniczony do klas planu
jest identyczny przed i po (132 testy, 0 failures/errors/skipped, `compare` exit 0).

## What changed

- 18 plikow z zamrozonej listy, zaden nie pominiety. Importy asercji JUnit usuniete, importy Kotest wstawione w kolejnosci
  alfabetycznej; adnotacje (`@Test`, `@TempDir`, `@BeforeAll`) zostaly.
- Mapowanie: `assertEquals(e, a)` na `a shouldBe e`; `assertEquals(n, c.size)` na `c shouldHaveSize n` (10 miejsc);
  `assertEquals(true/false, x)` na `x.shouldBeTrue()` / `shouldBeFalse()` (3); `assertEquals(null, x)` na `x.shouldBeNull()` (2);
  `assertEquals(emptyList<String>(), x)` na `x.shouldBeEmpty()` (1); `assertNotEquals(u, a)` na `a shouldNotBe u` (4);
  `assertNull` na `shouldBeNull()` (5); `assertNotNull(x, msg)` + `x!!` na `val x = withClue(msg) { y.shouldNotBeNull() }` i
  uzycie `x` bez `!!` (3, VarargIrProbeTest); `assertSame(e, a, msg)` na `withClue(msg) { a shouldBeSameInstanceAs e }` (2);
  `assertThrows(IllegalStateException::class.java) {}` / `assertThrows<T> {}` na `shouldThrow<T> {}` (19, wszystkie z zachowaniem
  zwracanego wyjatku tam gdzie byl uzywany).
- Komunikaty niosace przyczyne, zmierzona wartosc lub zrzut zostaly zachowane doslownie jako `withClue(...) { ... }` (okolo 55
  miejsc); zadna wiadomosc nie zostala porzucona. Wieloliniowe konkatenacje komunikatow zachowaly uklad `"..." +` z wciedciem
  kontynuacji.
- Wyrazenia z infiksem w operandzie (`(a or b) shouldBe (X or Y or Z)` w ValueClassIrProbeTest) sa w nawiasach.
- Pomocnik `assertClassesEqual` (DifferentialSupport.kt) zostaje (nie-JUnit); jego cialo uzywa teraz `withClue` + `shouldBe`.
  Lokalne funkcje `assertIrPair` / `assertMappedPair` w SuspendOverloadRuntimeRoundTripTest tak samo zostaja, ich ciala sa na Kotest.

### Scripted rewrite disclosure

- Narzedzie scratch `mig15.py` (poza repo), jeden ksztalt: instrukcja na poczatku linii
  `assertEquals(e, a[, msg])` / `assertNotEquals(u, a[, msg])` o 2 lub 3 argumentach. Parser z rozpoznawaniem literalow
  (lacznie z `${...}` i raw stringami) dzieli argumenty na poziomie 0, odwraca operandy, skleja lancuchy `.x\n.y` w jedna linie,
  nawiasuje operand z infiksem/`?:`/`==`/`if`, zawija `a shouldBe\n    e` powyzej 120 kolumn, a komunikat obejmuje
  `withClue`. Zastosowane w ValueClassIrProbeTest (41), ValueClassMangledMemberAcceptanceTest (1),
  ValueClassMemberBridgeAcceptanceTest (2), VarargIrProbeTest (1), fixture/PluginDeriveEmitChecksTest (6),
  support/DifferentialSupport (1), support/KModuleNormalizer (3).
- Pozostale 11 plikow i wszystkie `assertNull`/`assertNotNull`/`assertSame`/`assertThrows` zostaly przepisane recznie (zamiana
  tekstu z asercja dokladnie jednego wystapienia).
- Dowod: caly diff przeczytany linia po linii (nie tylko kompilacja). Pierwszy przebieg skryptu mial wadliwe wciecie
  kontynuacji komunikatow wieloliniowych (zdjete o 4 kolumny); wykryte przy czytaniu diffu, plik przywrocony `git checkout` i
  skrypt puszczony ponownie po poprawce. Potem kompilacja bez `e:` i przebieg parytetu.
- Rozne: dwie linie powyzej 120 kolumn po migracji (zawiniete recznie).

## Evidence

- Oba worktree odciete od master 57cae697 (`git rev-parse HEAD`); master nie ruszyl sie do momentu commita, pliki planu czyste w
  glownym drzewie.
- Zakres przebiegu (25 filtrow `--tests` z `scope-tests.py`, w tym klasy pomocnicze i dotkniete przez pliki wsparcia;
  `--rerun-tasks --no-daemon`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| before | 132 | 0 | 0 | 0 |
| after | 132 | 0 | 0 | 0 |

  `test-counts.py compare` exit 0, dozwolone dodania 0. Werdykt z linii BUILD (SUCCESSFUL po obu stronach) i z XML-owych snapshotow.
- Kompilacja `:kettle-compiler-plugin:compileTestKotlin --rerun`: `e:` 0 przed i po; `w:` 27 przed, 11 po (znormalizowany
  multizbior po usunieciu sciezki worktree i numerow linii: po nie zyskal zadnej linii; zniknelo 16 ostrzezen
  "Unused return value of ..." na lambdach `assertThrows` w PluginDeriveEmitChecksTest).
- Baselines: `150-baselines/kettle-compiler-plugin-150-15.{before,after}.{totals,cases}`.

## Residual grep

`git grep` (wzorzec z weryfikacji planu, komentarze pominiete) po 18 plikach: 0 trafien. Wyszukiwarka dotted-infix nie
wskazuje zadnego miejsca w tych 18 plikach.

## Type ledger

130 miejsc `assertEquals`/`assertNotEquals` sprawdzonych (126 + 4). Miejsca z roznymi typami statycznymi, wszystkie przechodza w
przebiegu parytetu, zadne nie jest prozne:
- nullable actual vs non-null expected: `resolveOutputDir()` (`Path?`, 2), `configuration[KEY]` (`String?`), `descriptors[...]`
  (`String?` vs `String`, 6), `registrarService`/`processorService` (`String?`, 2), `boomRef?.descriptor`, `row?.groupValues?.get(1)`,
  `valueClassUnderlying?.dottedName` (`NES?` vs `NES`, 5), `t.packageName` (`NES?`, 2), `varargElementType` (`KTypeRef?` vs
  `KTypeRef`), `irVis[...]` / `metaVis[...]` (`String?` vs `String`, 3).
- `Any?` vs konkretny typ: `Method.invoke(...)` vs `"v"` / `7` (NothingErasureAcceptanceTest, 2), wynik `invokeObjectMethod` vs `String`
  (ValueClassMemberBridgeAcceptanceTest, 2).
- `byName[...]` (`Boolean?`) przepisane na `shouldBeTrue()`/`shouldBeFalse()` (3); null nadal oblewa asercje.
- `assertNotEquals` (4): `ExitCode` vs `ExitCode`; `descriptors[...]` vs `descriptors[...]` (`String?` obustronnie);
  `ir.dottedName` vs `md.dottedName` (`NES` obustronnie); `alias.location.line` vs `0` (`Int`). Identyczne typy statyczne, nie prozne.
- `Set<Boolean>` vs `Set<Boolean>`, `List<String>` vs `List<String>` (`["-Xfoo"] + contextParametersFlagArgs()`): bez niedopasowania.
Nie znaleziono niedopasowania `NonEmptyString` vs `String`, `Set` vs `List`, `Char` vs `Int` ani szerokosci liczbowych.

## Non-infix matchers

Brak. Dot-form tylko dla matcherow zero-argumentowych (`shouldBeNull()`, `shouldNotBeNull()`, `shouldBeTrue()`, `shouldBeEmpty()`).

## Matchers used from the catalogue

Zaden matcher domenowy (KModule, drzewo Scala3, ClassFacts) nie pasuje do ksztaltu asercji w tych plikach: porownywane sa pola
skalarne, deskryptory JVM, rozmiary i flagi dostepu. `KModuleNormalizer.normalize(a) shouldBe normalize(b)` porownuje
znormalizowane struktury calosciowo, bez dekompozycji, wiec `shouldBe` zostalo.

## Kept sites

Brak.

## Deferred: foreign-dirty

Zaden z 18 plikow nie byl brudny w glownym drzewie (przy starcie ani przy commicie). Brudne obce pliki, nietkniete:
`kettle-compiler-plugin/.../ir/IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`,
`kettle-tasty-emitter/.../Scala3ShapeGroundTruthTest.kt`. Plan ich nie dotyka.

## Deviations

- `assertEquals(emptyList<String>(), x)` zapisane jako `x.shouldBeEmpty()` (rownowazne dla `List<String>`), a `assertEquals(null, x)`
  jako `x.shouldBeNull()` (odwzorowanie `assertNull`).
- Przebieg "after" zostal raz przerwany i ponowiony: po jego starcie zawinalem recznie dwie linie powyzej 120 kolumn, wiec
  zakonczony przebieg dotyczy dokladnie commitowanych zrodel.

## Unverified

- Inspekcje IDE.
- Wyglad komunikatow porazek nowych `withClue`/matcherow (nic nie zostalo celowo oblane).
- Pelny przebieg modulu kettle-compiler-plugin i etykiet testKt (uruchomiono tylko domyslne `test` dla klas planu; reszta w CI).
- Inspektory Kotest nie zostaly uzyte (pomiar return-value-checker dla inspektorow nie byl tu potrzebny).
