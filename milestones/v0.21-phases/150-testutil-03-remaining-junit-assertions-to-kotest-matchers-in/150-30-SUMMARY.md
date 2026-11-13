---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 30
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, inspectors, kettle-testkit]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 30: przyciecie withClue w kettle-testkit (czesc 2), matchery i petle

Z 28 plikow testowych zniknelo 103 ze 200 wywolan `withClue` (27 zastapil istniejacy `shouldCompile`/`shouldNotCompile`, 11 dwa nowe matchery, 65 to zwykle
usuniecia wg sekcji 8, w tym 2 klauzule petli); zostalo 97 (71 zrzutow, 19 przyczyn, 7 identyfikacji elementu petli). Dodatkowo 18 petli asertujacych
(regula 12.3) zamieniono na `forAll`/`shouldContainAll`. Przebieg ograniczony do klas planu jest identyczny przed i po (98 -> 105 przypadkow, 7 nowych w 2 klasach testow matcherow).

## What changed

- testFixtures `kettle-testkit` (okablowanie z 150-29, `build.gradle.kts` nietkniete): nowe pliki `JarEntryMatchers.kt` i `TastyAttributeMatchers.kt`
  w `kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/`; nowe klasy testow w `src/test/kotlin/dev/kettle/testkit/testing/`.
- 25 plikow testowych w `consumer/` (28 z listy planu; `JacksonModuleKotlinRealLibraryConsumerProofTest`, `KotlinxDatetimeExpectActualShapesTest`, `KoinCoreRealLibraryConsumerProofTest`
  nie zmienily sie, bo kazdy ich clue to zrzut). Zadnej metody testowej nie usunieto ani nie przemianowano.
- Poprawka kolejnosci importow (sort ktlint) w `Http4kConsumerProofTest` jako skutek dopisania importu.
- Liczba tokenow `shouldXxx` (poza `import`) identyczna w 27/28 plikow; w `KotestAssertionsCoreRealLibraryConsumerProofTest` 56 -> 50, bo 6 usunietych komunikatow
  zawieralo w tekscie slowa `shouldBe(...)`, `shouldContain(...)`, `shouldBeEmpty()`, `shouldBeBlank()`, `shouldHaveSize(3)`, `shouldBeInstanceOf` (asercje pod nimi nietkniete).

### Scripted edit disclosure

Skrypt python poza repo (`unwrap.py` w scratchpadzie): zdejmuje wskazane numerem linii wywolanie `withClue` (ksztalty: jednoliniowe `withClue(...) { stmt }`, blok
wieloliniowy z cofnieciem wciecia o 4 spacje); tryb `C` dodatkowo zamienia w odslonietej tresci dokladnie jedno `x.success.shouldBeTrue()`/`shouldBeFalse()` na
`x.shouldCompile()`/`x.shouldNotCompile()` (skrypt przerywa, gdy dopasowan nie jest dokladnie 1). Numery linii to reczna decyzja per miejsce (103). Pozostale zamiany
(matchery nowe, petle) dokladnymi zamianami tekstu z asercja liczby trafien; importy dopisane/usuniete skryptem (usuwa tylko te, ktore na HEAD byly uzywane, a po edycji nie sa).
Caly `git diff` (25 plikow + nowe pliki) przeczytany hunk po hunku.

## Withclue ledger

