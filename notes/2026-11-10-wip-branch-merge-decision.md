# Decyzja: co wmergować z gałęzi `wip/main-tree-dirty-2026-11-10` (2026-11-10)

Gałąź = dawny `stash@{0}` (baza 2f662c87, 73 pliki, +659/-446). Analiza `git diff <baza> <gałąź>`, porównanie z masterem.
Nic nie scalamy jako całości. Zasada: bierzemy tylko to, co jest semantyką i da się zweryfikować w CI; formatowanie IDE odrzucamy.

## WMERGOWANE (commit z tą notatką)
- `KettleIrGenerationExtension.lastReport`: martwe pole (zero użyć w testach), usunięte.

## WARTO, ALE PÓŹNIEJ (osobny krok, nie teraz)
- `ScalaVersions` -> `ScalaVersion` (+ test) i typowane `ScalaOracle.scalaVersion: ScalaVersion`, prywatne stałe property w `ScalaOracle`.
  Dotyka wielu wywołań w testkit i testach; zrobić po Fazie 140/142, razem z TESTUTIL-03 (jednolity unwrap/typy w testach).
  Źródło: `git show wip/main-tree-dirty-2026-11-10:kettle-testkit/src/main/kotlin/dev/kettle/testkit/ScalaVersion.kt`.
- Jawne typy zwracane w `kettle-util/IO.kt`, `owner.dottedName dot simpleName` (Scala3Tree), `f.packageName dot f.fileName`
  (KModuleNormalizer), `VarargIrProbeTest.qualifiedName` jako property: drobne idiomy; do Fazy 142 jako opcjonalne.
- `ArrowSourceFixture.raiseSources/nonRaiseSources`: nieużywane poza jednym KDoc w `ArrowModuleCompileSmokeTest`; usunąć razem z poprawką KDoc w Fazie 142 (martwy kod).

## ODRZUCONE
- Usunięcie `kettle-util/src/testFixtures/.../AssertThrows.kt`: psuje TESTUTIL-01 (Faza 136 verified criterion 3).
- Cały formatowanie IDE: zawijanie łańcuchów `.a().b()` w testach mappera/emittera, `when`-gałęzie w nawiasach
  (`OverloadCollisionResolution`), `RuntimeBackingSpecTest` (łamanie literałów), `docs/FEATURE_PARITY.md` (przeformatowanie tabel,
  -150 linii bez zmiany treści).
- Zmiany w buildzie bez uzasadnienia semantycznego: repozytoria w `buildSrc/settings.gradle.kts`, lambda w `kettle-util/build.gradle.kts`,
  `implementation(kotlin("test"))` w `kettle-testkit` main (decyzja należy do Fazy 143: Kotest/Power Assert).
- `KotlinxIoCoreRealLibraryConsumerProofTest`: osłabia test (usuwa asercję z pozytywną kontrolą trzech odmów), nie brać.
- `ClassFileFacts.fieldSignatures`: brak użyć na masterze.
- `AbstractMemberDefaultArgumentAcceptanceTest` (+132): wyłącznie formatowanie, plik objęty migracją 139/140.

## Co dalej z gałęzią
Zostaje lokalnie jako źródło dla pozycji "warto, ale później". Po ich wykonaniu: `git branch -D wip/main-tree-dirty-2026-11-10`
oraz `git stash drop stash@{0}` (za zgodą użytkownika).
