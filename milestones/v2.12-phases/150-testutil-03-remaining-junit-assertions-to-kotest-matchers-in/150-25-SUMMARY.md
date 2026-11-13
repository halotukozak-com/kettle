---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 25
subsystem: testing
tags: [kotest, withClue, matchers, inspectors, testFixtures, kettle-tasty-emitter]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 25: przyciecie withClue w kettle-tasty-emitter (czesc 3), matchery i petle

W 19 plikach testowych kettle-tasty-emitter ze 116 wywolan `withClue(` zniknelo 92 (35 zastapionych matcherem, 57 usuniętych wg sekcji 8), zostalo 24
(19 przyczyn, 4 zrzuty, 1 identyfikacja elementu petli). Dodatkowo, zgodnie z poleceniem koordynatora, plan przejal 8 petli z `Scala3TreePicklerTest` (7) i
`AbstractFlagGroundTruthTest` (1) oraz 2 petle asertujace w `SuspendOverloadShapeAcceptanceTest` (sekcja 12.3). Przebieg ograniczony jest identyczny
przed i po: 242 testy przed, 249 po (242 + 7 testow nowej klasy `EmitterMatchersPart3Test`), compare exit 0.

## What changed

- Nowy plik matcherow `kettle-tasty-emitter/src/testFixtures/kotlin/dev/kettle/emitter/testing/BackingShapeMatchers.kt` (4 matchery, ponizej) i nowa klasa testow
  komunikatow `dev.kettle.emitter.testing.EmitterMatchersPart3Test` (7 testow: przypadek zaliczony i nieudany z asercja na tekst; napisana przed matcherami,
  RED = `compileTestKotlin` bez pliku matcherow: 8 bledow `e:` Unresolved reference, log `150-25-red.log`; GREEN po implementacji).
- Reuzyte bez zmian: `shouldCompile` / `shouldNotCompile` (`ScalaCompileResultMatchers.kt`, 20 miejsc), `shouldReportNonExhaustiveMatch` (3), `shouldContainTag` /
  `shouldNotContainTag` na `AstNode` z `AstMatchers.kt` planu 150-36 (2 miejsca, zastapily prywatny `AstNode.containsTag`, semantyka ta sama: tag wezla albo dowolnego potomka),
  `shouldHaveNames` (`AstMatchers.kt`, petla `annotations`), `forAll` z `io.kotest.inspectors`. Nic nie zduplikowano.
- Przyciete pliki (19): SealedShapeAcceptanceTest, SuspendOverloadShapeAcceptanceTest, SuspendRuntimeBackingTest, TargetNameAcceptanceTest, TastyAttributionPassTest,
  TastyEmitterTest, TastyFileWriterTest, TastyGroundTruthTest, TastyHeaderVersionTest, TypeAliasShapeAcceptanceTest, UnionReturnTypeShapeAcceptanceTest,
  ValueClassGroundTruthTest, VarargOverloadDisambiguationTest, DirectBoxBridgeRuntimeBackingSpecTest, OperatorAliasRuntimeBackingSpecTest,
  ValueClassErasureBridgeRuntimeBackingTest, ValueClassMemberBridgeRuntimeBackingTest, ValueClassRuntimeBackingSpecTest, StdlibSymbolsTest.
- Petle poza lista planu (przejete wg polecenia): `Scala3TreePicklerTest.kt`, `AbstractFlagGroundTruthTest.kt`. Zadnego innego niewykonanego planu nie ma w ich `files_modified`
  (sprawdzone grepem po `150-*-PLAN.md`: tylko plany juz wykonane 07, 09, 23, 24, 35, 36).
- `kettle-tasty-emitter/build.gradle.kts` nietkniete (`git diff` puste).
- Zadna metoda testowa nie zostala usunieta, przemianowana ani przestawiona; `@Test` bez zmian.

### Scripted edit disclosure

