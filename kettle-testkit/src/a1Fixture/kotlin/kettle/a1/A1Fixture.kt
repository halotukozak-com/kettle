// Phase 34.1 / 34.1-01 (A1FIX-01) -- a FIFTEENTH, PARALLEL plain-kotlinc fixture (package kettle.a1,
// distinct from every prior fixture package) carrying BOTH triggering shapes of the "A1 tag-confusion
// family" (`scala.MatchError: 162` -- dotc's SEMANTIC type reader has no case for TASTY tag 162
// (`APPLIEDtpt`), only 161 (`APPLIEDtype`); Kettle's pickler always wrote 162 regardless of position).
// Phases 19-33's own fixture source sets are frozen evidence and are NOT edited -- in particular
// `coreFixture`, `reachFixture`, `corruptFixture`, `dataObjectFixture`, `requestBodyFixture` and
// `multifileFixture` stay byte-unchanged. This fixture is deliberately plain Kotlin -- ZERO `dev.kettle`
// involvement, no Kettle plugin, no Kettle library dependency -- and must NOT be edited by any later phase
// once Phase 34.1 closes; it is a permanent, committed regression fixture (34.1-RESEARCH.md "Claude's
// Discretion": committing it "costs nothing and gives a fast, real-library-independent regression guard").
package kettle.a1

/**
 * `Marker : Range<Any?>` reproduces `org.http4k.core.Wildcard`'s mechanism: an APPLIED type reference in a
 * class's own PARENT position (`data object Wildcard : SimpleRange<*>` in real http4k), written through
 * `Scala3TreePickler.identTpt` (used by `moduleClass`'s trait-parent list). Real dotc reads a class's own
 * parent-type list through the SEMANTIC reader (`readType()`), which has no case for tag 162 -- Kettle's
 * pickler always wrote 162 there, crashing with `scala.MatchError: 162 (of class java.lang.Integer)`. This
 * fixture reproduces the SAME mechanism with no `data object` support required and no real http4k jar.
 */
interface Range<T> {
    fun containsAll(x: List<T>): Boolean
}

object Marker : Range<Any?> {
    override fun containsAll(x: List<Any?>): Boolean = true
}

/**
 * `Concrete(names: List<String>)` reproduces `okhttp3.Handshake`/`okhttp3.MediaType`'s mechanism: an
 * APPLIED type used as a PRIMARY-CONSTRUCTOR value parameter, written through
 * `Scala3TreePickler.selfAwareCtorParamTpt`'s applied branch. Same SEMANTIC-reader/tag-162 crash as
 * [Marker], reached from a different pickler call site. Reproduces `Handshake.localCertificates: List
 * <Certificate>` / `MediaType.parameterNamesAndValues: Array<String>`'s shape with no real okhttp jar.
 */
class Concrete(val names: List<String>) {
    fun count(): Int = names.size
}
