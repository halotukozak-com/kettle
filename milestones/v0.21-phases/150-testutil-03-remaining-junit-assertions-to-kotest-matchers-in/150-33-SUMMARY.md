---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 33
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-gradle-plugin, kettle-consumer, kettle-consumer-support, kettle-util]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 33: przyciecie withClue w kettle-gradle-plugin, kettle-consumer i kettle-util, matchery BuildResult/TaskOutcome

Z 47 plikow testowych zniknelo 183 z 323 wywolan `withClue` (323 -> 140): czesc przez nowe matchery, czesc przez petle zamienione na inspektory
(regula 12.3), reszta to zwykle usuniecia wg sekcji 8. `DeepRecursiveTest` nie uzywa juz JUnit `assertTrue`/`assertFalse`. Parytet przebiegu
ograniczonego do klas planu jest identyczny przed i po, ALE w `kettle-gradle-plugin` 53 z 71 przypadkow pada tak samo przed i po z powodu HTTP 429
z Maven Central (patrz "Co nie zostalo zweryfikowane"): parytet tego modulu obejmuje tylko 15 przechodzacych i 3 pominiete przypadki.

## What changed

### Okablowanie i nowe matchery (testFixtures)

Wszystkie zmiany w `*.gradle.kts` to wylacznie wstawki (`git diff -- '*.kts' | grep -c '^-[^-]'` = 0).

- `kettle-gradle-plugin/build.gradle.kts`: plugin `java-test-fixtures`, `testImplementation(testFixtures(project(":kettle-consumer-support")))`,
  `testFixturesApi(libs.kotest.assertions.core)`, `testFixturesApi(gradleTestKit())`, dwie linie `skip()` (jak w pozostalych modulach z testFixtures).
- `kettle-consumer-support/build.gradle.kts`: `java-test-fixtures`, `testFixturesApi(libs.kotest.assertions.core)`, dwie linie `skip()`.
- `kettle-consumer/build.gradle.kts`: tylko `testImplementation(testFixtures(project(":kettle-consumer-support")))`.

Nowe matchery (kazdy z wlasna klasa testowa, ktora pada na przypadku negatywnym przez `shouldThrow<AssertionError>`):

| Matcher | Plik | Uzycia w plikach planu |
| --- | --- | --- |
| `BuildResult.shouldHaveSucceeded(path)` / `shouldBeUpToDate(path)` / `shouldHaveFailedAt(path)` / `shouldHaveTaskOutcome(path, outcome)` (`haveTaskOutcome`) | `kettle-gradle-plugin/src/testFixtures/.../dev/kettle/gradle/testing/BuildResultMatchers.kt` | 28 `shouldHaveSucceeded`, 2 `shouldBeUpToDate`; `shouldHaveFailedAt` i `shouldHaveTaskOutcome` bez uzyc w tym planie (matcher obowiazkowy wg planu, pokryty wlasnym testem) |
| `List<String>.shouldNotLeakToolEntry(denied, scope)` (`haveNoToolLeak`) | `.../gradle/testing/ToolLeakMatchers.kt` | 10 (7 plikow spike) |
| `File.shouldBeKotlinRuntimeJar()` / `shouldNotBeKotlinRuntimeJar()` | `kettle-consumer-support/src/testFixtures/.../consumer/support/testing/KotlinJarMatchers.kt` | 7 + 5 |
| `ByteArray.shouldCarryTastyAttribute()` / `shouldNotCarryTastyAttribute()` / `shouldContainTastyUuid(uuid)` | `.../consumer/support/testing/TastyAttributeMatchers.kt` | 9 / 2 / 4 |

Komunikat `shouldHaveSucceeded`: `task <path> should have outcome SUCCESS but was X|was absent from the build` plus caly `build output:`, wiec
`withClue(result.output) { result.task(...)?.outcome shouldBe ... }` (28+2 miejsca) przestalo byc potrzebne.

Klasy testowe nowych matcherow (przekazane do `--allow-added-class`): `dev.kettle.gradle.testing.BuildResultMatchersTest`,
`dev.kettle.gradle.testing.ToolLeakMatchersTest`, `dev.kettle.consumer.support.testing.KotlinJarMatchersTest`,
`dev.kettle.consumer.support.testing.TastyAttributeMatchersTest`.

### DeepRecursiveTest

