package halotukozak.kettle.emitter.pickle

import dotty.tools.tasty.TastyBuffer
import halotukozak.kettle.model.scala3.ScalaRuntimeMemberNames
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/**
 * Writes the TASTY name table: a flat, sequentially-indexed list of UTF8 / QUALIFIED / SIGNED entries.
 *
 * Entry layout (confirmed by decoding real scalac 3.3.8 output during planning):
 *   entry = tag(1 byte) | nat(payloadLength) | payload
 * Indices are assigned in write order starting at 0.
 */
internal class NameTableWriter {
    private val entries = mutableListOf<ByteArray>()
    private val interned = mutableMapOf<Key, Int>()

    init {
        // Real dotc output always has the "ASTs" section name at index 0; match it.
        utf8(ASTS_SECTION_NAME)
    }

    /** Number of entries written so far. */
    internal val size: Int get() = entries.size

    /** Interns a plain UTF-8 name, returning its name-table index. */
    @IgnorableReturnValue
    internal fun utf8(text: String): Int = intern(Key.Utf8(text), UTF8) {
        it.writeBytes(
            text.toByteArray(Charsets.UTF_8),
            text.toByteArray(Charsets.UTF_8).size,
        )
    }

    /**
     * Interns a dotted name. `"a.b.c"` becomes QUALIFIED(QUALIFIED(a, b), c). A name with no dot degrades to
     * [utf8].
     *
     * The segments are interned left to right, each QUALIFIED entry keyed by the refs of its qualifier and
     * selector, so a name of any depth is a loop (no call-stack depth) and no prefix string is built.
     */
    @IgnorableReturnValue
    internal fun qualified(dottedName: NonEmptyString?): Int {
        if (dottedName == null) return utf8(ScalaRuntimeMemberNames.EMPTY_PACKAGE.toString())
        val name = dottedName.toString()
        if ('.' !in name) return utf8(name)
        val segments = name.split('.')
        var ref = utf8(NES(segments.first()).toString())
        for (selector in segments.drop(1)) {
            val qualifierRef = ref
            val selectorRef = utf8(selector)
            ref = intern(Key.Qualified(qualifierRef, selectorRef), QUALIFIED) {
                it.writeNat(qualifierRef)
                it.writeNat(selectorRef)
            }
        }
        return ref
    }

    /**
     * Interns a signed method name, e.g. the `<init>` of a superclass constructor call.
     * [resultTypeDottedName] is the erased result signature; for a constructor dotc uses the
     * constructed class's own fully-qualified name (verified: `<init>` of `java.lang.Object`
     * has result signature `java.lang.Object`).
     */
    @IgnorableReturnValue
    internal fun signed(
        original: String,
        resultTypeDottedName: NonEmptyString,
        paramTypeDottedNames: List<NonEmptyString> = [],
    ): Int {
        val originalRef = utf8(original)
        val resultRef = qualified(resultTypeDottedName)
        val paramRefs = paramTypeDottedNames.map { qualified(it) }
        return intern(Key.Signed(original, resultTypeDottedName, paramTypeDottedNames), SIGNED) {
            it.writeNat(originalRef)
            it.writeNat(resultRef)
            for (ref in paramRefs) it.writeNat(ref)
        }
    }

    /**
     * Interns the module-class name for an already-interned base name (TASTY `OBJECTCLASS`, tag 23).
     *
     * `objectClass(utf8("Solo"))` is the name rendered as `Solo$` — the name of the class that backs a
     * Scala `object Solo`. Measured against real scalac output for
     * `object Solo` on both matrix legs.
     */
    internal fun objectClass(baseNameRef: Int): Int =
        intern(Key.ObjectClass(baseNameRef), OBJECTCLASS) { it.writeNat(baseNameRef) }

    /**
     * Interns a SIGNED name whose parts are already-interned name refs.
     *
     * [signed] can only express a result type that is a dotted name. A module constructor's result is an
     * `OBJECTCLASS` name (`kettle.emitted.Solo$`), which has no dotted spelling — hence this ref-taking
     * overload. Both forms produce identical bytes for identical refs.
     *
     * Deliberate asymmetry: [signed] and [signedRef] use *different* [Key] variants, so calling both for
     * the same logical name produces two entries. That is acceptable — the general pickler
     * uses [signedRef] exclusively; [signed] stays only for the frozen `ClassPickler`.
     */
    @IgnorableReturnValue
    internal fun signedRef(
        originalRef: Int,
        resultRef: Int,
        paramRefs: List<Int> = [],
        typeParamCount: Int = 0,
        paramsBeforeTypeParams: Int = 0,
    ): Int = intern(
        Key.SignedRef(originalRef, resultRef, paramRefs, typeParamCount, paramsBeforeTypeParams),
        SIGNED,
    ) {
        it.writeNat(originalRef)
        it.writeNat(resultRef)
        // Every ParamSig entry is an Int, name references included: a negative one is a type clause.
        // A type clause is its type-parameter count, written as a negative Int, at its place among the clauses.
        for (ref in paramRefs.take(paramsBeforeTypeParams)) it.writeInt(ref)
        if (typeParamCount > 0) it.writeInt(-typeParamCount)
        for (ref in paramRefs.drop(paramsBeforeTypeParams)) it.writeInt(ref)
    }

