# 208-02 Summary: a declared overload wins silently over an omitted-parameter overload

Status: complete. Delivered in PR #262 (merge 3ddb23f0d). Written after the fact from the PR body; numbers are the PR's own.

## Commits
- 6fddb9501 test: pin that a declared overload is the call of an omitted-parameter overload
- 60f1ec6f3 fix: let a declared overload win silently over a same-call omitted-parameter overload
- 468b76407 style: wrap the call-shape helpers and the new mapper pin
- e2703fcc5 docs: describe the declared overload winning silently
- ecda13579 test: expect fixedRate, not parZip, as the refused entry point

## What changed
`resolveDefaultOverloadCollisions` drops the synthesized overload silently when the declared overload occupying its JVM signature has the same Scala call shape (same type parameter count, suspend-ness, equal context, receiver and value parameter types after renaming type parameters by position). Refusals stay for two synthesized overloads with one erasure, for an erasure-equal declared overload with different Scala parameter types, and for constructors.

## Evidence
- Real-code fixtures `defaultarg-declared-overload-wins-suspend` and `-generic`, each with a `-jar` twin; the plugin-mode ones also assert no warning. Mapper pins added; existing pins updated; the `clash` acceptance test and the secondary-constructor control fixture unchanged and green.
- Parity on arrow-fx-coroutines 2.3.0: all 520 derived entries byte-identical by SHA-256; `[default argument]` refusals drop from 13 to 3 (the `fixedRate` ones). arrow-core (269 entries) and the stdlib derived jar digest identical.

## Left open
The 3 `fixedRate` refusals (`Long` versus `Duration` overloads Scala cannot tell apart) belong to plan 208-03.
