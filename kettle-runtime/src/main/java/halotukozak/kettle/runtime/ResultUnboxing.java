package halotukozak.kettle.runtime;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import kotlin.Result;

/**
 * `Result.unbox-impl` and `Result.box-impl` are synthetic, so neither Scala nor Java source can name it. A static final method handle
 * is constant-folded by the JIT, which makes the call as cheap as a direct one.
 */
final class ResultUnboxing {
    private static final MethodHandle UNBOX = find("unbox-impl");
    private static final MethodHandle BOX = findBox();

    private ResultUnboxing() {
    }

    static Object unbox(Object boxed) throws Throwable {
        return (Object) UNBOX.invokeExact(boxed);
    }

    static Object box(Object underlying) throws Throwable {
        return (Object) BOX.invokeExact(underlying);
    }

    private static MethodHandle find(String name) {
        try {
            return MethodHandles.publicLookup()
                .findVirtual(Result.class, name, MethodType.methodType(Object.class))
                .asType(MethodType.methodType(Object.class, Object.class));
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    private static MethodHandle findBox() {
        try {
            return MethodHandles.publicLookup()
                .findStatic(Result.class, "box-impl", MethodType.methodType(Result.class, Object.class))
                .asType(MethodType.methodType(Object.class, Object.class));
        } catch (NoSuchMethodException | IllegalAccessException e) {
            throw new ExceptionInInitializerError(e);
        }
    }
}
