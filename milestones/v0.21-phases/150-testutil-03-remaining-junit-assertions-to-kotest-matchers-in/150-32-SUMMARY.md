---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 32
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-metadata-frontend, kettle-model]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 32: przyciecie withClue w kettle-metadata-frontend i kettle-model, okablowanie testFixtures

Z 18 plikow testowych zniknelo 88 ze 119 wywolan `withClue` (13 z nich uczynily zbednymi dwa nowe matchery w `kettle-model` testFixtures, 75 to zwykle
usuniecia wg sekcji 8); zostalo 31 (11 zrzutow, 10 przyczyn, 10 identyfikacji elementu petli). Modul `kettle-metadata-frontend` dostal wlasne
`testFixtures` (okablowanie robi ten plan). Przebieg ograniczony do klas planu jest identyczny przed i po.

## What changed

- `kettle-metadata-frontend/build.gradle.kts`: wylacznie wstawki (plugin `java-test-fixtures`, `testFixturesApi(libs.kotest.assertions.core)`,
  `testFixturesApi(project(":kettle-model"))`, dwie linie `skip()` jak w kettle-model i kettle-tasty-emitter).
  `git diff -- kettle-metadata-frontend/build.gradle.kts | grep -c '^-[^-]'` = 0. Opcje kompilatora (`-Xcollection-literals`,
  `-Xcompanion-blocks-and-extensions`, `-Xreturn-value-checker=full`) siedza w bloku `kotlin { compilerOptions }` i obejmuja tez testFixtures;
  modul nie ma konfiguracji power-assert ani petli `impl`. `compileTestFixturesKotlin` i `compileTestKotlin` obu modulow przechodza bez `e:` i bez `w:`.
- Zrodlo testFixtures samego kettle-metadata-frontend jest puste: oba nowe matchery dotycza typow `kettle-model` (`KFunctionDecl`, `KTypeRef`),
  wiec leza w `kettle-model/src/testFixtures/.../dev/kettle/model/testing/` (jak wymienia lista plikow planu) i sa dostepne tez dla
  kettle-compiler-plugin (3 lustrzane miejsca w `ValueClassIrProbeTest` i `OverrideBoxingIrExtractionTest`, poza zakresem tego planu).
  Wiring zostaje dla pozostalych planow modulu, ktore dolozą matchery o typach z metadanych.
- Kolejnosc pracy: wiring, kompilacja fixtures, mining, dopiero potem usuwanie komunikatow.
- Zadnej metody testowej nie usunieto ani nie przemianowano; liczba tokenow `shouldXxx` w cialach plikow (poza liniami `import`) jest identyczna przed i po
  w 18/18 plikach (zamiana `x.flag.shouldBeFalse()` na `x.shouldNot...()` zachowuje liczbe tokenow). W `MetadataMemberExtractionTest` i
  `ValueClassMetadataExtractionTest` surowa liczba `grep -o should...` rozni sie o 2 i 1 wylacznie przez dopisane/usuniete linie `import`.

### Scripted edit disclosure

Pomocniczy skrypt python (poza repo, `150-32-unwrap.py` w scratchpadzie): `drop` jednego wywolania `withClue` wskazanego numerem linii; trzy ksztalty:
jednoliniowe `withClue(...) { stmt }` na `stmt`, blok wieloliniowy z cofnieciem wciecia o 4 spacje, `val x = withClue(...) { expr }` na `val x = expr`.
Skrypt dostawal reczne listy linii (decyzja per miejsce, nie wzorzec). Zamiany na matchery (16 miejsc) i poprawki importow zrobione dokladnymi
zamianami tekstu z asercja liczby trafien. Caly `git diff` przeczytany hunk po hunku (17 plikow testowych + build); usuniete importy to tylko te,
ktorych symbol przestal byc uzywany.

## Withclue ledger

Liczby to wywolania `withClue(` (bez linii importu). Przed 119, po 31. `git grep -c withClue` liczy tez importy: przed 137 (119 + 18), po 41 (31 + 10).

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| ClassifierRefNormalizationTest | 6 | 4 | 2 |
| DataEnumSealedExtractionTest | 6 | 6 | 0 |
| JvmAbiFactThreadingTest | 4 | 4 | 0 |
| KmpLibraryMetadataSkewTest | 5 | 2 | 3 |
| MetadataDataObjectExtractionTest | 5 | 0 | 5 |
| MetadataMemberExtractionTest | 10 | 8 | 2 |
| MetadataReaderTest | 2 | 1 | 1 |
| MetadataSurfaceProbeTest | 22 | 22 | 0 |
| MetadataVersionGroundTruthTest | 21 | 10 | 11 |
| OverrideBoxingMetadataExtractionTest | 3 | 3 | 0 |
| PermittedSubclassesExtractionTest | 2 | 2 | 0 |
| StaticOnlyObjectExtractionTest | 6 | 4 | 2 |
| SynthesizedMemberKindProbeTest | 7 | 7 | 0 |
| TooNewMetadataVersionDiagnosticTest | 10 | 8 | 2 |
| ValueClassMetadataExtractionTest | 5 | 4 | 1 |
| DataObjectRequireTest | 2 | 2 | 0 |
| InnerClassDeclTest | 1 | 1 | 0 |
| UnsupportedFeatureTest | 2 | 0 | 2 |

