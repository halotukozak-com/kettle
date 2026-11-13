---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 35
subsystem: testing
tags: [kotest, inspectors, collection-matchers, loops]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 35: petle asertujace na matchery kolekcji i inspektory (7 modulow)

Z 52 plikow planu zmieniono 43 pliki testowe; 7 nie zmieniono, bo wszystkie ich petle sa loop-kept (InterfaceDelegationProbeTest, MetadataReaderTest, TastyDumpFixture, ArrowGlueFixtureHygieneTest, CoreFixtureHygieneTest, MrjarFixtureHygieneTest, SignedFixtureHygieneTest), a 2 przekazano do 150-36. Z 92 rozpatrzonych kandydatow (66 `for` + 34 `forEach` = 100, minus 8 w plikach 150-36) skonwertowano 68 petli, 24 zostaly jako loop-kept. Liczba wywolan `withClue(` w plikach planu spadla z 265 do 243. Przebieg klas planu jest identyczny przed i po w 7 modulach.

## What changed

- Petle asertujace zamienione na `shouldContainAll` / `shouldNotContainAnyOf` (cala kolekcja oczekiwanych wartosci) albo `forAll` (ta sama asercja na kazdym elemencie). `withClue`, ktore tylko nazywaly element petli, znikly razem z petla (sekcja 8); klauzule z powodem lub zrzutem zostaly, a tam, gdzie nazwa elementu byla czescia tekstu, tekst zawezono do powodu.
- Tylko petle, ich zbedne `withClue`, importy (dopisane/usuniete recznie wedlug uzycia, kolejnosc ktlint) oraz trzy drobne zamiany `!!`/`require` na `shouldNotBeNull()`/`shouldBeInstanceOf<T>()` wewnatrz zamienianych petli (IrModuleExtractorTest:627, CrossFileToplevelMergeTest:479, NestedClassMappingTest:230, NestedObjectSealedChildTest:107). Zadna metoda testowa nie zostala usunieta, przemianowana ani przestawiona.
- Brak zmian w testFixtures i `build.gradle.kts`.
- Zmiana zakresu (koordynator): `Scala3TreePicklerTest.kt` (for 2, forEach 5) i `AbstractFlagGroundTruthTest.kt` (forEach 1), oba kettle-tasty-emitter, nie sa w tym commicie; ich edycje cofnieto do HEAD. Ich petle (razem 8) zostaja do osobnego przejscia po 150-36. W planie wymienionych jest 52 pliki.

### Metoda

Kazda petla przeczytana recznie z kontekstem; edycje wykonane skryptami pythona poza repo (`rep.py`: dokladna zamiana tekstu z asercja, ze wzorzec wystepuje dokladnie raz; `imp.py`: dopisanie importu i usuniecie nieuzywanych), tresc kazdej zamiany wpisana recznie. Caly `git diff` (43 pliki) przeczytany hunk po hunku. Jawnie sprawdzona niepustosc: tam, gdzie stary test polegal na niej, jest ona pinowana przez wczesniejsza asercje w tej samej metodzie (`shouldHaveSize`, `shouldNotBeEmpty`, `shouldBe listOf(...)`, `single()`), wiec nie dodano `shouldNotBeEmpty()`; zapisane w kolumnie nowego matchera.

## Evidence

- Worktree before/after wyciete z `master` HEAD `109011dd33b1e81f3e96e97f122ad1f4c93ec68a`; master przesunal sie (13a79083, 8e9bb68c), zadna sciezka planu nie zmienila sie na master (`git diff --name-only 109011dd HEAD` na 52 sciezkach: puste).
- Przebieg klas planu (scope-tests.py, `--rerun-tasks`), `test-counts.py compare` bez `--allow-added-class`, wszystkie exit 0, BUILD SUCCESSFUL w 14 przebiegach:

