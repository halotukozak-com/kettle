# Phase 242: PARITY-01 — Plugin mode and jar mode derive the same surface

User decision 2026-11-25: "jednak zmaksymalizowac to parity". Evidence: scratchpad `parity/INVENTORY.md` (D1-D10).
Shared mapper, model and emitter stay as they are; the work is in what each front end tells them.

## Rules for every slice
Test first (red for the real reason, then green), one fix PR per slice with a real-code fixture in both modes
(`.kt`, `.scala`, `setup.properties`, `expected.check`, `-jar` twin where the jar side exists), reuse shared helpers,
no new `@Suppress`, user merges. What is inherently impossible in IR (bytecode not visible) stays refused with a located
warning and a negative-control fixture, and is documented.

## Slices
| Slice | Gap | Mode that lacks it | Size | Status |
|---|---|---|---|---|
| 242-01 | D4/D5 `@JvmName` on extension-property accessors and renamed overloads | plugin | S | PR #313 open; suspend-typed `curried` pair left refused |
| 242-02 | D1 `T` only inside a type argument (`as? List<T>`, `as? Array<T>`) | plugin | S-M | agent running (feat/plugin-typearg-mentions) |
| 242-03 | IR `SuspendFunctionN` parameter has no class file: map to `FunctionN+1<..., Continuation<R>, Any?>` | plugin | M | next; must update the SC4 differential tests that pin the IR shape |
| 242-04 | Plugin twins for the 10 jar-only `ifacedelegmeta-*` fixtures, `@JvmStatic` function in an object (koin), `kotlin.collections` supertype members | plugin (unverified) | S-M | next; tests first to find the real divergences |
| 242-05 | D7 `when` with 3+ branches in an inlined lambda (switch heuristic) | plugin | S | PR #319 open, CI green; #313-#317 merged 2026-11-26 |
| 242-06 | D2 object expression or non-inlined lambda holding a marker | plugin | M-L | design after 242-02/05: accept simple bodies, or one shared post-codegen rewriter |
| 242-07 | D3 `typeOf` held by a suspend lambda | plugin | L | after 242-06, same root |
| 242-08 | D6 reified callee in another module, suspend callee, `crossinline` (arrow `ErrorHandlers.catch`) | plugin | M-L | jar pinned by #318 (merged); plugin non-suspend own-class lambdas PR #327; suspend Effect.catch (ErrorHandlers.kt:88) stays refused in plugin mode (state machine shape unknown before codegen), control fixture added |
| 242-09 | Closing census: re-run the inventory, document what stays different and why, update feature-parity.md | both | S | last |

Intended negatives (no work): D8 multi-file facade grouping in the oracle, line numbers, `permittedSubclasses`.

## Design for 242-06..08 (probe-verified on kotlinc 1.9.25 and 2.4.0)
Recommendation: accept more shapes in the IR scan, narrowly, plus a post-compile verification of the rewrite as a safety net.
Order: (a) refine the `when` rule in 242-05 to Int/String/enum-constant branches only; (b) object expressions with interface-only
supertypes and simple operators; (c) non-inlined, crossinline and noinline lambdas; (d) suspend lambda holding `typeOf`;
(e) post-compile verify step that fails the build with the rewriter's reason; (f) real-code sweep of arrow-optics-reflect and ktor.
Stay refused: superclass generic in T, private access, capturing suspend lambdas. Unverified: Kotlin 2.0-2.3, sbt/Mill post-task hook.

New jar-side gap (found in 242-05): derived-jar mode refuses a reified host with 2+ non-reified `is` checks after the reified one,
even as a plain if/else-if chain; no switch in bytecode, skip reason not surfaced. Likely ReifiedClassVariantRewriter/AsmClassFacts. Slice 242-10.

Object expressions: PR #320 (plugin accepts interface-only objects with simple operators). Jar-side bug found there: host calling a member
of the object (`object { fun test() = x is T }.test()`) derives but throws VerifyError at call time; the rewriter retargets `new`/`<init>`
to the `$ct` clone but not the `invokevirtual`. Silent broken output, fix first. Slice 242-11.

Arrow measurement 2026-11-26 on 3501183e1: 240 emitted, 3 refused (jar lanes: accumulateAll value class x1, respondOrRaise reified x2). Plugin-source lane adds ErrorHandlers.catch.
respondOrRaise = suspend inline + typeOf + two tail suspend calls + try/catch. Blockers: reifiedClassVariantParams excludes suspend host with typeOf;
AsmClassFacts.suspendCallsOnlyInTailPosition accepts one tail call. Red fixture draft PR #323. Size M, needs a rule for replaying inline-suspend bodies.
PR #325 (2026-11-26): jar replays suspend typeOf hosts whose every suspension point passes the host continuation, never stores it, returns the result and sits outside try ranges. Real respondOrRaise fails all of these and stays refused (needs a per-variant state machine, decision respondorraise-state-machine). Plugin IR scan still accepts one tail call only.