Razem: przed 119, usuniete 88, zachowane 31 = 11 dump + 10 reason + 10 loop (TSV `150-32-withclue-kept.tsv`, 31 wierszy = suma po).
Z 88 usunietych: 13 uczynionych zbednymi przez matcher (komunikat niesie nazwe funkcji/typu i faktyczna wartosc; kolejne 3 miejsca z matcherem zachowaly swoj `withClue` jako reason), 75 zwykle usuniecia wg sekcji 8
(parafraza asercji, nazwa testu lub nazwa matchera mowi to samo, zrzut, ktory Kotest i tak drukuje).
Klucz decyzji: etykiety `OBSERVED ...` w testach-sondach (`MetadataSurfaceProbeTest`, `SynthesizedMemberKindProbeTest`) tylko nazywaja obserwacje, wiec usuniete;
argument parametryzowanego testu (`label` w `KmpLibraryMetadataSkewTest`) JUnit drukuje sam.

## New matchers

Plik: `kettle-model/src/testFixtures/kotlin/dev/kettle/model/testing/KotlinDeclMatchers.kt`.

| matcher | sygnatura | miejsca w planie |
|---|---|---|
| `haveDispatchableTwin` (Matcher) + `shouldHaveDispatchableTwin` / `shouldNotHaveDispatchableTwin` | `fun haveDispatchableTwin(): Matcher<KFunctionDecl>`; `fun KFunctionDecl.shouldHaveDispatchableTwin(): KFunctionDecl`; `fun KFunctionDecl.shouldNotHaveDispatchableTwin(): KFunctionDecl` | 9 (StaticOnlyObjectExtractionTest 6, ValueClassMetadataExtractionTest 3) |
| `haveOverridesPrimitiveGenericSupertypeMember` (Matcher) + `shouldOverridePrimitiveGenericSupertypeMember` / `shouldNotOverridePrimitiveGenericSupertypeMember` | `fun haveOverridesPrimitiveGenericSupertypeMember(expected: Boolean): Matcher<KTypeRef?>`; `fun KTypeRef?.shouldOverridePrimitiveGenericSupertypeMember(): KTypeRef?`; `fun KTypeRef?.shouldNotOverridePrimitiveGenericSupertypeMember(): KTypeRef?` | 7 (MetadataMemberExtractionTest 6, OverrideBoxingMetadataExtractionTest 1) |

Komunikaty: `function <name> (jvmMethodName=<jvm|<same as name>>) should have a dispatchable twin but hasDispatchableTwin was false` (i wersja negowana);
`type <ref> should have overridesPrimitiveGenericSupertypeMember=<expected> but was <true|false|null>`. Matcher z `KTypeRef?` dopuszcza `null` w odbiorcy i na `null`
zawsze oblewa, wiec `decl?.type.shouldOverride...()` oblewa tak samo jak oryginalne `decl?.type?.flag shouldBe true` (null != true); wersja negowana na null oblewa
tak jak oryginalne `decl!!.type...` (tam rzucal NPE; w wywolaniach zostalo `decl!!`). Kazdy matcher asercjonuje dokladnie ten fakt, ktory zastepuje (jedna flage).

Klasa testow komunikatow dodana do zbioru przypadkow: **`dev.kettle.model.testing.KotlinDeclMatchersTest`** (9 testow: przypadek zaliczony i nieudany z asercja na tekst
przez `shouldThrow<AssertionError>`, w tym `null` odbiorcy). `--allow-added-class` uzyte tylko dla niej.

### Nie do wydobycia

- Wzorce `diagnostics.shouldBeEmpty()` z komunikatem "expected zero diagnostics, got: ..." (kilka miejsc) to czyste
  parafrazy: `shouldBeEmpty()` na kolekcji drukuje jej zawartosc, wiec byly zwykle usuniecia, nie matcher.
