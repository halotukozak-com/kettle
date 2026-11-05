# Phase 121: Comment Cleanup - Research

**Researched:** 2026-11-05
**Domain:** Repo-internal comment/KDoc hygiene (Kotlin source, no external library surface)
**Confidence:** HIGH (every claim below is a direct `grep`/`Read` measurement against the real HEAD of this
repo, not inference from the ROADMAP/REQUIREMENTS text or from the 2026-11-04 audit alone)

## Summary

This phase has **no external-library dimension** — it is a pure, repo-internal comment-rewrite pass, so
Context7/WebSearch do not apply. The real research work was re-measuring the 2026-11-04 cleanup audit's
specific file/line claims against today's HEAD, since Phases 115-120 have since split, renamed, and shifted
every file the audit named. The audit's content claims hold up well (nothing was already fixed, nothing
vanished), but **every line number in REQUIREMENTS.md/ROADMAP.md is stale**, one target item is not a
comment at all, one target file is entirely missing from both REQUIREMENTS.md's and ROADMAP.md's own file
lists despite being one of the audit's own "10" items, and COMMENT-02/COMMENT-03's literal mechanics ("point
to Scala3TreePickler's KDoc", "consolidate to one pointer") do not fit the real shape of the code without a
scoped correction. All of this is detailed below with exact current `file:line` locations and quoted text.

**Primary recommendation:** Plan this phase as ~4-5 small plans by file cluster (kettle-model, kettle-mapper,
kettle-consumer-support, kettle-tasty-emitter, closing gate) rather than 1 or 2 — not because of any ordering
risk (every file is independent; this is pure comment text, zero compile-order coupling) but to keep each
diff small and individually reviewable for the "comment-only, zero code-line touches" guarantee, matching
this milestone's own established per-cluster planning granularity (every prior phase in Phases 114-120 used
3-6 plans). Treat `UnsupportedFeature.kt`'s `"v1.5 candidate"` / `"BOUNDS-02 residual (v2)"` strings as **data,
not comments** and exclude them from COMMENT-01's literal-string rewrite (see Pitfall 1). Treat
`Scala3TreePickler.kt`'s citation trailers as individually-informative, not redundant boilerplate, and
consolidate only the repeated *preamble* wording, never the specific test/constant each site names (see
Pitfall 3). Widen the before/after gate to 9 modules, two of which (`kettle-consumer-support`,
`kettle-gradle-plugin`) have never appeared in this milestone's gate set before (see Gate Module Set below).

<phase_requirements>
## Phase Requirements

| ID | Description | Research Support |
|----|-------------|-----------------|
| COMMENT-01 | Rewrite 10 named refactor-history/version-citation comments to state only the current rule | Section "COMMENT-01 — verified item-by-item" below gives every item's real current `file:line`, exact quoted text, and a premise correction for the stale ROADMAP file list (missing `Scala3TreePickler.kt`) and the mis-scoped `UnsupportedFeature.kt` item (data, not a comment) |
| COMMENT-02 | Trim `Scala3Tree.kt`'s `Scala3DefDef`/`Scala3ObjectDef` per-field KDoc, pointing to `Scala3TreePickler`'s KDoc for the mechanism "why" | Section "COMMENT-02" below: confirms `Scala3TreePickler` already has a class KDoc (no new-KDoc scope growth), quotes the exact repeated boilerplate, and flags that several fields' real mechanism owner is NOT `Scala3TreePickler` but an excluded `emitter/classfile/` runtime-backing class — the literal instruction needs a per-field correction |
| COMMENT-03 | Consolidate `Scala3TreePickler.kt`'s per-call-site `*GroundTruthTest`/`*AcceptanceTest` citation trailers to one proof pointer | Section "COMMENT-03" below: all 14 current citations quoted, each proven to cite a DIFFERENT specific constant/claim, not a repeated phrase — naive single-line consolidation loses real information; the research recommends consolidating only the repeated preamble wording into a glossary, keeping each site's specific pointer |
</phase_requirements>

## Investigation Method

