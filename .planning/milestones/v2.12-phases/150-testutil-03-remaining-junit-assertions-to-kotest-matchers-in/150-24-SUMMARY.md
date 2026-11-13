---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 24
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-tasty-emitter]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 24: przyciecie withClue w kettle-tasty-emitter (czesc 2) i matchery

W 9 plikach testowych kettle-tasty-emitter z 218 wywolan `withClue` zniknelo 71 (w tym 43 zastapionych matcherem), zostalo 147 (128 zrzutow,
14 przyczyn, 5 identyfikacji elementu petli). 127 z 128 zrzutow to `AstDecoder.render(...)` w `Scala3TreePicklerTest`. Przebieg ograniczony do 9 klas
jest identyczny przed i po (206 testow przed, 215 po: 206 + 9 testow `EmitterMatchersPart2Test`).

## What changed

- Nowe matchery w `kettle-tasty-emitter/src/testFixtures/kotlin/dev/kettle/emitter/testing/`: `RuntimeBackingMatchers.kt`, `CompilerDiagnosticMatchers.kt`;
  nowy plik `kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/support/ForwarderMatchers.kt` (patrz Deviations: testFixtures nie widzi `kettle-util`).
- Nowa klasa testu komunikatow matcherow: `dev.kettle.emitter.testing.EmitterMatchersPart2Test` (9 testow, przypadek zaliczony i nieudany z asercja na tekst).
- Przyciete pliki: NestedClassShapeAcceptanceTest, NestedSealedExhaustivenessAcceptanceTest, ObjectShapeAcceptanceTest, OperatorAliasRuntimeBackingTest,
  RepeatedParamShapeAcceptanceTest, RuntimeBackingPassTest, RuntimeBackingSpecTest, Scala3TastyEmitterTest, Scala3TreePicklerTest.
- Reuzyte bez zmian z planu 150-23: `shouldCompile` / `shouldNotCompile` (20 miejsc w 4 plikach, 19 z usunietym komunikatem i 1 w zachowanym `RepeatedParamShapeAcceptanceTest:130`) i z katalogu testkit `shouldHaveMethod` / `shouldNotHaveMethod` (9 miejsc
  zastepujacych prywatny helper `declaresMethod`, ktory po tym zniknal). `kettle-tasty-emitter/build.gradle.kts` nietkniete (`git diff` puste).
- Kolejnosc: mining i matchery przed usuwaniem komunikatow, potem usuwanie plik po pliku, kompilacja po partiach.

### Scripted edit disclosure

Trzy male skrypty python poza repo, kazdy z asercjami (liczba trafien, dokladna tresc linii) i pelnym przeczytaniem `git diff` po uzyciu:
1. `unwrap`: dla podanych numerow linii (oryginalnych) rozpakowuje `withClue(...) { ... }` (jedno- i wieloliniowy naglowek, jedno- i wieloliniowe cialo, cofniecie wciecia o 4 spacje);
2. `subst compile`: regex `(\w+)\.success\.shouldBeTrue()` na `\1.shouldCompile()`, `shouldBeFalse()` na `shouldNotCompile()`, `\1.output shouldContain Regex("exhaustiv|match", ...)` na `\1.output.shouldReportNonExhaustiveMatch()` (w 4 plikach: 20 trafien `shouldCompile`/`shouldNotCompile` i 4 `shouldReportNonExhaustiveMatch`) oraz porzadkowanie importow (dopisanie nowych w kolejnosci, usuniecie tych, ktorych symbol przestal byc uzywany);
3. zamiany wierszy po numerze (`setl`, z asercja dotychczasowej tresci linii) i dokladne zamiany tekstu (`rep`) dla `shouldHaveBackedCount`, `declaresMethod(...).shouldBeTrue/False()` na `ClassFileFacts.read(..).shouldHave/NotHaveMethod(..)`, `shouldExistAfterWrite`, `shouldHaveVarargElement/NoVarargElement`.

## Withclue ledger

Liczby to wywolania `withClue(` (bez importow; `git grep -c withClue` liczy tez linie importu: przed 227, po 152 = 147 wywolan + 5 importow).

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| NestedClassShapeAcceptanceTest | 5 | 5 | 0 |
| NestedSealedExhaustivenessAcceptanceTest | 11 | 11 | 0 |
| ObjectShapeAcceptanceTest | 5 | 5 | 0 |
| OperatorAliasRuntimeBackingTest | 4 | 2 | 2 |
| RepeatedParamShapeAcceptanceTest | 4 | 3 | 1 |
| RuntimeBackingPassTest | 21 | 18 | 3 |
| RuntimeBackingSpecTest | 35 | 21 | 14 |
| Scala3TastyEmitterTest | 3 | 3 | 0 |
| Scala3TreePicklerTest | 130 | 3 | 127 |
| **Razem** | **218** | **71** | **147** |

