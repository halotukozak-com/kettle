---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 29
subsystem: testing
tags: [kotest, withClue, matchers, testFixtures, kettle-testkit]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 29: przyciecie withClue w kettle-testkit (czesc 1), okablowanie testFixtures

Z 35 plikow testowych zniknelo 139 ze 194 wywolan `withClue` (czesc uczynily zbednymi cztery nowe rodziny matcherow w testFixtures `kettle-testkit`, reszta to
zwykle usuniecia wg sekcji 8); zostalo 55 (26 zrzutow, 19 przyczyn, 10 identyfikacji elementu petli). Modul `kettle-testkit` dostal `testFixtures`
(okablowanie robi ten plan; kolejne plany modulu tylko z niego korzystaja). Przebieg ograniczony do klas planu jest identyczny przed i po, plus 20 nowych
przypadkow w 4 nowych klasach testow matcherow.

## What changed

- `kettle-testkit/build.gradle.kts`: wylacznie wstawki (plugin `java-test-fixtures`, `testFixturesApi(libs.kotest.assertions.core)`,
  `testFixturesApi(libs.asm.tree)` pod matchery na `ClassNode`, dwie linie `skip()` jak w kettle-model). `git diff -- kettle-testkit/build.gradle.kts | grep -c '^-[^-]'` = 0.
  Opcje kompilatora (`-Xcollection-literals`, `-Xcompanion-blocks-and-extensions`, `-Xreturn-value-checker=full`) siedza w bloku `kotlin { compilerOptions }`
  i obejmuja tez testFixtures; modul nie ma power-assert ani petli `impl`. Kolejnosc pracy: wiring, kompilacja `compileTestFixturesKotlin` + `compileTestKotlin`,
  mining, dopiero potem usuwanie komunikatow. testFixtures widza typy `main` (`ScalaCompileResult`, `MemberRef`) bez dodatkowej zaleznosci projektowej.
- Nowe pliki testFixtures w `kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/`: `JarHygieneMatchers.kt`, `ScalaCompileMatchers.kt`,
  `ClassNodeMatchers.kt`, `PackageFacadeMatchers.kt`. Nowe klasy testow komunikatow w `src/test/kotlin/dev/kettle/testkit/testing/`.
- 35 plikow testowych: usuniete wrappery `withClue`, wcieciea i importy, ktore z tego wynikaja; 60 miejsc zamienionych na matcher (patrz nizej).
- Zadnej metody testowej nie usunieto ani nie przemianowano. Liczba tokenow `shouldXxx` (poza `import`) jest identyczna w 25/35 plikow; w 10 plikach hygiene
  (ArrowGlue, Core, DataEnumSealed, ExtContext, Mrjar, NestedClassifier, Reach, Signed, Skew, Toy) rozni sie o -1, bo dwie linie
  `text shouldNotContain "TASTY"` / `"dev/kettle"` stalyby sie jednym wywolaniem `shouldBeFreeOfKettleMarkers` (matcher sprawdza oba fakty).

### Scripted edit disclosure

Trzy skrypty python poza repo (scratchpad): `150-29-unwrap.py` zdejmuje wskazane numerem linii wywolanie `withClue` (trzy ksztalty: jednoliniowe
`withClue(...) { stmt }` na `stmt`, blok wieloliniowy z cofnieciem wciecia o 4 spacje, `val x = withClue(...) { expr }` na `val x = expr`); numery linii to
reczna decyzja per miejsce (139 miejsc). `150-29-matchers.py` robi dokladne zamiany tekstu `stmt` -> wywolanie matchera z asercja liczby trafien (kazda zamiana
ma oczekiwana liczbe wystapien i przerywa przy niezgodnosci) oraz poprawia importy (usuwa tylko te, ktore na HEAD byly uzywane, a po edycji nie sa; dodaje importy
matcherow); `150-29-sortimports.py` sortuje importy w kolejnosci ktlint, tylko w plikach, ktore ja mialy na HEAD (Signed, A1, Companion poprawione recznie).
Caly `git diff` (35 plikow testowych + build) przeczytany hunk po hunku. Dowod: kompilacja bez `e:`, parytet per przypadek, zgodnosc liczby tokenow.

## Withclue ledger

