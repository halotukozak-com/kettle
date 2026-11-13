package halotukozak.kettle.emitter.classfile

import halotukozak.kettle.emitter.asm.MethodVisitor
import halotukozak.kettle.emitter.asm.Opcode
import halotukozak.kettle.emitter.asm.Type
import halotukozak.kettle.util.NES
import halotukozak.kettle.util.NonEmptyString

/** `Type.getType(returnDescriptor).getOpcode(Opcodes.IRETURN)` — `RETURN` for `V`, `ARETURN` for references. */
internal fun MethodVisitor.emitReturn(type: Type) {
    visitInsn(type.getOpcode(Opcode.IRETURN))
}

/** `L...;` or `[...` -- a reference descriptor, read through `Field.get`/`Method.invoke` without boxing. */
internal val NonEmptyString.isReferenceDescriptor: Boolean
    get() = startsWith("L") || startsWith("[")

/** `[L...;` -- an array-of-objects descriptor. */
internal val NonEmptyString.isObjectArrayDescriptor: Boolean
    get() = startsWith("[L") && endsWith(";")

/** `[B`, `[I`, ... -- a one-dimensional array-of-primitives descriptor. */
internal val NonEmptyString.isPrimitiveArrayDescriptor: Boolean
    get() = length == 2 && startsWith("[") && this[1] in "ZBCSIJFD"

/** Wraps a return-type descriptor as a no-argument method descriptor, e.g. `I` -> `()I`. */
internal fun NonEmptyString.asNoArgMethodDescriptor(): NonEmptyString = NES("()$this")

/** Composes a JVM method descriptor from already-computed parameter descriptors and a return descriptor. */
internal fun List<NonEmptyString>.asMethodDescriptor(returnDescriptor: CharSequence): NonEmptyString =
    NES(joinToString("", "(", ")") + returnDescriptor)
