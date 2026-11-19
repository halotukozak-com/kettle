package halotukozak.kettle.emitter.asm

import org.objectweb.asm.Opcodes as ASMOpcodes

/** Common shape shared by every ASM integer-constant domain below -- each domain gets its own
 *  [value class][JvmInline] so a value from one domain (an access flag, a JVM opcode, an API version, ...)
 *  can never be passed where another domain is expected. */
internal sealed interface AsmCode<T : AsmCode<T>> : Comparable<T> {
    public val underlying: Int

    override fun compareTo(other: T): Int = this.underlying compareTo other.underlying
}

internal infix fun <T : AsmCode<T>> T.disjoint(other: T) = this.underlying and other.underlying == 0

internal infix fun <T : AsmCode<T>> T.intersects(other: T) = !(this disjoint other)

// ASM API versions.
@JvmInline
internal value class APIVersion(override val underlying: Int) : AsmCode<APIVersion> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val ASM4 = APIVersion(ASMOpcodes.ASM4)
        internal val ASM5 = APIVersion(ASMOpcodes.ASM5)
        internal val ASM6 = APIVersion(ASMOpcodes.ASM6)
        internal val ASM7 = APIVersion(ASMOpcodes.ASM7)
        internal val ASM8 = APIVersion(ASMOpcodes.ASM8)
        internal val ASM9 = APIVersion(ASMOpcodes.ASM9)
        internal val SOURCE_DEPRECATED = APIVersion(ASMOpcodes.SOURCE_DEPRECATED)
        internal val SOURCE_MASK = APIVersion(ASMOpcodes.SOURCE_MASK)
    }
}

// Java ClassFile versions (the minor version is stored in the 16 most significant bits, and the
// major version in the 16 least significant bits).
@JvmInline
internal value class ClassFileVersion(override val underlying: Int) : AsmCode<ClassFileVersion> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val V1_1 = ClassFileVersion(ASMOpcodes.V1_1)
        internal val V1_2 = ClassFileVersion(ASMOpcodes.V1_2)
        internal val V1_3 = ClassFileVersion(ASMOpcodes.V1_3)
        internal val V1_4 = ClassFileVersion(ASMOpcodes.V1_4)
        internal val V1_5 = ClassFileVersion(ASMOpcodes.V1_5)
        internal val V1_6 = ClassFileVersion(ASMOpcodes.V1_6)
        internal val V1_7 = ClassFileVersion(ASMOpcodes.V1_7)
        internal val V1_8 = ClassFileVersion(ASMOpcodes.V1_8)
        internal val V9 = ClassFileVersion(ASMOpcodes.V9)
        internal val V10 = ClassFileVersion(ASMOpcodes.V10)
        internal val V11 = ClassFileVersion(ASMOpcodes.V11)
        internal val V12 = ClassFileVersion(ASMOpcodes.V12)
        internal val V13 = ClassFileVersion(ASMOpcodes.V13)
        internal val V14 = ClassFileVersion(ASMOpcodes.V14)
        internal val V15 = ClassFileVersion(ASMOpcodes.V15)
        internal val V16 = ClassFileVersion(ASMOpcodes.V16)
        internal val V17 = ClassFileVersion(ASMOpcodes.V17)
        internal val V18 = ClassFileVersion(ASMOpcodes.V18)
        internal val V19 = ClassFileVersion(ASMOpcodes.V19)
        internal val V20 = ClassFileVersion(ASMOpcodes.V20)
        internal val V21 = ClassFileVersion(ASMOpcodes.V21)
        internal val V22 = ClassFileVersion(ASMOpcodes.V22)
        internal val V23 = ClassFileVersion(ASMOpcodes.V23)
        internal val V24 = ClassFileVersion(ASMOpcodes.V24)
        internal val V25 = ClassFileVersion(ASMOpcodes.V25)
        internal val V26 = ClassFileVersion(ASMOpcodes.V26)
        internal val V27 = ClassFileVersion(ASMOpcodes.V27)
        internal val V_PREVIEW = ClassFileVersion(ASMOpcodes.V_PREVIEW)
    }
}

