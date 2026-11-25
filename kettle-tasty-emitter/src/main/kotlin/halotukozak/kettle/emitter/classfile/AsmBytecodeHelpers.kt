package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.Descriptor
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(type: Type) {
    visitInsn(type.getOpcode(Opcode.IRETURN))
}

/** `L...;` or `[...` -- a reference descriptor, read through `Field.get`/`Method.invoke` without boxing. */
internal val CharSequence.isReferenceDescriptor: Boolean
    get() = startsWith("L") || startsWith("[")

/** `[L...;` -- an array-of-objects descriptor. */
internal val CharSequence.isObjectArrayDescriptor: Boolean
    get() = startsWith("[L") && endsWith(";")

/** `[B`, `[I`, ... -- a one-dimensional array-of-primitives descriptor. */
internal val CharSequence.isPrimitiveArrayDescriptor: Boolean
    get() = length == 2 && startsWith("[") && this[1] in "ZBCSIJFD"

/** `[[I`, `[[Ljava/lang/String;`, ... -- an array whose elements are themselves arrays. */
internal val CharSequence.isNestedArrayDescriptor: Boolean
    get() = startsWith("[[")

/** Wraps a return-type descriptor as a no-argument method descriptor, e.g. `I` -> `()I`. */
internal fun Descriptor.asNoArgMethodDescriptor(): Descriptor = Descriptor("()$this")

/** Composes a JVM method descriptor from already-computed parameter descriptors and a return descriptor. */
internal fun List<Descriptor>.asMethodDescriptor(returnDescriptor: CharSequence): Descriptor =
    Descriptor(joinToString("", "(", ")") + returnDescriptor)
