package dev.kettle.emitter

import dotty.tools.tasty.TastyFormat

/**
 * The Scala 3 case-class TASTY shape Kettle's DATA-01 pickler (04-04) must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo — never from recollection
 * or from `-Yprint-tasty` (broken for multi-field case classes on 3.8.4, see 04-RESEARCH.md Pitfall 2).
 * Mirrors `Scala3ShapeGroundTruthTest`'s structure (03-01): if one of these fails after a Scala 3 bump,
 * the pickler — not the test — is what has to change.
 */
class CaseClassGroundTruthTest {
    companion object {
        /**
         * Measured flag tag list on the `x` case-accessor field of `case class Point(x: Int, y: Int)`.
         * Real scalac (3.8.4) does NOT pickle the case-accessor field as a `VALDEF` in the template body
         * as originally assumed — it is a `PARAM` node written directly as a `TEMPLATE` child (sibling of
         * the primary constructor `DEFDEF`, not nested inside it), carrying exactly one extra flag beyond
         * its type. There is no `PARAMaccessor` accessor on `TastyFormat` (confirmed absent,
         * javap-verified) — `CASEaccessor` is the whole set, hardcoded so a future compiler change breaks
         * this test rather than silently drifting.
         */
        val CASE_ACCESSOR_FLAG_TAGS: List<Int> = listOf(
            TastyFormat.CASEaccessor(),
        )

        /**
         * Exact package+simple name the decoder reports for the `Serializable` parent. 04-RESEARCH.md
         * renders this as `scala._root_.Serializable`; recorded here as what the decode actually shows.
         * The node carrying it is a `SELECTtpt` (`scala.Serializable` selected via `_root_`/`scala`), not
         * an `IDENTtpt` as originally assumed — `Product`/`Serializable` are referenced by full path, not
         * as a bare imported name.
         */
        const val SERIALIZABLE_PARENT_DOTTED_NAME: String = "Serializable"
    }
}
