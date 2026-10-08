# Superseded 2026-10-08 — architecture correction

These plans (75-02 through 75-09) and `75-RESEARCH.md` were written and (partly) executed under an
incorrect model: that the Kotlin-version matrix required rebuilding Kettle's own module graph under each
target Kotlin Gradle Plugin version (`-PkotlinVersion=1.9.25`/`2.0.21`/`2.4.x`).

The user identified the correct model: the matrix tests which `kotlinc` produced the Kotlin **input** being
derived (test fixtures, consumer-path skew jars), not which KGP version builds Kettle's own tool. Kettle's
own modules always build with Kettle's own current/latest pinned Kotlin version. Only two things vary per
Kotlin line: the out-of-process `kotlinc` that compiles consumer-path skew fixtures (unchanged, already
correct — see `75-01-SUMMARY.md`/KSKEW-01), and the in-process compiler kctfork drives for
`kettle-compiler-plugin`'s own differential tests (Phase 76).

75-02's `$$` multi-dollar-string rewrite and 75-03's `context(...)` rewrite (both done to make Kettle's OWN
source compile under older KGP lines) were reverted via `git revert` — see commits `c9b57fdc`, `dfb87791`,
`11283ca3`, `fdba2afa`. Plans 75-04 through 75-09 were never executed.

See `.planning/ROADMAP.md`'s Phase 75 section and `.planning/REQUIREMENTS.md`'s KOTVER section for the
corrected scope. Phase 75 needs replanning from here — these files are kept for historical reference only,
not as a basis for the replan (their premise is wrong).
