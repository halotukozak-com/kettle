# Propozycja: backlog -> plan GSD (2026-11-12)

Zrodla: BACKLOG.md (2026-11-10, czesciowo nieaktualny), ROADMAP.md, REQUIREMENTS.md, STATE.md (tez nieaktualny: pisze
"Phase 140 executing"), notes/, pamiec projektu. Wszystko sprawdzone grepem / `git log` / listingiem faz na HEAD 85ef3e33.
Tylko propozycja, nic nie zostalo zmienione poza tym plikiem.

## 0. Wazne ustalenia o stanie repo

- ROADMAP "Progress" jest przestarzala: 139 pokazana jako `0/8 Planned`, a ma 8 SUMMARY + 139-VERIFICATION.md
  (commit 76700364 "tick Phase 139"). 144 i 150 maja komplet SUMMARY + VERIFICATION.md, ale w ROADMAP/REQUIREMENTS
  checkboxy dalej `[ ]` (TESTUTIL-03 x2). To bookkeeping, nie praca.
- STATE.md: `last_activity` 2026-11-10, "Phase 140 executing" -- faktycznie 131-144, 149, 150 zrobione, 147 zamknieta
  docs-only, 146 w toku (5/6), 151 w toku.
- Faza 151 (UNSUP-ZERO-01): 42 plany, SUMMARY istnieja dla 01-09, 11, 12, 14-17, 19 (17 sztuk); brak dla 10, 13, 18, 20-42.
  Brak `151-FOLLOWUPS.md` (pisze go plan 151-39). `.gitkeep` w katalogu fazy jest untracked.
- Drzewo robocze: zmodyfikowane ROADMAP.md, STATE.md; untracked 147-CLOSING-SUMMARY/EXPERIMENTS/VERIFICATION.
- `dev.kettle` w 647 plikach `.kt/.kts` (rename jeszcze nie ruszony). Zadnej wzmianki o ktlint w `.kts/.yml/.toml` (LINT-01 nietkniete).

## 1. Tabela statusu pozycji backlogu

Legenda: OPEN = nadal do zrobienia; DONE = zrobione (dowod); OWNED = ma wlasna faze; BLOCKED = czeka na cos.

### A. Fazy v0.21

| Pozycja (BACKLOG) | Status | Dowod / uwagi |
|---|---|---|
| 136 DEDUP-09/10 PARTIAL | DONE | ROADMAP "4/4 Complete 2026-11-10"; REQUIREMENTS DEDUP-09/10 `[x]`; `git grep "URLClassLoader("` = 2 trafienia (do potwierdzenia, czy to wyjatki z planu 136-04) |
| 139 w toku | DONE | 139-VERIFICATION.md, 8 SUMMARY, commit 76700364; tylko tabela Progress w ROADMAP stale |
| 140 nie zaplanowana | DONE | ROADMAP `[x]` 10/10, 2026-11-10 |
| 141 COMMENT-02 | DONE | `[x]`, COMMENT-02 re-closed (141-04) |
| 142 DEDUP-11 | DONE | 13/13, 2026-11-11, DEDUP-11 `[x]` |
| 143 TESTUTIL-02 | DONE | 25/25, 2026-11-11 (BACKLOG "tylko 01..04" nieaktualne) |
| 144 TESTUTIL-03 (null/precondition) | DONE (bookkeeping OPEN) | 19 SUMMARY, 144-VERIFICATION.md, commit 79e79b42; ROADMAP i REQUIREMENTS dalej `[ ]` |
| 145 SCALA-NIGHTLY-01 | OWNED by 145 | 5 planow, 0 SUMMARY; zalezy od 147-02 (CI-yml); decyzje w 145-DECISIONS.md (commit 50e2b5a7) |
| 146 TESTFMT-01 | OWNED by 146 | 5/6 planow (SUMMARY 01-05), zostaje 146-06 (gate) |
| 147 CI-PAR-01 | OWNED / zamknieta docs-only | 4/7, 147-CLOSING-SUMMARY (untracked), CI-PAR-01 zostaje Pending po decyzji |
| 148 LINT-01 | OWNED by 148 | 3 plany bez wykonania, brak ktlint w repo; zalezy od joba `lint` z 147-01 |
| 149 DEEPREC-01 | DONE | 149-VERIFICATION.md, `[x]`, commit b66a9741 |
| 150 JUnit->Kotest | DONE (bookkeeping OPEN) | 37 SUMMARY + 150-VERIFICATION.md; ROADMAP `[ ]` |
| 151 UNSUP-ZERO-01 | OWNED by 151 | 17/42 SUMMARY; nie byla w BACKLOG A (dodana 2026-11-12) |
| COMMUNITY2-04 bookkeeping | DONE | REQUIREMENTS:48 `[x]`, traceability "Complete (FULL PASS)" |
| COMMUNITY2-05/07/08 PARTIAL | OWNED by 151 (czesciowo) + OPEN | decyzja usera: zostaja `[ ]`; luki Okio (primitive vararg -> 151-18), SQLDelight generic Value, arrow-fx parZip (suspend+default -> 151-07 DONE) -- po 151 trzeba je przemierzyc od nowa |