| modul | before = after (tests/failures/errors/skipped) | compare |
|---|---|---|
| kettle-compiler-plugin | 95/0/0/0 | 0 |
| kettle-consumer | 5/0/0/0 | 0 |
| kettle-mapper | 248/0/0/0 | 0 |
| kettle-metadata-frontend | 20/0/0/0 | 0 |
| kettle-model | 11/0/0/0 | 0 |
| kettle-tasty-emitter | 179/0/0/0 | 0 |
| kettle-testkit | 79/0/0/0 | 0 |

- Kompilacja (z logow przebiegow before i after): `e:` 0 po; wielozbior linii `w:` (po normalizacji sciezki i linii/kolumny) 74 przed, 74 po, zero nowych linii.
- Return-value-checker: zadne `w:` nie dotyczy `forAll`/`shouldContainAll`/`shouldNotContainAnyOf`; ignorowany wynik inspektora nie ostrzega przy `-Xreturn-value-checker=full`, wiec bez wiazania wyniku i bez aliasu `shouldForAll`.

## Residual loops

Miernik `loops.py` na liscie 52 plikow po edycji: `TOTAL 19 files 24 for 8 forEach` = 32 petle: 8 w plikach przekazanych do 150-36 (Scala3TreePicklerTest 2 `for` + 5 `forEach`, AbstractFlagGroundTruthTest 1 `forEach`) i 24 loop-kept (22 `for` + 2 `forEach`), czyli dokladnie wiersze `150-35-loops-kept.tsv`.

## Converted loops (68)

Numery linii z HEAD 109011dd.

