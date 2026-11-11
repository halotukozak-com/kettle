---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 19
subsystem: testing
tags: [kotest, junit, kettle-metadata-frontend]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 19: partia kettle-metadata-frontend (22 plikow) na matchery Kotest

Wszystkie 271 wywolan asercji JUnit w 22 plikach testowych kettle-metadata-frontend to teraz matchery Kotest; przebieg
ograniczony do klas planu jest identyczny przed i po (145 testow, 0 bledow), a 2 ostrzezenia return-value-checkera z tych plikow
zniknely.

## What changed

Pliki (`kettle-metadata-frontend/src/test/kotlin/dev/kettle/metadata/`): AbbreviatedTypeAliasTest, AsmFactTest,
ClassifierRefNormalizationTest, ClasspathIndexTest, CollectionSupertypeClassifierExtractionTest, DataEnumSealedExtractionTest,
JvmAbiFactThreadingTest, KmpLibraryMetadataSkewTest, MetadataClassExtractionTest, MetadataDataObjectExtractionTest,
MetadataMemberExtractionTest, MetadataModuleExtractionTest, MetadataReaderTest, MetadataSurfaceProbeTest,
MetadataTypeMappingTest, MetadataVersionGroundTruthTest, PermittedSubclassesExtractionTest, PropertyOverrideExtractionTest,
SplitClassNameTest, SynthesizedMemberKindProbeTest, TooNewMetadataVersionDiagnosticTest, ValueClassMetadataExtractionTest.
Rozbicie 271 wywolan: assertEquals 220, assertNull 27, assertNotNull 20, fail 2, assertThrows 2; zadnego assertNotEquals.

Ksztalty:
- `assertEquals(e, a)` na `a shouldBe e` (kolejnosc operandow zachowana: wywolanie badane zostaje po stronie, po ktorej stalo).
  Wieloliniowy oczekiwany operand (np. `KTypeAbbreviation(...)`, `listOf(...)`, `setOf(...)`) zostal zachowany dosłownie w nastepnej
  linii po `shouldBe`.
- `assertEquals(e, a, "msg")` i `assertNull(x, "msg")` na `withClue("msg") { ... }` (wiadomosc niesie powod, wiec zostaje
  slowo w slowo; dlugie wiadomosci jako blok `withClue(\n "...",\n) {`). `assertNotNull(x, "msg")` na
  `withClue("msg") { x.shouldNotBeNull() }`.
- `assertNull(x)` na `x.shouldBeNull()`; `assertNotNull(x)` na `x.shouldNotBeNull()`. Tam, gdzie oryginal uzywal potem `x!!`,
  wartosc jest wiazana z zwrotu (`sequence.shouldNotBeNull().isInterface...`, `val mv = withClue(...) { ... shouldNotBeNull() }`,
  `val thrown = withClue(...) { strictEx.shouldNotBeNull() }`), wiec zniklo 6 `!!`.
- `assertEquals(n, c.size)` na `c shouldHaveSize n` (7 miejsc: MetadataMember 2, MetadataModule 1, MetadataReader 1,
  CollectionSupertype 1, TooNew 2). W 2 z nich wiadomosc tylko powtarzala wartosci (`..., got: ${...}`), wiec zostala usunieta (matcher
  wypisuje wartosci); w pozostalych, gdzie wiadomosc niesie powod (`regardless of how many classes trip it`, `the flag is global...`,
  `stripped-@Metadata refusal`), zostal `withClue`.
- `assertEquals(true/false, e)` na `e.shouldBeTrue()` / `e.shouldBeFalse()` (2 miejsca w PropertyOverrideExtractionTest).
- `assertThrows<IllegalArgumentException>` na `shouldThrow<...>` (PermittedSubclassesExtractionTest, SplitClassNameTest).
- `fail(...)` na `io.kotest.assertions.fail(...)` (2 miejsca w MetadataVersionGroundTruthTest, oba po `?:`).
- Dwa lambdy `outcome.fold(onSuccess = ..., onFailure = ...)` w MetadataVersionGroundTruthTest koncza sie teraz jawnym `Unit`
  (wczesniej koncowa asercja JUnit zwracala Unit, a `withClue { ... shouldBe ... }` zwraca wartosc; bez tego `fold` dostalby
  niejednolity typ i ostrzezenie o zignorowanej wartosci).
