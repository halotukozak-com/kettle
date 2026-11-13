# Phase 149 stack probe (plan 149-01)

Measured on a detached worktree of HEAD 97b56927, module kettle-model, JDK openjdk 21.0.11 (2026-04-21), macOS (Darwin 27.3.0), Gradle 9.8.2 `--no-daemon :kettle-model:test --rerun`, Kotlin source of `JvmErasure.descriptor` UNMODIFIED (plain recursion). Probe: a `Scala3TypeRef.array` nested DEPTH deep (built with an iterative fold), then `.descriptor()` called either directly on the Gradle "Test worker" thread (`default`) or on `Thread(null, body, "probe", STACK_BYTES)`; `StackOverflowError` caught. The throwaway test file was deleted and the worktree was never committed from.

## Grid, single run (overflow vs ok)

```
stack=defaultKiB depth=2000 ok len=2001 15ms
stack=defaultKiB depth=5000 OVERFLOW 3ms
stack=defaultKiB depth=20000 OVERFLOW 1ms
stack=defaultKiB depth=50000 OVERFLOW 1ms
stack=defaultKiB depth=100000 OVERFLOW 1ms
stack=defaultKiB depth=200000 OVERFLOW 1ms
stack=256KiB depth=2000 OVERFLOW 0ms
stack=256KiB depth=5000 OVERFLOW 0ms
stack=256KiB depth=20000 OVERFLOW 0ms
stack=256KiB depth=50000 OVERFLOW 0ms
stack=256KiB depth=100000 OVERFLOW 0ms
stack=256KiB depth=200000 OVERFLOW 0ms
stack=512KiB depth=2000 ok len=2001 0ms
stack=512KiB depth=5000 OVERFLOW 0ms
stack=512KiB depth=20000 OVERFLOW 0ms
stack=512KiB depth=50000 OVERFLOW 0ms
stack=512KiB depth=100000 OVERFLOW 0ms
stack=512KiB depth=200000 OVERFLOW 0ms
stack=1024KiB depth=2000 ok len=2001 0ms
stack=1024KiB depth=5000 ok len=5001 2ms
stack=1024KiB depth=20000 OVERFLOW 1ms
stack=1024KiB depth=50000 OVERFLOW 1ms
stack=1024KiB depth=100000 OVERFLOW 1ms
stack=1024KiB depth=200000 OVERFLOW 1ms
```

## Grid, 5 repeats per cell, run 1 of 2 (cells separated by `|`)

```
stack=defaultKiB depth=2000 ok len=2001 16ms | ok len=2001 6ms | ok len=2001 1ms | ok len=2001 1ms | ok len=2001 1ms
stack=defaultKiB depth=5000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 4ms
stack=defaultKiB depth=20000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
stack=defaultKiB depth=50000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 2ms
stack=defaultKiB depth=100000 OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 3ms
stack=defaultKiB depth=200000 OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 4ms | OVERFLOW 3ms | OVERFLOW 3ms
stack=256KiB depth=2000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=5000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=20000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=50000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=100000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=200000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=2000 ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms
stack=512KiB depth=5000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=20000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=50000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=100000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=200000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=1024KiB depth=2000 ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms
stack=1024KiB depth=5000 ok len=5001 0ms | ok len=5001 0ms | ok len=5001 0ms | ok len=5001 0ms | ok len=5001 1ms
stack=1024KiB depth=20000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
stack=1024KiB depth=50000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
stack=1024KiB depth=100000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
stack=1024KiB depth=200000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
```

## Grid, 5 repeats per cell, run 2 of 2

```
stack=defaultKiB depth=2000 ok len=2001 16ms | ok len=2001 6ms | ok len=2001 3ms | ok len=2001 2ms | ok len=2001 1ms
stack=defaultKiB depth=5000 OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 5ms | OVERFLOW 3ms
stack=defaultKiB depth=20000 OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 3ms | OVERFLOW 2ms | OVERFLOW 2ms
stack=defaultKiB depth=50000 OVERFLOW 2ms | OVERFLOW 2ms | OVERFLOW 2ms | OVERFLOW 2ms | OVERFLOW 3ms
stack=defaultKiB depth=100000 OVERFLOW 3ms | OVERFLOW 2ms | OVERFLOW 2ms | OVERFLOW 2ms | OVERFLOW 2ms
stack=defaultKiB depth=200000 OVERFLOW 3ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
stack=256KiB depth=2000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=5000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=20000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=50000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=100000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=256KiB depth=200000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=2000 ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms
stack=512KiB depth=5000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=20000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=50000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=100000 OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=512KiB depth=200000 OVERFLOW 0ms | OVERFLOW 1ms | OVERFLOW 0ms | OVERFLOW 0ms | OVERFLOW 0ms
stack=1024KiB depth=2000 ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms | ok len=2001 0ms
stack=1024KiB depth=5000 ok len=5001 0ms | ok len=5001 0ms | ok len=5001 0ms | ok len=5001 0ms | ok len=5001 0ms
stack=1024KiB depth=20000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 3ms
stack=1024KiB depth=50000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 2ms | OVERFLOW 1ms
stack=1024KiB depth=100000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
stack=1024KiB depth=200000 OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms | OVERFLOW 1ms
```

Run 1 and run 2 agree on every cell (ok vs OVERFLOW, ignoring timings).

## Result

- Default test-thread stack: 2000 deep does NOT overflow (ok 5 of 5, runs 1 and 2); 5000 deep overflows 5 of 5. The 2000-deep array test in JvmErasureTest is therefore NOT RED proof: it passes on plain recursion. The premise of c7e303e4 ("a 2000-deep array erases fine on the plain stack") is true as a statement and false as evidence of safety: the first overflow lies between 2000 and 5000 on the default stack.
- 256 KiB stack: every depth from 2000 to 200000 overflows, 5 of 5 in each of run 1 and run 2 (10 of 10 per cell).
- 512 KiB: 2000 ok, 5000 and above overflow. 1 MiB: 5000 ok, 20000 and above overflow.
- Time of non-overflowing cells (plain recursion, ok result): at most 16 ms (cold JIT) at 2000 deep. The converted (heap-based) version was not run here (no conversion in this plan); a `String` concatenation per level makes `descriptor` O(depth^2) in characters, about 400 million char copies at 20000 deep; each conversion plan must time its own GREEN run and shrink DEPTH if it exceeds a few seconds.

## Recommended pair

STACK_BYTES = 262144 (256 KiB)
DEPTH = 20000

Rationale: on a 256 KiB stack plain recursion overflows at the smallest measured depth (2000) and at every larger one, 5 of 5 in both runs; DEPTH = 20000 is 10x the smallest overflowing measured depth on that stack (margin against JIT inlining differences), and still above the default-stack overflow point (5000) so the same depth also overflows on the unmodified default thread. Chosen cell 256 KiB / 20000: overflow 5 of 5 in run 1 and 5 of 5 in run 2.

Note: the smallest overflowing depth on 256 KiB was not searched below 2000. If a plan finds DEPTH = 20000 too slow in the converted version it may lower DEPTH to as low as 2000 on the same 256 KiB stack, which still overflowed 10 of 10.

## Per-axis caveat

Frame size differs per axis (KTypeRef mapper, owner chain, tree children, nested classes, `toString` through `joinToString`), so each conversion plan re-measures its own axis at STACK_BYTES = 262144 first and raises DEPTH if its plain version does not overflow 5 of 5, recording the measured pair in its own SUMMARY.
