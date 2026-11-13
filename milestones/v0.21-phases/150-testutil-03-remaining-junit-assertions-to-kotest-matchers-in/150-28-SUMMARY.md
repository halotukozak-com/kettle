---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 28
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-compiler-plugin]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 28: przyciecie withClue w kettle-compiler-plugin (czesc 2) i nowe matchery

W 23 plikach planu zniknelo 146 z 188 wywolan `withClue` (czesc zastapiona matcherem, reszta zwykle usuniecia wg sekcji 8); zostalo 42 (27 zrzutow, 7 identyfikacji elementu petli, 8 przyczyn).
Przebieg ograniczony do klas planu jest identyczny przed i po (patrz Evidence).

## What changed

Oba worktree odciete od master 2303f6d1. Kolejnosc pracy: mining, matchery i ich testy komunikatow, dopiero potem usuwanie komunikatow; kazdy plik przeczytany, caly `git diff` przeczytany hunk po hunku. Zadnej edycji `build.gradle.kts` (wiring testFixtures z 150-27).

### Scripted edit disclosure

1. `wcdrop.py FILE LINE...` (ten sam co w 150-27): rozpakowuje `withClue(MSG) { ... }` zaczynajace sie w podanej linii; ksztalty: jednoliniowe `withClue(..) { stmt }`, blok wieloliniowy z cofnieciem wciecia o 4 spacje, `val x = withClue(..) {\n expr \n}`. Numery linii wskazane recznie z werdyktu per miejsce.
2. `150-28-hand.py`: zamiany tekstu z asercja dokladnie jednego (lub podanej liczby) trafien, dla zamian asercji na matchery (`result.success.shouldBeTrue()` na `result.shouldCompile()`, `(x and FLAG) shouldBe 0` na `x.shouldHaveNoAccessBits(FLAG)` itd.).
3. `150-28-imports.py`: usuwa importy `io.kotest`/ASM, ktorych symbol przestal byc uzywany, dopisuje importy matcherow na posortowanym miejscu (pierwsza wersja usunela dwa importy, ktorych symbol byl nadal uzywany; kompilacja to wylapala i skrypt je przywraca).
Dowody: caly diff przeczytany; kompilacja bez `e:`; wielozbior `w:` nie wiekszy; parytet per przypadek.

## Withclue ledger

Liczby to wywolania `withClue(` (bez importow). Plan podawal 211 wg `git grep -c` (188 wywolan + 23 importy).

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| RuntimeContractGroundTruthTest | 3 | 3 | 0 |
| SealedHierarchyAcceptanceTest | 1 | 1 | 0 |
| SimpleEnumAcceptanceTest | 1 | 1 | 0 |
| SuspendAbiGroundTruthTest | 8 | 6 | 2 |
| SuspendClassMemberRuntimeRoundTripTest | 18 | 15 | 3 |
| SuspendDetectionDifferentialTest | 8 | 7 | 1 |
| SuspendExtensionRuntimeRoundTripTest | 6 | 6 | 0 |
| SuspendOverloadRuntimeRoundTripTest | 29 | 29 | 0 |
| TopLevelAndObjectAcceptanceTest | 0 | 0 | 0 |
| TypeAliasExtractionTest | 4 | 3 | 1 |
| UnsupportedFeatureSkipAcceptanceTest | 2 | 1 | 1 |
| ValueClassAcceptanceTest | 1 | 0 | 1 |
| ValueClassIrProbeTest | 70 | 41 | 29 |
| ValueClassMangledMemberAcceptanceTest | 4 | 3 | 1 |
| ValueClassMemberBridgeAcceptanceTest | 12 | 10 | 2 |
| ValueClassMemberPositionAcceptanceTest | 6 | 6 | 0 |
| VarargIrProbeTest | 3 | 3 | 0 |
| WhenOverSealedAcceptanceTest | 1 | 1 | 0 |
| PluginDeriveEmitChecksTest | 6 | 6 | 0 |
| ArrowEmittedClasspath | 2 | 2 | 0 |
| DefaultGroundTruthSupport | 1 | 1 | 0 |
| DifferentialSupport | 1 | 0 | 1 |
| KModuleNormalizer | 1 | 1 | 0 |

