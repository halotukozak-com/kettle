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
 * The `kotlin.concurrent.atomics` classes have no class file and no `typealias` entry in the stdlib's metadata: the
 * JVM stdlib declares `actual typealias AtomicInt = AtomicInteger` in source only, so metadata and IR name the
 * `expect` class while the bytecode and every host descriptor use the Java class.
 */
public fun jvmActualOfExpectClass(fqName: String): String? = JVM_ACTUALS_OF_EXPECT_CLASSES[fqName]
