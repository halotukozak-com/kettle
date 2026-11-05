@file:Suppress("unused", "NOTHING_TO_INLINE")

package dev.kettle.emitter.asm

import org.objectweb.asm.Opcodes as ASMOpcodes

/** Common shape shared by every ASM integer-constant domain below -- each domain gets its own
 *  [value class][JvmInline] so a value from one domain (an access flag, a JVM opcode, an API version, ...)
 *  can never be passed where another domain is expected. */
sealed interface AsmCode<T : AsmCode<T>> : Comparable<T> {
    val underlying: Int

    override fun compareTo(other: T): Int = this.underlying compareTo other.underlying
}

inline infix fun <T : AsmCode<T>> T.disjoint(other: T) = this.underlying and other.underlying == 0

inline infix fun <T : AsmCode<T>> T.intersects(other: T) = !(this disjoint other)

// ASM API versions.
@JvmInline
value class APIVersion(override val underlying: Int) : AsmCode<APIVersion> {
    override fun toString(): String = underlying.toString()

    companion object {
        val ASM4 = APIVersion(ASMOpcodes.ASM4)
        val ASM5 = APIVersion(ASMOpcodes.ASM5)
        val ASM6 = APIVersion(ASMOpcodes.ASM6)
        val ASM7 = APIVersion(ASMOpcodes.ASM7)
        val ASM8 = APIVersion(ASMOpcodes.ASM8)
        val ASM9 = APIVersion(ASMOpcodes.ASM9)
        val ASM10_EXPERIMENTAL = APIVersion(ASMOpcodes.ASM10_EXPERIMENTAL)
        val SOURCE_DEPRECATED = APIVersion(ASMOpcodes.SOURCE_DEPRECATED)
        val SOURCE_MASK = APIVersion(ASMOpcodes.SOURCE_MASK)
    }
}

// Java ClassFile versions (the minor version is stored in the 16 most significant bits, and the
// major version in the 16 least significant bits).
@JvmInline
value class ClassFileVersion(override val underlying: Int) : AsmCode<ClassFileVersion> {
    override fun toString(): String = underlying.toString()

    companion object {
        val V1_1 = ClassFileVersion(ASMOpcodes.V1_1)
        val V1_2 = ClassFileVersion(ASMOpcodes.V1_2)
        val V1_3 = ClassFileVersion(ASMOpcodes.V1_3)
        val V1_4 = ClassFileVersion(ASMOpcodes.V1_4)
        val V1_5 = ClassFileVersion(ASMOpcodes.V1_5)
        val V1_6 = ClassFileVersion(ASMOpcodes.V1_6)
        val V1_7 = ClassFileVersion(ASMOpcodes.V1_7)
        val V1_8 = ClassFileVersion(ASMOpcodes.V1_8)
        val V9 = ClassFileVersion(ASMOpcodes.V9)
        val V10 = ClassFileVersion(ASMOpcodes.V10)
        val V11 = ClassFileVersion(ASMOpcodes.V11)
        val V12 = ClassFileVersion(ASMOpcodes.V12)
        val V13 = ClassFileVersion(ASMOpcodes.V13)
        val V14 = ClassFileVersion(ASMOpcodes.V14)
        val V15 = ClassFileVersion(ASMOpcodes.V15)
        val V16 = ClassFileVersion(ASMOpcodes.V16)
        val V17 = ClassFileVersion(ASMOpcodes.V17)
        val V18 = ClassFileVersion(ASMOpcodes.V18)
        val V19 = ClassFileVersion(ASMOpcodes.V19)
        val V20 = ClassFileVersion(ASMOpcodes.V20)
        val V21 = ClassFileVersion(ASMOpcodes.V21)
        val V22 = ClassFileVersion(ASMOpcodes.V22)
        val V23 = ClassFileVersion(ASMOpcodes.V23)
        val V24 = ClassFileVersion(ASMOpcodes.V24)
        val V25 = ClassFileVersion(ASMOpcodes.V25)
        val V26 = ClassFileVersion(ASMOpcodes.V26)
        val V27 = ClassFileVersion(ASMOpcodes.V27)
        val V_PREVIEW = ClassFileVersion(ASMOpcodes.V_PREVIEW)
    }
}