Razem: przed 188, usuniete 146, zachowane 42 (TSV `150-28-withclue-kept.tsv`: 27 dump, 7 loop, 8 reason). Surowe `git grep -c` (liczy tez importy): przed 211, po 53 (= 42 + 11 importow w plikach, ktore nadal wolaja `withClue`).
Miejsca wywolan matcherow w plikach planu: 13 `shouldCompile`, 5 `shouldHavePassed`, 11 `shouldHaveAllAccessBits`, 8 `shouldHaveNoAccessBits`, 5 `shouldHaveValueFor`, 5 `shouldHaveSingleEntryContaining`, 4 `shouldHaveEntryEndingWith`, 2 istniejace `shouldHaveNoEntryContaining`; czesc z nich nie miala wczesniej komunikatu, wiec liczby zastapionych withClue nie podaje.
Pliki bez zadnego `withClue` po przejsciu: 13 (z TopLevelAndObjectAcceptanceTest, ktory go nie mial).

## New matchers

| matcher | sygnatura | miejsca | plik |
|---|---|---|---|
| `haveAllAccessBits`/`shouldHaveAllAccessBits` | `fun Int.shouldHaveAllAccessBits(bits: Int)` | 11 | `testFixtures/.../plugin/testing/AccessBitsMatchers.kt` |
| `haveNoAccessBits`/`shouldHaveNoAccessBits` | `fun Int.shouldHaveNoAccessBits(bits: Int)` | 8 | `AccessBitsMatchers.kt` |
| `shouldHaveValueFor` | `fun <K, V : Any> Map<K, V>.shouldHaveValueFor(key: K): V` (zwraca wartosc, wypisuje wszystkie klucze) | 5 | `testFixtures/.../LookupMatchers.kt` |
| `haveSingleEntryContaining`/`shouldHaveSingleEntryContaining` | `fun List<String>.shouldHaveSingleEntryContaining(needle: String): String` | 5 | `LookupMatchers.kt` |
| `haveEntryEndingWith`/`shouldHaveEntryEndingWith` | `fun List<String>.shouldHaveEntryEndingWith(suffix: String)` | 4 | `LookupMatchers.kt` |
| `havePassed`/`shouldHavePassed` | `fun PluginDeriveFixtureResult.shouldHavePassed()` | 5 | `src/test/.../plugin/fixture/PluginDeriveFixtureMatchers.kt` (typ zyje w src/test) |

Uzyte z poprzednich planow (nie zduplikowane): `shouldCompile` dla `KettleCompilationResult` (src/test/support, 13 miejsc w planie) i dla `ScalaCompileResult` (kettle-tasty-emitter testFixtures, miejsca z `ScalaOracle.compile`), `shouldHaveNoEntryContaining` (2).
Matchery access bits asercjonuja dokladnie fakt zastapionego bloku (`access and bits == bits` / `== 0`; dawne `shouldNotBe 0` na jednym bicie to to samo). Komunikaty wypisuja wartosci w hex.
Klasy testow komunikatow (passing + failing z asercja na tekst przez `shouldThrow<AssertionError>`): `dev.kettle.plugin.testing.AccessBitsMatchersTest`, `dev.kettle.plugin.testing.LookupMatchersTest`, `dev.kettle.plugin.fixture.PluginDeriveFixtureMatchersTest`. `--allow-added-class` tylko dla tych trzech.

### Nie do wydobycia

- Zrzuty `measured constructor-visibility signals:\n$summary` i `measured: $allMembers` w `ValueClassIrProbeTest`: lokalny stan testu (mapa lub lista zbierana w tescie), zachowane jako dump.
- Szesc par `shouldBe` na `ctorImplAccess`/`boxImplAccess`/`initAccess` z dumpem `$summary`: roznorodne operandy, zachowane.
- `val constructorImpl = withClue(...) { ...singleOrNull{}.shouldNotBeNull() }` w petli po klasach: komunikat niesie liste metod (dump), jedno miejsce.

## Dropped: 10 przykladow (kategoria reguly sekcji 8)