Zachowane wg kategorii (TSV `150-24-withclue-kept.tsv`, 147 wierszy): dump 128, reason 14, loop 5.
Z 71 usunietych: 43 zastapione matcherem (19 `shouldCompile`/`shouldNotCompile`, 4 `shouldReportNonExhaustiveMatch`, 6 `shouldHaveBackedCount`,
5 `shouldExistAfterWrite`, 3 `shouldHaveNoVarargElement`/`shouldHaveVarargElement`, 6 katalogowe `shouldHaveMethod`/`shouldNotHaveMethod`; w sumie komunikaty nie sa potrzebne, bo
matcher drukuje wyjscie, raport, liste `written` lub forwarder) oraz 28 zwyklych usuniec wg sekcji 8.

## New matchers

| matcher | sygnatura | miejsca w planie | plik |
|---|---|---|---|
| `reportNonExhaustiveMatch` (Matcher) + `shouldReportNonExhaustiveMatch` | `fun String.shouldReportNonExhaustiveMatch(): String` | 4 (NestedClass 1, NestedSealed 3) | `testFixtures/.../testing/CompilerDiagnosticMatchers.kt` |
| `haveBackedCount` + `shouldHaveBackedCount` | `infix fun RuntimeBackingPass.Report.shouldHaveBackedCount(count: Int)` | 6 (RuntimeBackingPassTest, w tym jeden o tresci `backed.shouldBeEmpty()` jako 0) | `testFixtures/.../testing/RuntimeBackingMatchers.kt` |
| `existAfterWrite` + `shouldExistAfterWrite` | `infix fun Path.shouldExistAfterWrite(written: Collection<Path>)` | 5 (RuntimeBackingSpecTest) | `testFixtures/.../testing/RuntimeBackingMatchers.kt` |
| `haveVarargElement` + `shouldHaveVarargElement` / `shouldHaveNoVarargElement` | `fun RuntimeBackingSpec.Forwarder.shouldHaveVarargElement()`, `...shouldHaveNoVarargElement()` | 4 (RuntimeBackingSpecTest, w tym 1 bez komunikatu) | `src/test/.../support/ForwarderMatchers.kt` |

Komunikaty porazek drukuja to, co wczesniej niosl `withClue`: wyjscie kompilatora, caly `Report`, liste `written`, caly `Forwarder`.
Klasa testow komunikatow: `dev.kettle.emitter.testing.EmitterMatchersPart2Test` (przekazana do `--allow-added-class`).

### Wzorce nie do wydobycia (z powodem)

- `withClue(AstDecoder.render(asts[, names])) { ... }` w `Scala3TreePicklerTest` (127 miejsc, ten sam komunikat): to jest kategoria dump; renderowany artefakt zalezy od lokalnych `asts`/`names`
  kazdego testu, a `AstDecoder` mieszka w `src/test`, wiec matcher w testFixtures go nie widzi, a matcher w `src/test` musialby brac `asts`/`names` jako argumenty (ten sam ciezar na miejscu wywolania).
  Zostaje jako dump zgodnie z sekcja 8.
- `withClue("specs was: $specs") { specs shouldHaveSize 2 }` (2 miejsca): usuniete bez matchera, bo `shouldHaveSize` drukuje cala kolekcje.
- Dwa identyczne bloki petli "hostDescriptor vs descriptor" (2 miejsca): ponizej progu 3, zachowane z komunikatem `forwarder was: $forwarder` jako loop.
- 5 dodatkowych miejsc `Regex("exhaustiv|match", ...)` w plikach spoza planu (EnumShapeAcceptanceTest, SealedShapeAcceptanceTest x3, ...): nietkniete (pliki innych planow); nowy matcher jest dostepny dla nich.

## 10 przykladow usunietych

