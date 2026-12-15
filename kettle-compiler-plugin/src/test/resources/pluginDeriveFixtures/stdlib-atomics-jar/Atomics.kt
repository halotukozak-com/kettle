@file:OptIn(kotlin.concurrent.atomics.ExperimentalAtomicApi::class)

package kettle.sample

import kotlin.concurrent.atomics.AtomicInt

fun counter(): AtomicInt = AtomicInt(5)
