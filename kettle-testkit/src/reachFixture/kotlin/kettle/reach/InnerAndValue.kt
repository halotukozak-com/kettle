package kettle.reach

/**
 * Phase 24 / 24-06-PLAN.md (CPARITY-06, the M batch -- "refuse more, ship less" boundary): the
 * medium-effort v1.1 fidelity constructs, layered onto the consumer path from the SAME plain-kotlinc
 * `reachFixture` jar as `ReachSurface.kt` (package `kettle.reach`, NO `dev.kettle` -- `ReachFixtureHygieneTest`
 * grep-asserts). Every construct is run rung-3 on BOTH Scala 3 matrix legs by `InnerClassConsumerProofTest`
 * / `ValueClassConsumerProofTest`, with `InnerClassDifferentialTest` proving the metadata front-end's
 * inner-class `$outer` synthesis produces the same normalized `KModule` shape as the shipped Phase-13 IR
 * oracle.
 *
 * Per the falsifiable "refuse more, ship less" framing: a construct that clears the rung-3 bar is SHIPPED;
 * one that does not becomes a LOCATED skip-with-warning + Java-interop fallback, recorded per-construct in
 * `24-REACH-LEDGER.md` -- never a silent gap.
 */

// --- 8. Inner classes (INNER-01) ------------------------------------------------------------------
// KmClass.isInner is first-class. MetadataClassExtractor folds the outer instance in as a leading
// constructor parameter (`OUTER_BASE_NAME = "outer"`, Option B, mirrors IrModuleExtractor / Phase 13's
// 13-INNER-VERDICT.md). A single-level inner class of a NON-generic outer ships; an inner class of a
// GENERIC outer (`isOuterGeneric`) is refused by the frozen shared mapper with a located INNER_CLASS
// diagnostic, exactly as the IR path refuses it.

/** Single-level `inner class` of a non-generic outer -- the Option-B happy path. `describe()` reads BOTH
 *  outer state (`tag`) and inner state (`n`), so `"x:5"` proves the folded `$outer` wiring is correct,
 *  not merely present (a null/stale outer would give `"null:5"` / an NPE). */
class Outer(val tag: String) {
    inner class Inner(val n: Int) {
        fun describe(): String = tag + ":" + n
    }
}

/** `inner class` of a GENERIC outer -- `isOuterGeneric`. Per 13-INNER-VERDICT.md ("Still refused either
 *  way") this captures the outer's type parameters, which Kettle does not represent: the frozen mapper
 *  refuses it with a located INNER_CLASS diagnostic. Recorded as a LOCATED SKIP + Java-interop fallback. */
class GenericOuter<T>(val seed: T) {
    inner class View {
        fun label(): String = "view:" + seed
    }
}

// --- 9. @JvmInline value class -- the top-level-fun slice (VALCLASS-01/02, FUTURE-05/06) ----------
// v1.1's OWN shipped scope is TOP-LEVEL FUNCTIONS ONLY (`valclass scope: functions`,
// 17-VALUE-CLASS-VERDICT.md): a top-level `fun` taking/returning a single-field `@JvmInline value class`
// over a primitive/`String` at a direct non-nullable position ERASEs everywhere to the underlying and
// forwards to kotlinc's real `-<hash>` mangled method (`ModuleFacadeRuntimeBacking`). The value-class
// DECLARATION itself is skipped (MetadataClassExtractor.extractClass out-of-scope guard, mirrors the IR
// early-return). Every OTHER value-class shape -- generic/nullable/Any position, non-primitive underlying,
// nested value class, class-member/property/ctor-param -- is refused with the located FUTURE-05 diagnostic.

@JvmInline
value class UserId(val raw: Long)

@JvmInline
value class Slug(val text: String)

/** Top-level fun taking + returning a value class over a primitive -- erases everywhere to `Long`. */
fun mint(raw: Long): UserId = UserId(raw)

fun render(id: UserId): String = "user-" + id.raw

/** Value class over `String` -- erases everywhere to `String`. */
fun slugify(s: String): Slug = Slug(s.lowercase())

/** Unsigned primitive -- a stdlib `@JvmInline value class`; rides the same erase+mangle mechanism,
 *  erasing to the signed underlying `Int`. `classifierRef` resolves `kotlin/UInt` off the denylisted-from-
 *  deriving-but-not-from-resolving stdlib. RAW round-trip only (unsigned arithmetic semantics out of scope). */
fun twice(u: UInt): UInt = u + u

/** OUT-OF-SLICE: a value class in generic position (`List<UserId>`). Refused with the located FUTURE-05
 *  diagnostic -- the position-scoped erase never fires here, and `unrepresentableReason` keeps refusing. */
fun idCount(ids: List<UserId>): Int = ids.size

// --- 10. Generic-constructor / applied-parent APPLIEDtype (161) -- FIXED (34.1-02, A1FIX-01) -----
// `class X : SomeInterface<Concrete>` -- a non-delegation applied class-path mixin parent. Per
// FEATURE-PARITY.md row 27 / 16-04 this hit the pre-existing `Scala3TreePickler` gap through v1.3 and
// v1.4 Phases 30-34: real scalac could not unpickle Kettle's emitted `APPLIEDtpt`(162)-shaped applied
// parent for ANY `class X : SomeInterface<Concrete>` (`scala.MatchError: 162`). v1.4 Phase 34.1 (A1FIX-01)
// FIXED this by writing the semantic `APPLIEDtype`(161) tag for an `IDENTtpt` node's own trailing type --
// the tag real dotc's `readType()` reads for this grammar production -- instead of the tree-reader
// `APPLIEDtpt`(162) tag that always crashed it.
//
// NB: the plan's literal shape `class Wrapper : Comparable<Wrapper>` does NOT reproduce the gap on the
// metadata path -- `kotlin/Comparable` is a compiler built-in with no `.class` file, so the supertype
// partition drops it and `Wrapper` maps as a plain class. A USER generic interface (`GRepo<T>`, declared
// in `ReachSurface.kt`) is used instead -- it resolves, so the applied parent is genuinely emitted.
class AppliedIntRepo(private val n: Int) : GRepo<Int> {
    override fun of(): Int = n
}
