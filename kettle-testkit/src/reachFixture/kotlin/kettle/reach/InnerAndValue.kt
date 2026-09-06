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
