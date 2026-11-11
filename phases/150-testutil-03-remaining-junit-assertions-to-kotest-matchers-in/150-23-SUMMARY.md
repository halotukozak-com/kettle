---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 23
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-tasty-emitter]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 23: przyciecie withClue w kettle-tasty-emitter (czesc 1) i matchery w testFixtures

Z 29 plikow testowych kettle-tasty-emitter zniknelo 116 z 160 wywolan `withClue` (59 zastapionych matcherem `shouldCompile`/`shouldNotCompile`,
8 innymi matcherami, 49 zwyklych usuniec); zostalo 40 (32 zrzuty, 8 przyczyny) plus 4 w pliku odlozonym jako foreign-dirty.
Modul dostal wlasne `testFixtures` (okablowanie robi ten plan). Przebieg ograniczony do 29 klas planu jest identyczny przed i po.

## What changed

- `kettle-tasty-emitter/build.gradle.kts`: wylacznie wstawki (plugin `java-test-fixtures`, `testFixturesApi(libs.kotest.assertions.core)`,
  `testFixturesApi(project(":kettle-testkit"))`, dwie linie `skip()` jak w kettle-model). `git diff -- kettle-tasty-emitter/build.gradle.kts | grep -c '^-[^-]'` = 0.
  Opcje kompilatora (`-Xcollection-literals`, `-Xcompanion-blocks-and-extensions`, `-Xreturn-value-checker=full`) siedza w bloku `kotlin { compilerOptions }` i obejmuja
  tez kompilacje testFixtures; modul nie ma konfiguracji power-assert. Nic nie wymagalo obejscia: `compileTestFixturesKotlin` i `compileTestKotlin` przechodza,
  zadnej linii `e:`.
- Nowe pliki testFixtures (`kettle-tasty-emitter/src/testFixtures/kotlin/dev/kettle/emitter/testing/`): `ScalaCompileResultMatchers.kt`, `HostStateMatchers.kt`.
- Nowa klasa testu komunikatow matcherow: `dev.kettle.emitter.testing.EmitterMatchersTest` (6 testow: przypadek zaliczony i nieudany z asercja na tekst przez
  `shouldThrow<AssertionError>`).
- Przyciete pliki (28 z 29 listy; `CaseClassRuntimeBackingTest` stracil tylko martwy import `withClue`; `ClassFileEditorTest` odlozony, patrz nizej).
- Kolejnosc pracy: wiring, kompilacja fixtures, mining, dopiero potem usuwanie komunikatow.

### Scripted edit disclosure

Pomocniczy skrypt python (poza repo) z trzema ksztaltami, kazdy z asercja dokladnie jednego trafienia na wzorzec:
1. `drop`: `withClue(...) { stmt }` na `stmt` (jednoliniowy) lub rozpakowanie bloku z cofnieciem wciecia o 4 spacje (takze lazy `withClue({ ... })`
   i `val x = withClue(...) {...}`); 2. regex `(\w+)\.success\.shouldBeTrue()` na `\1.shouldCompile()` i `shouldBeFalse()` na `shouldNotCompile()` w 17 plikach,
   z dopisaniem importow; 3. dokladne zamiany tekstu (`rep`) dla matcherow `shouldBeCopyOfHostState`, `shouldHaveAccessFlag`, `shouldNotHaveAccessFlag`.
   Caly `git diff` przeczytany hunk po hunku po kazdej partii (3 partie); usuniete importy to tylko te, ktorych symbol byl uzywany przed edycja i przestal byc uzywany.

## Withclue ledger

