# BACKLOG — rzeczy niezrobione, pominięte i odroczone

Stan na 2026-11-10. Lista zbiera to, do czego chcemy wrócić. Źródła w nawiasach. Każdą pozycję, którą się zamyka, skreślić lub przenieść do MILESTONES/RETROSPECTIVE.

## A. v0.21 — fazy i fale jeszcze nie zamknięte (ROADMAP.md)

| Faza | Stan | Uwagi |
|---|---|---|
| 136 (v0.20 residual cleanup) | PARTIAL | DEDUP-09: 0/6 sites `URLClassLoader(`; DEDUP-10: 4 z 6 plików; 7 plików odroczonych przez żywego zewnętrznego pisarza (136 `deferred-items.md`) |
| 139 (FIXTURE-02b, bulk migration) | w toku | fala 1: 01 ✓; fala 2: 02, 03, 04 ✓; fala 3: 05, 07 w toku, 06 w toku; fala 4: 139-08 (gate) czeka. Checkboxy 139-01..04 w ROADMAP nadal `[ ]` (bookkeeping) |
| 140 (FIXTURE-02b closing + FIXTURE-03) | NIE zaplanowana | ~39 klas / ~160 fixture'ów (rozszerzenia, value classes, Arrow/KReflect/derived-jar, suspend A/B, C4); lista wyjątków w REQUIREMENTS; re-grep `ScalaOracle.compile(` |
| 142 (DEDUP-11) | NIE zaplanowana | planować po 140 |
| 143 (Kotest, 25 planów) | zaplanowana, wykonane tylko 143-01..04 | 05, 10–24 czekają na 139/140/142 i czyste build files; 06/07 na 142; 143-25 rozstrzyga wiszące brudne pliki IDE (model 73 wywołań, metadata 32) |
| 144 (TESTUTIL-03: null/precondition) | bez planów | `!!` 649, requireNotNull 198, check 228, require 27, error 310, `?: error` 289, assume 20 |
| 145 (SCALA-NIGHTLY-01) | bez planów | ZMIENIONE 2026-11-10: bez macierzy LTS + nightly; jedna noga na najnowszym LTS (3.9.0 teraz, bump gdy wyjdzie 3.9.1); opcjonalnie jednorazowy diff 3.9.0..nightly pod kątem staticów; poprawić "3.3.8 LTS floor" w README/FEATURE_PARITY; w przyszłości ewentualnie LTS + Next |
| 146 (TESTFMT-01: klamry w Scali w stringach) | bez planów, OSTATNIA | decyzja usera: na końcu |

Wymagania otwarte w REQUIREMENTS.md: FIXTURE-02b, FIXTURE-03, DEDUP-09/10 (PARTIAL), DEDUP-11, TESTUTIL-02/03, SCALA-NIGHTLY-01, TESTFMT-01, CI-PAR-01, LINT-01 (od 2026-11-10; COMMUNITY2-04 zatikowane po weryfikacji 132). Decyzja usera 2026-11-10: COMMUNITY2-05/07/08 (Okio, SQLDelight, arrow-fx) zostają NIEodznaczone (measured PARTIAL).

## B. Pominięte / niedomknięte elementy w już "zamkniętych" fazach

