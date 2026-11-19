# Performance rules

How to keep the work Kettle does proportional to the size of its input. Several stages once re-copied a growing
result at every level of nesting or rescanned a whole list per item. At the nesting depth of real libraries (at most 6
levels of `$` in kotlin-stdlib) that cost nothing visible; on a type chain 20000 levels deep it was nine gigabytes. The
rules below are what fixing those sites taught. Each one names the test that fails when it is broken.

The measurements behind the numbers were taken on an Apple M2 Pro with OpenJDK 21, counting the bytes the calling
thread allocated. Growth is read from the ratio of one run to the run on twice the input: about 2 is linear, about 4 is
quadratic.

See also: [`architecture.md`](architecture.md) for the pipeline stages, [`test-pins.md`](test-pins.md) for the other
kind of test that guards behaviour.

## Do not copy the result of a recursive call at every level

Do not put an immutable collection, a `ByteArray` or a `String` behind `+` around a `callRecursive`: every level then
copies everything below it. Build the children first and join once, or append to one builder passed down the recursion.

Before, from `Scala3TypeRef.toString`:

```kotlin
ref.dottedName.toString() +
    ref.typeArguments.map { callRecursive(it) }.joinToString(", ", "[", "]")
```

After, one `StringBuilder` is passed down and each level appends to it:

```kotlin
out.append('[')
for ((index, argument) in ref.typeArguments.withIndex()) {
    if (index > 0) out.append(", ")
    callRecursive(argument, out)
}
out.append(']')
```

The type pickler does the same with a `ByteRope` (a level adds its own few bytes and a reference to its children, and
the
bytes are copied once at the end), and the nested runtime backing spec builders append to one shared list.

Evidence: the growth per doubling fell from 3.65 to 4.00 down to 1.95 to 2.00 in all three places. A type chain 20000
levels deep took 9.30 GB to pickle and takes 31.8 MB. A chain of nested objects 4000 deep allocated 5.31 times the
length of its names and now allocates 1.06 times.

Guards:

- `kettle-model/src/test/kotlin/halotukozak/kettle/model/scala3/Scala3TypeRefAllocationTest.kt`
- `kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/pickle/TypeRefPickleAllocationTest.kt`
- `kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/classfile/NestedSpecAllocationTest.kt`

## Do not derive a name by re-walking its owner chain

The same quadratic shape hides in a walk up the owner chain at every level. The nested object builder now carries the
internal name of the object it visits and appends the child's simple name to it. The measurement is the 4000-deep object
chain above (595 MB before the change, 119 MB after, and the remaining allocation is the names themselves). The guard is
`NestedSpecAllocationTest`, which also bounds the allocation to twice the total length of the names.

## Intern a dotted name by segment

`NameTableWriter.qualified` used to take `substringBeforeLast('.')` for each level, which builds a prefix string per
segment and hashes it. It now interns the segments left to right and keys each entry by the references of its qualifier
and selector.

Evidence: 411 MB before and 8.69 MB after for a name of 20000 segments; growth per doubling from 3.6 to 3.9 down to 2.0.
Real names have fewer than 15 segments, so this does not show on real input.

Guard: `kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/pickle/NameTableQualifiedAllocationTest.kt`. The
bytes and indices of the table are pinned separately, so a faster version cannot change the output.

## Use an index or a map where a lookup belongs

The merge of colliding top-level function names across the facades of one package copied the host's whole method list
for each colliding name, looked contributors up with `List.contains` and rewrote each facade once per name. It now
plans every colliding name from the facades as they were and rebuilds each touched facade once.

Evidence: 110 MB before and 4.01 MB after for 50 facades with 100 colliding names; growth per doubling from 3.0 to 3.9
down to 1.7 to 2.0. On the real kotlin-stdlib the merge alone took a median 276.4 ms, so this was not only a synthetic
problem.

Guard: `kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/FacadeCollisionMergeTest.kt` (also pins the output
hashes).

## Read a class file once per pass

Do not read, parse, rewrite and write the same class again for each spec or each phase of one pass.

- The runtime backing pass kept a class with `k` specs in play for `k` reads and `k` writes. A class store now keeps the
  bytes in memory, a write only marks the path dirty, and the pass flushes each dirty path once in a `finally`, so
  classes rewritten before a failing spec still reach disk. Three specs on one class cost 1 read and 1 write instead of
  3 and 3.
  Guard: `kettle-tasty-emitter/src/test/kotlin/halotukozak/kettle/emitter/RuntimeBackingPassClassIoTest.kt`.
- Metadata extraction read and parsed every class of the target twice, once for the alias pre-pass and once for the main
  loop. The parsed classes are now shared, so reads per class go from 2 to 1.
  Guard: `kettle-metadata-frontend/src/test/kotlin/halotukozak/kettle/metadata/ModuleExtractionScansTest.kt`
  (`every class of the target is read once`).

## Iterate without a copy of the remaining list

The extraction loop took `remaining.drop(1)` for every entry, which copies the rest of the list each time. A plain `for`
loop over the entries does not. Together with the double read above, allocation went from 46.5 / 157.0 / 570.0 MB to
7.4 / 14.9 / 30.0 MB at 4000 / 8000 / 16000 classes (2.0 per doubling afterwards).

