---
phase: 150-testutil-03-remaining-junit-assertions-to-kotest-matchers-in
plan: 26
subsystem: testing
tags: [kotest, withClue, matchers, kettle-mapper, testFixtures]
requirements-completed: [TESTUTIL-03]
---

# Phase 150 Plan 26: kettle-mapper, przycinanie withClue i matchery w testFixtures

W 22 plikach testowych kettle-mapper usunieto 174 z 196 wywolan `withClue` (zachowano 22), powstaly cztery nazwane matchery
w nowych `testFixtures` modulu, a przebieg ograniczony do klas planu jest identyczny przed i po (compare exit 0).

## What changed

- WIRING: `kettle-mapper/build.gradle.kts` dostal plugin `java-test-fixtures`, `testFixturesApi(project(":kettle-util"))`,
  `testFixturesApi(libs.kotest.assertions.core)` oraz dwie linie `skip()` (jak w kettle-model). Tylko wstawki:
  `git diff -- kettle-mapper/build.gradle.kts | grep -c '^-[^-]'` daje 0, wszystkie dotychczasowe linie na miejscu.
  `compileTestFixturesKotlin` i `compileTestKotlin` przechodza (flagi kompilatora modulu obejmuja testFixtures, `-Xreturn-value-checker=full`
  bez nowych ostrzezen).
- Nowe pliki: `kettle-mapper/src/testFixtures/kotlin/dev/kettle/mapper/testing/DiagnosticMatchers.kt`,
  `.../MethodNameMatchers.kt`, test komunikatow `kettle-mapper/src/test/kotlin/dev/kettle/mapper/testing/MapperMatchersTest.kt`.
- 22 pliki testowe: wybrane `withClue` zdjete, zawartosc ciala bez zmian poza wcieciem. Plan zadeklarowal 218 wystapien
  `git grep -c withClue`; to 196 wywolan plus 22 linie `import io.kotest.assertions.withClue`. Po przejsciu: 22 wywolania
  i 9 importow (31 w `git grep -c`).

## Withclue ledger

| plik | przed | usuniete | zachowane |
|---|---|---|---|
| ClassLevelFBoundNarrowingTest | 10 | 10 | 0 |
| ConstructorDefaultMappingTest | 7 | 5 | 2 |
| ContextParameterMappingTest | 1 | 1 | 0 |
| CrossFileToplevelMergeTest | 4 | 0 | 4 |
| DefaultArgumentMappingTest | 20 | 16 | 4 |
| EnclosingClassTypeParamBoundRefusalTest | 20 | 20 | 0 |
| ExtensionOperatorAliasMapperTest | 5 | 4 | 1 |
| FBoundedMethodTypeParamNarrowingTest | 6 | 6 | 0 |
| InnerClassMappingTest | 7 | 6 | 1 |
| InternalNestedInterfaceAcceptanceTest | 3 | 3 | 0 |
| JvmErasureBoundsTest | 3 | 1 | 2 |
| JvmNameAlternateMemberTest | 1 | 1 | 0 |
| JvmStaticObjectMemberMappingTest | 5 | 5 | 0 |
| KotlinToScala3MapperTest | 9 | 9 | 0 |
| NestedObjectSealedChildTest | 3 | 3 | 0 |
| NestedTypeReferenceRefusalAcceptanceTest | 6 | 6 | 0 |
| OperatorAliasMappingTest | 4 | 4 | 0 |
| Scala3TypeMappingTest | 9 | 7 | 2 |
| SuspendMappingTest | 3 | 2 | 1 |
| TypeAliasMappingTest | 1 | 1 | 0 |
| ValueClassMappingTest | 67 | 62 | 5 |
| VarargMappingTest | 2 | 2 | 0 |
| razem | 196 | 174 | 22 |

Sumy: przed 196 wywolan, usuniete 174, zachowane 22 (reason 6, dump 7, loop 9). Liczby z `git grep -c` (z liniami importu):
przed 218, po 31 (baseline `150-baselines/150-26.withclue.{before,after}`). TSV `150-26-withclue-kept.tsv` ma 22 wiersze
(sama tresc komunikatow, bez importow); roznica 31 - 22 = 9 to importy plikow, ktore nadal wolaja `withClue`
(do uzgodnienia w 150-22).