- Biblioteki PARTIAL z sweepu community 2: Okio (6/8, primitive-vararg `ByteString.of` refused), SQLDelight (4/8: generic `QueryResult.Value` refused; Scala impl `QueryResult`/`SqlDriver` pada w runtime `$init$` / interface-vararg `NoSuchMethodError`), arrow-fx-coroutines (każdy `parZip` refused: suspend + parametr z defaultem). To są luki silnika do naprawy w osobnym milestone (pula: memory "v0.15 gap candidates" + Thread A v0.21).
- COMMUNITY2-04 (MockK) ma `[ ]` w REQUIREMENTS mimo "Complete (measured FULL PASS)" — sprawdzić bookkeeping (może nigdy nie zatickowane przez 132-02).
- Retroaktywny gsd-verifier: 139 (po gate), plus ewentualnie 136.
- 14 katalogów faz 26–34.1 i 57 nadal w `phases/` — kopie już zarchiwizowane w `milestones/v*-phases`, ale pliki `evidence/` się różnią (część istnieje tylko w `phases/`). Zdecydować: scalić do archiwum i usunąć z `phases/`.
- Tech-debt z auditów v0.19/v0.20 (`milestones/v0.{19,20}-MILESTONE-AUDIT.md`): 6 z 8 faz v0.20 ma odroczone, ograniczone pozostałości.
- `defDef` split w Scala3TreePickler (D.2/D.3) oraz przycinanie prozy w komentarzach (B) z audytu refactor/naming/safety 2026-10-30.
- Backlog `requireNotNull` / `!!` w sealed-hierarchy sweep (KClassDecl i Scala3ClassDef zrobione).
- 14 pól core-modelu na Name/NonEmptyList odroczonych (~3400+ miejsc); nowy kandydat `MetadataDiagnostic.subject`.
- Tabela BUILTINS: zostały tylko wiersze atomics.
- Duplikacja kodu: const / type-literal / jvmOwnerIsStatic / URLClassLoader / fixture-description / Gradle-probe.
- Odniesienia do usuniętych testów: `docs/FEATURE_PARITY.md` wiersz "Default and named parameters", komentarze w 4 testach, `examples/feature-showcase/README.md` (sprzątanie w 140/142).
- `DataClassRuntimeRoundTrip#determinism` zostaje w Kotlinie (lista wyjątków fazy 140).
- Frontmatter STATE.md naprawiony 2026-11-10 (stara treść: STATE-frontmatter-archive.md); `progress:` w nim jest nieaktualne (8/8, 30/30 z v0.20) — przeliczyć dla v0.21.

## C. Luki silnika / kandydaci na przyszłe milestone'y (z pamięci projektu)

- v0.15 community-build gap candidates (rosnąca pula realnych luk ujawnionych, nienaprawionych) — źródło dla milestone'u fix.
- v0.14 fidelity gap candidates: m.in. PermittedSubclasses, abstract-member defaults — część nadal otwarta.
- v0.6-candidates: Status/Response.apply, vararg routes, Clock-now, Lens — sprawdzić, które faktycznie zamknięte.
- BOUNDS-02: czekać na scala/scala3#27176 (bez obejścia przez facade).
- Kandydat do zbadania: context functions (`T.() -> R` jako Scala 3 context functions + using-forwarders) dla ergonomii kotlinx-html; mechanizm dla luki "two-curried-list".
- Milestone "pełna dokumentacja" (po v0.6, wciąż aktualny jako życzenie): architektura, użycie, pełna lista funkcji Kotlina i jak osiągnięte, co nie działa i dlaczego.
- Równoległość derywacji `DerivedJarAssembler` (coroutines, nie Flow) — zbadać wspólny stan emitterów.
- Kandydat: milestone "community build" kolejne rundy po v0.21.

## D. Wątek B: mini-framework testowy

- `ClassFactsAssertions.kt` + test w kettle-testkit: napisane, NIEzweryfikowane i NIEzacommitowane (untracked).
- Power Assert: pilot w kettle-util; zdecydowano Kotest (nie kotlin-test), kotlin-test do usunięcia w 143-05.
- `assertEmpty()/assertNotEmpty()` — zastąpione planem Kotest (143); sprawdzić, że nic nie zostało.

## E. Nowe TODO usera (notatki w `.planning/notes/`)

- Rename pakietu `dev.kettle` → `com.halotukozak.kettle` i group → `com.halotukozak` (notes/2026-11-10-rename-package-and-group.md).
- Wyczyszczenie historii gita z GSD, `.planning/` lokalnie za `.gitignore` (notes/2026-11-10-purge-gsd-from-git-history.md). Zrobić razem z renamem (jeden force-push), po v0.21.
- Wcześniejsze notatki w `notes/` (zipfile-util-helpers, własny framework testowy, backlogi ergonomii testów, status sesji).

## F. CI i środowisko