1. `"reference compile failed:\n" + result.messages` (5x ValueClassIrProbeTest, SuspendAbi, DefaultGroundTruthSupport) - matcher `shouldCompile` drukuje exit code i `messages`.
2. `"Load consumer failed:\n" + loadCompiled.output` (SuspendOverload) - `shouldCompile` dla `ScalaCompileResult` drukuje wyjscie scalac.
3. `"expected two signed names for '$name'; got: $signed"` (SuspendOverload, 8 podobnych) - `shouldHaveSize` drukuje liste.
4. `"expected facade kettle/sample/SuspendOverloadsKt; classes were: ${classes.keys}"` (SuspendOverload, 3x) - `shouldHaveValueFor` drukuje klucze.
5. `"expected a dao.count() call site; sites were: $sites"` (SuspendClassMember) - `shouldHaveSingleEntryContaining` drukuje wpisy.
6. `"Repo.load unexpectedly static"` (SuspendClassMember) - `shouldHaveNoAccessBits` drukuje wartosc i bit.
7. `"IR oracle must read IrSimpleFunction.isSuspend"` (SuspendDetectionDifferential, 6x) - parafraza `isSuspend.shouldBeTrue()`.
8. `"Meters's real <init> access flags drifted; measured: 0x..."` (ValueClassIrProbe, 10 podobnych) - `shouldBe` drukuje obie wartosci.
9. `positive.failureMessage` (PluginDeriveEmitChecksTest, 5x) - `shouldHavePassed` drukuje `failureMessage`.
10. `"expected no divergence"` (KModuleNormalizer) - `shouldBeEmpty` drukuje elementy.

## Kept: 10 przykladow (pelna lista 42 wierszy: `150-28-withclue-kept.tsv`)

1. `"the suspend ABI must be suspension-point-shape-invariant; v0.8's whole design assumes it"` (SuspendAbiGroundTruthTest:98) - reason.
2. `"measured 2026-09-23: the multifile facade declares only a private ctor and INHERITS the accessor; ..."` (SuspendAbiGroundTruthTest:182) - reason.
3. `"expected Counter.answer real descriptor; measured: ${classes[counter]?.methods}"` (SuspendClassMemberRuntimeRoundTripTest:288) - dump.
4. `"expected $owner.$name$descriptor to resolve on kotlinc's real class hierarchy; site was: $site"` (SuspendClassMemberRuntimeRoundTripTest:400) - loop.
5. `$$"a typealias-only file must still get a $package unit"` (TypeAliasExtractionTest:109) - reason.
6. `"the Kotlin build must not have aborted -- no TASTY was written at all"` (UnsupportedFeatureSkipAcceptanceTest:51) - reason.
7. `"measured constructor-visibility signals:\n$summary"` (ValueClassIrProbeTest:777) - dump.
8. `"compareTo must have a real ACC_BRIDGE compareTo(Ljava/lang/Object;)I; measured: $allMembers"` (ValueClassIrProbeTest:703) - dump.
9. `"class $simpleName diverges between the IR oracle and the metadata path"` (DifferentialSupport:43) - loop (identyfikacja klasy).
10. `"plain(I)I must stay the single, real, unpatched control method; got: ${signatures.sorted()}"` (ValueClassMangledMemberAcceptanceTest:72) - dump.

## Evidence

- Przebieg ograniczony (`scope-tests.py`, 35 klas po stronie before; after + 3 klasy matcherow; `--rerun-tasks --no-daemon --continue`): przed 145 testow (0/0/0), po 157 (0/0/0; 145 + 12 nowych testow komunikatow matcherow); `BUILD SUCCESSFUL` po obu stronach (13m57s i 7m09s); `test-counts.py compare ... --allow-added-class` dla trzech klas matcherow: exit 0.
- Kompilacja `compileTestKotlin` + `compileTestFixturesKotlin`: `BUILD SUCCESSFUL`, `e:` 0, `w:` 11 (to samo co przed zmianami w tych plikach).
- Tokeny `should[A-Z]...`: miejsca z matcherem to zamiany 1:1 plus nowe linie importow; skonwertowane petle wypisane w sekcji Converted loops.
- Baselines: `150-baselines/kettle-compiler-plugin-150-28.{before,after}.{totals,cases}`, `150-28.withclue.{before,after}`.

## Converted loops (150-RULES 12.3)

