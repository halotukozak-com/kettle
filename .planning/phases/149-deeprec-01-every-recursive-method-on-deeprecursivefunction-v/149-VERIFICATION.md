# Faza 149: weryfikacja zamykająca (plan 149-14)

Stan: lokalne bramki ZIELONE, weryfikacja CI OCZEKUJE (punkt kontrolny human-verify, Task 2b). DEEPREC-01 i faza 149 NIE są oznaczone jako ukończone; ROADMAP/REQUIREMENTS/STATE nietknięte.

Baza pomiaru: odłączony worktree HEAD `ece8f49a` (zawiera ac1c6962, czyli plan 149-15 oraz wszystkie plany 03-13). Scala: jedna noga (kettleScalaLtsVersion = kettleScalaLatestVersion = 3.9.0), bez `-PscalaTestVersion`. `~/.kettle/consumer-cache` nie istnieje; moduły bramek (util, model, mapper, metadata-frontend, tasty-emitter, testkit, consumer, compiler-plugin) nie zawierają `DerivedJarCache|defaultCacheRoot` (trafienia tylko w kettle-consumer-support i kettle-gradle-plugin, poza bramką); katalog czyszczony przed każdym modułem, moduły sekwencyjnie.

## Task 1: spis do źródeł

Warunek wstępny: `149-RESIDUAL.md` ma 0 nieprzekonwertowanych wierszy convert, `149-15-SUMMARY.md` istnieje.

### Wiersze convert (39 w 149-CENSUS.md), stan w HEAD

Sprawdzone grepem na worktree HEAD: dla każdej funkcji istnieje `DeepRecursiveFunction`/`DeepRecursiveFunction2/3` (lub `asExtension()` nad nim) o tej nazwie, a publiczna/wewnętrzna funkcja jest jednolinijkowym wrapperem.

| # | funkcja | wynik |
|---|---------|-------|
| 1 | KotlinDecls `KTypeRef.toString` | PASS |
| 2 | JvmErasure `internalNameOf` (`internalNameOfFunction`) | PASS |
| 3 | JvmErasure `descriptorOf` (`descriptorOfFunction`, DRF3) | PASS |
| 4 | Scala3Tree `dottedName` | PASS |
| 5 | Scala3Tree `toString` | PASS |
| 6 | Scala3TypeMapping `unrepresentableInfo` | PASS |
| 7 | Scala3TypeMapping `toScala3` | PASS |
| 8 | FunctionMapping `referencesTypeParam` (`referencesTypeParamRecursive`, DRF3) | PASS |
| 9 | FunctionMapping `referencesOtherTypeParam` (`referencesOtherTypeParamRecursive`, DRF3) | PASS |
| 10 | NestedClassRouting `renamed` (`renamedRef` + `asExtension()`) | PASS |
| 11 | MetadataTypeMapperImpl `toKotlin` (`toKotlinFunction`, DRF2) | PASS |
| 12 | `typeArgumentsOf` (DRF3, :304) | PASS |
| 13 | `classifierRef` (`classifierRefFunction`, DRF3) | PASS |
| 14 | `abbreviationOf` (`abbreviationOfFunction`, DRF2) | PASS |
| 15 | `valueClassUnderlyingOf` (`valueClassUnderlyingOfFunction`, DRF2) | PASS |
| 16 | MetadataClassExtractor `extractClass` | PASS |
| 17 | RuntimeBackingSpecBuilders `standaloneNestedModuleSpecsFor` (`...Function`) | PASS |
| 18 | `nestedSpecsFor` (`nestedSpecsForFunction`) | PASS |
| 19 | NameTableWriter `qualified` (`qualifiedFunction`) | PASS |
| 20 | Scala3TreePickler `moduleClass` (`moduleClassFunction`, DRF2) | PASS |
| 21 | `nestedObjectMembers` + lokalny `companionMembers` (DRF2) | PASS |
| 22 | `refs` w `boundReferencesSelf` (lokalny DRF) | PASS |
| 23 | `selfBoundType` (DRF3) | PASS |
| 24 | `typeRef` (`typeRefFunction`, DRF3) | PASS |
| 25 | `appliedType` (`appliedTypeFunction`, DRF3) | PASS |
| 26 | `ownerReference` (`ownerReferenceFunction`) | PASS |
| 27 | `ownerModuleTypeRef` (`ownerModuleTypeRefFunction`) | PASS |
| 28 | `qualifier` (`qualifierFunction`) | PASS |
| 29 | `selfAwareTypeRef` (DRF3) | PASS |
| 30 | `selfAwareApplied` (DRF3) | PASS |
| 31 | AstDecoder `collect` | PASS |
| 32 | AstDecoder `renderNode` | PASS |
| 33 | AstDecoder `readNode` | PASS |
| 34 | AstQueries `visit` | PASS |
| 35 | IrModuleExtractor `extractClass` (`extractClassFunction`, DRF3) | PASS |
| 36 | IrModuleExtractor `toKotlin` (`toKotlinFunction` + `private val toKotlin: IrType.() -> KTypeRef = toKotlinFunction.asExtension()`) | PASS |
| 37 | DifferentialSupport `classIn.search` (lokalny DRF) | PASS |
| 38 | IrProbeSupport `allClasses.flatten` (lokalny DRF) | PASS |
| 39 | KModuleNormalizer `normalizeClass` (`normalizeClassFunction` + `asExtension()`) | PASS |

