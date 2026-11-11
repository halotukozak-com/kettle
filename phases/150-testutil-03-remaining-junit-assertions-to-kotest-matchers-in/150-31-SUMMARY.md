---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 31
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, inspectors, kettle-testkit]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 31: przyciecie withClue w kettle-testkit (czesc 3), matchery i petle

Z 15 plikow testowych (14 zmienionych, `SignedJarAssemblerProofTest` bez zmian) zniknelo 135 z 208 wywolan `withClue`
(33 przejely `shouldCompile`/`shouldNotCompile`, 22 przejely matchery, 7 klauzul stalo sie zbednych po zamianie petli, 73 to zwykle usuniecia wg sekcji 8);
zostalo 73 (42 zrzuty, 28 przyczyny, 3 identyfikacja elementu petli). Dodatkowo 11 petli asertujacych (regula 12.3) zamieniono na `forAll`/`shouldContainAll`/`shouldNotContainAnyOf`.
Przebieg ograniczony do klas planu jest identyczny przed i po (61 -> 77 przypadkow, 16 nowych w 3 klasach testow matcherow).

## What changed

- testFixtures `kettle-testkit` (okablowanie z 150-29, `build.gradle.kts` nietkniete): nowe pliki `MethodNodeMatchers.kt`, `CallSiteMatchers.kt`, `DirectoryMatchers.kt`
  w `kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/`; nowe klasy testow w `src/test/kotlin/dev/kettle/testkit/testing/`.
- 14 plikow testowych: `consumer/` (13) i `spike/ContextReuseCanaryTest`. `SignedJarAssemblerProofTest` nie zmieniony (jedyny clue to wersja Scali przy `value shouldBe 4`, dump jak w 150-29/30).
  Zadnej metody testowej nie usunieto ani nie przemianowano.
- Usunieta lokalna funkcja `flagsOf` (RequestBodyConsumerProofTest) i `listing` (ContextReuseCanaryTest), oraz lokalne `val` filtrujace referencje w `VarargFixtureTest`
  (`directRefsToEchoKt`, `directRefsToSeqEcho`, `mergeStringRefsToEchoKt`, `mergePairRefsToEchoKt`, `mergeStringRefsToFacade`, `mergePairRefsToFacade`, `sortedRefsToEchoKt`):
  wszystkie uzywane wylacznie przez usuniete asercje/clue, ich logike przejely matchery.
- Importy: dopisane `dev.kettle.testkit.testing.*`, `io.kotest.inspectors.forAll`, `shouldContainAll`, `shouldNotContainAnyOf`; usuniete nieuzywane; sortowanie jak w 150-29 (java/javax/kotlin na koncu).
- Liczba tokenow `shouldXxx` (poza `import`) identyczna w 15/15 plikow (wszystkie podmiany byly 1:1).

### Scripted edit disclosure

1. `150-31-unwrap.py` + `150-31-drive.py` (poza repo, w scratchpadzie): zdejmuja wskazane clue; sterownik wybiera miejsca po fragmencie tekstu clue i liczbie trafien (asercja liczby), a decyzja
   (drop `D` / zamiana na matcher kompilacji `C`) jest reczna per miejsce (106 miejsc: 73 D, 33 C). Ksztalty: jednoliniowe `withClue(...) { stmt }`, blok wieloliniowy z naglowkiem
   rozlozonym na kilka linii (cofniecie wciecia o 4 spacje); tryb `C` zamienia w odslonietej tresci dokladnie jedno `x.success.shouldBeTrue()`/`shouldBeFalse()` na
   `x.shouldCompile()`/`x.shouldNotCompile()` (skrypt przerywa, gdy dopasowan nie jest dokladnie 1). Skrypt zepsul jedno miejsce (`withClue("use(buffer) { ... } ...") { value shouldBe "done" }` - nawiasy w tekscie clue),
   poprawione recznie; kompilator wylapal.
2. Wyrazenie regularne w pythonie dla 5 miejsc `withClue("...") { plainJarHasClass(reachFixtureJar, X).shouldBeTrue() }` -> `reachFixtureJar.shouldContainClassEntry(X)` (ValueClassConsumerProofTest, liczba trafien potwierdzona = 5).
3. Importy: `150-31-imports.py` (dopisuje/usuwa/sortuje wg wystepowania nazwy prostej w tresci pliku); po nim dwa usuniecia recznie (`shouldContain` z `collections` w `RequestBodyFixtureTest` i `SqldelightRuntimeRealLibraryConsumerProofTest`).
4. Pozostale zamiany (petle, matchery) dokladnymi zamianami tekstu z asercja liczby trafien (python, jednorazowe `s.replace` z `assert s.count(a)==1`).
Caly `git diff` (14 plikow + 6 nowych) przeczytany hunk po hunku.

