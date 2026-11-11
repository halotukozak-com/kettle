---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 27
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-compiler-plugin]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 27: przyciecie withClue w kettle-compiler-plugin (czesc 1), okablowanie testFixtures i matchery

Z 46 plikow testowych kettle-compiler-plugin zniknelo 110 z 201 wywolan `withClue` (36 zastapionych matcherem, 74 zwyklych usuniec wg sekcji 8);
zostalo 91 (48 zrzutow, 12 identyfikacji elementu petli, 31 przyczyn). Modul dostal wlasne `testFixtures` (okablowanie robi ten plan).
Przebieg ograniczony do 46 klas planu jest identyczny przed i po (200 testow, po stronie after 206 = 200 + 6 nowych testow komunikatow matcherow).

## What changed

### Okablowanie `kettle-compiler-plugin/build.gradle.kts` (wylacznie wstawki)

`git diff -- kettle-compiler-plugin/build.gradle.kts | grep -c '^-[^-]'` = 0. Wstawione:
- plugin `java-test-fixtures`;
- `testFixturesApi(libs.kotest.assertions.core)`;
- dwie linie `skip()` jak w kettle-model (artefakt nie niesie wariantu testowego);
- `add(impl, testFixtures(project(":kettle-tasty-emitter")))` w wspolnej funkcji `kettlePluginTestDeps` (matcher `shouldCompile` dla `ScalaCompileResult` z 150-23; dziala tak samo dla `test` i zestawow per-linia, bo to wariant innego projektu, jak `testFixtures(project(":kettle-model"))`);
- w `registerKotlinLineTestTask`: `add("${testName}Implementation", sourceSets["testFixtures"].output)` (patrz Deviations).

Opcje kompilatora (`-Xcollection-literals`, `-Xcompanion-blocks-and-extensions`, `-Xreturn-value-checker=full`) siedza w `kotlin { compilerOptions }` i obejmuja tez kompilacje testFixtures; modul nie ma konfiguracji power-assert.
`compileTestFixturesKotlin`, `compileTestKotlin`, `compileTestKt19Kotlin` i `compileTestKt24Kotlin` przechodza (zadnej linii `e:`); `testKt19` uruchomiony na `DiagnosticMatchersTest` i `FBoundAcceptanceTest`: 6 zielonych (fixtures widoczne w czasie wykonania w zestawie per-linia).

### Nowe pliki

- testFixtures: `kettle-compiler-plugin/src/testFixtures/kotlin/dev/kettle/plugin/testing/DiagnosticMatchers.kt`;
- src/test (typ testowy, patrz Deviations): `kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/support/KettleCompilationMatchers.kt`;
- klasy testow komunikatow matcherow: `dev.kettle.plugin.testing.DiagnosticMatchersTest` (4 testy) i `dev.kettle.plugin.support.KettleCompilationMatchersTest` (2 testy; prawdziwa kompilacja kctfork, przypadek zaliczony i nieudany z asercja na tekst przez `shouldThrow<AssertionError>`). `--allow-added-class` tylko dla tych dwoch.

### Pruning (46 plikow)

Kolejnosc pracy: wiring, kompilacja fixtures, mining, dopiero potem usuwanie komunikatow. Kazdy plik przeczytany, kazdy `withClue` osadzony wg sekcji 8; caly `git diff` przeczytany hunk po hunku (1149 linii, bez probkowania).

#### Scripted edit disclosure

