# 235-01 Summary: probe class path and informational plugin lanes

Status: DONE with gaps. PR #224 merged (8a9fc776f); it broke lint and detekt on main, fixed by #227 (bd1756e5c).

- arrow-core-retrofit probe now carries retrofit 3.0.0 (okhttp 4.12.0, okio 3.6.0); arrow-optics-compiler-plugin probe carries kotlin-compiler-embeddable at kettleKotlinLine24Version (extra beyond the plan: 340 unresolved Kotlin compiler classifiers).
- `arrow-optics-compiler-plugin` and `arrow-optics-ksp-plugin` are informational lanes (measured, outside totals, exempt from the gap view); `arrow-optics-compose` stays excluded.
- Before -> after (identical on Scala 3.3.9, 3.9.0, 3.10.1): retrofit front-end diagnostics 66 -> 0, scalac failures 10 -> 2, smoke NoClassDefFoundError -> ok; compiler-plugin 340 -> 0, 151 -> 5, smoke ok; ksp-plugin 0 front-end, 4 scalac, ok.
- Red on main: 3 new ArrowCensusWiringTest cases failed; Python test_compiler_plugins_are_informational failed. Green: ArrowCensusWiringTest 33 tests, test_arrow_modules.py 21 tests, test_arrow_build.py 23 tests (dashboard side).
- Residuals are existing causes: raw `CallAdapter<*,*>`/`FirClassSymbol<*>` E056 (2 retrofit, 4 compiler-plugin; the star-projection cause, fixed by #225), OpticsChecker tasty-unreadable (1, plan 03), nested data class copy owner missing (4 in ksp-plugin, plan 04). No new causes for the final plan.
- Deviations: census file edited by hand (generator hit Maven Central 429).
- Process failure: the first PR was opened after running only ArrowCensusWiringTest and ktlintCheck; detektTest and the lint version-literal step were not run locally. #224 merged before detekt reported; the agent's fix was pushed to the already-merged branch and only reached main as #227.
- NOT done: parity protocol (no PARITY file; the change is test wiring and census only), no 3-leg run of the wiring test, `arrow-failures.json` not regenerated.
- Dashboard side changes (outside the repo, backups `*.before-235-01`): `arrow-build.py`, `server.py`, `ScratchArrowConsumerDumpTest.kt` (ARROW_MODULES filter), test fixtures.