// Access flag values, defined in
// - https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.1-200-E.1
// - https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.5-200-A.1
// - https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.6-200-A.1
@JvmInline
value class AccessFlag(override val underlying: Int) : AsmCode<AccessFlag> {
    override fun toString(): String = underlying.toString()

    val isPublic: Boolean get() = this intersects PUBLIC
    val isPrivate: Boolean get() = this intersects PRIVATE
    val isProtected: Boolean get() = this intersects PROTECTED
    val isStatic: Boolean get() = this intersects STATIC
    val isFinal: Boolean get() = this intersects FINAL
    val isAbstract: Boolean get() = this intersects ABSTRACT
    val isInterface: Boolean get() = this intersects INTERFACE
    val isSynthetic: Boolean get() = this intersects SYNTHETIC
    val isBridge: Boolean get() = this intersects BRIDGE
    val isAccessible: Boolean get() = this intersects (PUBLIC or PROTECTED)
    val isBridgeOrSynthetic: Boolean get() = this intersects (BRIDGE or SYNTHETIC)

    inline infix fun and(other: AccessFlag) = AccessFlag(this.underlying and other.underlying)

    inline infix fun or(other: AccessFlag) = AccessFlag(this.underlying or other.underlying)

    inline fun inv() = AccessFlag(this.underlying.inv())

    companion object {
        val PUBLIC = AccessFlag(ASMOpcodes.ACC_PUBLIC) // class, field, method
        val PRIVATE = AccessFlag(ASMOpcodes.ACC_PRIVATE) // class, field, method
        val PROTECTED = AccessFlag(ASMOpcodes.ACC_PROTECTED) // class, field, method
        val STATIC = AccessFlag(ASMOpcodes.ACC_STATIC) // field, method
        val FINAL = AccessFlag(ASMOpcodes.ACC_FINAL) // class, field, method, parameter
        val SUPER = AccessFlag(ASMOpcodes.ACC_SUPER) // class
        val SYNCHRONIZED = AccessFlag(ASMOpcodes.ACC_SYNCHRONIZED) // method
        val OPEN = AccessFlag(ASMOpcodes.ACC_OPEN) // module
        val TRANSITIVE = AccessFlag(ASMOpcodes.ACC_TRANSITIVE) // module requires
        val VOLATILE = AccessFlag(ASMOpcodes.ACC_VOLATILE) // field
        val BRIDGE = AccessFlag(ASMOpcodes.ACC_BRIDGE) // method
        val STATIC_PHASE = AccessFlag(ASMOpcodes.ACC_STATIC_PHASE) // module requires
        val VARARGS = AccessFlag(ASMOpcodes.ACC_VARARGS) // method
        val TRANSIENT = AccessFlag(ASMOpcodes.ACC_TRANSIENT) // field
        val NATIVE = AccessFlag(ASMOpcodes.ACC_NATIVE) // method
        val INTERFACE = AccessFlag(ASMOpcodes.ACC_INTERFACE) // class
        val ABSTRACT = AccessFlag(ASMOpcodes.ACC_ABSTRACT) // class, method
        val STRICT = AccessFlag(ASMOpcodes.ACC_STRICT) // method
        val SYNTHETIC = AccessFlag(ASMOpcodes.ACC_SYNTHETIC) // class, field, method, parameter, module *
        val ANNOTATION = AccessFlag(ASMOpcodes.ACC_ANNOTATION) // class
        val ENUM = AccessFlag(ASMOpcodes.ACC_ENUM) // class(?) field inner
        val MANDATED = AccessFlag(ASMOpcodes.ACC_MANDATED) // field, method, parameter, module, module *
        val MODULE = AccessFlag(ASMOpcodes.ACC_MODULE) // class

        // ASM specific access flags.
        // WARNING: the 16 least significant bits must NOT be used, to avoid conflicts with standard
        // access flags, and also to make sure that these flags are automatically filtered out when
        // written in class files (because access flags are stored using 16 bits only).
        val RECORD = AccessFlag(ASMOpcodes.ACC_RECORD) // class
        val DEPRECATED = AccessFlag(ASMOpcodes.ACC_DEPRECATED) // class, field, method
    }
}

