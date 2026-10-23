package dev.kettle.emitter

import dotty.tools.tasty.TastyFormat

/**
 * The Scala 3 enum TASTY shape Kettle's DATA-02 pickler (04-06) must reproduce.
 *
 * Measured directly from a real, pinned `scala3-compiler_3` in this repo — never from recollection
 * or from `-Yprint-tasty` (broken for multi-field/enum-bearing sources on 3.8.4, see 04-RESEARCH.md
 * Pitfall 2). Mirrors `Scala3ShapeGroundTruthTest`'s structure (03-01) and `CaseClassGroundTruthTest`'s
 * (04-01 Task 1): if one of these fails after a Scala 3 bump, the pickler — not the test — is what has
 * to change.
 *
 * ### Measured `@Child` annotation node sequence (one per enum case, on the sealed root TYPEDEF)
 *
 * The first `@Child` annotation on `Color` (the other two cases reuse this exact node via a `SHAREDtype`
 * back-reference rather than re-emitting it — see Test 3):
 * ```
 * ANNOTATION(173) len=25
 *   TYPEREF(117) name="Child"
 *     <back-reference to scala.annotation.internal>
 *   APPLY(136) len=19
 *     TYPEAPPLY(137) len=17
 *       SELECTin(176) len=6 name="<init>[Signed(<ref127>):scala.annotation.internal.Child]"
 *         NEW(95)
 *           <back-reference to the Child tycon type>
 *         <back-reference>
 *       TERMREFsymbol(114)
 *         THIS(90)
 *           TYPEREFsymbol(116)
 *             <back-reference to the Red case symbol>
 * ```
 * i.e. `@Child[Red.type]` roughly, applied once per case, with the later two cases' annotations sharing
 * the tycon/constructor subtrees by address rather than re-picking them.
 *
 * ### Measured `Mirror.Sum` parent node sequence (on the companion module class TEMPLATE)
 *
 * ```
 * TYPEREF(117) name="Sum"
 *   THIS(90)
 *     TYPEREF(117) name="Mirror$"
 *       TERMREFpkg(64) name="scala.deriving"
 * ```
 * i.e. `scala.deriving.Mirror.Sum`, written as a nested `TYPEREF` whose prefix is `THIS(Mirror$)` rather
 * than a flat qualified reference — the same shape 04-04 must reproduce for `Mirror.Product`.
 */
class EnumGroundTruthTest {
    companion object {
        /**
         * Measured flag tags on the `Color` sealed-root TYPEDEF, in declaration order. Every Kotlin enum
         * class's Scala 3 root class must carry this exact set for 04-06 to pickle against.
         */
        val ENUM_ROOT_FLAG_TAGS: List<Int> = listOf(
            TastyFormat.ENUM(),
            TastyFormat.SEALED(),
            TastyFormat.ABSTRACT(),
        )

        /**
         * Measured flag tags on the `Red` companion-module VALDEF, in declaration order. Every simple
         * Kotlin enum entry's Scala 3 companion `val` must carry this exact set for 04-06 to pickle
         * against.
         */
        val ENUM_CASE_VALDEF_FLAG_TAGS: List<Int> = listOf(
            TastyFormat.CASE(),
            TastyFormat.STATIC(),
            TastyFormat.ENUM(),
        )

        /**
         * The measured tag for the enum companion's `values` result type. Real scalac uses `APPLIEDtpt`
         * (a term-tycon application, `tycon_Term arg_Term*`) for `values`'s own return type annotation,
         * NOT `APPLIEDtype` — that tag is reserved for the *private* `$values` field's type instead. Both
         * exist in the same companion; only `values`'s own tag is recorded here since that is the public
         * signature 04-06 must reproduce.
         */
        const val ENUM_VALUES_APPLIED_TAG: Int = 162 // TastyFormat.APPLIEDtpt()
    }
}
