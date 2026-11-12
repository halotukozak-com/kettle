import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.*;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Throwaway census: java -cp asm:asm-tree ReifiedScan.java <label> <jar> > label.tsv */
public class ReifiedScan {
    static final String[] OPS = {"NEW_ARRAY", "AS", "SAFE_AS", "IS", "JAVA_CLASS", "ENUM_REIFIED", "TYPE_OF"};
    static final Set<String> anonWithMarkers = new HashSet<>();
    static boolean anon(ClassNode cn) { return cn.name.contains("$inlined$") || cn.name.matches(".*\\$\\d+$"); }
    static int markerCount(MethodNode m) {
        int c = 0;
        for (AbstractInsnNode n : m.instructions.toArray())
            if (n instanceof MethodInsnNode mi && mi.name.equals("reifiedOperationMarker")) c++;
        return c;
    }
    static final Set<String> SIMPLE = Set.of("AS", "SAFE_AS", "IS", "JAVA_CLASS");

    public static void main(String[] a) throws Exception {
        String label = a[0];
        PrintStream out = System.out;
        out.println("jar\tclass\tmethod\tpublic\tdefaultVariant\tcrossinlineClass\tops\tinlinedCallees\totherInvokes\tverdict");
        List<ClassNode> classes = new ArrayList<>();
        try (ZipFile zf = new ZipFile(a[1])) {
            for (ZipEntry e : Collections.list(zf.entries())) {
                if (!e.getName().endsWith(".class") || e.getName().contains("..")) continue;
                ClassNode cn = new ClassNode();
                try (InputStream in = zf.getInputStream(e)) { new ClassReader(in.readAllBytes()).accept(cn, 0); }
                classes.add(cn);
            }
        }
        for (ClassNode cn : classes)
            for (MethodNode m : cn.methods)
                if (markerCount(m) > 0 && anon(cn)) anonWithMarkers.add(cn.name);
        for (ClassNode cn : classes) for (MethodNode m : cn.methods) scan(label, cn, m, out);
    }

    static void scan(String label, ClassNode cn, MethodNode m, PrintStream out) {
        Map<String, Integer> ops = new TreeMap<>();
        int markers = 0;
        AbstractInsnNode[] ins = m.instructions.toArray();
        for (int i = 0; i < ins.length; i++) {
            if (ins[i] instanceof MethodInsnNode mi && mi.name.equals("reifiedOperationMarker")
                    && mi.owner.equals("kotlin/jvm/internal/Intrinsics")) {
                markers++;
                int op = -1;
                for (int j = i - 1; j >= Math.max(0, i - 4); j--) {
                    int v = intConst(ins[j]);
                    if (v != Integer.MIN_VALUE) { op = v; break; }
                }
                String k = op >= 0 && op < OPS.length ? OPS[op] : "UNKNOWN(" + op + ")";
                ops.merge(k, 1, Integer::sum);
            }
        }
        boolean spawnsAnon = false;
        for (AbstractInsnNode n : ins)
            if (n instanceof TypeInsnNode ti && ti.getOpcode() == Opcodes.NEW && anonWithMarkers.contains(ti.desc)) spawnsAnon = true;
        if (markers == 0 && !spawnsAnon) return;
        Set<String> inlined = new TreeSet<>();
        if (m.localVariables != null)
            for (LocalVariableNode lv : m.localVariables)
                if (lv.name.startsWith("$i$f$")) inlined.add(lv.name.substring(5));
        Set<String> other = new TreeSet<>();
        for (AbstractInsnNode n : ins)
            if (n instanceof MethodInsnNode mi && mi.owner.equals("kotlin/jvm/internal/Reflection")) other.add("Reflection." + mi.name);
        boolean allSimple = ops.keySet().stream().allMatch(SIMPLE::contains);
        boolean cross = anon(cn);
        String verdict = cross ? "ANON-BODY" : spawnsAnon ? "NONSIMPLE:crossinline-lambda" : allSimple ? "SIMPLE" : "NONSIMPLE:" + String.join("+", ops.keySet().stream().filter(k -> !SIMPLE.contains(k)).toList());
        out.println(label + "\t" + cn.name + "\t" + m.name + "\t" + ((m.access & Opcodes.ACC_PUBLIC) != 0) + "\t"
                + m.name.endsWith("$default") + "\t" + cross + "\t" + ops + "\t" + inlined + "\t" + other + "\t" + verdict);
    }

    static int intConst(AbstractInsnNode n) {
        int op = n.getOpcode();
        if (op >= Opcodes.ICONST_M1 && op <= Opcodes.ICONST_5) return op - Opcodes.ICONST_0;
        if (n instanceof IntInsnNode in && (op == Opcodes.BIPUSH || op == Opcodes.SIPUSH)) return in.operand;
        return Integer.MIN_VALUE;
    }
}