// Possible values for the type operand of the NEWARRAY instruction.
// See https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-6.html#jvms-6.5.newarray.
@JvmInline
value class NewArrayType(override val underlying: Int) : AsmCode<NewArrayType> {
    override fun toString(): String = underlying.toString()

    companion object {
        val BOOLEAN = NewArrayType(ASMOpcodes.T_BOOLEAN)
        val CHAR = NewArrayType(ASMOpcodes.T_CHAR)
        val FLOAT = NewArrayType(ASMOpcodes.T_FLOAT)
        val DOUBLE = NewArrayType(ASMOpcodes.T_DOUBLE)
        val BYTE = NewArrayType(ASMOpcodes.T_BYTE)
        val SHORT = NewArrayType(ASMOpcodes.T_SHORT)
        val INT = NewArrayType(ASMOpcodes.T_INT)
        val LONG = NewArrayType(ASMOpcodes.T_LONG)
    }
}

// Possible values for the reference_kind field of CONSTANT_MethodHandle_info structures.
// See https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.4.8.
@JvmInline
value class MethodHandleKind(override val underlying: Int) : AsmCode<MethodHandleKind> {
    override fun toString(): String = underlying.toString()

    companion object {
        val GETFIELD = MethodHandleKind(ASMOpcodes.H_GETFIELD)
        val GETSTATIC = MethodHandleKind(ASMOpcodes.H_GETSTATIC)
        val PUTFIELD = MethodHandleKind(ASMOpcodes.H_PUTFIELD)
        val PUTSTATIC = MethodHandleKind(ASMOpcodes.H_PUTSTATIC)
        val INVOKEVIRTUAL = MethodHandleKind(ASMOpcodes.H_INVOKEVIRTUAL)
        val INVOKESTATIC = MethodHandleKind(ASMOpcodes.H_INVOKESTATIC)
        val INVOKESPECIAL = MethodHandleKind(ASMOpcodes.H_INVOKESPECIAL)
        val NEWINVOKESPECIAL = MethodHandleKind(ASMOpcodes.H_NEWINVOKESPECIAL)
        val INVOKEINTERFACE = MethodHandleKind(ASMOpcodes.H_INVOKEINTERFACE)
    }
}

// Stack map frame kinds, used in [MethodVisitor.visitFrame].
@JvmInline
value class FrameType(override val underlying: Int) : AsmCode<FrameType> {
    override fun toString(): String = underlying.toString()

    companion object {
        /** An expanded frame. See [ClassReader.EXPAND_FRAMES]. */
        val F_NEW = FrameType(ASMOpcodes.F_NEW)

        /** A compressed frame with complete frame data. */
        val F_FULL = FrameType(ASMOpcodes.F_FULL)

        /**
         * A compressed frame where locals are the same as the locals in the previous frame, except that
         * additional 1-3 locals are defined, and with an empty stack.
         */
        val F_APPEND = FrameType(ASMOpcodes.F_APPEND)

        /**
         * A compressed frame where locals are the same as the locals in the previous frame, except that
         * the last 1-3 locals are absent and with an empty stack.
         */
        val F_CHOP = FrameType(ASMOpcodes.F_CHOP)

        /**
         * A compressed frame with exactly the same locals as the previous frame and with an empty stack.
         */
        val F_SAME = FrameType(ASMOpcodes.F_SAME)

        /**
         * A compressed frame with exactly the same locals as the previous frame and with a single value
         * on the stack.
         */
        val F_SAME1 = FrameType(ASMOpcodes.F_SAME1)
    }
}

// Standard stack map frame element types, used in [MethodVisitor.visitFrame]'s local/stack arrays
// (alongside a plain internal-name String for an OBJECT entry, or a Label for an UNINITIALIZED one).
@JvmInline
value class VerificationType(override val underlying: Int) : AsmCode<VerificationType> {
    override fun toString(): String = underlying.toString()

    companion object {
        val TOP = VerificationType(ASMOpcodes.TOP)
        val INTEGER = VerificationType(ASMOpcodes.INTEGER)
        val FLOAT = VerificationType(ASMOpcodes.FLOAT)
        val DOUBLE = VerificationType(ASMOpcodes.DOUBLE)
        val LONG = VerificationType(ASMOpcodes.LONG)
        val NULL = VerificationType(ASMOpcodes.NULL)
        val UNINITIALIZED_THIS = VerificationType(ASMOpcodes.UNINITIALIZED_THIS)
    }
}

