import org.objectweb.asm.*; import org.objectweb.asm.util.*; import java.io.*; import java.nio.file.*; import java.net.*;
public class Chk { public static void main(String[] a) throws Exception {
 URLClassLoader l = new URLClassLoader(java.util.Arrays.stream(a[1].split(":")).map(x->{try{return new File(x).toURI().toURL();}catch(Exception e){throw new RuntimeException(e);}}).toArray(URL[]::new), null);
 StringWriter sw = new StringWriter();
 CheckClassAdapter.verify(new ClassReader(Files.readAllBytes(Paths.get(a[0]))), l, false, new PrintWriter(sw));
 System.out.println("CheckClassAdapter " + a[0].replaceAll(".*/","") + ": " + (sw.toString().isEmpty() ? "OK (no errors)" : sw.toString().substring(0, Math.min(600, sw.toString().length())))); } }