// Access flag values, defined in
// - https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.1-200-E.1
// - https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.5-200-A.1
// - https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.6-200-A.1
@JvmInline
internal value class AccessFlag(override val underlying: Int) : AsmCode<AccessFlag> {
    override fun toString(): String = underlying.toString()

    internal val isPublic: Boolean get() = this intersects PUBLIC
    internal val isPrivate: Boolean get() = this intersects PRIVATE
    internal val isProtected: Boolean get() = this intersects PROTECTED
    internal val isStatic: Boolean get() = this intersects STATIC
    internal val isFinal: Boolean get() = this intersects FINAL
    internal val isAbstract: Boolean get() = this intersects ABSTRACT
    internal val isInterface: Boolean get() = this intersects INTERFACE
    internal val isSynthetic: Boolean get() = this intersects SYNTHETIC
    internal val isBridge: Boolean get() = this intersects BRIDGE
    internal val isAccessible: Boolean get() = this intersects (PUBLIC or PROTECTED)
    internal val isBridgeOrSynthetic: Boolean get() = this intersects (BRIDGE or SYNTHETIC)

    internal infix fun and(other: AccessFlag) = AccessFlag(this.underlying and other.underlying)

    internal infix fun or(other: AccessFlag) = AccessFlag(this.underlying or other.underlying)

    internal fun inv() = AccessFlag(this.underlying.inv())

    internal companion object {
        internal val PUBLIC = AccessFlag(ASMOpcodes.ACC_PUBLIC) // class, field, method
        internal val PRIVATE = AccessFlag(ASMOpcodes.ACC_PRIVATE) // class, field, method
        internal val PROTECTED = AccessFlag(ASMOpcodes.ACC_PROTECTED) // class, field, method
        internal val STATIC = AccessFlag(ASMOpcodes.ACC_STATIC) // field, method
        internal val FINAL = AccessFlag(ASMOpcodes.ACC_FINAL) // class, field, method, parameter
        internal val SUPER = AccessFlag(ASMOpcodes.ACC_SUPER) // class
        internal val SYNCHRONIZED = AccessFlag(ASMOpcodes.ACC_SYNCHRONIZED) // method
        internal val OPEN = AccessFlag(ASMOpcodes.ACC_OPEN) // module
        internal val TRANSITIVE = AccessFlag(ASMOpcodes.ACC_TRANSITIVE) // module requires
        internal val VOLATILE = AccessFlag(ASMOpcodes.ACC_VOLATILE) // field
        internal val BRIDGE = AccessFlag(ASMOpcodes.ACC_BRIDGE) // method
        internal val STATIC_PHASE = AccessFlag(ASMOpcodes.ACC_STATIC_PHASE) // module requires
        internal val VARARGS = AccessFlag(ASMOpcodes.ACC_VARARGS) // method
        internal val TRANSIENT = AccessFlag(ASMOpcodes.ACC_TRANSIENT) // field
        internal val NATIVE = AccessFlag(ASMOpcodes.ACC_NATIVE) // method
        internal val INTERFACE = AccessFlag(ASMOpcodes.ACC_INTERFACE) // class
        internal val ABSTRACT = AccessFlag(ASMOpcodes.ACC_ABSTRACT) // class, method
        internal val STRICT = AccessFlag(ASMOpcodes.ACC_STRICT) // method
        internal val SYNTHETIC = AccessFlag(ASMOpcodes.ACC_SYNTHETIC) // class, field, method, parameter, module *
        internal val ANNOTATION = AccessFlag(ASMOpcodes.ACC_ANNOTATION) // class
        internal val ENUM = AccessFlag(ASMOpcodes.ACC_ENUM) // class(?) field inner
        internal val MANDATED = AccessFlag(ASMOpcodes.ACC_MANDATED) // field, method, parameter, module, module *
        internal val MODULE = AccessFlag(ASMOpcodes.ACC_MODULE) // class

        // ASM specific access flags.
        // WARNING: the 16 least significant bits must NOT be used, to avoid conflicts with standard
        // access flags, and also to make sure that these flags are automatically filtered out when
        // written in class files (because access flags are stored using 16 bits only).
        internal val RECORD = AccessFlag(ASMOpcodes.ACC_RECORD) // class
        internal val DEPRECATED = AccessFlag(ASMOpcodes.ACC_DEPRECATED) // class, field, method
    }
}

// Possible values for the type operand of the NEWARRAY instruction.
// See https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-6.html#jvms-6.5.newarray.
@JvmInline
internal value class NewArrayType(override val underlying: Int) : AsmCode<NewArrayType> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val BOOLEAN = NewArrayType(ASMOpcodes.T_BOOLEAN)
        internal val CHAR = NewArrayType(ASMOpcodes.T_CHAR)
        internal val FLOAT = NewArrayType(ASMOpcodes.T_FLOAT)
        internal val DOUBLE = NewArrayType(ASMOpcodes.T_DOUBLE)
        internal val BYTE = NewArrayType(ASMOpcodes.T_BYTE)
        internal val SHORT = NewArrayType(ASMOpcodes.T_SHORT)
        internal val INT = NewArrayType(ASMOpcodes.T_INT)
        internal val LONG = NewArrayType(ASMOpcodes.T_LONG)
    }
}

