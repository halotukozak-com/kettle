package kettle.extctx

/** A plain type to hang an extension function and an extension operator off of. */
data class Point(val x: Int, val y: Int)

/** The plain (non-operator) extension-function fixture, proven here against a metadata-sourced (not
 *  IR-sourced) KFunctionDecl. */
fun Point.doubled(): Point = Point(
    x * 2,
    y * 2,
)

/** The extension-OPERATOR fixture: `p1.plus(p2)` (dot-syntax) is expected to work already; `p1 + p2`
 *  (symbolic operator syntax) was expected to FAIL until the mapper/emitter work closing
 *  `mapFunction`'s early-return gap landed. Both outcomes are measured and recorded, not assumed. */
operator fun Point.plus(other: Point): Point = Point(x + other.x, y + other.y)
