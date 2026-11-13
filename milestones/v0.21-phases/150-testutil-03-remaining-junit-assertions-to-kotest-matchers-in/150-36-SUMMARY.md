---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 36
subsystem: testing
tags: [kotest, matchers, testFixtures, kettle-tasty-emitter, AstDecoder]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 36: matchery AST z renderem drzewa dla kettle-tasty-emitter

`AstNode`, `AstDecoder` i helpery wezlow przeniesione do testFixtures (pakiet bez zmian), 17 matcherow w `AstMatchers.kt`, ktorych komunikat porazki dopisuje
`AstDecoder.render` bajtow albo poddrzewa. Z 152 wywolan `withClue(AstDecoder.render(...))` w `Scala3TreePicklerTest` (127) i `AbstractFlagGroundTruthTest` (25)
zniklo 135, zostalo 17 (16 zrzutow + 1 identyfikacja elementu petli). 138 statementow asercji zastapionych matcherem. Przebieg ograniczony: 214 testow przed, 257 po
(214 + 43 testy `AstMatchersTest`), compare exit 0.

## What changed

- `kettle-tasty-emitter/src/testFixtures/.../support/AstDecoder.kt` (`git mv` z `src/test`): dodane `render(node)`, `render(nodes)`, `tags(node)`; `render(asts, names)` = `render(decode(asts, names))`, ten sam tekst co wczesniej (klasy zlotych wzorcow `TastyDumpFixture*` zielone).
- `testFixtures/.../support/AstNodeQueries.kt` (nowy): `child`, `childrenWith`, `hasFlag`, `clauseTags`, `paramFlagTags`, `flatTags` przeniesione dosownie z `AstQueries.kt`; w `src/test/.../support/AstQueries.kt` zostalo `pickled`. TastyDump i AstAddress nietkniete.
- `kettle-tasty-emitter/build.gradle.kts`: wstawka `testFixturesImplementation(project(":kettle-util"))` i `testFixturesImplementation(libs.tasty.core)` z jednym komentarzem; `git diff | grep -c '^-[^-]'` = 0, linie `skip()` zostaly.
- `testFixtures/.../testing/AstMatchers.kt` (nowy) i `src/test/.../testing/AstMatchersTest.kt` (nowa klasa, 43 testy: pass i fail z asercja na tekst dla kazdego matchera + przypadki graniczne).
- Przepisane: `Scala3TreePicklerTest`, `AbstractFlagGroundTruthTest`. Prywatny `measuredFlagTags()` usuniety (5 uzyc -> `shouldHaveFlagTags`); lokalne `tags`, `childTags`, `order` usuniete, gdy staly sie nieuzywane; importy `shouldBeTrue/False`, `hasFlag`, `clauseTags`, `paramFlagTags`, `shouldBe` (AbstractFlag) usuniete.

TDD: `AstMatchersTest` napisany przed `AstMatchers.kt`; RED = `compileTestKotlin` bez pliku matcherow: 214 bledow `e:` Unresolved reference (log `150-36-red.log`); GREEN po implementacji (pierwszy przebieg: 3 bledy w danych testowych, tag `IDENT` w bajtach i nat bez bitu stopu; poprawione w tescie, nie w matcherze).

### Scripted rewrite disclosure

Jeden skrypt python poza repo (regexy na statement per ksztalt 1-17, z lookupem lokalnych `tags`/`childTags`/`order` do ich inicjalizatora, plus czyszczenie nieuzywanych lokali i przebudowa importow). Skrypt przepisal 136 blokow i pozostawil bez zmian 16 (dump). Caly `git diff` obu plikow przeczytany hunk po hunku: zmienil sie tylko wrapper, wciecie, import, nieuzywany lokal i wywolanie matchera; operandy oczekiwane bez zmian. Dlugie `listOf(...)` dwu przypadkow recznie zawiniete do 120 kolumn; trzy linie >120 w kazdym pliku istnialy juz przed zmiana.

## Shape table (zmierzone vs plan)

Przeliczone na grepie matcherow po zmianie (liczba wywolan w kodzie, bez importow); roznica wzgledem planu: zero w kazdym ksztalcie.