// Possible values for the reference_kind field of CONSTANT_MethodHandle_info structures.
// See https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-4.html#jvms-4.4.8.
@JvmInline
internal value class MethodHandleKind(override val underlying: Int) : AsmCode<MethodHandleKind> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val GETFIELD = MethodHandleKind(ASMOpcodes.H_GETFIELD)
        internal val GETSTATIC = MethodHandleKind(ASMOpcodes.H_GETSTATIC)
        internal val PUTFIELD = MethodHandleKind(ASMOpcodes.H_PUTFIELD)
        internal val PUTSTATIC = MethodHandleKind(ASMOpcodes.H_PUTSTATIC)
        internal val INVOKEVIRTUAL = MethodHandleKind(ASMOpcodes.H_INVOKEVIRTUAL)
        internal val INVOKESTATIC = MethodHandleKind(ASMOpcodes.H_INVOKESTATIC)
        internal val INVOKESPECIAL = MethodHandleKind(ASMOpcodes.H_INVOKESPECIAL)
        internal val NEWINVOKESPECIAL = MethodHandleKind(ASMOpcodes.H_NEWINVOKESPECIAL)
        internal val INVOKEINTERFACE = MethodHandleKind(ASMOpcodes.H_INVOKEINTERFACE)
    }
}

// Stack map frame kinds, used in [MethodVisitor.visitFrame].
@JvmInline
internal value class FrameType(override val underlying: Int) : AsmCode<FrameType> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        /** An expanded frame. See [ParsingOptions.EXPAND_FRAMES]. */
        internal val F_NEW = FrameType(ASMOpcodes.F_NEW)

        /** A compressed frame with complete frame data. */
        internal val F_FULL = FrameType(ASMOpcodes.F_FULL)

        /**
         * A compressed frame where locals are the same as the locals in the previous frame, except that
         * additional 1-3 locals are defined, and with an empty stack.
         */
        internal val F_APPEND = FrameType(ASMOpcodes.F_APPEND)

        /**
         * A compressed frame where locals are the same as the locals in the previous frame, except that
         * the last 1-3 locals are absent and with an empty stack.
         */
        internal val F_CHOP = FrameType(ASMOpcodes.F_CHOP)

        /**
         * A compressed frame with exactly the same locals as the previous frame and with an empty stack.
         */
        internal val F_SAME = FrameType(ASMOpcodes.F_SAME)

        /**
         * A compressed frame with exactly the same locals as the previous frame and with a single value
         * on the stack.
         */
        internal val F_SAME1 = FrameType(ASMOpcodes.F_SAME1)
    }
}

// Standard stack map frame element types, used in [MethodVisitor.visitFrame]'s local/stack arrays
// (alongside a plain internal-name String for an OBJECT entry, or a Label for an UNINITIALIZED one).
@JvmInline
internal value class VerificationType(override val underlying: Int) : AsmCode<VerificationType> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val TOP = VerificationType(ASMOpcodes.TOP)
        internal val INTEGER = VerificationType(ASMOpcodes.INTEGER)
        internal val FLOAT = VerificationType(ASMOpcodes.FLOAT)
        internal val DOUBLE = VerificationType(ASMOpcodes.DOUBLE)
        internal val LONG = VerificationType(ASMOpcodes.LONG)
        internal val NULL = VerificationType(ASMOpcodes.NULL)
        internal val UNINITIALIZED_THIS = VerificationType(ASMOpcodes.UNINITIALIZED_THIS)
    }
}