Liczby to wywolania `withClue(` (bez linii `import`). Przed 194, po 55. `git grep -c withClue` liczy tez importy: przed 229 (194 + 35), po 70 (55 + 15).

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| ActualTypeAliasFixtureHygieneTest | 8 | 8 | 0 |
| ArrowGlueFixtureHygieneTest | 4 | 4 | 0 |
| ConsumerJarOracleKotlinStdlibJarTest | 2 | 0 | 2 |
| ConsumerJarOracleSmokeTest | 2 | 1 | 1 |
| CoreFixtureHygieneTest | 1 | 1 | 0 |
| DataEnumSealedFixtureHygieneTest | 14 | 14 | 0 |
| ExtContextFixtureHygieneTest | 4 | 4 | 0 |
| MrjarFixtureHygieneTest | 2 | 2 | 0 |
| NativeScalaRuntimeShapeTest | 4 | 3 | 1 |
| NestedClassifierFixtureHygieneTest | 4 | 4 | 0 |
| ReachFixtureHygieneTest | 3 | 3 | 0 |
| RealCompilerRoundTripTest | 4 | 4 | 0 |
| ScalaOracleSmokeTest | 5 | 5 | 0 |
| ScalaVersionsTest | 7 | 1 | 6 |
| SignedFixtureHygieneTest | 6 | 6 | 0 |
| SkewFixtureHygieneTest | 12 | 4 | 8 |
| TastyQueryReadBackTest | 1 | 1 | 0 |
| ToyFixtureHygieneTest | 2 | 2 | 0 |
| A1FixtureProofTest | 9 | 6 | 3 |
| ActualTypeAliasConsumerProofTest | 2 | 1 | 1 |
| AllLibrariesCollisionTest | 4 | 4 | 0 |
| ArrowConsumerProofTest | 17 | 9 | 8 |
| ArrowFxCoroutinesRealLibraryConsumerProofTest | 1 | 1 | 0 |
| AtomicfuRealLibraryConsumerProofTest | 2 | 0 | 2 |
| CliktRealLibraryConsumerProofTest | 3 | 2 | 1 |
| CollectionsLoggingHtmlKoinCollisionTest | 3 | 3 | 0 |
| Community2AllEightCollisionTest | 6 | 6 | 0 |
| CompanionFixtureTest | 23 | 14 | 9 |
| ConsumerJarProofTest | 11 | 4 | 7 |
| ContextReceiverTypesMeasurementTest | 3 | 3 | 0 |
| CoroutinesDatetimeCollisionTest | 3 | 3 | 0 |
| CorruptedClassfileFixtureTest | 5 | 1 | 4 |
| DataEnumSealedProofTest | 1 | 1 | 0 |
| DataObjectFixtureTest | 6 | 5 | 1 |
| DefaultBridgeFixtureTest | 10 | 9 | 1 |

Razem: przed 194, usuniete 139, zachowane 55 = 26 dump + 19 reason + 10 loop (TSV `150-29-withclue-kept.tsv`, 55 wierszy = liczba wywolan po; `git grep -c` daje 70 razem z 15 importami).
Z 139 usunietych: czesc uczyniona zbednymi przez matchery (60 miejsc zamienionych na matcher, patrz "New matchers"; nie kazde mialo wlasne `withClue`, bo kilka asercji dzielilo jeden wrapper), reszta to zwykle usuniecia wg sekcji 8 (parafraza asercji, nazwa testu lub matchera mowi to samo, kolekcja/tekst, ktory Kotest i tak drukuje).
Klucz decyzji: komunikaty `"X must be Y"` nad `x shouldBe y`, `"no .class entries found"` nad `shouldNotBeEmpty()`, `"concatenation of each library's ..."` (4 miejsca, opisuje
oczekiwana wartosc, ktora diff i tak pokazuje), `"expected -Werror compile to succeed\n\n${result.output}"` (zrzut przejmuje matcher kompilacji) sa usuwane;
zostaja przyczyny (np. "it is the documented pre-SIP-54 LTS version"), zrzuty wartosci, ktorych asercja nie pokazuje (`methods=$signalCompanionMethods`,
wersja Scali, lista sekcji TASTY), i identyfikacja elementu petli (`$label`, `$term`, `$getter`).

## New matchers

Pliki w `kettle-testkit/src/testFixtures/kotlin/dev/kettle/testkit/testing/`, pakiet `dev.kettle.testkit.testing`.

