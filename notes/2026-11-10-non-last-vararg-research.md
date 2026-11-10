# Vararg poza ostatnią pozycją, primitive-element vararg i luka interface-vararg: research (2026-11-10)

Decyzja D-3 usera (zob. `2026-11-10-support-all-unsupported-constructs.md`, sekcja G2): zbadać, jak wspierać
`vararg` nie będący ostatnim parametrem (oraz, jako część druga, primitive-element vararg i interface-vararg),
ZANIM powstanie plan implementacji. To jest research, bez zmian w kodzie, testach, ROADMAP i REQUIREMENTS.

Oznaczenia: **VERIFIED** = zmierzone w tej sesji realnym narzędziem lub przeczytane w kodzie/dowodach repo (z
odnośnikiem); **INFERRED** = wniosek z kodu lub dowodów, wymaga spike'a. Numerów issues upstream nie podaję: żadnego
nie znam dla tej rodziny (D-3 i G2 mówią "Upstream: none known").

Narzędzia lokalne użyte do pomiarów (bez Gradle/sbt/testów repo): `kotlinc-jvm 2.0.21` (uwaga: projekt pinuje
`kotlin-compiler:2.4.0`, więc deskryptory trzeba potwierdzić w spike'u na pinowanym kompilatorze, patrz sekcja 5),
`javap` (JDK 21), `scalac 3.9.0`, `java`. Pliki robocze leżą w scratchpadzie sesji, nie w repo.

## 1. Co kotlinc kompiluje, i co widzi Scala 3

### 1.1 Fakty JVM (VERIFIED, kotlinc 2.0.21 + javap na prawdziwych jarach)

Fixture kompilowany kotlinc-iem i obejrzany `javap -v -p`:

| Kotlin | Deskryptor | Flagi |
|---|---|---|
| `fun f(vararg xs: String, flag: Boolean): Int` | `([Ljava/lang/String;Z)I` | `ACC_PUBLIC, ACC_STATIC, ACC_FINAL` (BEZ `ACC_VARARGS`) |
| `fun g(a: Int, vararg xs: String, flag: Boolean = true)` | `(I[Ljava/lang/String;Z)I`; `g$default(I[Ljava/lang/String;ZILjava/lang/Object;)I` | bez `ACC_VARARGS`; tablica zostaje na swoim miejscu także w `$default` |
| `fun h(vararg xs: Int)` (ostatni) | `([I)I` | `ACC_VARARGS` |
| `fun k(vararg xs: Int, z: Int)` | `([II)I` | bez `ACC_VARARGS` |
| `fun m(vararg xs: String, cb: () -> Unit)` | `([Ljava/lang/String;Lkotlin/jvm/functions/Function0;)I` | bez `ACC_VARARGS` |
| `fun boxed(vararg xs: Int?)` (ostatni) | `([Ljava/lang/Integer;)I` | `ACC_VARARGS` |
| `interface I { fun note(vararg t: String); fun lead(vararg t: String, l: Int) }` | `note([Ljava/lang/String;)V` abstract; `lead([Ljava/lang/String;I)V` abstract | `note`: `ACC_VARARGS`; `lead`: bez |
| `class C { fun mem(vararg xs: String, flag: Boolean) }` | `([Ljava/lang/String;Z)I` | `ACC_PUBLIC, ACC_FINAL`, bez `ACC_VARARGS` |

Potwierdzenie na prawdziwych bibliotekach (`javap -v`, jary z cache Gradle):

- SQLDelight `runtime-jvm-2.4.1`, `app.cash.sqldelight.db.SqlDriver`: `addListener([Ljava/lang/String;Lapp/cash/sqldelight/Query$Listener;)V`
  flagi `0x0401` (`ACC_PUBLIC, ACC_ABSTRACT`, bez `ACC_VARARGS`), `removeListener` identycznie, a
  `notifyListeners([Ljava/lang/String;)V` flagi `0x0481` (`ACC_VARARGS`). To jest dokładnie wzorzec "ostatni vararg
  ma flagę, nie-ostatni nie ma".
- Okio `okio-jvm-3.16.0`, `okio.ByteString$Companion.of(byte...)`: `([B)Lokio/ByteString;`, `0x0091`
  (`ACC_VARARGS`). Obok niego zwykłe `of(byte[], int, int)` i `of(ByteBuffer)`.

Wniosek: **dla JVM nie-ostatni vararg to zwykły parametr tablicowy** na swojej pozycji. Kotlin ustawia
`ACC_VARARGS` tylko gdy vararg jest ostatni (VERIFIED powyżej; zasada ogólna to wniosek z pomiaru, nie z dokumentacji
kotlinc). Z Javy taka metoda jest wołana przez przekazanie `String[]` w tej samej pozycji. Primitive vararg to
tablica prymitywów (`[I`, `[B`), nie `Integer[]`; `vararg Int?` to `Integer[]` (tablica referencji).

### 1.2 Metadane Kotlina i front-endy (VERIFIED w kodzie repo)

- Vararg nie jest flagą. W `kotlin-metadata` `KmValueParameter.varargElementType` jest niepuste dokładnie dla
  vararg; w IR `IrValueParameter.varargElementType`. Oba front-endy czytają to samo pole:
  `kettle-metadata-frontend/.../MetadataTypeMapperImpl.kt:453` i `kettle-compiler-plugin/.../ir/IrModuleExtractor.kt:603`
  wypełniają `KValueParam.varargElementType` (`kettle-model/.../KotlinDecls.kt:225-230`, `isVararg = varargElementType != null`).
- `VarargIrProbeTest` (kettle-compiler-plugin, zmierzone na 2.4.0): element `echo(vararg String)` to `kotlin.String`,
  `param.type` to `kotlin.Array`; `vararg Int` ma element `kotlin.Int` i `param.type` `kotlin.IntArray`; `Pair<String,Int>`
  ma element surowy `kotlin.Pair` (argumenty generyczne w `type`).
- Informacja o pozycji vararg w deklaracji jest tylko pozycją w `valueParameters`; model nie ma osobnej flagi.

### 1.3 Co robi Scala 3 (VERIFIED, scalac 3.9.0 lokalnie)

- Nie-ostatni repeated parametr jest odrzucany przez parser:
  `def f(xs: String*, flag: Boolean)` -> `spread operator `*` not allowed here; must come last in a parameter list`.
  Reguła dotyczy każdej sekcji parametrów; repeated może być ostatni w *swojej* sekcji (`def c(flag: Boolean)(xs: String*)`
  kompiluje się, deskryptor `c(Z, scala.collection.immutable.Seq)`).
- Overloady `f(xs: Array[String], flag: Boolean)` i `f(xs: Seq[String], flag: Boolean)` współistnieją (różne erasure:
  `f([Ljava/lang/String;Z)` oraz `f(Lscala/collection/immutable/Seq;Z)`); wywołania `f(Array("a","b"), true)`,
  `f(Seq("a","b"), true)` rozstrzygają się bez dwuznaczności. To samo dla `Array[Int]` / `Seq[Int]`
  (`i([II)` i `i(Seq, I)`; w erasure `Seq<Object>`).
- Spłaszczenie przy wywołaniu: dotc erasuje `scala.<repeated>[T]` do `scala.collection.immutable.Seq`, nie do
  tablicy (repo: `Scala3TypeRef.SCALA_IMMUTABLE_SEQ`, `Scala3Tree.kt:229-232`, "measured, not assumed"; potwierdza to
  `FEATURE_PARITY.md` przypadek SQLDelight `NoSuchMethodError ... notifyListeners(scala.collection.immutable.Seq)`).
- Składnia splice zależy od wersji: od 3.4 `xs*`, poniżej `xs: _*` (RepeatedParamShapeAcceptanceTest; na 3.9.0 `: _*` pod
  `-Werror` jest błędem). To jedyna znana różnica per wersja dla wywołań, i ona dotyczy tylko kodu testowego.
- Seq -> tablica prymitywów: `Seq[Int].copyToArray(arr: Array[Int])` i `Seq[Byte].copyToArray(Array[Byte])` działają
  (uruchomione na JVM: `1,2,3` / `1,2`, scala-library 2.13.16 + scala3-library 3.9.0). Sygnatura po erasure to
  `copyToArray(Object)I`, ta sama, której używa istniejący forwarder.

### 1.4 Co dziś robi Kettle (VERIFIED w kodzie)

- Mapper odrzuca nie-ostatni vararg: `FunctionMapping.kt:260-268` (`UnsupportedConstruct.OTHER`, "not the last
  parameter"), oraz primitive-element vararg: `FunctionMapping.kt:289-300` ("JVM-primitive element type"), ten drugi
  przez `mapped.isScalaArray` z elementem w `KotlinToScala3Mapper.SCALA_PRIMITIVE_NAMES` (`KotlinToScala3Mapper.kt:94-104`).
- Pickler wymusza też od siebie: `Scala3TreePickler.kt:557-565` (`require(... param === def.params.last())`) i dla
  vararg pisze `Scala3TypeRef.repeated(elem)` zamiast typu tablicowego. Zwykły `Array[T]` w dowolnej pozycji jest
  już emitowany (negative control `countArray` w `VarargMappingTest` i `RepeatedParamShapeAcceptanceTest`).
- Forwarder: wyłącznie dla fasad modułów/pakietów. `VarargOverloadDisambiguation.descriptorsOf` (zakłada `def.params.last()`)
  liczy deskryptor fasady (Seq na ostatniej pozycji) i hosta (tablica), `varargElementInternalName` tylko dla
  tablic referencji (`isObjectArrayDescriptor`), bo `ModuleFacadeRuntimeBacking.loadArgsBridgingTrailingSeq`
  (`:140-159`) składa tablicę `ANEWARRAY` + `copyToArray` na ostatnim argumencie (`facadeParams.dropLast(1)`).
  `ACC_VARARGS` w forwarderze nigdy nie jest ustawiany (`ModuleFacadeRuntimeBacking.kt:618-620`).
- Kolizje: gdy dwa overloady vararg mają ten sam deskryptor fasady Seq, `targetNames` nadaje `@targetName`
  `name$vararg$Element`; gdy nie da się bezpiecznie, wraca "array-revert" (diagnostyka `collision`).
- Klasy i interfejsy: `CaseClassRuntimeBacking.kt:252-264` pomija forwarder z `varargElementInternalName` z komunikatem
  "Seq-to-array forwarding is implemented for module facades only; skipped". Zmierzony skutek (FEATURE_PARITY, sekcja
  SQLDelight) to `NoSuchMethodError` przy zaimplementowanym ze Scali `notifyListeners`; dodatkowo FEATURE_PARITY
  (~linia 377-386) opisuje `PriorityList` z http4k (vararg relokowany do companiona, skipowany po cichu).

## 2. Kandydackie kodowania dla vararg nie-ostatniego

Wszystkie wnioski o skutkach poniżej: kod i pomiary z sekcji 1 (VERIFIED) plus ocena (INFERRED, do spike'a).

### A) `Array[T]` na oryginalnej pozycji (bez repeated)

- Wywołanie ze Scali: `f(Array("a", "b"), true)`; dla primitive `k(Array(1, 2), 3)`. Kotlinowe `f("a","b", flag = true)` nie ma odpowiednika.
- TASTY: zwykły PARAM z `scala.Array[T]`. Emiter to już pisze (VERIFIED, pickler `:557-568`, test `countArray`). Zmiana to
  w mapperze: zamiast `refuseAndAbort` zostawić parametr `isVararg = false` z typem `Array[T]`.
- Deskryptor Scali = deskryptor hosta (`([Ljava/lang/String;Z)I`), więc forwarder fasady to istniejące
  `loadArgsBridgingNothing` bez adaptacji (INFERRED, ale deskryptory są identyczne wg 1.1). Dla składowych klas i interfejsów w ogóle nie potrzeba
  forwardera (erasure zgodne), co **od razu zamyka lukę implementacji interfejsu** dla vararg nie-ostatniego
  (FEATURE_PARITY już zauważa, że implementor "can still satisfy the JVM interface with plain
  `(Array[String], Query.Listener)` methods", czyli to jest sprawdzone w druga stronę).
- Domyślne argumenty: parametr jest zwykły, więc istniejący mechanizm default-overloadów działa bez zmian (INFERRED;
  `g$default` ma tablicę w tym samym miejscu, VERIFIED). Zmierzyć w spike'u (S2).
- Overload resolution/niejednoznaczność: brak nowych overloadów, więc brak nowych ryzyk. Dwa overloady z różnym
  elementem (`f(vararg String, Boolean)` i `f(vararg Int, Boolean)`) mają różne tablice, więc nie kolidują.
- Kompatybilność binarna: pełna (deskryptor == host). Jedyne ryzyko: użytkownik Scali oczekuje składni `T*`.
- Prymitywy: `vararg Int` -> `Array[Int]` (`[I`), `vararg Int?` -> tablica referencji; nic do adaptowania.
- Historia autorów bibliotek: Kotlin dla Javy sam ujawnia taką metodę jako `String[]` w tej pozycji (VERIFIED, 1.1);
  więc kodowanie A jest tym, co widzi Java, bez własnego wynalazku.

### B) Overload `Seq[T]` na oryginalnej pozycji, delegujący do metody tablicowej (zwykle razem z A)

- Wywołanie: `f(Seq("a", "b"), true)`; z A `f(Array(..), true)` pozostaje. Nadal nie ma `f("a","b", true)`.
- TASTY: ostatni nie jest wymagany (PARAM `scala.collection.immutable.Seq[T]`, zwykły typ). Brak nowej formy.
- Forwarder: **tak, nowy**. `loadArgsBridgingTrailingSeq` zakłada Seq na końcu (`dropLast(1)`) i `descriptorsOf`
  zakłada `params.last()`; trzeba uogólnić na dowolną pozycję (sloty lokalne, kolejność ładowania). Dla fasady to
  praca w `ModuleFacadeRuntimeBacking` + `VarargOverloadDisambiguation`. Dla składowych klas/interfejsów potrzebna
  całkiem nowa infrastruktura (CaseClassRuntimeBacking dziś nie ma tej ścieżki), np. dopisana metoda default w interfejsie
  (INFERRED, kosztowne).
- Interakcja z domyślnymi argumentami: mnożenie overloadów (Seq x podzbiory domyślnych, limit
  `MAX_DEFAULT_SUBSET_CANDIDATES = 64`, `KotlinToScala3Mapper.kt:~106-110`); kolizje erasure wymagają
  `@targetName` (`name$vararg$Element` uogólnione z "ostatni" na "dowolny"; dwa overloady `Seq[String]`/`Seq[Int]` na tej samej pozycji
  mają ten sam deskryptor `Seq` i tę samą kolizję, którą `targetNames` dziś rozwiązuje tylko dla ostatniej pozycji).
- Ryzyko dwuznaczności: przekazanie `Nil`/pustej kolekcji do `f(xs, flag)` gdy istnieją oba overloady; do zmierzenia.
  Kolizja z istniejącym overloadem Kotlina o `List<T>` na tej samej pozycji zależy od mapowania `List` (INFERRED, nie sprawdzone).
- Prymitywy: `Seq[Int]` to `Seq<Object>` z boxowanymi `Integer`; forwarder musi budować `int[]` (`NEWARRAY` zamiast `ANEWARRAY`) + `copyToArray`
  (działa, VERIFIED w 1.3), kosztem boxingu.
- Wartość: ergonomia bliższa Kotlinowi tylko częściowo (nadal jawna kolekcja), więc zysk względem A jest mały, a koszt realny.

### C) Reorder / currying: `def f(flag: Boolean)(xs: String*)`

- Wywołanie: `f(true)("a", "b")`: prawdziwy repeated, ale zmienia kolejność i kształt całkowicie. VERIFIED, że Scala to akceptuje (deskryptor `c(Z, Seq)`).
- Forwarder: zawsze potrzebny, z permutacją argumentów (JVM host ma `(Array, Z)`); dla składowych klas/interfejsów
  zmiana kolejności łamie przesłanianie (implementor Scali nie może zaimplementować metody z innym szykiem parametrów).
- Domyślne argumenty: dodatkowa sekcja parametrów psuje istniejące mapowanie defaultów (INFERRED).
- Wartość: najgorszy stosunek kosztu do zysku; nie polecam.

### D) Zostawić refused z lepszym komunikatem

- Koszt zerowy, zero ryzyka, ale zostawia 4 biblioteki (Ktor 6, MockK `mockkClass`, SQLDelight 4, Kotest 1; 134-GATE-EVIDENCE rank 2 tie)
  i blokery wywołań (SQLDelight `addListener`/`removeListener`, MockK).
- Lepszy komunikat wskazywałby obejście: "Scala 3 repeated parameter must be last; call via a `Array[T]` overload" tyle że takiego overloadu dziś nie ma, więc D bez A nie ma dokąd odsyłać.

## 3. Primitive-element vararg (`vararg x: Int` = `int[]`)

Dlaczego odrzucane (VERIFIED, kod): `FunctionMapping.kt:289-300` odrzuca, a komentarz w `KotlinToScala3Mapper.kt:94-104`
tłumaczy powód: forwarder fasady buduje tablicę z `Seq` instrukcją `ANEWARRAY`, która tworzy tylko tablice referencji
(`isObjectArrayDescriptor` w `VarargOverloadDisambiguation.descriptorsOf:76` zwraca null dla `[I`), a prymitywna ścieżka
(`NEWARRAY` + zachowanie `copyToArray` dla prymitywów) "was unmeasured". Realne skutki: Okio `ByteString.of(72, 73)` daje
`[E134] None of the overloaded alternatives of method of ... match arguments ((72 : Int), (73 : Int))`
(FEATURE_PARITY, ~linia 487); Kotest 48 wpisów (`shouldContainAll`/`shouldNotContainAll`, 133-EVIDENCE-kotest-assertions-core.md, linie 111-121).

Co to naprawia, w dwóch wariantach:

- **P1 (zalecany): zachować `T*` i dodać prymitywny forwarder.** Ostatni vararg `Byte*` pozostaje prawdziwym repeated
  (`ByteString.of(72.toByte, 73.toByte)`; literały stałe typu `72` narzucają się do `Byte` przy oczekiwanym typie, INFERRED, do zmierzenia).
  Zmiana: `descriptorsOf` zwraca element prymitywny (`B`, `I`...), `loadArgsBridgingTrailingSeq` używa `NEWARRAY T_BYTE` i
  `copyToArray(Object)I` (sygnatura jak dla referencji; zachowanie VERIFIED w 1.3), mapper zdejmuje refuse
  `FunctionMapping.kt:289-300`. Pickler już zamienia `Array[Byte]` w `<repeated>[Byte]` (`:563-565`). Dotyczy wyłącznie
  fasad (tam, gdzie działa dzisiejszy forwarder); `ByteString.of` jest w companionie, czyli w ścieżce relokowanej
  (FEATURE_PARITY ~377-386: companion nie dostaje Seq-forwardera), więc jest to osobna robota (INFERRED, ale cytuje dowód).
- **P2: kodowanie A dla prymitywów** (`Array[Byte]`): zero forwardera, deskryptor identyczny; wywołanie
  `ByteString.of(Array[Byte](72, 73))`. Jest to najtańsza droga, ale rezygnuje ze `T*`.

Granice: `vararg` elementu będącego value class (np. `vararg UserId`) pozostaje odrzucone (`FunctionMapping.kt:270-280`),
poza tym zakresem (D "value class" w notatce głównej). `vararg Int?` to tablica referencji, więc pewnie już dziś przechodzi
ścieżką referencyjną (INFERRED; zmierzyć w S5).

## 4. Interface-vararg (SQLDelight `notifyListeners`)

Co zawodzi: kotlinc kompiluje `fun notifyListeners(vararg queryKeys: String)` w interfejsie do abstrakcyjnego
`notifyListeners([Ljava/lang/String;)V` z `ACC_VARARGS` (VERIFIED, javap SQLDelight 2.4.1). Derywowany trait deklaruje
repeated parametr; dotc erasuje go do `Seq`, więc Scalowa klasa implementująca trait ma metodę
`notifyListeners(scala.collection.immutable.Seq)`, a faktyczne `notifyListeners(String[])` nigdy nie jest zaimplementowane:
`NoSuchMethodError: ... notifyListeners(scala.collection.immutable.Seq)` (FEATURE_PARITY, sekcja SQLDelight pkt 2;
134-GATE-EVIDENCE rank 11 "Interface `vararg` has no Seq-to-array runtime forwarder"). Źródło po stronie kodu: forwarder
Seq->tablica istnieje tylko dla fasad (`CaseClassRuntimeBacking.kt:255-261` pomija z komunikatem, przy
przedmiocie hosta będącym interfejsem/klasą).

Co to naprawia:

- **I1: kodowanie A dla składowych abstrakcyjnych/interfejsowych** (`Array[T]` zamiast repeated). Erasure zgodne z hostem,
  implementor ze Scali przesłania `notifyListeners(Array[String])`, brak forwardera, brak `NoSuchMethodError`. Tracimy `T*` przy
  wywołaniu na interfejsie (wywołujący pisze `driver.notifyListeners(Array("a"))`). To samo kodowanie zamyka też
  `addListener`/`removeListener`, bo są nie-ostatnie (dla nich A i interfejs to jedna zmiana).
- **I2: zachować `T*` i dopisać do interfejsu metodę default `notifyListeners(Seq)`** delegującą do tablicowej, oraz
  tablicową jako abstrakcyjną: wymaga nowej łatki klasy (default method w interfejsie, konstrukcja TASTY konkretnej metody traitu z ciałem);
  INFERRED, wysokie koszty i ryzyko `$init$`-podobnych niespodzianek (por. `QueryResult` `$init$` w FEATURE_PARITY).
- Zasada: przesłaniane (abstrakcyjne i otwarte) składowe muszą mieć erasure hosta, więc I1 jest właściwą wartością domyślną;
  `T*` zostaje dla ostatnich vararg w fasadach i konkretnych finalnych składowych, gdzie forwarder jest możliwy.

## 5. Spike pomiarowy (G2-S) i rekomendacja

### 5.1 Cel i forma

Ground truth z prawdziwym kotlinc (pinowany 2.4.0, wszystkie linie `testKt19..24` gdzie fixture ma sens) i prawdziwym
scalac (3.3.8 floor, 3.9.0, 3-next). Lokalne testy zabronione, więc: fixture-foldery w
`kettle-compiler-plugin/src/test/resources/pluginDeriveFixtures` (tryb `new-plugin-derive` oraz
`new-plugin-derive(derived-jar-mode)` dla ścieżki metadanych, jak w prawdziwych jarach; patrz README tamże:
`expect=success|compile-error|runtime-error|compile-success`), uruchamiane tylko w CI. Każdy shape ma dwa foldery
(plugin i derived-jar), bo mapper (metadata) i IR są dwoma front-endami. Wzorzec dla realnej biblioteki:
`kettle-testkit/src/test/resources/consumerFixtures/*/setup.properties` (`library=`, `mainJar=`); dla Okio i SQLDelight
istnieją już dowody w `Sqldelight...ProofTest`. Krok 0 (CI-only, bez kodu produkcyjnego): zlecić `javap -v` na
skompilowanych klasach fixture, żeby pomiar deskryptorów 1.1 został zatwierdzony na 2.4.0, a wynik dołączyć do evidence.

Zasada TDD (preferencja usera): każdy shape najpierw jako czerwony fixture z oczekiwanym wynikiem `compile-error`
(refuse/dziś), potem implementacja zmienia go na `success`; spike sam nie zmienia kodu.

### 5.2 Kształty Kotlina (11) i oczekiwane wywołania Scali

| # | Kotlin | Wywołanie Scali (po A) | Kryterium PASS | FAIL / informacja |
|---|---|---|---|---|
| S1 | `fun f(vararg xs: String, flag: Boolean): Int = xs.size` (top-level) | `f(Array("a","b"), true)` == 2 | derive bez refuse, `-Werror` kompiluje, JVM zwraca 2 jak Kotlin | `javap` fasady nie ma `([Ljava/lang/String;Z)I` |
| S2 | `fun g(a: Int, vararg xs: String, flag: Boolean = true)` | `g(1, Array("x"))`, `g(1, Array("x"), false)` | oba wywołania działają, wynik jak Kotlin (`g$default` na tablicy VERIFIED w 1.1) | brak overloadu domyślnego lub kolizja z mapperem defaultów |
| S3 | `fun k(vararg xs: Int, z: Int): Int = xs.sum() + z` | `k(Array(1,2), 3)` == 6 | `Array[Int]` na pozycji, brak boxingu, wynik 6 | refuse z powodu starego `isScalaArray` primitive-check |
| S4 | `fun h(vararg xs: Int)` oraz `object { fun of(vararg b: Byte): ByteArray }` (ostatni, prymitywny; po jednym dla `Byte/Int/Long/Boolean/Char/Double`) | P1: `h(1,2,3)`; `of(72.toByte, 73.toByte)`; P2: `h(Array(1,2,3))` | P1: forwarder `NEWARRAY`, wynik jak Kotlin, na 3.3 floor/3.9/next; P2: wynik jak Kotlin | `copyToArray` na prymitywie rozjeżdża się per wersja scala-library (dziś VERIFIED tylko 3.9.0 + 2.13.16) |
| S5 | `fun boxed(vararg xs: Int?): Int` | `boxed(1, null, 3)` | dziś przechodzi ścieżką referencyjną? zmierzyć mapowanie `Array[Integer]` vs `Array[Int \| Null]` | nieznany typ elementu w TASTY |
| S6 | `fun m(vararg xs: String, cb: () -> Unit): Int` (trailing lambda) | `m(Array("a"), () => ())` | kompiluje i wykonuje; zmierzyć, czy `Function0` mapuje się jak w S1 | niezgodność deskryptora `Function0` |
| S7 | `interface I { fun note(vararg t: String); fun lead(vararg t: String, l: Int) }` + `class Impl extends I` w Scali (SQLDelight) | `new Impl().note(Array("a"))`, `lead(Array("a"), 1)` przez typ `I` | brak `NoSuchMethodError`; metoda z Kotlina (konsument w kotlinc `val i: I = ...; i.note("a")`) woła implementację ze Scali | `NoSuchMethodError ... (Seq)` (stan dzisiejszy dla `note`) |
| S8 | `class C { fun mem(vararg xs: String, flag: Boolean): Int }`; `class P(vararg x: String)` (konstruktor) | `new C().mem(Array("a"), true)`; `new P(Array("a","b"))` | metoda i konstruktor działają; konstruktor zmierzyć osobno (nie wiem, czy mapper konstruktora ma ten sam refuse; INFERRED) | refuse w ścieżce konstruktora |
| S9 | `fun f(vararg xs: String, b: Boolean)` + `fun f(vararg xs: Int, b: Boolean)` (dwa overloady) | `f(Array("a"), true)`, `f(Array(1), true)` | oba rozstrzygają się, brak `collision` w diagnostyce | niejednoznaczność lub kolizja erasure |
| S10 | `fun <T> gen(vararg xs: T, tail: Int)` (generyk, także z ograniczeniem) oraz `fun v(vararg u: UserId, z: Int)` (value class, kontrola: ma zostać refused) | `gen(Array("a"), 1)` | generyk przechodzi (`Array[T]` przez istniejący `JvmErasure`); value class nadal diagnostyka `VALUE_CLASS` | zmiana diagnostyki value class (kolateralna) |
| S11 | Prawdziwe biblioteki (consumerFixtures): SQLDelight `SqlDriver.addListener`/`removeListener`/`notifyListeners`, Okio `ByteString.of`, MockK `mockkClass`, Kotest `byReflectionIgnoringFields`, Ktor `embeddedServer` | sztuczne wywołania Scali jak w S1/S4 przez realny jar | liczby `mapperUnsupported` spadają o dokładnie oczekiwaną liczbę wpisów (vararg-not-last 4+6+1+1, prymitywne 48+1), żadna inna kategoria się nie rusza | ruch w innych kategoriach (kolateralny) |

Test B (jeśli użytkownik zdecyduje o overloadzie `Seq`): S1b `f(Seq("a","b"), true)`; S2b z domyślnymi; S9b z kolizją
`$vararg$` dla `Seq[String]`/`Seq[Int]`; kryterium: wynik JVM jak Kotlin i brak dwuznaczności dla `f(Nil, true)`.

Kontrola kotlinc (po stronie Kotlina, w każdym shape): ten sam fixture wołany z Kotlina (`f("a","b", flag = true)`) daje wynik
referencyjny, z którym porównujemy wartość zwróconą z kodu Scali (zero rozbieżności; test jest `expected.check`).

Kryteria zbiorcze (spike jako gate): wszystkie shape'y S1-S10 przechodzą na 3.3 floor, 3.9.0 i 3-next (Faza 145); każdy red-first na
bieżącym master jest czerwony z oczekiwanym komunikatem; `expected.check` jest wartością z kotlinc; zero ruchów w innych
kategoriach sweepu (S11).

### 5.3 Rekomendacja

1. **A jako domyślna decyzja dla vararg nie-ostatniego** (`Array[T]`/`Array[Int]` na oryginalnej pozycji): brak adaptacji, deskryptor
   identyczny z hostem (VERIFIED w 1.1), działa dla fasad, klas i interfejsów bez nowej infrastruktury, naprawia SQLDelight
   `addListener`/`removeListener` i `lead`-podobne interfejsowe vararg, nie psuje domyślnych argumentów. Cena: zmiana kształtu
   wywołania (`Array(..)` zamiast `T*`), jedyny argument przeciw. To zgadza się z tym, co Kotlin robi dla Javy.
2. **Primitive-element (ostatni): P1** (zachować `T*` i dodać prymitywny forwarder `NEWARRAY`; `copyToArray` na `int[]/byte[]`
   VERIFIED), z P2 (`Array[T]`) jako fallback, gdy host nie jest fasadą (companion, klasa), tak jak w A; kolejność:
   najpierw zamknąć problem relokowanego companiona (`PriorityList`, `ByteString.Companion`), bo to jest ten sam dowód, który blokuje Okio.
3. **Interface-vararg ostatni (`notifyListeners`): I1** (kodowanie A dla składowych przesłanianych), I2 odłożyć.
4. B (overload `Seq`) traktować jako opcjonalny drugi krok po A, dopiero gdy ktoś pokaże realne zapotrzebowanie na kształt
   z kolekcją; C odrzucić; D (zostawić refused) zostaje tylko dla value-class vararg i konstruktorów, jeśli S8 pokaże problem.

Zachowanie TDD: spike (czerwone fixture) -> mapper `OTHER` refuse zdjęty dla vararg nie-ostatniego i prymitywnego -> pickler
bez zmian (A) -> forwarder prymitywny (P1) -> docs (`UNSUPPORTED_CONSTRUCTS.md` wpis `OTHER`, `FEATURE_PARITY.md`, `UnsupportedConstruct.OTHER`
liczby w gate'ach). Pamiętać o `trackedAs`/`expected.warnings` (patrz "Ordering constraints" w notatce głównej) przy zdejmowaniu refuse.

## 6. Otwarte decyzje usera

- D-3a: czy zaakceptować zmianę kształtu wywołania (`f(Array("a"), true)` zamiast `T*`) jako cenę za zdjęcie refuse (A), czy
  dokładać overload `Seq[T]` (B), czy zostawić refused (D)?
- D-3b: dla ostatnich primitive vararg w fasadach: P1 (`T*` + forwarder prymitywny, droższe, lepsza ergonomia `Okio.of(...)`) czy P2 (`Array[Byte]`, tanie)?
- D-3c: dla interfejsów: przyjąć I1 (`Array` zamiast `T*` w przesłanianych składowych, w tym ostatnich vararg jak `notifyListeners`,
  co zmienia istniejący, działający od strony wywołania kształt `T*` tam, gdzie dziś kompiluje się, choć kończy `NoSuchMethodError`) czy badać I2?
- D-3d: zakres konstruktorów (`class P(vararg x)`) i składowych klas: w tej fazie czy osobno po S8?
- D-3e: czy spike ma też zmierzyć pinowane 2.4.0 kontra 2.0.21 użyte tu lokalnie (zalecane; tu tylko lokalna kopia kotlinc 2.0.21).

## 7. Zweryfikowane vs wnioskowane (skrót)

VERIFIED (zmierzone lub zacytowane z repo): deskryptory i flagi z sekcji 1.1 (kotlinc 2.0.21 + javap SQLDelight 2.4.1, Okio 3.16.0);
błąd parsera Scali 3.9.0 dla nie-ostatniego `T*`; współistnienie overloadów `Array`/`Seq`; `Seq.copyToArray` na `int[]`/`byte[]`
(3.9.0, scala-library 2.13.16); kod mapper/pickler/forwarder z numerami linii; skutki `NoSuchMethodError` i `E134` z dowodów repo.
INFERRED: że kotlinc 2.4.0 daje te same flagi co 2.0.21; zachowanie 3.3 floor dla `copyToArray` prymitywów; zachowanie konstruktora; że
zwykłe default-overloady działają bez zmian dla `Array` na dowolnej pozycji; że `vararg Int?` idzie ścieżką referencyjną; koszty
I2/B dla klas i interfejsów; że literały stałe zawężają się do `Byte` przy `Byte*`.