Liczby to wywolania `withClue(` (bez importow). Przed 160, po 44 (40 w TSV + 4 w pliku odlozonym).
Baseline `git grep -c withClue` liczy tez linie importu: przed 189 (160 + 29 importow), po 55 (44 wywolania + 11 importow); TSV ma 40 wierszy (bez 4 odlozonych).

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| AbstractFlagGroundTruthTest | 25 | 0 | 25 |
| AppliedGenericShapeAcceptanceTest | 4 | 4 | 0 |
| ArrowShapeGroundTruthTest | 2 | 1 | 1 |
| CaseClassRuntimeBackingTest | 0 (martwy import) | 0 | 0 |
| CaseClassShapeAcceptanceTest | 4 | 4 | 0 |
| ClassFileEditorTest | 4 | 0 (Deferred: foreign-dirty) | 4 |
| ClassLevelFBoundShapeAcceptanceTest | 7 | 2 | 5 |
| ClassPicklerTest | 6 | 6 | 0 |
| ClassShapeAcceptanceTest | 8 | 8 | 0 |
| CompanionClassWriterTest | 4 | 4 | 0 |
| CompanionFieldRuntimeBackingTest | 1 | 1 | 0 |
| CompanionHandleShapeAcceptanceTest | 6 | 6 | 0 |
| ContextClauseShapeAcceptanceTest | 5 | 5 | 0 |
| CtorDefaultForwarderRuntimeBackingTest | 4 | 4 | 0 |
| DefaultForwarderRuntimeBackingTest | 6 | 6 | 0 |
| EnclosingClassTypeParamBoundShapeAcceptanceTest | 2 | 2 | 0 |
| EnumShapeAcceptanceTest | 5 | 5 | 0 |
| ExtensionGroundTruthTest | 4 | 2 | 2 |
| ExtensionShapeAcceptanceTest | 6 | 4 | 2 |
| GenericTypeAliasGroundTruthTest | 2 | 2 | 0 |
| GenericTypeAliasShapeAcceptanceTest | 6 | 6 | 0 |
| InnerClassShapeAcceptanceTest | 3 | 3 | 0 |
| IntersectionBoundGroundTruthTest | 3 | 2 | 1 |
| IntersectionBoundShapeAcceptanceTest | 5 | 5 | 0 |
| JvmDescriptorsTest | 3 | 2 | 1 |
| MinimalClassRoundTripTest | 5 | 4 | 1 |
| ModuleFacadeRuntimeBackingTest | 20 | 19 | 1 |
| MutableObjectRuntimeBackingTest | 5 | 5 | 0 |
| NameTableWriterTest | 5 | 4 | 1 |

Razem: przed 160, usuniete 116, zachowane 44 = 40 (TSV: 32 dump, 8 reason, 0 loop) + 4 odlozone (ClassFileEditorTest).
Z 116 usunietych: 59 zastapionych matcherem `shouldCompile`/`shouldNotCompile`, 4 matcherem `shouldBeCopyOfHostState`,
4 katalogowym `shouldHave/NotHaveAccessFlag`, 49 zwyklych usuniec wg sekcji 8.

## New matchers

| matcher | sygnatura | miejsca w planie | plik |
|---|---|---|---|
| `compileSuccessfully` (Matcher) + `shouldCompile` / `shouldNotCompile` | `fun compileSuccessfully(): Matcher<ScalaCompileResult>`; `fun ScalaCompileResult.shouldCompile(): ScalaCompileResult`; `fun ScalaCompileResult.shouldNotCompile(): ScalaCompileResult` | 63 (40 + 23) | `ScalaCompileResultMatchers.kt` |
| `shouldBeCopyOfHostState` | `infix fun <T> T.shouldBeCopyOfHostState(host: T)` | 4 (ModuleFacadeRuntimeBackingTest; 2 dalsze w odlozonym ClassFileEditorTest) | `HostStateMatchers.kt` |

Komunikat `shouldCompile`: `scalac rejected the sources with N error(s), output:\n<output>`; `shouldNotCompile`: `scalac should have rejected the sources but they compiled, output:\n<output>`.
Matcher asercjonuje dokladnie fakt zastapionego bloku (`result.success`); sprawdzenia `errorCount` zostaly jako osobne linie.
`shouldBeCopyOfHostState` niesie przyczyne w komunikacie (stan odziedziczony musi byc prawdziwa kopia stanu hosta, nie wartosc sfabrykowana) i porownuje przez `shouldBe`.

Z katalogu (kettle-testkit, 150-06): `shouldHaveAccessFlag` / `shouldNotHaveAccessFlag` 5 miejsc (DefaultForwarderRuntimeBackingTest 3, ModuleFacadeRuntimeBackingTest 2, w tym jedno bez wczesniejszego komunikatu);
oryginal `(access and FLAG) shouldBe 0 / shouldNotBe 0` dla pojedynczego bitu jest rownowazny `member.access and flag == flag`.

Klasa testow komunikatow dodana do zbioru przypadkow: **`dev.kettle.emitter.testing.EmitterMatchersTest`** (`--allow-added-class` tylko dla niej).

### Nie do wydobycia

- 25 zrzutow `withClue(AstDecoder.render(asts, names))` w `AbstractFlagGroundTruthTest`: `AstNode`, `AstDecoder`, `hasFlag` leza w `src/test` (`dev.kettle.emitter.support`), niewidoczne z testFixtures, a zrzut zalezy od lokalnych `asts`/`names`; zachowane jako dump.
- Zrzuty `render(typeParamT)` / `$targets` w `ClassLevelFBoundShapeAcceptanceTest` i `skips were` w `ModuleFacadeRuntimeBackingTest:1032`: stan lokalny testu.
- `the sidecar must be deleted after the pass runs` (7 miejsc w module, 2 w planie): komunikat powtarza asercje `sidecar.shouldNotExist()` (Kotest wypisuje sciezke), wiec usuniety, nie matcher.
- `skips were: ...` (4): `shouldHaveSize` wypisuje wartosci, usuniety.
- `check(result.success) { ... }` (8 miejsc w module): to `check` Kotlina, poza zakresem planu.