Edycje wykonane skryptami pythona poza repo (`ed25.py`: dokladna zamiana tekstu, asercja ze wzorzec wystepuje dokladnie n razy; `add_import`/`del_import` dla importow wg
kolejnosci ktlint), tresc kazdej zamiany wpisana recznie dla kazdego miejsca (brak regexow na ksztalt). Caly `git diff` (21 plikow) przeczytany hunk po hunku:
zmienil sie tylko wrapper `withClue`, wciecie, import, wywolanie matchera albo petla opisana nizej. Skan importow (`scan_imp.py`): zero nieuzywanych importow po zmianach
(usuniety jeden osierocony: `TastyVersionTarget` w `TastyAttributionPassTest`).

## Withclue ledger

Liczby to wywolania `withClue(` (bez importow; `git grep -c withClue` liczy tez linie importu: przed 135 = 116 + 19, po 35 = 24 + 11).

| plik | przed | usuniete | w tym matcher | zachowane |
|---|---:|---:|---:|---:|
| SealedShapeAcceptanceTest | 11 | 11 | 11 | 0 |
| SuspendOverloadShapeAcceptanceTest | 9 | 9 | 3 | 0 |
| SuspendRuntimeBackingTest | 5 | 5 | 0 | 0 |
| TargetNameAcceptanceTest | 3 | 3 | 1 | 0 |
| TastyAttributionPassTest | 4 | 4 | 1 | 0 |
| TastyEmitterTest | 4 | 4 | 0 | 0 |
| TastyFileWriterTest | 9 | 6 | 0 | 3 |
| TastyGroundTruthTest | 5 | 4 | 2 | 1 |
| TastyHeaderVersionTest | 4 | 2 | 0 | 2 |
| TypeAliasShapeAcceptanceTest | 3 | 3 | 3 | 0 |
| UnionReturnTypeShapeAcceptanceTest | 4 | 4 | 4 | 0 |
| ValueClassGroundTruthTest | 3 | 2 | 0 | 1 |
| VarargOverloadDisambiguationTest | 10 | 5 | 0 | 5 |
| DirectBoxBridgeRuntimeBackingSpecTest | 6 | 2 | 2 | 4 |
| OperatorAliasRuntimeBackingSpecTest | 11 | 8 | 2 | 3 |
| ValueClassErasureBridgeRuntimeBackingTest | 12 | 11 | 1 | 1 |
| ValueClassMemberBridgeRuntimeBackingTest | 8 | 7 | 4 | 1 |
| ValueClassRuntimeBackingSpecTest | 2 | 1 | 1 | 1 |
| StdlibSymbolsTest | 3 | 1 | 0 | 2 |
| **Razem** | **116** | **92** | **35** | **24** |

Zachowane wg kategorii (TSV `150-25-withclue-kept.tsv`, 24 wierszy): reason 19, dump 4, loop 1. Usuniete: 35 zastapionych matcherem, 57 wg sekcji 8 (parafraza asercji,
nazwa matchera albo wlasciwosci juz to mowi, nazwa przypadku zakryta nazwa testu lub matcherem, tekst zostawiony tylko dlatego, ze mial go stary JUnit).

### 10 przykladow USUNIETYCH

