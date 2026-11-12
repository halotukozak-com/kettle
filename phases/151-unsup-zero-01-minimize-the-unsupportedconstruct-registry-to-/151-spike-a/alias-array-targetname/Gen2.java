import org.objectweb.asm.*; import java.nio.file.*; import static org.objectweb.asm.Opcodes.*;
public class Gen2 { public static void main(String[] a) throws Exception {
  ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_MAXS);
  cw.visit(V17, ACC_PUBLIC|ACC_FINAL, "q/Backing", null, "java/lang/Object", null);
  // encoded names as scalac's call site would reference them -> Kotlin raw names on the host
  MethodVisitor m = cw.visitMethod(ACC_PUBLIC|ACC_STATIC, "plus$minusLRDsOJo", "(I)I", null, null);
  m.visitCode(); m.visitFieldInsn(GETSTATIC, "p/N", "INSTANCE", "Lp/N;"); m.visitVarInsn(ILOAD, 0);
  m.visitMethodInsn(INVOKEVIRTUAL, "p/N", "plus-LRDsOJo", "(I)I", false); m.visitInsn(IRETURN); m.visitMaxs(0,0); m.visitEnd();
  m = cw.visitMethod(ACC_PUBLIC|ACC_STATIC, "parses$u0020empty$u0020input", "()I", null, null);
  m.visitCode(); m.visitFieldInsn(GETSTATIC, "p/N", "INSTANCE", "Lp/N;");
  m.visitMethodInsn(INVOKEVIRTUAL, "p/N", "parses empty input", "()I", false); m.visitInsn(IRETURN); m.visitMaxs(0,0); m.visitEnd();
  cw.visitEnd(); Path p = Paths.get(a[0], "q/Backing.class"); Files.createDirectories(p.getParent()); Files.write(p, cw.toByteArray());
}}
