package halotukozak.kettle.model.intermediate

private val JVM_ACTUALS_OF_EXPECT_CLASSES: Map<String, String> = mapOf(
    "kotlin.concurrent.atomics.AtomicInt" to "java.util.concurrent.atomic.AtomicInteger",
    "kotlin.concurrent.atomics.AtomicLong" to "java.util.concurrent.atomic.AtomicLong",
    "kotlin.concurrent.atomics.AtomicBoolean" to "java.util.concurrent.atomic.AtomicBoolean",
    "kotlin.concurrent.atomics.AtomicReference" to "java.util.concurrent.atomic.AtomicReference",
    "kotlin.concurrent.atomics.AtomicIntArray" to "java.util.concurrent.atomic.AtomicIntegerArray",
    "kotlin.concurrent.atomics.AtomicLongArray" to "java.util.concurrent.atomic.AtomicLongArray",
    "kotlin.concurrent.atomics.AtomicArray" to "java.util.concurrent.atomic.AtomicReferenceArray",
)

/**
 * The Java class the JVM stdlib uses for the `expect` class [fqName] (dot-separated), or null when [fqName] is not one.
 *
 * Fallback for the IR front end only: the metadata front end discovers these pairs from the jar itself (see
 * `expectActualsOf`), but IR types are read from the source being compiled, which has no jar scan to learn from.
 * `ExpectActualDiscoveryTest` fails when the stdlib gains an `expect` class this table lacks.
 */
public fun jvmActualOfExpectClass(fqName: String): String? = JVM_ACTUALS_OF_EXPECT_CLASSES[fqName]