1. `withClue("scalac rejected the emitted sealed trait hierarchy:\n" + ok.output) { ok.success.shouldBeTrue() }` (SealedShape) - zrzut wyjscia, ale `ok.shouldCompile()` drukuje wyjscie scalaca sam (matcher).
2. `withClue("expected the diagnostic to mention exhaustiveness or the match itself:\n" + ok.output)` (SealedShape x3) - `shouldReportNonExhaustiveMatch()` drukuje to samo (matcher).
3. `withClue("the sidecar must be deleted after the pass runs") { sidecar.shouldNotExist() }` (x4 w 4 plikach) - nowy `shouldBeConsumedByPass()` (matcher, powtorzony tekst x4).
4. `withClue("shape 2 must never GETFIELD: $insns") { insns.filter { it.startsWith("FIELD_") }.shouldBeEmpty() }` (ValueClassMemberBridge x3) - nowy `shouldHaveNoInstructionStartingWith` (matcher).
5. `withClue("$name suspend member missing ORtype return") { suspendNode.containsTag(ORtype()).shouldBeTrue() }` (SuspendOverload) - `shouldContainTag` z AstMatchers (matcher, plus petla na `forAll`).
6. `withClue("plain's own body must stay untouched") { instructionsOf(...) shouldBe originalPlain }` (ValueClassErasureBridge, x4 w dwoch plikach) - parafraza `shouldBe original` (sekcja 8: restates the assertion).
7. `withClue("CheckClassAdapter output was: $verifyOutput") { verifyOutput.toString().shouldBeBlank() }` (SuspendRuntimeBacking x2) - `shouldBeBlank` drukuje lancuch (sekcja 8: matcher already says it).
8. `withClue("skips were: ${result.value.skippedMembers}") { skippedMembers shouldHaveSize 1 }` (SuspendRuntimeBacking) - `shouldHaveSize` na liscie drukuje `Values:` (sekcja 8).
9. `withClue("names") { layout.names shouldContain "Bar" }` (TastyEmitter x2) - pusty opis (sekcja 8: kept only because old JUnit had a message).
10. `withClue("a sibling def in the same facade must stay unaffected") { forwarders.shouldExist { it.name == NES("sibling") } }` (DirectBox) - nazwa przypadku w nowym `shouldHaveForwarderNamed(NES("sibling"))` (matcher).

### 10 przykladow ZACHOWANYCH (z 24)

reason (10 z 19):
1. `TastyFileWriterTest:69` `"the low half is the xor over the single zero-length padding section"` - dlaczego oczekiwana wartosc to hash pustej tablicy.
2. `TastyFileWriterTest:104` `"the file must end on writeNat(0)'s single 0x80 byte"` - dlaczego 0x80.
3. `TastyFileWriterTest:107` `"framing changed, ASTs content did not -- the ABSTRACT tag is still the ASTs section's last byte"` - dlaczego 0x09.
4. `TastyHeaderVersionTest:41` `"tasty-core_3 and Kettle's target now agree, which makes the hardcoding guard vacuous -- ..."` - przyczyna porazki i co sprawdzic.
5. `ValueClassGroundTruthTest:66` `"Scala3TreePickler must emit no OPAQUE (tag $OPAQUE_FLAG_TAG) node -- erase-everywhere means ..."` - dlaczego OPAQUE ma nie wystepowac.
6. `DirectBoxBridgeRuntimeBackingSpecTest:527` `"f's own Lkotlin/Result;-typed host shape never exists on a kotlinc host -- the bridge already backs it"`.
7. `OperatorAliasRuntimeBackingSpecTest:225` `"a mismatched descriptor must be SKIPPED, never emitted as bytecode that lies"`.
8. `ValueClassErasureBridgeRuntimeBackingTest:446` `"an abstract host has no erased ctor-descriptor spec and no forwarders, so no spec at all"`.
9. `StdlibSymbolsTest:53` `"Product is a trait; a class cannot use it as its primary parent"`.
10. `StdlibSymbolsTest:65` `"Function0 declares one type parameter (its result)"`.

dump (wszystkie 4):
1. `TastyGroundTruthTest:53` `"tooling was " + layout.toolingVersion` (zmierzony ciag narzedzia przy `minorVersion shouldBe 9`).
2. `TastyHeaderVersionTest:31` `"emitted under oracle " + ScalaOracle.scalaVersion` (zmierzona wersja wyroczni).
3. `VarargOverloadDisambiguationTest:222` `"targets was: $targets"` przy `targets shouldHaveSize 2`.
4. `VarargOverloadDisambiguationTest:391` `"targets was: $targets"` przy `targets shouldHaveSize 2`. Zrodlo kategorii: `Map.shouldHaveSize` z Kotest 6.2.6
   (`MapMatchers.kt`) drukuje tylko rozmiar, nie wartosci (inaczej niz wariant dla kolekcji), wiec zrzut mapy niesie informacje; dwa miejsca to ponizej progu 3 matcherow.