## Withclue ledger

Liczby to wywolania `withClue(` (bez linii `import`). Przed 208, po 73. `git grep -c withClue` liczy tez importy (plik `150-baselines/150-31.withclue.*`: przed 223 = 208 + 15 importow, po 85 = 73 + 12 importow).
Plan podawal 223 = 208 wywolan + 15 importow.

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| OkHttpConsumerProofTest | 5 | 1 | 4 |
| OkioRealLibraryConsumerProofTest | 14 | 12 | 2 |
| PermittedSubclassesRealLibraryTest | 3 | 1 | 2 |
| RequestBodyConsumerProofTest | 27 | 9 | 18 |
| RequestBodyFixtureTest | 17 | 7 | 10 |
| SerializationCoreRealLibraryConsumerProofTest | 1 | 1 | 0 |
| SignedJarAssemblerProofTest | 1 | 0 | 1 |
| SqldelightRuntimeRealLibraryConsumerProofTest | 11 | 11 | 0 |
| TargetNameSpikeTest | 15 | 7 | 8 |
| TooNewMetadataVersionAssemblyTest | 7 | 5 | 2 |
| ValueClassConsumerProofTest | 18 | 13 | 5 |
| VarargFixtureTest | 45 | 37 | 8 |
| VersionSkewConsumerProofTest | 16 | 11 | 5 |
| Wave1CollisionTest | 5 | 5 | 0 |
| ContextReuseCanaryTest | 23 | 15 | 8 |

Razem: przed 208, usuniete 135, zachowane 73 = 42 dump + 28 reason + 3 loop (TSV `150-31-withclue-kept.tsv`, 73 wierszy = liczba wywolan po).
Rozbicie 135 usunietych: 73 zwykle usuniecia (sekcja 8), 33 przejete przez `shouldCompile`/`shouldNotCompile` (zrzut `result.output` jest teraz w komunikacie matchera), 22 przejete przez matchery
(17 nowych: 6 `MethodNode`, 7 referencje, 4 katalog; 5 istniejacy `shouldContainClassEntry`), 7 klauzul w petlach zamienionych na kolekcyjne matchery/inspektory.

Przyjeta linia (jak w 150-29/150-30): wersja Scali przy `value shouldBe ...` zostaje jako dump/loop; zrzut tekstu przy `shouldContain`/`shouldNotContain` na tekscie odpada (Kotest drukuje caly tekst);
przy `shouldBeEmpty` na przefiltrowanej liscie clue powtarzajace ta sama liste odpada, a zostaje clue z szerszym zrzutem (np. pelne `d.skipped`); przy `shouldExist`/`shouldNotBeEmpty` clue z zrzutem zostaje
(nie zmierzono, czy komunikat wypisuje kolekcje, jak w 150-30 devacja 4).

## New matchers

Pakiet `dev.kettle.testkit.testing`, `kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/`.

| matcher | sygnatura | miejsca zastapione | plik |
|---|---|---|---|
| flagi metody | `fun MethodNode.shouldBeAbstract(): MethodNode`, `shouldNotBeAbstract()`, `shouldBeFinal()`, `shouldNotBeFinal()` (+ `beAbstractMethod()`, `beFinalMethod()`) | 7 (RequestBodyConsumerProofTest 6, RequestBodyFixtureTest 1; clue z `flagsOf`/`methods=` zastapione komunikatem `name+desc ... access 0x....`) | `MethodNodeMatchers.kt` |
| odwolanie do skladnika | `fun <C : Collection<MemberRef>> C.shouldReferenceMember(ownerInternalName: String, name: String, descriptor: String): C` | 3 (VarargFixtureTest: `echo`, `merge$vararg$String`, `merge$vararg$Pair`) | `CallSiteMatchers.kt` |
| brak odwolan do wlasciciela | `fun <C : Collection<MemberRef>> C.shouldNotReferenceOwner(ownerInternalName: String): C` | 4 (VarargFixtureTest: direct, mergeString, mergePair, sorted) | `CallSiteMatchers.kt` |
| wpis w katalogu | `fun Path.shouldContainPath(relativePath: String): Path` (+ `containPath(relativePath)`; komunikat wypisuje pliki katalogu) | 4 (ContextReuseCanaryTest; prywatna `listing` usunieta) | `DirectoryMatchers.kt` |