- `x.shouldNotBeNull()` z "expected a non-null ..." (12 miejsc): matcher nazywa sie sam, usuniete.
- 5 klauzul `$entry`/`${decl.simpleName}` w `MetadataDataObjectExtractionTest` i 2 w `ClassifierRefNormalizationTest`: identyfikuja element petli, nie da sie ich zamienic matcherem
  bez zmiany struktury testu; zachowane jako loop.

## Dropped: 10 przykladow

1. `"expected zero diagnostics on the clean nested-classifier fixture ... got: ${result.diagnostics}"` (ClassifierRefNormalizationTest) - `shouldBeEmpty()` drukuje zawartosc, nazwa testu mowi to samo (sekcja 8: nazwa/matcher).
2. `"OBSERVED functions on data class Pair2(a: Int, b: String): $functionNames -- expected exactly the six synthesized members"` (MetadataSurfaceProbeTest) - `shouldBe` na zbiorach drukuje obie wartosci (parafraza + zrzut widoczny w Kotest).
3. `"OBSERVED Money functions (name -> kind)"` i 6 siostrzanych (SynthesizedMemberKindProbeTest) - sama nazwa przypadku, nazwa testu go niesie.
4. `"CachingRepo.get's real descriptor (Ljava/lang/String;)I returns unboxed I -- expected no box flag"` (MetadataMemberExtractionTest) - nazwa testu mowi "no box flag on an unboxed descriptor"; matcher `shouldNotOverridePrimitiveGenericSupertypeMember` drukuje typ i faktyczna wartosc.
5. `"the declared return is kotlin/Int but the real descriptor boxes Long, not Int ..."` (MetadataMemberExtractionTest) - nazwa testu: "boxes a DIFFERENT primitive is not flagged -- own-box precision".
6. `"expected greet to extract with hasDispatchableTwin == false (static-only); decl.functions=${decl.functions}"` (StaticOnlyObjectExtractionTest) - parafraza nazwy testu i matchera `shouldNotHaveDispatchableTwin`, ktory drukuje nazwe i jvmMethodName.
7. `"plus (an ordinary arithmetic member) must carry hasDispatchableTwin=false"` (ValueClassMetadataExtractionTest) - nazwa zmiennej i matcher.
8. `"the mv patch itself did not take effect"` (MetadataVersionGroundTruthTest) - `patchedNode.metadataVersion() shouldBe tooNewMv` drukuje obie wartosci.
9. `"a too-new mv must never degrade/partial the module -- it must extract byte-for-byte identically"` (TooNewMetadataVersionDiagnosticTest) - nazwa testu: "the module stays fully usable -- identical to the un-patched extraction".
10. `"expected IllegalArgumentException, got $e"` (DataObjectRequireTest) - `shouldBeInstanceOf` drukuje faktyczny typ; oraz `withClue(feature.render()) { feature.render() shouldContain ... }` (InnerClassDeclTest) - komunikat jest tym samym napisem, ktory `shouldContain` drukuje.

## Kept: 10 przykladow (pelna lista: `150-32-withclue-kept.tsv`)

1. `"measured null-read set for $label (...) diverged from the pinned expectation -- re-measure before loosening this assertion"` (KmpLibraryMetadataSkewTest) - reason: instrukcja, dlaczego oczekiwanie jest przypiete.
2. `"expected $entryName's unstripped bytes to read non-null metadata"` (KmpLibraryMetadataSkewTest) - dump: nazwa zmierzonego wpisu, `shouldNotBeNull` jej nie pokaze.
3. `"fixture premise: kettle/reach/CachingRepo.get must be a real kotlinc DELEGATION forwarder"` (MetadataMemberExtractionTest) - reason: przesłanka, bez ktorej wynik testu nic nie znaczy.
4. `"${subclass.type.simpleName} is a class, not an object"` (ClassifierRefNormalizationTest) - loop: identyfikuje iteracje.
5. `"expected $name to read as a MultiFileClassPart"` (MetadataReaderTest) - loop.
6. `"expected $entry to read kmClass.kind == ClassKind.OBJECT, got ${kmClass.kind}"` (MetadataDataObjectExtractionTest) - loop.
7. `"${construct.name} has a blank label"` (UnsupportedFeatureTest) - loop.
8. `"class name mismatch, mv=$mv, ceiling=$ceiling"` (MetadataVersionGroundTruthTest) - dump: zmierzona wersja metadanych i sufit czytnika.
9. `"the pinned kotlin-metadata-jvm's reader ceiling moved from [2, 5, 0] to $ceiling -- re-measure the kotlinc-version-skew matrix ..."` (MetadataVersionGroundTruthTest) - reason.
10. `"the flag is global to the extract() call, not conditioned on how many classes trip it: ${result.diagnostics}"` (TooNewMetadataVersionDiagnosticTest) - dump: `count { } shouldBe 1` nie pokazuje diagnostyk. Dalsze: `"equals' real jvmMethodName points at its own unrelated static \"-impl\" companion function (measured: ...)"` (ValueClassMetadataExtractionTest, reason) i `"expected apiName to keep hasDispatchableTwin == true -- the real compiled method is named \"realCompiledName\" ..."` (StaticOnlyObjectExtractionTest, reason), oba z matcherem w srodku `withClue`.