6 asercji `assertTrue(isEven2(DEPTH, "x"))` itd. -> `isEven2(DEPTH, "x").shouldBeTrue()` / `shouldBeFalse()`; importy `org.junit.jupiter.api.Assertions.*` zastapione
`io.kotest.matchers.booleans.*`. Zostaje `org.junit.jupiter.api.Test`.

### Petle (regula 12.3) zamienione w tym samym przebiegu

| plik:linia (po zmianie) | stary ksztalt | nowy matcher |
| --- | --- | --- |
| `kettle-consumer-support/.../KettleDoctorReportTest.kt:125` | `for (entry in entries) { decision ...; cacheStatus ... }` | `entries.forAll { ... }` |
| `.../KettleDoctorReportTest.kt:171` | `for (row in lines.drop(1)) row shouldMatch rowPattern` | `lines.drop(1).forAll { it shouldMatch rowPattern }` |
| `kettle-consumer/.../DeterministicAssemblyTest.kt:109` | `for (tastyName in tastyEntries) {...}` + `withClue(tastyName)` | `tastyEntries.forAll { tastyName -> ... }` (clue o przyczynie "3.8.4-only bare-.tasty trap" zostaje) |
| `.../MultiReleaseJarSupportTest.kt:185` | petla po tabeli `"base"/"versioned" to bytes` z `withClue(label)` | dwie bezposrednie asercje `Files.readAllBytes(...).shouldContainTastyUuid(wantUuid)` |
| `kettle-gradle-plugin/.../KettleDoctorGradleTest.kt:92` | `for (rawLine in rows) ... shouldMatch rowPattern` + clue | `rows.map { substring }.forAll { it shouldMatch rowPattern }` |
| `.../KettleKmpGroundTruthDualTargetTest.kt:219` i `:273` | `for (task in ...) { withClue("non-jvm compile task $task ...") { args shouldNotContain } }` | `compileKotlinTaskPaths(result).filter {...}.forAll { task -> ... }` |
| `.../spike/KettleDoctorCrossToolTest.kt:146-167` | dwie petle po mapie etykieta->wiersz (5 clue dla cache MISS/HIT, 2 dla stdlib) | porownanie map: `fixtureRows.mapValues { decisionOf(it) } shouldBe fixtureRows.mapValues { "WOULD_SUBSTITUTE" }`, `...mapValues { cacheOf } shouldBe mapOf("gradle" to "TOOL_MANAGED", ...)`, analogicznie dla stdlib; jeden clue-zrzut wierszy na zakres |
| `.../KettleDoctorCrossToolTest.kt:226-227` | `for (scope in ...) { singleOrNull; withClue; (header != null).shouldBeTrue() }` | `["compile","runtime"].forAll { scope -> run.headers.count {...} shouldBe 1 }` + `run.headers.forAll { it shouldContain "tool=..." }` |
| `.../KettleDoctorCrossToolTest.kt:234` | `for (row in run.rows) withClue(...) { row shouldMatch rowPattern }` | `run.rows.forAll { it shouldMatch rowPattern }` |
| `.../MillPluginSubstitutionTest.kt:95-96` | `compileStdlib.forEach { it shouldNotContain ".dest" }` (x2) | `forAll { it shouldNotContain ".dest" }` |
| `.../MillPluginSubstitutionTest.kt:207` | `for (denied in TOOL_LEAK_DENYLIST)` | `TOOL_LEAK_DENYLIST.forAll { denied -> hits.shouldNotLeakToolEntry(...) }` |
| `.../SbtPluginSubstitutionTest.kt:228,231` | `forEach` po wpisach stdlib z clue + petla po denylist | `kotlinStdlibEntries.forAll { sha256 shouldBe ... }` (jeden clue-przyczyna), `TOOL_LEAK_DENYLIST.forAll` |
| `.../SbtToolClasspathIsolationProbeTest.kt:73` | `for (denied in TOOL_LEAK_DENYLIST)` | `TOOL_LEAK_DENYLIST.forAll { ... }` |
| `.../ScalaCliExportMillTest.kt:211,213` | `forEach` stdlib + petla denylist | jak wyzej |
| `.../ScalaCliExportSbtTest.kt:224,226` | `forEach` stdlib + petla denylist | jak wyzej |
| `.../MillPluginPurityTest.kt:352` | `for (token in kettlePluginSettingTokens) withClue(...) { shouldNotContain }` | `kettlePluginSettingTokens.forAll { buildMillOnDisk.lowercase() shouldNotContain it.lowercase() }` |
| `.../SbtPluginPurityTest.kt:278` | `for (token in kettlePluginSettingTokens) shouldNotContain token` | `kettlePluginSettingTokens.forAll { ... shouldNotContain it }` |