## Dropped: 10 przykladow

1. `"scalac rejected the emitted case class:\n" + ok.output` (CaseClassShapeAcceptanceTest) - matcher `shouldCompile` drukuje wyjscie kompilatora, tekst parafrazowal asercje.
2. `"widening a covariant Box must compile:\n" + wide.output` (ClassShapeAcceptanceTest) - j.w., nazwa testu mowi to samo.
3. `"expected unwrap(Box[Int]) to be rejected -- ... but it compiled"` (AppliedGenericShapeAcceptanceTest) - `shouldNotCompile` ma wlasny komunikat z wyjsciem.
4. `"ASTs bytes drifted from the planning reference"` (ClassPicklerTest) - `asts shouldBe GOLDEN_ASTS` pokazuje obie wartosci.
5. `"Kettle tag sequence: $kettleTags\nscalac tag sequence: $referenceTags"` (ClassPicklerTest) - `shouldBe` na dwoch listach juz drukuje obie.
6. `"skips were: ${result.value.skippedMembers}"` (ModuleFacadeRuntimeBackingTest, 4x) - `shouldHaveSize` drukuje `Values: [...]`.
7. `"facade.equals(null) should be false"` (ModuleFacadeRuntimeBackingTest) - parafraza asercji `shouldBeFalse()`.
8. `"expected ACC_PUBLIC"` (DefaultForwarderRuntimeBackingTest) - `shouldHaveAccessFlag` nazywa metode, flage i faktyczny dostep.
9. `"the facade's inherited state must be a real copy of the real singleton's, not a fabricated value"` (ModuleFacadeRuntimeBackingTest, 4x) - przyczyna przeniesiona do matchera `shouldBeCopyOfHostState`.
10. `withClue(name)` / `withClue(shapeName)` w testach parametryzowanych (JvmDescriptorsTest) - JUnit juz wypisuje argumenty wywolania `[n] name, bound, expected`, iteracja jest identyfikowalna.

## Kept: 10 przykladow (pelna lista: `150-23-withclue-kept.tsv`)

1. `withClue(AstDecoder.render(asts, names)) { method.hasFlag(...) }` (AbstractFlagGroundTruthTest:102) - dump drzewa.
2. `withClue({ AstDecoder.render(asts, names) }) { ... }` (AbstractFlagGroundTruthTest:92) - dump.
3. `"expected exactly one .tasty per TOP-LEVEL declaration ... got: $actualLayout"` (ArrowShapeGroundTruthTest:87) - dump zmierzonego ukladu.
4. `"... TYPEPARAM 'T' preorder tag sequence must match real dotc's own address-based shape:\n" + render(typeParamT)` (ClassLevelFBoundShapeAcceptanceTest:66) - dump.
5. `"a non-self-referential class-level applied bound must not write any TYPEREFsymbol:\n" + render(root)` (ClassLevelFBoundShapeAcceptanceTest:173) - dump.
6. `"skips were: ${result.value.skippedMembers}"` wokol `shouldNotBeNull()` (ModuleFacadeRuntimeBackingTest:1032) - dump (`shouldNotBeNull` nie wypisuje wartosci).
7. `"expected pre-SIP-54 Scala ... to still reject multi-source extension resolution (the feature is architecturally absent below 3.4.0) ..."` (ExtensionGroundTruthTest:195) - reason.
8. `"the consumer must call double() via dot-syntax ..., not a qualified static call that would pass even without the EXTENSION tag"` (ExtensionShapeAcceptanceTest:103) - reason.
9. `"a type satisfying only bound A (not B) must be REJECTED ... the negative control that makes the acceptance meaningful"` (IntersectionBoundGroundTruthTest:92) - reason.
10. `"tasty-core's own minor version must differ from Kettle's target, otherwise this guard is vacuous"` (NameTableWriterTest:57) - reason.

Pozostale zachowane: `no vararg in this shape -- facade must equal host` (JvmDescriptorsTest:408, reason), `scalac ignored the emitted TASTY and fell back to the companion .class` (MinimalClassRoundTripTest:149, reason), `expected a genuine ... pre-SIP-54 plain import-ambiguity diagnostic` (ExtensionGroundTruthTest:214, reason), jedno `pre-SIP-54` w ExtensionShapeAcceptanceTest:174 (reason), 3 dalsze zrzuty w ClassLevelFBound, 23 w AbstractFlag.

## Evidence