- CI na GitHubie czerwone od dawna (ostatni sukces nieznany; 8 ostatnich runów failure). Przyczyny 2026-11-10: (1) błąd kompilacji gradle-plugin `dev.kettle.util` — naprawiony lokalnie, 63 commity nie wypchnięte; (2) sklejone linie `def run: String =     val ...` z sweepu 8313d887 → E018 w ~150 testach — naprawa w toku (worktree wt-ci-e018, jeszcze niezacommitowana); (3) 12 klas z planów 139-05/06/07 naprawia migracja do fixture'ów; (4) pozostałe pre-existing: kettle-runtime 4, kettle-gradle-plugin 22, kettle-testkit 1 SKIP.
- Push 63 lokalnych commitów na origin — czeka na zgodę usera.
- Ostrzeżenia CI: Node.js 20 deprecated (actions/checkout, setup-java v4 → v5, upload-artifact, setup-gradle), `ubuntu-latest` migruje na Ubuntu 26.
- Wspólny indeks git trzyma cudze wpisy (buildSrc/settings.gradle.kts, kettle-testkit ScalaVersion*.kt, kettle-util AssertThrows.kt) — commitować tylko przez tymczasowy indeks / pathspec.
- IntelliJ brudzi ~70 plików (format-on-save) — wyłączyć w Settings → Actions on Save.
- Procesy sbt-launch: zabite 2026-11-10 (4 osierocone).
- `agy` (Antigravity CLI): quota wyczerpana do ok. 2026-11-15.
- Zestashowane WIP (2026-11-10): lokalna gałąź `wip/main-tree-dirty-2026-11-10` (= `stash@{0}`, baza `2f662c87`, 19 commitów za masterem, 73 pliki). Mieszanka: formatowanie IDE + semantyka (`ScalaVersions`→`ScalaVersion`, usunięcie `AssertThrows`, `ClassFileFacts`, `RuntimeBackingSpecTest`). Nie aplikować przed zielonym CI; semantykę rozdzielić na Fazy 142/143, formatowanie odrzucić.

- Flaki CI (2026-11-10): `KettleGradlePluginFunctionalTest > a second build changes neither the tasty nor the attributed class file` padł raz (run 42863410072: `:compileKotlin` w drugim buildzie `SUCCESS` zamiast `UP_TO_DATE`) i przeszedł na tym samym kodzie (run 42888909265). Jeśli wróci, szukać przyczyny w nieodtwarzalnym czasie/kolejności wyjścia kompilatora, nie w refaktorach 142.
- CI (2026-11-10): po wydzieleniu `test-gradle-plugin` ścieżką krytyczną jest `:kettle-gradle-plugin:test` (817 s, ok. 14 min sumarycznego czasu testów); zejście poniżej wymaga podziału testów wewnątrz modułu (zmiana skryptu budowania, bez zgody użytkownika nie robić).

## G. Wyniki lintu IDE (2026-11-10, `mcp__idea__lint_files` po `src/main`)

- Zrobione: commit 65927056 (nieużywany import, `private`, destrukturyzacja `[a, b]`, stała ASM10_EXPERIMENTAL, parametry visitMethod).
- W toku: ~60 nierozwiązanych linków KDoc w util/model/mapper/metadata-frontend/tasty-emitter (cel: zero ostrzeżeń "Cannot resolve link"). Reszta modułów (gradle-plugin, consumer, compiler-plugin, testkit, runtime, `src/test`) jeszcze nieprzeskanowana.
- Niezmierzone (timeout IDE): `kettle-model/.../intermediate/KotlinDecls.kt`, `UnsupportedFeature.kt` — skanować pojedynczo.
- Do decyzji: ~30 nieużywanych funkcji w wrapperach ASM (`asm/ClassReader.kt`, `ClassWriter.kt`, `AnnotationVisitor.kt`, `FieldVisitor.kt`) — prawdopodobnie celowa powierzchnia; `companion fun RuntimeBackingSpec.x` z nieużywanym receiverem (6 funkcji w `RuntimeBackingSpecBuilders.kt`/`RuntimeBackingSpecCodec.kt`); `CompanionClassWriter.kt:92` `tastyNameIndex` (świadomie zostawione).
- Konwencja nazw (NES, ANY, NONE, EMPTY, JAVA_OBJECT) — świadome, do ewentualnego wyciszenia w profilu inspekcji.
- Duplikaty fragmentów (IDE "Duplicated code fragment") — obsłużone w planach Fazy 142 (sekcja 4.12 research, plan 03 zadanie 3, plan 13 zadanie 4).
- IDE zgłasza fałszywe ERROR w modułach zależnych od Scali (tasty/tastyquery/scala.jdk) — nie ufać błędom, tylko ostrzeżeniom.

