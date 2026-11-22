import org.objectweb.asm.*;
import org.objectweb.asm.tree.*;
import org.objectweb.asm.util.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Scratch only: copies a static method m(args) into m$kt(args, (Class raw, KType kt)*) with marker kinds 1,3,4,6 rewritten. */
public class KRewrite {
  static final String INTR = "kotlin/jvm/internal/Intrinsics";
  static URLClassLoader loader;
  public static void main(String[] a) throws Exception {
    // args: classfile outDir methodName methodDesc suffix names(comma) classpath
    byte[] bytes = Files.readAllBytes(Paths.get(a[0]));
    String outDir = a[1], mname = a[2], mdesc = a[3], suffix = a[4];
    String[] names = a[5].split(",");
    String[] cp = a[6].split(":");
    URL[] urls = new URL[cp.length];
    for (int i = 0; i < cp.length; i++) urls[i] = new File(cp[i]).toURI().toURL();
    loader = new URLClassLoader(urls, null);
    boolean dump = a.length > 7 && a[7].equals("dump");
    ClassNode cn = new ClassNode();
    new ClassReader(bytes).accept(cn, ClassReader.SKIP_FRAMES);
    MethodNode src = null;
    for (MethodNode m : cn.methods) if (m.name.equals(mname) && m.desc.equals(mdesc)) src = m;
    if (src == null) throw new IllegalStateException("method not found " + mname + mdesc);
    boolean isStatic = (src.access & Opcodes.ACC_STATIC) != 0;
    int n = names.length;
    StringBuilder nd = new StringBuilder(mdesc.substring(0, mdesc.indexOf(')')));
    for (int i = 0; i < n; i++) nd.append("Ljava/lang/Class;Lkotlin/reflect/KType;");
    nd.append(mdesc.substring(mdesc.indexOf(')')));
    int oldParams = Type.getArgumentsAndReturnSizes(mdesc) >> 2; // includes 'this' slot for instance methods as +1
    if (isStatic) oldParams -= 1;                                  // static: (size>>2) counts 1 extra
    else oldParams -= 0;
    // getArgumentsAndReturnSizes: args size +1 (for this or the static pad); so for static: sum; for instance: sum + 1(this) -> fine to use as 'first free slot'
    int firstFree = isStatic ? oldParams : oldParams; // for instance, oldParams already holds this
    int shift = 2 * n;
    MethodNode out = new MethodNode(Opcodes.ASM9, src.access, src.name + suffix, nd.toString(), null, src.exceptions.toArray(new String[0]));
    int boxedBase = src.maxLocals + shift;
    MethodVisitor tail = out;
    int ff = firstFree;
    MethodVisitor rv = new Rewriter(out, ff, shift, names, boxedBase);
    src.accept(rv);
    cn.methods.add(out);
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
    byte[] res = cw.toByteArray();
    Path op = Paths.get(outDir, cn.name + ".class");
    Files.createDirectories(op.getParent());
    Files.write(op, res);
    if (dump) {
      System.out.println("=== BEFORE " + mname);
      dumpMethod(src);
      System.out.println("=== AFTER " + src.name + suffix);
      dumpMethod(out);
    }
    System.out.println("wrote " + op + " new method " + out.name + out.desc);
  }
  static void dumpMethod(MethodNode m) {
    Textifier t = new Textifier();
    TraceMethodVisitor tv = new TraceMethodVisitor(t);
    m.accept(tv);
    StringWriter sw = new StringWriter();
    t.print(new PrintWriter(sw));
    System.out.println(sw);
  }

