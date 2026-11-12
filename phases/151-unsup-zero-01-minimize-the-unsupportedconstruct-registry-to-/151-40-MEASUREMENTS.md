# 151-40 Measurements: companion-hosted extension for a class-member vararg

Tools: local `scalac` 3.9.0 (same version as the pinned Scala leg), `kotlinc` 2.0.21, `javap -s`, all with `-Werror` where Scala
is compiled. Spike scratch files lived in the session scratchpad (`m40/`); no production file was edited to measure.
Derived shape simulated by hand: `class Bus { def post(tags: Array[String]) }` plus
`object Bus { extension (bus: Bus) def post(tags: String*) = bus.post(tags.toArray) }`, library compiled first, callers compiled
separately against its output. Host shape: Kotlin `class Bus { fun post(vararg tags: String) }` javap.

## Row 1: call shapes (member plus companion extension)

| Call | Result | Target that ran |
|------|--------|-----------------|
| `bus.post("a", "b")` | compiles, `ext:member:b:a,b` | extension |
| `bus.post()` | compiles | extension |
| `bus.post("a")` | compiles | extension |
| `bus.post(Array("a"))` | compiles, `member:b:a` | member |
| `bus.post(xs*)` (a Seq) | compiles | extension |
| `bus.post(tags = "n1")` | compiles | extension |

Verdict: pass for a plain class.

## Row 2: overloads

- Sibling member `post(n: Int)`: `bus.post(5)` hits the member (`int5`). Pass.
- Leading parameter (`lead(first: String, rest: Array[String])` plus extension `lead(first: String, rest: String*)`): bare call hits the
  extension, `Array` call hits the member. Pass.
- Defaulted leading parameter: the extension does not repeat Kotlin defaults. A call such as `bus.deflt()` is a scalac
  "missing argument for parameter a" error; the derived default overloads belong to the member only. Verdict: fails to match the Kotlin call
  shape for a vararg combined with defaults; the extension would have to be multiplied per default subset.
- Two vararg overloads differing only in element type (`String*` and `Int*` extensions): scalac rejects with
  "Conflicting definitions ... have the same type after erasure" (both erase to `(Bus, Seq)`); needs `@targetName` on every
  extension. Fail without extra machinery.

## Row 3: name collision

- Extension and member share the name: no warning under `-Werror`; no static forwarder is generated on `Bus` because the member
  has that name (javap of `Bus` shows only the members).
- A companion member of the same erased shape `post(Bus, Seq)` next to the extension: scalac "Conflicting definitions ... after
  erasure" error (needs `@targetName`). A Kotlin companion that already declares `post(vararg)` is exactly that case.

## Row 4: TASTY shape

Kotlin extension functions already map to a companion/module-hosted def with the receiver as parameter clause 1
(`Scala3DefDef.receiverParam`), so the extension def itself needs no `Scala3TreePickler.kt` change. What the extension would NOT get
for free: (a) a class with no Kotlin companion has no `Scala3ObjectDef` to host it, and synthesizing one is done in
`NestedClassRouting.kt` (`buildCompanionObjectDef`), a file outside this plan's file list and locked by a parallel plan; (b) the forwarder
body is a NEW direction (receiver argument, call the instance member with `toArray`), which the existing Seq-to-array backing does not
express (that backing calls a static or a held singleton with the Seq converted).

## Row 5: JVM descriptor

- Kotlin host: `public final String post(String...)`, descriptor `([Ljava/lang/String;)Ljava/lang/String;`.
- Array-encoded Scala member: `post([Ljava/lang/String;)Ljava/lang/String;`, identical (javap of the Scala-compiled `Bus`).
- Extension in the companion: `Bus$.post(Lkettle/sample/Bus;Lscala/collection/immutable/Seq;)Ljava/lang/String;`.
- The existing `loadArgsBridgingTrailingSeq` forwarder converts a trailing Seq with `NEWARRAY`/`ANEWARRAY` plus `copyToArray`
  (reference and primitive).

## Row 6: host kinds (scalac only)

| Host | Bare call | Array call | Verdict |
|------|-----------|-----------|---------|
| class | extension | member | pass |
| object (`Reg.join("a", "b")`, extension on `Reg.type`) | extension | member | pass |
| non-abstract interface (`Impl extends Sink`) | extension | member | pass |
| open member overridden in a Scala subclass (`Sub extends Base`) | extension (`ext:sub2`) | override (`sub1`) | pass |
| subtype receives the extension through subtyping | yes | yes | pass |
| generic class `Box[T]` (`extension [T](b: Box[T])`) | `Box.add(b)(1,2,3)` and `b.add(1,2,3)` on a val compile; `new Box(1).add(1, 2, 3)` is a type mismatch (member chosen first, extension not tried) | n/a | fail on an inline receiver |

## Row 7 (measurement only, not applied)

An abstract interface member can carry the same companion extension (the `Override.scala` spike with an abstract `put(xs: Array[String])`
compiled and `(new Impl).put("a", "b")` ran); it was not applied.

## Row 8: case-class companion

Before this change (RED fixture `unsup151-40-case-companion-vararg`): the derived companion member `of(vararg ids: Int)` and
`tag(vararg s: String)` had a Seq-shaped descriptor and `CaseClassRuntimeBacking` skipped them ("has a repeated (vararg) parameter;
Seq-to-array forwarding is implemented for module facades only; skipped"), so a call hit `NoSuchMethodError` at runtime. Sound shape under
`-Werror`: keep the repeated parameter (bare-argument call shape) and back it with the existing Seq-to-array forwarder, calling the host
with its Array descriptor; a primitive element uses the same `NEWARRAY` copy.

## Adopted encodings

encoding-class: array-only
encoding-object: array-only
encoding-interface: array-only
encoding-case-companion: array-only

Reasons. The extension passes the scalac rows for a plain class, object and interface, but (1) it needs a companion object def for every
class without a Kotlin companion, which lives in a file locked by a parallel plan (`NestedClassRouting.kt`), (2) it needs a new
forwarder direction in the backing, (3) it fails for generic inline receivers and cannot repeat defaulted leading parameters, and (4) it
collides under erasure with a same-shaped companion member. The Array encoding is the floor the plan defines and removes the
`NoSuchMethodError`. The object member is NOT changed: it keeps the bare-argument repeated parameter, whose Seq forwarder already
works (control fixture). `encoding-case-companion` is labeled `array-only` in the sense of "no extension": the case companion member
keeps its bare-argument `T*` call shape and gets the Seq-to-array forwarder rather than an Array parameter, because the data class
companion is mapped through the object path (`NestedClassRouting.kt`, locked) where the forwarder is the only reachable fix.
The extension stays a follow-up candidate for a plan that owns `NestedClassRouting.kt`.

## CI-confirm

The facts below are asserted on the pinned compiler by these fixtures, unresolved until a green CI run:
- host descriptor `post([Ljava/lang/String;)` of a class member and a default interface member:
  `unsup151-40-class-vararg`, `unsup151-40-class-vararg-jar`, `unsup151-40-interface-vararg-default`,
  `unsup151-40-interface-vararg-default-jar` (reflection `getMethod("post", classOf[Array[String]])` and a call with an Array).
- data class companion vararg reaches the host method with a bare call, reference and primitive element:
  `unsup151-40-case-companion-vararg`, `unsup151-40-case-companion-vararg-jar`.
- object member vararg keeps its bare call shape: `unsup151-40-control-object-vararg`, `unsup151-40-control-object-vararg-jar`.
The extension rows were measured on scalac 3.9.0 (the pinned version) but, since the extension was not adopted, no fixture asserts them.
