# 151 Vararg decision record (D-3: non-last vararg call shape)

encoding: array-original-position

Status: autonomous default adopted 2026-11-12 pending user objection; revisable. This is NOT user-confirmed. The user
recorded "research first" on 2026-11-10 and on 2026-11-12 said to continue autonomously; the question below was put to
them without objection so far. If the user objects, set the line above to `seq-overload` or `leave-refused` and plans
16/18 re-plan from that value (plan 16 already stops on `leave-refused`).

## The question

Scala 3 allows a repeated parameter only in the last position. Kotlin allows `fun f(vararg xs: String, flag: Boolean)`.
Today the mapper refuses it (`OTHER`, vararg not last). Decision: how to expose it.

## Evidence (151-SPIKE-B.md section 3, scalac 3.9.0, kotlinc 2.4.0 javap; all rows CI-confirm until a green fixture run)

| Shape | Kotlin host descriptor | Scala encoding that matches |
|---|---|---|
| non-last `f(vararg xs: String, flag: Boolean)` | `f([Ljava/lang/String;Z)V`, public static final, no ACC_VARARGS | `def f(xs: Array[String], flag: Boolean): Unit` erases to the identical descriptor, compiles under `-Werror`, runs (`a|btrue`, `lead(Array(1,2), 3)` = 5) |
| primitive `of(vararg b: Byte)` | `of([B)I` ACC_VARARGS | `def of(b: Array[Byte])` identical, no forwarder; `b: Byte*` erases to `Seq`, needs a `NEWARRAY` copy forwarder (works, prints 2) |
| interface `listen(vararg t: String)` | `([Ljava/lang/String;)V` abstract ACC_VARARGS | Array-encoded trait gets the host descriptor; `String*` gets `Seq` (mismatch, the `NoSuchMethodError` source). A Scala implementor of the real jar interface must write `Array[? <: String]` (or `String*`, scalac then adds its own array bridge); `Array[String]` and `Seq[String]` are rejected |
| interface non-last `leadListen(vararg t: String, l: Int)` | `([Ljava/lang/String;I)V`, no ACC_VARARGS | seen by scalac as plain `Array[String]` |

Scala itself rejects the repeated form in a non-last position, so no `T*` encoding exists for these shapes.

## Options

### A. `array-original-position` (CHOSEN, autonomous default)

Parameter stays at its original position with type `Array[T]`; mapper keeps `isVararg = false` instead of refusing.
- Benefits: JVM descriptor equals the host, so no forwarder is needed for facades, class members or interfaces;
  closes the interface-implementor gap for non-last vararg; default arguments keep working (the `$default` method has
  the array in the same slot); no new overloads, so no erasure collisions; same shape Java sees.
- Call-shape cost (the only argument against): Scala callers write `f(Array("a", "b"), true)` instead of the Kotlin
  `f("a", "b", flag = true)`; primitives `k(Array(1, 2), 3)`. There is no way to call it with bare varargs from Scala.
  Documentation of this shape belongs in the lane closing plan, not here.

### B. `seq-overload` (rejected as default)

`f(xs: Seq[String], flag: Boolean)` delegating to the array method.
- Closer in spirit, but still no `f("a", "b", true)`, so the gain over A is small.
- Needs a new forwarder generalised to any parameter position (`loadArgsBridgingTrailingSeq` assumes Seq last), new
  infrastructure for class members/interfaces, overload multiplication with default subsets (limit 64), `@targetName`
  collision handling for same-position `Seq[String]`/`Seq[Int]`, and possible ambiguity with an existing `List<T>`
  overload. Interface implementors stay broken (Seq descriptor mismatch). Can still be added later on top of A.

### C. reorder/currying (rejected)

`f(flag)(xs*)`: changes shape completely, always needs a permuting forwarder, breaks overriding in interfaces.

### D. `leave-refused`

Zero cost and zero risk, but leaves ktor-server-core (6 vararg-not-last), mockk (`mockkClass`), sqldelight-runtime
(4; `addListener`/`removeListener` uncallable), kotest (1), clikt blocked, and `OTHER` cannot reach zero. Also has
nowhere to point users to (no Array overload exists without A).

## Libraries unblocked by A

ktor-server-core (6), mockk (`mockkClass`), sqldelight-runtime (4), kotest (1), clikt. Real-library proof is the
affected library only (RULES section 1.7, CI-PENDING allowed).

## Related defaults adopted in the same autonomous pass (research note 5.3; same status: pending objection, revisable)

- D-3b (last primitive vararg): keep `T*` and add the `NEWARRAY`/`copyToArray` primitive forwarder (P1) on facades;
  fall back to `Array[T]` (P2, descriptor-identical) when the host is a relocated companion or class member with no
  Seq forwarder path. SPIKE-B 3.2 measured both as working.
- D-3c (interface vararg): implement A for overridden members, including a last vararg such as `notifyListeners`
  (`Array` instead of `T*`), because only the Array encoding yields the host descriptor on a derived trait (SPIKE-B
  3.3). This changes the previously compiling-but-`NoSuchMethodError` `T*` caller shape.
- D-3d (vararg in constructors and class members): not decided here; plan 16 takes whatever it can lift with A and
  reports the rest.

## Consequences for plans 16, 18, 28 (amendments required; plan files NOT edited by 151-14)

- Plan 16: read the line `encoding: array-original-position` (not PENDING, not `leave-refused`, so it proceeds).
  Use encoding A; do not touch the pickler; use the `xs*` splice form. Its `files_modified` lock is unchanged. The
  execution report must restate that the decision is an unconfirmed autonomous default. Add a derived-jar-mode
  fixture asserting the descriptor `([Ljava/lang/String;Z)V` (rules section 5), plus a negative-control sibling.
- Plan 18 (last primitive vararg): proceed with P1 (`T*` + forwarder) on facades and P2 (`Array[T]`) for relocated
  companions per D-3b above; the plan text "or the Array encoding if the decision chose it" resolves to "both, by
  host kind". No edit to plan 18 is required beyond reading this file; if P1 proves too costly, fall back to P2 and
  record why.
- Plan 28 (value-class vararg): SPIKE-B 1.3 measured that kotlinc 2.4.0 and 2.0.21 reject the source
  (`prohibited vararg parameter type`), verdict (a): the mapper refusal `erased != null && vp.isVararg` is
  unreachable and there is nothing to lift. Plan 28's vararg part should be reduced to a kotlinc-compile-failure
  fixture/measurement (rules section 5) and the refusal either removed as dead code or kept as an unreachable guard;
  the orchestrator should amend plan 28 accordingly. Do not retain it as a (c) without that CI-confirmed row.
- All three plans: the decision stays revisable; a user objection supersedes this file and re-opens plans 16 and 18.
