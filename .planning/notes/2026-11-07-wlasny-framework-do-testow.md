---
date: "2026-11-07 14:05"
promoted: false
---

chcilabym zwrocic uwage na stworzenie wlasnego frameworka do testow, bo slabe jest to, ze assertEquals poronuje Any, ze nie mamy assertContinas, assertNull, ze nie ma tam @IgnorableReturnValue etc

Update 2026-11-07: dorzuc też helper na "wszystkie te elementy są w tej kolekcji", żeby nie trzeba było pisać rącznie:
```
for (it in expected) {
    assertTrue(it in names, "missing $it: $names")
}
```
— w ScalaTest/Kotest to jest banalne (np. `names should contain allOf (...)` / `names shouldContainAll expected`). Realny przykład tego wzorca: `ReachFixtureHygieneTest.kt` (test "the reach construct class entries are present").
