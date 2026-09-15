package dev.kettle.emitter.classfile

/**
 * What one `*RuntimeBacking` file's own `apply` produced: either the augmented bytecode ([Backed], whose
 * payload shape is specific to that backing kind) or a [Skipped] reason, safe to print in a build log.
 */
sealed interface BackingResult<out T> {
    data class Backed<out T>(val value: T) : BackingResult<T>

    data class Skipped(val reason: String) : BackingResult<Nothing>
}
