---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 14
subsystem: testing
tags: [kotest, matchers, kettle-compiler-plugin, junit-removal, withClue]
requires: ["150-01", "150-02", "150-03", "150-04", "150-05", "150-06"]
provides:
  - 26 plikow testowych kettle-compiler-plugin bez wywolan asercji JUnit
requirements-completed: [TESTUTIL-03]
key-files:
  modified:
    - kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ (26 plikow z frontmatter planu)
metrics:
  completed: 2026-11-11
---

# Phase 150 Plan 14: partia kettle-compiler-plugin (26 plikow), asercje JUnit na Kotest

Wszystkie 191 wywolan asercji JUnit (assertEquals 183, assertNotEquals 1, assertNull 3, assertSame 3, assertArrayEquals 1)
w 26 zaplanowanych plikach to teraz matchery Kotest; przebieg ograniczony do klas planu jest identyczny przed i po
(163 testy, 0 failures/errors/skipped, `compare` exit 0). Z 68 komunikatow starych wywolan usunieto 38, zachowano 30.

## What changed

- 26 plikow z frontmatter planu, zaden nie pominiety (ContextParameterIrProbeTest i ExtensionReceiverIrProbeTest migrowane na
  bazie HEAD). Importy asercji JUnit usuniete, importy Kotest wstawione na posortowanym miejscu (istniejace nie ruszane);
  adnotacje (`@Test`, `@TempDir`, `@BeforeAll`, `@TestInstance`) zostaly.
- Mapowanie: `assertEquals(e, a)` na `a shouldBe e`; `assertEquals(n, c.size)` na `c shouldHaveSize n` (10 miejsc, w tym
  `Array<*>` w EnumRuntimeBackingTest); `assertEquals(false, x)` na `x.shouldBeFalse()` (1);
  `assertEquals(emptyList<KTypeRef>(), x)` na `x.shouldBeEmpty()` (3); `assertNotEquals(u, a)` na `a shouldNotBe u` (1);
  `assertNull` na `shouldBeNull()` (3); `assertSame(e, a)` na `a shouldBeSameInstanceAs e` (3); `assertArrayEquals(e, a)` na
  `a shouldBe e` (1, `ByteArray`). Porownania `Any?` z wyniku `Method.invoke(...)` z `true` zostaja `shouldBe true` (typ nie
  pozwala na `shouldBeTrue()`).
- Wyrazenia z infiksem/`if` w operandzie w nawiasach (`kind shouldBe (if (...) A else B)`); wieloliniowe lancuchy
  `.single { }\n.typeParameters\n.variance` zlozone w jedna linie tam, gdzie miesci sie w 120 kolumnach.

### Scripted rewrite disclosure

- Skrypt scratch `mig14.py` (poza repo, oparty na parserze argumentow z `mig15.py`), ksztalty: instrukcja na poczatku linii
  `assertEquals/assertNotEquals(e, a[, msg])`, `assertNull(x)`, `assertSame(e, a)`, `assertArrayEquals(e, a[, msg])`. Operandy
  kopiowane doslownie, odwrocona kolejnosc, nawiasowanie operandow z infiksem, `.size` + literal calkowity na `shouldHaveSize`,
  `emptyList<T>()` na `shouldBeEmpty()`, `true/false` na `shouldBeTrue/False()` (poza `.invoke(`). Komunikat: domyslnie
  porzucany, `withClue` tylko dla jawnej listy (plik, wiersz) z ksztaltami reason/dump/measurement.
- Reczne poprawki po skrypcie: 3 wielolinijkowe `listOf(...)` w IrModuleExtractorTest (zle wciecie po sklejaniu), skrocenie
  piec komunikatow zachowanych (patrz nizej), ostatnia linia komunikatu InterfaceDelegationProbeTest > 120 kolumn.
- Dowod: caly diff (26 plikow) przeczytany linia po linii, kompilacja bez `e:`, przebieg parytetu.