| matcher | sygnatura | miejsca zastapione | plik |
|---|---|---|---|
| unsigned jar | `fun Collection<String>.shouldBeUnsignedJar(): Collection<String>` (+ `beUnsignedJar()`) | 6 (ArrowGlue, DataEnumSealed, ExtContext, NestedClassifier, Reach, Skew) | `JarHygieneMatchers.kt` |
| single-release jar | `fun Collection<String>.shouldBeSingleReleaseJar(): Collection<String>` (+ `beSingleReleaseJar()`) | 6 (te same pliki) | `JarHygieneMatchers.kt` |
| bez znacznikow Kettle | `fun String.shouldBeFreeOfKettleMarkers(entryName: String): String` (+ `beFreeOfKettleMarkers(entryName)`) | 10 (ArrowGlue, Core, DataEnumSealed, ExtContext, Mrjar, NestedClassifier, Reach, Signed, Skew, Toy) | `JarHygieneMatchers.kt` |
| kompilacja Scali | `fun ScalaCompileResult.shouldCompile()` / `shouldNotCompile()` (+ `compileSuccessfully()`) | 24 (RealCompilerRoundTrip 4, ScalaOracleSmoke 2, ConsumerJarOracleSmoke 1, A1 2 shouldCompile, ActualTypeAliasConsumer 1, AllLibraries 1, CollectionsLogging 1, Community2 1, Companion 3, ConsumerJarProof 3, Coroutines 1, DataEnumSealedProof 1, DataObject 1, DefaultBridge 2) | `ScalaCompileMatchers.kt` |
| ClassNode abstrakcyjny | `fun ClassNode.shouldBeAbstract()` / `shouldNotBeAbstract()` (+ `beAbstractClass()`) | 5 (DataEnumSealedFixtureHygieneTest) | `ClassNodeMatchers.kt` |
| SourceFile | `infix fun ClassNode.shouldHaveSourceFile(expected: String)` (+ `haveSourceFile(expected)`) | 5 (DataEnumSealedFixtureHygieneTest) | `ClassNodeMatchers.kt` |
| fasada pakietowa | `fun <C : Collection<MemberRef>> C.shouldAllResolveToPackageFacade(): C` (+ `resolveToPackageFacade()`) | 4 (ArrowConsumerProofTest) | `PackageFacadeMatchers.kt` |

Razem 60 miejsc w plikach planu zamienionych na matcher. Kazdy matcher twierdzi co najmniej tyle faktow, co blok, ktory zastepuje (`shouldBeFreeOfKettleMarkers`: oba znaczniki naraz;
`shouldAllResolveToPackageFacade` przechodzi na pustej kolekcji jak `forAll`, wiec `shouldNotBeEmpty()` zostalo tam, gdzie bylo). Komunikaty bledu nazywaja klase/wpis/jar
i wypisuja przeszkadzajace elementy, wiec zastepuja usuniete `withClue`.

Klasy testow komunikatow (FQCN, przekazane do `--allow-added-class`): `dev.kettle.testkit.testing.JarHygieneMatchersTest` (7),
`dev.kettle.testkit.testing.ScalaCompileMatchersTest` (4), `dev.kettle.testkit.testing.ClassNodeMatchersTest` (6), `dev.kettle.testkit.testing.PackageFacadeMatchersTest` (3). Kazdy
matcher ma przypadek przechodzacy i przypadek nieprzechodzacy z asercja na wyrenderowany tekst bledu.

### Not extractable

- `withClue("<label> ...") { ... }` w `SkewFixtureHygieneTest` (5 miejsc petli): label to stan testu, a matcher nie zna petli; zostaja jako loop, z matcherem w srodku dla dwoch.
- `value shouldBe <expected> + wersja Scali` w `ArrowConsumerProofTest` (7 miejsc): rozne oczekiwane wartosci, wspolna jest tylko wersja Scali; matcher dalby wiecej parametrow niz asercji.
- Sekwencje `methods=$...Methods` w `CompanionFixtureTest` (3): rozne klasy i oczekiwania, 3 miejsca w jednym pliku bez wspolnego ksztaltu poza dump.
- `(access and ACC_STATIC) shouldNotBe 0` (`DataObjectFixtureTest`, `CompanionFixtureTest`, na `FieldNode`): 2 miejsca, poza progiem trzech.