Trzy pomocnicze skrypty python (poza repo, w scratchpadzie):
1. `wcdrop.py FILE LINE...`: rozpakowuje `withClue(MSG) { ... }` zaczynajace sie w podanej linii (leksykalne dopasowanie nawiasow z obsluga `$$"..."`, raw stringow, szablonow). Ksztalty: jednoliniowe `withClue(..) { stmt }`, blok wieloliniowy z cofnieciem wciecia o 4 spacje (takze naglowek wieloliniowy), `val x = withClue(..) {\n expr \n}` z jednoliniowym cialem; wszystko inne odmawia. Numery linii wskazane recznie z werdyktu per miejsce.
2. `wcsub.py FILE LINE OLD NEW`: zamiana dokladnie jednego wystapienia tekstu w ciele wskazanego `withClue` (np. `result.success.shouldBeTrue()` na `result.shouldCompile()`).
3. `fiximports.py`: usuwa importy `io.kotest`/`Opcodes`, ktorych symbol byl uzywany przed edycja i przestal byc uzywany, dopisuje importy matcherow na posortowanym miejscu.
Dowody: caly diff przeczytany; kompilacja bez `e:`; wielozbior `w:` identyczny przed i po; parytet per przypadek.

Reczne edycje (Python `replace` z asercja jednego trafienia): 4 miejsca `shouldHaveAccessFlag`/`shouldNotHaveAccessFlag` w `AbstractMemberDefaultArgumentAcceptanceTest`, `shouldHaveEntryContainingAll` w `FidelityReachDifferentialTest` (bez wczesniejszego komunikatu), usuniecie 3 martwych zmiennych `val warningsText` (FBoundAcceptanceTest x2, ReifiedTypeParameterAcceptanceTest), sklejenie jednej linii w `IntersectionBoundDispatchAcceptanceTest`.

## Withclue ledger

Liczby to wywolania `withClue(` (bez importow). Przed 201, po 91. `git grep -c withClue` liczy tez linie importu (przed 247 = 201 + 46 importow; plan podawal 217 przy HEAD d840da77, liczac inaczej; poprawne dla HEAD ed51196f jest 201 wywolan).

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| AbstractMemberDefaultArgumentAcceptanceTest | 4 | 4 | 0 |
| AbstractMemberDefaultGroundTruthTest | 3 | 1 | 2 |
| ActualDeclarationKindAcceptanceTest | 1 | 1 | 0 |
| ActualTypeAliasAcceptanceTest | 4 | 4 | 0 |
| ArrowEitherAcceptanceTest | 3 | 0 | 3 |
| ArrowExtensionFunctionAcceptanceTest | 5 | 0 | 5 |
| ArrowIorAcceptanceTest | 4 | 0 | 4 |
| ArrowModuleCompileSmokeTest | 11 | 3 | 8 |
| ArrowOptionAcceptanceTest | 3 | 0 | 3 |
| ArrowSourceFixtureTest | 13 | 8 | 5 |
| ConstructorDefaultAcceptanceTest | 3 | 0 | 3 |
| ConstructorDefaultGroundTruthTest | 8 | 6 | 2 |
| CopyPartialApplicationAcceptanceTest | 2 | 2 | 0 |
| DataClassIrOriginTest | 10 | 1 | 9 |
| DataClassRuntimeBackingTest | 2 | 2 | 0 |
| DataClassRuntimeRoundTripTest | 2 | 2 | 0 |
| DataEnumSealedDifferentialTest | 2 | 1 | 1 |
| DefaultArgumentGroundTruthTest | 6 | 1 | 5 |
| DifferentialEquivalenceTest | 2 | 0 | 2 |
| DottedSourceFileFacadeAcceptanceTest | 1 | 1 | 0 |
| EnumClassCaseAcceptanceTest | 1 | 1 | 0 |
| EnumRuntimeBackingTest | 3 | 3 | 0 |
| EnumRuntimeRoundTripTest | 1 | 1 | 0 |
| ExpectActualDefaultExtractionTest | 6 | 2 | 4 |
| ExtensionAcceptanceTest | 2 | 2 | 0 |
| ExtensionAmbiguityAcceptanceTest | 4 | 1 | 3 |
| FBoundAcceptanceTest | 5 | 5 | 0 |
| FacadeJvmGroundTruthTest | 5 | 3 | 2 |
| FidelityReachDifferentialTest | 3 | 3 | 0 |
| GenericOverrideBoxingGroundTruthTest | 1 | 0 | 1 |
| InnerClassDifferentialTest | 7 | 6 | 1 |
| InnerClassExtractionTest | 2 | 1 | 1 |
| InnerClassIrProbeTest | 15 | 7 | 8 |
| InterfaceDelegationProbeTest | 12 | 3 | 9 |
| IntersectionBoundDispatchAcceptanceTest | 5 | 5 | 0 |
| IrModuleExtractorTest | 7 | 6 | 1 |
| JvmStaticObjectMemberAcceptanceTest | 3 | 3 | 0 |
| KReflectRichSurfaceAcceptanceTest | 2 | 0 | 2 |
| KettleTastyPipelineTest | 13 | 13 | 0 |
| NestedClassifierDifferentialTest | 2 | 1 | 1 |
| NestedPlainClassPropertyAcceptanceTest | 2 | 0 | 2 |
| NestedSubtypeAcceptanceTest | 2 | 2 | 0 |
| NothingErasureAcceptanceTest | 2 | 1 | 1 |
| OverrideBoxingIrExtractionTest | 3 | 0 | 3 |
| PluginRegistrarTest | 1 | 1 | 0 |
| ReifiedTypeParameterAcceptanceTest | 3 | 3 | 0 |