## Withclue ledger

Dotyczy komunikatow starych wywolan JUnit (68: 67 w `assertEquals/assertNotEquals`, 1 w `assertArrayEquals`; z tego
usuniete 37 + 1, zachowane 30; liczone przez `mig14.py`). Istniejace wczesniej `withClue` (98 wywolan, nie z tych wywolan)
nie sa tu przycinane: nalezy do planow 27/28.

| | liczba |
|---|---|
| komunikaty starych wywolan JUnit | 68 |
| usuniete | 38 |
| zachowane jako `withClue` | 30 |
| `withClue` (wywolania, bez importow) w 26 plikach: HEAD / po | 98 / 128 (98 + 30) |

Zachowane (30) nalezą do kategorii sekcji 8 RULES: zrzut (pelna lista metod/pol, `$entries`, `$members`, `$mppLines`, dostepy
forwarderow, `describeDeclarations()`: InnerClassIrProbeTest 6, InterfaceDelegationProbeTest 5, DataClassIrOriginTest 2 + 1,
FacadeJvmGroundTruthTest 1, ExtensionAmbiguityAcceptanceTest 1), przyczyna/pomiar (DefaultArgumentGroundTruthTest 4,
ConstructorDefaultGroundTruthTest 2, IrModuleExtractorTest 1, DataClassIrOriginTest 2, InterfaceDelegationProbeTest 2) oraz
element petli/helpera (DifferentialEquivalenceTest `file $fileName`, ExpectActualDefaultExtractionTest 2). Podzial na
kategorie przyblizony: czesc komunikatow laczy zrzut z przyczyna. Skrocone z zachowaniem sedna: DataClassIrOriginTest copy/component1 (usuniete wartosci, zostaje
"Kotlin forbids overriding ..."), ExpectActualDefaultExtractionTest 2 (usuniete `mpp=/plain=` i `$plainHas`, zostaje element
petli i zrzut linii), InterfaceDelegationProbeTest GStore.pick (zostaje `isTypeParameterRef=`), ConstructorDefaultGroundTruthTest
2 (usuniete `got: $x`).

Usuniete (przyklady): "itf must equal ... for bar$default's INVOKESTATIC"; "kettle/sample/Sized's <init> descriptor set
drifted; MEASURED: ..." (4 miejsca, matcher drukuje aktualna wartosc); "context-parameter IR name drifted from the measured value;
update MEASURED_..." (5, nazwa stalej jest w linii zrodla); "warnings were: ${out.kettleWarnings}" (`shouldHaveSize` drukuje
`Values:`; 4 miejsca `.size`); "expected the multiplatform compile's .tasty set to equal ..." (restates); "...must be
identical across independent runs" (2); komunikaty InnerClassIrProbeTest "...drifted; measured: ..." (10, aktualna wartosc w
matcherze; dwa z nich cytowaly identyfikator planu 13-02).

## Evidence

- Oba worktree odciete od master d42a0e69 (`git rev-parse HEAD`). Master poszedl dalej w trakcie (7cc2df98 oraz commity
  planow 144/149/150-22: produkcyjne IrModuleExtractor.kt, NestedClassRouting.kt i dokumenty planistyczne); zadne z 26 plikow
  planu nie zmienilo sie na master od startu worktree, wiec wynik rowna sie HEAD plus ta partia (produkcyjne zmiany DeepRec
  nie byly w worktree; parytet dotyczy testow na d42a0e69).
- Zakres przebiegu (filtry `--tests` z `scope-tests.py` dla 26 plikow, `--rerun-tasks --no-daemon`, werdykt z linii BUILD i XML):

| | tests | failures | errors | skipped | BUILD |
|---|---|---|---|---|---|
| before | 163 | 0 | 0 | 0 | SUCCESSFUL |
| after | 163 | 0 | 0 | 0 | SUCCESSFUL |

  `test-counts.py compare` exit 0, dozwolone dodania 0.