Petle zostawione (`loop-kept`), z powodu:

- `KettleDoctorGradleTest` petla po `["compile","runtime"]` (mieszane asercje, `single {}` per zakres, clue-zrzuty), `KettleDoctorCrossToolTest:137` (petla po zakresach, wewnatrz porownania map z clue-zrzutem).
- `KettleKmpGroundTruthTest:123` i `KettleKmpGroundTruthDualTargetTest:346`: `compareStructure(...)` zwraca `detail`, ktory jest zrzutem dla clue danego elementu.
- `MillPluginPurityTest:150`, `SbtPluginPurityTest:79`: clue buduje liste linii trafien per token (zrzut zalezny od elementu).
- `MillPluginArrowValidationTest:310,323`, `SbtPluginArrowValidationTest:307,319`, `MillPluginHostileNeighborTest:112`, `SbtPluginHostileNeighborTest:141`, `SbtHostileNeighborProbeTest:137`, `MillPluginPurityTest:90`, `SbtPluginPurityTest:101`: petla ustawia flagi / akumuluje `fail(...)`/`leakFindings` (asercja jest produktem ubocznym).
- `PerUnitEmissionRobustnessTest:113,189`, `PermittedSubclassesDisagreementTest:66`, `SealedRefusalTest:69`, `KotlinJarClassifierTest:29`, `StdlibPassThroughTest:119,140`, `KettleDoctorReportTest:195`, pomocnicze petle zapisu zip/jar: efekt uboczny na element, bez clue.
- Wszystkie `forEach { appendLine(...) }` (budowanie dowodow) to nie asercje.

### Ledger withClue (przed -> po)

Razem 323 -> 140 (`grep -o 'withClue('` na 47 plikach; liczone wywolania, nie `git grep -c`).

Zmienione (plik przed->po): DerivedJarCache 1->0, KettleDoctorReport 3->0, KotlinJarClassifier 2->0, DerivedJarAssembler 2->0, DeterministicAssembly 5->1, MultiReleaseJarSupport 8->0, PerUnitEmissionRobustness 7->0, PermittedSubclassesDisagreement 9->2, SealedRefusal 14->5, SignedJarHygiene 5->0, ArrowTransformAcceptance 6->2, ConsumerTransformAcceptance 5->3, ConsumerTransformCaching 14->7, ConsumerTransformSanityProbe 3->1, ConsumerTransformSubstitutionControl 3->2, ConsumerTransformVerification 2->0, KettleDoctorGradle 11->5, KettleGradlePluginFunctional 9->2, KettleGradlePlugin 3->2, KettleKmpGroundTruthDualTarget 14->2, KettleKmpGroundTruth 9->2, ScalaConsumerDependency 12->5, StdlibPassThrough 11->3, ConsumerToolClasspathResolver 3->1, KettleDoctorCrossTool 20->4, MillClasspathOverrideProbe 2->1, MillPluginArrowValidation 12->8, MillPluginPurity 16->15, MillPluginSubstitution 12->6, SbtHostileNeighborProbe 3->2, SbtPluginArrowValidation 9->7, SbtPluginHostileNeighbor 4->3, SbtPluginPurity 12->9, SbtPluginSubstitution 7->4, SbtToolClasspathIsolationProbe 8->3, SbtZincRecompileSetProbe 3->1, ScalaCliExportMill 12->5, ScalaCliExportSbt 14->6, ShadowMavenRepoProbe 6->5, SpikeHarnessSmoke 6->0.
Bez zmian (przyczyny/zrzuty): MillBspExportProbe, MillPluginCacheNoOp, MillPluginHostileNeighbor, SbtBspExportProbe, SbtMajorVersionSplitProbe, SbtPluginCacheNoOp, DeepRecursive.

Dokladne liczby per plik: `150-baselines/150-33.withclue.before` / `.after`. Pozostale clue (140) z kategoria (heurystyka skryptu: `loop` = wewnatrz
`for (`/`forEach`, `dump` = clue zawiera wartosc/output, reszta `reason`): 105 dump, 23 reason, 12 loop; wiersze w `150-33-withclue-kept.tsv`
(`plik:linia<TAB>tekst<TAB>kategoria`; kategoria jest przyblizona, kilka "dump" to w rzeczywistosci przyczyny, np. `MILL-03 executed-output bar failed -- see committed evidence`).