  public static class Rewriter extends MethodVisitor {
    final int firstFree, shift; final String[] names; final int boxedBase;
    int pendKind = -1; boolean havePendInt = false; int pendIntVal; String pendName; boolean havePendLdc = false;
    int curKind = -1; String curName = null;
    final List<Runnable> held = new ArrayList<>();
    public Rewriter(MethodVisitor mv, int firstFree, int shift, String[] names, int boxedBase) {
      super(Opcodes.ASM9, mv); this.firstFree = firstFree; this.shift = shift; this.names = names; this.boxedBase = boxedBase;
    }
    int map(int v) { return v >= firstFree ? v + shift : v; }
    int rawSlot(int i) { return firstFree + 2 * i; }
    int ktSlot(int i) { return firstFree + 2 * i + 1; }
    int boxedSlot(int i) { return boxedBase + i; }
    int idx(String name, int kind) {
      String p = (kind == 1 || kind == 6) ? (name.endsWith("?") ? name.substring(0, name.length() - 1) : name) : name;
      for (int i = 0; i < names.length; i++) if (names[i].equals(p)) return i;
      throw new IllegalStateException("unknown marker param " + name);
    }
    void flush() { for (Runnable r : held) r.run(); held.clear(); havePendInt = false; havePendLdc = false; }
    protected boolean prologue() { return true; }
    protected void loadRaw(int i) { mv.visitVarInsn(Opcodes.ALOAD, rawSlot(i)); }
    protected void loadKt(int i) { mv.visitVarInsn(Opcodes.ALOAD, ktSlot(i)); }
    protected void loadBoxed(int i) { mv.visitVarInsn(Opcodes.ALOAD, boxedSlot(i)); }
    @Override public void visitCode() {
      super.visitCode();
      if (prologue()) for (int i = 0; i < names.length; i++) {
        mv.visitVarInsn(Opcodes.ALOAD, rawSlot(i));
        mv.visitMethodInsn(Opcodes.INVOKESTATIC, "Rt", "box", "(Ljava/lang/Class;)Ljava/lang/Class;", false);
        mv.visitVarInsn(Opcodes.ASTORE, boxedSlot(i));
      }
    }
    @Override public void visitFrame(int t, int nl, Object[] l, int ns, Object[] s) {}
    @Override public void visitLocalVariable(String n, String d, String s, Label a, Label b, int i) {}
    @Override public void visitParameter(String n, int a) {}
    @Override public void visitVarInsn(int op, int v) { flush(); resolve(); mv.visitVarInsn(op, map(v)); }
    @Override public void visitIincInsn(int v, int inc) { flush(); resolve(); mv.visitIincInsn(map(v), inc); }
    // marker detection
    @Override public void visitInsn(int op) {
      if (op >= Opcodes.ICONST_0 && op <= Opcodes.ICONST_5) { flush(); final int o = op; held.add(() -> mv.visitInsn(o)); havePendInt = true; pendIntVal = op - Opcodes.ICONST_0; return; }
      if (pendingPlaceholder() && op == Opcodes.ACONST_NULL && curKind == 6) { placeholder6(); return; }
      flush(); resolve(); mv.visitInsn(op);
    }
    @Override public void visitIntInsn(int op, int v) {
      if (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH) { flush(); final int o = op, vv = v; held.add(() -> mv.visitIntInsn(o, vv)); havePendInt = true; pendIntVal = v; return; }
      flush(); mv.visitIntInsn(op, v);
    }
    @Override public void visitLdcInsn(Object c) {
      if (c instanceof String && havePendInt && !havePendLdc) { final Object cc = c; held.add(() -> mv.visitLdcInsn(cc)); havePendLdc = true; pendName = (String) c; return; }
      if (pendingPlaceholder() && c instanceof Type && curKind == 4) { int i = idx(curName, 4); curKind = -1; loadRaw(i); return; }
      flush(); mv.visitLdcInsn(c);
    }
    @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
      if (op == Opcodes.INVOKESTATIC && owner.equals(INTR) && name.equals("reifiedOperationMarker") && havePendInt && havePendLdc) {
        held.clear(); havePendInt = false; havePendLdc = false;
        curKind = pendIntVal; curName = pendName; return;
      }
      if (op == Opcodes.INVOKESTATIC && owner.equals(INTR) && name.equals("needClassReification")) { flush(); return; }
      flush(); resolve(); mv.visitMethodInsn(op, owner, name, desc, itf);
    }
    @Override public void visitTypeInsn(int op, String type) {
      if (pendingPlaceholder() && curKind == 3 && op == Opcodes.INSTANCEOF) {
        int i = idx(curName, 3); curKind = -1;
        loadBoxed(i); mv.visitInsn(Opcodes.SWAP);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "isInstance", "(Ljava/lang/Object;)Z", false); return;
      }
      if (pendingPlaceholder() && curKind == 1 && op == Opcodes.CHECKCAST) {
        int i = idx(curName, 1); curKind = -1;
        loadBoxed(i); mv.visitInsn(Opcodes.SWAP);
        mv.visitMethodInsn(Opcodes.INVOKEVIRTUAL, "java/lang/Class", "cast", "(Ljava/lang/Object;)Ljava/lang/Object;", false);
        if (!type.equals("java/lang/Object")) mv.visitTypeInsn(Opcodes.CHECKCAST, type); return;
      }
      flush(); resolve(); mv.visitTypeInsn(op, type);
    }
    boolean pendingPlaceholder() { return curKind != -1 && held.isEmpty(); }
    void placeholder6() {
      boolean nul = curName.endsWith("?");
      int i = idx(curName, 6); curKind = -1;
      loadKt(i);
      if (nul) mv.visitMethodInsn(Opcodes.INVOKESTATIC, "Rt", "nullable", "(Lkotlin/reflect/KType;)Lkotlin/reflect/KType;", false);
    }
    void resolve() { if (curKind != -1) throw new IllegalStateException("marker kind " + curKind + " " + curName + " not followed by its placeholder"); }
    @Override public void visitFieldInsn(int op, String o, String n, String d) { flush(); resolve(); mv.visitFieldInsn(op, o, n, d); }
    @Override public void visitJumpInsn(int op, Label l) { flush(); resolve(); mv.visitJumpInsn(op, l); }
    @Override public void visitLabel(Label l) { flush(); mv.visitLabel(l); }
    @Override public void visitTableSwitchInsn(int a, int b, Label d, Label... l) { flush(); mv.visitTableSwitchInsn(a, b, d, l); }
    @Override public void visitLookupSwitchInsn(Label d, int[] k, Label[] l) { flush(); mv.visitLookupSwitchInsn(d, k, l); }
    @Override public void visitInvokeDynamicInsn(String n, String d, Handle h, Object... a) { flush(); resolve(); mv.visitInvokeDynamicInsn(n, d, h, a); }
    @Override public void visitMultiANewArrayInsn(String d, int n) { flush(); mv.visitMultiANewArrayInsn(d, n); }
    @Override public void visitMaxs(int a, int b) { flush(); mv.visitMaxs(a, b); }
  }
}
