# Phase 53: Suspend Class/Interface Members - Context

**Gathered:** 2026-09-24
**Status:** Ready for planning

<domain>
## Phase Boundary

A `suspend fun` declared as a member — concrete class member, abstract interface member (Room/Retrofit-style
DAO shape), interface **default** (concrete-bodied) member, or `open`/`override` class member under virtual
dispatch — derives a working Scala 3 facade, callable from Scala, executing correctly on a real JVM for both
the did-not-suspend and did-suspend-and-resumed paths. Explicitly widened beyond ROADMAP's original SC1/SC2
during this discuss-phase (see below) to also cover interface default methods and open/override virtual
dispatch — both real-world shapes this phase's scout found genuinely absent from any prior phase's scope.
Extension functions (Phase 52) and overloaded suspend/non-suspend pairs (Phase 54) remain out of scope here.

</domain>

<decisions>
## Implementation Decisions

### Scope widened beyond ROADMAP's original SC1/SC2
- **Interface default (concrete-bodied) suspend methods are IN SCOPE** (user's explicit call, 2026-09-24) —
  ROADMAP's original wording covered only "concrete member of class" and "abstract member of interface",
  saying nothing about a real JVM default method (`suspend fun` with a body, declared directly on a Kotlin
  `interface`). User chose to include this rather than defer it. New ROADMAP SC3.
- **`open`/`override` suspend class members (virtual dispatch through a subclass) are IN SCOPE** (user's
  explicit call, 2026-09-24) — also absent from the original ROADMAP wording. User chose to include this
  rather than defer it. New ROADMAP SC4. This means Phase 53 must prove that calling an `open suspend fun`
  through a base-typed reference from Scala dispatches to the real subclass override, not just that the
  method is callable at all.
- Both additions are recorded directly in ROADMAP.md's Phase 53 section (SC3/SC4) so downstream research,
  planning, and the closing gate treat them as first-class success criteria, not afterthoughts.

### Runtime-backing architecture for class-body suspend members
- Per `51-RESEARCH.md` (lines 306-336) and `51-03-SUMMARY.md` (line 119)'s own explicit deferral: a genuine
  class-body suspend member's TASTY-emitted descriptor and its real post-lowering compiled descriptor should
  already be IDENTICAL (no bridging/forwarder needed, unlike the `MODULE_FACADE`-routed top-level/object case
  Phase 51 built `SUSPEND_FORWARD` for). Phase 53's runtime-backing job is expected to be **pure
  verification** — read the real compiled method's descriptor via ASM and assert it matches, failing loud on
  any mismatch — not new bytecode generation. `RuntimeBackingPass.kt`'s `SUSPEND_FORWARD` branch already has
  an explicit hook reserved for this ("a future Phase 53 direct-root-patch kind").
- Whether this verification-only behavior is implemented as a new `RuntimeBackingKind` or an extension of the
  existing `SUSPEND_FORWARD` handling is left to Claude's discretion — a technical implementation choice, not
  a founder-level decision. The architectural expectation above (verification-only, no new bytecode) should
  be measured/confirmed with a real fixture during planning or Wave 0, not assumed blindly — if a real
  compiled class-body suspend member's descriptor does NOT match TASTY's emission byte-for-byte, that is a
  genuine, surprising finding worth flagging loudly.

### Value-class-mangled-name compounding, re-measured (not re-decided)
- The existing suspend+value-class refusal (`KotlinToScala3Mapper.kt` lines 1314-1324,
  `SUSPEND_VALUE_CLASS_COMPOUNDING`) is specific to `SuspendRuntimeBacking.verify`'s exact-name host-method
  lookup, measured against the `MODULE_FACADE`/facade-forwarder case. Class members route through a different
  runtime-backing path (per the decision above), so whether the same refusal fires, fires differently, or
  doesn't apply at all for a value-class-receiver class member must be RE-MEASURED honestly against Phase
  53's real fixtures — not assumed to carry over unchanged. Same "measure honestly, named refusal is a fully
  acceptable outcome" policy as Phase 51's SC4 compounding scenarios.

### Claude's Discretion
- Exact new-`RuntimeBackingKind` naming (if a new kind is added) and its file layout (sibling to
  `SuspendRuntimeBacking.kt`, per the existing one-class-per-kind convention).
- Exact fixture set/shape for SC3 (interface default method) and SC4 (open/override virtual dispatch) beyond
  "at least one did-not-suspend and one did-suspend-and-resumed case for each," mirroring Phase 51/52's own
  fixture density.
- `$completion` naming/collision handling needs no new decision — already fixed and collision-safe
  (`KotlinToScala3Mapper.kt` lines 1360-1363), applies unchanged to members.

</decisions>

<code_context>
## Existing Code Insights

### Reusable Assets
- `KFunctionDecl.map` (`kettle-mapper/src/main/kotlin/dev/kettle/mapper/KotlinToScala3Mapper.kt`, line 1126)
  is the single call site for class members, interface members, AND top-level/object functions —
  `mapClassDef` calls it identically for classes and interfaces (line 721). The trailing `$completion`
  Continuation param (line 1364) is built BEFORE the `isAbstract` gate (line 1400), so it is already
  orthogonal to member/abstract/top-level status — mirrors Phase 52's extension-receiver finding. No existing
  refusal keys off "is this a class/interface member" for suspend.
- `kettle-testkit/src/test/kotlin/dev/kettle/testkit/consumer/CoreSurfaceProofTest.kt` — closest structural
  siblings for the real e2e proof: lines 70-101 (concrete class member, `Point.sum()`,
  `kettle-testkit/src/coreFixture/kotlin/kettle/core/Shapes.kt` lines 16-17) and lines 185-211 (abstract
  interface member + real implementing class, `Greeter.greet()`/`EnglishGreeter`, `Shapes.kt` lines 12-13,
  20-21). Both are non-suspend today but are the exact DAO/service shape Phase 53 extends with a suspend
  twin.
- `SuspendAbiConstructionAcceptanceTest.kt` (Phase 51) and `SuspendExtensionRuntimeRoundTripTest.kt` (Phase
  52) are the closest precedent for the real kotlinc → plugin → scalac → JVM harness shape and the
  `callSuspend(recv.method())` call-site idiom (current, post-context-function form).

### Established Patterns
- `RuntimeBackingSpec.kt` line 540-548: a Kotlin class's OWN methods get NO module-class forwarder at all —
  called straight through TASTY onto their real root class. This is the existing mechanism Phase 53's
  verification-only approach should compose with, not replace.
- `SUSPEND_FORWARD` (`RuntimeBackingSpec.kt` line 69, `SuspendRuntimeBacking.kt`, Phase 51) currently only
  populates `facadeForwarders()` for `MODULE_FACADE`-routed suspend functions. No existing
  `suspendForwardSpec` analogous to `defaultForwardSpec`/`operatorAliasSpec` (lines 556-597) exists for
  genuine class-body instance members — this is Phase 53's gap to close.

### Integration Points
- `RuntimeBackingPass.kt`'s `SUSPEND_FORWARD` branch (added in Phase 51 to fix an exhaustive-`when` compile
  error) is the reserved hook for Phase 53's new logic.

</code_context>

<specifics>
No specific requirements beyond the widened scope above — open to standard approaches, modeled on Phase 51/52
precedent.

</specifics>

<deferred>
## Deferred Ideas

None — both scope questions raised during this discussion (interface default methods, open/override virtual
dispatch) were pulled IN rather than deferred, per explicit user choice. Extension functions (Phase 52,
already closed) and overloaded suspend/non-suspend pairs (Phase 54) remain out of this phase's scope as
originally planned.

</deferred>

---

*Phase: 53-suspend-class-interface-members*
*Context gathered: 2026-09-24*
