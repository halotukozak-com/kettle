package halotukozak.kettle.emitter.support

import dotty.tools.tasty.TastyFormat
import dotty.tools.tasty.TastyReader

/**
 * Resolves a TASTY address, as stored in a TYPEREFsymbol/TYPEREFdirect node's nameRef, to the
 * definition node it points at.
 */
object AstAddress {
    /** "<TAGNAME> <name>" of the length-framed, name-first definition node starting at [addr] in [asts]. */
    fun definitionAt(
        asts: ByteArray,
        names: List<String>,
        addr: Int
    ): String {
        val r = TastyReader(asts, addr, asts.size, 0)
        val tag = r.readByte()
        r.readNat() // length
        val nameRef = r.readNat()
        return TastyFormat.astTagToString(tag) + " " + (names.getOrNull(nameRef) ?: "#$nameRef")
    }
}
