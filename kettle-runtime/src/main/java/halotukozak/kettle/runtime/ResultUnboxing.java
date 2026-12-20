package halotukozak.kettle.runtime;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import kotlin.Result;

/**
 * `Result.unbox-impl` is synthetic, so neither Scala nor Java source can name it. A static final method handle
 * is constant-folded by the JIT, which makes the call as cheap as a direct one.
 */
final class ResultUnboxing {
    private static final MethodHandle UNBOX = find();

    private ResultUnboxing() {
    }

    static Object unbox(Object boxed) throws Throwable {
        return (Object) UNBOX.invokeExact(boxed);
    }

    private static MethodHandle find() {
        try {
            return MethodHandles.publicLookup()
                .findVirtual(Result.class, "unbox-impl", MethodType.methodType(Object.class))
                .asType(MethodType.methodType(Object.class, Object.class));
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
