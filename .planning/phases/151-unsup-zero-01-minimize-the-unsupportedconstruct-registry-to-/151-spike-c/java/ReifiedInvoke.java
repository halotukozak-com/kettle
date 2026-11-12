import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;

public class ReifiedInvoke {
    public static void main(String[] a) throws Exception {
        Class<?> k = Class.forName("spike.ReifiedKt");
        for (Method m : k.getDeclaredMethods()) {
            System.out.println("declared: " + m + " public=" + java.lang.reflect.Modifier.isPublic(m.getModifiers()));
        }
        Method isA = k.getDeclaredMethod("isA", Object.class);
        try {
            System.out.println(isA.invoke(null, "x"));
        } catch (InvocationTargetException e) {
            System.out.println("isA -> InvocationTargetException cause: " + e.getCause());
        }
        Method cls = k.getDeclaredMethod("clsOf");
        try {
            System.out.println(cls.invoke(null));
        } catch (InvocationTargetException e) {
            System.out.println("clsOf -> InvocationTargetException cause: " + e.getCause());
        }
        Method pi = k.getDeclaredMethod("plainInline", Object.class);
        System.out.println("plainInline (reified T unused at runtime) -> " + pi.invoke(null, "x"));
    }
}