Razem: przed 201, usuniete 110, zachowane 91 (TSV `150-27-withclue-kept.tsv`: 48 dump, 12 loop, 31 reason).
Z 110 usunietych: 22 zastapione matcherami `shouldCompile` (20 `KettleCompilationResult`, 2 `ScalaCompileResult` z 150-23), 6 `shouldHaveNoEntryContaining`, 4 `shouldHaveEntryContainingAll`, 4 katalogowymi `shouldHave/NotHaveAccessFlag`, 74 zwyklych usuniec wg sekcji 8.
Pliki bez zadnego `withClue` po przejsciu (importu `withClue` juz nie ma): 19.

## New matchers

| matcher | sygnatura | miejsca w planie | plik |
|---|---|---|---|
| `haveEntryContainingAll` + `shouldHaveEntryContainingAll` | `fun haveEntryContainingAll(vararg needles: String): Matcher<List<String>>`; `fun List<String>.shouldHaveEntryContainingAll(vararg needles: String)` | 5 (FBound 1, ReifiedTypeParameter 2, InnerClassDifferential 1, FidelityReachDifferential 1) | `testFixtures/.../plugin/testing/DiagnosticMatchers.kt` |
| `haveNoEntryContaining` + `shouldHaveNoEntryContaining` | `fun haveNoEntryContaining(needle: String): Matcher<List<String>>`; `fun List<String>.shouldHaveNoEntryContaining(needle: String)` | 6 (DottedSourceFileFacade 1, FBound 1, IntersectionBoundDispatch 2, ReifiedTypeParameter 1, InterfaceDelegationProbe 1) | `DiagnosticMatchers.kt` |
| `compileSuccessfully` + `shouldCompile` | `fun compileSuccessfully(): Matcher<KettleCompilationResult>`; `fun KettleCompilationResult.shouldCompile(): KettleCompilationResult` | 20 w planie (+ co najmniej 7 w innych plikach modulu poza planem, nietkniete) | `src/test/.../plugin/support/KettleCompilationMatchers.kt` |

Komunikaty: `shouldHaveEntryContainingAll` wypisuje szukane fragmenty i wszystkie przeszukane wpisy (Kotest `shouldExist` nie wypisuje elementow, wiec dawny `withClue("...got:\n$warningsText")` byl jedynym zrodlem tej informacji i zostal przeniesiony do matchera); `shouldHaveNoEntryContaining` wypisuje fragment i wpisy-winowajcow; `shouldCompile` wypisuje exit code kotlinc i pelne `messages`.
Kazdy matcher asercjonuje dokladnie fakt zastapionego bloku (`any { all in }`, `filter { in }.isEmpty()`, `success`).
Z katalogu i innych planow: `shouldHaveAccessFlag`/`shouldNotHaveAccessFlag` (kettle-testkit, 150-06) 4 miejsca; `shouldCompile` dla `ScalaCompileResult` (kettle-tasty-emitter testFixtures, 150-23) 2 miejsca (DataClassRuntimeRoundTripTest, NothingErasureAcceptanceTest).

