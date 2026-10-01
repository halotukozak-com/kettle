public final class DriverSync {
    static void reportSync(String label, Object callResult) {
        System.out.println("--- " + label + " ---");
        System.out.println("  direct synchronous return runtime class: " + (callResult == null ? null : callResult.getClass()));
        System.out.println("  direct synchronous return value (toString): " + callResult);
        System.out.println("  value instanceof kotlin.Result: " + (callResult instanceof kotlin.Result));
        System.out.println("  value instanceof kotlin.Result$Failure: " + (callResult instanceof kotlin.Result.Failure));
    }

    public static void main(String[] args) throws Exception {
        LoggingContinuation c1 = new LoggingContinuation();
        Object r1 = SpikeKt.resultOkSync(41, c1);
        reportSync("resultOkSync (Result<T>, NO suspension, Result.success body)", r1);

        LoggingContinuation c2 = new LoggingContinuation();
        Object r2 = SpikeKt.resultFailSync(1, c2);
        reportSync("resultFailSync (Result<T>, NO suspension, Result.failure body -- did NOT suspend)", r2);

        LoggingContinuation c3 = new LoggingContinuation();
        try {
            Object r3 = SpikeKt.resultCrashSync(1, c3);
            reportSync("resultCrashSync (Result<T>, NO suspension, genuine crash)", r3);
        } catch (Throwable t) {
            System.out.println("--- resultCrashSync --- direct synchronous throw (caught by Future.fromSuspend's Try(call)): " + t);
        }
    }
}