loop (1 z 1): `VarargOverloadDisambiguationTest:412` `"'$expectedName' should already be interned by pickling"` w petli `for (expectedName in targets.values)`, ktora zmienia stan
(`names.utf8(expectedName)` rosnie tablice nazw), a asercja o rozmiarze jest produktem ubocznym.

## New matchers

`BackingShapeMatchers.kt` (testFixtures, `@IgnorableReturnValue`, `Matcher` + `should`/`shouldNot`); testy komunikatow w `dev.kettle.emitter.testing.EmitterMatchersPart3Test`
(klasa przekazana do `--allow-added-class`).

| matcher | sygnatura | miejsca |
|---|---|---:|
| `haveForwarderNamed` / `shouldHaveForwarderNamed` | `infix fun <C : Collection<Forwarder>> C.shouldHaveForwarderNamed(name: NonEmptyString): C` | 4 (DirectBox 3, OperatorAlias 1) |
| `shouldNotHaveForwarderNamed` (negacja tego samego) | `infix fun <C : Collection<Forwarder>> C.shouldNotHaveForwarderNamed(name: NonEmptyString): C` | 5 (DirectBox 3, OperatorAlias 1, ValueClassRuntimeBackingSpec 1) |
| `haveNoInstructionStartingWith` / `shouldHaveNoInstructionStartingWith` | `infix fun <C : List<String>> C.shouldHaveNoInstructionStartingWith(prefix: String): C` | 3 (ValueClassMemberBridge) |
| `beConsumedByPass` / `shouldBeConsumedByPass` | `fun Path.shouldBeConsumedByPass(): Path` | 4 (DirectBox, Erasure, Member, ValueClassRuntimeBackingSpec) |

Kazdy asertuje co najmniej to, co zastepowany blok (`filter{...}.shouldBeEmpty()` == brak elementu; `shouldExist{...}` == jest element; `shouldNotExist()` == `!Files.exists`). Komunikaty:
`expected a forwarder named X but the forwarders were: [...]` / `expected no forwarder named X but found N: [...]`; `expected no instruction starting with "P" but found [...], body was: [...]`;
`expected the sidecar P to be deleted by the pass but it still exists`.

### Nie do wyciagniecia (z powodem)

- `instructionsOf(bytes, name, desc) shouldBe originalX` (5 miejsc w ValueClassErasure/Member): `instructionsOf` to prywatna funkcja per plik w `src/test`, testFixtures jej nie widzi; sama asercja to zwykle `shouldBe`. Komunikaty usuniete wg sekcji 8.
- `directBoxBridges.count { it.name == NES("f") } shouldBe 1` (2) i `directBoxBridges.filter { ... }.shouldBeEmpty()` (1): dwa rozne ksztalty (2 + 1), ponizej progu; bez `withClue`.
- `operatorAliases.filter { it.name == ... }` (po `name`) i `... { it.realMethodName == ... }` (po `realMethodName`): po jednym miejscu kazdego ksztaltu.
- `refs.shouldExist { it.kind == RefKind.METHOD && it.name == ... && it.descriptor == ... }` (TargetName, 2): `shouldReferenceMember` z testkit wymaga wlasciciela, a tu go nie ma; 2 miejsca w planie, komunikaty usuniete, bo `shouldExist` drukuje kolekcje.
- `targets was: $targets` (2): patrz dump wyzej, bez matchera (ponizej progu 3).

## Converted loops (sekcja 12.3)