## Evidence

- Obie worktree wyciete z `master` HEAD `ed51196f12e7b7d14dc507a2cb4a9bafea549555` (czyste, bez zmian uzytkownika). Master przesunal sie w trakcie o commit 76fee5bc (6 plikow kettle-util, kettle-consumer, kettle-tasty-emitter: zaden z plikow tego planu).
- Przebieg ograniczony do klas planu (`scope-tests.py`, `--rerun-tasks --no-daemon`), snapshot `test-counts.py`:

| modul | przed (tests/fail/err/skip) | po | compare | dozwolone dodania |
|---|---|---|---|---|
| kettle-metadata-frontend (15 klas) | 88/0/0/0 | 88/0/0/0 | exit 0 | 0 |
| kettle-model (3 klasy + nowa) | 17/0/0/0 | 26/0/0/0 | exit 0 | 9 (`dev.kettle.model.testing.KotlinDeclMatchersTest`) |

- Kompilacja: `compileTestKotlin` i `compileTestFixturesKotlin` obu modulow: `e:` 0 przed i po; `w:` 0 przed i po (po usunieciu wrapperow 2 ostrzezenia
  "unnecessary non-null assertion" zostaly usuniete ponizej, patrz Deviations).
- `git diff -- kettle-metadata-frontend/build.gradle.kts | grep -c '^-[^-]'` = 0.

## Residual grep

`git grep` aserji JUnit w plikach planu nie dotyczy (plan nie dotyka wywolan JUnit); w plikach zostaly wylacznie adnotacje i `Assumptions`.

## Type ledger

Brak zmian asercji `shouldBe`/`shouldNotBe`: zadnych nowych porownan, tylko usuniete wrappery i 16 zamian flag boolowskich na matcher. Sprawdzone 0 nowych miejsc `assertEquals`/`assertNotEquals`. No mismatched-type site found.

## Non-infix matchers

Nowe matchery maja zero argumentow (dot form wg sekcji 6); lista pusta.

## Matchers used from the catalogue

Poza nowymi: brak.

## Deferred: foreign-dirty

Brak: w momencie commitu zadna sciezka planu nie jest brudna w glownym drzewie (pliki uzytkownika z poczatku sesji zostaly zacommitowane jako 76fee5bc i nie naleza do planu).

## Deviations

1. [Rule 1 - ostrzezenie] Po zdjeciu wrappera `withClue` kontrakt `shouldNotBeNull()` zaczal dzialac na smart cast, wiec `superClass!!.packageName` (ClassifierRefNormalizationTest) i drugie `decl!!.isOverride` (MetadataMemberExtractionTest) dawaly ostrzezenie "Unnecessary non-null assertion"; usunieto zbedne `!!` (jedyna zmiana poza wrapperami i matcherami; asercje te same, `w:` nadal 0).
2. Matchery trafily do `kettle-model` testFixtures, nie `kettle-metadata-frontend/src/testFixtures`: dotycza typow kettle-model, a przy tym sa wspoldzielone z kettle-compiler-plugin. Wiring `kettle-metadata-frontend` zrobiony zgodnie z planem (z `testFixturesApi(project(":kettle-model"))`).
3. Pre-existing, poza zakresem: nieuzywany import `io.kotest.matchers.string.shouldContain` w `MetadataMemberExtractionTest` (istnial na HEAD).

## Unverified

- Nie uruchomiono renderu nieudanej asercji dla zachowanych komunikatow `withClue` (tylko matchery maja testy tekstu komunikatu).
- Brak inspekcji IDE, brak pelnych przebiegow modulow (CI po pushu orkiestratora); zakres to klasy planu.
- Lustrzane miejsca w kettle-compiler-plugin (`ValueClassIrProbeTest` 3, `OverrideBoxingIrExtractionTest` 3) nie zostaly przepisane na nowe matchery (inne plany).

## Self-Check: PASSED