### Nie do wydobycia

- `withClue("... files: " + ArrowEmittedClasspath.output.files) { emittedTasty("X").shouldBeTrue() }` (8 miejsc w Arrow*AcceptanceTest): `ArrowEmittedClasspath` lezy w `src/test/support` (niewidoczne z testFixtures), a zrzut zalezy od lokalnego stanu testu; zachowane jako dump.
- Zrzuty posortowanych list metod/pol w `InnerClassIrProbeTest` (6) i `InterfaceDelegationProbeTest` (4): lokalny stan testu, zachowane jako dump.
- `filter { "Plain." in it || ".Plain:" in it }.shouldBeEmpty()` (FBound) i `filter { "Either.flatten" in it || "Option.flatten" in it }` (ArrowExtensionFunction): warunek z `||`, nie pasuje do `shouldHaveNoEntryContaining` (jeden fragment); komunikat usuniety lub zachowany jako przyczyna, asercja bez zmian.
- `matcher na wynik kompilacji z shouldBeFalse` (DataClassIrOriginTest:291, jedno miejsce): ponizej progu trzech, komunikat usuniety.
- Dwa komunikaty z `val x = withClue(...) { ... shouldNotBeNull() }` (ArrowSourceFixtureTest:79, :83): `shouldNotBeNull` nic nie wypisuje, tekst niesie liste znalezionych plikow/klas (dump).

## Dropped: 10 przykladow (kategoria reguly sekcji 8)

1. `"leg=$leg compile failed:\n" + result.messages` (AbstractMemberDefaultGroundTruthTest) - zastapiony matcherem `shouldCompile`, ktory drukuje wyjscie kompilatora.
2. `"expected ACC_PUBLIC bar()"` / `"expected a concrete bar()"` (AbstractMemberDefaultArgumentAcceptanceTest, 4x) - `shouldHaveAccessFlag` nazywa metode, flage i faktyczny dostep.
3. `"expected a FUTURE-01 warning naming isInstanceOfT; got:\n$warningsText"` (ReifiedTypeParameterAcceptanceTest) - `shouldHaveEntryContainingAll` drukuje fragmenty i wszystkie wpisy.
4. `"expected no Kettle warning naming $n"` (IntersectionBoundDispatchAcceptanceTest, w petli) - `shouldHaveNoEntryContaining(n)` drukuje fragment i trafienia.
5. `"expect class Clock, actualised by an alias, must not produce its own classfile"` (ActualTypeAliasAcceptanceTest) - parafraza `out.files shouldNotContain "kettle/monoalias/Clock.class"`.
6. `"Either.kt missing"` / `"Option.kt missing"` / `"Ior.kt missing"` (ArrowSourceFixtureTest) - nazwa pliku jest w predykacie `endsWith("Either.kt")` w linii zrodlowej.
7. `"Point-owned members still missing"` (DataClassRuntimeBackingTest, 4 podobne w planie) - `shouldBeEmpty` drukuje brakujace elementy.
8. `"MEASURED: only the PRIMARY constructor's params are extracted for kettle.sample.Labeled"` (ConstructorDefaultGroundTruthTest) - parafraza `shouldBe listOf(NES("tag"), NES("count"))`.
9. `"expected exactly one line naming the perturbed construct, got: $diff"` (NestedClassifierDifferentialTest) - `shouldHaveSize` drukuje wartosci.
10. `withClue(result.messages)` (KettleTastyPipelineTest, 7x) - matcher `shouldCompile` drukuje `messages`; `compileAndList` dodatkowo robi `check(result.success)`.