Liczby to wywolania `withClue(` (bez linii `import`). Przed 200, po 97. `git grep -c withClue` liczy tez importy (pliki `150-baselines/150-30.withclue.*` liczą wiersze z importem).
Plan podawal 228 = 200 wywolan + 28 importow.

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| DerivedJarAssemblyTest | 4 | 3 | 1 |
| DerivedJarSubstitutionTest | 5 | 1 | 4 |
| DerivedStdlibSelfConsistencyTest | 1 | 1 | 0 |
| ExtensionOperatorAliasProofTest | 4 | 2 | 2 |
| FidelityReachProofTest | 15 | 7 | 8 |
| Http4kConsumerProofTest | 21 | 8 | 13 |
| InnerClassConsumerProofTest | 8 | 3 | 5 |
| JacksonModuleKotlinRealLibraryConsumerProofTest | 1 | 0 | 1 |
| JsonCompletionConsumerProofTest | 13 | 9 | 4 |
| JsonReflectiveLibrariesCollisionTest | 3 | 3 | 0 |
| KoinCoreRealLibraryConsumerProofTest | 2 | 0 | 2 |
| KotestAssertionsCoreRealLibraryConsumerProofTest | 12 | 11 | 1 |
| KotestOkioSqldelightKotlinxIoCollisionTest | 4 | 4 | 0 |
| KotlinLoggingRealLibraryConsumerProofTest | 2 | 1 | 1 |
| KotlinxDatetimeConsumerProofTest | 27 | 4 | 23 |
| KotlinxDatetimeExpectActualShapesTest | 1 | 0 | 1 |
| KotlinxHtmlRealLibraryConsumerProofTest | 7 | 5 | 2 |
| KotlinxIoCoreRealLibraryConsumerProofTest | 7 | 6 | 1 |
| KotlinxSerializationJsonRealLibraryConsumerProofTest | 1 | 1 | 0 |
| KtorClientCoreRealLibraryConsumerProofTest | 1 | 0 | 1 |
| KtorServerCoreRealLibraryConsumerProofTest | 2 | 1 | 1 |
| MirrorFormalValidationTest | 6 | 3 | 3 |
| MockkRealLibraryConsumerProofTest | 6 | 5 | 1 |
| MonomorphicActualTypeAliasConsumerProofTest | 4 | 4 | 0 |
| MoshiKotlinRealLibraryConsumerProofTest | 2 | 1 | 1 |
| MultiFileClassGroundTruthTest | 12 | 9 | 3 |
| MultiFileFacadeFixtureTest | 23 | 6 | 17 |
| MultiReleaseJarAssemblerProofTest | 6 | 5 | 1 |

Razem: przed 200, usuniete 103, zachowane 97 = 71 dump + 19 reason + 7 loop (TSV `150-30-withclue-kept.tsv`, 97 wierszy = liczba wywolan po).

Przyjeta linia: zrzuty (`$content`, `${result.output}` przy asercji boolowskiej, `outcome`, wersja Scali przy `value shouldBe ...`) zostaja jako dump (jak w 150-29);
kompilacje z zrzutem `${result.output}` przejmuje `shouldCompile`/`shouldNotCompile`, wiec ich clue odpada. Przy `shouldNotContain`/`shouldContain` na tekscie Kotest drukuje caly tekst,
wiec zrzut odpada.

## New matchers

Pakiet `dev.kettle.testkit.testing`, `kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/`.

| matcher | sygnatura | miejsca zastapione | plik |
|---|---|---|---|
| wpis klasy w jarze | `fun Path.shouldContainClassEntry(internalName: String): Path` (+ `containClassEntry(internalName)`) | 6 (FidelityReachProofTest 5, InnerClassConsumerProofTest 1; wczesniej `plainJarHasClass(...).shouldBeTrue()` pod clue "Java-interop fallback ...") | `JarEntryMatchers.kt` |
| atrybut TASTY | `fun ByteArray.shouldCarryTastyAttribute(entryName: String): ByteArray` (+ `carryTastyAttribute`) | 3 (DerivedJarAssemblyTest 1, MultiReleaseJarAssemblerProofTest 2) | `TastyAttributeMatchers.kt` |
| UUID TASTY | `fun ByteArray.shouldCarryTastyUuid(uuid: List<Byte>, entryName: String): ByteArray` (+ `carryTastyUuid`) | 3 (DerivedJarAssemblyTest 1, MultiReleaseJarAssemblerProofTest 2; prywatna `uuidIn` i reczne okno po `subList` usuniete) | `TastyAttributeMatchers.kt` |

