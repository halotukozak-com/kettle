# Pitfalls Research

**Domain:** Kettle v2.6 — adding `kotlinx-collections-immutable` as 5th production-scope jar + Function3+ Kotlin lambda bridge generator (FUNCN-01)
**Researched:** 2026-04-30
**Confidence:** HIGH (kotlinx-collections-immutable surface area verified via official kdoc + extensions.kt source; Function3+ pitfalls anchored to verified plugin source paths)

This file catalogs pitfalls SPECIFIC to v2.6's two ship-targets. Generic Kotlin/Scala interop pitfalls (boxing, mangled names, opaque types) are documented in v1.0–v2.5 milestone history. New surface this milestone is small and well-scoped — most pitfalls below are integration risks where existing v2.5 invariants could regress, not architectural unknowns.

## Critical Pitfalls

### Pitfall 1: Maven artifact ID mismatch — `kotlinx-collections-immutable` vs `kotlinx-collections-immutable-jvm`

**What goes wrong:**
sbt fails to resolve the dependency, OR resolves but pulls a klib (Kotlin Native bytecode) that has no `@Metadata` JVM bytecode and produces 0 generated extensions. The MilestoneGateTest then fails GATE-03 (method count drops) without a clear error.

**Why it happens:**
`kotlinx-collections-immutable` is an MPP (Multiplatform) artifact. Gradle resolves it via Gradle Module Metadata to platform variants automatically; sbt does not. The existing 4 jars in `build.sbt` all use the explicit `-jvm` suffix:
- `kotlinx-datetime-jvm` (build.sbt:27)
- `kotlinx-io-core-jvm` (build.sbt:28, 89)
- `arrow-core-jvm` (build.sbt:25, 51, 67)

A v2.6 author copy-pasting the README example will write `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable" % "0.4.0"` (no `-jvm`), getting either resolution failure or a metadata-only artifact.

**How to avoid:**
- Phase plan must specify `"org.jetbrains.kotlinx" % "kotlinx-collections-immutable-jvm" % "0.4.0"` explicitly in `plugin/Test`, `runtime/Test`, AND `example/libraryDependencies` (3 sites — same pattern as kotlinx-datetime-jvm).
- Add a TestUtils resolver for the new jar, mirroring `TestUtils.kotlinxIoCoreJar` (plugin/src/test/scala/kotlininterop/TestUtils.scala:28). Predicate: `f.getName.startsWith("kotlinx-collections-immutable-jvm-0.4")`.
- Verify post-resolution: `find ~/Library/Caches/Coursier -name "kotlinx-collections-immutable-jvm-*.jar"` must list a non-zero `.jar` (not `.klib`).

**Warning signs:**
- `MetadataReader.scanJarFull` returns `ScanResult(Nil, Nil)` for the new jar in `GeneratorMain.scala:32-37` (caught by NonFatal handler — silent skip)
- `TestUtils.kotlinxCollectionsImmutableJar` resolution fallback hits `sys.error("Cannot find ... jar")`
- Generated method count delta is 0 vs 4-jar baseline

**Phase to address:**
Phase plan covering `dependency wiring` (likely the first phase). Verify before any pipeline work — MetadataReader must report nonzero extension functions from the new jar.

---

### Pitfall 2: Sealed-interface mirror generation collides with `ImmutableList` / `PersistentList`