Wiersze keep: 265, wszystkie z kształtem powodu (a) w kolumnie reason (`awk` na 149-CENSUS.md: 0 wierszy bez (a)/(b)/(c)); drugi przegląd w 149-RESIDUAL.md dodał 4 wiersze keep (a), 0 nowych convert.

### Hand-merge (stan zapisany, nie naprawiany)

- `git status --short -- NestedClassRouting.kt Scala3Tree.kt KotlinDecls.kt` (kettle-mapper/model): pusty wynik. Konwersje tych plików są w HEAD (commit 4bd3dc62 i następne).
- Główne drzewo, pliki brudne użytkownika (stan `git status --short` w momencie uruchomienia):
  - ` M kettle-compiler-plugin/src/main/kotlin/dev/kettle/plugin/ir/IrModuleExtractor.kt`
  - ` M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ContextParameterIrProbeTest.kt`
  - ` M kettle-compiler-plugin/src/test/kotlin/dev/kettle/plugin/ExtensionReceiverIrProbeTest.kt`
  - ` M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/Scala3ShapeGroundTruthTest.kt`
  - ` M kettle-tasty-emitter/src/test/kotlin/dev/kettle/emitter/ClassFileEditorTest.kt`
- IrModuleExtractor.kt: hand-merge planu 149-15 NADAL OCZEKUJE. `git diff` pliku w głównym drzewie pokazuje (obok hunków użytkownika: nagłówek lambdy `extractClassFunction` w :191 i przebudowa `receiverName(...)` ok. :425) usunięcie `import dev.kettle.util.asExtension` oraz powrót wrappera `toKotlin` do postaci funkcji, czyli plik w głównym drzewie czyta się jak cofnięcie hunka 149-15 do czasu scalenia przez użytkownika. HEAD (źródło bramek poniżej) ma właściwą wersję (`IrModuleExtractor.kt:30` import, `:681` własność).
- Pliki foreign-dirty nie były edytowane ani stage'owane w tym planie.

### Poza zakresem (decyzja użytkownika oczekuje; kopia z 149-RESIDUAL.md)

D5: 9 test-class-local rekurencyjnych helperów, nieprzekonwertowane (PermittedSubclassesRealLibraryTest.walk, InnerClassDifferentialTest.rewrite, SuspendClassMemberRuntimeRoundTripTest.resolves, SuspendDetectionDifferentialTest.search, ClassLevelFBoundShapeAcceptanceTest.descendants/render, ClassifierRefNormalizationTest.search, SuspendOverloadShapeAcceptanceTest.visit/containsTag).
D6: rekurencja wygenerowana przez kompilator w data klasach (`equals`, `hashCode`, `copy`, `componentN`) w Scala3Tree.kt (TopLevel/TypeParam/Nested/Alias, Scala3ObjectDef) i KotlinDecls.kt (KTypeRef, KTypeAbbreviation, KClassDecl); ręcznie pisane `toString` obu klas typów są skonwertowane.

