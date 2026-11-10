---
date: "2026-11-10"
promoted: false
---

TODO (user, 2026-11-10): zmiana nazewnictwa projektu.

- Pakiet: `dev.kettle` -> `com.halotukozak.kettle` (wszystkie moduły, importy, ścieżki katalogów `src/*/kotlin/dev/kettle/...`, stringi w testach/fixture'ach, `@file:` / META-INF / service files, nazwy klas w pluginach Gradle/sbt/Mill).
- Group (Maven/Gradle): `dev.kettle` (build.gradle.kts:7) -> `com.halotukozak`, tak jak w bibliotece `sure`. Uwaga: koordynaty artefaktów w README/docs/FEATURE_PARITY, CI, examples/ i plugin ID.

DECYZJA USERA 2026-11-10: pakiet to `com.halotukozak.kettle`, spójnie z innymi projektami usera (made, sure, mcodec, alpaca itd.); group `com.halotukozak`. Nic do wyjaśnienia.

Sekwencjonowanie: dotyka praktycznie każdego pliku -> robić dopiero gdy nie ma żywych agentów/brudnych plików IDE i po fazach, które masowo edytują testy (139/140/142/143). Kandydat na osobną fazę/milestone; rename katalogów przez `git mv`, parytet liczby testów przed/po per moduł.
