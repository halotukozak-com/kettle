package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyBuffer

/**
 * A pending address write: at [placeholderOffset] (relative to whatever [Picked] this patch is
 * currently travelling with), write the absolute address recorded under [targetLabel] once the WHOLE
 * DEFDEF's content is assembled and every label has reached its final offset.
 */
internal data class Patch(val placeholderOffset: Int, val targetLabel: String)

/**
 * A byte sequence plus any [patches] still pending resolution and any [labels] a patch elsewhere may
 * target — both expressed as offsets LOCAL to [bytes]' own start, shifted automatically as pieces are
 * combined ([concatPicked]) or wrapped ([lengthFramedPicked]).
 */
internal data class Picked(
    val content: ByteRope,
    val patches: List<Patch> = [],
    val labels: Map<String, Int> = emptyMap(),
) {
    constructor(
        bytes: ByteArray,
        patches: List<Patch> = [],
        labels: Map<String, Int> = emptyMap(),
    ) : this(ByteRope(bytes), patches, labels)
}

/** An ordinary byte sequence with no pending patches or labels — the common case. */
internal fun plain(bytes: ByteArray): Picked = Picked(bytes)

/** Concatenates [parts] in order, shifting every patch placeholder and every label by its own piece's start offset. */
internal fun concatPicked(parts: List<Picked>): Picked {
    var offset = 0
    val patches = mutableListOf<Patch>()
    val labels = mutableMapOf<String, Int>()
    for ((content, patches1, labels1) in parts) {
        for ((placeholderOffset, targetLabel) in patches1) {
            patches += Patch(placeholderOffset + offset, targetLabel)
        }
        for ((label, at) in labels1) {
            labels[label] = at + offset
        }
        offset += content.size
    }
    return Picked(ByteRope(parts.map { it.content }), patches, labels)
}

/** [lengthFramed], but shifting [content]'s patches/labels by the prepended tag+length prefix width. */
internal fun lengthFramedPicked(tag: Int, content: Picked): Picked {
    val prefix = buffer {
        writeByte(tag)
        writeNat(content.content.size)
    }
    return concatPicked([plain(prefix), content])
}

/** `TastyBuffer.AddrWidth`-sized zero placeholder — the space [resolvePatches] later fills in. */
internal fun addrPlaceholder(): ByteArray = ByteArray(TastyBuffer.AddrWidth())

/**
 * Physically writes every patch's target address into [picked]'s own bytes, using `TastyBuffer.putNat`
 * — real dotc's OWN fixed-width address-patching primitive (the same one `TastyBuffer.fillAddr` calls),
 * guaranteeing a byte-identical address encoding to what a real Scala 3 compiler itself would write.
 * A [Picked] with no patches (the overwhelmingly common case — no method declares its own type
 * parameters) returns its bytes untouched, with no `TastyBuffer` allocation at all.
 */
internal fun resolvePatches(picked: Picked): ByteArray {
    val bytes = picked.content.toByteArray()
    if (picked.patches.isEmpty()) return bytes
    val buf = TastyBuffer(bytes.size)
    buf.writeBytes(bytes, bytes.size)
    for ((placeholderOffset, targetLabel) in picked.patches) {
        val target =
            // the value is set by the preceding pass; a missing one is a bug that must fail loudly
            @Suppress("ForbiddenMethodCall")
            requireNotNull(picked.labels[targetLabel]) {
                "no label '$targetLabel' for a method-type-parameter self-reference patch"
            }
        buf.putNat(placeholderOffset, target, TastyBuffer.AddrWidth())
    }
    return buf.bytes().copyOf(bytes.size)
}

/** Hands out the per-declaration scope numbers that keep patch labels unique within one pickled unit. */
internal class PatchScopes {
    private var counter = 0

    fun next(): Int = counter++
}