Uzyte z katalogu: `shouldCompile` (25 miejsc w tym planie), `shouldNotCompile` (8) z `ScalaCompileMatchers.kt`; `shouldContainClassEntry` (5, ValueClassConsumerProofTest; `plainJarHasClass` w `ProofTestSupport.kt` nie ma juz uzytkownikow w tym module,
plik poza lista planu, zostawiony).
Klasy testow komunikatow (FQCN dla `--allow-added-class`): `dev.kettle.testkit.testing.MethodNodeMatchersTest` (8), `dev.kettle.testkit.testing.CallSiteMatchersTest` (5), `dev.kettle.testkit.testing.DirectoryMatchersTest` (3).

### Not extractable

- `withClue("printed TASTY to contain X:\n$printed") { hasX.shouldBeTrue() }` (TargetNameSpikeTest, 4 miejsca): `hasX` to wczesniej policzone boolean (`"X" in printed`), uzywane tylko tu; matcher wymagalby zmiany ksztaltu asercji (`printed shouldContain`) i usuniecia 4 `val`; zostaja jako dump.
- `unexpected skips: ... (full skipped: ...)` / `unexpected mapperUnsupported: ...` (VarargFixtureTest, 2 x 2 miejsca): lokalne listy testu, dump szerszy od asercji; matcher nie sprawdzalby niczego ponad `shouldBeEmpty`.
- `sortedRefsToSeqSortedOf.shouldNotBeEmpty()` (VarargFixtureTest:632): deskryptor dopasowany przez `in`, nie rownosc; czwarty miejsce dla `shouldReferenceMember` osiagneloby inna semantyke, zostaje clue z zrzutem.
- Cztery pary `ktNN mv shouldNotBe ktMM` (VersionSkewConsumerProofTest): zwykle `shouldNotBe`, clue usuniete bez matchera.
- Sekwencje `withClue("... MEASURED ...${descriptors}") { x shouldHaveSize n }` (RequestBodyConsumerProofTest, 3 miejsca): rozne zrzuty (deskryptory), brak wspolnej logiki.

## Loops (regula 12.3)

Skonwertowane (plik:linia na HEAD, stary ksztalt, nowy):
1. OkHttpConsumerProofTest:123 `abstractTerminatedEntries.forEach { name -> withClue(...) { keys shouldContain name } }` -> `abstractTerminated.keys shouldContainAll abstractTerminatedEntries`.
2. OkioRealLibraryConsumerProofTest:93 `for (owner in [2 nazwy]) { skipped.filter{...}.shouldBeEmpty() }` -> `[...].forAll { owner -> ... }`.
3. OkioRealLibraryConsumerProofTest:111 `for (name in forbiddenMapperNames) { withClue(...) { names shouldNotContain name } }` -> `mapperUnsupportedNames shouldNotContainAnyOf forbiddenMapperNames`.
4. OkioRealLibraryConsumerProofTest:128 `forbiddenMemberNames.forEach { ...shouldBeEmpty() }` -> `forAll`.
5. RequestBodyConsumerProofTest:302 `[3 nazwy].forEach { m -> 2x withClue(maska flag) }` -> `forAll { m.shouldNotBeAbstract(); m.shouldNotBeFinal() }`.
6. RequestBodyFixtureTest:168 `[8 deskryptorow].forEach { withClue(...) { shouldExist } }` -> `forAll` (clue zostaje jako dump `actual methods=...`).
7. RequestBodyFixtureTest:187 `[3 nazwy].forEach { withClue(...) { names shouldContain m } }` -> `abstractMethodNames shouldContainAll [...]`.
8. RequestBodyFixtureTest:192 `[4 nazwy].forEach { withClue(...) { names shouldNotContain m } }` -> `abstractMethodNames shouldNotContainAnyOf [...]`.
9. SerializationCoreRealLibraryConsumerProofTest:108 `forbiddenDeclarations.forEach` -> `forAll`.
10. SqldelightRuntimeRealLibraryConsumerProofTest:111 `forbiddenDeclarations.forEach { 2x withClue }` -> `forAll` bez clue (inspektor wypisuje element).
11. SqldelightRuntimeRealLibraryConsumerProofTest:129 `pinnedRefusals.forEach { withClue(...) { names shouldContain fqn } }` -> `mapperUnsupportedNames shouldContainAll pinnedRefusals`.

Zadna z petel nie polegala na niepustosci kolekcji (stale `[...]` literaly i listy stalych); `forAll`/`shouldContainAll` na pustej kolekcji przechodzi jak stara petla.
Petle ValueClassConsumerProofTest (`located.forAll`, `refusals.forAll`, `mapperUnsupported.forAll`) byly juz inspektorami; zdjeto z nich clue z zrzutem (inspektor wypisuje niespelniajace elementy).