| # | Ksztalt | Plan | Zmierzone | Matcher |
|---|---------|-----:|----------:|---------|
| 1 | bajty zlotego wzorca | 13 | 13 | `shouldBeAstBytes` |
| 2 | tag zawarty | 6 | 6 | `shouldContainTag` |
| 3 | tag niezawarty | 14 | 14 | `shouldNotContainTag` |
| 4 | dziecko z tagiem | 14 | 14 | `shouldHaveChildTag` |
| 5 | brak dziecka z tagiem | 21 | 21 | `shouldNotHaveChildTag` |
| 6 | lista tagow dzieci | 5 | 5 | `shouldHaveChildTags` |
| 7 | clauseTags | 6 | 6 | `shouldHaveClauseTags` |
| 8 | paramFlagTags | 7 | 7 | `shouldHaveParamFlagTags` |
| 9 | measuredFlagTags | 5 | 5 | `shouldHaveFlagTags` |
| 10 | pierwsze dziecko | 4 | 4 | `shouldHaveFirstChildTag` |
| 11 | ostatnie dziecko | 4 | 4 | `shouldHaveLastChildTag` |
| 12 | dziecko pod indeksem | 5 | 5 | `shouldHaveChildTagAt` |
| 13 | tag wezla | 6 | 6 | `shouldHaveTag` |
| 14 | nazwa wezla | 13 | 13 | `shouldHaveName` |
| 15 | nazwy wezlow | 7 | 7 | `shouldHaveNames` |
| 16 | kolejnosc definicji | 4 | 4 | `shouldHaveDefinitionOrder` |
| 17 | liczba wezlow | 4 | 4 | `shouldHaveNodeCount` |
| | Razem | 138 | 138 | |

Rozklad: `Scala3TreePicklerTest` 116, `AbstractFlagGroundTruthTest` 22.

## Matcher catalogue

Wszystkie w `testFixtures/.../testing/AstMatchers.kt`, `@IgnorableReturnValue`, zwracaja odbiornik, zbudowane przez `Matcher` + `should`/`shouldNot`; komunikat: `<fakt> but <wartosc>, tree:\n<render>`.

| matcher | sygnatura | miejsca |
|---|---|---:|
| `shouldBeAstBytes` | `infix ByteArray.(expected)`, `ByteArray.(expected, names)` | 13 |
| `shouldContainTag` | `infix ByteArray.(tag)`, `ByteArray.(tag, names)`, `infix AstNode.(tag)` | 6 |
| `shouldNotContainTag` | te same trzy przeciazenia | 14 |
| `shouldHaveChildTag` / `shouldNotHaveChildTag` | `infix AstNode.(tag)` | 14 / 21 |
| `shouldHaveChildTags` | `infix AstNode.(List<Int>)` | 5 |
| `shouldHaveClauseTags` | `infix AstNode.(List<Int>)` | 6 |
| `shouldHaveParamFlagTags` | `infix AstNode.(List<Int>)` (pusta lista zastepuje `.shouldBeEmpty()`) | 7 |
| `shouldHaveFlagTags` | `infix AstNode.(List<Int>)` | 5 |
| `shouldHaveFirstChildTag` / `shouldHaveLastChildTag` | `infix AstNode.(tag)` (brak dzieci: porazka z komunikatem) | 4 / 4 |
| `shouldHaveChildTagAt` | `AstNode.(index, tag)` (indeks poza zakresem: porazka z komunikatem, nie wyjatek) | 5 |
| `shouldHaveTag` | `infix AstNode.(tag)` | 6 |
| `shouldHaveName` | `infix AstNode?.(name)` (null: "node was null") | 13 |
| `shouldHaveNames` | `infix Iterable<AstNode>.(List<String>)` | 7 |
| `shouldHaveDefinitionOrder` | `infix AstNode.(List<Pair<Int, String>>)` | 4 |
| `shouldHaveNodeCount` | `infix Collection<AstNode>.(Int)` | 4 |

Klasa testow komunikatow: `dev.kettle.emitter.testing.AstMatchersTest` (43 testy, przekazana do `--allow-added-class`).

## Withclue ledger

Liczby to wywolania `withClue(`.

| plik | przed | usuniete | zachowane |
|---|---:|---:|---:|
| Scala3TreePicklerTest | 127 | 114 | 13 |
| AbstractFlagGroundTruthTest | 25 | 21 | 4 |
| **Razem** | **152** | **135** | **17** |

Z 152 oryginalnych wywolan 136 bylo w calosci zastapionych matcherem (render przeniesiony do matchera), 16 zostalo jako dump. W jednym z 136 (petla w `AbstractFlagGroundTruthTest`) powstal nowy `withClue("${member.name}")` z identyfikacja elementu, stad zachowane 16 + 1 = 17 i usuniete netto 135 (114 + 21). Pliki `grep -c withClue` w `150-baselines/150-36.withclue.{before,after}` licza tez linie importu (przed 128 + 26, po 14 + 5).

## Dump list (16, zostaja z `withClue`, ponizej progu 3 uzyc)

TSV: `150-36-withclue-kept.tsv` (17 wierszy: 16 dump, 1 loop). Dump: `x shouldBeGreaterThanOrEqualTo 0` po `indexOfFirst` (3, indeks uzyty dalej), `argNode.tag shouldNotBe T` i `firstChild.tag shouldNotBe T` (2), `children.count { } shouldBe n` (2), `flatTags(n) shouldBe expectedKettleShape` i `children.indexOf(x) shouldBe 0` (2, oba z zachowanym powodem w tekscie clue: "drifted from the real-scalac measurement", "TYPEPARAM must be the first DEFDEF child"), `identNames shouldBe`, `receiverTypeNames shouldBe`, `enumParent.shouldNotBeNull()`, `alias.child(T).shouldBeNull()`, `template.children.shouldExist { }`, `[argNode.tag, argNode.children.single().tag] shouldBe`, `parentNodes.first().tag shouldBe`. Razem 3+2+2+2+1+1+1+1+1+1+1 = 16, jak w planie.

