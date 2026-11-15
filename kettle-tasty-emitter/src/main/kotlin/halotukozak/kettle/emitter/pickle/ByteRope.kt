package halotukozak.kettle.emitter.pickle

/**
 * An immutable byte sequence assembled from other sequences without copying them; [toByteArray] copies
 * every byte exactly once. Nesting a sequence inside another one therefore costs O(parts), not O(bytes),
 * which keeps deeply nested trees from re-copying their whole subtree at every level.
 */
internal class ByteRope private constructor(
    val size: Int,
    private val bytes: ByteArray,
    private val parts: List<ByteRope>,
) {
    constructor(bytes: ByteArray) : this(bytes.size, bytes, [])

    constructor(parts: List<ByteRope>) : this(parts.sumOf { it.size }, ByteArray(0), parts)

    fun toByteArray(): ByteArray {
        val out = ByteArray(size)
        var offset = 0
        val pending = ArrayDeque<ByteRope>()
        pending.addLast(this)
        while (pending.isNotEmpty()) {
            val rope = pending.removeLast()
            rope.bytes.copyInto(out, offset)
            offset += rope.bytes.size
            for (part in rope.parts.asReversed()) {
                pending.addLast(part)
            }
        }
        return out
    }
}
