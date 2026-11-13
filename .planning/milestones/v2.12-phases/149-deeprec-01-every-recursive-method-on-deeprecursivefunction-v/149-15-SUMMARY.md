---
phase: 149-deeprec-01-every-recursive-method-on-deeprecursivefunction-v
plan: 15
subsystem: kettle-mapper, kettle-compiler-plugin
tags: [deeprec, asExtension, refactor]
requirements: [DEEPREC-01]
---

# Faza 149 Plan 15: prywatne jednoargumentowe wrappery jako własności asExtension

Dwa wrappery spełniające regułę 7 protokołu (`NestedClassRouting` lokalne `renamed` i `IrModuleExtractor` prywatne `IrType.toKotlin`) są teraz własnościami typu funkcji-rozszerzenia zbudowanymi przez `asExtension()`. Miejsca wywołań bez zmian. Zero zmiany zachowania.

## Zmiany

- `kettle-mapper/.../NestedClassRouting.kt`: `fun KTypeRef.renamed(): KTypeRef = renamedRef(this)` zamienione na `val renamed: KTypeRef.() -> KTypeRef = renamedRef.asExtension()` + `import dev.kettle.util.asExtension`.
- `kettle-compiler-plugin/.../IrModuleExtractor.kt`: `private fun IrType.toKotlin(): KTypeRef = toKotlinFunction(this)` zamienione na `private val toKotlin: IrType.() -> KTypeRef = toKotlinFunction.asExtension()` + ten sam import. Trzy jednonazwowe `fun Variance/IrTypeParameter/IrValueParameter.toKotlin()` bez zmian. Kompilator przyjął mieszany zestaw (własność + funkcje rozszerzające), więc fallback nie był potrzebny.

`git diff -w` pokazuje wyłącznie import i podmianę jednej linii w każdym pliku.

## Inwentarz (ponowny grep `fun .*= .*Function(` na HEAD 57cae697)

Zgodny z planem: jedyne dopasowania reguły 7 to dwa powyższe. Pozostałe trafienia grepa (zgodne z listą KEEP planu): `MetadataTypeMapperImpl.kt:256` (`override`), `KotlinDecls.kt:114` i `Scala3Tree.kt:138` (`toString` override), `JvmErasure.kt:69`, `NameTableWriter.kt:54` (publiczne API), oraz cztery wrappery parametrowe zostawione do decyzji użytkownika (wywołanie nie jest w stylu receivera, reguła 7 pozwoliłaby tylko usunąć wrapper i przepisać miejsca wywołań): `RuntimeBackingSpecBuilders.kt` `nestedSpecsFor` (:568; `standaloneNestedModuleSpecsFor` :493 nie trafiło w grep, bo ma inną postać), `Scala3TreePickler.kt` `ownerReference` (:1385), `qualifier` (:1419) i `moduleClass` (:788, nowy wiersz względem inwentarza planu: prywatny, arność 2, więc poza regułą 7).

## Kolejność inicjalizacji (reguła 4)

- `renamed` jest lokalne w `promoteOuterTypeParams`, deklarowane zaraz po `renamedRef`, przed pierwszym użyciem w inicjalizatorze `promoted`.
- `toKotlin` jest własnością instancji `IrModuleExtractor` po `toKotlinFunction` (:618); inicjalizatory między `extractClassFunction` (:191) a nią są lambdami wykonywanymi dopiero przy wywołaniu, a całe 751 testów pluginu przeszło (brak null przy wywołaniu).

## Parytet testów (per-testcase, ten sam worktree, `149-junit-tsv.py`)

| Moduł | pre | post | diff pre vs post | diff vs 149-BEFORE |
|-------|-----|------|------------------|--------------------|
| kettle-mapper | tests=445 f=0 e=0 s=0 | tests=445 f=0 e=0 s=0 | exit 0, brak NEW/MISSING/CHANGED | exit 0 (`--allow-new-class NestedClassMappingTest DeepNestingMappingTest Scala3TypeMappingTest`), 0 wierszy nie-NEW |
| kettle-compiler-plugin (domyślne `test`, `--continue`) | tests=751 f=0 e=0 s=0 | tests=751 f=0 e=0 s=0 | exit 0, brak NEW/MISSING/CHANGED | exit 0 (`--allow-new-class DeepIrNestingTest DeepSupportRecursionTest`), 0 wierszy nie-NEW |

Gradle: `BUILD SUCCESSFUL` we wszystkich czterech przebiegach (mapper 1m19s pre / 45s post; plugin 21m30s pre / 27m16s post). Przebieg pre dla mappera został powtórzony (po zebraniu post) po wycofaniu edycji, bo pierwszy TSV pre zapisał się do złego pliku z powodu niedziałającego glob w ścieżce skryptu; oba pre mają 445 testów.

## Hand-merge: IrModuleExtractor.kt (reguła 4, plik brudny w głównym drzewie)

W głównym drzewie plik zawiera hunk użytkownika w :191 (`DeepRecursiveFunction { (irClass, site, ownerInternalName) ->` na `{ [irClass, site, ownerInternalName] ->`). Ten plan dodaje: linię `import dev.kettle.util.asExtension` (przed `import dev.kettle.util.assume`, :30) oraz podmianę linii :680 na własność. Hunki rozłączne, scalenie mechaniczne: w głównym drzewie po prostu zastosować te dwie zmiany (lub `git checkout`/merge po zatwierdzeniu własnego hunka). Plik nie był edytowany ani synchronizowany w głównym drzewie.

## Odchylenia

Brak poza uwagą o powtórzeniu pre dla mappera powyżej. Nie ruszano ROADMAP/REQUIREMENTS/STATE.
