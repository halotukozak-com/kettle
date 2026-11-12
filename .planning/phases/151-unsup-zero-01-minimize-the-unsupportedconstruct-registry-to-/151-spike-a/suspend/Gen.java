import org.objectweb.asm.*;
import java.nio.file.*;
import static org.objectweb.asm.Opcodes.*;

public class Gen {
  static ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
  static final String K = "Lkotlin/coroutines/Continuation;";
  static void fwd(String name, String desc, boolean virtual, String owner, String hostName, String hostDesc, String ops) {
    MethodVisitor mv = cw.visitMethod(ACC_PUBLIC | ACC_STATIC, name, desc, null, null);
    mv.visitCode();
    // Locals: tokens A<n>=aload, I<n>=iload, C<n>=int const, N=aconst_null
    for (String t : ops.split(" ")) {
      char c = t.charAt(0);
      if (c == 'A') mv.visitVarInsn(ALOAD, Integer.parseInt(t.substring(1)));
      else if (c == 'I') mv.visitVarInsn(ILOAD, Integer.parseInt(t.substring(1)));
      else if (c == 'C') mv.visitLdcInsn(Integer.parseInt(t.substring(1)));
      else if (c == 'N') mv.visitInsn(ACONST_NULL);
    }
    mv.visitMethodInsn(virtual ? INVOKEVIRTUAL : INVOKESTATIC, owner, hostName, hostDesc, false);
    mv.visitInsn(ARETURN);
    mv.visitMaxs(0, 0);
    mv.visitEnd();
  }
  public static void main(String[] a) throws Exception {
    cw.visit(V17, ACC_PUBLIC | ACC_FINAL, "q/BytecodeFwd", null, "java/lang/Object", null);
    String O = "Ljava/lang/Object;", S = "Ljava/lang/String;", M = "Lp/M;";
    String PK = "p/ProbeKt", PM = "p/M";
    // top-level
    fwd("f", "(" + S + K + ")" + O, false, PK, "f$default", "(" + S + "I" + K + "I" + O + ")" + O, "A0 C0 A1 C2 N");
    fwd("f2", "(" + S + "I" + K + ")" + O, false, PK, "f", "(" + S + "I" + K + ")" + O, "A0 I1 A2");
    fwd("mid", "(" + S + K + ")" + O, false, PK, "mid$default", "(I" + S + "I" + K + "I" + O + ")" + O, "C0 A0 C0 A1 C5 N");
    fwd("mid2", "(I" + S + K + ")" + O, false, PK, "mid$default", "(I" + S + "I" + K + "I" + O + ")" + O, "I0 A1 C0 A2 C4 N");
    fwd("slow", "(" + S + K + ")" + O, false, PK, "slow$default", "(" + S + "I" + K + "I" + O + ")" + O, "A0 C0 A1 C2 N");
    fwd("g", "(" + S + K + ")" + O, false, PK, "g-qwCAyIQ", "(" + S + K + ")" + O, "A0 A1");
    fwd("h", "(" + S + K + ")" + O, false, PK, "h-twm--No$default", "(" + S + "I" + K + "I" + O + ")" + O, "A0 C0 A1 C2 N");
    fwd("h2", "(" + S + "I" + K + ")" + O, false, PK, "h-twm--No", "(" + S + "I" + K + ")" + O, "A0 I1 A2");
    // member: receiver is local 0
    fwd("mf", "(" + M + S + K + ")" + O, false, PM, "f$default", "(" + M + S + "I" + K + "I" + O + ")" + O, "A0 A1 C0 A2 C2 N");
    fwd("mmid", "(" + M + S + K + ")" + O, false, PM, "mid$default", "(" + M + "I" + S + "I" + K + "I" + O + ")" + O, "A0 C0 A1 C0 A2 C5 N");
    fwd("mmid2", "(" + M + "I" + S + K + ")" + O, false, PM, "mid$default", "(" + M + "I" + S + "I" + K + "I" + O + ")" + O, "A0 I1 A2 C0 A3 C4 N");
    fwd("mg", "(" + M + S + K + ")" + O, true, PM, "g-qwCAyIQ", "(" + S + K + ")" + O, "A0 A1 A2");
    fwd("mh", "(" + M + S + K + ")" + O, false, PM, "h-twm--No$default", "(" + M + S + "I" + K + "I" + O + ")" + O, "A0 A1 C0 A2 C2 N");
    fwd("mh2", "(" + M + S + "I" + K + ")" + O, true, PM, "h-twm--No", "(" + S + "I" + K + ")" + O, "A0 A1 I2 A3");
    cw.visitEnd();
    Path p = Paths.get(a[0], "q/BytecodeFwd.class");
    Files.createDirectories(p.getParent());
    Files.write(p, cw.toByteArray());
  }
}