## Examples

10 usunietych (tekst, powod, kategoria reguly sekcji 8):
1. `"the expect class AtomicRef must produce NO JVM class of its own"` (ActualTypeAliasFixtureHygieneTest) - parafraza `shouldBeEmpty()` nad `names.filter { startsWith("...AtomicRef") }`.
2. `"jar must be unsigned"` / `"jar must be single-release"` (6 plikow) - zastapione matcherami `shouldBeUnsignedJar` / `shouldBeSingleReleaseJar`, ktore nazywaja wpisy.
3. `entryName` (clue petli, 10 miejsc) - przeniesiony do `shouldBeFreeOfKettleMarkers(entryName)`; komunikat bledu nazywa wpis.
4. `"Shape.class must carry ACC_ABSTRACT"` (DataEnumSealedFixtureHygieneTest, 5 miejsc) - `shouldNotBe 0` nic nie mowilo; teraz `shape.shouldBeAbstract()` z nazwa klasy i access.
5. `"expected -Werror compile to succeed\n\n${result.output}"` (13 miejsc) - zrzut przejal `shouldCompile()`.
6. `"expected zero package-merge collisions; compiler output:\n\n${result.output}"` (3 miejsca) - `shouldNotContain` na tekscie Kotest drukuje caly tekst; zrzut redundantny.
7. `"the concatenation of each library's own already-passing call, run together on one shared classpath"` (4 miejsca) - opis oczekiwanej wartosci, ktora diff `shouldBe` pokazuje.
8. `"every either/ensure/raise reference must resolve to Kettle's derived package-facade ..."` (4 miejsca) - `shouldAllResolveToPackageFacade()` wypisuje przeszkadzajace referencje.
9. `"expected the real kotlinc 2.1.x build's mv to be [2, 1, 0], got $kt21Mv"` (SkewFixtureHygieneTest, 3 miejsca) - `kt21Mv shouldBe listOf(2, 1, 0)` pokazuje aktualna wartosc.
10. `"Placeholder should be seen as a case class"` (TastyQueryReadBackTest) - nazwa wlasciwosci `isCaseClass` i nazwa testu mowia to samo.

10 zachowanych (tekst, plik, kategoria):
1. `"the pinned kotlinc build's mv ... got $kt24Mv"` (SkewFixtureHygieneTest) - dump: asercja widzi tylko `first()`.
2. `"expected all four mv arrays to be pairwise different: kt24=... kt19=..."` (SkewFixtureHygieneTest) - dump: `setOf(...) shouldHaveSize 4` nie pokazuje czterech tablic.
3. `"3.3.8 must NOT clear a 3.4 floor -- it is the documented pre-SIP-54 LTS version"` (ScalaVersionsTest, 6 takich) - reason: boolean niczego nie mowi, tekst po `--` jest przyczyna.
4. `"$label jar must be unsigned"` (SkewFixtureHygieneTest) - loop: matcher nie zna etykiety jara.
5. `"term '$term'"` (ActualTypeAliasConsumerProofTest) - loop: element tabeli.
6. `"kettle/companion/Signal$Companion.class must declare getPLAIN() ... methods=$signalCompanionMethods"` (CompanionFixtureTest) - dump: lista metod.
7. `"MEASURED divergence from the former 3.3.8 leg, RE-CONFIRMED from 3.8.4 ..."` (ConsumerJarProofTest, 2 miejsca) - reason: dlaczego kompilacja ma sie powiesc/nie powiesc.
8. `"after the fix the file's last byte must be 0x80 -- the single byte TastyBuffer.writeNat(0) emits ..."` (CorruptedClassfileFixtureTest) - reason.
9. `"expected the real context raise to throw IllegalStateException(\"raised: boom\") on Scala ${ScalaOracle.scalaVersion}"` (ArrowConsumerProofTest, 7 miejsc) - dump: wersja Scali, ktorej asercja nie pokazuje.
10. `"expected ${resolved.fileName} to match the real stdlib jar ${reference.fileName} by sha256"` (ConsumerJarOracleKotlinStdlibJarTest) - dump: nazwy jarow, asercja porownuje tylko hasze.

## Evidence