| plik:linia (HEAD d0dc222e) | stary ksztalt | nowy ksztalt |
|---|---|---|
| SuspendOverloadShapeAcceptanceTest:65 | `listOf(3 nazwy).forEach { withClue(name) { defs shouldHaveSize 2 } }` | `.forAll { defDefsNamed(roots, name) shouldHaveSize 2 }`, klauzula (nazwa elementu + parafraza) usunieta |
| SuspendOverloadShapeAcceptanceTest:74 | `listOf(3 nazwy).forEach { 5 asercji, 3 klauzule z $name }` | `.forAll { ... }` + `shouldContainTag`/`shouldNotContainTag`; klauzule usuniete |
| Scala3TreePicklerTest:279 | `for (defDef in [identity, wrap]) { first child, child(PARAM)!!, contains }` | `[..].forAll { ... child(PARAM()).shouldNotBeNull() }` (`!!` -> `shouldNotBeNull()`) |
| Scala3TreePicklerTest:377 | `defDefs.forEach { shouldHaveLastChildTag; withClue(dump) { count shouldBe 1 } }` | `defDefs.forAll { ... }`, klauzula-zrzut zachowana (wyciagniecie z 150-36) |
| Scala3TreePicklerTest:460 | `params.forEach { it shouldHaveParamFlagTags ... }` | `params.forAll { ... }` (niepustosc: `params shouldHaveNames` wyzej) |
| Scala3TreePicklerTest:583 | `accessors.forEach { p shouldHaveChildTag CASEaccessor }` | `accessors.forAll { ... }` (niepustosc: `shouldHaveNodeCount 2` wyzej) |
| Scala3TreePicklerTest:682 | `annotations.forEachIndexed { i, ann -> shouldHaveName "Child"; shouldHaveName listOf(RED,GREEN,BLUE)[i] }` | para element-oczekiwanie: `annotations.map { TYPEREF } shouldHaveNames listOf("Child" x3)` i `caseRefs shouldHaveNames listOf("RED","GREEN","BLUE")` (niepustosc: `shouldHaveNodeCount 3` wyzej); komentarz o ksztalcie `Child[Red.type]` zachowany |
| Scala3TreePicklerTest:866 | `valDefs.forEach { flag tags; TYPEREF name "Color" }` | `valDefs.forAll { ... }` (niepustosc: `shouldHaveNames caseNames` wyzej) |
| Scala3TreePicklerTest:1078 | `for (unit in [SOLO, PAIR, TOPS]) { pickled(unit); 4x shouldNotContainTag }` | `[..].forAll { unit -> ... }`; `pickled(unit)` to czysta funkcja wyliczajaca wartosc asercji, nie stan |
| AbstractFlagGroundTruthTest:171 | `concreteMembers.forEach { member -> index; withClue(dump) { index >= 0 }; withClue("${member.name}") { shouldHaveChildTagAt } }` | `forAll`; klauzula-zrzut zachowana, `withClue("${member.name}")` (identyfikacja elementu) usunieta, inspektor identyfikuje element |

Dodatek do bilansu: wiersz `AbstractFlagGroundTruthTest.kt:179` (kategoria loop) w `150-36-withclue-kept.tsv` jest teraz nieaktualny; zachowane withClue w tym pliku: 4 -> 3, w `Scala3TreePicklerTest` bez zmian (13).
Plan zamykajacy (150-22), sumujacy TSV-ki, powinien odjac ten jeden wiersz (nie edytowalem cudzego TSV).

### Loop-kept (w plikach tego planu, bez asercji lub z asercja jako produktem ubocznym)

| plik:linia | powod |
|---|---|
| VarargOverloadDisambiguationTest:413 | arrange: petla zmienia stan (`names.utf8`), klauzula = identyfikacja elementu (loop) |
| TastyFileWriterTest:87 | akumulacja `low = low xor ...`, bez asercji |
| SealedShapeAcceptanceTest:296, UnionReturnTypeShapeAcceptanceTest:151, SuspendOverloadShapeAcceptanceTest:166 | `forEach { writeTo(...) }` w helperach `writeUnits`: zapis plikow, bez asercji |
| SuspendOverloadShapeAcceptanceTest:49, :51 | rekurencyjny zbieracz `visit`, bez asercji |
| ValueClassErasureBridgeRuntimeBackingTest:227, :231; ValueClassMemberBridgeRuntimeBackingTest:326, :330 | budowa klasy ASM (`visitField`/`visitMethod`), bez asercji |

