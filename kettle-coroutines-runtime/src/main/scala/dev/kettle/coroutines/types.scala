package dev.kettle.coroutines

import scala.annotation.unchecked.uncheckedVariance

type Job = kotlinx.coroutines.Job
type CoroutineScope = kotlinx.coroutines.CoroutineScope
type Deferred[+T] = kotlinx.coroutines.Deferred[T]
// Undereived raw classfile interop: scalac reads no declaration-site variance from the bytecode itself
// (unlike Deferred[+T], which benefits from Kettle's own derived TASTY correctly encoding Kotlin's `out T`).
type Flow[+T] = kotlinx.coroutines.flow.Flow[T @uncheckedVariance]
type FlowCollector[-T] = kotlinx.coroutines.flow.FlowCollector[T @uncheckedVariance]