### Kontrole strukturalne (komenda i wynik)

1. `grep -rn 'typealias DeepRecursiveFunction' --include='*.kt' .` : tylko `kettle-util/src/main/kotlin/dev/kettle/util/DeepRecursive.kt:3-4` (DRF2, DRF3). `grep -rnE 'fun .*callRecursive\(' --include='*.kt' .`: cztery przeciążenia, wszystkie w DeepRecursive.kt:9,11,17,23. PASS.
2. `grep -rnE 'callRecursive\((Pair|Triple)\(' --include='*.kt' .`: 4 trafienia, wszystkie wewnątrz DeepRecursive.kt:9,15,21,28 (samo przeciążenie pakujące); żadnego poza helperem. PASS.
3. Przeciążenia `invoke` (DeprecationLevel.ERROR) w ciele DeepRecursiveFunction: egzekwuje kompilator; wszystkie moduły skompilowały się i przeszły (BUILD SUCCESSFUL x8, patrz niżej). PASS.
4. Komentarze dodane w `git diff -U0 c7466ebd..HEAD -- '*.kt'` (258 dodanych linii komentarza) filtrowane na `GSD|phase|plan|149|replace|c7e303e4|plain recursion|DeepRecursiveFunction`: 2 trafienia, oba niezwiązane ("A star projection ... is replaced by its sound substitute" oraz "no not-yet-run phase, no lowering dependency" dot. fazy kompilatora); 0 cytowań ID GSD ani prozy historii zmian. Pozostałe dodane komentarze dot. rekurencji to KDoc helpera `onSmallStack` i komentarz picklera "Recursion is free", opisujące bieżące zachowanie. PASS.
5. Każdy keep ma kształt (a), patrz wyżej (265/265). PASS.
6. Składnie `ref.toScala3()`, `JvmErasure.internalNameOf(ref)`, `names.qualified(n)`: wrappery zachowują sygnatury (odczytane w źródle: np. `internal fun KTypeRef.referencesTypeParam(...)` z `context(mapper)` bez zmian), a nieedytowane testy wywołujące je po staremu kompilują się i przechodzą w parytecie poniżej. Nie wykonano osobnego `git diff` plików wywołujących względem `files_modified` planów (zob. "Nie zweryfikowano"). PASS pośredni.

Brak niepowodzeń w kontrolach 1-6.

## Task 2: bramki per moduł (`:MODULE:test --rerun --continue --no-daemon`, sekwencyjnie, worktree HEAD ece8f49a)

Logi: `<scratchpad>/gate-149-14/<module>.log`. Werdykt z linii BUILD i JUnit XML (TSV z `149-junit-tsv.py dump`), wszystkie zadania `:MODULE:test` wykonane (nie UP-TO-DATE).

| Moduł | BUILD | tests | failures | errors | skipped | BEFORE | NEW | MISSING | CHANGED | diff exit |
|-------|-------|-------|----------|--------|---------|--------|-----|---------|---------|-----------|
| kettle-util | SUCCESSFUL 37s | 21 | 0 | 0 | 0 | 19 | 2 | 0 | 0 | 0 |
| kettle-model | SUCCESSFUL 42s | 220 | 0 | 0 | 0 | 178 | 42 | 0 | 0 | 0 |
| kettle-mapper | SUCCESSFUL | 445 | 0 | 0 | 11 | 439 | 6 | 0 | 0 | 0 |
| kettle-metadata-frontend | SUCCESSFUL 1m16s | 163 | 0 | 0 | 2 | 152 | 11 | 0 | 0 | 0 |
| kettle-tasty-emitter | SUCCESSFUL 3m35s | 761 | 0 | 0 | 7 | 748 | 13 | 0 | 0 | 0 |
| kettle-testkit | SUCCESSFUL 13m18s | 417 | 0 | 0 | 1 (atrybut XML; 19 wierszy skipped w TSV) | 408 | 9 | 0 | 0 | 0 |
| kettle-consumer | SUCCESSFUL 1m21s | 45 | 0 | 0 | 0 | 45 | 0 | 0 | 0 | 0 |
| kettle-compiler-plugin | SUCCESSFUL 35m23s | 751 | 0 | 0 | 0 | 746 | 5 | 0 | 0 | 0 |