| plik:linia | stary ksztalt | nowy matcher |
|---|---|---|
| ArrowModuleCompileSmokeTest:53 | for po kettleWarnings, 2x shouldContain + withClue(shouldExist) | forAll; klauzula zawezona do powodu (bez "warning was: $warning") |
| ArrowModuleCompileSmokeTest:151 | for label in keys { knownLabels shouldContain label } | knownLabels shouldContainAll baseline.perConstructCounts.keys |
| ConstructorDefaultAcceptanceTest:56 | ctors.forEach (wewnatrz petli loop-kept 46), 2 klauzule | ctors.forAll; klauzule bez zmian (powod i zrzut sygnatury) |
| DataClassAcceptanceTest:68 | forEach { declared shouldContain it } | declared shouldContainAll listOf(...) |
| DataClassAcceptanceTest:74 | forEach { moduleDeclared shouldContain it } | moduleDeclared shouldContainAll listOf(...) |
| DataClassIrOriginTest:156 | for name in 3 nazwy, withClue(name + origin + dump deklaracji) | withClue(dump deklaracji) { listOf(...).forAll { point.member(it).origin shouldBe ... } } |
| DataClassIrOriginTest:250 | for entry, 2x withClue(nazwa wpisu) | entries.forAll { 2 asercje bez klauzul } (niepustosc pinuje wczesniejsze shouldBe [RED, GREEN]) |
| DataClassIrOriginTest:272 | for entry, withClue(nazwa wpisu) | entries.forAll { hasCorrespondingClass.shouldBeTrue() } (niepustosc pinuje wczesniejsze shouldBe) |
| ExpectActualDefaultExtractionTest:225 | forEach [name, pair] { withClue(name) { first shouldBe second } } | shapes.forAll { (_, pair) -> pair.first shouldBe pair.second } |
| ExpectActualDefaultExtractionTest:313 | forEach [declName, reason], 2 withClue | cases.forAll; pierwsza klauzula bez declName (zostaje zrzut linii), druga bez zmian |
| FacadeJvmGroundTruthTest:257 | forEach { facadeStatics shouldContain it } | facadeStatics shouldContainAll MULTIFILE_FACADE_STATIC_MEMBERS |
| InnerClassIrProbeTest:388 | for needle { result.messages shouldNotContain needle } | listOf(...).forAll { result.messages shouldNotContain it } (messages to String, brak shouldNotContainAnyOf) |
| IntersectionBoundDispatchAcceptanceTest:79 | for n { kettleWarnings.shouldHaveNoEntryContaining(n) } | namesOfInterest.forAll { ... } |
| IntersectionBoundDispatchAcceptanceTest:83 | for n { skipped.shouldHaveNoEntryContaining(n) } | namesOfInterest.forAll { ... } |
| IrModuleExtractorTest:347 | for synthesized (6 nazw) shouldNotContain | functionNames shouldNotContainAnyOf listOf(...) |
| IrModuleExtractorTest:367 | for synthesized (4 nazwy) shouldNotContain | functionNames shouldNotContainAnyOf listOf(...) |
| IrModuleExtractorTest:431 | for synthetic (3 nazwy) shouldNotContain | functionNames shouldNotContainAnyOf listOf(...) |
| IrModuleExtractorTest:627 | for fn in extensions { name = receiver!!.name; withClue(name, fn) { shouldMatch } } | forAll { fn.extensionReceiver.shouldNotBeNull().name.toString() shouldMatch legalIdentifier }; "!!" zastapione, klauzula usunieta |
| NestedSubtypeAcceptanceTest:61 | [3 nazwy].forEach { 2x shouldContain } | listOf(...).forAll { 2 asercje } |
| ConsumerMainTest:83 | for skip in result.skipped { output shouldContain skip } | output shouldContainAll result.skipped |
| UnsupportedFeatureTest:42 | for construct in entries, 2x withClue(construct.name) | entries.forAll { 2 asercje bez klauzul } |
| CompanionFactoryRelocationTest:96 | for ((val a, val b, val c) in applies) 3 asercje | applies.forAll { (val a, val b, val c) -> 3 asercje } (niepustosc: single() wyzej) |
| CrossFileToplevelMergeTest:296 | for receiver in 2 typy, 3 asercje | listOf(...).forAll { receiver -> ... } (arrange: tylko filter na juz zebranej liscie) |
| CrossFileToplevelMergeTest:304 | htmlOverloads.forEach { shouldBe } | htmlOverloads.forAll { shouldBe } |
| CrossFileToplevelMergeTest:479 | for base { single + objectDef!!; withClue(base) { shouldBe } } | listOf(...).forAll { ... objectDef.shouldNotBeNull() ... shouldBe }; klauzula usunieta |
| CrossFileToplevelMergeTest:517 | for base { withClue(base) { shouldBe } } | listOf(...).forAll { shouldBe }; klauzula usunieta |
| DefaultArgumentMappingTest:202 | filter{}.forEach z shouldBe | forAll (to samo cialo) |
| DefaultArgumentMappingTest:263 | for ((val params, val idx) in overloads) withClue("...bridge on r: names") { shouldBe ["r"] } | overloads.forAll { (val params, val idx) -> shouldBe ["r"] }; klauzula usunieta (powod w nazwie testu, element wypisze inspektor) |
| DefaultArgumentMappingTest:335 | mapNotNull{}.forEach withClue("...mask: $mask") { bitCount shouldBe 1 } | forAll { bitCount shouldBe 1 }; klauzula usunieta |
| EnumMappingTest:63 | annotations.forEach { it.type shouldBe CHILD } | annotations.forAll { ... } (niepustosc: shouldHaveSize 3 wyzej) |
| JvmStaticObjectMemberMappingTest:135 | methods.forEach { shouldBeTrue } | methods.forAll { ... } (niepustosc: size >= 2 wyzej) |
| KotlinToScala3MapperTest:405 | facadeUnits.forEach { shouldBeTrue } | facadeUnits.forAll { ... } (niepustosc: shouldNotBeEmpty wyzej) |
| KotlinToScala3MapperTest:406 | nonFacadeUnits.forEach { shouldBeFalse } | nonFacadeUnits.forAll { ... } (stara petla tez przechodzila na pustej) |
| NestedClassMappingTest:230 | forEach { require(argument is TypeArg); asercja } | forAll { argument.shouldBeInstanceOf<TypeArg>().type.isNested.shouldBeTrue() }; require zastapione asercja |
| NestedObjectSealedChildTest:107 | forEach { require(argument is TermOwnerArg) {..}; 2 asercje } | forAll { shouldBeInstanceOf<TermOwnerArg>() + 2 asercje }; require zastapione asercja |
| Scala3TypeMappingTest:81 | Map.forEach { (k, v) -> ...; withClue("mapping for $k") } | expected.forAll { (k, v) -> ... }; klauzula usunieta |
| Scala3TypeMappingTest:513 | for [name, expectation] in cases, withClue("kotlin.$name should erase to $expected") | cases.forAll { [name, expectation] -> ... }; klauzula usunieta |
| ValueClassMappingTest:723 | forEach { classDef.methods shouldHaveNoMethodNamed NES(it) } | forAll (to samo cialo) |
| ClassifierRefNormalizationTest:82 | forEach, 2x withClue(nazwa podklasy) | tree.sealedSubclasses.forAll { 2 asercje bez klauzul } |
| MetadataDataObjectExtractionTest:71 | for decl in 4, 2x withClue(nazwa) | listOf(...).forAll { 2 asercje bez klauzul } |
| MetadataModuleExtractionTest:83 | for function { jvmOwnerInternalName shouldBe } | topLevelFunctions.forAll { ... } (niepustosc: sorted() shouldBe listOf wyzej) |
| MetadataModuleExtractionTest:86 | for property { jvmOwnerInternalName shouldBe } | topLevelProperties.forAll { ... } (jw.) |
| MetadataModuleExtractionTest:102 | for name in 3 pliki { single; 3 asercje } | listOf(...).forAll { ... } |
| CaseClassShapeAcceptanceTest:173 | [8 nazw].forEach { declared shouldContain it } | declared shouldContainAll listOf(...) |
| EnumShapeAcceptanceTest:195 | [6 nazw].forEach { declared shouldContain it } | declared shouldContainAll listOf(...) |
| RuntimeBackingSpecTest:1207 | for forwarder in 2 elementy, 2 asercje | listOf(...).forAll { 2 asercje } |
| RuntimeBackingSpecTest:2152 | for forwarder, withClue("forwarder was: $forwarder") + matcher | forwarders.forAll { shouldBe + shouldHaveNoVarargElement }; klauzula usunieta |
| RuntimeBackingSpecTest:2205 | for forwarder, withClue(powod + forwarder) + matcher | forAll; klauzula zawezona do powodu |
| RuntimeBackingSpecTest:2245 | for forwarder, 2x withClue(powod + forwarder) | forAll; obie klauzule zawezone do powodu |
| RuntimeBackingSpecTest:2287 | for forwarder, withClue(powod + forwarder) | forAll; klauzula zawezona do powodu |
| RuntimeBackingSpecTest:2313 | for alias, withClue(powod + alias) | operatorAliases.forAll; klauzula zawezona do powodu |
| DataEnumSealedFixtureHygieneTest:89 | for it in expected { names shouldContain it } | names shouldContainAll expected |
| ExtContextFixtureHygieneTest:76 | for it in expected { names shouldContain it } | names shouldContainAll expected |
| NativeScalaRuntimeShapeTest:131 | for [name, descriptor] in 12 par { facts.shouldHaveMethod } | listOf(...).forAll { [name, descriptor] -> ... } |
| NativeScalaRuntimeShapeTest:173 | [3 nazwy].forEach { facts.shouldHaveField } | listOf(...).forAll { ... } |
| NestedClassifierFixtureHygieneTest:80 | expected.forEach { names shouldContain it } | names shouldContainAll expected |
| ReachFixtureHygieneTest:65 | for name in 5 nazw { names shouldContain name } | names shouldContainAll listOf(...) |
| SkewFixtureHygieneTest:106 | for entry in entries { withClue("label jar, category") { names shouldContain entry } } | withClue(etykieta jara i kategoria) { names shouldContainAll entries } |
| ActualTypeAliasConsumerProofTest:69 | for term, withClue("term") 2 shouldBeEmpty | forbidden.forAll { 2 shouldBeEmpty }; klauzula usunieta |
| ArrowConsumerProofTest:467 | for member in 3 { withClue(powod) { shouldExist { name == member } } } | withClue(powod) { refs.map { it.name } shouldContainAll listOf(...) } |
| ArrowFxCoroutinesRealLibraryConsumerProofTest:99 | for entry in 2 { entries shouldContain entry } | entries shouldContainAll listOf(...) |
| AtomicfuRealLibraryConsumerProofTest:78 | for key in 3 { tastyKeys shouldContain key } | tastyKeys shouldContainAll listOf(...) |
| AtomicfuRealLibraryConsumerProofTest:105 | for term, 2x withClue("... named $term") | forbidden.forAll { 2 shouldBeEmpty }; klauzule usuniete |
| CompanionFixtureTest:101 | for getter in 2, withClue(... NOT declare $getter) filter.shouldBeEmpty | methods.map { it.name } shouldNotContainAnyOf listOf("getREADY", "getDONE") |
| CoreSurfaceProofTest:73 | for name in 7 { patchedNames shouldContain name } | patchedNames shouldContainAll listOf(...) |
| DataObjectFixtureTest:98 | [3 nazwy].forEach { methodNames shouldContain m } | methodNames shouldContainAll listOf(...) |
| ExposedCoreRealLibraryConsumerProofTest:97 | forbiddenDeclarations.forEach { 2 shouldBeEmpty } | forAll (to samo cialo) |
| KotlinxCollectionsImmutableRealLibraryConsumerProofTest:115 | forbidden.forEach { 3 shouldBeEmpty } | forAll (to samo cialo) |