### 10 przykladow usunietych

1. `withClue("[$label/$scope] fixture row is not WOULD_SUBSTITUTE: $row")` (KettleDoctorCrossToolTest) -> porownanie map z etykietami.
2. `withClue("kotlin-stdlib entry on compileClasspath is under a .dest dir -- ...: $it") { it shouldNotContain ".dest" }` (MillPluginSubstitutionTest): matcher pokazuje wartosc.
3. `withClue("hostile.sbt was not written to $hostileSbt") { hostileSbt.shouldExist() }` (SbtPluginHostileNeighborTest): `shouldExist` drukuje sciezke.
4. `withClue("exported build.mill missing") { exportDir.resolve("build.mill").shouldExist() }` (ScalaCliExportMillTest).
5. `withClue("expected 'KETTLE-MILL-RUN=8' in the forked run output ...") { output shouldContain "KETTLE-MILL-RUN=8" }`: oczekiwany ciag jest juz w komunikacie `shouldContain`.
6. `withClue("gradle kettleDoctor did not succeed\n" + output) { task(...)?.outcome shouldBe SUCCESS }` -> `gradleResult.shouldHaveSucceeded(":kettleDoctor")`.
7. `withClue("expected a x.y.z version string in mill --version output") { output shouldContain Regex(...) }` (SpikeHarnessSmokeTest).
8. `withClue("TOOL_LEAK_DENYLIST entry '$denied' leaked onto the classpath: $hits") { hits shouldHaveSize 0 }` (7 plikow spike) -> `hits.shouldNotLeakToolEntry(denied, scope)`.
9. `withClue("a bogus sbt command must NOT be reported as success") { result.succeeded.shouldBeFalse() }`: nazwa asercji mowi to samo.
10. `withClue("the warm run's resolved foo-1.0.jar sha256 matches NEITHER source jar") { hashAfter shouldBeIn listOf(...) }` (ShadowMavenRepoProbeTest).

### 10 przykladow zachowanych

1. dump: `"expected exactly one Shape refusal, got: ${mapped.unsupported}"` (PermittedSubclassesDisagreementTest:126).
2. dump: `"the transform re-ran on an unchanged second build:\n${second.output}"` (ConsumerTransformCachingTest; 7 takich).
3. dump: `"expected at least one kettle-doctor row in output:\n$output"` (KettleDoctorGradleTest:89).
4. dump: `"ApiJvm\$package declared names were: $names"` (KettleKmpGroundTruthTest:132).
5. dump: `"expected exactly one *-kettle-derived.jar on the resolved runtimeClasspath, found: $files"` (ConsumerTransformAcceptanceTest:77).
6. reason: `"all wiring must be per-compilation; apply() must not register tasks"` (KettleGradlePluginTest:60).
7. reason: `"... neither the original nor the derived jar appeared anywhere -- the measurement itself is broken, not a NO-GO finding"` (Mill/SbtBspExportProbeTest).
8. reason: `"fixture jar missing from Compile/fullClasspath -- 0 TOOL_LEAK_DENYLIST hits would be vacuous, not isolation"` (SbtToolClasspathIsolationProbeTest:78).
9. reason: `"kotlin-stdlib entries must be byte-identical to the probe jar -- KotlinJarClassifier.isKotlinRuntimeJar must pass them through unchanged"` (3 pliki; jeden clue na `forAll`).
10. loop: `"$className has no TASTY attribute -- would arm the 3.8.4-only bare-.tasty trap"` (DeterministicAssemblyTest:115) oraz `detail` w petli `compareStructure` (KettleKmpGroundTruthDualTargetTest:350).

Pelna lista: `150-33-withclue-kept.tsv` (140 wierszy = liczba wywolan `withClue(` po zmianie).

## Verification

- `compileTestKotlin` + `compileTestFixturesKotlin` czterech modulow: BUILD SUCCESSFUL, 0 linii `e:`. W ostatnim przebiegu 16 linii `w:`, wszystkie to
  `Unused return value of 'publishJar'/'writeShadowRepoProbe'/'writeIsolationProbe'` w `ShadowMavenRepoProbeTest`/`SpikeHarnessSmokeTest` (nietkniete wywolania, nie z tego planu).