### B. Niedomkniete elementy w "zamknietych" fazach

| Pozycja | Status | Dowod / uwagi |
|---|---|---|
| Retro-verifier 139 / 136 | DONE 139; 136 OPEN-minor | 139-VERIFICATION.md istnieje; 136 nie sprawdzone (brak 136-VERIFICATION.md do potwierdzenia) |
| 14 katalogow faz 26-34.1, 57 w `phases/` | DONE | `ls phases \| grep -E '^(2[6-9]\|3[0-4]\|57)'` = 0 |
| Tech-debt audity v0.19/v0.20 | OPEN | `milestones/v0.{19,20}-MILESTONE-AUDIT.md`; nikt ich nie przeglada -> pakiet w v0.24 |
| `defDef` split Scala3TreePickler (D.2/D.3) + proza komentarzy (B) | OPEN | pamiec 2026-11-01; faza 141 wyciela tylko cytaty, nie proze |
| `requireNotNull`/`!!` w sealed sweep | OPEN, zmniejszone | main: `!!` = 3, `requireNotNull` = 28 (git grep w `src/main`) |
| 14 pol modelu na Name/NonEmptyList (~3400 miejsc) | OPEN | pamiec type_driven_migration_queue; `MetadataDiagnostic.subject` kandydat |
| BUILTINS tabela - atomics | OPEN (niezweryfikowane) | grep "Atomic" w buildins/main = 0 trafien; nie widac wierszy atomics |
| Duplikacja: const / type-literal / jvmOwnerIsStatic / fixture-description / Gradle-probe | OPEN, czesciowo OWNED | 142 (13/13) pokryla 124 grupy helperow; pamiec wymienia te 5 -- zmierzyc ponownie po 142 |
| Odniesienia do usunietych testow (FEATURE_PARITY, README showcase) | OPEN (niezweryfikowane) | zakres 140/142 mogl je zalatwic -- krotki grep na poczatku v0.24 |
| `STATE.md` progress | OPEN | tresc stale (patrz sekcja 0) |

### C. Luki silnika