- Importy: dodane importy Kotest dla uzytych matcherow, usuniete importy asercji JUnit; adnotacje (`@Test`, `@TempDir`,
  `@ParameterizedTest`, `@MethodSource`) zostaly. Kolejnosc blokow importow zachowana (ASCII, potem java/kotlin); diff importow
  zawiera wylacznie dodane Kotest i usuniete JUnit.

Ujawnienie skryptow (skrypty w scratchpadzie, nie w repo): (1) skrypt Pythona zamienil `assertEquals(e, a)` i `assertNull(x)` zaczynajace
linie, parsujac zbalansowane argumenty i odwracajac operandy; operand w nawiasach tylko gdy na najwyzszym poziomie ma `?:`, `==`,
`&&`, `||`, `to`, `is`, `in`, `as`, porownanie lub wywolanie infiksowe; wywolania z innym niz 2/1 argumentow, z wieloliniowym
aktualnym operandem lub zawierajace `.size` / literal boolowski zostaly pominiete i zrobione recznie. (2) Drugi skrypt zamienil
3-argumentowe `assertEquals` i 2-argumentowe `assertNull` z jednoliniowa wiadomoscia na `withClue`. (3) Reszta (wiadomosci
wieloliniowe, `assertNotNull`, rozmiary, `assertThrows`, `fail`, bool, wieloliniowy aktualny operand) to reczne edycje przez skrypt z
dokladnymi podmianami (kazda podmiana asercjonuje dokladnie jedno trafienie). (4) Skrypt importow. Dowod ksztaltow: pelny diff
skryptu (1) przeczytany przed uzyciem (w nim wylapane bledy: zwiniecie wieloliniowych operandow i wstawianie dodatkowych
nawiasow, poprawione przed zatwierdzeniem), diff skryptu (2) przeczytany, diffy `MetadataVersionGroundTruthTest` i
`TooNewMetadataVersionDiagnosticTest` przeczytane w calosci po edycjach recznych, kompilacja bez bledow i identyczny przebieg
parytetu. Uwaga operacyjna: pierwsze uruchomienie skryptu (2) padlo na imporcie modulu i zostawilo puste pliki (otwarcie do zapisu
przed przetworzeniem); przywrocone `git checkout` w worktree przed ponownym uruchomieniem, skrypt poprawiony.

## Evidence

- Oba worktree odciete od mastera 363ea3c98e91505c77ac9482d193a176e0254927. Master przesunal sie do 1a13821e (plan 150-17, modul
  kettle-testkit); `git diff 363ea3c9 1a13821e -- kettle-metadata-frontend` jest pusty, wiec zadna ze sciezek tego planu nie zmienila sie.