**What goes wrong:**
`SealedClassGenerator.scanJar` (plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala:29) discovers Kotlin sealed interfaces (`ImmutableList`, `ImmutableSet`, `ImmutableMap`, `PersistentList`, `PersistentSet`, `PersistentMap`, `PersistentCollection`) — kotlinx-collections-immutable made these all `sealed interface` (issue #147 closed). The current heuristic at line 109 has:

```scala
|| s.simpleName.endsWith("List")
```

This skips sealed classes whose subclasses end in "List" — incidentally protecting against arrow's `NonEmptyList`. ImmutableList subclasses include `PersistentList`, `PersistentVector`, `SmallPersistentVector` — the *subclass* simpleNames are not "...List" universally, so the filter does NOT skip; mirror generation proceeds and emits invalid Mirror.Sum givens for sealed interfaces with mixed structural shapes.

**Why it happens:**
The skip filter at SealedClassGenerator.scala:107-110 was tuned to v2.5's 4 jars. Adding a 5th jar with seven new sealed interfaces (especially generic ones with type parameters like `PersistentList<E>`) exposes filter gaps that were never tested. `Impl` filter (line 105/108) catches some but not all internal subclasses.

**How to avoid:**
- Phase plan must run a one-time SealedClassGenerator probe against the new jar BEFORE pipeline integration; print the discovered `SealedClassInfo` list to stderr.
- Decide per-interface: skip via `simpleName.endsWith` extension OR allow if Mirror.Sum given compiles via CompileTestHarness Pass 2.
- Conservative default: extend the line 107-110 skip predicate with `|| s.className.startsWith("kotlinx/collections/immutable/")` — Mirror.Sum givens are an opt-in feature, missing some is harmless; emitting broken givens is a build failure.

**Warning signs:**
- `Generated N mirror files` count jumps unexpectedly when 5th jar is added (e.g. 5 → 12)
- `compile-failures.txt` mentions `Mirror.Sum`, `MirroredElemTypes`, or `given _mirror_` lines
- Any error mentioning `PersistentVector` / `SmallPersistentVector` (v2.5 4-jar pipeline never sees these names)

**Phase to address:**
First phase that integrates the jar into the pipeline — same phase where the Maven artifact is wired (probe SealedClassGenerator output as part of the integration). DO NOT defer to the post-integration debug pass — sealed interface mirror failures appear as compile errors, blocking the pipeline.

---

### Pitfall 3: Avoidable-skip == 0 invariant breaks silently because `MissingFacadeMethod.isAvoidable = false`

**What goes wrong:**
v2.5 Plan 33-02 flipped `SkipReason.MissingFacadeMethod.isAvoidable` to `false` (see PROJECT.md:127 "MissingFacadeMethod" line + MilestoneGateTest.scala:189 comment). New methods from kotlinx-collections-immutable that fail BytecodeVerifier (no JVM static found, e.g. inline-only) get classified as MissingFacadeMethod and counted as INHERENT — but the underlying generation path may be fixable. The avoidable count stays at 0 (gate passes) while real coverage gaps exist.

**Why it happens:**
The reclassification in Plan 33-02 was correct for the v2.5 4-jar surface (every MissingFacadeMethod case was structural after Phase 32-33 closed inline-body and Function2-bridge cases). On a NEW jar, the historical analysis hasn't been done — every MissingFacadeMethod entry is suspect until proven structural. The hard gate `avoidable == 0` no longer detects "we shipped a method we could have generated."

**How to avoid:**
- Add a v2.6-specific gate: `MissingFacadeMethod.size from kotlinx-collections-immutable jar` printed to stderr by GeneratorMain; phase plan requires categorizing every entry as either (a) structural-inherent (rationale documented), (b) deferrable to v3 (filed as tech debt), or (c) generates via Function2/Function3+ bridge / inline body decompiler.
- Print extension counts per-jar in a pre/post-Phase comparison table. Drop in coverage on the existing 4 jars must be ZERO.
- Do NOT rely on `MilestoneGateTest GATE-01a` (`avoidable <= 15`) alone — that threshold is satisfied trivially by reclassified categories.

**Warning signs:**
- `MissingFacadeMethod` count grows by ≥ N where N matches the count of inline-only fns in kotlinx-collections-immutable (`extensions.kt` has 78 extension fns; many are inline)
- Extension-method-count delta vs Kotlin source-level extension count is suspicious (fewer than ~70 generated from a jar that has 78 documented extensions = under-coverage)

**Phase to address:**
Same phase as kotlinx-collections-immutable integration. Investigation phase output: an explicit per-method status table in the phase summary doc. New gate test (`GATE-COV-IMMUT`): asserts ≥ N methods generated from the new jar's facade classes (e.g. `kotlinx/collections/immutable/ExtensionsKt`), set after empirical baseline measurement.

---

### Pitfall 4: `mutate(mutator: (MutableList<E>) -> Unit)` is Function1 — Function3+ work won't unblock it

**What goes wrong:**
The `mutate` extension on `PersistentList<E>` / `PersistentSet<E>` / `PersistentMap<K,V>` is the most idiomatic kotlinx-collections-immutable API. A reasonable assumption is "v2.6 ships Function3+ bridge → enables more lambda extensions including `mutate`." This is wrong: **`mutate` takes Function1**, not Function3+. The arity 1 path (CodeGenerator.scala:898-901) already handles it — but `mutate` is `inline` and has a `(MutableList<E>) -> Unit` return type that wraps `Unit`, which interacts with the existing `!p.paramType.isNullable && fn.isInline` guard at CodeGenerator.scala:1299.

If the v2.6 author plans coverage assuming Function3+ unblocks `mutate` while delaying its emission, they'll over-scope FUNCN-01 and miss easy wins from existing arity-1 path.

**Why it happens:**
The v2.6 milestone description groups "kotlinx-collections-immutable + Function3+" as a single ship target. Author may conflate them. Verified via official extensions.kt: 78 extension functions, `mutate` x3 (List/Set/Map) all use Function1, no extension function in the public API uses Function3+.

**How to avoid:**
- Phase plan must explicitly document: "Function3+ bridge does NOT unblock kotlinx-collections-immutable methods (none use Function3+). Function3+ is shipped for FUTURE downstream user lambdas / non-immutable-collections jars."
- `mutate` coverage validation belongs to the kotlinx-collections-immutable integration phase, NOT the Function3+ phase. Validate via example/test:
  ```scala
  val list = persistentListOf(1, 2, 3)
  val updated = list.mutate(mutator => { mutator.add(4); mutator.remove(1) })
  ```

**Warning signs:**
- Phase plan for Function3+ references `mutate` as a target use case
- Generated `kotlinx_collections_immutable_extensions.scala` does NOT contain `def mutate` after Pitfall 1 + 2 are resolved (problem is upstream — `isSimpleType` arity guard or `isInline` body decompilation)
- Tests for FUNCN-01 import kotlinx.collections.immutable

**Phase to address:**
Phase plan documentation phase (whichever is first). Both phases (integration + FUNCN-01) must clearly delineate which methods are unblocked by which work.

---

### Pitfall 5: `removeAll(predicate: (E) -> Boolean): PersistentList<E>` — same-receiver-type generic threading edge case

**What goes wrong:**
`PersistentList<E>.removeAll(predicate: (E) -> Boolean): PersistentList<E>` is a member function that returns the receiver type with the same type parameter. Existing `WrapperGenerator` generic threading (validated for `kotlin.Result<T>` in v2.0; for arrow NEL in v2.2 NEL-01..06) was tested where the receiver is an inline class. PersistentList is NOT an inline class — it's a sealed interface. The generic threading path runs through CodeGenerator (not WrapperGenerator), specifically the `genericFns / simpleFns` partition at CodeGenerator.scala:331 and 424. Generation succeeds for the static body, but the JVM static signature is `removeAll(PersistentList, Function1)` returning `PersistentList` (raw, not parameterized) — same class file as `removeAll(Collection<E>): PersistentList<E>`, the elements-overload also on PersistentList.

JVM type erasure collapses the two `removeAll` overloads to:
- `removeAll(PersistentList, Collection): PersistentList`
- `removeAll(PersistentList, Function1): PersistentList`

These don't collide on JVM signature (Collection vs Function1 are different ref types) but the dedup logic at CodeGenerator.scala:1582-1592 (referenced from `dedup typeKey`) may or may not preserve them. v2.5 Plan DECOMP-06 noted: "dedup typeKey includes type arguments to prevent BigDecimal/BigInteger collapse" — but if `typeKey` only sees outer types (Collection, Function1) without unwrapping the type arg, both overloads survive; if it considers Function1's argument types vs Collection's element type, could collapse incorrectly.

**Why it happens:**
- Predicates and Collections both parameterize over `E`, but JVM signatures differ.
- v2.5 dedup tested with primitive vs boxed (BigDecimal vs BigInteger), not Function1 vs Collection.
- Generic threading + `usesTypeParam` in WrapperGenerator (Plan NEL-04) was confirmed-correct only for NEL receivers; PersistentList receivers go through a different code path (member function vs extension function vs inline class member).

**How to avoid:**
- Phase plan must add an integration test that generates BOTH overloads:
  ```scala
  list.removeAll(java.util.Arrays.asList(1, 2, 3))      // Collection overload
  list.removeAll(_.intValue() > 2)                       // predicate overload
  ```
- Diff `kotlinx_collections_immutable_extensions.scala` for two distinct `def removeAll(` lines.
- If only one survives, inspect dedup `typeKey` construction and consider widening to include Function-vs-Collection distinction (similar to Phase 32-DECOMP-06 widening for BigDecimal/BigInteger).

**Warning signs:**
- Generated file has only one `def removeAll` (likely the Collection overload, since Function1 path is more recent)
- Stderr mentions "OverloadConflict" for `removeAll` / `retainAll`
- Tests `list.removeAll(predicate)` fails to type-check (Scala compiler says `predicate: java.util.Collection` expected)

**Phase to address:**
Same phase as kotlinx-collections-immutable integration. Critical: predicate-removeAll/retainAll are the ONLY non-Function1-trivial methods in the new jar; if they don't generate, the jar adds little value over java.util.Collection.

---

### Pitfall 6: ImmutableList<E> mapped to java.util.List<E> via `deriveCollectionMapping` — semantic mismatch

**What goes wrong:**
`TypeMapper.deriveCollectionMapping` (TypeMapper.scala:164-172) auto-maps `kotlin/collections/X` → `java.util.X`. ImmutableList is in `kotlinx/collections/immutable/ImmutableList` — does NOT match the `kotlin/collections/` prefix, so falls through to the default fallback `name.replace('/', '.')` → `kotlinx.collections.immutable.ImmutableList`. **This is correct.**

The pitfall is the OPPOSITE: a naive author may add ImmutableList to a new "smart-derive" rule mapping it to `java.util.List`, reasoning "ImmutableList is a List, just like kotlin/collections/List". This is incorrect because:
- `PersistentList.builder()` returns a `PersistentList.Builder<E>` extending `MutableList<E>` — semantics depend on Kotlin's MutableList contract
- The `mutate` extension's mutator receives `MutableList<E>` — if ImmutableList is mapped to `java.util.List`, the mutator parameter type becomes `java.util.List` (not MutableList), losing add/remove access
- v2.4 deriveCollectionMapping rule was designed for `kotlin/collections/*` (interfaces with direct JVM equivalents) — kotlinx.collections.immutable types have NO JVM equivalent

**Why it happens:**
- Cargo-cult extension of v2.4 cleanup rules.
- Author sees "List" and "Iterable" in the type hierarchy and tries to flatten.
- TypeMapper.scala:131-132 comment "kotlin/collections/* and kotlin/{Throwable,Exception,Error} are handled by deriveCollectionMapping" may invite extension to other namespaces.

**How to avoid:**
- Phase plan must explicitly state: "`kotlinx/collections/immutable/*` types map to themselves (FQN), NOT to java.util.* via deriveCollectionMapping." Add a unit test in `TypeMapperTest` asserting:
  ```scala
  TypeMapper.toScala(KotlinType("kotlinx/collections/immutable/ImmutableList")) shouldBe "kotlinx.collections.immutable.ImmutableList"
  ```
- Code review checkpoint: any new entry in `classNameMap` (TypeMapper.scala:106-139) or `jvmCollectionNames` (TypeMapper.scala:153-162) for kotlinx.collections.immutable is a red flag.

**Warning signs:**
- `mutate` example fails: `error: value add is not a member of java.util.List[E]`
- Diff of generated extensions shows `java.util.List` where the docs say `ImmutableList`
- New entries in `TypeMapper.scala:classNameMap` referencing `kotlinx.collections.immutable.*`

**Phase to address:**
First phase of v2.6 (artifact integration). TypeMapper unit-test guards added before any pipeline work.

---

### Pitfall 7: Function3+ bridge — high-arity FunctionN wrapper compilation untested on Scala 3.8.3

**What goes wrong:**
`adaptFunctionArg` at CodeGenerator.scala:902-909 already handles arity 2..22 via `functionNWrapper`. The unit `arity` value comes from `kt.arguments.size - 1` (CodeGenerator.scala:893). For `(A, B, C) -> D`, arity=3; the `kotlin.jvm.functions.Function3[Any, Any, Any, Any]` wrapper is generated. This already compiles per v2.5 line edit Plan 33-01 ("supports arity ≤ 22").

The pitfall: Scala 3 anonymous-class compilation for high-arity FunctionN (>15) sometimes interacts unpredictably with Dotty's tuple representation (TupleXXL transformation kicks in at Tuple23). v2.5's Plan 33-01 deliberately STOPPED at validating arity 2 (`zip` / `zipWithNext`) and deferred Function3+ to v2.6 — even though the code path "supports arity ≤ 22" (CodeGenerator.scala:903 comment), it was never compile-tested at arity > 2.

The author may believe FUNCN-01 is "already done" because the code path exists. They'll then ship without compile-testing higher arities and discover ICE / compile error in user code only later.

**Why it happens:**
- v2.5 Plan 33-01 only edited 3 lines (isSimpleType, adaptFunctionArg arity branch, missingJvmClassMethods). No high-arity validation was performed because the production scope had no Function3+ users.
- Scala 3.8.3 has known issues with very high-arity Function types — the boundary where TupleXXL representation engages is empirical and version-sensitive.

**How to avoid:**
- Phase plan must include compile-test of synthetic arity-3, arity-5, arity-10, arity-22 fixtures.
- Synthetic Kotlin source compilation OR pre-compiled fixture jar — see Pitfall 10.
- For Production scope: scan all 5 jars for Function3+ extension fns; assert ≥ 0 unique-arity hits; DO NOT ship arity ≥ 16 emission unless validated.

**Warning signs:**
- compile-failures.txt mentions "TupleXXL", "anonymous class", or "FunctionN with N >= N"
- CompileTestHarness throws BeforeCompiler stage exceptions when testing Function22 wrappers
- Generated wrapper for Function22 has `new kotlin.jvm.functions.Function22[Any, Any, ..., Any]` — Scala 3 emits warnings about TupleXXL / Tuple representation

**Phase to address:**
FUNCN-01 phase. Empirical compile probe at start: generate a single Function3, Function5, Function10, Function15, Function22 wrapper and run CompileTestHarness against each. If any fails, lower the supported arity ceiling explicitly (e.g. `arity >= 2 && arity <= 12`) with a comment.

---

### Pitfall 8: Function3+ requires `ext.isInline` — non-inline extensions silently skipped

**What goes wrong:**
`isSimpleType` at CodeGenerator.scala:1294-1305 has the arity guard:
```scala
(p.paramType.isFunctionType && ext.isInline && p.paramType.arguments.nonEmpty && !p.paramType.isNullable) ||
```

The `arguments.nonEmpty` check passes for ANY arity ≥ 0. The arity-specific dispatch happens in `adaptFunctionArg` (line 893: `arity = kt.arguments.size - 1`). The pitfall: `isSimpleType` does NOT check `ext.isInline` for non-Function-typed params (correct), but DOES require `ext.isInline` for Function params. If a hypothetical kotlinx-collections-immutable extension fn is **non-inline** and takes a Function3, it gets classified as `UnboundTypeParam` (CodeGenerator.scala:169) and skipped silently.

Verified via official extensions.kt: NO non-inline Function-typed extensions exist in kotlinx-collections-immutable (all are `inline`). But if this assumption breaks for a future jar OR the author misreads kdoc and thinks non-inline Function3 is supported, FUNCN-01 will appear to work but silently skip cases.

**Why it happens:**
The `ext.isInline` requirement is a v1.1+ artifact: function-type params require `inline` for ?=> context-function syntax. Function3+ does NOT use ?=> (only extension function types do, which are arity 1 with receiver). So strictly speaking, `ext.isInline` is unnecessary for non-extension Function3+ params — but loosening this requires careful audit.

**How to avoid:**
- Phase plan for FUNCN-01 explicitly documents: "Function3+ bridge requires `ext.isInline = true`. Non-inline Function3+ extensions are NOT supported in v2.6 (defer to v3 with rationale: requires loosening isSimpleType's `ext.isInline && p.paramType.isFunctionType` invariant which has untested interaction with reflection dispatch on inline-vs-non-inline statics)."
- Add `SkipReason` filter assertion: scan all 5 jars; report any `isInline=false && Function3+` cases as "NEW SkipReason category candidate" requiring explicit decision.

**Warning signs:**
- `UnboundTypeParam` skips for kotlinx.collections.immutable methods with Function3+ params (silent skip — current isSimpleType returns false)
- Phase 4-jar baseline `UnboundTypeParam` count and 5-jar count differ by methods that were never UnboundTypeParam-related

**Phase to address:**
FUNCN-01 phase. Audit-and-document phase output: explicit decision matrix for each (isInline, arity) pair.

---

### Pitfall 9: example/ module compile-test ICE from kotlinx-collections-immutable runtime classfile metadata

**What goes wrong:**
v1.1 Constraint (PROJECT.md:131): "Scala 3 classfile encoding: kotlin.time.Duration.class triggers fatal compiler error when scanned — relay pattern required". Adding kotlinx-collections-immutable to `example/libraryDependencies` puts its 7 sealed interfaces + their internal implementation classes (`PersistentVector`, `SmallPersistentVector`, `TrieNode`, etc.) on the example module's compile classpath. If ANY classfile in this jar triggers a similar Dotty ICE (cyclic-ref, classfile reader), example/compile fails — and it's not Kettle's fault.

**Why it happens:**
- kotlinx-collections-immutable uses `internal` modifier extensively + sealed interfaces with parameterized subclasses. The Kotlin metadata-format parameterization can trip Dotty in unpredictable ways.
- Internal subclasses with star-projected type parameters were the cause of v1.1's `kotlin/Result<T>` opaque-type complications.
- v2.5 already saw a similar issue with `ULongProgression` (PROJECT.md "Constraints" — Scala 3 classfile encoding).

**How to avoid:**
- Phase plan first step: add kotlinx-collections-immutable to example/libraryDependencies WITHOUT generating any extensions; run `sbt example/compile`. If this fails, the issue is upstream (jar incompatibility), and the milestone needs a relay pattern from day 1.
- If example/compile succeeds with the dep but no extensions, then the kettle generator can run safely.
- Document the precedent in a v2.6 RESEARCH section: this is the kotlin.time.Duration / ULongProgression pattern revisited.

**Warning signs:**
- `sbt example/compile` fails with "ClassfileFormatException", "cyclic reference involving ...", or "TypeError" mentioning kotlinx.collections.immutable.* without ANY kettle-generated files in scope
- ScanResult succeeds but CompileTestHarness rejects all generated files for the new jar
- ICE error message mentions `Trie`, `Persistent`, or the specific generic-bound names from kotlinx.collections.immutable

**Phase to address:**
First phase of v2.6 (artifact integration). Smoke-test step: add dep + run `sbt example/compile` BEFORE any plugin/scala edits. If smoke fails, milestone scope changes.

---

### Pitfall 10: Synthetic Function3+ test fixture — no Kotlin compilation infrastructure exists

**What goes wrong:**
FUNCN-01 needs end-to-end validation: a Kotlin extension function `fun <A,B,C,R> something.foldLeftWith(seed: A, f: (A, B, C) -> R): R` compiled to bytecode + scanned + generated + compiled-tested. The kettle repo has ZERO Kotlin source files (`find ... -name '*.kt'` returns nothing) and NO sbt-kotlin plugin (`project/plugins.sbt` has no Kotlin compiler integration). The author may attempt to write a synthetic Kotlin source file as the test fixture — which the build cannot compile.

**Why it happens:**
- v1.0–v2.5 milestones all relied on real production jars (kotlin-stdlib, arrow, etc.) for end-to-end validation. Synthetic Kotlin fixtures were never needed.
- kotlinx-collections-immutable has no Function3+ public extensions (verified). For FUNCN-01 to ship validated, the author needs synthetic test fixtures — first time in project history.

**How to avoid:**
Three viable options, ranked:
1. **Pre-compiled fixture jar** (recommended): write a tiny Kotlin source file once, compile it OUTSIDE sbt with `kotlinc`, commit the resulting `.jar` into `plugin/src/test/resources/`, load it via TestUtils. Zero ongoing build complexity.
2. **Add sbt-kotlin plugin**: large infrastructure change; pulls in Kotlin compiler as dev dependency. Adds 30–60s to clean builds. Justified ONLY if v3 envisions synthetic-fixture-driven testing for many features.
3. **Hand-written `.class` file generation** via ASM: matches existing project skill set (BytecodeVerifier, MetadataReader use ASM); but assembling a Kotlin `@Metadata` annotation by hand is fragile.

**Warning signs:**
- Phase plan mentions "Kotlin source file in plugin/src/test/" — this won't compile
- Author proposes `sbt-kotlin-plugin` addition without measuring build-time impact
- Test fixture ends up being a giant string of bytecode hex literals (option 3 gone wrong)

**Phase to address:**
FUNCN-01 phase, decision point at start. Recommend Option 1 (pre-compiled fixture jar) — no precedent, but lowest ongoing maintenance cost.

---

### Pitfall 11: MilestoneGateTest 4-jar → 5-jar extension reveals classloader-order regression in InlineClassMangledMethod

**What goes wrong:**
MilestoneGateTest GATE-01b (MilestoneGateTest.scala:144-149) explicitly documents:
> "Arrow-core adds ~11 more (NonEmptyList/NonEmptySet mangled operators) that appear only in the full test suite run due to classloader-order differences in WrapperGenerator's hasConflictingKotlinClassfile detection. Production (7-jar pipeline with arrow-atomic/arrow-annotations) handles these correctly. Threshold: < 15 allows the arrow-specific gap."

Adding a 5th jar shifts classloader URL ordering. The "< 15" threshold was set with arrow's 11 in mind + 4 tolerance. New jar may push it to ~14 or trigger different InlineClassMangledMethod cases — false positive failure.

**Why it happens:**
`hasConflictingKotlinClassfile` detection in WrapperGenerator is order-dependent (per the cited test comment). New jar = new URLClassLoader entry = new ordering = potentially different conflict-detection outcome.

**How to avoid:**
- Phase plan: when extending MilestoneGateTest to 5 jars (adding `TestUtils.kotlinxCollectionsImmutableJar` to the `jars` list at MilestoneGateTest.scala:47-52), run the test in isolation (`sbt 'plugin/testOnly *MilestoneGateTest*'`) AND in full suite (`sbt plugin/test`).
- Document the 5-jar `InlineClassMangledMethod.size` as a new baseline. Update threshold conservatively (e.g. `< 20` if 5-jar baseline is 14).
- Tighten `< 15` to a per-jar contributor breakdown rather than a single threshold.

**Warning signs:**
- GATE-01b passes when run alone, fails when run after other tests (or vice versa)
- `InlineClassMangledMethod.size` count from MilestoneGateTest differs run-to-run
- New offenders in stderr that aren't NEL/NES (which are the documented-deferrable arrow gap)

**Phase to address:**
The phase that extends MilestoneGateTest to 5-jar scope — likely the integration phase. Documentation deliverable: post-integration baseline `InlineClassMangledMethod.size` recorded in PROJECT.md "Validated in v2.6".

---

### Pitfall 12: Nested-class `$` in receiver name — `PersistentList$Builder` parses as scalameta infix operator

**What goes wrong:**
`PersistentList.Builder<E>` is `kotlinx/collections/immutable/PersistentList$Builder`. Kotlin metadata represents nested classes with the `$` separator. When MetadataReader scans this nested class as a separate `KotlinExtensionFunction` receiver, the receiver className is `kotlinx/collections/immutable/PersistentList$Builder`. Generated Scala FQN should be `kotlinx.collections.immutable.PersistentList.Builder` — the `$` must become `.` for valid Scala syntax.

`TypeMapper.mapClassName` (TypeMapper.scala:174-182) does NOT currently transform `$`:
```scala
.getOrElse(name.replace('/', '.'))    // line 181 — only / → .
```

The legacy `TypeMapper.jvmToScalaClass` (line 214-215) DOES `replace('$', '.')` but it's not on the main path used by extension generation. Generated text contains literal `$` which scalameta `parseFqn` interprets as part of an identifier — but Scala 3 compiler rejects it as a method-syntax operator. CompileTestHarness flags the file as a failure.

**Why it happens:**
- v2.5 and prior never generated extensions on Kotlin nested classes with `$` separator at the FQN level. Inline classes use `-impl` suffix on the *method* name, not nested classes.
- kotlin-stdlib does have `Map$Entry` but `deriveCollectionMapping` (TypeMapper.scala:153-162) maps it to `java.util.Map.Entry` via the explicit `Map.Entry` allowlist entry — so `$` was avoided by lucky special-casing, not by general handling.
- kotlinx-collections-immutable has 3+ nested Builder interfaces (`PersistentList$Builder`, `PersistentSet$Builder`, `PersistentMap$Builder`) — first encounter of nested non-allowlist classes.

**How to avoid:**
- Phase plan: probe `MetadataReader.scanJarFull` against kotlinx-collections-immutable; print all distinct receiver className values. Any containing `$` is a flag.
- Add explicit `$` → `.` transformation in `mapClassName` fallback: `name.replace('/', '.').replace('$', '.')` — but verify this doesn't regress existing 4-jar behavior. Add unit test for `Map$Entry` pre-edit (asserting current `java.util.Map.Entry`) and for `PersistentList$Builder` post-edit (asserting `kotlinx.collections.immutable.PersistentList.Builder`).

**Warning signs:**
- Generated file contains `extension (self: kotlinx.collections.immutable.PersistentList$Builder[E])` — literal `$` is an error
- compile-failures.txt mentions `not found: type Builder$` or `expected type, found infix expression`
- scalameta parseFqn returns `Type.Name("PersistentList$Builder")` instead of `Type.Select(...)`

**Phase to address:**
Same phase as kotlinx-collections-immutable integration. Audit-receiver-name step before pipeline emission.

---

## Technical Debt Patterns

| Shortcut | Immediate Benefit | Long-term Cost | When Acceptable |
|----------|-------------------|----------------|-----------------|
| Suppress new sealed interfaces via blanket `kotlinx/collections/immutable/` filter in SealedClassGenerator | Fast unblock for Pitfall 2 | Mirror.Sum givens for legitimate ADTs lost; no v3 path to refine | Acceptable if Mirror.Sum is not a v2.6 feature goal — document explicitly |
| Add `ext.isInline` requirement for Function3+ (status quo) | Maintains existing isSimpleType invariant | Function3+ on non-inline extensions silently skipped | Acceptable if no production-scope cases exist (verify by scanning all 5 jars) |
| Defer arity > 12 in adaptFunctionArg explicitly | Avoids untested Scala 3 ICE risk | Future jars with Function16+ extensions silently skipped | Acceptable if compile-test fails at arity ≥ N — document floor |
| Skip pre-compiled fixture jar; rely on production-jar-only validation | No new build infrastructure | FUNCN-01 has no synthetic edge-case coverage; future Function3+ regressions silent | Never acceptable for FUNCN-01 — Function3+ has no production-scope users yet |
| Reclassify any new SkipReason from kotlinx-collections-immutable as `inherent` to keep avoidable == 0 | Trivially satisfies GATE-01a | Coverage gaps masked; Pitfall 3 manifests | Acceptable ONLY after explicit per-method audit confirms structural |

## Integration Gotchas

| Integration | Common Mistake | Correct Approach |
|-------------|----------------|------------------|
| sbt Maven dep declaration | `kotlinx-collections-immutable` (no `-jvm`) | `kotlinx-collections-immutable-jvm` (Pitfall 1) |
| TestUtils jar resolver | Reuse stdlib regex pattern verbatim | New resolver with explicit prefix `kotlinx-collections-immutable-jvm-0.4` (Pitfall 1) |
| TypeMapper rule extension | Add ImmutableList → java.util.List | Leave fallback `name.replace('/', '.')` alone (Pitfall 6) |
| TypeMapper `$` handling | Assume `Map$Entry` precedent covers all nested classes | Add explicit `$` → `.` fallback transformation (Pitfall 12) |
| SealedClassGenerator filter | Trust existing `endsWith("List")` skip | Extend to `kotlinx/collections/immutable/` namespace OR audit per-class (Pitfall 2) |
| MilestoneGateTest extension | Add jar to list, keep thresholds | Re-baseline post-integration; document new InlineClassMangledMethod count (Pitfall 11) |
| FUNCN-01 emission test | Use existing kotlin-stdlib jar | Need synthetic Kotlin fixture or pre-compiled fixture jar (Pitfall 10) |
| SkipReason interpretation | `MissingFacadeMethod` count == 0 means done | Audit each entry as structural-vs-recoverable (Pitfall 3) |

## Performance Traps

| Trap | Symptoms | Prevention | When It Breaks |
|------|----------|------------|----------------|
| 5-jar pipeline scan time inflation | `sbt plugin/test` parallel runs grow > 20s wall-clock (v2.5 baseline 14.6s/9.2s/12.1s) | Profile MetadataReader / BytecodeVerifier per-jar; cache where possible | At ~6+ jars or large inline-body decompilation surface |
| Arity-22 Function wrapper compilation | CompileTestHarness Pass 2 timeout on synthetic Function22 fixture | Set arity ceiling explicitly at validated-tested-max | At Function16+ on Scala 3.8.3 (untested) |
| SealedClassGenerator scanning kotlinx-collections-immutable internal Trie subclasses | scanJar takes seconds longer (large internal class hierarchy) | Skip `kotlinx/collections/immutable/implementations/` package (likely already filtered by `internal` substring at SealedClassGenerator.scala:108) | Scales with internal class count — kotlinx-collections-immutable has ~15 internal Trie classes |

## Security Mistakes

Not applicable — kettle is a build-time code generator, not a runtime service. No security surface introduced by v2.6.

## UX Pitfalls

| Pitfall | User Impact | Better Approach |
|---------|-------------|-----------------|
| Generated `mutate` extension is `inline` but doesn't expose MutableList semantics naturally to Scala callers | Scala dev expects `list.mutate(_.add(4))` to work; gets type error if MutableList is mapped to java.util.List | Confirm java.util.List preserves add/remove signatures (yes, MutableList = java.util.List in JVM — `deriveCollectionMapping` already handles this correctly via `kotlin/collections/MutableList → java.util.List`) — Pitfall 6 documents the related anti-pattern |
| `persistentListOf(1, 2, 3)` factory not generated as top-level Kotlin function | Scala dev cannot construct PersistentList; must use Java-style Builder | Verify `topLevelFunctions` scanned by MetadataReader includes `persistentListOf`, `persistentSetOf`, `persistentMapOf` from `kotlinx/collections/immutable/ExtensionsKt`. Validate emission via `extensions.kt` source count (78 extensions includes these factories) |
| Shadowing of `+`/`-` operators between PersistentCollection.plus and Scala collection.+ | User code `myImmutableList + 1` resolves to wrong target | Verify generated `plus` operator emits with explicit receiver type, not `Iterable[E].plus`. v2.1 ScalaBuiltinShadow filter (CodeGenerator hard-coded `(receiverScalaType, methodName)` pairs) should catch this — verify it activates for the new jar |

## "Looks Done But Isn't" Checklist

- [ ] **kotlinx-collections-immutable Maven dep:** Verify `-jvm` suffix in build.sbt all 3 sites (plugin/Test, runtime/Test, example/libraryDependencies); verify `find ~/Library/Caches/Coursier -name "kotlinx-collections-immutable-jvm-*.jar"` returns a real `.jar` file
- [ ] **Pre-integration smoke:** `sbt example/compile` succeeds with the new dep added but BEFORE any plugin code change (Pitfall 9)
- [ ] **MetadataReader output:** Print `extensions.size` for the new jar to stderr; expect ~70-78 (78 documented in extensions.kt) — significantly fewer = silent failure (Pitfall 1, 12)
- [ ] **TypeMapper unit test:** ImmutableList maps to `kotlinx.collections.immutable.ImmutableList` (FQN), NOT `java.util.List` (Pitfall 6)
- [ ] **TypeMapper unit test:** `PersistentList$Builder` maps to `kotlinx.collections.immutable.PersistentList.Builder` (Pitfall 12)
- [ ] **SealedClassGenerator output:** Print discovered SealedClassInfo list; verify no broken Mirror.Sum given is generated for sealed interfaces from kotlinx.collections.immutable (Pitfall 2)
- [ ] **Function3+ compile probe:** synthetic test fixture with arity 3, 5, 10, 22 — all generate AND compile-test pass (Pitfall 7, 10)
- [ ] **`removeAll` overloads both generated:** `def removeAll(elements: java.util.Collection[E])` AND `def removeAll(predicate: E => Boolean)` both present in `kotlinx_collections_immutable_extensions.scala` (Pitfall 5)
- [ ] **Avoidable-skip == 0 truly satisfied:** for the new jar specifically, list every SkipReason and rationale; not just "MissingFacadeMethod is inherent" by reclassification (Pitfall 3)
- [ ] **MilestoneGateTest 5-jar baseline:** new InlineClassMangledMethod count documented; threshold updated (Pitfall 11)
- [ ] **mutate end-to-end:** example/test exercises `persistentListOf(1,2,3).mutate(...)` and asserts behavior (Pitfall 4, 6)

## Recovery Strategies

| Pitfall | Recovery Cost | Recovery Steps |
|---------|---------------|----------------|
| Wrong Maven artifact ID (Pitfall 1) | LOW | Edit build.sbt, refresh dependencies, re-run sbt |
| SealedClassGenerator emits broken Mirror.Sum (Pitfall 2) | MEDIUM | Add filter to skip kotlinx.collections.immutable; re-run; if Mirror.Sum was a v2.6 feature goal, redesign filter logic |
| MissingFacadeMethod overcounted as inherent (Pitfall 3) | MEDIUM | Audit each entry post-hoc; reclassify some as DEFERRED-V3 (avoidable but accepted); document in v2.6-MILESTONE-AUDIT.md |
| `removeAll` predicate overload missing (Pitfall 5) | MEDIUM-HIGH | Investigate dedup typeKey; widen typeKey to distinguish Function vs Collection element types; ensure no existing 4-jar regression |
| ImmutableList wrongly mapped to java.util.List (Pitfall 6) | LOW | Revert TypeMapper edit; add unit test guard |
| Function3+ ICE at high arity (Pitfall 7) | MEDIUM | Lower arity ceiling in adaptFunctionArg; document floor in code comment + v2.6-MILESTONE-AUDIT.md |
| example/ compile fails on new dep (Pitfall 9) | HIGH | Apply relay pattern (precedent: ULongRangeSyntax.scala); rescope milestone if no relay viable |
| No synthetic Kotlin fixture infra (Pitfall 10) | LOW | Pre-compile a fixture jar with `kotlinc`, commit to plugin/src/test/resources/, add TestUtils resolver |
| MilestoneGateTest classloader-order regression (Pitfall 11) | LOW | Re-baseline thresholds post-integration; document in test comment |
| Nested class `$` in receiver name (Pitfall 12) | LOW | Edit TypeMapper.mapClassName fallback to also `replace('$', '.')`; add test |

## Pitfall-to-Phase Mapping

How v2.6 roadmap phases should address these pitfalls.

| Pitfall | Prevention Phase | Verification |
|---------|------------------|--------------|
| 1: Maven artifact `-jvm` | Phase 1 (Artifact integration) | `sbt update` succeeds; jar found in Coursier cache |
| 2: Sealed-interface mirror collision | Phase 1 | SealedClassGenerator probe stderr output: 0 unexpected mirrors emitted; CompileTestHarness Pass 1 succeeds |
| 3: MissingFacadeMethod silent inherent | Phase 1 | Per-method audit table in phase summary; new gate `GATE-COV-IMMUT` with N≥70 method floor |
| 4: `mutate` is Function1 (not Function3+) | Phase 1 plan documentation | Phase plan explicitly says "Function3+ does NOT unblock kotlinx-collections-immutable methods" |
| 5: `removeAll` predicate overload dedup | Phase 1 | Both `def removeAll(...)` present in generated extensions; integration test passes |
| 6: TypeMapper ImmutableList mapping | Phase 1 (TypeMapper unit test) | TypeMapperTest assertion `ImmutableList` → `kotlinx.collections.immutable.ImmutableList` |
| 7: Function3+ Scala 3 ICE at high arity | Phase 2 (FUNCN-01) | Synthetic-fixture compile-test passes for arity 3, 5, 10, 22 OR explicit ceiling documented |
| 8: Function3+ requires `ext.isInline` | Phase 2 (FUNCN-01) | Audit table: 0 `(isInline=false, Function3+)` cases across 5 jars |
| 9: example/compile ICE from new dep | Phase 1 (smoke step) | `sbt example/compile` succeeds with dep + 0 generated files |
| 10: No Kotlin compilation infra for fixtures | Phase 2 (FUNCN-01) | Pre-compiled fixture jar at `plugin/src/test/resources/`; loaded via TestUtils resolver |
| 11: MilestoneGateTest classloader-order | Phase 1 | Both `sbt plugin/testOnly *MilestoneGateTest*` AND `sbt plugin/test` pass; baseline documented |
| 12: Nested-class `$` in receiver | Phase 1 | TypeMapperTest: `PersistentList$Builder` → `PersistentList.Builder` (verify `mapClassName` fallback handles `$`) |

## Sources

- [PersistentList - kotlinx.collections.immutable kdoc](https://kotlin.github.io/kotlinx.collections.immutable/kotlinx-collections-immutable/kotlinx.collections.immutable/-persistent-list/index.html) — verified PersistentList member signatures including `removeAll(predicate: (E) -> Boolean): PersistentList<E>` (HIGH confidence, official doc)
- [kotlinx.collections.immutable package overview](https://kotlin.github.io/kotlinx.collections.immutable/kotlinx-collections-immutable/kotlinx.collections.immutable/index.html) — verified no inline classes, no Function3+ extensions in public API (HIGH confidence)
- [kotlinx.collections.immutable/extensions.kt source](https://github.com/Kotlin/kotlinx.collections.immutable/blob/master/core/commonMain/src/extensions.kt) — verified 78 extension functions, all use Function1 (`mutate` mutator only) (HIGH confidence, official source)
- [GitHub Issue #147 - Make immutable interfaces sealed](https://github.com/Kotlin/kotlinx.collections.immutable/issues/147) — confirmed sealed interface design intent (HIGH confidence)
- [Maven Central kotlinx-collections-immutable](https://central.sonatype.com/artifact/org.jetbrains.kotlinx/kotlinx-collections-immutable) — verified MPP artifact + `-jvm` suffix availability for v0.4.0 (HIGH confidence)
- Local verification: `plugin/src/main/scala/kotlininterop/CodeGenerator.scala:902-909` (adaptFunctionArg arity branch) + `:1294-1305` (isSimpleType) + `:1369-1402` (missingJvmClassMethods) — HIGH confidence (read directly)
- Local verification: `plugin/src/test/scala/kotlininterop/MilestoneGateTest.scala:144-149` (InlineClassMangledMethod < 15 classloader-order comment) — HIGH confidence
- Local verification: `plugin/src/main/scala/kotlininterop/TypeMapper.scala:106-185` (classNameMap, deriveCollectionMapping, mapClassName) — HIGH confidence
- Local verification: `plugin/src/main/scala/kotlininterop/SealedClassGenerator.scala:100-119` (sealed-skip filter) — HIGH confidence
- Local verification: `build.sbt:24-32, 50-57, 76-86` (production-jar dependency declarations) — HIGH confidence
- Project history: `.planning/PROJECT.md` v1.1 / v2.5 constraint section (Duration / ULongProgression Dotty ICE precedents) — HIGH confidence
- Project history: `.planning/MILESTONES.md` v2.5 phase 33 description (Function2 bridge ≤ 22 latent infrastructure) — HIGH confidence

---
*Pitfalls research for: kettle v2.6 — kotlinx-collections-immutable + Function3+ bridge*
*Researched: 2026-04-30*