| Pozycja | Status | Dowod / uwagi |
|---|---|---|
| Pula v0.15 (exposed Table subclass, Op<Boolean>, Json.Default collision, JsonObject delegation members, reified family, moshi plain-jar abort, collections-immutable inherited kotlin.collections.*, kotlin-logging setter crash, kotlinx-html DSL) | OPEN, czesc OWNED by 151 | 151 lifts: reified (151-09 NO-GO, 36 prototyp), name collisions (24-27), nested (19, 21-23), DSL (38 OPTIONAL). Nie ma w 151: delegation members, inherited kotlin.collections supertype, setter crash, moshi abort -> kandydaci v0.23 (kazdy trzeba najpierw re-zmierzyc, pula ma 2 tygodnie przesuniecia) |
| v0.14: value-class gaps | OWNED by 151 (26, 28-31) | |
| v0.14: defaulty w abstract/interface | OPEN | "abstract-member defaults" nadal w pamieci jako otwarte; 151-12/34 dotycza konstruktorow/erasure, nie tego (zweryfikowac w 151-39 audit) |
| v0.14: arbitrary-subset default omission | OPEN | FEATURE_PARITY Deferred "Remaining default-argument omission limits" |
| v0.14: `PermittedSubclasses` | PRAWDOPODOBNIE DONE | `SealedHierarchySynthesis.kt`, `AsmClassFacts.kt`, `KotlinDecls.kt` odwoluja sie do PermittedSubclasses -- potwierdzic w v0.23 phase 1 |
| v0.14: Raise DSL / function-literal-with-receiver | OWNED by 151-38 (OPTIONAL) / OPEN | FEATURE_PARITY Deferred wiersz nadal jest |
| v0.14: inner of generic outer na sciezce consumer; `class X : Interface<Concrete>` mixin | OWNED by 151-21/22 w czesci | |
| v0.6 kandydaci (Status/Response.apply, vararg routes, Clock-now, Lens) | DONE/OWNED | pamiec: "ALL FIXED in v0.5"; vararg routes -> 151-16/18; Lens: Phase 37 (pamiec lens01) |
| BOUNDS-02 (scala/scala3#27176) | BLOCKED | upstream; bez obejscia. 151-32/33 (multi-bound) nie rozwiazuja blokady stdlib |
| Context-function DSL (`T.() -> R`) | OWNED by 151-38 (OPTIONAL) | jesli 38 zostanie pominiety -> przechodzi do v0.22 |
| Reified KType macro (`inline given KType[T]`) | OPEN, deferred przez usera 2026-11-12 | zaplanowac PO 151, najpierw spike; zapisac w 151-FOLLOWUPS.md (plan 39 jeszcze nie wykonany) |
| Pelna dokumentacja (arch/uzycie/feature list/czego nie ma) | OPEN | `docs/` ma ARCHITECTURE, MODULES, USAGE, FEATURE_PARITY, UNSUPPORTED_CONSTRUCTS -- zakres do ponownej oceny po 151; brak jednego "co dziala i jak osiagniete" |
| Rownolegla derywacja `DerivedJarAssembler` | OPEN (nie zaczete) | grep po coroutineScope w DerivedJar* = 0; wymaga spike'a wspolnego stanu emitterow |
| Kolejne rundy community build | OPEN | pamiec community_build_next: jedyny otwarty kandydat; po 151 (baseline per-library zamrozony w 151-01) |

### D. Mini-framework testowy

| Pozycja | Status | Dowod |
|---|---|---|
| `ClassFactsAssertions.kt` untracked | DONE/zastapione | 143 dostarczyl `ClassFactsMatchers` (ROADMAP 150, krok 4); untracked wersja zyje tylko na `wip/main-tree-dirty-2026-11-10` |
| Power Assert vs Kotest | DONE | decyzja Kotest; 143 + 150 zamkniete |
| `assertEmpty/NotEmpty` | DONE (zakladane) | 150-VERIFICATION.md |

### E. TODO usera

| Pozycja | Status |
|---|---|
| Rename `dev.kettle` -> `com.halotukozak.kettle`, group `com.halotukozak` | OPEN (647 plikow), wymaga zgody; notes/2026-11-10-rename-package-and-group.md |
| Purge GSD z historii gita + `.planning` na osobna galez | OPEN, zgoda usera 2026-11-11 "tak, na koniec"; robic RAZEM z renamem (jeden force-push) |

### F. CI i srodowisko

| Pozycja | Status | Dowod / uwagi |
|---|---|---|
| CI czerwone | DONE | STATE: zielone od f4725a92 (runy 42812021957, 42817056674); ale od tamtej pory duzo commitow bez pusha |
| Push lokalnych commitow | OPEN | git: master daleko przed origin; limit "1 push/dzien", Actions ~90% |
| Node 20 deprecated w actions, ubuntu-latest -> 26 | OPEN | maly, ale kosztuje 1 run CI |
| Branch protection a nazwa joba `build (Scala 3 3.9.0)` | OPEN | STATE "Blockers"; wymaga akcji usera w GitHub |
| Flaka `a second build changes neither tasty nor class file` | OPEN, obserwowac | |
| `:kettle-gradle-plugin:test` 817 s jako sciezka krytyczna | OPEN, wymaga zgody (zmiana skryptu budowania) | |
| IntelliJ format-on-save brudzi pliki | OPEN (akcja usera) | |
| Stashe {1}..{5} | DONE | bundle + usuniete 2026-11-10; zostaje `stash@{0}` |
| `wip/main-tree-dirty-2026-11-10`, `cleanup-fork-reconciled`, `result-fix`, `probe/data-class-strip`, 7x `worktree-agent-*` | OPEN | `git branch`; sprzatac PRZED purgem historii (rewrite zmienia hashe) |
| `agy` quota | niewazne (mija ~2026-11-15) | |

### G. Lint IDE

| Pozycja | Status |
|---|---|
| ~60 nierozwiazanych linkow KDoc, reszta modulow nieprzeskanowana | OPEN (zalezne od MCP idea, ktore teraz nie laczy sie: ECONNREFUSED) |
| ~30 nieuzywanych funkcji w wrapperach ASM, `companion fun RuntimeBackingSpec.x` | OPEN, decyzja usera (celowa powierzchnia?) |
| Konwencja nazw NES/ANY/NONE... | OPEN, kosmetyka (wyciszyc w profilu) |

### H/I. Decyzje 2026-11-10 i program "unsupported"

| Pozycja | Status |
|---|---|
| ktlint (H) | OWNED by 148 |
| DEDUP-09/10, COMMENT-02 wznowione (H) | DONE (patrz A) |
| Program UNSUP (I, fazy A-F) | OWNED by 151 w calosci; odroczone z triggerami (bounds G7, MEMBER_NAME_COLLISION, inner, erasure defaultow) rozpisane w 151-lanes 24-35; WILL NEVER: `UNNAMED_PACKAGE`, ciala enum entries, niepubliczne sealed dziecko (151-27 daje dowod) |

## 2. Proponowane milestone'y

Numeracja faz: po 151 -> od 152. Wszystkie "S/M/L" to szacunek robocizny agentow, nie czasu zegarowego.
CI = czy faza potrzebuje minut Actions (kazdy run kosztuje; wszystkie weryfikacje robic w JEDNYM pushu / dzien).

### v0.21 (domkniecie, nie nowy milestone)

Zostaje: 151 (25 planow), 146-06, 145 (5), 148 (3), bookkeeping 144/150/139-tabela, STATE.md, 151-FOLLOWUPS.md.
Wymagania: UNSUP-ZERO-01, TESTUTIL-03 (x2, do odfajkowania), TESTFMT-01, SCALA-NIGHTLY-01, LINT-01, CI-PAR-01 (decyzja usera:
zostawic Pending vs przeniesc do "Deferred"). Potem audit -> complete-milestone (gsd-complete-milestone).

### v0.22 "Reified & Receiver-DSL Ergonomics" (rozmiar L, CI: tak, ~2 pushe)

Cel: zamknac to, co 151 swiadomie zostawila: reified (route a NO-GO) i DSL `T.() -> R`.
Wymagania (kandydaci): REIFIED-01 (spike KType macro == `typeOf<T>()`), REIFIED-02 (marker TYPE_OF -> `given`),
REIFIED-03 (konsumpcja w ktor-server-core 0/25 -> >0), DSL-01 (using-forwardery dla receiver lambdas), DSL-02 (kotlinx-html headline DSL).
Fazy:
1. 152 Spike: macro `inline given KType[T]` -- 2 pomiary z pamieci (rownosc z kotlinc `typeOf`; wykonalnosc przepisania markera). S
2. 153 Implementacja `KType[T]` given w kettle-runtime (+ testy na Scala 3 LTS). M
3. 154 Derywacja: rewrite reified funkcji na `using KType[T]` (zalezne od 153 i decyzji 151-09). L
4. 155 Spike DSL: context function + using-forwarder (kotlinx-html jako ground truth; pomijana jesli 151-38 zostanie wykonany) . M
5. 156 Implementacja DSL + re-pomiar kotlinx-html i ktor. L
6. 157 Closing: disclosure, FEATURE_PARITY, gate (jeden run CI). S
Zaleznosci: po 151 (151-FOLLOWUPS, plany 09/36/37/38). Start: dopiero po wykonaniu 151.

### v0.23 "Engine Gap Closure from Community Pool" (rozmiar L, CI: tak, ~2-3 pushe)

Cel: napraw luki z puli v0.14/v0.15, ktorych 151 nie dotyka, i przemierz biblioteki PARTIAL.
Wymagania: ENGINE-01 delegation members (`by content`), ENGINE-02 dziedziczenie przez nierozwiazany `kotlin.collections.*`,
ENGINE-03 crash scalac na setterze obiektu (kotlin-logging), ENGINE-04 abort whole-jar dla "plain" jar (moshi),
ENGINE-05 abstract/interface member defaults, ENGINE-06 arbitrary-subset default omission, COMMUNITY3-0x (Okio/SQLDelight/arrow-fx re-pomiar, runda 3).
Fazy:
1. 158 Re-pomiar puli (v0.15 #1-#9 + v0.14 listy) na HEAD po 151: co juz zniklo; PermittedSubclasses; FEATURE_PARITY Deferred. S (CI: tak, 1 run)
2. 159 ENGINE-01/02 (metadata-frontend: delegation + supertype inherited members). M
3. 160 ENGINE-03/04 (setter crash, plain-jar abort guard). M
4. 161 ENGINE-05/06 (defaulty abstract/interface + podzbior). L
5. 162 Community build round 3: Okio/SQLDelight/arrow-fx + 3-4 nowe biblioteki (wzorzec 131-134). L
6. 163 Closing + disclosure. S
Zaleznosci: po 151 + v0.22 niezalezny (mozna rownolegle, ale max 3 agenty). BOUNDS-02 pozostaje BLOCKED -- nie planowac.

### v0.24 "Production-Ready Audit II (kod, nie silnik)" (rozmiar M-L, CI: malo, 1-2 pushe)

Cel: dokonczyc audyty refaktoryzacyjne; zero zmiany zachowania.
Wymagania: AUDIT2-01 Name/NonEmptyList (14 pol + `MetadataDiagnostic.subject`), AUDIT2-02 `requireNotNull`(28)/`!!`(3) -> sealed/typy,
AUDIT2-03 `Scala3TreePickler.defDef` split, AUDIT2-04 proza komentarzy (kettle-code-comment-hygiene), AUDIT2-05 KDoc linki + lint IDE,
AUDIT2-06 duplikacja (const/type-literal/jvmOwnerIsStatic/Gradle-probe), AUDIT2-07 tech-debt z `v0.{19,20}-MILESTONE-AUDIT.md`, AUDIT2-08 BUILTINS atomics.
Fazy:
1. 164 Census/pomiar wszystkich 8 pozycji na HEAD (czesc moze byc juz DONE). S
2. 165 defDef split + `RuntimeBackingPass.kt` rozklad (v0.20 decision; sprawdzic czy classfile/asm odblokowane). M
3. 166 requireNotNull/`!!` -> typy (sealed). M
4. 167 Name/NonEmptyList batch 1 (potem batch 2, jesli 3400 miejsc wymaga) -- per-modul before/after parity. L
5. 168 Komentarze + KDoc + duplikacja. M
6. 169 Closing gate (jeden CI run). S
Zaleznosci: nie wymaga 151, ale dotyka tych samych plikow co 151 (mapper/emitter) -> start dopiero po 151.

### v0.25 "Full Documentation" (rozmiar M, CI: nie)

Cel: kompletna dokumentacja (zyczenie usera 2026-09-16, nadal aktualne).
Wymagania: DOCS-01 architektura, DOCS-02 uzycie (Gradle/sbt/scala-cli), DOCS-03 pelna lista funkcji Kotlina i jak osiagnietych, DOCS-04 czego nie dziala i dlaczego.
Fazy: 170 audit istniejacych `docs/` vs kod (gsd-doc-verifier); 171 architektura + moduly; 172 uzycie + quickstart; 173 feature list; 174 niewspierane + przyczyny; 175 weryfikacja twierdzen.
Zaleznosci: po v0.22/v0.23 (zeby feature list sie nie zdezaktualizowala); skill technical-docs-authoring. Moze isc rownolegle z v0.24.

### v0.26 "Research Spikes (opcjonalny)" (S-M, CI: nie)

Cel: odpowiedziec na pytania, nie budowac: rownolegla derywacja `DerivedJarAssembler` (coroutines, nie Flow; sprawdzic wspolny stan
`NameTableWriter`/`StdlibSymbols`), pomiar zysku. Wymagania: PERF-01. Fazy: 176 spike + decyzja go/no-go. Moze zostac bez milestone'u (jedna faza w v0.24).

### Ostatni: v2.99 "Housekeeping: rename, planning branch, history purge" (rozmiar L, CI: tak, 1 push, wymaga zgody)

MUSI byc ostatni (przepisuje hashe, force-push). Wymagania: HOUSE-01 rename pakietu/group, HOUSE-02 .planning na osobna galez + gitignore,
HOUSE-03 filter-repo purge, HOUSE-04 sprzatanie galezi/worktree/stash, HOUSE-05 Node 20/ubuntu w actions.
Fazy:
1. 177 Przygotowanie: sprzatanie lokalnych galezi, wip, stash@{0}, backup (mirror clone + tag). S
2. 178 Rename `dev.kettle` -> `com.halotukozak.kettle` (647 plikow `.kt/.kts` + testkit fixtures + docs + Gradle group + publikacja). L (CI: tak)
3. 179 Weryfikacja renamu (pelny CI, jedyny push). M
4. 180 filter-repo: wyciecie `.planning` do galezi `planning`, master bez `.planning`, `.gitignore`. M
5. 181 Force-push + sprawdzenie CI + resync worktrees. S
Zaleznosci: wszystkie wczesniejsze milestone'y zamkniete i zielone; zgoda usera w momencie startu.

## 3. Zalecana kolejnosc

Teraz (bez CI, bez pusha):
- Bookkeeping: odfajkowac 144, 150, poprawic tabele Progress (139/144/150), STATE.md; commit zrobic tylko pathspecem.
- Dokonczyc 146-06 (gate), planowanie/wykonanie 148 i 145 mozna przygotowac (plany istnieja), ale ich weryfikacja wymaga CI.
- Wykonywac plany 151 (25 pozostalych, max 3 agentow rownolegle; wszystkie zrobic na jeden push).
- Napisac 151-FOLLOWUPS.md (plan 151-39).

Po Phase 151 i jednym pushu dziennie:
1. Jeden push z calym v0.21 -> odczyt CI -> naprawy zbiorczo (nastepny dzien).
2. Audit + complete-milestone v0.21.
3. v0.22 i v0.23 (kolejnosc dowolna; v0.22 pierwszy, bo wynika wprost z FOLLOWUPS), potem v0.24, v0.25 rownolegle do ktoregos z nich.
4. Na koniec v2.99.

Koszt CI: v0.21 ~1-2 pushe, v0.22 ~2, v0.23 ~2-3, v0.24 ~1-2, v0.25 0, v2.99 ~2 (rename + po purgu). Lacznie ~10 dni roboczych wg limitu 1 push/dzien.

## 4. Decyzje, ktore moze podjac tylko user

1. Czy CI-PAR-01 zostaje `Pending` (147 zamknieta docs-only), czy oficjalnie "Deferred/Won't do"?
2. Plan 151-38 (context-function DSL) -- wykonac w 151 czy przeniesc do v0.22?
3. Reified: czy v0.22 ma isc "macro KType" (rekomendowane), czy odpuscic (route a NO-GO)?
4. Rola 145 (SCALA-NIGHTLY-01): kontynuowac z 3.3-floor + 3.9 + 3-next (aktualny ROADMAP) czy wrocic do jednej nogi (BACKLOG A)? Obie wersje sa w repo.
5. Zgoda na push (1/dzien) i moment pierwszego pusha po 151; zgoda na zmiane skryptu budowania pod podzial `:kettle-gradle-plugin:test`.
6. COMMUNITY2-05/07/08: zostaja nieodznaczone czy po 151 tickujemy po re-pomiarze?
7. Czy v0.26 (rownolegla derywacja) w ogole planowac; czy BOUNDS-02 wciaz tylko czeka na upstream.
8. Housekeeping: zgoda na rename + force-push + purge (i potwierdzenie `com.halotukozak.kettle`); polityka dla galezi `wip/...`, `probe/data-class-strip`, `result-fix`.
9. Branch protection: zmiana wymaganych checkow w GitHub po splicie 147-01 (tylko user).
10. Wyniki lintu IDE: wrappery ASM (nieuzywane funkcje) usuwac czy zostawic jako powierzchnie; MCP `idea` wymaga ponownego polaczenia.

## Odpowiedzi usera z dashboardu (2026-11-12) i ustalenia

- CI-PAR-01 / `test-gradle-plugin`: zostaje; user: "zrób research i zdecyduj" -> decyzja: zostawić (job na ścieżce krytycznej 817 s, już w ci.yml); dopisać do dokumentacji 147 przy następnym dotknięciu fazy.
- 151-38 -> v0.22; reified makro KType -> tak; 145 -> macierz floor 3.3 + 3.9 + next (wg ROADMAP, nie BACKLOG); COMMUNITY2-05/07/08 -> re-pomiar po 151; v0.26 -> opcjonalny.
- Housekeeping: user chce nazewnictwa jak w `made` i `alpaca`. Zmierzone: group/organization `com.halotukozak`, pakiet top-level = nazwa projektu bez prefiksu (`made`, `alpaca`). Czyli kettle: group `com.halotukozak`, pakiet `kettle` (nie `dev.kettle`, nie `com.halotukozak.kettle`). Do potwierdzenia przed wykonaniem (poprzednia notatka mówiła o `com.halotukozak.kettle`).
- Branch protection: `gh api` zwraca "Branch not protected" i brak rulesets -> nic do zmiany.
- Wrappery ASM: zostawić, dodać `@Suppress("unused")` (faza v0.24).