| miejsce (plik, kontekst) | stary ksztalt | nowy matcher |
|---|---|---|
| SealedHierarchyAcceptanceTest (declaredNames) | `[..].forEach { declared shouldNotContain it }` | `declared shouldNotContainAnyOf listOf(..)` |
| SimpleEnumAcceptanceTest (declaredNames) | `listOf(..).forEach { declared shouldContain it }` | `declared shouldContainAll listOf(..)` |
| RuntimeContractGroundTruthTest `case-class and enum runtime backing...` | `[labels].forEach { split ".", filter owner/name .shouldBeEmpty() }` | `missing.map { "owner.name" } shouldNotContainAnyOf listOf(labels)` |
| RuntimeContractGroundTruthTest `kotlinc already provides...` | `provided.forEach { missing shouldNotContain ref }` | `missing shouldNotContainAnyOf provided` |
| SuspendExtensionRuntimeRoundTripTest (2 petle) | `expectedDescriptors.forEach { host shouldContain entry }` | `host shouldContainAll expectedDescriptors` |
| SuspendClassMemberRuntimeRoundTripTest (`expectedKeys`) | `forEach { verified shouldContain key }` | `verified shouldContainAll expectedKeys` |
| SuspendClassMemberRuntimeRoundTripTest (Counter, UserDao: 2 petle) | `forEach { flags lookup; withClue(..) flag assertion }` | `forAll { flags lookup; shouldHaveNoAccessBits / shouldHaveAllAccessBits }` (klauzula `renderFlags` usunieta; matcher drukuje flagi w hex) |
| SuspendOverloadRuntimeRoundTripTest (`ground truth -- kotlinc host descriptors`) | `for (nameDesc in [..]) { facade.methods shouldContainKey nameDesc }` | `facade.methods.keys shouldContainAll listOf(..)` |
| ValueClassMemberBridgeAcceptanceTest (3 petle) | `forEach { shouldContainKey; getValue.shouldBeFalse() }` x2, `forEach { shouldNotContainKey }` | `forAll { .. }` x2, `originalMethods.keys shouldNotContainAnyOf DURATION_BRIDGE_SIGNATURES` |
| PluginDeriveEmitChecksTest (2 petle: odrzucone jvmTarget/kotlincArgs, zly expectWarningCount) | `for (x in [..]) { shouldThrow<..> { parse } }` | `[..].forAll { x -> shouldThrow<..> { parse } }` |
| ValueClassIrProbeTest (3 petle equals/hashCode/toString) | `for (m in listOf(..)) { assertion + withClue }` | `listOf(..).forAll { m -> ... }` (klauzule z zrzutem `measured: ...` zachowane jako dump) |

Asercje i zbiory elementow bez zmian; zadna petla nie dotyczyla kolekcji, ktorej niepustosc test zakladal (listy sa literalami).

### Loop-kept (petle zostawione)

- SuspendClassMemberRuntimeRoundTripTest `sites.forEach`: cialo rozgalezia sie na elemencie (`if (name in fixtureMemberNames)`), klauzula loop zachowana.
- SuspendOverloadRuntimeRoundTripTest `for (name in [load,tally,fetch])`, `for (name in [get,describe])`, `for ([label, module] in ..)`: cialo wola inspektor/ekstraktor na elemencie, asercje sa produktem ubocznym.
- ValueClassIrProbeTest `for ((internalName, expected) in expectedUnderlying)` i `for (name in PubId..)`: czytanie jara/klas i zbieranie map przed asercjami.
- ValueClassMemberBridgeAcceptanceTest `for (name in [Duration.class, ...])`, SuspendDetectionDifferentialTest, DifferentialSupport: rekursja/stan, nie asercje.

## Residual grep

Zakres planu to tylko `withClue`; brak wywolan asercji JUnit w plikach planu.

## Deferred: foreign-dirty

Brak: w chwili commitu zadna sciezka planu nie byla brudna w drzewie glownym.

## Deviations

1. Liczba wywolan `withClue` przy starcie: 188, nie 211 (211 liczyl tez 23 linie importow; HEAD 2303f6d1).
2. `RuntimeContractGroundTruthTest`: usuniety lokalny `val message` (zrzut expected/actual) razem z `withClue(message)`; `shouldBe` na listach drukuje obie strony, a nic wiecej nie uzywalo zmiennej.
3. Matcher `shouldHavePassed` lezy w src/test (typ `PluginDeriveFixtureResult` jest w src/test), nie w testFixtures.
4. W `ValueClassIrProbeTest` usunieta martwa zmienna `warningsText` po zamianie na `shouldHaveNoEntryContaining`.

## Unverified

- Nie wyrenderowano komunikatow niepowodzenia zachowanych `withClue`.
- Nie uruchomiono zestawow per-linia (`testKt19`..`testKt24`); klasy planu pracuja tez tam, sprawdza je CI.
- Nie sprawdzono inspekcji IDE.