Istniejacy `shouldCompile()`/`shouldNotCompile()` (150-29) uzyty w 27 miejscach. Komunikaty bledu nazywaja jar/klase/wpis i rozmiar.
Klasy testow komunikatow (FQCN dla `--allow-added-class`): `dev.kettle.testkit.testing.JarEntryMatchersTest` (2), `dev.kettle.testkit.testing.TastyAttributeMatchersTest` (5).

### Not extractable

- `(diag.location.fileName != NES("<unknown>") || diag.subject == "<module>").shouldBeTrue()` pod "unlocated front-end diagnostic: $diag": 2 miejsca (FidelityReach, InnerClass), poza progiem trzech.
- Sekwencje `withClue("$failureContext\n\n$content") { merged.x shouldBe ... }` (5 miejsc w MultiFileFacadeFixtureTest): rozne pola, wspolny jest tylko zrzut stanu testu; zostaja jako dump.
- `x outcome: $outcome` (4 miejsca): `Result?` jest stanem testu, matcher nie ma co sprawdzac wiecej niz `shouldBe`.
- `src shouldContain "X"` ("anti-vacuity", ok. 8 miejsc): zwykly `shouldContain`, Kotest drukuje tekst; clue usuniete bez matchera.

## Loops (regula 12.3)

Skonwertowane (plik:linia na HEAD, stary ksztalt, nowy):
1. DerivedJarAssemblyTest:51 `for (untouched in [3 nazwy]) { shouldNotBeNull; shouldNotContain "TASTY" }` -> `[...].forAll { untouched -> ... }`.
2. ExtensionOperatorAliasProofTest:145 `for (name in excludedByName) { ...shouldNotBeNull() }` -> `excludedByName.forAll { name -> ... }`.
3. KotestAssertionsCoreRealLibraryConsumerProofTest:107 `for ((packagePath, facade, member) in calledMembers) {3x shouldBeEmpty}` -> `calledMembers.forAll { (packagePath, facade, member) -> ... }`.
4. KotestAssertionsCoreRealLibraryConsumerProofTest:117 `for (name in [2 nazwy]) { withClue(...) { shouldExist } }` -> `[...].forAll { name -> ... }` (clue zostaje jako dump `$mapperUnsupportedText`).
5. KotlinxHtmlRealLibraryConsumerProofTest:145 `noSkip.forEach` -> `noSkip.forAll`.
6. KotlinxHtmlRealLibraryConsumerProofTest:148 `noUnsupported.forEach` -> `noUnsupported.forAll`.
7. KotlinxHtmlRealLibraryConsumerProofTest:202 `["body","div","p"].forEach` z clue `'$tag'` -> `forAll`, clue usuniete (inspektor wypisuje element).
8. KotlinxIoCoreRealLibraryConsumerProofTest:99 `forbiddenDeclarations.forEach` -> `forAll`.
9. KotlinxIoCoreRealLibraryConsumerProofTest:105 `forbiddenSkipOwners.forEach` -> `forAll`.
10. KotlinxIoCoreRealLibraryConsumerProofTest:112 `forbiddenOwners.forEach` -> `forAll`.
11. KotlinxSerializationJsonRealLibraryConsumerProofTest:129 `forbiddenDeclarations.forEach` -> `forAll`.
12. KtorClientCoreRealLibraryConsumerProofTest:89 `for (key in [4 klucze]) { tastyKeys shouldContain key }` -> `tastyKeys shouldContainAll listOf(...)`.
13. KtorClientCoreRealLibraryConsumerProofTest:138 `forbidden.forEach` -> `forAll`.
14. KotlinLoggingRealLibraryConsumerProofTest:100 `forbidden.forEach` -> `forAll`.
15. MonomorphicActualTypeAliasConsumerProofTest:76 `forbidden.forEach` -> `forAll`.
16. MultiFileFacadeFixtureTest:162 `for ([name, facadeName] in partFacadeNames) { withClue("$name's ...") { shouldBe } }` -> `partFacadeNames.forAll { (_, facadeName) -> ... }`, clue usuniete.
17. MultiFileFacadeFixtureTest:248 i :253 `merged.topLevelFunctions/topLevelProperties.forEach` -> `forAll` (clue z `$failureContext` zostaje jako dump/loop); liczone jako 2 petle (lacznie 18 zmian).