`loop-kept` (zostaja, z powodem):
- TooNewMetadataVersionAssemblyTest:89 `for (name in entries.keys.sorted())`: buduje zip (zapis wpisow), nie asertuje.
- RequestBodyFixtureTest:126 `for (b in bytes)`: wyodrebnia ciagi drukowalne do tekstu, nie asertuje.
- `forEach { appendLine/println }` po `skipped`, `mapperUnsupported`, `frontEndDiagnostics`, oknach pomiarowych (ContextReuseCanaryTest:287, :293 i raporty w pozostalych plikach): buduja tekst raportu, poza zakresem reguly.

## Examples

10 usunietych (tekst, powod):
1. `"expected -Werror compile to succeed\n\n${result.output}"` (Okio 4 miejsca) - `shouldCompile()` drukuje liczbe bledow i wyjscie kompilatora.
2. `"Buffer.size after writeUtf8(\"hello\")"` i 5 podobnych (Okio) - nazywa przypadek, ktory nazwa testu i `parts[0] shouldBe "5"` juz pokrywaja.
3. `"echo(\"a\", \"b\", \"c\")"` i 10 podobnych (VarargFixtureTest) - wyrazenie pod testem, opis przypadku.
4. `"the consumer must reach the real method only through Kettle's own facade, never EchoKt directly; refs to EchoKt were: ..."` (4 miejsca) - `shouldNotReferenceOwner` drukuje trafienia.
5. `"mv arrays must differ: kt20=$kt20Mv kt19=$kt19Mv"` (4 miejsca) - `shouldNotBe` drukuje obie wartosci.
6. `"the real kotlinc 2.1.x skew jar must exist: $kt21Jar"` (3 miejsca) - `shouldExist` drukuje sciezke.
7. `"[reuse] first compile must write c0smokeA/Smoke.tasty under $outA, found: ${listing(outA)}"` (4 miejsca) - `shouldContainPath` wypisuje pliki katalogu.
8. `"sha256() must be FINAL in the real bytecode -- ${flagsOf("sha256")}"` (6 miejsc w RequestBodyConsumerProofTest) - `shouldBeFinal`/`shouldBeAbstract` drukuja metode i flagi.
9. `"an unsupported entry's own declaration is '$fqn'"` (Sqldelight, petla) - inspektor `forAll` wypisuje element.
10. `"the concatenation of each library's own already-passing call, run together on one shared classpath"` (Wave1) - opis oczekiwanej wartosci.

10 zachowanych (tekst, plik, kategoria):
1. `"no derived .tasty file's FINAL byte may be 0x09 (the root-caused physical-EOF-on-ABSTRACT hazard); ..."` (OkHttpConsumerProofTest) - reason.
2. `"MEASURED refinement: the companion lives INSIDE okhttp3/RequestBody.tasty, not a separate $Companion.tasty entry. If this ever appears, the derivation shape changed -- re-check."` (RequestBodyConsumerProofTest) - reason.
3. `"expected 15 \`create\` overloads on RequestBody$Companion; MEASURED ${creates.size}. descriptors=..."` (RequestBodyConsumerProofTest) - dump.
4. `"the vararg call compiled; replace this tripwire with the value assertions"` (OkioRealLibraryConsumerProofTest) - reason.
5. `"expected printed TASTY to contain ANNOTATION:\n$printed"` (TargetNameSpikeTest, 5 miejsc) - dump.
6. `"unexpected skips: $unexpectedSkips (full skipped: ${d.skipped})"` (VarargFixtureTest, 4 miejsca) - dump.
7. `"$label expected $expected on Scala ${ScalaOracle.scalaVersion}"` (ValueClassConsumerProofTest) - loop (parametr tabeli helpera).
8. `"$label consumer must execute to $expectedRun on Scala ..."` (VersionSkewConsumerProofTest) - loop.
9. `"$label canary 1 step B referenced c1lib.Leaked with c1lib NOT on -classpath and still compiled -- $redMeans:\n${b.output}"` (ContextReuseCanaryTest) - reason.
10. `"a metadata-version diagnostic must not affect runtime backing -- skipped must stay empty, got: ${derived.skipped}"` (TooNewMetadataVersionAssemblyTest) - reason.

## Evidence

- Obie worktree wyciete z `master` HEAD `02323813b9467181b03c546dc65bef48210dbe0b`. Master przesunal sie w trakcie (b66a9741 zamkniecie fazy 149, ce3018d7 plan 150-33, 109011dd plan 150-35):
  zadna sciezka planu (ani `kettle-testkit`) nie zmieniona; glowne drzewo czyste.