Arrow measurement 2026-11-26 18:57 on main after #324-#327: 318 emitted, 3 refused (was 6). Left: respondOrRaise x2 (jar, intended negative, decision respondorraise-state-machine a) and plugin-source Effect.catch ErrorHandlers.kt:88 (suspend crossinline, plugin mode). Next: 242-09 census.

Census 2026-11-26 (scratchpad parity/CENSUS.md, docs PR #329): closed D1a D2a D2d D3b D4 D5 D6c D7a D9 D10; by design D3/D6b (suspend lambda), D2e (crossinline callee), D6a (other-module reified callee); both refuse D3d, D2c.
Still open in plugin mode (jar derives), new slices:
| 242-12 | D1b typeOf reached through another reified function (followDelegation nested.typeOfParameters) | plugin | S-M | agent |
| 242-13 | D7b when on 3+ constants in inlined lambda/object (MIN_SWITCH_BRANCHES older than jar switch replay) | plugin | S | agent |
| 242-14 | D2b object expression whose member the host calls (markObjectMemberUse; jar fixed in #322) | plugin | M | agent |
| 242-15 | D3c suspend reified host with 2+ tail calls (suspendCallsOnlyInTail; port the #325 four-condition rule) | plugin | M | agent |
| 242-16 | Map<String, *> / MutableMap<String, *> derives as java.util.Map[String] (trailing star dropped), both modes | both | S | agent |
PRs 2026-11-26: #330 (D2b), #331 (Map star, both modes + alias path), #332 (D1b), #333 (D7b Int/String; enum stays refused in plugin), #334 (D3c, also fixes old Unit-tail unsound acceptance), #335 (jar enum switch NoSuchMethodError: ClassAccess walks java/ supers via platform loader; guard re-derives refusing any rewriter-refused reified host).
Follow-ups: plugin-mode guard (TastyAttributionPass ignores refusedReifiedHosts); @JvmField instance-field read in reified body (refused, likely replayable); plugin enum switch now replayable in jar -> plugin can accept after #335.
PR #338 (2026-11-27, stacked on #335): plugin-mode guard. KettleTastyPipeline writes a per-unit .tasty.kettle-fallback mapped with refusingEveryReifiedVariant; TastyAttributionPass swaps it in for units with rewriter-refused hosts (warning is a TastyAttributionMain line, not kotlinc). Over-refuses the whole unit; IR scan still accepts @JvmField instance-field reads (kept as the guard's fixture). Local detekt on touched modules red on untouched functions: check CI.
PR #341 (2026-11-27, stacked on #333): plugin accepts enum when switch; ReifiedMarkerScan drops the whole when check (visitWhen/MIN_SWITCH_BRANCHES), rewriter already replays $WhenMappings. Control renamed to positive reified-when-enum-switch. #335 merged; #330 CI green.
PR #347 (2026-11-27): star-projection bullet in feature-parity.md rewritten to match tests; Props<*,*> alias of a Java class now keeps ? on the alias name (MetadataTypeMapperImpl one-liner, model-only mismatch, consumer already worked); fixture alias-star-star-projection-jar.
PR #348 (2026-11-27): jar rewriter replays @JvmField instance field get/put when owner trusted or isPublicMember (dropped blanket instance-field refuse); fixtures reified-jvmfield-instance-read(-jar). Refusal-guard control fixtures now use an org.w3c.dom is-check (rewriter can't prove public); needs a new construct if rewriter ever trusts more JDK packages.
Census 2026-11-28 (scratchpad parity/CENSUS-2026-11-28.md, local merge of main+#332+#347+#348): every open divergence closed in both modes incl. 242-10 (reified-is-chain-jar) and 242-11 (#322). Arrow unchanged 318/3 (respondOrRaise x2 jar, Effect.catch plugin, by design). Closing PR in flight: stale 'not done in plugin mode' object-member row + jar twins for 5 positive and 5 control plugin-only fixtures.
PR #349 (2026-11-28): 8 jar twins (4 positive, 4 control), multi-source jar harness overload, object-member row moved. Skipped twins for gensig-...-refused-with-a and ...-genuinely-absent-from (delegation shape #332 changes). After #332 merges: replace the 'Not done in plugin mode yet' table with one sentence, then close phase 242.
2026-11-29: merged #349 (4d9892a9c), #332 (f2fd37051, last plugin-only row gone), #347 (4db07c938), #348 (0180db1f7). All parity divergences closed except by-design ones. Close phase once main CI is green on 0180db1f7 or later.
2026-11-29: main CI green on 0180db1f7. #345 (Mill 1.1.10) merged. Phase 242 parity closed (only by-design differences remain). Arrow 318 emitted / 3 refused (by design).