## H. Decyzje z 2026-11-10 (audyt)

- Prawdziwy ktlint: decyzja usera "tak, dopisz" -> Faza 148 / LINT-01 (zadanie Gradle `ktlintCheck` na `.editorconfig`, job `lint` w CI, bez masowego przeformatowania: najpierw pomiar liczby naruszeń).
- DEDUP-09/10: Faza 136 wznowiona (plany 136-04, 136-05); 142-13 zależy od nich.
- COMMENT-02: Faza 141 wznowiona (plan 141-04), tik cofnięty do czasu wykonania.
- 143-06..09 (mapper) nie czekają na 142.
- Stare stashe `stash@{1}`..`{5}` (2026-09-15 .. 2026-10-27): żaden nie aplikuje się na obecny master (ani wprost, ani odwrotnie).
  Propozycja: {4} (stray evidence regen) i {3} (WIP 75-03, "abandoned per architecture correction") skasować; {1} (refactor ModuleFacadeRuntimeBacking, przeterminowany przez v0.19/v0.20), {2} (reformat testów emittera + FEATURE_PARITY) i {5} (67 plików, wrzesień) zapisać do `git bundle` poza repo i skasować. WYKONANE 2026-11-10 za zgodą usera: wszystkie pięć zweryfikowanych jako przeterminowane lub bezwartościowe ({1} continue/break: master ma 0 continue/break w obu plikach; {2} reformat IDE + FEATURE_PARITY; {3} porzucone; {4} regeneracja dowodów; {5} nullable{}/nn() już przyjęte w 17 plikach main + niewykorzystany eksperyment `takeIf(pred) holdsIn`). Kopia: bundle w scratchpadzie sesji `stash-archive-2026-11-10.bundle` (refs/archive/stash1..5), `stash@{0}` zostaje (ma gałąź wip/).

## I. Program "wspierać wszystkie unsupported constructs" (2026-11-10)

Plan na przyszły milestone (jeszcze nie w ROADMAP/REQUIREMENTS): `.planning/notes/2026-11-10-support-all-unsupported-constructs.md`
(18 kategorii `UnsupportedConstruct` pogrupowanych po przyczynie źródłowej, werdykty DO / DEFER / WILL NEVER, ranking, decyzje usera).
Zaproponowane fazy (każda: spike pomiarowy na prawdziwym kotlinc + scalac, implementacja, gate zamykający; start po Fazie 145 i 139/140):

- A. Suspend + default arg, suspend + value class (UNSUP-01), 24 wpisów w Ktor, `parZip` w arrow-fx
- B. Vararg: prymitywny element, nie-ostatni, interface (UNSUP-02)
  - Research D-3 (zmierzone kotlinc/javap/scalac, kodowania A-D, plan spike'a G2-S, rekomendacja): `.planning/notes/2026-11-10-non-last-vararg-research.md`
- C. Quick wins: generyczny type alias, `Array<*>`, nazwy nie-identyfikatory przez `@targetName`, domyślne argumenty w konstruktorach wtórnych (UNSUP-03)
- D. Value class: default / vararg / niepubliczny konstruktor, potem generyczny value class (UNSUP-04)
  - Ścieżka: odtworzyć desugaring kotlinca (źródło `InlineClassAbi`/`mangleSignature` + pomiar 2.4.0 i testKt19..24). Kolejność: `Box<T>` + członki, `$default`, vararg, niepubliczny konstruktor, na końcu `fun <T> f(m: Meters): T`. Szczegóły w notatce `2026-11-10-support-all-unsupported-constructs.md`.
- E. Zagnieżdżone `object` i `enum` + metryka SEALED (UNSUP-05)
- F. Reified: spis markerów + kuratorowane helpery `KClass` (UNSUP-06); zamknięcie i docs (UNSUP-07)

Odroczone (z triggerem w notatce): bounds (G7), MEMBER_NAME_COLLISION, inner warianty, VALUE_CLASS_MEMBER_BRIDGE, kolizja erasure w defaultach.
WILL NEVER: `UNNAMED_PACKAGE`, ciała enum entries jako członkowie case'ów, niepubliczne dziecko sealed jako `sealed`.
