---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 34
subsystem: testing
tags: [kotest, matchers, onSmallStack, depth-tests]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 34: testy glebokosci (Phase 149) z JUnit Assertions na matchery Kotest

Dziesiec testow glebokosci w pieciu modulach nie wola juz zadnej asercji JUnit (23 wywolania: 11 `assertEquals`, 10 `assertTrue`, 2 `assertFalse`).
Kazda asercja zostala w miejscu, wewnatrz bloku `onSmallStack(STACK_BYTES)`. Zadna stala `STACK_BYTES`/`DEPTH`/`TYPE_DEPTH`/`NESTED_DEPTH`,
zaden budowniczy glebokiej struktury ani wyrazenie pod testem nie zostaly zmienione. Parytet przebiegu ograniczonego do klas planu jest identyczny
przed i po we wszystkich pieciu modulach.

## What changed

Wszystkie edycje reczne (skrypt `150-34-edit.py` w scratchpadzie wykonuje dokladne podmiany unikalnych fragmentow z asercja `count == 1`, plus
`150-34-sort.py` do kolejnosci importow; dowod: kompilacja + parytet + przeczytany diff).

| plik | zmiana |
| --- | --- |
| `DeepIrNestingTest` | `depth shouldBe TYPE_DEPTH`; `type.simpleName.toString() shouldBe "Int"` (bylo `assertTrue(... == "Int")`); `depth shouldBe NESTED_DEPTH` |
| `DeepSupportRecursionTest` | `allClasses([module]) shouldHaveSize DEPTH + 1`; `nestingDepth(...) shouldBe DEPTH`; `classIn(...).simpleName.toString() shouldBe "Leaf"` |
| `DeepNestingMappingTest` | 2x `shouldBeTrue()`, 2x `shouldBeFalse()` wewnatrz `context(mapper) { ... }` |
| `KTypeRefDepthTest` | `ref.toString() shouldBe ...` |
| `Scala3TypeRefDepthTest` | 2x `... shouldBe ...` |
| `DeepNestedClassExtractionTest` | `chainDepthOf(decl) shouldBe depth` (bylo `assertTrue(... == depth)`) |
| `DeepTypeNestingExtractionTest` | `current.simpleName shouldBe NES("Int")` (w `depthOf`), `depthOf(ref) shouldBe depth` |
| `DeepRuntimeBackingSpecTest` | 2x `specs shouldHaveSize DEPTH + 1` |
| `DeepNameTableTest` | `writer.size shouldBe DEPTH + 1` |
| `DeepTreePicklerTest` | 4x `shouldBeGreaterThan DEPTH` (`io.kotest.matchers.ints`) |

Importy JUnit `Assertions.*` usuniete, zostaje `org.junit.jupiter.api.Test` (i `io.TempDir`). Dodane importy Kotest posortowane jak w plikach.
Zadnego `withClue` nie dodano ani nie bylo (0 -> 0). Zadnych matcherow domenowych (zaden ksztalt z katalogu 10 nie pasuje).

### Umiejscowienie asercji na malym stosie

Domyslna decyzja z planu (asercja w miejscu w bloku `onSmallStack`) zadzialala dla wszystkich testow: zaden nie padl ani nie zmienil wyniku (21 przypadkow
PASS przed i po, brak StackOverflowError z ramkami Kotest). Zadna asercja nie zostala wyniesiona poza blok; zadna zmienna lokalna `var` nie zostala dodana.
Asercja wykonuje sie po powrocie glebokiego wywolania, wiec stos jest wtedy plytki. Semantyka RED/GREEN zachowana: `onSmallStack` nadal przerzuca
StackOverflowError (regresja rekurencji) i AssertionError (zla wartosc) na watek wywolujacy; produkcji nie mutowano, RED potwierdza CI.

## Evidence

- Worktree before i after wyciete z `b0aedbce`; w trakcie pracy master doszedl do `8e9bb68c` (tylko `.github/workflows/ci.yml`, zadnego z moich 10 plikow).
- Kompilacja `compileTestKotlin` pieciu modulow (after): BUILD SUCCESSFUL, 0 linii `e:`, 62 linie `w:` w calosci; jedyne ostrzezenie w plikach planu to
  `DeepNameTableTest.kt:14 Unused return value of 'qualified'` (wywolanie nietkniete, istnialo przed zmiana, nie z mojej edycji).
- Przebieg ograniczony do klas planu (`scope-tests.py`, `--rerun-tasks --continue --no-daemon`), before i after kolejno (nie rownolegle):

