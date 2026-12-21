import org.objectweb.asm.*;
import java.nio.file.*;
import static org.objectweb.asm.Opcodes.*;

public class Fwd {
    // mode "module": rewrite stub module class: every public non-ctor method forwards to a Kotlin static
    // mode "duration": patch Kotlin's Duration class: public ctor + rawValue()J
    public static void main(String[] a) throws Exception {
        byte[] in = Files.readAllBytes(Path.of(a[1]));
        ClassReader cr = new ClassReader(in);
        ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS | ClassWriter.COMPUTE_FRAMES);
        if (a[0].equals("duration")) {
            ClassVisitor cv = new ClassVisitor(ASM9, cw) {
                public MethodVisitor visitMethod(int acc, String n, String d, String s, String[] e) {
                    if (n.equals("<init>") && d.equals("(J)V")) acc = (acc & ~ACC_PRIVATE) | ACC_PUBLIC;
                    return super.visitMethod(acc, n, d, s, e);
                }
                public void visitEnd() {
                    if (a.length > 3) { super.visitEnd(); return; }
                    MethodVisitor m = cv.visitMethod(ACC_PUBLIC, "rawValue", "()J", null, null);
                    m.visitCode(); m.visitVarInsn(ALOAD, 0);
                    m.visitMethodInsn(INVOKEVIRTUAL, "kotlin/time/Duration", "unbox-impl", "()J", false);
                    m.visitInsn(LRETURN); m.visitMaxs(0, 0); m.visitEnd();
                    super.visitEnd();
                }
            };
            cr.accept(cv, 0);
        } else {
            String target = a[3]; // default Kotlin owner
            ClassVisitor cv = new ClassVisitor(ASM9, cw) {
                public MethodVisitor visitMethod(int acc, String n, String d, String s, String[] e) {
                    if (n.equals("<init>") || n.equals("<clinit>") || n.equals("writeReplace") || n.equals("hashCode$extension") || n.equals("equals$extension"))
                        return super.visitMethod(acc, n, d, s, e);
                    MethodVisitor m = super.visitMethod(acc, n, d, s, e);
                    m.visitCode();
                    int slot = 1;
                    for (Type t : Type.getArgumentTypes(d)) { m.visitVarInsn(t.getOpcode(ILOAD), slot); slot += t.getSize(); }
                    String kn = n.replace("$minus", "-");
                    if (n.equals("seconds")) m.visitMethodInsn(INVOKESTATIC, "kotlin/time/DurationKt", "getSeconds", d, false);
                    else m.visitMethodInsn(INVOKESTATIC, target, kn, d, false);
                    m.visitInsn(Type.getReturnType(d).getOpcode(IRETURN)); m.visitMaxs(0, 0); m.visitEnd();
                    return null;
                }
            };
            cr.accept(cv, 0);
        }
        Files.createDirectories(Path.of(a[2]).getParent());
        Files.write(Path.of(a[2]), cw.toByteArray());
    }
}
