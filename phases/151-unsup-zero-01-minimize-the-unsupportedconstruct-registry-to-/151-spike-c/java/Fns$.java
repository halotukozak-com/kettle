package spike;

import java.io.Serializable;

public final class Fns$ {
    public static final Fns$ MODULE$ = new Fns$();

    @SuppressWarnings({"unchecked", "rawtypes"})
    public Serializable pick(Serializable x, Serializable y) {
        return (Serializable) BoundsKt.pick((Comparable & Serializable) x, (Comparable & Serializable) y);
    }
}