## Loop-kept (24)

Kategorie: arrange (cialo czyta/kompiluje/mapuje na elemencie, asercja jest produktem ubocznym), branch, state. Te same wiersze w `150-35-loops-kept.tsv`.

| plik:linia | kategoria | powod |
|---|---|---|
| ConstructorDefaultAcceptanceTest:46 | arrange | petla po klasach: dla kazdej odczyt TASTY przez inspektora (topLevelClass, declarations) i dopiero potem asercje; klauzule niosa fqn elementu i dump sygnatury |
| InterfaceDelegationProbeTest:251 | arrange | petla czyta bajty kazdego pliku .tasty z dysku (Files.readAllBytes), asercja jest produktem ubocznym; klauzula nazywa plik |
| CrossFileToplevelMergeTest:376 | arrange | kazda iteracja buduje nowy KModule i uruchamia mapper (mapped()), potem asercje na wyniku tej iteracji |
| ValueClassMappingTest:241 | arrange | kazda iteracja buduje KClassDecl i uruchamia mapowanie (mapModuleWithClass) na elemencie |
| MetadataDataObjectExtractionTest:38 | arrange | petla czyta wpis klasy z jara i parsuje metadane (MetadataReader.read), z galezia error() gdy brak KotlinClassMetadata.Class |
| MetadataReaderTest:29 | arrange | petla czyta i parsuje kazdy wpis klasy z jara (coreEntry + MetadataReader.read), asercja typu metadanych jest produktem ubocznym |
| TastyDumpFixture:149 | state | kompiluje etapy po kolei, akumuluje stageOutDirs do nastepnego etapu i konczy return fail(...) przy bledzie; to kod fixture, nie asercja |
| ArrowGlueFixtureHygieneTest:42 | arrange | petla czyta bajty kazdej klasy z jara i przekazuje nazwe wpisu do shouldBeFreeOfKettleMarkers(entryName) |
| CoreFixtureHygieneTest:48 | arrange | jak ArrowGlueFixtureHygieneTest: odczyt bajtow wpisu z jara per element |
| DataEnumSealedFixtureHygieneTest:59 | arrange | odczyt bajtow wpisu z jara per element, z galezia error() gdy wpisu brak |
| ExtContextFixtureHygieneTest:49 | arrange | odczyt bajtow wpisu z jara per element |
| MrjarFixtureHygieneTest:39 | arrange | odczyt bajtow wpisu z jara per element |
| NestedClassifierFixtureHygieneTest:51 | arrange | odczyt bajtow wpisu z jara per element |
| ReachFixtureHygieneTest:43 | arrange | odczyt bajtow wpisu z jara per element |
| SignedFixtureHygieneTest:57 | arrange | petla po dwoch jarach: dla kazdego otwarcie ZipFile i petla po wpisach |
| SignedFixtureHygieneTest:59 | arrange | odczyt bajtow wpisu z jara per element (getInputStream), nazwa wpisu i jara idzie do matchera |
| SkewFixtureHygieneTest:91 | arrange | petla po jarach: otwarcie ZipFile per element; klauzula niesie etykiete jara |
| SkewFixtureHygieneTest:103 | arrange | petla po jarach: otwarcie ZipFile per element |
| SkewFixtureHygieneTest:105 | arrange | zagniezdzona w petli 103: klauzula niesie etykiete jara z petli zewnetrznej i kategorie; inspektor pokazalby tylko kategorie (wewnetrzna petla po wpisach zamieniona na shouldContainAll) |
| SkewFixtureHygieneTest:116 | arrange | per jar odczyt klasy (classBytes) i parsowanie ASM, z galezia error() gdy brak metody |
| SkewFixtureHygieneTest:133 | arrange | petla po jarach: otwarcie ZipFile per element |
| SkewFixtureHygieneTest:135 | arrange | odczyt bajtow wpisu z jara per element; matcher dostaje etykiete jara i wpis |
| SkewFixtureHygieneTest:145 | arrange | petla po jarach: otwarcie ZipFile per element; klauzule niosa etykiete jara |
| CompanionFixtureTest:91 | branch | singleOrNull + throw AssertionError z zrzutem pol (fields=...) gdy pola brak, dopiero potem asercje na polu |