`loop-kept` (zostaja, z powodem):
- ExtensionOperatorAliasProofTest:118 `for (name in neverPatched)`: petla czyta bajty i liczy skroty, `println` per element jest efektem ubocznym, asercja produktem ubocznym.
- MirrorFormalValidationTest:192 i :219 `forEach` po plikach: zbieraja stan (`handRolled`, `surfaceFiles`), asercje sa poza petla.
- FidelityReachProofTest:88-107 (petla w helperze po `$label`) i inne `forAll` juz istniejace: bez zmian.
- Petle budujace tekst (`appendLine`, `println`) w pozostalych plikach: nie asertuja, poza zakresem reguly.

## Examples

10 usunietych (tekst, powod):
1. `"expected Point.class to carry a TASTY attribute"` (DerivedJarAssemblyTest) - zastapiony `shouldCarryTastyAttribute(entryName)`.
2. `"Java-interop fallback: plain jar must still carry IntRepo.class"` (FidelityReachProofTest, 4 miejsca + InnerClass) - `shouldContainClassEntry` nazywa jar i klase.
3. `"expected -Werror compile to succeed\n\n${result.output}"` (11 miejsc) - zrzut przejal `shouldCompile()`.
4. `"expected zero package-merge collisions; compiler output:\n\n${result.output}"` (JsonReflective, KotestOkio) - `shouldNotContain` drukuje caly tekst.
5. `"the concatenation of each library's own already-passing call, run together on one shared classpath"` (2 miejsca) - opis oczekiwanej wartosci, jak w 150-29.
6. `"shouldHaveSize(3) returns the real receiver List[1,2,3]"` i trzy podobne (KotestAssertionsCore) - parafraza `value shouldBe "1,2,3"`.
7. `"anti-vacuity: must reference WsMessage.Companion"` (JsonCompletion, 6 miejsc) - nad `src shouldContain "..."`, ktory juz to mowi.
8. `"expected LocalDateKt to carry no xs, observed=${localDateKt.xs}"` (MultiFileClassGroundTruth, 4 miejsca) - `shouldBeNull`/`shouldBeInstanceOf` drukuja wartosc.
9. `"every part's own classfile name must start with kettle/multifile/Merged__; observed=..."` (MultiFileFacadeFixtureTest) - `forAll` wypisuje niespelniajace elementy.
10. `"$name's facadeClassName (xs) must name the facade"` (MultiFileFacadeFixtureTest, petla zamieniona na `forAll`) - inspektor nazywa element.

10 zachowanych (tekst, plik, kategoria):
1. `"a root-level Point.class means the .tasty was written at the wrong package path"` (DerivedJarAssemblyTest) - reason.
2. `"expected the derived jar to LOSE when the ORIGINAL jar precedes it ... delivery must be substitution, never prepending ..."` (DerivedJarSubstitutionTest) - reason.
3. `"$label expected $expected on Scala ${ScalaOracle.scalaVersion}"` (FidelityReachProofTest) - loop.
4. `"unlocated front-end diagnostic: $diag"` (FidelityReachProofTest, InnerClassConsumerProofTest) - dump.
5. `"control probe outcome: $outcome"` (JsonCompletionConsumerProofTest, 4 miejsca) - dump.
6. `"expected at least one k=4 MultiFileClassFacade in the real jar\n\n$content"` (KotlinxDatetimeConsumerProofTest) - dump.
7. `"RoutingHandler.Self references a sibling type parameter and must stay refused"` (Http4kConsumerProofTest) - reason.
8. `"the sealed-hierarchy refusals the owner check relies on as its positive control"` (KotlinxIoCoreRealLibraryConsumerProofTest) - reason.
9. `"expected jar entry '$hostEntry' to exist in ${d.jar}"` (KotlinxHtmlRealLibraryConsumerProofTest) - loop (`shouldNotBeNull` nie pokazuje wpisu).
10. `"$failureContext\n\n$content"` (MultiFileFacadeFixtureTest, 5 miejsc) - dump.