1. `"scalac rejected constructing the companion-object-member nested case class:\n" + ok.output` nad `ok.success.shouldBeTrue()` (NestedClassShapeAcceptanceTest) - matcher `shouldCompile` drukuje wyjscie.
2. `"expected the diagnostic to mention exhaustiveness or the match itself"` (NestedSealedExhaustivenessAcceptanceTest, 3 miejsca + 1) - matcher `shouldReportNonExhaustiveMatch`.
3. `"report was: $report"` nad `report.backed shouldHaveSize 2` (RuntimeBackingPassTest) - matcher `shouldHaveBackedCount`.
4. `"written was: $written"` nad `sidecarPath.shouldExist()` (RuntimeBackingSpecTest, 5 miejsc) - matcher `shouldExistAfterWrite`.
5. `"Leaf must not re-declare the ancestor's final size()I bridge"` nad `declaresMethod(...).shouldBeFalse()` (RuntimeBackingPassTest) - parafraza, katalogowy `shouldNotHaveMethod`.
6. `$$"Point$ has no methods"` nad `moduleFacts.methods.shouldNotBeEmpty()` (RuntimeBackingPassTest) - nazwa matchera mowi to samo.
7. `"expected 19 name-table entries, got ${names.size}"` nad `names.size shouldBe 19` (Scala3TreePicklerTest) - powtarza obie wartosci.
8. `"unexpected message: ${error.message}"` nad `error.message.shouldNotBeNull() shouldContain "T"` (Scala3TreePicklerTest) - `shouldContain` drukuje komunikat.
9. `"the Scala-visible name must stay the bare property name"` nad `forwarder.name shouldBe NES("defaultOrigin")` (RuntimeBackingSpecTest) - co, nie dlaczego.
10. `"the sidecar must be deleted after the pass runs"` nad `sidecar.shouldNotExist()` (OperatorAliasRuntimeBackingTest) - parafraza matchera.

## 10 przykladow zachowanych

1. `"expected apply(5) to call through to the real invoke(5) = 5 + 100"` (OperatorAliasRuntimeBackingTest:336) - reason (skad 105).
2. `"a non-final same-name ancestor method is not a real collision; Leaf keeps its own accessor"` (RuntimeBackingPassTest:852) - reason.
3. `"a private ancestor method is never inherited, so it never blocks the accessor"` (RuntimeBackingPassTest:892) - reason.
4. `"the fixture companion declares no methods"` (RuntimeBackingSpecTest:200) - reason (dlaczego pusto; takze :209, :214).
5. `"a Kotlin fun's host name equals its own name, unlike a val's"` (RuntimeBackingSpecTest:834) - reason.
6. `"the FACADE must declare the Seq shape dotc's own erasure calls with"` (RuntimeBackingSpecTest:2126) - reason.
7. `"varargCollisionDiagnostics was: ${spec.facade.varargCollisionDiagnostics}"` (RuntimeBackingSpecTest:2260) - dump.
8. `"both must revert to their own array descriptor -- forwarder was: $forwarder"` (RuntimeBackingSpecTest:2249) - loop (element petli).
9. `withClue(AstDecoder.render(asts)) { tags shouldNotContain TastyFormat.APPLY() }` (Scala3TreePicklerTest:103) - dump.
10. `"identity's TYPEPARAM shape drifted from the real-scalac measurement:\n" + AstDecoder.render(asts)` (Scala3TreePicklerTest:218) - dump.

Pelna lista zachowanych (path:line, tekst, kategoria): `150-24-withclue-kept.tsv` (147 wierszy; 5 loop: RuntimeBackingSpecTest:2153, :2206, :2249, :2288, :2314).

## Evidence