- Przebieg ograniczony (22 klasy przez `scope-tests.py`, `--rerun-tasks --no-daemon`, werdykt z linii BUILD i z XML przez `test-counts.py`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| przed | 145 | 0 | 0 | 0 |
| po | 145 | 0 | 0 | 0 |

  `test-counts.py compare` zwrocil kod 0 (dozwolone dodania: 0); BUILD SUCCESSFUL po obu stronach.
- `:kettle-metadata-frontend:compileTestKotlin --rerun`: `e:` 0 przed i 0 po; `w:` 2 przed, 0 po (oba to `Unused return value of ...
  coerced to 'Unit' due to a functional parameter type` na lambdach `assertThrows` w PermittedSubclassesExtractionTest i
  SplitClassNameTest). Zadne ostrzezenie nie przybylo.
- Wspolny `~/.kettle/consumer-cache`: grep `DerivedJarCache|defaultCacheRoot|consumer-cache` po `kettle-metadata-frontend`, `kettle-testkit`
  i `kettle-util` (bez `build/`) daje 0 trafien; modul czyta tylko jary fixture z konfiguracji `kettle-testkit` (toyFixture,
  coreFixture, itd.), wiec kod modulu nie dotyka cache. Czy robi to tranzytywnie zaleznosc runtime, nie badano.

## Residual grep

`git grep` po 22 plikach (wzorzec weryfikacji planu, komentarze wykluczone): 0 trafien. Dotted-infix finder (z worktree po
edycjach) wypisuje dla kettle-metadata-frontend tylko deklaracje w `support/MetadataDiagnosticMatchers.kt` (poza tym planem), zadne z
22 plikow.

## Type ledger

220 miejsc `assertEquals` sprawdzonych (0 `assertNotEquals`). Miejsca o roznych typach statycznych operandow, wszystkie przechodza
w parytecie, zadne nie jest prozne `shouldNotBe`:
- nullable aktualny vs non-null oczekiwany (`NES?` vs `NES`): `jvmOwnerInternalName`, `jvmGetterName`, `jvmFieldName`, `jvmMethodName`,
  `jvmFacadeInternalName`, `packageName` (w tym `SplitClassNameTest`), plus `decl?.name`, `decl?.jvmGetterName` (4 miejsca z `?.`)
  w MetadataMemberExtractionTest oraz `of.signature?.descriptor` (`String?` vs `String`).
- oczekiwany `[...]` (literal kolekcji) vs aktualny `List<NES>`/`List<KTypeRef>`: ten sam typ elementu, odbiornik ustala `T`;
  kompiluje sie i przechodzi.
- `Set` vs `Set` i `List` vs `List` wszedzie tam, gdzie oryginal porownywal te same kolekcje (`.toSet()` zostaje po stronie aktualnej).
- `NES` oczekiwany vs `NES` aktualny przy nazwach i deskryptorach; `.toString()` zostaje na aktualnym tam, gdzie oryginal porownywal
  zwykly `String`.
Nie znaleziono niedopasowania szerokosci liczbowych, `NonEmptyString` vs `String`, `Set` vs `List`/`Array` ani `Char` vs `Int`.
Rozbicie liczby miejsc w kategorii nullable jest przyblizone (czytane z diffu i sygnatur w kettle-model, nie policzone narzedziem).

## Non-infix matchers

Brak. Formy z kropka to wylacznie bezargumentowe `shouldBeNull()`, `shouldNotBeNull()`, `shouldBeTrue()`, `shouldBeFalse()`,
`shouldHaveSingleDiagnostic()`.

## Matchers used from the catalogue

- `shouldHaveSingleDiagnostic` (150-05, `dev.kettle.metadata.support`): 3 miejsca (ClassifierRefNormalizationTest, MetadataClassExtractionTest,
  MetadataMemberExtractionTest), zastepuja pare `assertEquals(1, x.size)` + `.single()`.
- `shouldHaveReasonContaining` (150-05): 1 miejsce (MetadataMemberExtractionTest, `FAKE_OVERRIDE`), zastepuje
  `single().reason shouldContain`; sprawdza ta sama zawartosc.
- Nie pasujacy do tych plikow: matchery KModule (`shouldHaveKind`, `shouldHaveNoSuperClass`): asercje to rownosci pol na
  `KClassDecl`, bez bloku o ksztalcie matchera; `shouldHaveSubject` nie uzyty, bo oryginaly porownywaly `subject` obok `reason`
  zwyklym `shouldBe` i to zostaje.

## Kept sites

Brak.

## Deferred: foreign-dirty

Zadna z 22 sciezek nie byla brudna w glownym drzewie na starcie ani przy commicie. Cudze brudne pliki (nietkniete):
`IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `Scala3ShapeGroundTruthTest.kt`.

## Deviations

- W `ClasspathIndexTest` (`a nested ... point`) usunieto `assertNotNull(point)` bezposrednio przed `point.shouldBeInstanceOf<KotlinAuthored>()`:
  `shouldBeInstanceOf` zawodzi na null (`Expecting actual not to be null`), wiec asercja jest zawarta, nie oslabiona.
- W `DataEnumSealedExtractionTest`, `MetadataSurfaceProbeTest`, `KmpLibraryMetadataSkewTest`: `assertNotNull(x, msg)` na nie-null
  wartosci zostalo `x.shouldNotBeNull()` w `withClue` (wierne oryginalowi, bez ostrzezen).
- Plan wskazuje matchery katalogowe jako mozliwe; pasowaly tylko dwa opisane wyzej.

## Unverified

- Inspekcje IDE.
- Render komunikatow porazki nowych `withClue`/matcherow (nic nie wywolano do porazki), w tym tekst `shouldHaveSingleDiagnostic`.
- Przebieg calego modulu kettle-metadata-frontend (tylko 22 klasy planu; reszta w CI).
- Tranzytywne uzycie `~/.kettle/consumer-cache` przez zaleznosci runtime.
- Dokladne liczby miejsc w kategorii "nullable" w ksiedze typow (patrz uwaga tam).
