package dev.kettle.emitter.classfile

import dev.kettle.emitter.asm.MethodVisitor
import dev.kettle.emitter.asm.Opcode
import dev.kettle.emitter.asm.Type
import dev.kettle.util.NonEmptyString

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