## Evidence

- Obie worktree wyciete z `master` HEAD `4f3642a85c996138765d60d226103a8ec9976dea`. Master przesunal sie w trakcie (02a1fa62 regula 12.3, bcd1edb2 plan 150-28): zadna sciezka planu
  (ani `kettle-testkit`) nie zmieniona.
- Przebieg ograniczony do klas planu (`scope-tests.py`, `--rerun-tasks --no-daemon`), snapshot `test-counts.py`:

| modul | przed (tests/fail/err/skip) | po | compare | dozwolone dodania |
|---|---|---|---|---|
| kettle-testkit (28 plikow planu + 2 nowe klasy) | 98/0/0/0 | 105/0/0/0 | exit 0 | 7 (`JarEntryMatchersTest` 2, `TastyAttributeMatchersTest` 5) |

- Kompilacja `compileTestFixturesKotlin` + `compileTestKotlin` (`--rerun`): `e:` 0 przed i po; znormalizowany multizbior `w:` identyczny (5 linii "Unused return value of 'fold'" w plikach poza planem).
- `build.gradle.kts` nie edytowany.

## Residual grep

Plan nie dotyka wywolan JUnit: w plikach zostaly wylacznie adnotacje.

## Type ledger

Brak zmian asercji `shouldBe`/`shouldNotBe`: tylko usuniete wrappery, 27 zamian flagi `success` na matcher kompilacji, 6+3 zamian na nowe matchery. Zero nowych `assertEquals`/`assertNotEquals`. No mismatched-type site found.

## Non-infix matchers

Nowe matchery o dwoch argumentach (`shouldCarryTastyUuid`) i jednoargumentowe (`shouldContainClassEntry`, `shouldCarryTastyAttribute`) w formie z kropka: przyjmuja nazwe wpisu jako argument pomocniczy, jak `shouldBeFreeOfKettleMarkers(entryName)` z 150-29.

## Matchers used from the catalogue

`shouldCompile` (24+), `shouldNotCompile` (1+) z `ScalaCompileMatchers.kt`: lacznie 27 miejsc.

## Deferred: foreign-dirty

Brak: w momencie commitu zadna sciezka planu nie jest brudna w glownym drzewie.

## Deviations

1. Plan podawal 228 `withClue` (liczone `git grep -c`, z 28 importami); na HEAD wywolan jest 200.
2. Dodano dwa pliki matcherow i dwie klasy testow (wymagane przez mining), w tym wymiana recznej petli `subList` w `DerivedJarAssemblyTest` i usuniecie prywatnej `uuidIn` w `MultiReleaseJarAssemblerProofTest`.
3. Klauzule z powodem i zrzutem naraz (np. `DerivedJarSubstitutionTest:122`, `FidelityReachProofTest:351`, `Http4kConsumerProofTest:351`) zostaly nietkniete zamiast zamiany na matcher, zeby nie przepisywac tekstu.
4. `MoshiKotlinRealLibraryConsumerProofTest:93` (`tastyKeys.shouldExist { ... }`) zachowany jako dump, bo nie sprawdzono, czy komunikat `shouldExist` wypisuje cala kolekcje.
5. Wersja Scali ("on Scala ${...}") zachowana przy `value shouldBe ...` (dump, jak w 150-29), usunieta tam, gdzie przejal ja matcher kompilacji lub `shouldNotContain` drukujacy tekst.

## Unverified

- Nie uruchomiono renderu nieudanej asercji dla zachowanych komunikatow `withClue` (tylko 2 nowe klasy testow matcherow sprawdzaja tekst bledu).
- Brak inspekcji IDE, brak pelnych przebiegow modulu (CI po pushu orkiestratora); zakres to klasy planu z `scope-tests.py`.
- Wspolny `~/.kettle/consumer-cache`: przebiegi przed i po szly rownolegle; izolacji cache nie zmierzono (wynik identyczny).

## Self-Check: PASSED