- Obie worktree wyciete z `master` HEAD `119efd1c34f6890cc18bb9cf28728ad65e10ff92`. Master przesunal sie w trakcie (2303f6d1 plan 150-27, 49d0ffbd plan 149-14): zadna sciezka planu nie zmieniona.
- Przebieg ograniczony do klas planu (`scope-tests.py`, `--rerun-tasks --no-daemon`), snapshot `test-counts.py`:

| modul | przed (tests/fail/err/skip) | po | compare | dozwolone dodania |
|---|---|---|---|---|
| kettle-testkit (35 plikow planu, klasy z `scope-tests.py` + 4 nowe) | 135/0/0/0 | 155/0/0/0 | exit 0 | 20 (4 klasy `dev.kettle.testkit.testing.*`) |

- Kompilacja `compileTestKotlin` + `compileTestFixturesKotlin` (`--rerun`): `e:` 0 przed i po; `w:` 5 przed (w tym `TargetNameSpikeTest.kt` "Unused return value of 'fold'", plik poza planem), 4 po; znormalizowany
  multizbior `w:` po jest podzbiorem przed (zadnej nowej linii).
- `git diff -- kettle-testkit/build.gradle.kts | grep -c '^-[^-]'` = 0.

## Residual grep

Plan nie dotyka wywolan JUnit: w plikach zostaly wylacznie adnotacje i `Assumptions`.

## Type ledger

Brak zmian asercji `shouldBe`/`shouldNotBe`: zadnych nowych porownan, tylko usuniete wrappery, 3 zamiany `(access and ACC_ABSTRACT) shouldNotBe/shouldBe 0` na matcher flagi i
zamiany flag boolowskich kompilacji. Sprawdzone 0 nowych miejsc `assertEquals`/`assertNotEquals`. No mismatched-type site found.

## Non-infix matchers

Matchery dwu- i zeroargumentowe w formie z kropka wg sekcji 6; `shouldHaveSourceFile` jest infix (jeden argument). Lista poza zasadami: pusta.

## Matchers used from the catalogue

Poza nowymi: brak (istniejace `shouldHaveMethod` z `ClassFactsMatchers.kt` zostaly bez zmian).

## Deferred: foreign-dirty

Brak: w momencie commitu zadna sciezka planu nie jest brudna w glownym drzewie.

## Deviations

1. Lista plikow z frontmatter zawiera 35 plikow testowych; prefiks `src/test` pasuje tez do `src/testFixtures`, wiec liste do `150-29-files.txt` brano po odfiltrowaniu tej sciezki.
2. `testFixturesApi(libs.asm.tree)` dodane ponad liste planu: matchery na `ClassNode` potrzebuja typow asm-tree w kompilacji testFixtures (insercja, bez usuniec).
3. Komunikaty zrzutowe z wersja Scali w miejscach, gdzie zastapil je `shouldCompile`/`shouldNotCompile`, straca "on Scala ${ScalaOracle.scalaVersion}" (matcher nie zna wersji, zeby klasy testow
   matcherow nie zalezaly od classpathu oracle). Wersje zachowano tam, gdzie `value shouldBe ...` nie pokazuje nic innego (7 miejsc w ArrowConsumerProofTest, po jednym w ConsumerJarProofTest i CorruptedClassfileFixtureTest).
4. `withClue("the compiled consumer must reference either, ensure AND raise")` (ArrowConsumerProofTest, petla po `member`) zachowane jako loop mimo ze tekst nie wymienia elementu: `shouldExist` nie
   mowi, ktorego `member` szukal; tresci nie zmieniono (reguly nie pozwalaja przepisywac komunikatow), do rozwazenia przy planie zamykajacym.
5. W `SkewFixtureHygieneTest` clue `"$label jar must be unsigned/single-release"` zostaly jako loop z matcherem w srodku (matcher nie zna etykiety jara).

## Unverified

- Nie uruchomiono renderu nieudanej asercji dla zachowanych komunikatow `withClue` (tylko 4 klasy testow nowych matcherow sprawdzaja tekst bledu).
- Brak inspekcji IDE, brak pelnych przebiegow modulu (CI po pushu orkiestratora); zakres to klasy planu z `scope-tests.py`.
- Wspolny `~/.kettle/consumer-cache`: testy konsumenckie planu korzystaja z niego; rownolegle plany nie zmienily wynikow w tym przebiegu, ale izolacji cache nie zmierzono.

## Self-Check: PASSED
