# Arrow proofs (phases 210, 211, 213) summary

Branch test/arrow-annotation-ctor-extprop-proofs (worktree .claude/worktrees/arrow-proofs), 4 commits, not pushed.

- c382ca206 annotation consumer fixtures (real RaiseDSL/DelicateRaiseApi, RequiresOptIn, explicit enum array rejected)
- 771f6bca0 type-alias receiver extension property fixtures (source + jar)
- 4002349f2 real arrow-core NonEmptyList/NonEmptySet fixture
- 984965714 docs

Findings not fixed (production, out of scope):
- Calling `size` on a real arrow.core.NonEmptyList from Scala compiles but throws NoSuchMethodError `getSize$minusimpl` at run time (hyphenated value-class `-impl` name encoded with `$minus`). The fixture avoids `size`.
- The `@JvmName` accessor on an IR-extracted extension property is no longer a limit: fixture extprop-renamed-accessor (source mode) derives it. The 213-05 claim is stale, so no docs line was written.
