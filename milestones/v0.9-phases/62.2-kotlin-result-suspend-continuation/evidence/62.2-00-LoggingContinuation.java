import kotlin.coroutines.Continuation;
import kotlin.coroutines.CoroutineContext;
import kotlin.coroutines.EmptyCoroutineContext;

// Mirrors kettle-runtime's FutureContinuation: sees the RAW erased Any delivered to resumeWith,
// unaffected by any Kotlin-source-level Result<T> sugar (Java, like Scala, sees the plain erased ABI).
public final class LoggingContinuation implements Continuation<Object> {
    public volatile Object delivered;
    public volatile Class<?> deliveredClass;
    public volatile boolean called = false;
    public final java.util.concurrent.CountDownLatch latch = new java.util.concurrent.CountDownLatch(1);

    @Override
    public CoroutineContext getContext() {
        return EmptyCoroutineContext.INSTANCE;
    }

    @Override
    public void resumeWith(Object result) {
        this.called = true;
        this.delivered = result;
        this.deliveredClass = (result == null) ? null : result.getClass();
        latch.countDown();
    }
}