## Examples

Usuniete (10), kategoria reguly z 150-RULES sekcja 8:
1. `"self-referencing single bound must not be refused"` nad `classRefusals(result).shouldBeEmpty()` (parafraza asercji).
2. `"Sorter's own upper bound must stay applied"` nad `isApplied.shouldBeTrue()` (nazwa wlasciwosci to mowi).
3. `"stretch must flag valueClassMangledHost"` nad `valueClassMangledHost.shouldBeTrue()` (nazwa flagi).
4. `"Outer must derive with zero diagnostics"` nad `diagnostics.shouldBeEmpty()` (matcher + nazwa przypadku w tescie).
5. `"no refusal expected"` nad `result.unsupported.shouldBeEmpty()` (zastapione `shouldHaveNoRefusals`, drukuje wszystkie odmowy).
6. `"Atomic.update must survive"` nad `methods.shouldExist { it.name == NES("update") }` (zastapione `shouldDeclareMethodNamed`, ktory drukuje liste metod).
7. `"the builtin table drifted"` nad `builtinNames shouldBe ...` (restates).
8. `"kotlin.$kotlinSimpleName erasure"` w `@ParameterizedTest` (przypadek identyfikuje juz nazwa wyswietlana parametrow).
9. `"the full-arity def must stay deferred"` (3 miejsca: DefaultArgumentMappingTest x2, KotlinToScala3MapperTest) nad `isAbstract.shouldBeTrue()`.
10. `"no apply must be synthesized for a non-public-constructor value class"` nad `filter { name == apply }.shouldBeEmpty()` (zastapione `shouldHaveNoMethodNamed`).

Zachowane (10 z 22, pelna lista w TSV):
1. `"expected exactly one <init> overload, got: $overloads"` (ConstructorDefaultMappingTest, dump).
2. `"diagnostics: ${result.unsupported}"` (CrossFileToplevelMergeTest, dump).
3. `withClue(functionBase)` i `withClue(base)` (CrossFileToplevelMergeTest x3, loop).
4. `"every bridged sibling must keep its bridge on r: ${params.map { it.name }}"` (DefaultArgumentMappingTest, loop).
5. `"every synthesized mask must be a single bit over budget: $mask"` (DefaultArgumentMappingTest, loop).
6. `"exactly one run def must erase to (String): $sameErasure"` (DefaultArgumentMappingTest, dump).
7. `"no alias -- the early-return still fires whenever a context parameter is present"` (ExtensionOperatorAliasMapperTest, reason).
8. `"no duplicate type parameter names: $typeParamNames"` (InnerClassMappingTest, dump).
9. `withClue(name)` / `withClue(shapeName)` (JvmErasureBoundsTest, loop).
10. `"a value class's own ctor param stays unerased, so the flag stays false"`, `"... -- no public constructor"`, `"... -- its constructor is private"`, `"... -- kotlinc already boxes it"`, `"an abstract member has no forwarder to bridge"` (ValueClassMappingTest, reason).

## Matchers (mining)

Nowe matchery w `kettle-mapper/src/testFixtures/kotlin/dev/kettle/mapper/testing/` (kazdy z komunikatem porazki drukujacym
fragmenty/nazwy i aktualna liste):

| matcher | sygnatura | miejsc zastapionych | plik |
|---|---|---|---|
| `shouldHaveDiagnosticContaining` (+ `haveDiagnosticContaining`) | `List<String>.shouldHaveDiagnosticContaining(vararg fragments: String)` | 12 (ValueClassMappingTest 7, KotlinToScala3MapperTest 5) | DiagnosticMatchers.kt |
| `shouldHaveNoDiagnosticContaining` | `List<String>.shouldHaveNoDiagnosticContaining(vararg fragments: String)` (zaden komunikat nie zawiera wszystkich fragmentow naraz) | 4 (ValueClassMappingTest) | DiagnosticMatchers.kt |
| `shouldDeclareMethodNamed` (+ `declareMethodNamed`) | `infix Iterable<Scala3DefDef>.shouldDeclareMethodNamed(name: NonEmptyString)` | 12 (Enclosing 4, FBounded 2, NestedTypeRef 1, KotlinToScala3 4, CrossFile 1) | MethodNameMatchers.kt |
| `shouldHaveNoMethodNamed` | `infix Iterable<Scala3DefDef>.shouldHaveNoMethodNamed(name: NonEmptyString)` | 13 (ValueClassMappingTest 8 w tym petla po 6 nazwach, NestedTypeRef 2, KotlinToScala3 1, FBounded 1, JvmErasure 1) | MethodNameMatchers.kt |