// The JVM opcode values (with the MethodVisitor method name used to visit them in comment, and
// where '-' means 'same method name as on the previous line').
// See https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-6.html.
@JvmInline
value class Opcode(override val underlying: Int) : AsmCode<Opcode> {
    override fun toString(): String = underlying.toString()

    companion object {
        val NOP = Opcode(ASMOpcodes.NOP) // visitInsn
        val ACONST_NULL = Opcode(ASMOpcodes.ACONST_NULL) // -
        val ICONST_M1 = Opcode(ASMOpcodes.ICONST_M1) // -
        val ICONST_0 = Opcode(ASMOpcodes.ICONST_0) // -
        val ICONST_1 = Opcode(ASMOpcodes.ICONST_1) // -
        val ICONST_2 = Opcode(ASMOpcodes.ICONST_2) // -
        val ICONST_3 = Opcode(ASMOpcodes.ICONST_3) // -
        val ICONST_4 = Opcode(ASMOpcodes.ICONST_4) // -
        val ICONST_5 = Opcode(ASMOpcodes.ICONST_5) // -
        val LCONST_0 = Opcode(ASMOpcodes.LCONST_0) // -
        val LCONST_1 = Opcode(ASMOpcodes.LCONST_1) // -
        val FCONST_0 = Opcode(ASMOpcodes.FCONST_0) // -
        val FCONST_1 = Opcode(ASMOpcodes.FCONST_1) // -
        val FCONST_2 = Opcode(ASMOpcodes.FCONST_2) // -
        val DCONST_0 = Opcode(ASMOpcodes.DCONST_0) // -
        val DCONST_1 = Opcode(ASMOpcodes.DCONST_1) // -
        val BIPUSH = Opcode(ASMOpcodes.BIPUSH) // visitIntInsn
        val SIPUSH = Opcode(ASMOpcodes.SIPUSH) // -
        val LDC = Opcode(ASMOpcodes.LDC) // visitLdcInsn
        val ILOAD = Opcode(ASMOpcodes.ILOAD) // visitVarInsn
        val LLOAD = Opcode(ASMOpcodes.LLOAD) // -
        val FLOAD = Opcode(ASMOpcodes.FLOAD) // -
        val DLOAD = Opcode(ASMOpcodes.DLOAD) // -
        val ALOAD = Opcode(ASMOpcodes.ALOAD) // -
        val IALOAD = Opcode(ASMOpcodes.IALOAD) // visitInsn
        val LALOAD = Opcode(ASMOpcodes.LALOAD) // -
        val FALOAD = Opcode(ASMOpcodes.FALOAD) // -
        val DALOAD = Opcode(ASMOpcodes.DALOAD) // -
        val AALOAD = Opcode(ASMOpcodes.AALOAD) // -
        val BALOAD = Opcode(ASMOpcodes.BALOAD) // -
        val CALOAD = Opcode(ASMOpcodes.CALOAD) // -
        val SALOAD = Opcode(ASMOpcodes.SALOAD) // -
        val ISTORE = Opcode(ASMOpcodes.ISTORE) // visitVarInsn
        val LSTORE = Opcode(ASMOpcodes.LSTORE) // -
        val FSTORE = Opcode(ASMOpcodes.FSTORE) // -
        val DSTORE = Opcode(ASMOpcodes.DSTORE) // -
        val ASTORE = Opcode(ASMOpcodes.ASTORE) // -
        val IASTORE = Opcode(ASMOpcodes.IASTORE) // visitInsn
        val LASTORE = Opcode(ASMOpcodes.LASTORE) // -
        val FASTORE = Opcode(ASMOpcodes.FASTORE) // -
        val DASTORE = Opcode(ASMOpcodes.DASTORE) // -
        val AASTORE = Opcode(ASMOpcodes.AASTORE) // -
        val BASTORE = Opcode(ASMOpcodes.BASTORE) // -
        val CASTORE = Opcode(ASMOpcodes.CASTORE) // -
        val SASTORE = Opcode(ASMOpcodes.SASTORE) // -
        val POP = Opcode(ASMOpcodes.POP) // -
        val POP2 = Opcode(ASMOpcodes.POP2) // -
        val DUP = Opcode(ASMOpcodes.DUP) // -
        val DUP_X1 = Opcode(ASMOpcodes.DUP_X1) // -
        val DUP_X2 = Opcode(ASMOpcodes.DUP_X2) // -
        val DUP2 = Opcode(ASMOpcodes.DUP2) // -
        val DUP2_X1 = Opcode(ASMOpcodes.DUP2_X1) // -
        val DUP2_X2 = Opcode(ASMOpcodes.DUP2_X2) // -
        val SWAP = Opcode(ASMOpcodes.SWAP) // -
        val IADD = Opcode(ASMOpcodes.IADD) // -
        val LADD = Opcode(ASMOpcodes.LADD) // -
        val FADD = Opcode(ASMOpcodes.FADD) // -
        val DADD = Opcode(ASMOpcodes.DADD) // -
        val ISUB = Opcode(ASMOpcodes.ISUB) // -
        val LSUB = Opcode(ASMOpcodes.LSUB) // -
        val FSUB = Opcode(ASMOpcodes.FSUB) // -
        val DSUB = Opcode(ASMOpcodes.DSUB) // -
        val IMUL = Opcode(ASMOpcodes.IMUL) // -
        val LMUL = Opcode(ASMOpcodes.LMUL) // -
        val FMUL = Opcode(ASMOpcodes.FMUL) // -
        val DMUL = Opcode(ASMOpcodes.DMUL) // -
        val IDIV = Opcode(ASMOpcodes.IDIV) // -
        val LDIV = Opcode(ASMOpcodes.LDIV) // -
        val FDIV = Opcode(ASMOpcodes.FDIV) // -
        val DDIV = Opcode(ASMOpcodes.DDIV) // -
        val IREM = Opcode(ASMOpcodes.IREM) // -
        val LREM = Opcode(ASMOpcodes.LREM) // -
        val FREM = Opcode(ASMOpcodes.FREM) // -
        val DREM = Opcode(ASMOpcodes.DREM) // -
        val INEG = Opcode(ASMOpcodes.INEG) // -
        val LNEG = Opcode(ASMOpcodes.LNEG) // -
        val FNEG = Opcode(ASMOpcodes.FNEG) // -
        val DNEG = Opcode(ASMOpcodes.DNEG) // -
        val ISHL = Opcode(ASMOpcodes.ISHL) // -
        val LSHL = Opcode(ASMOpcodes.LSHL) // -
        val ISHR = Opcode(ASMOpcodes.ISHR) // -
        val LSHR = Opcode(ASMOpcodes.LSHR) // -
        val IUSHR = Opcode(ASMOpcodes.IUSHR) // -
        val LUSHR = Opcode(ASMOpcodes.LUSHR) // -
        val IAND = Opcode(ASMOpcodes.IAND) // -
        val LAND = Opcode(ASMOpcodes.LAND) // -
        val IOR = Opcode(ASMOpcodes.IOR) // -
        val LOR = Opcode(ASMOpcodes.LOR) // -
        val IXOR = Opcode(ASMOpcodes.IXOR) // -
        val LXOR = Opcode(ASMOpcodes.LXOR) // -
        val IINC = Opcode(ASMOpcodes.IINC) // visitIincInsn
        val I2L = Opcode(ASMOpcodes.I2L) // visitInsn
        val I2F = Opcode(ASMOpcodes.I2F) // -
        val I2D = Opcode(ASMOpcodes.I2D) // -
        val L2I = Opcode(ASMOpcodes.L2I) // -
        val L2F = Opcode(ASMOpcodes.L2F) // -
        val L2D = Opcode(ASMOpcodes.L2D) // -
        val F2I = Opcode(ASMOpcodes.F2I) // -
        val F2L = Opcode(ASMOpcodes.F2L) // -
        val F2D = Opcode(ASMOpcodes.F2D) // -
        val D2I = Opcode(ASMOpcodes.D2I) // -
        val D2L = Opcode(ASMOpcodes.D2L) // -
        val D2F = Opcode(ASMOpcodes.D2F) // -
        val I2B = Opcode(ASMOpcodes.I2B) // -
        val I2C = Opcode(ASMOpcodes.I2C) // -
        val I2S = Opcode(ASMOpcodes.I2S) // -
        val LCMP = Opcode(ASMOpcodes.LCMP) // -
        val FCMPL = Opcode(ASMOpcodes.FCMPL) // -
        val FCMPG = Opcode(ASMOpcodes.FCMPG) // -
        val DCMPL = Opcode(ASMOpcodes.DCMPL) // -
        val DCMPG = Opcode(ASMOpcodes.DCMPG) // -
        val IFEQ = Opcode(ASMOpcodes.IFEQ) // visitJumpInsn
        val IFNE = Opcode(ASMOpcodes.IFNE) // -
        val IFLT = Opcode(ASMOpcodes.IFLT) // -
        val IFGE = Opcode(ASMOpcodes.IFGE) // -
        val IFGT = Opcode(ASMOpcodes.IFGT) // -
        val IFLE = Opcode(ASMOpcodes.IFLE) // -
        val IF_ICMPEQ = Opcode(ASMOpcodes.IF_ICMPEQ) // -
        val IF_ICMPNE = Opcode(ASMOpcodes.IF_ICMPNE) // -
        val IF_ICMPLT = Opcode(ASMOpcodes.IF_ICMPLT) // -
        val IF_ICMPGE = Opcode(ASMOpcodes.IF_ICMPGE) // -
        val IF_ICMPGT = Opcode(ASMOpcodes.IF_ICMPGT) // -
        val IF_ICMPLE = Opcode(ASMOpcodes.IF_ICMPLE) // -
        val IF_ACMPEQ = Opcode(ASMOpcodes.IF_ACMPEQ) // -
        val IF_ACMPNE = Opcode(ASMOpcodes.IF_ACMPNE) // -
        val GOTO = Opcode(ASMOpcodes.GOTO) // -
        val JSR = Opcode(ASMOpcodes.JSR) // -
        val RET = Opcode(ASMOpcodes.RET) // visitVarInsn
        val TABLESWITCH = Opcode(ASMOpcodes.TABLESWITCH) // visitTableSwitchInsn
        val LOOKUPSWITCH = Opcode(ASMOpcodes.LOOKUPSWITCH) // visitLookupSwitchInsn
        val IRETURN = Opcode(ASMOpcodes.IRETURN) // visitInsn
        val LRETURN = Opcode(ASMOpcodes.LRETURN) // -
        val FRETURN = Opcode(ASMOpcodes.FRETURN) // -
        val DRETURN = Opcode(ASMOpcodes.DRETURN) // -
        val ARETURN = Opcode(ASMOpcodes.ARETURN) // -
        val RETURN = Opcode(ASMOpcodes.RETURN) // -
        val GETSTATIC = Opcode(ASMOpcodes.GETSTATIC) // visitFieldInsn
        val PUTSTATIC = Opcode(ASMOpcodes.PUTSTATIC) // -
        val GETFIELD = Opcode(ASMOpcodes.GETFIELD) // -
        val PUTFIELD = Opcode(ASMOpcodes.PUTFIELD) // -
        val INVOKEVIRTUAL = Opcode(ASMOpcodes.INVOKEVIRTUAL) // visitMethodInsn
        val INVOKESPECIAL = Opcode(ASMOpcodes.INVOKESPECIAL) // -
        val INVOKESTATIC = Opcode(ASMOpcodes.INVOKESTATIC) // -
        val INVOKEINTERFACE = Opcode(ASMOpcodes.INVOKEINTERFACE) // -
        val INVOKEDYNAMIC = Opcode(ASMOpcodes.INVOKEDYNAMIC) // visitInvokeDynamicInsn
        val NEW = Opcode(ASMOpcodes.NEW) // visitTypeInsn
        val NEWARRAY = Opcode(ASMOpcodes.NEWARRAY) // visitIntInsn
        val ANEWARRAY = Opcode(ASMOpcodes.ANEWARRAY) // visitTypeInsn
        val ARRAYLENGTH = Opcode(ASMOpcodes.ARRAYLENGTH) // visitInsn
        val ATHROW = Opcode(ASMOpcodes.ATHROW) // -
        val CHECKCAST = Opcode(ASMOpcodes.CHECKCAST) // visitTypeInsn
        val INSTANCEOF = Opcode(ASMOpcodes.INSTANCEOF) // -
        val MONITORENTER = Opcode(ASMOpcodes.MONITORENTER) // visitInsn
        val MONITOREXIT = Opcode(ASMOpcodes.MONITOREXIT) // -
        val MULTIANEWARRAY = Opcode(ASMOpcodes.MULTIANEWARRAY) // visitMultiANewArrayInsn
        val IFNULL = Opcode(ASMOpcodes.IFNULL) // visitJumpInsn
        val IFNONNULL = Opcode(ASMOpcodes.IFNONNULL) // -
    }
}