| modul | before tests/fail/err/skip | after | compare |
| --- | --- | --- | --- |
| kettle-compiler-plugin (DeepIrNestingTest 2, DeepSupportRecursionTest 3) | 5/0/0/0 | 5/0/0/0 | rc=0 |
| kettle-mapper | 2/0/0/0 | 2/0/0/0 | rc=0 |
| kettle-model (KTypeRefDepthTest 1, Scala3TypeRefDepthTest 2) | 3/0/0/0 | 3/0/0/0 | rc=0 |
| kettle-metadata-frontend | 2/0/0/0 | 2/0/0/0 | rc=0 |
| kettle-tasty-emitter (DeepRuntimeBackingSpecTest 2, DeepNameTableTest 1, DeepTreePicklerTest 6) | 9/0/0/0 | 9/0/0/0 | rc=0 |

  Te same nazwy testow, ten sam wynik (PASS), `allowed additions: 0`. Wszystkie linie BUILD: SUCCESSFUL.
- Snapshoty: `150-baselines/<modul>-150-34.{before,after}.{cases,totals}` (20 plikow).

## Residual grep

`git grep` plikow planu pod `assert(Equals|True|False)(` i `Assertions`: 0 trafien. Repo-wide
`git grep -l 'org.junit.jupiter.api.Assertions' -- '*.kt' ':!.planning/milestones'` przed zmiana listowal 10 plikow planu plus
`kettle-util/.../QualifiedNameTest.kt` (nalezy do 150-22, foreign-dirty, nietkniety); po zmianie zadnego z 10 plikow planu.

## Type ledger

Sprawdzono 11 miejsc `assertEquals` (+ 12 `assertTrue`/`assertFalse`, brak `assertNotEquals`). Rozne typy statyczne: brak. Wszystkie porownania Int z Int
(`depth`/`DEPTH`/`TYPE_DEPTH`/`NESTED_DEPTH` to Int; `shouldHaveSize` bierze Int; `writer.size` Int), String ze String, `NES("Int")` z `simpleName` tego samego typu
(`assertEquals(NES("Int"), current.simpleName)` -> `current.simpleName shouldBe NES("Int")`, ta sama kolejnosc operandow oczekiwane/aktualne zachowana semantycznie).
Przypadki `assertTrue(a == b)` (4) staly sie `a shouldBe b` z operandami tego samego typu (`String`/`Int`); `assertTrue(x > DEPTH)` (4, wszystkie Int) -> `shouldBeGreaterThan`.
`DeepRuntimeBackingSpecTest`: `specs.size` zamienione na `specs shouldHaveSize DEPTH + 1` (kolekcja, Int).

## Non-infix matchers

Brak: wszystkie matchery infix; zero-argumentowe (`shouldBeTrue()`, `shouldBeFalse()`) w formie kropkowej.

## Matchers used from the catalogue

Brak (tylko standardowe matchery Kotest).

## 10 przykladow usunietych withClue / zachowanych withClue

Nie dotyczy: plan nie zawieral i nie dodal zadnego `withClue` (0 przed, 0 po).

## Kept sites

Brak.

## Deferred: foreign-dirty

Brak; wszystkie 10 plikow planu czyste w drzewie glownym w chwili commitu. Nieśledzony `150-35-loops-kept.tsv` (agent 150-35) i `ClassFileEditorTest.kt`
nietkniete. Przeciecie z 150-36 (Scala3TreePicklerTest, AbstractFlagGroundTruthTest, testFixtures/build.gradle.kts emittera): brak wspolnych plikow
(150-34 dotyka w emitterze tylko `DeepRuntimeBackingSpecTest`, `DeepNameTableTest`, `DeepTreePicklerTest`; `build.gradle.kts` nie edytowano).

## Deviations

Brak odchylen od planu. Przerwanie sesji w trakcie: wznowiono od zapisanego stanu (worktree i snapshoty before/after byly kompletne, brak procesow Gradle).

## Unverified

- Nie uruchamiano IDE inspections, pelnych suit modulow (robi CI), ani renderu padajacej asercji nowych matcherow.
- RED nie byl dowodzony mutacja produkcji (zgodnie z planem); gwarantuje go niezmieniony `onSmallStack` i parytet.
- `dotted-infix.py` czyta sledzone pliki (HEAD), wiec nie widzi nieskomitowanych edycji; zamiast tego przejrzano diff: zadne wywolanie jednoargumentowe w formie kropkowej.