Z katalogu 150-02 uzyto dodatkowo `shouldHaveRefusals(C, 0)` w 3 miejscach (patrz nizej) oraz `shouldHaveNoRefusals` w 10 miejscach EnclosingClassTypeParamBoundRefusalTest
(`result.unsupported.shouldBeEmpty()` pod komunikatami "no refusal expected"/"unexpected refusal"); drukuje on wszystkie odmowy.

Test komunikatow porazek: `dev.kettle.mapper.testing.MapperMatchersTest` (8 metod: przypadek przechodzacy i oblewajacy z
`shouldThrow<AssertionError>` i sprawdzeniem tekstu, dla kazdego z czterech matcherow). Jedyna klasa dodana do zbioru
przypadkow (`--allow-added-class dev.kettle.mapper.testing.MapperMatchersTest`).

Nie do wydobycia (powod):
- `isAbstract.shouldBeTrue()/shouldBeFalse()` pod "must stay deferred"/"must be concrete" (3+ miejsca) oraz
  `valueClassMemberBridge`/`valueClassMangledHost`/`valueClassErasedCtor`/`directBridge*` `shouldBeTrue()/shouldBeFalse()` (kilkanascie
  miejsc): to zwykle flagi, nie predykaty domeny; wg 150-RULES 12.2 zostaja `shouldBeTrue()/shouldBeFalse()`, komunikat odpada.
- `filter { "plus" in it || "compareTo" in it || ... }.shouldBeEmpty()` (1 miejsce, semantyka "ktorykolwiek", inna niz matcher "wszystkie").
- (Nie jest juz kandydatem: `unsupported.filter { construct == C }.shouldBeEmpty()` w 3 miejscach zastapiono istniejacym
  `shouldHaveRefusals(C, 0)` z katalogu 150-02: ConstructorDefaultMappingTest, DefaultArgumentMappingTest, EnclosingClassTypeParamBoundRefusalTest.)
- Wzorce o mniej niz trzech miejscach: nie ekstrahowano.

## Scripted rewrite disclosure

Skrypt w scratchpadzie (`150-26-unwrap.py`, poza repo): odpakowanie `withClue(...) { ... }` dla wybranych wierszy HEAD
(zachowane wiersze podane jawnie). Ksztalty: (a) blok wielolinijkowy, w ktorym `withClue(...) {` i zamykajace `}` stoja
samotnie w liniach, usuniecie obu i wciecie ciala o jeden poziom w lewo; (b) jednolinijkowe `withClue("m") { expr }`. Dwa miejsca
`val x = withClue(...) { ... }` (DefaultArgumentMappingTest, ValueClassMappingTest) edytowane recznie. Drugi skrypt dopasowal
importy (dodanie uzywanych, usuniecie nieuzywanych). Zamiany na matchery: dopasowania regex na ksztalt wiersza
(`diagnostics.shouldExist { "a" in it && "b" in it }`, `methods.shouldExist { it.name == NES("x") }`, `filter { name == ... }.shouldBeEmpty()`),
reszta recznie. Caly diff przeczytany. Skrypt zepsul jedno wciecie (DefaultArgumentMappingTest, blok z nietypowo wcietym
oryginalem, `overloads.filter { ... }.shouldBeEmpty()`); poprawione recznie po przegladzie diffu.

## Evidence

- Oba worktree odciete od master 5e2ac2a35ac6f5960ab716f6894ea36fdefd2b4a. Master poszedl dalej (5a74d620, ece8f49a, ac1c6962);
  `git diff 5e2ac2a3 master` po sciezkach planu (`kettle-mapper/src/test`, `build.gradle.kts`, `testFixtures`) jest pusty. Jedyna zmiana
  w kettle-mapper na master to `src/main/.../NestedClassRouting.kt` (ac1c6962), poza zakresem planu; polaczone drzewo nie bylo budowane.