// The JVM opcode values (with the MethodVisitor method name used to visit them in comment, and
// where '-' means 'same method name as on the previous line').
// See https://docs.oracle.com/javase/specs/jvms/se9/html/jvms-6.html.
@JvmInline
internal value class Opcode(override val underlying: Int) : AsmCode<Opcode> {
    override fun toString(): String = underlying.toString()

    internal companion object {
        internal val NOP = Opcode(ASMOpcodes.NOP) // visitInsn
        internal val ACONST_NULL = Opcode(ASMOpcodes.ACONST_NULL) // -
        internal val ICONST_M1 = Opcode(ASMOpcodes.ICONST_M1) // -
        internal val ICONST_0 = Opcode(ASMOpcodes.ICONST_0) // -
        internal val ICONST_1 = Opcode(ASMOpcodes.ICONST_1) // -
        internal val ICONST_2 = Opcode(ASMOpcodes.ICONST_2) // -
        internal val ICONST_3 = Opcode(ASMOpcodes.ICONST_3) // -
        internal val ICONST_4 = Opcode(ASMOpcodes.ICONST_4) // -
        internal val ICONST_5 = Opcode(ASMOpcodes.ICONST_5) // -
        internal val LCONST_0 = Opcode(ASMOpcodes.LCONST_0) // -
        internal val LCONST_1 = Opcode(ASMOpcodes.LCONST_1) // -
        internal val FCONST_0 = Opcode(ASMOpcodes.FCONST_0) // -
        internal val FCONST_1 = Opcode(ASMOpcodes.FCONST_1) // -
        internal val FCONST_2 = Opcode(ASMOpcodes.FCONST_2) // -
        internal val DCONST_0 = Opcode(ASMOpcodes.DCONST_0) // -
        internal val DCONST_1 = Opcode(ASMOpcodes.DCONST_1) // -
        internal val BIPUSH = Opcode(ASMOpcodes.BIPUSH) // visitIntInsn
        internal val SIPUSH = Opcode(ASMOpcodes.SIPUSH) // -
        internal val LDC = Opcode(ASMOpcodes.LDC) // visitLdcInsn
        internal val ILOAD = Opcode(ASMOpcodes.ILOAD) // visitVarInsn
        internal val LLOAD = Opcode(ASMOpcodes.LLOAD) // -
        internal val FLOAD = Opcode(ASMOpcodes.FLOAD) // -
        internal val DLOAD = Opcode(ASMOpcodes.DLOAD) // -
        internal val ALOAD = Opcode(ASMOpcodes.ALOAD) // -
        internal val IALOAD = Opcode(ASMOpcodes.IALOAD) // visitInsn
        internal val LALOAD = Opcode(ASMOpcodes.LALOAD) // -
        internal val FALOAD = Opcode(ASMOpcodes.FALOAD) // -
        internal val DALOAD = Opcode(ASMOpcodes.DALOAD) // -
        internal val AALOAD = Opcode(ASMOpcodes.AALOAD) // -
        internal val BALOAD = Opcode(ASMOpcodes.BALOAD) // -
        internal val CALOAD = Opcode(ASMOpcodes.CALOAD) // -
        internal val SALOAD = Opcode(ASMOpcodes.SALOAD) // -
        internal val ISTORE = Opcode(ASMOpcodes.ISTORE) // visitVarInsn
        internal val LSTORE = Opcode(ASMOpcodes.LSTORE) // -
        internal val FSTORE = Opcode(ASMOpcodes.FSTORE) // -
        internal val DSTORE = Opcode(ASMOpcodes.DSTORE) // -
        internal val ASTORE = Opcode(ASMOpcodes.ASTORE) // -
        internal val IASTORE = Opcode(ASMOpcodes.IASTORE) // visitInsn
        internal val LASTORE = Opcode(ASMOpcodes.LASTORE) // -
        internal val FASTORE = Opcode(ASMOpcodes.FASTORE) // -
        internal val DASTORE = Opcode(ASMOpcodes.DASTORE) // -
        internal val AASTORE = Opcode(ASMOpcodes.AASTORE) // -
        internal val BASTORE = Opcode(ASMOpcodes.BASTORE) // -
        internal val CASTORE = Opcode(ASMOpcodes.CASTORE) // -
        internal val SASTORE = Opcode(ASMOpcodes.SASTORE) // -
        internal val POP = Opcode(ASMOpcodes.POP) // -
        internal val POP2 = Opcode(ASMOpcodes.POP2) // -
        internal val DUP = Opcode(ASMOpcodes.DUP) // -
        internal val DUP_X1 = Opcode(ASMOpcodes.DUP_X1) // -
        internal val DUP_X2 = Opcode(ASMOpcodes.DUP_X2) // -
        internal val DUP2 = Opcode(ASMOpcodes.DUP2) // -
        internal val DUP2_X1 = Opcode(ASMOpcodes.DUP2_X1) // -
        internal val DUP2_X2 = Opcode(ASMOpcodes.DUP2_X2) // -
        internal val SWAP = Opcode(ASMOpcodes.SWAP) // -
        internal val IADD = Opcode(ASMOpcodes.IADD) // -
        internal val LADD = Opcode(ASMOpcodes.LADD) // -
        internal val FADD = Opcode(ASMOpcodes.FADD) // -
        internal val DADD = Opcode(ASMOpcodes.DADD) // -
        internal val ISUB = Opcode(ASMOpcodes.ISUB) // -
        internal val LSUB = Opcode(ASMOpcodes.LSUB) // -
        internal val FSUB = Opcode(ASMOpcodes.FSUB) // -
        internal val DSUB = Opcode(ASMOpcodes.DSUB) // -
        internal val IMUL = Opcode(ASMOpcodes.IMUL) // -
        internal val LMUL = Opcode(ASMOpcodes.LMUL) // -
        internal val FMUL = Opcode(ASMOpcodes.FMUL) // -
        internal val DMUL = Opcode(ASMOpcodes.DMUL) // -
        internal val IDIV = Opcode(ASMOpcodes.IDIV) // -
        internal val LDIV = Opcode(ASMOpcodes.LDIV) // -
        internal val FDIV = Opcode(ASMOpcodes.FDIV) // -
        internal val DDIV = Opcode(ASMOpcodes.DDIV) // -
        internal val IREM = Opcode(ASMOpcodes.IREM) // -
        internal val LREM = Opcode(ASMOpcodes.LREM) // -
        internal val FREM = Opcode(ASMOpcodes.FREM) // -
        internal val DREM = Opcode(ASMOpcodes.DREM) // -
        internal val INEG = Opcode(ASMOpcodes.INEG) // -
        internal val LNEG = Opcode(ASMOpcodes.LNEG) // -
        internal val FNEG = Opcode(ASMOpcodes.FNEG) // -
        internal val DNEG = Opcode(ASMOpcodes.DNEG) // -
        internal val ISHL = Opcode(ASMOpcodes.ISHL) // -
        internal val LSHL = Opcode(ASMOpcodes.LSHL) // -
        internal val ISHR = Opcode(ASMOpcodes.ISHR) // -
        internal val LSHR = Opcode(ASMOpcodes.LSHR) // -
        internal val IUSHR = Opcode(ASMOpcodes.IUSHR) // -
        internal val LUSHR = Opcode(ASMOpcodes.LUSHR) // -
        internal val IAND = Opcode(ASMOpcodes.IAND) // -
        internal val LAND = Opcode(ASMOpcodes.LAND) // -
        internal val IOR = Opcode(ASMOpcodes.IOR) // -
        internal val LOR = Opcode(ASMOpcodes.LOR) // -
        internal val IXOR = Opcode(ASMOpcodes.IXOR) // -
        internal val LXOR = Opcode(ASMOpcodes.LXOR) // -
        internal val IINC = Opcode(ASMOpcodes.IINC) // visitIincInsn
        internal val I2L = Opcode(ASMOpcodes.I2L) // visitInsn
        internal val I2F = Opcode(ASMOpcodes.I2F) // -
        internal val I2D = Opcode(ASMOpcodes.I2D) // -
        internal val L2I = Opcode(ASMOpcodes.L2I) // -
        internal val L2F = Opcode(ASMOpcodes.L2F) // -
        internal val L2D = Opcode(ASMOpcodes.L2D) // -
        internal val F2I = Opcode(ASMOpcodes.F2I) // -
        internal val F2L = Opcode(ASMOpcodes.F2L) // -
        internal val F2D = Opcode(ASMOpcodes.F2D) // -
        internal val D2I = Opcode(ASMOpcodes.D2I) // -
        internal val D2L = Opcode(ASMOpcodes.D2L) // -
        internal val D2F = Opcode(ASMOpcodes.D2F) // -
        internal val I2B = Opcode(ASMOpcodes.I2B) // -
        internal val I2C = Opcode(ASMOpcodes.I2C) // -
        internal val I2S = Opcode(ASMOpcodes.I2S) // -
        internal val LCMP = Opcode(ASMOpcodes.LCMP) // -
        internal val FCMPL = Opcode(ASMOpcodes.FCMPL) // -
        internal val FCMPG = Opcode(ASMOpcodes.FCMPG) // -
        internal val DCMPL = Opcode(ASMOpcodes.DCMPL) // -
        internal val DCMPG = Opcode(ASMOpcodes.DCMPG) // -
        internal val IFEQ = Opcode(ASMOpcodes.IFEQ) // visitJumpInsn
        internal val IFNE = Opcode(ASMOpcodes.IFNE) // -
        internal val IFLT = Opcode(ASMOpcodes.IFLT) // -
        internal val IFGE = Opcode(ASMOpcodes.IFGE) // -
        internal val IFGT = Opcode(ASMOpcodes.IFGT) // -
        internal val IFLE = Opcode(ASMOpcodes.IFLE) // -
        internal val IF_ICMPEQ = Opcode(ASMOpcodes.IF_ICMPEQ) // -
        internal val IF_ICMPNE = Opcode(ASMOpcodes.IF_ICMPNE) // -
        internal val IF_ICMPLT = Opcode(ASMOpcodes.IF_ICMPLT) // -
        internal val IF_ICMPGE = Opcode(ASMOpcodes.IF_ICMPGE) // -
        internal val IF_ICMPGT = Opcode(ASMOpcodes.IF_ICMPGT) // -
        internal val IF_ICMPLE = Opcode(ASMOpcodes.IF_ICMPLE) // -
        internal val IF_ACMPEQ = Opcode(ASMOpcodes.IF_ACMPEQ) // -
        internal val IF_ACMPNE = Opcode(ASMOpcodes.IF_ACMPNE) // -
        internal val GOTO = Opcode(ASMOpcodes.GOTO) // -
        internal val JSR = Opcode(ASMOpcodes.JSR) // -
        internal val RET = Opcode(ASMOpcodes.RET) // visitVarInsn
        internal val TABLESWITCH = Opcode(ASMOpcodes.TABLESWITCH) // visitTableSwitchInsn
        internal val LOOKUPSWITCH = Opcode(ASMOpcodes.LOOKUPSWITCH) // visitLookupSwitchInsn
        internal val IRETURN = Opcode(ASMOpcodes.IRETURN) // visitInsn
        internal val LRETURN = Opcode(ASMOpcodes.LRETURN) // -
        internal val FRETURN = Opcode(ASMOpcodes.FRETURN) // -
        internal val DRETURN = Opcode(ASMOpcodes.DRETURN) // -
        internal val ARETURN = Opcode(ASMOpcodes.ARETURN) // -
        internal val RETURN = Opcode(ASMOpcodes.RETURN) // -
        internal val GETSTATIC = Opcode(ASMOpcodes.GETSTATIC) // visitFieldInsn
        internal val PUTSTATIC = Opcode(ASMOpcodes.PUTSTATIC) // -
        internal val GETFIELD = Opcode(ASMOpcodes.GETFIELD) // -
        internal val PUTFIELD = Opcode(ASMOpcodes.PUTFIELD) // -
        internal val INVOKEVIRTUAL = Opcode(ASMOpcodes.INVOKEVIRTUAL) // visitMethodInsn
        internal val INVOKESPECIAL = Opcode(ASMOpcodes.INVOKESPECIAL) // -
        internal val INVOKESTATIC = Opcode(ASMOpcodes.INVOKESTATIC) // -
        internal val INVOKEINTERFACE = Opcode(ASMOpcodes.INVOKEINTERFACE) // -
        internal val INVOKEDYNAMIC = Opcode(ASMOpcodes.INVOKEDYNAMIC) // visitInvokeDynamicInsn
        internal val NEW = Opcode(ASMOpcodes.NEW) // visitTypeInsn
        internal val NEWARRAY = Opcode(ASMOpcodes.NEWARRAY) // visitIntInsn
        internal val ANEWARRAY = Opcode(ASMOpcodes.ANEWARRAY) // visitTypeInsn
        internal val ARRAYLENGTH = Opcode(ASMOpcodes.ARRAYLENGTH) // visitInsn
        internal val ATHROW = Opcode(ASMOpcodes.ATHROW) // -
        internal val CHECKCAST = Opcode(ASMOpcodes.CHECKCAST) // visitTypeInsn
        internal val INSTANCEOF = Opcode(ASMOpcodes.INSTANCEOF) // -
        internal val MONITORENTER = Opcode(ASMOpcodes.MONITORENTER) // visitInsn
        internal val MONITOREXIT = Opcode(ASMOpcodes.MONITOREXIT) // -
        internal val MULTIANEWARRAY = Opcode(ASMOpcodes.MULTIANEWARRAY) // visitMultiANewArrayInsn
        internal val IFNULL = Opcode(ASMOpcodes.IFNULL) // visitJumpInsn
        internal val IFNONNULL = Opcode(ASMOpcodes.IFNONNULL) // -
    }
}
