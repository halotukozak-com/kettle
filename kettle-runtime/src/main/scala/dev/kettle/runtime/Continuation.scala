package dev.kettle.runtime

import scala.annotation.unchecked.uncheckedVariance

type Continuation[-T] = kotlin.coroutines.Continuation[T @uncheckedVariance]