- Oba worktree odciete od master 137237c8e2ada078613ce93b3859e7b7e9b54f3f. Master przesunal sie do 5a74d620 w trakcie pracy; `git diff 137237c8 master` po sciezkach planu jest pusty (zmienil sie tylko `Scala3ShapeGroundTruthTest.kt`, spoza planu).
- Przebieg ograniczony (`scope-tests.py`, 29 klas + klasa matcherow po stronie after; `--rerun-tasks --no-daemon --continue`): przed 256 testow, po 262 (6 dodanych `EmitterMatchersTest`), failures/errors/skipped 0/0/0 po obu stronach; BUILD SUCCESSFUL po obu stronach.
  `test-counts.py compare ... --allow-added-class dev.kettle.emitter.testing.EmitterMatchersTest` exit 0 (po wycofaniu `ClassFileEditorTest` przebieg after powtorzony).
- Kompilacja `compileTestKotlin` + `compileTestFixturesKotlin` z `--rerun-tasks`: `e:` 0 przed i po. `w:`: 49 przed; po 50, jedyna nowa linia to `Opt-in requirement marker ...ExperimentalCompilerApi is unresolved` z `:kettle-consumer:compileKotlin` (zadanie zaleznosci, nieobecne w logu przed, bo uzywalo cache; zaden plik planu jej nie powoduje). Wielozbior `w:` plikow modulu identyczny po normalizacji sciezek i numerow linii.
- Liczba tokenow `should[A-Z]...` na plik: rowna przed i po, poza `DefaultForwarderRuntimeBackingTest` (+1) i `ModuleFacadeRuntimeBackingTest` (+2): to nowe linie importow (`shouldHaveAccessFlag`, `shouldNotHaveAccessFlag`, `shouldBeCopyOfHostState`) minus usuniety import `shouldNotBe`; wywolania sa 1:1.
- Baselines: `150-baselines/kettle-tasty-emitter-150-23.{before,after}.{totals,cases}`, `150-23.withclue.{before,after}`.

## Residual grep

Brak wywolan asercji JUnit w plikach planu (zakres planu to tylko `withClue`); pre-istniejace linie `check(result.success)` poza zakresem.

## Type ledger

Nie dotyczy: zadne `assertEquals`/`assertNotEquals` nie bylo rewritowane. Zmiana `(access and FLAG) shouldNotBe 0` na `shouldHaveAccessFlag` (Int, jedna flaga) jest rownowazna dla pojedynczego bitu.

## Non-infix matchers

`shouldCompile()`, `shouldNotCompile()` to forma kropkowa (zero argumentow); `shouldBeCopyOfHostState`, `shouldHaveAccessFlag`, `shouldNotHaveAccessFlag` infiksowe.

## Deferred: foreign-dirty

`kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt` jest brudny w glownym drzewie (cudza refaktoryzacja, poza tym planem); przycinanie wycofane, plik nie jest w commicie. Zostaje do przycinania w nastepnym planie (4 wywolania `withClue`: `re-augmenting...`, 2x `the facade's inherited state ...` (kandydaci na `shouldBeCopyOfHostState`), `the module's own sink field value ...`).
Pozostale brudne pliki glownego drzewa (`IrModuleExtractor.kt`, `ContextParameterIrProbeTest.kt`, `ExtensionReceiverIrProbeTest.kt`, `Scala3ShapeGroundTruthTest.kt`) nietkniete.
`Scala3ShapeGroundTruthTest.kt` nie jest na liscie planu.

## Deviations

- Granice kategorii przy surowym stosowaniu sekcji 8: komunikaty w `@ParameterizedTest` (`withClue(name)`) usuniete, bo iteracje identyfikuje nazwa wywolania JUnit; komunikaty typu "X must be Y" bez przyczyny usuniete, takze gdy zawieraly `$value`, jesli matcher i tak drukuje wartosc.
- `ExtensionGroundTruthTest:195` i `ExtensionShapeAcceptanceTest:174` zachowuja caly dawny tekst (zawiera `result.output`), choc `shouldNotCompile` wypisuje wyjscie ponownie; tekst zachowany zgodnie z zasada "dokladny tekst ocalalego komunikatu".
- Po 25 zrzutach AST w `AbstractFlagGroundTruthTest` mozna by dodac matcher w `src/test` (nie w testFixtures), ale plan dopuszcza to tylko gdy wiring zawodzi; tu wiring dziala, wiec zostaly jako dump.

## Unverified

- Inspekcje IDE.
- Render komunikatow porazek ocalalych `withClue` i dokladnego tekstu przy faktycznej porazce testow akceptacyjnych (matchery sprawdzone tylko testem `EmitterMatchersTest`).
- Pelny przebieg modulu kettle-tasty-emitter (tylko klasy planu; reszta w CI); `ClassFileEditorTest` w stanie sprzed edycji, po wycofaniu uruchomiony w przebiegu after.
- Pozostale moduly zalezne od `kettle-testkit` nie byly kompilowane ponownie (plan nie zmienia testkit).