- Kompilacja `:kettle-compiler-plugin:compileTestKotlin --rerun`: `e:` 0 przed i po; `w:` 11 przed, 11 po (te same linie).
- Baselines: `150-baselines/kettle-compiler-plugin-150-14.{before,after}.{totals,cases}`.

## Residual grep

`git grep -E` (wzorzec z weryfikacji planu, komentarze pominiete) po 26 plikach: 0 trafien. Wyszukiwarka dotted-infix nie
wskazuje zadnego miejsca w tych plikach.

## Type ledger

184 miejsc `assertEquals`/`assertNotEquals` sprawdzonych (183 + 1). Miejsca z roznymi typami statycznymi, wszystkie przechodza
w parytecie, zadne nie jest prozne:
- nullable actual vs non-null expected: `foo.superClass?.dottedName` / `extensionReceiver?.type?.dottedName` (`NES?` vs `NES`,
  ok. 10, IrModuleExtractorTest), `ctor.singleOrNull()?.descriptor` (`String?`, 3, InnerClassIrProbeTest).
- `Any?` vs konkretny typ: wyniki `Method.invoke(...)` vs `String`/`Int`/`true` (AbstractMemberDefaultGroundTruthTest 3,
  DataClassRuntimeBackingTest 8, EnumRuntimeBackingTest 4), `area`/`result` vs `Int` (ConstructorDefaultGroundTruthTest 1,
  DefaultArgumentGroundTruthTest 4, `String` 2). Kotest porownuje `Int` z `Integer` poprawnie; zaden `Char` vs `Int`.
- `assertNotEquals` (1): `String` vs `String` (`toStringOrigin` vs stala); identyczne typy statyczne, nie prozne.
- `Set<NES>` / `List<NES>` po obu stronach (bez mieszania `Set` z `List`); `List<Pair<NES, Boolean>>` obustronnie.
Nie znaleziono niedopasowania `NonEmptyString` vs `String`, `Set` vs `List` ani `Char` vs `Int`. Szerokosci liczbowe: `maskFor(...)`
(`Int`) vs `Int` bez rozbieznosci.

## Non-infix matchers

Brak. Dot-form tylko dla matcherow zero-argumentowych (`shouldBeNull()`, `shouldBeFalse()`, `shouldBeEmpty()`).

## Matchers used from the catalogue

Zaden matcher domenowy (KModule, drzewo Scala3, ClassFacts) nie pasuje do ksztaltu tych asercji: porownywane sa nazwy,
deskryptory JVM, rozmiary, flagi i znormalizowane struktury. Nowych matcherow nie dodano (zaden wzorzec asercji ani
komunikatu nie powtarza sie w trzech miejscach w tym zakresie poza juz zachowywanymi zrzutami o roznej tresci).

## Kept sites

Brak (patrz Withclue ledger dla zachowanych komunikatow).

## Deferred: foreign-dirty

Zaden z 26 plikow nie byl brudny w glownym drzewie. Brudne obce pliki w momencie startu: `ClassFileEditorTest.kt`
(kettle-tasty-emitter, WIP uzytkownika), nietkniete.

## Deviations

- Plan oczekiwal 191 wywolan w 26 plikach (zgodne). Wczesniejsze `withClue` w tych plikach (98) pozostawione planom 27/28.
- `assertEquals(emptyList<KTypeRef>(), x)` zapisane jako `x.shouldBeEmpty()` (rownowazne dla `List<KTypeRef>`).

## Unverified

- Inspekcje IDE.
- Wyglad komunikatow porazek nowych `withClue`/matcherow (nic nie zostalo celowo oblane).
- Pelny przebieg modulu kettle-compiler-plugin i etykiet testKt (uruchomiono tylko domyslne `test` dla klas planu; reszta w CI).
- Zgodnosc z produkcyjna zmiana na master 7cc2df98 / 4847f100 (IrModuleExtractor.kt): worktree byl na d42a0e69.