Uwaga do kolumny skipped: kolumna to suma atrybutu `skipped` z XML (podana w logu wykonawcy); liczba wierszy `skipped` w TSV AFTER jest identyczna jak w BEFORE w każdym module (mapper 11/11, metadata 2/2, emitter 7/7, testkit 19/19, consumer 2/2, plugin 6/6), a status każdego testcase'u jest identyczny z BEFORE (CHANGED = 0). Rozbieżność między atrybutem XML a liczbą wierszy skipped w TSV nie była badana (TSV liczy też wiersze ze `skipped` z dynamicznych testów); nie wpływa na parytet.

### NEW per moduł (diff `--allow-new-class`, 0 MISSING, 0 CHANGED wszędzie)

- kettle-util: DeepRecursiveTest (2: para wzajemna 2- i 3-argumentowa).
- kettle-model: 5 testów głębokości fazy 149 (KTypeRefDepthTest 1, JvmErasureTest 2 dodane metody w istniejącej klasie, Scala3TypeRefDepthTest 2) oraz 37 wierszy z klas matcherów dodanych przez fazę 150 (KModuleMatchersTest 4, Scala3MatchersTest 22, UnsupportedFeatureMatchersTest 11), spoza fazy 149; dopuszczone do `--allow-new-class` świadomie.
- kettle-mapper: 6 (Scala3TypeMappingTest 3, DeepNestingMappingTest 2, NestedClassMappingTest 1).
- kettle-metadata-frontend: 2 fazy 149 (DeepTypeNestingExtractionTest, DeepNestedClassExtractionTest) plus 9 MetadataDiagnosticMatchersTest (faza 150).
- kettle-tasty-emitter: 9 fazy 149 (DeepRuntimeBackingSpecTest 2, DeepNameTableTest 1, DeepTreePicklerTest 6) plus 4 RuntimeBackingSpecMatchersTest (faza 150).
- kettle-testkit: 9 ClassFactsMatchersTest (faza 150), brak testów głębokości w tym module.
- kettle-consumer: 0.
- kettle-compiler-plugin: 5 (DeepIrNestingTest 2, DeepSupportRecursionTest 3).

Razem testów głębokości fazy 149: 29 (util 2, model 5, mapper 6, metadata 2, emitter 9, plugin 5). TSV AFTER: `149-AFTER/*.tsv`.

Uwaga proceduralna: skrypt bramki zapisał w pierwszym przebiegu diffy bez list `--allow-new-class` (bash 3.2 na macOS nie ma `declare -A`), więc ostateczne diffy przeliczono z zapisanych TSV z listami; same TSV pochodzą bezpośrednio z przebiegów Gradle.

## Indeks dowodów RED (z SUMMARY planów 03-13; każdy test czerwony na zwykłej rekurencji przed konwersją, `java.lang.StackOverflowError`, STACK 262144 B)

