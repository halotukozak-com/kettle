package kettle.extctx

/** CPARITY-04: the context-parameter fixture. A plain Kotlin interface a Scala 3 consumer implements via
 *  `given ... with { ... }` (already-shipped v1.0 interface-implementation capability — EXTRACT-01/
 *  CPARITY-01, Phase 20). */
interface Logger {
    fun tag(): Int
}

/** The named, Kotlin 2.2+ context-parameter fixture — Pattern 1 (22-RESEARCH.md): already-shipped Phase 10
 *  mapping (`KotlinToScala3Mapper.kt:1176-1200`), proven here for the FIRST time against a metadata-sourced
 *  KFunctionDecl. `weight` is deliberately named so its Scala-side call (`weight(x)` with a `given Logger`
 *  in scope, or `weight(x)(using ...)` explicitly) is unambiguous from the extension fixture above. */
context(logger: Logger)
fun weight(x: Int): Int = x + logger.tag()