## Kept: 10 przykladow (pelna lista 91 wierszy: `150-27-withclue-kept.tsv`)

1. `"measured: -Xjvm-default=disable removes both default bridges from the interface itself"` (AbstractMemberDefaultGroundTruthTest:224) - reason.
2. `"expected NO separate Left.tasty (08-07 companion-member model); files: " + files` (ArrowEitherAcceptanceTest:29) - dump listy plikow.
3. `"expected both Either$package and Option$package to survive so their respective flatten() extensions could even be considered"` (ArrowExtensionFunctionAcceptanceTest:63) - reason.
4. `"$fqn must declare at least the primary <init> plus one reduced-arity overload"` (ConstructorDefaultAcceptanceTest:53) - loop (identyfikacja klasy w petli).
5. `"$name origin was '$origin'; full declaration list:\n" + point.describeDeclarations()` (DataClassIrOriginTest:158) - dump.
6. `"measured: 7 + real default 5 = 12, garbage newH must be ignored"` (DefaultArgumentGroundTruthTest:155) - reason.
7. `"file $fileName diverges between the IR oracle and the metadata path"` (DifferentialEquivalenceTest:158) - loop.
8. `"forwarders disagree on ACC_SYNTHETIC — the single boolean is ambiguous"` (InterfaceDelegationProbeTest:204) - reason.
9. `"bumping kettleScalaLtsVersion to 3.4.0 must un-skip EXT-02's multi-source assertions"` (ExtensionAmbiguityAcceptanceTest:140) - reason.
10. `"boom reference was: $boomRef; all refs were: $consumerRefs"` (NothingErasureAcceptanceTest:124) - dump.

## Evidence

- Oba worktree odciete od master ed51196f (HEAD w chwili startu). Master przesunal sie do 119efd1c w trakcie pracy; `git diff ed51196f HEAD -- kettle-compiler-plugin` jest pusty.
- Przebieg ograniczony (`scope-tests.py`, 46 klas planu po stronie before; po stronie after te same filtry + 2 klasy matcherow; `--rerun-tasks --no-daemon --continue`): przed 200 testow, po 206 (6 dodanych), failures/errors/skipped 0/0/0 po obu stronach; `BUILD SUCCESSFUL` po obu stronach (9m48s i 9m29s).
  `test-counts.py compare ... --allow-added-class dev.kettle.plugin.testing.DiagnosticMatchersTest --allow-added-class dev.kettle.plugin.support.KettleCompilationMatchersTest` exit 0.
- Kompilacja `compileTestKotlin` (+ `compileTestFixturesKotlin`) z `--rerun`: `e:` 0 przed i po; wielozbior `w:` (po normalizacji sciezek i numerow linii) identyczny przed i po (11 linii). `compileTestKt19Kotlin` i `compileTestKt24Kotlin`: `BUILD SUCCESSFUL`, `e:` 0.
- Liczba tokenow `should[A-Z]...` na plik: rowna przed i po w 36 z 46 plikow; w 10 plikach +1 (+2 w InterfaceDelegationProbeTest) i to wylacznie nowe linie importow matcherow (`shouldCompile`, `shouldHaveNoEntryContaining`, ...), przy czym import `shouldBeTrue`/`shouldNotBe` pozostal tam, gdzie symbol jest dalej uzywany; wywolania zamienione 1:1 (`shouldBeTrue` na `shouldCompile`, `shouldBeEmpty`/`shouldExist` na nowy matcher, `shouldBe 0`/`shouldNotBe 0` na `shouldNotHaveAccessFlag`/`shouldHaveAccessFlag`).
- Baselines: `150-baselines/kettle-compiler-plugin-150-27.{before,after}.{totals,cases}`, `150-27.withclue.{before,after}` (surowe `git grep -c`, licza tez importy).