| Plan | Test | Dowód |
|------|------|-------|
| 149-03 | JvmErasureTest descriptor (łańcuch tablic 20000) | StackOverflowError JvmErasureTest.kt:155 |
| 149-03 | JvmErasureTest internalNameOf (łańcuch właścicieli 20000) | StackOverflowError JvmErasureTest.kt:165 |
| 149-03 | Scala3TypeRefDepthTest dottedName / toString, KTypeRefDepthTest toString (5000) | StackOverflowError (RED potwierdzone także przy 5000) |
| 149-04 | Scala3TypeMappingTest: toScala3 łańcuch argumentów 20000; unrepresentableReason akceptuje/odrzuca łańcuch 20000 | StackOverflowError, ramka `KTypeRef.getDottedName` via `unrepresentableInfo` (3 testy) |
| 149-05 | referencesTypeParam / referencesOtherTypeParam na łańcuchu 20000 | StackOverflowError (`Collections.singletonIterator`, FunctionMapping.kt:767) |
| 149-06 | promoteOuterTypeParams `renamed` (łańcuch 20000) | StackOverflowError w `promoteOuterTypeParams$renamed` |
| 149-07 | `a type-argument chain 20000 deep maps on a 256 KiB stack` | StackOverflowError |
| 149-08 | `a nested-class chain 2000 deep extracts on a 256 KiB stack` | StackOverflowError (279 ramek `extractClass` przed obcięciem śladu) |
| 149-09 | `allFor builds a spec per standalone nested object ... 20000` oraz `... nested case class in a companion chain 20000` | StackOverflowError (2/2) |
| 149-10 | `qualified interns a dotted name 20000 segments deep on a 256 KiB stack` | StackOverflowError |
| 149-11 | DeepTreePicklerTest 5 osi (typeRef/appliedType, selfAware*, boundReferencesSelf/selfBound, owner chain, standalone nested objects) | StackOverflowError (5/5); dekoder: StackOverflowError w `AstDecoder.readNode` :151/169/179 |
| 149-12 | `a nested class chain 2000 deep extracts ...`; `an IrType nested through type arguments 20000 deep converts ...` | StackOverflowError (powtórzone `IrModuleExtractor.toKotlin`) |
| 149-13 | DeepSupportRecursionTest: allClasses, KModuleNormalizer normalize, classIn | StackOverflowError (3/3; `classIn$search`) |
| 149-15 | brak nowego testu (przepięcie wrapperów na `asExtension`; parytet per-testcase) | n/d |

Pierwsza linia wyjątku w każdym przypadku to `java.lang.StackOverflowError` (SUMMARY podają nazwę testu i górne ramki, nie zawsze pełną linię z XML). DeepRecursiveTest (kettle-util, 2 testy mutual) ma dowód w SUMMARY planu 03 (`onSmallStack` + helper), bez osobnej sekcji RED.

## Task 2b: CI na końcowym commicie

ZIELONE (2026-11-12). Pierwszy przebieg padł w jobie test-kt24 na pobieraniu kotlin-compiler-2.4.21.jar (HTTP 429 z Maven Central, bez związku z kodem); ponowione uruchomienie niepowodzących jobów przeszło.

| Pole | Wartość |
|------|---------|
| Run id | 43048440586 (rerun failed jobs) |
| URL | https://github.com/halotukozak/kettle/actions/runs/43048440586 |
| Joby | 14/14 success: resolve, build, showcase, lint, test-plugin, test-rest, test-gradle-plugin, test-kt19..24, collect-reports |

## Kryteria sukcesu fazy 1-5 a dowody

| Kryterium | Dowód | Stan |
|-----------|-------|------|
| 1: każdy wiersz convert to DeepRecursiveFunction, każdy keep ma powód | Task 1, tabela 39 PASS; 265/265 keep z kształtem (a) | spełnione (D5/D6 poza zakresem do decyzji użytkownika) |
| 2/3: jedna kopia helpera, brak ręcznych Pair/Triple, składnia wywołań bez zmian | kontrole strukturalne 1, 2, 6 | spełnione |
| 4: parytet per-testcase, każdy nowy test depth był RED | tabela bramek 8/8 diff exit 0, MISSING 0, CHANGED 0; indeks RED | spełnione lokalnie |
| 5: komentarze/higiena | kontrola 4 | spełnione |
| CI zielone na końcowym commicie | Task 2b | OCZEKUJE |

## Nie zweryfikowano

- CI (punkt kontrolny human-verify): świadomie nie czekano.
- Kontrola strukturalna 6 w literalnej formie planu (git diff plików wywołujących względem `files_modified`): wykonano tylko dowód pośredni (kompilacja i przejście niezmienionych testów, odczyt sygnatur wrapperów).
- Jedna noga Scala (3.9.0) wg macierzy projektu; brak innych nóg.
- Stan IrModuleExtractor.kt w głównym drzewie: hand-merge 149-15 oczekuje po stronie użytkownika.
- Po zatwierdzeniu: sprawdzić REQUIREMENTS.md po oznaczeniu DEEPREC-01 (znany błąd wykonawcy oznaczającego wymagania zbyt wcześnie).