- Przebieg ograniczony do klas planu (`scope-tests.py`, `--rerun-tasks --no-daemon`, before i after kolejno, nie rownolegle), snapshot `test-counts.py`:

| modul | przed (tests/fail/err/skip) | po | compare | dozwolone dodania |
|---|---|---|---|---|
| kettle-testkit (15 plikow planu + 3 nowe klasy) | 61/0/0/1 | 77/0/0/1 | exit 0 | 16 (`MethodNodeMatchersTest` 8, `CallSiteMatchersTest` 5, `DirectoryMatchersTest` 3) |

  Jedyny pominiety (skipped) przypadek jest ten sam przed i po (compare to potwierdza).
- Kompilacja `compileTestFixturesKotlin` + `compileTestKotlin` (`--rerun-tasks`, osobne logi przed i po): `e:` 0 przed i po; znormalizowany multizbior `w:` identyczny (4 rozne linie, w tym "Unused return value of 'fold'" w plikach poza zmianami; `TargetNameSpikeTest.kt:193` istnial na HEAD i nie jest w diffie).
- `build.gradle.kts` nie edytowany.

## Residual grep

Plan nie dotyka wywolan JUnit: w plikach zostaly wylacznie adnotacje.

## Type ledger

Brak zmian asercji `shouldBe`/`shouldNotBe` poza usunieciem wrapperow i podmianami na matchery; zero nowych `assertEquals`/`assertNotEquals`. `shouldContainAll`/`shouldNotContainAnyOf` na `Set<String>`/`List<String>` z `List<String>`: ten sam typ elementu.
No mismatched-type site found.

## Non-infix matchers

`shouldReferenceMember` (3 argumenty), `shouldNotReferenceOwner`, `shouldContainPath` (jednoargumentowe, ale w formie z kropka: spojnosc z `shouldContainClassEntry` z 150-30), flagi `MethodNode` (zeroargumentowe).

## Matchers used from the catalogue

`shouldCompile` (25), `shouldNotCompile` (8), `shouldContainClassEntry` (5) - patrz wyzej.

## Kept sites

73 wywolan `withClue`, kazde w TSV z kategoria (dump 42, reason 28, loop 3). Trzy wiersze `loop` to parametr `$label` helperow wywolywanych z wielu testow (precedens 150-30).

## Deferred: foreign-dirty

Brak: w momencie commitu zadna sciezka planu nie jest brudna w glownym drzewie.

## Deviations

1. Plan podawal 223 `withClue` (liczone `git grep -c`, z 15 importami); na HEAD wywolan jest 208.
2. Dodano trzy pliki matcherow i trzy klasy testow (wymagane przez mining); usunieto lokalne `flagsOf`, `listing` i 7 lokalnych `val` filtrujacych referencje (patrz wyzej).
3. Klauzule z powodem i zrzutem naraz (np. `RequestBodyConsumerProofTest:414`, `:483`, `RequestBodyFixtureTest:246`) zostaly nietkniete zamiast zamiany na `shouldCompile`, zeby nie tracic powodu i sygnatury (`missingType`).
4. Clue przy `shouldExist`/`shouldNotBeEmpty` (np. `TargetNameSpikeTest:228`, `:231`) zachowane jako dump, bo nie sprawdzono, czy komunikat tych matcherow wypisuje cala kolekcje.
5. Przy `ContextReuseCanaryTest` clue "the second compile must route output to its OWN -d directory" (powod) zniknelo wraz z zamiana na `shouldContainPath`; komunikat matchera pokazuje katalog i liste plikow, powodu nie niesie.
6. `plainJarHasClass` w `ProofTestSupport.kt` (poza lista planu) zostal bez uzytkownikow; nie usuniety.

## Unverified

- Nie uruchomiono renderu nieudanej asercji dla zachowanych komunikatow `withClue` (tylko 3 nowe klasy testow matcherow sprawdzaja tekst bledu).
- Brak inspekcji IDE, brak pelnych przebiegow modulu (CI po pushu orkiestratora); zakres to klasy planu z `scope-tests.py`.
- Wspolny `~/.kettle/consumer-cache`: przebiegi przed i po szly kolejno, ale rownolegle z planem 150-33 (inny modul); izolacji cache nie zmierzono (wynik identyczny).
- Nie sprawdzono, czy ktlint w CI nie zglosi wyrazen dluzszych niz 120 kolumn w zachowanych liniach (nie dotykane).

## Self-Check: PASSED
