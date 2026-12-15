@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package kettle.sample

import kotlin.concurrent.atomics.AtomicIntArray
import kotlin.concurrent.atomics.AtomicLong
import kotlin.concurrent.atomics.AtomicReference

fun total(): AtomicLong = AtomicLong(7L)

fun label(): AtomicReference<String> = AtomicReference("a")

fun slots(): AtomicIntArray = AtomicIntArray(3)
