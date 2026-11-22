import kotlin.jvm.internal.TypeReference;
import kotlin.reflect.KType;
public final class Rt {
  public static KType nullable(KType k) { return new TypeReference(k.getClassifier(), k.getArguments(), true); }
  public static Class<?> box(Class<?> c) {
    if (!c.isPrimitive()) return c;
    if (c == int.class) return Integer.class; if (c == long.class) return Long.class; if (c == boolean.class) return Boolean.class;
    if (c == double.class) return Double.class; if (c == float.class) return Float.class; if (c == short.class) return Short.class;
    if (c == byte.class) return Byte.class; if (c == char.class) return Character.class; return c;
  }
}
