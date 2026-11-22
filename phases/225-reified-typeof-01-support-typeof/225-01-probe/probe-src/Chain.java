import org.objectweb.asm.*;
import org.objectweb.asm.commons.*;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.util.*;

/** Scratch only. Clones a chain of marker-reachable classes (transitive instantiation closure) + a host variant. */
public class Chain {
  static URLClassLoader loader;
  static String ext(int n) { return "Ljava/lang/Class;Lkotlin/reflect/KType;".repeat(n); }
  static String extend(String d, int n) { return d.substring(0, d.indexOf(')')) + ext(n) + d.substring(d.indexOf(')')); }
  public static void main(String[] a) throws Exception {
    // args: classesDir outDir hostClass hostMethod hostDesc names cp rootClass...   (root classes the host instantiates; closure discovered)
    Path in = Paths.get(a[0]);
    String outDir = a[1], hostName = a[2], hm = a[3], hd = a[4];
    String[] names = a[5].split(",");
    String[] cp = a[6].split(":");
    URL[] urls = new URL[cp.length];
    for (int i = 0; i < cp.length; i++) urls[i] = new File(cp[i]).toURI().toURL();
    loader = new URLClassLoader(urls, null);
    int n = names.length;
    // closure
    LinkedHashSet<String> chain = new LinkedHashSet<>();
    Deque<String> work = new ArrayDeque<>();
    for (int i = 7; i < a.length; i++) work.add(a[i]);
    while (!work.isEmpty()) {
      String c = work.poll();
      if (!chain.add(c)) continue;
      ClassNode cn = new ClassNode();
      new ClassReader(Files.readAllBytes(in.resolve(c + ".class"))).accept(cn, ClassReader.SKIP_FRAMES);
      for (MethodNode m : cn.methods) for (AbstractInsnNode x : m.instructions)
        if (x instanceof TypeInsnNode t && t.getOpcode() == Opcodes.NEW && Files.exists(in.resolve(t.desc + ".class"))) work.add(t.desc);
    }
    Map<String, String> map = new HashMap<>();
    for (String c : chain) map.put(c, c + "$ct");
    Remapper rm = new SimpleRemapper(map);
    int totalMethods = 0, rewrittenMethods = 0, patchedInstantiations = 0;
    for (String c : chain) {
      String nn = c + "$ct";
      ClassNode cl = new ClassNode();
      new ClassReader(Files.readAllBytes(in.resolve(c + ".class"))).accept(new ClassRemapper(cl, rm), ClassReader.SKIP_FRAMES);
      for (int i = 0; i < n; i++) {
        cl.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "raw" + i, "Ljava/lang/Class;", null, null));
        cl.fields.add(new FieldNode(Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL, "kt" + i, "Lkotlin/reflect/KType;", null, null));
      }
      List<MethodNode> outm = new ArrayList<>();
      for (MethodNode m : cl.methods) {
        totalMethods++;
        boolean init = m.name.equals("<init>");
        String nd = init ? extend(m.desc, n) : m.desc;
        MethodNode nm = new MethodNode(Opcodes.ASM9, m.access, m.name, nd, m.signature, m.exceptions.toArray(new String[0]));
        final int ff = init ? (Type.getArgumentsAndReturnSizes(m.desc) >> 2) : 0;
        MethodVisitor tail = nm;
        // final stage: instantiate-fix (push extras from this fields) + ctor prologue + local shift in ctor
        MethodVisitor inst = new MethodVisitor(Opcodes.ASM9, tail) {
          @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
            if (op == Opcodes.INVOKESTATIC && owner.equals("kotlin/jvm/internal/Intrinsics") && name.equals("needClassReification")) return;
            if (op == Opcodes.INVOKESPECIAL && name.equals("<init>") && chain.contains(owner.endsWith("$ct") ? owner.substring(0, owner.length() - 3) : "!")) {
              for (int i = 0; i < n; i++) {
                mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, nn, "raw" + i, "Ljava/lang/Class;");
                mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, nn, "kt" + i, "Lkotlin/reflect/KType;");
              }
              mv.visitMethodInsn(op, owner, name, extend(desc, n), itf);
              return;
            }
            super.visitMethodInsn(op, owner, name, desc, itf);
          }
          @Override public void visitCode() {
            super.visitCode();
            if (init) for (int i = 0; i < n; i++) {
              mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitVarInsn(Opcodes.ALOAD, ff + 2 * i); mv.visitFieldInsn(Opcodes.PUTFIELD, nn, "raw" + i, "Ljava/lang/Class;");
              mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitVarInsn(Opcodes.ALOAD, ff + 2 * i + 1); mv.visitFieldInsn(Opcodes.PUTFIELD, nn, "kt" + i, "Lkotlin/reflect/KType;");
            }
          }
          @Override public void visitVarInsn(int op, int v) { mv.visitVarInsn(op, init && v >= ff ? v + 2 * n : v); }
          @Override public void visitIincInsn(int v, int inc) { mv.visitIincInsn(init && v >= ff ? v + 2 * n : v, inc); }
          @Override public void visitFrame(int t, int nl, Object[] l, int ns, Object[] s) {}
          @Override public void visitLocalVariable(String x, String d, String s, Label p, Label q, int i) {}
        };
        MethodVisitor top = inst;
        boolean hasMarkers = false;
        for (AbstractInsnNode x : m.instructions) if (x instanceof MethodInsnNode mi && mi.name.equals("reifiedOperationMarker")) hasMarkers = true;
        if (hasMarkers) {
          rewrittenMethods++;
          top = new KRewrite.Rewriter(inst, 99999, 0, names, 0) {
            @Override protected boolean prologue() { return false; }
            @Override protected void loadRaw(int i) { mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, nn, "raw" + i, "Ljava/lang/Class;"); }
            @Override protected void loadKt(int i) { mv.visitVarInsn(Opcodes.ALOAD, 0); mv.visitFieldInsn(Opcodes.GETFIELD, nn, "kt" + i, "Lkotlin/reflect/KType;"); }
            @Override protected void loadBoxed(int i) { loadRaw(i); mv.visitMethodInsn(Opcodes.INVOKESTATIC, "Rt", "box", "(Ljava/lang/Class;)Ljava/lang/Class;", false); }
          };
        }
        m.accept(top);
        outm.add(nm);
      }
      cl.methods = outm;
      SlClone.write(cl, outDir);
    }
    // host variant
    ClassNode host = new ClassNode();
    new ClassReader(Files.readAllBytes(in.resolve(hostName + ".class"))).accept(host, ClassReader.SKIP_FRAMES);
    MethodNode src = null;
    for (MethodNode m : host.methods) if (m.name.equals(hm) && m.desc.equals(hd)) src = m;
    int fo = (Type.getArgumentsAndReturnSizes(hd) >> 2) - 1;
    final MethodNode hv = new MethodNode(Opcodes.ASM9, src.access, hm + "$kt", extend(hd, n), null, src.exceptions.toArray(new String[0]));
    final int fo2 = fo;
    MethodVisitor tail = new MethodVisitor(Opcodes.ASM9, hv) {
      @Override public void visitVarInsn(int op, int v) { mv.visitVarInsn(op, v >= fo2 ? v + 2 * n : v); }
      @Override public void visitIincInsn(int v, int inc) { mv.visitIincInsn(v >= fo2 ? v + 2 * n : v, inc); }
      @Override public void visitFrame(int t, int nl, Object[] l, int ns, Object[] s) {}
      @Override public void visitLocalVariable(String x, String d, String s, Label p, Label q, int i) {}
      @Override public void visitTypeInsn(int op, String t) { mv.visitTypeInsn(op, chain.contains(t) ? t + "$ct" : t); }
      @Override public void visitMethodInsn(int op, String owner, String name, String desc, boolean itf) {
        if (op == Opcodes.INVOKESTATIC && owner.equals("kotlin/jvm/internal/Intrinsics") && name.equals("needClassReification")) return;
        if (op == Opcodes.INVOKESPECIAL && name.equals("<init>") && chain.contains(owner)) {
          for (int i = 0; i < n; i++) { mv.visitVarInsn(Opcodes.ALOAD, fo2 + 2 * i); mv.visitVarInsn(Opcodes.ALOAD, fo2 + 2 * i + 1); }
          mv.visitMethodInsn(op, owner + "$ct", name, extend(desc, n), itf);
          return;
        }
        mv.visitMethodInsn(op, owner, name, desc, itf);
      }
    };
    boolean[] hostMarkers = {false};
    for (AbstractInsnNode x : src.instructions) if (x instanceof MethodInsnNode mi && mi.name.equals("reifiedOperationMarker")) hostMarkers[0] = true;
    MethodVisitor top = tail;
    if (hostMarkers[0]) {
      rewrittenMethods++;
      // host-held markers: rewrite via slots (raw at fo, kt at fo+1, boxed after locals). Locals shifted by tail; Rewriter works on ORIGINAL indexes then tail shifts them.
      final int boxedBase = src.maxLocals; // original index space; tail shifts +2n
      top = new KRewrite.Rewriter(tail, fo, 0, names, boxedBase) {
        // the Rewriter emits original-index ALOADs; tail would shift them (v >= fo) so pre-compensate: raw at fo-?? -> emit via final visitor instead
        @Override protected void loadRaw(int i) { hv.visitVarInsn(Opcodes.ALOAD, fo2 + 2 * i); }
        @Override protected void loadKt(int i) { hv.visitVarInsn(Opcodes.ALOAD, fo2 + 2 * i + 1); }
        @Override protected void loadBoxed(int i) { loadRaw(i); mv.visitMethodInsn(Opcodes.INVOKESTATIC, "Rt", "box", "(Ljava/lang/Class;)Ljava/lang/Class;", false); }
        @Override protected boolean prologue() { return false; }
      };
    }
    src.accept(top);
    host.methods.add(hv);
    SlClone.write(host, outDir);
    System.out.println("chain=" + chain.size() + " classes " + chain + "; methods=" + totalMethods + "; methods with markers rewritten=" + rewrittenMethods + "; host variant " + hm + "$kt" + extend(hd, n));
  }
}
