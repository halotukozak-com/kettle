---
date: "2026-11-10"
promoted: false
---

TODO (user, 2026-11-10, "w przyszłości"): wyczyścić historię gita z całego GSD — większość commitów dotyczy plików .planning/. `.planning/` ma zostać lokalnie na dysku, ale za `.gitignore` (nieśledzone).

Co trzeba ustalić/zrobić, gdy przyjdzie czas:
- Zakres "całego gsd": `.planning/`, ewentualnie inne artefakty GSD w repo (sprawdzić `git log --diff-filter=A --name-only` pod kątem plików spoza .planning/, np. skrypty/hooki/konfig). Commity mieszane (kod + .planning) muszą zachować część kodową; commity wyłącznie-.planning znikają.
- Narzędzie: `git filter-repo --path .planning --invert-paths` (na świeżym klonie, z kopią zapasową; .planning skopiować na bok PRZED, bo filter-repo usunie je z working tree).
- Skutki: przepisanie WSZYSTKICH SHA -> force-push, każdy klon/worktree/otwarty PR trzeba odtworzyć; odwołania do SHA w .planning/ (STATE, GATE-EVIDENCE, SUMMARY — setki) przestają wskazywać na istniejące commity -> rozważyć mapowanie stary->nowy SHA (filter-repo daje commit-map) i podmianę w lokalnym .planning.
- Tagi (np. lokalny v0.20) trzeba przepisać razem z historią.
- Po przepisaniu: dopisać `.planning/` do `.gitignore`; workflow GSD przełączyć na commit_docs=false (config.json) i sprawdzić, że agenty nie próbują commitować .planning.
- Sekwencjonowanie: dopiero po zakończeniu v0.21 i bez żywych agentów/worktree; zbiega się z TODO renamem pakietu (com.halotukozak.kettle) — rozważyć zrobienie obu przy jednym przepisywaniu/force-pushu. Wymaga wyraźnej zgody usera przed force-pushem.