- Przebieg ograniczony do klas planu (`scope-tests.py`, `--rerun-tasks`, `--continue`), before w odlaczonym worktree HEAD `49d0ffbd`, after w osobnym worktree
  z moimi zmianami; `test-counts.py compare`:
  - kettle-util: 2/0/0/0 = 2/0/0/0, rc=0.
  - kettle-consumer: 37/0/0/0 = 37/0/0/0, rc=0.
  - kettle-consumer-support: 29 -> 40 (`--allow-added-class` KotlinJarMatchersTest, TastyAttributeMatchersTest, +11), rc=0.
  - kettle-gradle-plugin: 71 -> 79 (`--allow-added-class` BuildResultMatchersTest, ToolLeakMatchersTest, +8), 53 failures w obu, 3 skipped w obu, rc=0.
- Snapshoty: `150-baselines/<modul>-150-33.{before,after}.{cases,totals}`.

## Deviations from Plan

1. **[Rule 3] Matchery TASTY w `kettle-consumer-support`, nie w `kettle-consumer`.** Plan zakladal matchery `ByteArray` obok testow `kettle-consumer`, ale testFixtures
   `kettle-consumer` nie istnieje, a `DerivedJarAssemblerTest`, `DeterministicAssemblyTest` i `MultiReleaseJarSupportTest` potrzebuja tego samego helpera co spike-testy
   `kettle-gradle-plugin`. Matchery lezą w `kettle-consumer-support/src/testFixtures` i sa wpiete do `kettle-consumer` i `kettle-gradle-plugin` (`testImplementation(testFixtures(...))`).
2. **[Rule 3] Dodane `java-test-fixtures` do `kettle-gradle-plugin` i `kettle-consumer-support`** (wstawki + `skip()`), bo oba nie mialy testFixtures; konieczne dla matcherow.
3. **Regula 12.3** (commit 02a1fa62 nadeszla w trakcie planu): petle asercyjne zamienione w tym samym przebiegu, tabela wyzej.
4. Zmiany kodu robione skryptami (`ed33.py` + `e1..e8.py`: dokladna podmiana unikalnych fragmentow, unwrap `withClue`, sortowane importy); caly `git diff` przeczytany.
5. `DerivedJarAssemblerTest` i `MultiReleaseJarSupportTest`: lokalny helper `hasTasty` zastapiony matcherami `shouldCarryTastyAttribute`/`shouldNotCarryTastyAttribute`.

## Co nie zostalo zweryfikowane

- **Parytet `kettle-gradle-plugin` jest w duzej mierze pusty**: Maven Central zwraca HTTP 429 (139 trafien w logu before, 140 w after; 48 `Could not GET ...kotlin-gradle-plugin`,
  41 `Could not HEAD ...kotlin-stdlib`, 16 `could not retrieve sbt 1.x`). 53 z 71 przypadkow pada identycznie przed i po (przyczyna sieciowa, nie z asercji),
  wiec zmiany asercji w testach funkcjonalnych Gradle/sbt/Mill (m.in. `shouldHaveSucceeded`, `shouldNotLeakToolEntry`, mapy w `KettleDoctorCrossToolTest`, `forAll` w
  `KettleKmpGroundTruthDualTargetTest`, `KettleDoctorGradleTest`) sa potwierdzone tylko kompilacja i przegladem diffa, nie wykonaniem. Wykonane i zgodne:
  KettleGradlePluginTest (5), StdlibPassThroughTest (5), ConsumerToolClasspathResolverTest (1), ShadowMavenRepoProbeTest (1), SpikeHarnessSmokeTest (3) + 8 nowych testow matcherow.
- Rola `shouldHaveFailedAt`/`shouldHaveTaskOutcome` w plikach planu: brak uzyc poza wlasnym testem matchera.

## Residual JUnit assertions

`grep -rn "assertTrue\|assertFalse\|assertEquals\|assertNotNull"` w 47 plikach planu: 0 trafien. `kettle-util/.../DeepRecursiveTest.kt` zmigrowany (jedyny plik z JUnit-owymi
asercjami w zakresie); `QualifiedNameTest.kt` nalezy do 150-22.

## Deferred / foreign-dirty

Brak (drzewo glowne bez zmian w sciezkach planu; od startu worktree na master doszly wylacznie commity 150-28/150-29/150-30/150-35 w innych plikach, brak przeciec nazw plikow z `comm`).
