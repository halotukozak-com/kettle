import kotlin.coroutines.intrinsics.IntrinsicsKt;

public final class Driver {
    static void report(String label, Object callResult, LoggingContinuation cont) throws Exception {
        Object suspendedSentinel = IntrinsicsKt.getCOROUTINE_SUSPENDED();
        boolean directlySuspended = callResult == suspendedSentinel;
        System.out.println("--- " + label + " ---");
        System.out.println("  direct call return === COROUTINE_SUSPENDED: " + directlySuspended);
        if (directlySuspended) {
            boolean completed = cont.latch.await(5, java.util.concurrent.TimeUnit.SECONDS);
            System.out.println("  resumeWith invoked within timeout: " + completed);
            System.out.println("  resumeWith delivered runtime class: " + cont.deliveredClass);
            System.out.println("  resumeWith delivered value (toString): " + cont.delivered);
            System.out.println("  delivered instanceof kotlin.Result: " + (cont.delivered instanceof kotlin.Result));
            System.out.println("  delivered instanceof kotlin.Result$Failure: " + (cont.delivered instanceof kotlin.Result.Failure));
        } else {
            System.out.println("  direct (did-not-suspend) return runtime class: " + (callResult == null ? null : callResult.getClass()));
            System.out.println("  direct (did-not-suspend) return value (toString): " + callResult);
        }
    }

    public static void main(String[] args) throws Exception {
        LoggingContinuation c1 = new LoggingContinuation();
        Object r1 = SpikeKt.plainOk(41, c1);
        report("plainOk (ordinary T, real suspend)", r1, c1);

        LoggingContinuation c2 = new LoggingContinuation();
        Object r2;
        try {
            r2 = SpikeKt.plainCrash(1, c2);
            report("plainCrash (ordinary T, real suspend, crash happens AFTER suspend point)", r2, c2);
        } catch (Throwable t) {
            System.out.println("--- plainCrash --- direct synchronous throw: " + t);
        }

        LoggingContinuation c3 = new LoggingContinuation();
        Object r3 = SpikeKt.resultOk(41, c3);
        report("resultOk (Result<T>, real suspend, Result.success body)", r3, c3);

        LoggingContinuation c4 = new LoggingContinuation();
        Object r4 = SpikeKt.resultFail(1, c4);
        report("resultFail (Result<T>, real suspend, Result.failure body -- the collision case)", r4, c4);

        LoggingContinuation c5 = new LoggingContinuation();
        Object r5;
        try {
            r5 = SpikeKt.resultCrash(1, c5);
            report("resultCrash (Result<T>, real suspend, GENUINE uncaught crash after suspend)", r5, c5);
        } catch (Throwable t) {
            System.out.println("--- resultCrash --- direct synchronous throw: " + t);
        }
    }
}