No Context7/WebSearch calls were made — nothing in this phase touches a third-party library's API or
documentation. All findings below come from `grep -rn` and `Read` against this repo's actual HEAD
(`2c25fe05`, per the conversation's git status) in `src/main` only, excluding
`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/{classfile,asm}/` (this milestone's standing
exclusion). Every quote below is copy-pasted from the live file, not reconstructed from the audit.

## COMMENT-01 — verified item-by-item

The 2026-11-04 audit (`.planning/research/v2.10-cleanup-audit.md` §2) lists 10 numbered findings (items 1-10;
items 11 and 12 map to COMMENT-02/COMMENT-03, item 13 is deferred as `CLEANUP-02`, out of this phase's scope).
Re-measured now:

1. **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/FunctionMapping.kt:740-758`** (moved from the audit's
   653-661; Phase 115 extracted `synthesizeDefaultOverloads` etc. and shifted everything below it). Full
   text still present, starting `// A METHOD-level type parameter whose own upper bound transitively
   references itself (...) USED to hit a descriptor bug (...) This was fixed for the SINGLE-bound case`,
   continuing for 19 lines through `// still-unfixed descriptor divergence, descoped to v2`. Rewrite target:
   state only "a method type parameter with a self-referential MULTIPLE-bound upper bound is refused; the
   SINGLE-bound case is supported" and the two still-current reasons (Kotlin-vs-Scala erasure-order
   divergence, descriptor matching) — strip "USED to hit", "This was fixed for", "remains refused -- NOT
   because of Object erasure anymore, but because".

2. **`FunctionMapping.kt:776-781`** (moved from 687-692). Full text: `// An enclosing-class-type-parameter-
   bound mapper.refuse (ENCLOSING_CLASS_TYPE_PARAM_BOUND) used to live here. It was removed once the pickler
   crash it guarded against was fixed -- Scala3TreePickler.defDef now threads its real enclosing
   Scala3ClassDef through selfAwareConstructorLevelTypeParam, so a method type parameter bounded by an
   enclosing class type parameter emits a real TYPEREF -> THIS -> TYPEREF <owner> chain. The corresponding
   UnsupportedConstruct enum entry is RETAINED but unused, per UnsupportedFeature.kt's retained-but-unused
   convention.` This is pure history narration describing a refusal that no longer exists anywhere nearby —
   the only present-tense fact worth keeping is the last two sentences (the real mechanism that now handles
   this case, and the retained-but-unused enum entry). Everything about "used to live here" / "was removed
   once" should go.

3. **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/ClassDefMapping.kt:379-381`** (moved from 950-952, same
   file — this one did NOT move to another file post-split). Full text: `The old \`remaining.size <= 1\` cap
   is gone — a type parameter with 2+ upper bounds is now emitted as a Scala 3 intersection bound, not
   refused. The only real failure mode left is an individually-unrepresentable bound, handled by the check
   below.` Rewrite: drop "The old ... cap is gone"; state only "A type parameter with 2+ upper bounds is
   emitted as a Scala 3 intersection bound; the only failure mode is an individually-unrepresentable bound."

4. **MOVED FILE — `kettle-mapper/src/main/kotlin/dev/kettle/mapper/NestedClassRouting.kt:334-338`**, not
   `ClassDefMapping.kt` as both REQUIREMENTS.md and ROADMAP.md's SC1 still say. Phase 118 split
   `mapObjectDef` (where this comment lives) out of `ClassDefMapping.kt` into `NestedClassRouting.kt`. Full
   text: `// A Kotlin \`object\` can be a sealed subtype of a sealed CLASS, not only of a sealed interface.
   // Before this was handled it was silently dropped: every module class was parented to java.lang.Object,
   // so a @Child on the sealed class would have pointed at an object that is not actually a subtype and real
   // scalac would reject the hierarchy. Mirrors mapClassDef's own superClass handling, including its
   // diagnostic-and-bail behaviour.` Rewrite: state only the current rule ("a Kotlin object can be a sealed
   subtype of a sealed class; its superClass is mapped the same way mapClassDef's own superClass is") and
   drop the "Before this was handled it was silently dropped" bug-history sentence.

5. **`FunctionMapping.kt:677-678`** (moved from 588-589, inside `mapPropertyToValDef` or equivalent — the
   function that builds a `Scala3ValDef`). Full text: `// \`prop.isAbstract\` was NOT read anywhere in this
   mapper before this change -- thread it into the constructed Scala3ValDef.` Pure diff-note. Rewrite: either
   delete outright (the field read below it, `isAbstract = isAbstract,`, is self-explanatory) or replace with
   a one-line present-tense note only if there's a non-obvious "why" — there is not; recommend deletion.

6. **`kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/pickle/Scala3TreePickler.kt`** — the audit
   named 6 locations (515, 765, 834, 969, 1008, 1237 in the audit's own numbering); re-measured HEAD finds
   **7 locations**, not 6 — one new site appeared that the audit's 2026-11-04 snapshot did not have (line
   395, likely introduced by Phase 119's extraction work):
   - **:395** (NEW, not in the audit): `// A past intern-order defect came from reordering these \`val\`s;
     moving the clause-building logic into helper functions below keeps every call site here, in the same
     sequence, for that reason.`
   - **:515** (audit's line, now shifted): `... exactly matching real scalac's own clause order -- a past
     intern-order defect came from exactly this mistake, so this stays a distinct step rather than a shared
     loop over an assembled param list.`
   - **:759**: `... gets byte-identical output to before this parameter existed.`
   - **:871**: `... and an object with NO standalone entries pickles byte-identically to before this change.`
   - **:967**: `... (\`value Inner is not a member of object Root\`) before this fix.`
   - **:1006**: `... the single-bound path produced before this was added -- structural byte-identity, not
     test-only -- which is what keeps every golden-byte / read-back guard green and unmoved.`
   - **:1235**: `... instead of throwing, rather than always being written with \`owner = null\` as before this
     was added.`

   All 7 are full KDoc-block or full-line `//` content, never trailing same-line comments — safe to rewrite
   with zero code-line touches. Each one's present-tense rule is already stated in the surrounding sentence;
   the fix is deleting the "before this X" clause, not rewriting the whole sentence.
   **Scope note:** `REQUIREMENTS.md`'s and `ROADMAP.md`'s SC1 file lists for COMMENT-01 both omit
   `Scala3TreePickler.kt` even though the audit's own item 6 — one of its "items 1-10" the audit's closing
   summary explicitly groups under the same COMMENT-01-feeding bucket — is entirely about this file. This
   is a real omission in both planning docs, not a stale-but-harmless rounding error: without
   `Scala3TreePickler.kt` in scope, COMMENT-01's own named 10-item list cannot be satisfied. Recommend the
   plan treats this as a premise correction and includes `Scala3TreePickler.kt` in COMMENT-01's scope,
   consistent with the audit's own grouping.

7. **`kettle-consumer-support/src/main/kotlin/dev/kettle/consumer/support/KotlinJarClassifier.kt:16-22`**
   (unchanged location from the audit; this module/file was untouched by Phases 114-120). Full text:
   `// kotlinx-coroutines WAS listed here (pre-v1.7, when suspend fun/coroutines had no representable Scala
   // 3 shape at all). It is now fully derivable -- kettle-coroutines-runtime's own whole-jar derivation
   // (bypassing this classifier entirely, direct ConsumerMain) proves it end-to-end, real JVM, since v1.7/
   // v2.0. Leaving the prefix here silently passed kotlinx-coroutines-core through EVERY consumer-side
   // delivery layer (Gradle/sbt/Mill) unchanged -- real, undereived Kotlin bytecode, not a hypothetical:
   // measured via examples/coroutines-showcase (\`Dispatchers.getDefault()\` instead of \`.Default\`,
   // \`Flow.collect\`'s raw positional \`Continuation\`/\`Object\` instead of a derived \`using\`/union
   // return).` Rewrite: state only the current, present-tense fact — "kotlinx-coroutines is NOT in this
   denylist: it is fully derivable, proven end-to-end by kettle-coroutines-runtime's own whole-jar
   derivation (bypassing this classifier, direct ConsumerMain)" — and drop "WAS listed here (pre-v1.7...)"
   and "since v1.7/v2.0". The concrete measured symptom (`Dispatchers.getDefault()` etc.) is legitimate "why
   it would be wrong to re-add the prefix" content and can stay, reworded as present-tense consequence
   rather than history.

8. **`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/UnsupportedFeature.kt:145`** — **this is NOT
   a comment.** It is the second constructor argument of an enum entry:
   `ENCLOSING_CLASS_TYPE_PARAM_BOUND("method type-parameter bound referencing an enclosing class type
   parameter", "v1.5 candidate")`. `trackedAs` is a real `val trackedAs: String` field on
   `UnsupportedConstruct`, read by `UnsupportedFeature.render()` and surfaced in actual user-facing
   diagnostic strings (`"... [construct.label; tracked as ${construct.trackedAs}]"`). See **Pitfall 1**
   below — changing this value is a genuine code/data change, not a comment edit, and risks violating SC4
   ("zero touches to assertion or code lines") depending on how literally that's enforced. Two sibling enum
   entries carry the same pattern: `CLASS_LEVEL_APPLIED_FBOUND(..., "BOUNDS-02 residual (v2)")` (:116) and
   `FBOUNDED_METHOD_TYPE_PARAMETER(..., "BOUNDS-02 residual (v2)")` (:128) — both also version-labeled DATA,
   not comments. Recommend excluding all three `trackedAs` values from COMMENT-01's literal-string rewrite
   and treating them as out of this phase's scope (they're diagnostic category codes, not narrative
   comments) — or, if the plan does rewrite them, doing so as an explicit, named, RED/GREEN-pinned code
   change (verify no test asserts the literal string "v1.5 candidate" / "BOUNDS-02 residual (v2)" — confirmed
   absent by a repo-wide grep, see Pitfall 1 — and keep in mind this is then NOT "comment-only" for SC4's
   purposes).

9. **`kettle-mapper/src/main/kotlin/dev/kettle/mapper/Scala3TypeMapping.kt:280`** (unchanged location).
   Context (lines 277-280): `// Higher-kinded: an APPLIED TYPE-PARAMETER reference such as \`F<A>\`.
   // Scala3TreePickler's requireSupportedReference throws on exactly this shape and no measured TASTY form
   // exists. Ordinary applied types (\`Box<String>\`) ARE representable -- the signature-position APPLIEDtpt
   // shape is measured and the pickler has emitted it since v1.0.` Rewrite: drop "since v1.0"; the rest is
   already present-tense and can stay as-is, e.g. "... the signature-position APPLIEDtpt shape is measured
   and the pickler emits it."

10. **`kettle-model/src/main/kotlin/dev/kettle/model/intermediate/KotlinDecls.kt:450-452`** (unchanged
    location). Full text: `/** A Kotlin \`enum class\`. [entries] carries what used to be
    \`KClassDecl.enumEntries\` — mirrors [dev.kettle.model.scala3.Scala3CaseClass.caseAccessors]'s identical
    "payload only this variant carries" shape. */`. Rewrite: drop "what used to be \`KClassDecl.enumEntries\`
    —"; keep the cross-reference to `Scala3CaseClass.caseAccessors`'s shape, which is a real, current,
    load-bearing "why" (explains the design pattern, not history): "A Kotlin \`enum class\`. [entries] mirrors
    [dev.kettle.model.scala3.Scala3CaseClass.caseAccessors]'s 'payload only this variant carries' shape."

**Net count:** With item 8 excluded as non-comment data, items 1-7 and 9-10 give **9 genuine comment
locations** (item 6 alone covering 7 distinct lines within one file). If the plan chooses to also touch
item 8's three enum-data strings, that is a 10th "item" but is NOT a comment-only change — flag explicitly
rather than silently letting it slip through SC4's comment-only gate.

## COMMENT-02 — `Scala3Tree.kt` per-field KDoc trim

**File:** `kettle-model/src/main/kotlin/dev/kettle/model/scala3/Scala3Tree.kt` (867 lines total).

`Scala3DefDef` is declared at line 311; its KDoc-bearing fields run lines 311-421:
`contextParams` (316-325), `jvmOwnerInternalName` (329, one-line), `jvmOwnerIsStatic` (331-332, one-line),
`synthesis` (334-343), `valueClassMangledHost` (345-353), `isAbstract` (355-371), `jvmMethodName` (373-374,
one-line), `suspendClause` (376-387), `directBridgeReturn` (389-397), `directBridgeParamIndices` (399-406),
`directBridgeReceiver` (408-414), `valueClassMemberBridge` (416-420).

**Confirmed verbatim-repeated boilerplate** (audit's claim holds exactly): all three `directBridge*` fields
end their KDoc with the identical clause:
- `directBridgeReturn` (:396): `"Defaults to \`false\`, a no-op for every existing construction site."`
- `directBridgeParamIndices` (:403): `"Defaults to empty, a no-op for every existing construction site."`
- `directBridgeReceiver` (:412-413): `"Defaults to \`false\`, a no-op for every existing construction
  site."`

This is genuinely mergeable: state the "defaults to a no-op" rule once (e.g. in a short intro sentence
before the three fields, or in the last field's KDoc with "ditto" for its siblings), not three times
verbatim.

`Scala3ObjectDef` is declared at line 721; its KDoc'd fields run 722-772: `jvmFacadeInternalName` (731-737),
`nestedClasses` (739-747), `nestedObjects` (750-771, the longest single field KDoc in the file, 22 lines).
No verbatim-repeated phrase was found among `Scala3ObjectDef`'s fields (unlike `Scala3DefDef`'s three
`directBridge*` siblings) — its volume problem is length per field, not literal duplication across fields.

**`Scala3TreePickler` already has a class-level KDoc** (lines 22-39, right above `class Scala3TreePickler(...)`
at line 42) — COMMENT-02 does NOT require adding a new KDoc block; it can be extended with whatever
glossary/pointer content is needed. This closes the open question the ROADMAP's own phase description
flagged as a possible scope-widener.

**Important correction to COMMENT-02's literal wording:** "a single pointer to `Scala3TreePickler`'s own
KDoc for the mechanism why" does not fit every field. Grepping `Scala3TreePickler.kt` for each field name
shows:
- **Read by the pickler** (so pointing to `Scala3TreePickler`'s KDoc is accurate): `contextParams` (:397,
  402, 417+), `isAbstract` (:116, 434, 635), `suspendClause` (:417, 424, 430+).
- **NOT read anywhere in `Scala3TreePickler.kt`** (zero matches): `jvmOwnerInternalName`,
  `jvmOwnerIsStatic`, `synthesis`, `valueClassMangledHost`, `jvmMethodName`, `directBridgeReturn`,
  `directBridgeParamIndices`, `directBridgeReceiver`, `valueClassMemberBridge`. These fields are consumed
  entirely by the runtime-backing layer — confirmed for `DIRECT_BOX_BRIDGE` (the mechanism
  `directBridgeReturn`/`directBridgeParamIndices`/`directBridgeReceiver`'s own KDoc already names) by `grep
  -rl DIRECT_BOX_BRIDGE`, which resolves to
  `kettle-tasty-emitter/src/main/kotlin/dev/kettle/emitter/classfile/RuntimeBackingPass.kt` and sibling
  files under `classfile/` — **this milestone's own excluded, concurrently-migrating directory.**

Pointing these fields' KDoc at `Scala3TreePickler` would be factually wrong (the pickler never reads them).
The safe, honest fix: point each field at whichever class genuinely owns its mechanism — `Scala3TreePickler`
for the three pickler-read fields, and the real (named, not linked — the target file is in the excluded
directory, so a `[ClassName]` KDoc hyperlink into it should not be added, but the class name in plain text
is fine to mention, it is only EDITING that excluded directory this milestone forbids, not NAMING a class
in it) runtime-backing class for the rest, e.g. "see `RuntimeBackingPass`'s `DIRECT_BOX_BRIDGE` handling" for
the three `directBridge*` fields. This is a direct premise correction the plan must make; COMMENT-02's
one-target-class framing is too narrow for the actual field set.

## COMMENT-03 — `Scala3TreePickler.kt` citation trailers

All 14 current `*GroundTruthTest`/`*AcceptanceTest` citations in `Scala3TreePickler.kt` (grep
`[A-Za-z]+(GroundTruthTest|AcceptanceTest)`, src/main only):

| Line | Cited test / constant | Claim it proves |
|------|------------------------|------------------|
| 420 | `TrailingUsingClauseGroundTruthTest` / `TRAILING_USING_NONEMPTY_OWN_CLAUSE_TAGS` | SPLITCLAUSE placement for a trailing suspend `using` clause |
| 706 | `MutablePropertyGroundTruthTest` | Class-body `var` setter DEFDEF shape (`x_=`, MUTABLE+FIELDaccessor flags) |
| 742 | `ObjectShapeAcceptanceTest` | Object-pickling byte-identity is proven by a readback test, not a golden byte array |
| 822 | `MutablePropertyGroundTruthTest` | Same mutable-setter convention, object-body call site |
| 847 | `ArrowShapeGroundTruthTest.NESTED_CLASS_TYPEDEF_TAGS` | Nested case-class TYPEDEF/VALDEF/TYPEDEF$ ordering |
| 885 / 896 | `EnumGroundTruthTest.ENUM_CASE_VALDEF_FLAG_TAGS` | Enum-case VALDEF flag order (CASE, STATIC, ENUM) |
| 913 | `GenericTypeAliasGroundTruthTest.GENERIC_ALIAS_TAGS` | Generic typealias LAMBDAtpt shape |
| 1012 | `IntersectionBoundShapeAcceptanceTest` | Bare `ANDtype` operand encoding in a `TYPEBOUNDStpt` slot |
| 1343 / 1697 | `EnumGroundTruthTest.ENUM_VALUES_APPLIED_TAG` | Declared-applied-type tag selection (`APPLIEDtpt`) |
| 1373 | `EnumGroundTruthTest`'s `Mirror.Sum` KDoc | Owner-qualified `THIS` prefix shape for `Mirror.Product`/`Sum` |
| 1388 | `ArrowShapeGroundTruthTest.NESTED_CLASS_OWNER_USES_OBJECTCLASS_NAME` | A CLASS owner does NOT use the OBJECTCLASS name form |
| 1521 | `CaseClassGroundTruthTest` ("case class constructor parameters are PARAM children...") | Primary-constructor PARAM nodes always use `identTpt`, unconditionally |

**Each of the 14 sites cites a DIFFERENT specific constant or claim, woven directly into the sentence
explaining the rule — this is not a repeated boilerplate trailer appended mechanically at every site.**
Reading the full context around each (done for all 14 during this research) confirms none of them share
literal repeated wording beyond generic connective words ("measured", "ground-truth measured"). **A naive
reading of COMMENT-03 — delete every individual citation and add one line to the class KDoc — would destroy
real information**: `EnumGroundTruthTest` alone is cited for at least 4 different, unrelated claims (VALDEF
flag order, declared-applied-type tag, `Mirror.Sum` owner-qualification shape — each backed by its own named
constant/KDoc section within that one test class), and `ArrowShapeGroundTruthTest`/`MutablePropertyGroundTruthTest`
are each cited twice for two different claims apiece. A single glossary line per test class cannot capture
which specific constant proves which specific call-site claim without becoming as long as the current
inline citations, just relocated.

**Recommended, information-preserving interpretation of COMMENT-03** (a scope correction the plan should
record explicitly): add a short "Proof glossary" paragraph to `Scala3TreePickler`'s own class KDoc (which
already exists, see COMMENT-02 above) naming the 8 distinct test classes and one line each on what kind of
claim they ground-truth (e.g. "`EnumGroundTruthTest`: enum-case VALDEF/companion/Mirror shapes measured
against real scalac's enum output"), stating ONCE that every inline `(ClassName.CONSTANT)` citation below
points into one of these. At each of the 14 call sites, shorten the citation to the bare
`ClassName.CONSTANT_NAME` (or class + quoted KDoc fragment where there's no named constant) with the
repeated connective preamble ("measured", "ground-truth measured", "real scalac's own measured... confirmed")
trimmed to the minimum needed for the sentence to parse — but do NOT delete the specific pointer itself at
any of the 14 sites. This satisfies "not repeated at every call site" for the generic *preamble* wording
while keeping the actual proof-to-claim mapping intact. If the planner instead takes SC3 completely literally
(one pointer, full stop, nothing at the 14 sites), flag to the user that this loses the specific-constant
traceability a future contributor would need to re-verify or update a shape after a Scala version bump.

## `Scala3TreePickler.kt`'s own class KDoc is in scope here too

Since COMMENT-01 item 6 (7 refactor-history sites) and COMMENT-03 (14-site citation consolidation) both land
in `Scala3TreePickler.kt`, and COMMENT-02 wants a pointer added to its class KDoc, this single file collects
three separate requirements' worth of edits. It is large (1712 lines) and should get its own plan (or at
least its own commit within a plan), separate from the `kettle-mapper`/`kettle-model` clusters.

## Diff-safety confirmation (SC4 — comment-only diffs)

Every location identified above (all COMMENT-01 items except the excluded `UnsupportedFeature.kt` data
strings, all of COMMENT-02's KDoc trims, all 14 COMMENT-03 citations) is either:
- a full KDoc block (`/** ... */`) spanning its own lines, or
- a full-line `//` comment (nothing else on the line).

**None are trailing same-line comments on a code line.** Every proposed edit can be done by replacing whole
comment lines/blocks without touching any code or assertion line, so SC4 ("git diff ... shows comment-only
changes") is achievable as literally stated — EXCEPT for `UnsupportedFeature.kt`'s `trackedAs` data strings
(item 8), which are genuine code/data lines; see Pitfall 1.

## Gate Module Set

Prior phases' before/after gates (Phase 114: 6 modules, Phase 120: 7 modules, adding `kettle-model` fresh)
each widened the gate only to cover modules whose `src/main` the phase actually touched, plus their
downstream dependents. Phase 121 touches:
- `kettle-model` (`UnsupportedFeature.kt`, `KotlinDecls.kt`, `Scala3Tree.kt`)
- `kettle-mapper` (`FunctionMapping.kt`, `ClassDefMapping.kt`, `NestedClassRouting.kt`, `Scala3TypeMapping.kt`)
- `kettle-tasty-emitter` (`Scala3TreePickler.kt`)
- `kettle-consumer-support` (`KotlinJarClassifier.kt`) — **never touched by any prior v2.10 phase**

`build.gradle.kts` dependency grep shows `kettle-model` is an `implementation`/`api` dependency of
`kettle-mapper`, `kettle-tasty-emitter`, `kettle-metadata-frontend`, `kettle-testkit`, and (transitively)
`kettle-compiler-plugin`/`kettle-consumer`/`kettle-gradle-plugin`. `kettle-consumer-support` has no project
dependencies of its own but IS depended on by `kettle-gradle-plugin` (`implementation(project(":kettle-
consumer-support"))`). Recommended gate set, matching this milestone's "every downstream-dependent module"
standard: `kettle-model`, `kettle-mapper`, `kettle-tasty-emitter`, `kettle-compiler-plugin`,
`kettle-metadata-frontend`, `kettle-consumer`, `kettle-consumer-support`, `kettle-testkit`,
`kettle-gradle-plugin` — **9 modules, the widest gate of any phase in this milestone so far** (previous max
was 7 in Phase 120). `kettle-consumer-support` and `kettle-gradle-plugin` are both new to this milestone's
gate and should be named explicitly as such in the plan, mirroring how Phase 120 called out `kettle-model`
as "new to this milestone's gate."

Since this is a comment-only change, the expectation for every one of these 9 modules is a
byte-identical pass/fail/skip count with **zero new tests** (unlike Phases 115/117/119/120, which each added
RED-first tripwire pins before their behavior-preserving refactor). There is no behavior to pin here — the
"test" IS the before/after diff itself.

## Plan Structure Recommendation

Every file identified is independent (pure comment text, no shared symbols being renamed, no compile-order
coupling across files). A single plan COULD cover everything with zero technical risk. However, matching
this milestone's own established granularity (3-6 plans per phase, even for phases with equally low
technical risk, e.g. Phase 120's semantic-helper swaps), and to keep each commit's diff reviewable against
the "comment-only" guarantee, recommend:

1. **kettle-model cluster**: `UnsupportedFeature.kt` (with the data-vs-comment carve-out from Pitfall 1
   explicitly decided and recorded), `KotlinDecls.kt`, `Scala3Tree.kt` (COMMENT-02's field-KDoc trim).
2. **kettle-mapper cluster**: `FunctionMapping.kt` (items 1, 2, 5), `ClassDefMapping.kt` (item 3),
   `NestedClassRouting.kt` (item 4), `Scala3TypeMapping.kt` (item 9).
3. **kettle-consumer-support**: `KotlinJarClassifier.kt` (item 7) — tiny, could be folded into plan 2 or 4
   instead of standing alone if the planner prefers fewer plans.
4. **kettle-tasty-emitter**: `Scala3TreePickler.kt` — item 6's 7 sites, COMMENT-02's class-KDoc pointer
   additions, and COMMENT-03's 14-site consolidation, all in one file.
5. **Closing gate**: fresh two-worktree before/after test re-run across the 9-module gate set above, `git
   diff` comment-only-ness verification per file, requirements bookkeeping (tick COMMENT-01/02/03).

## Common Pitfalls

### Pitfall 1: `UnsupportedFeature.kt`'s version-labeled strings are data, not comments
**What goes wrong:** Treating the audit's item 8 (`"v1.5 candidate"`) as an ordinary comment rewrite and
editing the enum constructor argument directly.
**Why it happens:** The ROADMAP/REQUIREMENTS text describes it as "a milestone-version label embedded as a
registry value" and groups it with the other 9 comment-text items without flagging the type difference.
**How to avoid:** `UnsupportedConstruct.trackedAs` (`UnsupportedFeature.kt:30`) is a real `val: String` field,
read by `UnsupportedFeature.render()` (`:167-169`) and surfaced in `kettle`-prefixed diagnostic warnings a
real compile emits. A repo-wide grep confirms no test asserts the exact literal value "v1.5 candidate" or
"BOUNDS-02 residual (v2)" (`ArrowModuleCompileSmokeTest` only regex-matches the generic `"; tracked as
[^\]]+]$"` shape and a set of `label`s, never `trackedAs`'s literal text), so changing these three values
would not break an existing assertion — but it is still a genuine code-line change, not a comment edit, and
counting it toward COMMENT-01's "comment-only diff" claim (SC4) would be factually wrong. Decide explicitly:
either exclude these 3 values from this phase's scope (recommended — they're diagnostic category codes, a
legitimate thing to keep terse even if it mentions a version), or rewrite them as a disclosed, intentional
exception to SC4 exactly the way Phase 120 disclosed its one intentional test-count exception.
**Warning signs:** A `git diff` on `UnsupportedFeature.kt` showing a changed string INSIDE an enum
constructor call (not inside `/** */` or `//`) is the tell — catch it before commit.

### Pitfall 2: Trusting the audit's/ROADMAP's line numbers or file list without re-grepping
**What goes wrong:** Phases 115-120 (REFACTOR-01/02/03/07/08, HELPER-01/02/03) all restructured exactly the
files this phase's comments live in — `FunctionMapping.kt` was reflowed by Phase 115's extraction,
`ClassDefMapping.kt` was split into 3 files by Phase 118 (moving item 4's comment into `NestedClassRouting.kt`
entirely), and `Scala3TreePickler.kt` gained at least one new "before this X" refactor-history comment since
the audit (line 395) that was never in the original 6-location list. Planning against the audit's own line
numbers (515, 765, 834, 969, 1008, 1237) would miss line 395 and mislocate every other site.
**How to avoid:** Re-grep each target file immediately before writing the plan's task list; use this
document's already-current line numbers as a starting point but re-verify at execution time too (another
phase could land between planning and execution in a fast-moving multi-agent session).
**Warning signs:** A line number that doesn't match the quoted text when the plan opens the file.

### Pitfall 3: Over-literal reading of COMMENT-03's "consolidate to one pointer"
**What goes wrong:** Deleting all 14 inline citations and replacing them with a single generic "proofs live
in the `*GroundTruthTest`/`*AcceptanceTest` suite" sentence in the class KDoc. This technically satisfies
"not repeated at every call site" but destroys the specific claim-to-proof mapping a future contributor needs
to re-verify a shape after, say, a Scala 3.10 bump changes one of these encodings.
**How to avoid:** See the COMMENT-03 section above — consolidate only the repeated generic preamble into a
glossary, keep each site's specific `ClassName.CONSTANT` (or KDoc-section) pointer.
**Warning signs:** After the edit, a reader can no longer answer "which test proves THIS specific tag order"
without re-running all 8 test classes to find out.

### Pitfall 4: Assuming `Scala3TreePickler`'s KDoc is the right pointer target for every `Scala3DefDef` field
**What goes wrong:** COMMENT-02's literal text says to point every trimmed field's KDoc at
`Scala3TreePickler`'s own KDoc. Several fields (`directBridgeReturn`, `directBridgeParamIndices`,
`directBridgeReceiver`, `valueClassMangledHost`, `valueClassMemberBridge`, `jvmOwnerInternalName`,
`jvmOwnerIsStatic`, `synthesis`, `jvmMethodName`) are never read by `Scala3TreePickler.kt` at all — their
real consumer is the runtime-backing layer under the milestone's excluded `emitter/classfile/` directory.
**How to avoid:** Point each field at whichever class genuinely reads it (verified field-by-field in the
COMMENT-02 section above); naming a class in that excluded directory in a KDoc comment is fine (it's a
read-only reference, not an edit to that directory), only editing files under `emitter/{classfile,asm}/` is
forbidden this milestone.
**Warning signs:** A KDoc pointer like "see `Scala3TreePickler`'s own KDoc" on a field that a grep of
`Scala3TreePickler.kt` shows is never referenced there.

## Validation Architecture

(`workflow.nyquist_validation` is `true` in `.planning/config.json`, so this section is included.)

### Test Framework
| Property | Value |
|----------|-------|
| Framework | JUnit 5, run via Gradle `test` task per module |
| Config file | Root `build.gradle.kts` + per-module `build.gradle.kts` (no separate JUnit config file) |
| Quick run command | `./gradlew :MODULE:test --tests '*Name*' --rerun` (see `kettle-gradle-build-hygiene` skill) |
| Full suite command | `./gradlew :MODULE:test --continue --console=plain` per module, or a combined `--continue` run across all 9 gate modules |

### Phase Requirements -> Test Map
This phase adds **zero new tests** — it is a pure comment/KDoc rewrite with no new or changed behavior to
pin. Its own "test" is the before/after diff itself.

| Req ID | Behavior | Test Type | Automated Command | File Exists? |
|--------|----------|-----------|-------------------|-------------|
| COMMENT-01 | Comment text changes produce zero behavior change | full-suite diff | `./gradlew :MODULE:test --continue` per gate module, base vs. head | N/A — existing suite |
| COMMENT-02 | KDoc trim produces zero behavior change | full-suite diff | same | N/A |
| COMMENT-03 | Citation consolidation produces zero behavior change | full-suite diff | same | N/A |

### Sampling Rate
- **Per task commit:** a targeted `./gradlew :MODULE:compileKotlin` (comment edits can still break
  compilation if a KDoc `[Reference]` link target is mistyped — Kotlin's KDoc `[X]` links are NOT
  compiler-checked by default but a stray unescaped `*/` or unbalanced bracket inside a rewritten block can
  break parsing) plus a quick `grep` for the removed phrase to confirm it's gone everywhere intended.
- **Per wave/plan merge:** full `:MODULE:test` for every module the plan's files live in.
- **Phase gate:** the closing plan's fresh two-detached-worktree before/after full-suite run across all 9
  gate modules, exactly the established Phase 114-120 pattern.

### Wave 0 Gaps
None — existing test infrastructure covers all phase requirements (there is no new behavior to test; the
existing suite, re-run before and after, is the whole verification mechanism).

## Sources

### Primary (HIGH confidence — direct repo measurement, this session)
- `grep -rn` across `src/main` for refactor-history/version-citation patterns (`used to`, `before this`,
  `was removed`, `previously`, `no longer`, `Phase \d+`, `v\d+\.\d+`, `[A-Z]{4,}-\d{2}`, `\.kt:\d+`) — run
  2026-11-05 against repo HEAD `2c25fe05`.
- Direct `Read` of `FunctionMapping.kt`, `ClassDefMapping.kt`, `NestedClassRouting.kt`,
  `KotlinJarClassifier.kt`, `UnsupportedFeature.kt`, `Scala3TypeMapping.kt`, `KotlinDecls.kt`, `Scala3Tree.kt`,
  `Scala3TreePickler.kt` at their current, real line numbers.
- `grep -rln`/`grep -n` for `trackedAs`, `DIRECT_BOX_BRIDGE`, and each `Scala3DefDef` field name across the
  whole repo to confirm the data-vs-comment distinction and the true mechanism-owner per field.
- `build.gradle.kts` dependency greps for the gate module-set recommendation.
- `.planning/research/v2.10-cleanup-audit.md` (2026-11-04) — the original audit, re-verified rather than
  trusted at face value.
- `.planning/REQUIREMENTS.md`, `.planning/ROADMAP.md`, `.planning/STATE.md` — this milestone's own
  requirement text and Phase 114-120 closing evidence, used to establish gate-set and plan-granularity
  precedent.
- `.claude/skills/kettle-gradle-build-hygiene/SKILL.md` + `references/citation-cleanup-examples.md`,
  `.claude/skills/kettle-test-authoring/SKILL.md`'s "Comments state the why" section,
  `.claude/skills/kettle-gsd-phase-workflow/SKILL.md` — standing project comment-style rules.

### Secondary / Tertiary
None — no external-library claim was made in this research; everything is a direct, reproducible repo
measurement.

## Metadata

**Confidence breakdown:**
- Comment-location accuracy (COMMENT-01 items 1-10): HIGH — every item re-grepped and re-quoted against
  live HEAD, not taken from the audit.
- Data-vs-comment classification (`UnsupportedFeature.kt`): HIGH — confirmed by reading the field
  declaration, its one call site (`render()`), and a repo-wide grep for literal-value test assertions.
- COMMENT-02 field-to-mechanism-owner mapping: HIGH — confirmed by grepping `Scala3TreePickler.kt` for each
  field name and tracing `DIRECT_BOX_BRIDGE` to its real defining file.
- COMMENT-03 citation-granularity claim: HIGH — all 14 sites individually read in context.
- Gate module-set recommendation: HIGH for the dependency graph (read directly from `build.gradle.kts`
  files); MEDIUM for whether `kettle-gradle-plugin` must be in the gate vs. optional, since it only
  transitively depends on the touched `kettle-consumer-support` file through one import, not a direct
  comment-adjacent change — recommend including it anyway per this milestone's "every downstream-dependent
  module" standard, but flag as the one soft call in this document.

**Research date:** 2026-11-05
**Valid until:** This research is tied to the exact current HEAD (`2c25fe05`) of a fast-moving, multi-agent
milestone; if another phase's plan lands before Phase 121 is planned/executed, re-grep every cited
`file:line` before trusting it (see Pitfall 2) — treat this as valid for at most a few hours of wall-clock
time in this session, not a stable 30-day research artifact.