Guard: `ModuleExtractionScansTest` (allocation case), in the same file as above.

## Compute a per-unit list once and pass it

The assembler computed the runtime backing specs of every unit twice, once to write the sidecars and once to count the
expected ones. It now computes the list once and passes it on. On kotlin-stdlib that saved 66 to 72 ms and 155 MB per
derivation (293 units, 377 specs).

Guard: `kettle-consumer/src/test/kotlin/halotukozak/kettle/consumer/SpecComputationCountTest.kt` asserts that each
unit's spec function is called exactly once.

## When a loop replaces a `DeepRecursiveFunction`, say why

A `DeepRecursiveFunction` keeps a deep chain off the call stack. Where a plain loop does the same job it is simpler, and
the KDoc of the function should say in one sentence why it is a loop. `NameTableWriter.qualified` is an example: its
KDoc states that the segments are interned left to right, so a name of any depth is a loop with no call-stack depth. The
guard is the allocation test of that function above, which runs on a 256 KiB stack.

## Parallel emission

Per-unit emission runs on a bounded dispatcher (`Dispatchers.Default.limitedParallelism`, at most 4 workers by default).
Units write disjoint files and share no mutable state, and the results are awaited in unit order, so the jar, the
skipped list and the report do not depend on completion order. On kotlin-stdlib the derived jar and every `.tasty` file
are identical at 1, 2, 4 and 8 workers; the wall time of the whole derivation fell from 1264 ms to 1030 ms at 4 workers
(warm, on a busy laptop), and scaling stops at about 4 workers.

Guard: `kettle-consumer/src/test/kotlin/halotukozak/kettle/consumer/ParallelEmissionTest.kt` checks that at least two
units are inside emission at the same time and that the jars are byte-identical for 1, 2, 4 and 8 workers.

Metadata extraction and mapping stay serial on purpose. Running them in parallel could recover at most 9 to 12 percent
of
a warm kotlin-stdlib derivation, measured as an unmerged upper bound, and it would first need the shared diagnostics
list
and several mapper maps restructured. The owner decided against it.

## How to write a growth test

Measure allocation, never wall time. A wall-clock bound is a flaky test on a shared runner; an allocation count is not.

1. Run the code on a small, fixed stack with `onSmallStack`
   (`kettle-util/src/testFixtures/kotlin/halotukozak/kettle/util/OnSmallStack.kt`),
   so a recursion that stops being stack safe fails the same way on every machine. The recursion tests use 256 KiB.
2. Measure with `allocatedBytes` (`kettle-util/src/testFixtures/kotlin/halotukozak/kettle/util/AllocatedBytes.kt`)
   inside that thread. It runs the block three times unmeasured, then three times measured, and returns the smallest
   run. It counts the calling thread only, so work handed to other threads is not included: for parallel code, use the
   single-worker variant of the code under test.
3. Run two sizes where the second is twice the first and assert that the larger run allocated at most 2.2 times the
   smaller (for a loop that should be linear the real ratio is about 2.0). Use three sizes where a single step could be
   noise.
4. Add one absolute bound at the largest size, for example 100 MB for a type chain 20000 levels deep, so a constant
   factor cannot grow unnoticed.
5. Pin the output of the code under test (a hash or the exact bytes), so a faster version cannot change what it
   produces.

Check that the test fails without the fix: revert the fix, run the test alone and expect a red result with a ratio above
the bound.

## What is accepted and why

- **Name length of nested objects.** The name of a nested object contains the names of all its owners, so the length of
  the names is quadratic in depth by the class-file format. The lists around them are linear; the names are not, and are
  accepted.
- **Constructor parameters.** `CaseClassSynthesis.copyOverloads` grows quadratically in the number of constructor
  parameters, bounded by the JVM limit of 255: the worst single class allocates 58 MB, and real data classes have under
  20 parameters.
- **Default-argument overloads.** The number of overloads generated for a function with defaulted non-trailing
  parameters doubles with each such parameter, up to the cap `KotlinToScala3Mapper.MAX_DEFAULT_SUBSET_CANDIDATES` = 64
  subset candidates. Above the cap only the subsets of size 1 are generated. The worst function allocates 333K.
  Guard: `kettle-mapper/src/test/kotlin/halotukozak/kettle/mapper/DefaultOverloadSubsetCapTest.kt`.
- **Directory walks, zip reopen, attribution class re-read.** Sharing one listing of the work directory would recover
  2.75
  to 2.88 percent of a warm kotlin-stdlib derivation, reopening the zip per class read costs 0.77 to 2.3 percent, and
  the class re-read in attribution costs 0.95 percent. All are below the 3 percent line at which they would be worth a
  change; reopen one if a measurement reaches it.
- **One JVM per derived jar.** Each derived jar that misses the cache starts its own process, about 0.35 s of fixed cost
  once per jar per Kettle and Scala version. Deriving three jars in one process saved 0.708 s of 1.642 s, which is less
  than the gain that was required to justify changing the command-line contract.

Not measured: the depth of type arguments in real jars, so the type pickler is guarded against deep chains but the
depth real libraries reach is unknown.
