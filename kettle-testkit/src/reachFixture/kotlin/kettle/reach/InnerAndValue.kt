package kettle.reach

/*
 * The medium-effort v0.2 fidelity constructs, layered onto the consumer path from the SAME plain-kotlinc
 * `reachFixture` jar as `ReachSurface.kt` (package `kettle.reach`, NO `halotukozak.kettle` -- `ReachFixtureHygieneTest`
 * grep-asserts). Every construct is run rung-3 on BOTH Scala 3 matrix legs by `InnerClassConsumerProofTest`
 * / `ValueClassConsumerProofTest`, with `InnerClassDifferentialTest` proving the metadata front-end's
 * inner-class `$outer` synthesis produces the same normalized `KModule` shape as the shipped IR-plugin
 * oracle.
 *
 * Per the falsifiable "refuse more, ship less" framing: a construct that clears the rung-3 bar is SHIPPED;
 * one that does not becomes a LOCATED skip-with-warning + Java-interop fallback -- never a silent gap.
 */

// --- 8. Inner classes ------------------------------------------------------------------------------
// KmClass.isInner is first-class. MetadataClassExtractor folds the outer instance in as a leading
// constructor parameter (`OUTER_BASE_NAME = "outer"`, Option B, mirroring IrModuleExtractor). A
// single-level inner class of a NON-generic outer ships. An inner class of a GENERIC outer
// (`isOuterGeneric`) now SHIPS too: the shared mapper promotes the outer's own type parameters onto the
// inner class's own declared `typeParameters`, so a Scala consumer supplies the outer's type argument
// explicitly at construction.

/** Single-level `inner class` of a non-generic outer -- the Option-B happy path. `describe()` reads BOTH
 *  outer state (`tag`) and inner state (`n`), so `"x:5"` proves the folded `$outer` wiring is correct,
 *  not merely present (a null/stale outer would give `"null:5"` / an NPE). */
class Outer(val tag: String) {
    inner class Inner(val n: Int) {
        fun describe(): String = tag + ":" + n
    }
}

/** `inner class` of a GENERIC outer -- `isOuterGeneric`. The outer's own type parameter is promoted onto
 *  `View`'s own declared `typeParameters`, so a Scala consumer constructs `new View[T](outer)`, supplying
 *  the outer's type argument explicitly. `seedValue()` returns the outer's captured type parameter BARE --
 *  the literal ROADMAP SC1 shape -- proving no unchecked cast is needed to read it. */
class GenericOuter<T>(val seed: T) {
    inner class View {
        fun label(): String = "view:" + seed

        fun seedValue(): T = seed
    }
}

// --- 9. @JvmInline value class -- the top-level-fun slice -------------------------------------------
// v0.2's OWN shipped scope is TOP-LEVEL FUNCTIONS ONLY (`valclass scope: functions`): a top-level `fun`
// taking/returning a single-field `@JvmInline value class` over a primitive/`String` at a direct
// non-nullable position ERASEs everywhere to the underlying and forwards to kotlinc's real `-<hash>`
// mangled method (`ModuleFacadeRuntimeBacking`). The value-class DECLARATION itself is skipped
// (MetadataClassExtractor.extractClass out-of-scope guard, mirroring the IR early-return). Every OTHER
// value-class shape -- generic/nullable/Any position, non-primitive underlying, nested value class,
// class-member/property/ctor-param -- is refused with a located diagnostic.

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

/** A value class in generic position (`List<UserId>`) -- ships now that the class itself derives. */
fun idCount(ids: List<UserId>): Int = ids.size

/** Builds a real `List<UserId>` a Scala consumer reads back element-by-element. */
fun idsOf(): List<UserId> = listOf(UserId(10L), UserId(20L))

// --- 10. Generic-constructor / applied-parent APPLIEDtype (161) -- FIXED -----------------------------
// `class X : SomeInterface<Concrete>` -- a non-delegation applied class-path mixin parent. This used to
// hit a `Scala3TreePickler` gap: real scalac could not unpickle Kettle's emitted `APPLIEDtpt`(162)-shaped
// applied parent for ANY `class X : SomeInterface<Concrete>` (`scala.MatchError: 162`). FIXED by writing
// the semantic `APPLIEDtype`(161) tag for an `IDENTtpt` node's own trailing type -- the tag real dotc's
// `readType()` reads for this grammar production -- instead of the tree-reader `APPLIEDtpt`(162) tag
// that always crashed it.
//
// NB: the naive shape `class Wrapper : Comparable<Wrapper>` does NOT reproduce the gap on the metadata
// path -- `kotlin/Comparable` is a compiler built-in with no `.class` file, so the supertype partition
// drops it and `Wrapper` maps as a plain class. A USER generic interface (`GRepo<T>`, declared in
// `ReachSurface.kt`) is used instead -- it resolves, so the applied parent is genuinely emitted.
class AppliedIntRepo(private val n: Int) : GRepo<Int> {
    override fun of(): Int = n
}

// --- 11. Generic-interface-override boxing -- sub-shape coverage -----------------------------------
// 61-05 fixed the RETURN-position case above (AppliedIntRepo.of()). These two fixtures prove real
// kotlinc's own bridge already handles the PARAMETER-position case, and the existing nullable-boxing
// trigger already handles a return position that is BOTH an override AND nullable -- neither needed
// new mapper work, per the real javap measurement this plan's own evidence records.

/** PARAMETER-position override of a generic interface's bare type parameter -- the specialized method
 *  keeps its raw primitive descriptor; kotlinc's own synthetic bridge absorbs the box/unbox. */
interface GComparator<T> {
    fun cmp(a: T, b: T): Int
}

class IntComparator : GComparator<Int> {
    override fun cmp(a: Int, b: Int): Int = a - b
}

/** RETURN-position override that is ALSO nullable -- the existing nullable-boxing trigger alone
 *  already produces the boxed descriptor kotlinc emits here, independent of override status. */
interface GBox<T> {
    fun getOrNull(): T?
}

class IntBox(private val n: Int?) : GBox<Int> {
    override fun getOrNull(): Int? = n
}