## Liczby

- Kandydaci na HEAD: 66 `for` + 34 `forEach` = 100 w 52 plikach; 8 w plikach przekazanych do 150-36; 92 rozpatrzone: 68 skonwertowanych, 24 loop-kept, 0 uznanych za nie-asertujace.
- `withClue(` w plikach planu: 265 przed, 243 po (usuniete razem z petlami lub zawezone do powodu; zachowane klauzule maja kategorie reason lub dump).

## Type ledger

Operandy `shouldContainAll`/`shouldNotContainAnyOf` maja ten sam typ elementu co oczekiwana kolekcja: `Collection<String>` vs `List<String>` (wszystkie miejsca), `Set<String>` kluczy mapy vs `Set<String>`, `List<String>` z `eitherRefs.map { it.name }` (ArrowConsumerProofTest:467, zeby nie porownywac obiektow referencji z napisami). Kompilacja potwierdza typy (Kotest `shouldContainAll` jest typowany `T`). Zaden niezgodny typ nie wystapil.

## Deferred: foreign-dirty

Sciezki planu byly czyste w drzewie glownym przed commitem. Jedyny niesledzony plik w statusie to `150-35-loops-kept.tsv` (plik tego planu).

## Deviations

- Zakres zmniejszony o `Scala3TreePicklerTest.kt` i `AbstractFlagGroundTruthTest.kt` na polecenie koordynatora (150-36 idzie przed 150-35).
- Brak innych odchylen; nie dodano matcherow domenowych.

## Unverified

- Nie wyrenderowano komunikatu porazki inspektora ani `shouldContainAll` (testy przechodza, czyli nie padaja).
- Zestawy `testKtNN` i pelne przebiegi modulow zrobi CI/150-22; przebiegi byly ograniczone do klas planu.
- Inspekcje IDE niesprawdzane.