## Evidence

- Oba worktree odciete od master HEAD `d0dc222eed722c86305a8f6d957625cfca5d6a44`; master w czasie pracy sie nie ruszyl (`git rev-parse HEAD` przed commitem nadal d0dc222e, glowne drzewo czyste).
- Przebieg ograniczony (`scope-tests.py`, 19 filtrow z planu + `Scala3TreePicklerTest*` + `AbstractFlagGroundTruthTest*` + nowa klasa po stronie after; `--offline --rerun-tasks --no-daemon --continue`):

| | tests | failures | errors | skipped |
|---|---:|---:|---:|---:|
| przed | 242 | 0 | 0 | 0 |
| po | 249 | 0 | 0 | 0 |

  `test-counts.py compare ... --allow-added-class dev.kettle.emitter.testing.EmitterMatchersPart3Test` exit 0 (7 dozwolonych dodan); BUILD SUCCESSFUL po obu stronach.
- Kompilacja pelna (`compileTestKotlin --rerun`): `e:` 0 przed i po; `w:` 49 przed, 49 po, wielozbior po normalizacji sciezki i linii/kolumny identyczny (`diff` puste).
- Liczba tokenow `should[A-Z]\w*` (bez importow) na plik: rowna przed i po we wszystkich plikach poza `Scala3TreePicklerTest` (200 -> 201: `!!` zastapione `shouldNotBeNull()`); zamiany na matchery sa 1:1 (np. `shouldBeTrue` -> `shouldCompile`).
- `git diff -- kettle-tasty-emitter/build.gradle.kts` puste.

## Residual grep

Brak wywolan asercji JUnit w plikach planu (zakres planu: `withClue`, petle, matchery); `scan_imp.py`: zero nieuzywanych importow.

## Type ledger

Nie dotyczy: zadne `assertEquals`/`assertNotEquals` nie bylo rewritowane. Matchery porownuja te same typy co wczesniejsze wywolania (`NonEmptyString` nazwy forwardera z `NES(...)`, `List<String>` instrukcji, `Path`).

## Non-infix matchers

Brak (wszystkie 4 nowe jednoargumentowe sa infix, poza zero-argumentowym `Path.shouldBeConsumedByPass()`).

## Deferred: foreign-dirty

Brak: glowne drzewo bylo czyste, wszystkie sciezki planu nieruszone na master.

## Deviations

- Plan nie wymienial petli `Scala3TreePicklerTest` / `AbstractFlagGroundTruthTest`; przejete na polecenie koordynatora (sekcja 12.3), jak wyzej; filtry przebiegu rozszerzone o te dwie klasy (po obu stronach, 242 testy).
- Srodowisko: Gradle uruchamiany z `--offline` i init-skryptem poza repo (`force36.init.gradle`: `force("org.scala-lang:scala3-library_3:3.9.0")` dla konfiguracji `testFixtures*`),
  jak w 150-36 (Maven Central dawal 429 dla `scala-library-3.8.4.pom`); 429 nie obserwowalem, bo od poczatku uzylem trybu offline. Pliki repo bez zmian pod tym katem.
- Ksztalt `ok.output.shouldBeBlank()` po `shouldCompile()` zostawiony (osobna asercja o pustym wyjsciu przy `-Werror`).

## Unverified

- Inspekcje IDE.
- Render komunikatu przy faktycznej porazce testu akceptacyjnego dla klauzul, ktore zostaly (sprawdzone tylko komunikaty 4 nowych matcherow w `EmitterMatchersPart3Test`).
- Pelny przebieg modulu kettle-tasty-emitter (tylko 21 klas + klasa matcherow; reszta w CI).
- Rozwiazanie `testFixturesCompileClasspath` bez init-skryptu (jak w 150-36).
