import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Scratch only. Clones a marker-bearing class (suspend lambda or plain) with extra (Class, KType)* ctor params; adds host variant. */
public class SlClone {
  static URLClassLoader loader;
  static int added = 0, rewritten = 0;
  public static void main(String[] a) throws Exception {
    // args: classesDir outDir hostClass hostMethod hostDesc lambdaClass(internal) names cp
    Path in = Paths.get(a[0]);
    String outDir = a[1], hostName = a[2], hm = a[3], hd = a[4], lam = a[5];
    String[] names = a[6].split(",");
    String[] cp = a[7].split(":");
    URL[] urls = new URL[cp.length];
    for (int i = 0; i < cp.length; i++) urls[i] = new File(cp[i]).toURI().toURL();
    loader = new URLClassLoader(urls, null);
    int n = names.length;
    String newLam = lam + "$ct";
    String extraDesc = "Ljava/lang/Class;Lkotlin/reflect/KType;".repeat(n);
    Remapper rm = new SimpleRemapper(lam, newLam);

    // ---- clone class
    ClassNode cl = new ClassNode();
    new ClassReader(Files.readAllBytes(in.resolve(lam + ".class"))).accept(new ClassRemapper(cl, rm), ClassReader.SKIP_FRAMES);
    for (int i = 0; i < n; i++) {
      cl.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "raw" + i, "Ljava/lang/Class;", null, null));
      cl.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "kt" + i, "Lkotlin/reflect/KType;", null, null));
    }
    List<MethodNode> out = new ArrayList<>();
    String oldInit = null;
    for (MethodNode m : cl.methods) {
      if (m.name.equals("<init>")) {
        oldInit = m.desc;
        String nd = m.desc.substring(0, m.desc.indexOf(')')) + extraDesc + m.desc.substring(m.desc.indexOf(')'));
        int first = Type.getArgumentsAndReturnSizes(m.desc) >> 2; // this + params
        MethodNode nm = new MethodNode(Opcodes.ASM9, m.access, "<init>", nd, null, m.exceptions.toArray(new String[0]));
        final int ff = first;
        m.accept(new MethodVisitor(Opcodes.ASM9, nm) {
          @Override public void visitCode() {
            super.visitCode();
            for (int i = 0; i < n; i++) {
              mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitVarInsn(Opcodes.ALOAD, ff + 2 * i); mv.visitFieldInsn(Opcodes.PUTFIELD, newLam, "raw" + i, "Ljava/lang/Class;");
              mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitVarInsn(Opcodes.ALOAD, ff + 2 * i + 1); mv.visitFieldInsn(Opcodes.PUTFIELD, newLam, "kt" + i, "Lkotlin/reflect/KType;");
            }
          }
          @Override public void visitVarInsn(int op, int v) { mv.visitVarInsn(op, v >= ff ? v + 2 * n : v); }
          @Override public void visitFrame(int t, int nl, Object[] l, int ns, Object[] s) {}
          @Override public void visitLocalVariable(String nn, String d, String s, Label x, Label y, int i) {}
        });
        out.add(nm); added++;
      } else out.add(m);
    }
    final String fOldInit = oldInit;
    List<MethodNode> out2 = new ArrayList<>();
    for (MethodNode m : out) {
      MethodNode nm = new MethodNode(Opcodes.ASM9, m.access, m.name, m.desc, m.signature, m.exceptions.toArray(new String[0]));
      MethodVisitor tail = nm;
      boolean markerBearing = m.name.startsWith("invokeSuspend");
      if (markerBearing) {
        tail = new KRewrite.Rewriter(nm, 99999, 0, names, 0) {
          @Override protected boolean prologue() { return false; }
          @Override protected void loadRaw(int i) { mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, newLam, "raw" + i, "Ljava/lang/Class;"); }
          @Override protected void loadKt(int i) { mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, newLam, "kt" + i, "Lkotlin/reflect/KType;"); }
          @Override protected void loadBoxed(int i) { loadRaw(i); mv.visitMethodInsn(Opcodes.INVOKESTATIC, "Rt", "box", "(Ljava/lang/Class;)Ljava/lang/Class;", false); }
        };
        rewritten++;
      }
      MethodVisitor fin = tail;
      MethodVisitor createFix = new MethodVisitor(Opcodes.ASM9, fin) {
        @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
          if (op == Opcodes.INVOKESPECIAL && owner.equals(newLam) && name.equals("<init>") && desc.equals(fOldInit)) {
            for (int i = 0; i < n; i++) {
              mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, newLam, "raw" + i, "Ljava/lang/Class;");
              mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, newLam, "kt" + i, "Lkotlin/reflect/KType;");
            }
            mv.visitMethodInsn(op, owner, name, desc.substring(0, desc.indexOf(')')) + extraDesc + desc.substring(desc.indexOf(')')), itf);
          } else super.visitMethodInsn(op, owner, name, desc, itf);
        }
      };
      boolean isCreate = m.name.equals("create");
      m.accept(isCreate ? createFix : tail);
      out2.add(nm);
    }
    cl.methods = out2;
    write(cl, outDir);

    // ---- host variant
    ClassNode host = new ClassNode();
    new ClassReader(Files.readAllBytes(in.resolve(hostName + ".class"))).accept(host, ClassReader.SKIP_FRAMES);
    MethodNode src = null;
    for (MethodNode m : host.methods) if (m.name.equals(hm) && m.desc.equals(hd)) src = m;
    int oldFree = (Type.getArgumentsAndReturnSizes(hd) >> 2) - 1;
    String nd = hd.substring(0, hd.indexOf(')')) + extraDesc + hd.substring(hd.indexOf(')'));
    MethodNode hv = new MethodNode(Opcodes.ASM9, src.access, hm + "$kt", nd, null, src.exceptions.toArray(new String[0]));
    final int fo = oldFree; final String fOld = oldInit;
    src.accept(new MethodVisitor(Opcodes.ASM9, hv) {
      @Override public void visitVarInsn(int op, int v) { mv.visitVarInsn(op, v >= fo ? v + 2 * n : v); }
      @Override public void visitIincInsn(int v, int inc) { mv.visitIincInsn(v >= fo ? v + 2 * n : v, inc); }
      @Override public void visitFrame(int t, int nl, Object[] l, int ns, Object[] s) {}
      @Override public void visitLocalVariable(String nn, String d, String s, Label x, Label y, int i) {}
      @Override public void visitTypeInsn(int op, String t) { mv.visitTypeInsn(op, t.equals(lam) ? newLam : t); }
      @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
        if (op == Opcodes.INVOKESTATIC && owner.equals("kotlin/jvm/internal/Intrinsics") && name.equals("needClassReification")) return;
        if (op == Opcodes.INVOKESPECIAL && owner.equals(lam) && name.equals("<init>")) {
          // stack: new, dup, args..., completion  -> append extras
          for (int i = 0; i < n; i++) { mv.visitVarInsn(Opcodes.ALOAD, fo + 2 * i); mv.visitVarInsn(Opcodes.ALOAD, fo + 2 * i + 1); }
          mv.visitMethodInsn(op, newLam, name, desc.substring(0, desc.indexOf(')')) + extraDesc + desc.substring(desc.indexOf(')')), itf);
          return;
        }
        mv.visitMethodInsn(op, owner, name, desc, itf);
      }
    });
    host.methods.add(hv);
    write(host, outDir);
    System.out.println("cloned " + lam + " -> " + newLam + "; ctor extended; create() extended; rewritten methods=" + rewritten + "; host variant " + hm + "$kt" + nd);
  }
  static void write(ClassNode cn, String outDir) throws Exception {
    ClassWriter cw = new ClassWriter(ClassWriter.COMPUTE_FRAMES | ClassWriter.COMPUTE_MAXS) {
      @Override protected String getCommonSuperClass(String t1, String t2) {
        try {
          Class<?> c1 = Class.forName(t1.replace('/', '.'), false, loader), c2 = Class.forName(t2.replace('/', '.'), false, loader);
          if (c1.isAssignableFrom(c2)) return t1; if (c2.isAssignableFrom(c1)) return t2;
          if (c1.isInterface() || c2.isInterface()) return "java/lang/Object";
          do { c1 = c1.getSuperclass(); } while (!c1.isAssignableFrom(c2));
          return c1.getName().replace('.', '/');
        } catch (Throwable e) { return "java/lang/Object"; }
      }
    };
    cn.accept(cw);
    Path op = Paths.get(outDir, cn.name + ".class");
    Files.createDirectories(op.getParent());
    Files.write(op, cw.toByteArray());
  }
}
