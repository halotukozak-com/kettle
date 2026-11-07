---
date: "2026-11-07 13:17"
promoted: false
---

Dodać utile/wrapper/extension funkcje do ZipFile w kettle-util — częsty motyw w kodzie (odczyt jarów/.class/.tasty), dużo powtarzalnych/zbędnych linii. Rozważyć razem z pomysłem na assertContains/assertEmpty-style helpery testowe (ScalaTest-like) jako wspólny wątek "ergonomia util/testów" na kolejną sesję.

Update 2026-11-07: użytkownik zaznaczył, że bardzo często powtarzają się wzorce typu `classAndTastyEntries`, `packageFacadeDirectories` — rozbudować nasz wrapper ZipFile, żeby skrócić/zunifikować ten kod. Użytkownik pyta też, czy nasz ZipFile nie mógłby być AutoCloseable (ułatwiłoby `use { }`-styl zamiast ręcznego zamykania).