    /** Interns the `DEFAULTGETTER` name for the parameter at 0-based [parameterIndex] of [methodNameRef]. */
    internal fun defaultGetter(methodNameRef: Int, parameterIndex: Int): Int =
        intern(Key.DefaultGetter(methodNameRef, parameterIndex), DEFAULTGETTER) {
            it.writeNat(methodNameRef)
            it.writeNat(parameterIndex)
        }

    /** The encoded name table, ready to be length-framed by [TastyFileWriter]. */
    internal fun toByteArray(): ByteArray = concat(entries)

    private fun intern(
        key: Key,
        tag: Int,
        writePayload: (TastyBuffer) -> Unit,
    ): Int {
        interned[key]?.let { return it }
        val payloadBuffer = TastyBuffer(64)
        writePayload(payloadBuffer)
        val payload = payloadBuffer.bytes().copyOf(payloadBuffer.length())
        val entryBuffer = TastyBuffer(payload.size + 8)
        entryBuffer.writeByte(tag)
        entryBuffer.writeNat(payload.size)
        entryBuffer.writeBytes(payload, payload.size)
        val index = entries.size
        entries += entryBuffer.bytes().copyOf(entryBuffer.length())
        interned[key] = index
        return index
    }

    private sealed interface Key {
        data class Utf8(val text: String) : Key

        data class Qualified(val qualifier: Int, val selector: Int) : Key

        data class Signed(
            val original: String,
            val result: NonEmptyString,
            val params: List<NonEmptyString>,
        ) : Key

        data class DefaultGetter(val methodNameRef: Int, val parameterIndex: Int) : Key

        data class ObjectClass(val baseNameRef: Int) : Key

        data class SignedRef(
            val original: Int,
            val result: Int,
            val params: List<Int>,
            val typeParamCount: Int,
            val paramsBeforeTypeParams: Int,
        ) : Key
    }

    companion {
        internal const val ASTS_SECTION_NAME: String = "ASTs"
        internal const val ATTRIBUTES_SECTION_NAME: String = "Attributes"

        /**
         * The name of the zero-length trailing section every Kettle `.tasty`
         * file carries after "ASTs" (see [halotukozak.kettle.emitter.pickle.TastyFileWriter.assemble]).
         *
         * Deliberately NOT one of dotc's own four standard section names — "ASTs", "Positions",
         * "Comments", "Attributes" (`dotty/tools/tasty/TastyFormat.scala:394-397`). dotc's
         * `TastyUnpickler.loadSections` records EVERY section by name but only ever looks one up when a
         * `SectionUnpickler` asks for it, so an unrecognised name is stored and skipped, never parsed.
         * Naming this "Positions" would instead hand dotc's real `PositionsSectionUnpickler` a
         * zero-length reader and move the crash rather than remove it.
         *
         * Deliberately NOT interned in [NameTableWriter]'s own `init` either: that would place it at
         * index 1 and shift every subsequent name index by one, churning `ClassPickler`'s golden name
         * table for no benefit. [TastyFileWriter] interns it at assemble time, so it lands at the LAST
         * index and no pre-existing ref moves.
         */
        internal const val PADDING_SECTION_NAME: String = "KettlePadding"

        // TastyFormat.NameTags is a Scala object with no Java static forwarder; these values
        // were confirmed by decoding a real scalac 3.3.8 .tasty during planning.
        internal const val UTF8: Int = 1
        internal const val QUALIFIED: Int = 2
        internal const val SIGNED: Int = 63
        internal const val DEFAULTGETTER: Int = 11

        /** TASTY NameTags.OBJECTCLASS — the module-class name derived from a base name. */
        internal const val OBJECTCLASS: Int = 23
    }
}

internal fun concat(parts: List<ByteArray>): ByteArray {
    val out = ByteArray(parts.sumOf { it.size })
    var offset = 0
    for (part in parts) {
        part.copyInto(out, offset)
        offset += part.size
    }
    return out
}