- Oba worktree odciete od master d42a0e699fbf82dfc669e0f28134b196c060b321. Master przesunal sie w trakcie pracy (9fce742e, 7cc2df98), ale `git diff d42a0e69 master -- kettle-tasty-emitter` jest pusty; sciezki planu czyste w glownym drzewie (poza cudzym `ClassFileEditorTest.kt`, ktory nie jest w tym planie).
- Przebieg ograniczony (`scope-tests.py`, 9 klas planu + `EmitterMatchersPart2Test` po stronie after; `--rerun-tasks --no-daemon --continue`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| przed | 206 | 0 | 0 | 0 |
| po | 215 | 0 | 0 | 0 |

  `test-counts.py compare ... --allow-added-class dev.kettle.emitter.testing.EmitterMatchersPart2Test` exit 0 (9 dozwolonych dodan). BUILD SUCCESSFUL po obu stronach.
  Pierwszy przebieg after upadl na moim nowym tescie (`"error: type mismatch"` zawiera `match`, wiec matcher slusznie przechodzil); zmieniony tekst na `"error: value not found"`, caly przebieg powtorzony: zielono.
- Kompilacja `compileTestKotlin` + `compileTestFixturesKotlin`: `e:` 0 przed i po. `w:`: 50 przed, 49 po; wielozbior (po normalizacji sciezek i numerow linii) po stronie after jest podzbiorem: jedyna roznica to `Opt-in requirement marker ...ExperimentalCompilerApi is unresolved` z zadania zaleznosci obecne tylko przed.
- Liczba tokenow `should[A-Z]...` na plik rowna przed i po, poza `RuntimeBackingSpecTest` (+3 = trzy nowe linie importow `shouldExistAfterWrite`, `shouldHaveNoVarargElement`, `shouldHaveVarargElement`; wywolania 1:1 z zamienianymi). `RuntimeBackingPassTest` rowny przez zbieg (+2 nowe importy, -2 usuniete importy `shouldBeTrue`/`shouldBeFalse`; uzycia zamieniane 1:1).
- Caly `git diff` przeczytany hunk po hunku (po kazdej partii): zmienily sie tylko wrapery `withClue`, ich wciecia, importy i miejsca zamienione na matcher.
- Baselines: `150-baselines/kettle-tasty-emitter-150-24.{before,after}.{totals,cases}`, `150-24.withclue.{before,after}` (liczby `grep -c withClue` wlacznie z importami).

## Residual grep

Brak wywolan asercji JUnit w plikach planu (zakres planu to tylko `withClue`).

## Type ledger

Nie dotyczy: zadne `assertEquals`/`assertNotEquals` nie bylo rewritowane. `report.backed shouldHaveSize n` na `shouldHaveBackedCount n` i `declaresMethod(..).shouldBeTrue()` na `ClassFileFacts.read(..).shouldHaveMethod(..)` asertuja te same fakty.

## Non-infix matchers

Dotyczy zero-argumentowych: `shouldReportNonExhaustiveMatch()`, `shouldHaveVarargElement()`, `shouldHaveNoVarargElement()`. Infiksowe: `shouldHaveBackedCount`, `shouldExistAfterWrite`.

## Deferred: foreign-dirty

Z listy planu zadne pliki nie byly brudne w glownym drzewie (brudny `ClassFileEditorTest.kt` nie nalezy do tego planu).

## Deviations

- Matcher `shouldHaveVarargElement`/`shouldHaveNoVarargElement` trafil do `src/test/.../support/ForwarderMatchers.kt`, a nie do testFixtures: `Forwarder.varargElementInternalName` ma typ `NonEmptyString` z `kettle-util`, a zrodlo `testFixtures` modulu nie widzi `kettle-util` (blad kompilatora `Cannot access class 'dev.kettle.util.NonEmptyString'`), a `build.gradle.kts` jest poza zakresem tego planu. Sekcja 10 RULES dopuszcza matchery w `kettle-tasty-emitter/src/test` (`support`).
- Granice kategorii: komunikaty tlumaczace przyczyne oczekiwanej wartosci ("= 5 + 100", "the fixture declares no methods", "unlike a val's", "never inherited") zachowane jako reason; komunikaty typu "X must be Y" bez przyczyny usuniete. W petlach `for (forwarder in ...)` komunikat z `forwarder was: $forwarder` zachowany jako loop tam, gdzie nie ma matchera drukujacego element.
- `RepeatedParamShapeAcceptanceTest:130` zachowuje caly dawny tekst (zawiera `ok.output`), choc `shouldNotCompile` wypisuje wyjscie ponownie; zasada "dokladny tekst ocalalego komunikatu".
- `Scala3TreePicklerTest`: 127 zachowanych zrzutow AST (plan zakladal mocne przyciecie tego pliku): wszystkie to renderowany artefakt (kategoria dump), a reguly 8 nie pozwalaja ich usunac.
- Sciezka `ObjectShapeAcceptanceTest` ma martwy import `java.nio.file.Files` (sprzed zmiany, nietkniety).
- Plan podaje 227 `withClue` (z importami); liczba wywolan to 218 (sprawdzone grepem `withClue(` bez importow).

## Unverified

- Inspekcje IDE.
- Render komunikatow porazek ocalalych `withClue` przy faktycznej porazce testow akceptacyjnych (matchery sprawdzone tylko testem `EmitterMatchersPart2Test`).
- Pelny przebieg modulu kettle-tasty-emitter (tylko 9 klas planu + klasa matcherow; reszta w CI).