## Reason/loop sites kept

- `AbstractFlagGroundTruthTest:179` `withClue("${member.name}") { member.shouldHaveChildTagAt(...) }` w petli `concreteMembers.forEach`: identyfikacja elementu (category loop). Petle konwertuje 150-35, nie ten plan. Poprzedni tekst "placeholder must sit immediately after..." (parafraza) usuniety.
- Reasony `identity's TYPEPARAM shape drifted ...` (:224) i `TYPEPARAM must be the first DEFDEF child ...` (:227) zostaly w calosci, bo dotycza statementow ksztaltu D (dump) i niosa render w tym samym clue.
- Teksty typu "expected golden Box bytes, got:" (parafraza + render) usuniete; w ich miejsce `shouldBeAstBytes`.

## Evidence

- Oba worktree odciete od master 13a79083 (HEAD przy starcie); master przesunal sie do 8e9bb68c, `git diff 13a79083 8e9bb68c -- kettle-tasty-emitter` pusty, wiec sciezki planu nieruszone.
- Przebieg ograniczony (`scope-tests.py`, 19 filtrow: dwie klasy planu, DeepTreePicklerTest, TastyDumpFixture*, Acceptance/GroundTruth klasy wspolbiezne z AstDecoder; `--rerun-tasks --no-daemon --continue`):

| | tests | failures | errors | skipped |
|---|---|---|---|---|
| przed | 214 | 0 | 0 | 0 |
| po | 257 | 0 | 0 | 0 |

  `test-counts.py compare ... --allow-added-class dev.kettle.emitter.testing.AstMatchersTest` exit 0 (43 dozwolone dodania). BUILD SUCCESSFUL po obu stronach.
- Kompilacja: `e:` 0; `w:` 50 przed, 49 po; multiset po normalizacji po stronie after jest podzbiorem (jedyna roznica to `ExperimentalCompilerApi unresolved` obecne tylko przed). `dotted-infix.py`: zero trafien w plikach planu.
- Liczba wywolan matcherow = 138 = liczba zastapionych statementow (116 + 22).

## Residual grep

Brak wywolan asercji JUnit w plikach planu (zakres: `withClue` + matchery).

## Type ledger

Nie dotyczy: zadne `assertEquals`/`assertNotEquals` nie bylo rewritowane. Matchery porownuja te same typy co wczesniejsze `shouldBe` (listy `Int`, listy `String`, pary `Int to String`).

## Non-infix matchers

Formy kropkowe (wiele argumentow): przeciazenia z `names` (2 argumenty: `shouldBeAstBytes(expected, names)`, `shouldContainTag(tag, names)`, `shouldNotContainTag(tag, names)`) i `shouldHaveChildTagAt(index, tag)`.

## Deferred: foreign-dirty

Sciezki planu czyste w glownym drzewie (brudne tylko `KotlinJarClassifierTest.kt` i nieslediony `150-35-loops-kept.tsv`, nie z tego planu).

## Deviations

- Matchery wezlowe renderuja poddrzewo wezla (`AstDecoder.render(node)`), nie cala sekcje ASTs jak stary clue; wezel niesie juz rozwiazane nazwy. Swiadoma zmiana wg planu.
- Pierwszy przebieg `AstMatchersTest` mial 3 bledy w danych testowych (nie w matcherach): tag `IDENT` wymaga zagniezdzonego drzewa, a nat `0` nie ma bitu stopu; uzyto `STRINGconst` z bajtem `0x80`.
- Srodowisko: Maven Central zwracal 429 dla `scala-library-3.8.4.pom` (nowa konfiguracja `testFixturesCompileClasspath` rozwiazuje `tasty-core` 3.8.4 bez `tasty-query`, ktory w main podnosi `scala3-library` do 3.9.0). Lokalnie kompilacja i testy uruchomione z `--offline` i init-skryptem poza repo (`force("org.scala-lang:scala3-library_3:3.9.0")` dla konfiguracji `testFixtures*`). `build.gradle.kts` w commicie ma tylko wstawki z planu; na zywym Maven Central rozwiazanie 3.8.4 powinno przejsc, ale tej konfiguracji nie sprawdzono bez init-skryptu.
- `ForwarderMatchers.kt` (src/test, przeniesiony tam z powodu widocznosci kettle-util) moglby teraz mieszkac w testFixtures; zostawiony.

## Unverified

- Inspekcje IDE.
- Render komunikatow matcherow przy faktycznej porazce testu akceptacyjnego (sprawdzony tylko `AstMatchersTest`).
- Rozwiazanie zaleznosci `testFixturesCompileClasspath` bez init-skryptu (patrz Deviations).
- Pelny przebieg modulu kettle-tasty-emitter (tylko 19 klas + klasa matcherow; reszta w CI).
