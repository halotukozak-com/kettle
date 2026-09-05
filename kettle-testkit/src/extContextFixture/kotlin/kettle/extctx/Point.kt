package kettle.extctx

/** CPARITY-04: a plain type to hang an extension function and an extension operator off of. */
data class Point(val x: Int, val y: Int)

/** The plain (non-operator) extension-function fixture — Pattern 2 (22-RESEARCH.md): already-shipped
 *  Phase 6 mapping, proven here for the FIRST time against a metadata-sourced (not IR-sourced) KFunctionDecl. */
fun Point.doubled(): Point = Point(x * 2, y * 2)

/** The extension-OPERATOR fixture — Pattern 3 / Finding 3 (22-RESEARCH.md): `p1.plus(p2)` (dot-syntax) is
 *  expected to work in THIS plan already (Pattern 2); `p1 + p2` (symbolic operator syntax) is expected to
 *  FAIL until 22-02 lands the new mapper/emitter work (mapFunction's line-1314 early-return gap). Both
 *  outcomes are measured and recorded by this plan's Task 2, not assumed. */
operator fun Point.plus(other: Point): Point = Point(x + other.x, y + other.y)