## Residual grep

Zakres planu to tylko `withClue`; brak wywolan asercji JUnit w plikach planu (sprawdzone w 150-14).

## Deferred: foreign-dirty

Brak: w chwili commitu `git status --short` w drzewie glownym nie pokazywal zadnej sciezki planu jako brudnej.

## Deviations

1. **testFixtures per-linia przez output zrodla, nie wariant projektu.** `add(impl, testFixtures(project(":kettle-compiler-plugin")))` w `kettlePluginTestDeps` kompiluje sie dla `testKt19`/`testKt24`, ale zmierzone (`printCp`, `testKt19RuntimeClasspath`): wariant testFixtures wlasnego projektu niesie domyslny `kettle-compiler-plugin-0.1.0-SNAPSHOT.jar` (main), ktory trafia na classpath zestawu per-linia obok jego wlasnego `mainKt19` (indeks 7 vs 3-5): domyslne klasy main skompilowane przeciw nowemu kompilatorowi zalegaja na classpath linii 1.9. Dlatego zestawy per-linia dostaja `sourceSets["testFixtures"].output` (klasy fixtures, bez main); domyslny `test` ma fixtures z `java-test-fixtures` automatycznie. Zmierzone: kompilacja kt19/kt24 zielona, `testKt19` na klasach uzywajacych matchera zielony. To nie jest obejscie braku widocznosci (fixtures sa widoczne), tylko wybor formy, ktora nie dociaga main.
2. **Matcher `shouldCompile` dla `KettleCompilationResult` w `src/test/support`, nie w testFixtures.** Typ `KettleCompilationResult` (opakowanie `JvmCompilationResult` z kctfork) zyje w `src/test`, a kctfork jest zaleznoscia zestawow testowych z wersja zalezna od linii (`kctfork-core-kt<line>`), wiec testFixtures go nie widzi. Matcher lezy w `dev.kettle.plugin.support` obok typu, a cala klasa testow wspolna dla zestawow per-linia go widzi.
3. **Dodatkowa zaleznosc `testFixtures(project(":kettle-tasty-emitter"))`** w funkcji wspolnej, zeby uzyc `shouldCompile` dla `ScalaCompileResult` (2 miejsca w planie, 4 dalsze w innych plikach modulu).
4. Liczba wywolan `withClue` przy starcie: 201, nie 217 z planu (HEAD d840da77 vs ed51196f; plan liczyl inaczej).
5. Usuniete trzy martwe zmienne lokalne `val warningsText` (FBoundAcceptanceTest x2, ReifiedTypeParameterAcceptanceTest): po usunieciu komunikatow nic ich nie uzywalo.
6. Brak `shouldNotCompile` dla `KettleCompilationResult`: tylko jedno miejsce (DataClassIrOriginTest:291), ponizej progu; komunikat usuniety, `result.success.shouldBeFalse()` bez zmian.
7. Zachowany jako dump `ArrowSourceFixtureTest:54` (komunikat niesie wyjscie kompilatora i instrukcje naprawy zestawu; nie zamieniony na matcher, zeby nie gubic tekstu przyczyny).

## Unverified

- Nie uruchomiono testow zestawow per-linia poza `testKt19` na dwoch klasach (`DiagnosticMatchersTest`, `FBoundAcceptanceTest`); `testKt20`..`testKt24` i pelne przebiegi modulu sprawdza CI.
- Nie wyrenderowano komunikatu niepowodzenia zachowanych `withClue` (zgodnie z planem), ani nowych matcherow na prawdziwych danych poza testami komunikatow.
- Nie sprawdzono inspekcji IDE (nieuzywane importy poza tymi, ktore usunal skrypt).
- Matcher `shouldCompile` wymaga testu na prawdziwym nieudanym kompilatorze kctfork; test uzywa `class Broken(`, a tekst `messages` kotlinca nie jest w nim pinowany (asercja porownuje z `result.messages`).