- Przebieg ograniczony (22 klasy z `scope-tests.py`, `--rerun-tasks --no-daemon`), werdykt z linii BUILD i z XML:

| | tests | failures | errors | skipped | BUILD |
|---|---|---|---|---|---|
| przed | 329 | 0 | 0 | 0 | SUCCESSFUL |
| po | 337 | 0 | 0 | 0 | SUCCESSFUL |

  Roznica 8 to metody `MapperMatchersTest`. `test-counts.py compare ... --allow-added-class dev.kettle.mapper.testing.MapperMatchersTest`: exit 0.
- Kompilacja `compileTestKotlin` + `compileTestFixturesKotlin` z `--rerun-tasks`: `e:` 0 przed i po; `w:` 2 przed, 2 po (te same dwa
  `Unused return value of 'pairNamed'` w SuspendMappingTest), wielozbior po normalizacji bez nowej linii.
  Po odpakowaniu pojawily sie dwa ostrzezenia `Unnecessary non-null assertion (!!)` w ValueClassMappingTest (smart cast po zdjeciu
  `withClue`); usunieto te dwa `!!`, ostrzezen brak.
- Zgodnosc licznikow tokenow `should[A-Z]*` na plik: rozne tylko w 5 plikach (CrossFileToplevelMergeTest, EnclosingClassTypeParamBoundRefusalTest,
  KotlinToScala3MapperTest, NestedTypeReferenceRefusalAcceptanceTest, ValueClassMappingTest), przyczyna: nowe linie importu matcherow
  i zamiana `shouldExist`/`shouldBeEmpty` na nazwane matchery (ta sama liczba asercji); zadna asercja nie zniknela.
- Baselines: `150-baselines/kettle-mapper-150-26.{before,after}.{totals,cases}`, `150-baselines/150-26.withclue.{before,after}`.

## Residual grep

`import org.junit.jupiter.api.Assertions` / wywolania asercji JUnit w 22 plikach planu: 0 (nie zmieniano).

## Type ledger

Brak zmian typow: nie dodano ani nie zmieniono zadnego `shouldBe`/`shouldNotBe`. Matchery biora `NonEmptyString` (nazwa metody) po obu
stronach, jak `Scala3DefDef.name`.

## Non-infix matchers

`shouldHaveDiagnosticContaining`, `shouldHaveNoDiagnosticContaining` (vararg) w formie z kropka; pozostale infix.

## Kept sites

22 komunikaty (TSV). Zadne miejsce nie pominiete.

## Deferred: foreign-dirty

Brak. Zadna sciezka planu nie byla brudna w glownym drzewie (brudne obce: IrModuleExtractor.kt, ContextParameterIrProbeTest.kt,
ExtensionReceiverIrProbeTest.kt, Scala3ShapeGroundTruthTest.kt, ClassFileEditorTest.kt; nietkniete).

## Deviations

- Licznik z planu (218) liczy tez 22 importy; rzeczywiste wywolania to 196 (patrz ledger).
- Dla wygody dodano `shouldHaveDiagnosticContaining`/`shouldDeclareMethodNamed`/`shouldHaveNoMethodNamed` rowniez w miejscach
  bez `withClue` tego samego ksztaltu (mining wymaga zastapienia wszystkich miejsc ksztaltu).
- Dwa wyrazy `!!` usuniete w ValueClassMappingTest jako skutek smart castu po zdjeciu `withClue` (bez nich byloby nowe ostrzezenie).
- Bez dodatkowych zmian w `src/main`.

## Unverified

- Inspekcje IDE.
- Render komunikatow porazek dla zachowanych `withClue` (nic celowo nie oblano); komunikaty nowych matcherow sprawdza tylko `MapperMatchersTest`.
- Pelny przebieg kettle-mapper (tylko 22 klasy planu plus klasa matcherow); CI uruchomi reszte.
- Polaczony stan z commitem ac1c6962 (NestedClassRouting.kt) nie byl budowany.
